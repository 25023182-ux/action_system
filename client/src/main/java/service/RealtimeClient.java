package service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import util.ClientConfig;

public class RealtimeClient implements WebSocket.Listener {

    private static final String WS_URL = resolveWsUrl();

    // Lấy ws url từ config
    private static String resolveWsUrl() {
        String url = ClientConfig.get("ws.url", "ws://localhost:8081");
        // Xoá dấu / cuối url
        url = url.replaceAll("/+$", "");
        System.out.println("[RealtimeClient] WS_URL = " + url);
        return url;
    }

    private static RealtimeClient instance;

    private final ObjectMapper mapper = new ObjectMapper();
    private final Map<String, Consumer<BidUpdate>> bidUpdateListeners = new ConcurrentHashMap<>();
    private final Map<String, Consumer<String>> auctionEventListeners = new ConcurrentHashMap<>();
    private final StringBuilder messageBuffer = new StringBuilder();

    private WebSocket webSocket;

    private RealtimeClient() {
    }

    public static synchronized RealtimeClient getInstance() {
        if (instance == null) {
            instance = new RealtimeClient();
        }

        return instance;
    }


    public synchronized void connect() {
        connect(null);
    }

    public synchronized void connect(String token) {
        if (isConnected()) {
            return;
        }

        try {
            WebSocket.Builder builder = HttpClient.newHttpClient()
                    .newWebSocketBuilder()
                    .connectTimeout(Duration.ofSeconds(10));

            if (token != null && !token.isBlank()) {
                builder.header("Authorization", "Bearer " + token);
            }

            webSocket = builder
                    .buildAsync(URI.create(WS_URL), this)
                    .join();

            webSocket.request(1);

            System.out.println("Connected to WebSocket: " + WS_URL);
        } catch (Exception e) {
            webSocket = null;
            System.err.println("WebSocket connect failed: " + e.getMessage());
        }
    }

    public synchronized void disconnect() {
        if (webSocket == null) {
            return;
        }

        try {
            webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "Client closed").join();
        } catch (Exception e) {
            System.err.println("WebSocket close failed: " + e.getMessage());
        } finally {
            webSocket = null;
            bidUpdateListeners.clear();
            auctionEventListeners.clear();
            messageBuffer.setLength(0);
        }
    }

    public boolean isConnected() {
        return webSocket != null && !webSocket.isOutputClosed() && !webSocket.isInputClosed();
    }

    public void addAuctionEventListener(String key, Consumer<String> callback) {
        if (key == null || key.isBlank() || callback == null) {
            return;
        }

        auctionEventListeners.put(key, callback);
    }

    public void removeAuctionEventListener(String key) {
        if (key == null || key.isBlank()) {
            return;
        }

        auctionEventListeners.remove(key);
    }


    public void onAuctionUpdate(Consumer<String> callback) {
        addAuctionEventListener("global", callback);
    }

    public void onBidUpdate(String auctionId, Consumer<BidUpdate> callback) {
        if (auctionId == null || auctionId.isBlank() || callback == null) {
            return;
        }

        bidUpdateListeners.put(auctionId, callback);
    }

    public void removeBidUpdateListener(String auctionId) {
        if (auctionId == null) {
            return;
        }

        bidUpdateListeners.remove(auctionId);
    }

    public void send(String message) {
        if (!isConnected()) {
            return;
        }

        webSocket.sendText(message, true);
    }

    public void subscribeAuction(String auctionId) {
        if (auctionId == null || auctionId.isBlank()) {
            return;
        }

        String json = "{\"type\":\"SUBSCRIBE\",\"auctionId\":\"" + escape(auctionId) + "\"}";
        send(json);
    }

    @Override
    public void onOpen(WebSocket webSocket) {
        this.webSocket = webSocket;
        webSocket.request(1);
        System.out.println("WebSocket opened.");
    }

    @Override
    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
        messageBuffer.append(data);

        if (last) {
            String message = messageBuffer.toString();
            messageBuffer.setLength(0);
            handleMessage(message);
        }

        webSocket.request(1);
        return null;
    }

    @Override
    public void onError(WebSocket webSocket, Throwable error) {
        System.err.println("WebSocket error: " + error.getMessage());
    }

    @Override
    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
        this.webSocket = null;
        System.out.println("WebSocket closed: " + statusCode + " " + reason);
        return null;
    }

    private void handleMessage(String message) {
        try {
            JsonNode node = mapper.readTree(message);
            String type = getText(node, "type", "");

            if ("BID_UPDATE".equalsIgnoreCase(type)) {
                BidUpdate update = parseBidUpdate(node);

                Consumer<BidUpdate> listener = bidUpdateListeners.get(update.auctionId());
                if (listener != null) {
                    listener.accept(update);
                }
            }

            if ("AUCTION_LIST_CHANGED".equalsIgnoreCase(type)) {
                for (Consumer<String> listener : auctionEventListeners.values()) {
                    if (listener != null) {
                        listener.accept(message);
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Invalid WebSocket message: " + message);
            System.err.println("Parse error: " + e.getMessage());
        }
    }

    private BidUpdate parseBidUpdate(JsonNode node) {
        String auctionId = getText(node, "auctionId", "");
        double currentPrice = getDouble(node, "currentPrice", 0.0);

        String winner = getText(node, "winner", null);
        if (winner == null || winner.isBlank()) {
            winner = getText(node, "currentWinner", null);
        }

        long timestampEpoch = getLong(
                node,
                "timestampEpoch",
                Instant.now().getEpochSecond()
        );

        return new BidUpdate(auctionId, currentPrice, winner, timestampEpoch);
    }

    private String getText(JsonNode node, String field, String defaultValue) {
        JsonNode value = node.get(field);

        if (value == null || value.isNull()) {
            return defaultValue;
        }

        return value.asText();
    }

    private double getDouble(JsonNode node, String field, double defaultValue) {
        JsonNode value = node.get(field);

        if (value == null || value.isNull()) {
            return defaultValue;
        }

        return value.asDouble(defaultValue);
    }

    private long getLong(JsonNode node, String field, long defaultValue) {
        JsonNode value = node.get(field);

        if (value == null || value.isNull()) {
            return defaultValue;
        }

        return value.asLong(defaultValue);
    }

    private String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public record BidUpdate(
            String auctionId,
            double currentPrice,
            String currentWinner,
            long timestampEpoch
    ) {
    }
}