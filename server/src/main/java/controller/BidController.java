package controller;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import service.BiddingService;
import util.JsonUtil;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

public class BidController implements HttpHandler {

    private final BiddingService biddingService;

    public BidController(BiddingService biddingService) {
        this.biddingService = biddingService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        addCorsHeaders(exchange);

        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

        try {
            if ("POST".equalsIgnoreCase(method) && path.endsWith("/bids")) {
                handlePlaceBid(exchange);

            } else if ("GET".equalsIgnoreCase(method) && path.contains("/bids/user/")) {
                handleGetBidsByUser(exchange);

            } else if ("GET".equalsIgnoreCase(method) && path.endsWith("/bids")) {
                handleBidHistory(exchange);

            } else if ("GET".equalsIgnoreCase(method) && path.contains("/bids/history")) {
                handleBidHistory(exchange);

            } else {
                sendJson(exchange, 404, Map.of("error", "Not Found"));
            }

        } catch (Exception e) {
            sendJson(exchange, 400, Map.of("error", readableError(e)));
        }
    }

    @SuppressWarnings("unchecked")
    private void handlePlaceBid(HttpExchange exchange) throws Exception {
        String body = readBody(exchange);
        Map<String, Object> req = JsonUtil.fromJson(body, Map.class);

        String auctionId = getString(req, "auctionId");
        String bidderId = getString(req, "bidderId");
        double amount = getDouble(req, "amount", getDouble(req, "bidAmount", 0));

        if (auctionId == null || auctionId.isBlank()) {
            throw new IllegalArgumentException("Missing auctionId.");
        }

        if (bidderId == null || bidderId.isBlank()) {
            throw new IllegalArgumentException("Missing bidderId.");
        }

        if (amount <= 0) {
            throw new IllegalArgumentException("Bid amount must be greater than 0.");
        }

        Object result = placeBidSafely(auctionId, bidderId, amount);

        if (result == null) {
            sendJson(exchange, 200, Map.of(
                    "message", "Bid placed successfully.",
                    "auctionId", auctionId,
                    "bidderId", bidderId,
                    "amount", amount
            ));
        } else {
            sendJson(exchange, 200, result);
        }
    }

    private void handleBidHistory(HttpExchange exchange) throws Exception {
        String query = exchange.getRequestURI().getQuery();
        String auctionId = getQueryParam(query, "auctionId");

        if (auctionId == null || auctionId.isBlank()) {
            sendJson(exchange, 400, Map.of("error", "Missing auctionId."));
            return;
        }

        Object history = getBidHistorySafely(auctionId);

        if (history == null) {
            history = List.of();
        }

        sendJson(exchange, 200, history);
    }

    private void handleGetBidsByUser(HttpExchange exchange) throws Exception {
        String path = exchange.getRequestURI().getPath();

        // Path format: /api/bids/user/{userId}
        String[] parts = path.split("/");
        String userId = null;

        for (int i = 0; i < parts.length - 1; i++) {
            if ("user".equals(parts[i]) && i + 1 < parts.length) {
                userId = parts[i + 1];
                break;
            }
        }

        if (userId == null || userId.isBlank()) {
            sendJson(exchange, 400, Map.of("error", "Missing userId."));
            return;
        }

        Object history = getBidsByUserSafely(userId);

        if (history == null) {
            history = List.of();
        }

        sendJson(exchange, 200, history);
    }

    private Object placeBidSafely(String auctionId, String bidderId, double amount) throws Exception {
        try {
            return invoke(
                    "placeBid",
                    new Class<?>[]{String.class, String.class, double.class},
                    auctionId,
                    bidderId,
                    amount
            );
        } catch (NoSuchMethodException ignored) {
        }

        try {
            return invoke(
                    "bid",
                    new Class<?>[]{String.class, String.class, double.class},
                    auctionId,
                    bidderId,
                    amount
            );
        } catch (NoSuchMethodException ignored) {
        }

        try {
            return invoke(
                    "createBid",
                    new Class<?>[]{String.class, String.class, double.class},
                    auctionId,
                    bidderId,
                    amount
            );
        } catch (NoSuchMethodException ignored) {
        }

        throw new NoSuchMethodException("No compatible place bid method found in BiddingService.");
    }

    private Object getBidHistorySafely(String auctionId) throws Exception {
        try {
            return invoke(
                    "getBidHistory",
                    new Class<?>[]{String.class},
                    auctionId
            );
        } catch (NoSuchMethodException ignored) {
        }

        try {
            return invoke(
                    "getBidsByAuction",
                    new Class<?>[]{String.class},
                    auctionId
            );
        } catch (NoSuchMethodException ignored) {
        }

        try {
            return invoke(
                    "getBidsByAuctionId",
                    new Class<?>[]{String.class},
                    auctionId
            );
        } catch (NoSuchMethodException ignored) {
        }

        try {
            return invoke(
                    "findBidsByAuctionId",
                    new Class<?>[]{String.class},
                    auctionId
            );
        } catch (NoSuchMethodException ignored) {
        }

        return List.of();
    }

    private Object getBidsByUserSafely(String userId) throws Exception {
        try {
            return invoke(
                    "getBidsByBidderId",
                    new Class<?>[]{String.class},
                    userId
            );
        } catch (NoSuchMethodException ignored) {
        }

        try {
            return invoke(
                    "getBidsByUserId",
                    new Class<?>[]{String.class},
                    userId
            );
        } catch (NoSuchMethodException ignored) {
        }

        try {
            return invoke(
                    "getUserBidHistory",
                    new Class<?>[]{String.class},
                    userId
            );
        } catch (NoSuchMethodException ignored) {
        }

        return List.of();
    }

    private Object invoke(String methodName,
                          Class<?>[] parameterTypes,
                          Object... args) throws Exception {
        Method method = biddingService.getClass().getMethod(methodName, parameterTypes);
        return method.invoke(biddingService, args);
    }

    private String getString(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private double getDouble(Map<String, Object> map, String key, double defaultValue) {
        Object value = map.get(key);

        if (value == null) {
            return defaultValue;
        }

        if (value instanceof Number number) {
            return number.doubleValue();
        }

        String text = String.valueOf(value);

        if (text.isBlank()) {
            return defaultValue;
        }

        return Double.parseDouble(text);
    }

    private String getQueryParam(String query, String key) {
        if (query == null || query.isBlank()) {
            return null;
        }

        for (String part : query.split("&")) {
            String[] kv = part.split("=", 2);

            if (kv.length == 2 && kv[0].equals(key)) {
                return kv[1];
            }
        }

        return null;
    }

    private String readBody(HttpExchange exchange) throws IOException {
        try (InputStream inputStream = exchange.getRequestBody()) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
        String json = toJsonSafely(body);
        sendResponse(exchange, status, json);
    }

    private String toJsonSafely(Object object) {
        try {
            return JsonUtil.toJson(object);
        } catch (Exception e) {
            String message = readableError(e).replace("\"", "'");
            return "{\"error\":\"" + message + "\"}";
        }
    }

    private String readableError(Throwable e) {
        if (e == null) {
            return "CÃ³ lá»—i xáº£y ra.";
        }

        Throwable current = e;

        while (current != null) {
            if (current.getMessage() != null && !current.getMessage().isBlank()) {
                return current.getMessage();
            }

            current = current.getCause();
        }

        return "CÃ³ lá»—i xáº£y ra.";
    }

    private void sendResponse(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.getResponseBody().close();
    }

    private void addCorsHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }
}