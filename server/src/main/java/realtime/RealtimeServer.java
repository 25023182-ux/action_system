package realtime;

import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;
import shared.dto.BidDTO;
import util.JsonUtil;

import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class RealtimeServer extends WebSocketServer implements AuctionObserver {

    private final Set<WebSocket> clients = ConcurrentHashMap.newKeySet();

    public RealtimeServer(int port) {
        super(new InetSocketAddress(port));
    }

    @Override
    public void onOpen(WebSocket conn, ClientHandshake handshake) {
        clients.add(conn);
        System.out.println("WebSocket client connected: " + conn.getRemoteSocketAddress());
    }

    @Override
    public void onClose(WebSocket conn, int code, String reason, boolean remote) {
        clients.remove(conn);
        System.out.println("WebSocket client disconnected: " + conn.getRemoteSocketAddress());
    }

    @Override
    public void onMessage(WebSocket conn, String message) {
        System.out.println("WebSocket message received: " + message);

        if (message == null || message.isBlank()) {
            return;
        }

        if ("ping".equalsIgnoreCase(message.trim())) {
            conn.send("{\"type\":\"PONG\"}");
            return;
        }

        // Hiện tại client gửi SUBSCRIBE để log/đánh dấu theo dõi phiên.
        // Server đang broadcast theo auctionId nên client sẽ tự lọc phía client.
        if (message.contains("\"SUBSCRIBE\"")) {
            conn.send("{\"type\":\"SUBSCRIBED\"}");
        }
    }

    @Override
    public void onError(WebSocket conn, Exception ex) {
        System.err.println("WebSocket error: " + ex.getMessage());

        if (conn != null) {
            clients.remove(conn);
        }
    }

    @Override
    public void onStart() {
        System.out.println("Realtime WebSocket Server started on port " + getPort());
        System.out.println("WebSocket endpoint: ws://localhost:" + getPort());
    }

    /**
     * Hàm này được AuctionNotifier gọi ngay sau khi có bid mới.
     * Từ đây server sẽ đẩy BID_UPDATE sang toàn bộ client WebSocket.
     */
    @Override
    public void onBidUpdate(String auctionId, BidDTO bidDTO) {
        if (bidDTO == null) {
            return;
        }

        String winner = bidDTO.getBidderUsername();

        if (winner == null || winner.isBlank()) {
            winner = bidDTO.getBidder();
        }

        if (winner == null || winner.isBlank()) {
            winner = bidDTO.getBidderId();
        }

        long timestampEpoch = bidDTO.getTimestampMillis() > 0
                ? bidDTO.getTimestampMillis() / 1000
                : Instant.now().getEpochSecond();

        broadcastBidUpdate(
                auctionId,
                bidDTO.getAmount(),
                winner,
                timestampEpoch
        );
    }

    /**
     * Nhận sự kiện danh sách auction thay đổi từ AuctionNotifier.
     * Server sẽ đẩy event này tới các client đang mở WebSocket.
     */
    @Override
    public void onAuctionListChanged(String action, String auctionId) {
        broadcastAuctionListChanged(action, auctionId);
    }

    public void broadcast(String message) {
        if (message == null || message.isBlank()) {
            return;
        }

        for (WebSocket client : clients) {
            try {
                if (client != null && client.isOpen()) {
                    client.send(message);
                }
            } catch (Exception e) {
                System.err.println("Failed to send WebSocket message: " + e.getMessage());
            }
        }
    }

    public void broadcastBidUpdate(String auctionId,
                                   double currentPrice,
                                   String winner,
                                   long timestampEpoch) {
        Map<String, Object> payload = Map.of(
                "type", "BID_UPDATE",
                "auctionId", auctionId == null ? "" : auctionId,
                "currentPrice", currentPrice,
                "winner", winner == null ? "" : winner,
                "currentWinner", winner == null ? "" : winner,
                "timestampEpoch", timestampEpoch
        );

        broadcast(toJsonSafely(payload));
    }

    public void broadcastBidUpdate(String auctionId,
                                   double currentPrice,
                                   String winner) {
        broadcastBidUpdate(
                auctionId,
                currentPrice,
                winner,
                Instant.now().getEpochSecond()
        );
    }

    public void broadcastAuctionListChanged(String action, String auctionId) {
        Map<String, Object> payload = Map.of(
                "type", "AUCTION_LIST_CHANGED",
                "action", action == null || action.isBlank() ? "UNKNOWN" : action,
                "auctionId", auctionId == null ? "" : auctionId,
                "timestampEpoch", Instant.now().getEpochSecond()
        );

        broadcast(toJsonSafely(payload));
    }

    public void notifyBidUpdate(String auctionId,
                                double currentPrice,
                                String winner) {
        broadcastBidUpdate(auctionId, currentPrice, winner);
    }

    public void broadcastAuctionUpdate(String auctionId,
                                       double currentPrice,
                                       String winner) {
        broadcastBidUpdate(auctionId, currentPrice, winner);
    }

    private String toJsonSafely(Object object) {
        try {
            return JsonUtil.toJson(object);
        } catch (Exception e) {
            String message = e.getMessage() == null
                    ? "JSON serialization error"
                    : e.getMessage();

            message = message.replace("\"", "'");

            return "{\"type\":\"ERROR\",\"message\":\"" + message + "\"}";
        }
    }
}