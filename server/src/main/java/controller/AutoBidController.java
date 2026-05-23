package controller;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import service.AutoBidService;
import util.JsonUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public class AutoBidController implements HttpHandler {

    private final AutoBidService autoBidService;

    public AutoBidController(AutoBidService autoBidService) {
        this.autoBidService = autoBidService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        addCorsHeaders(exchange);

        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        try {
            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath();

            if ("POST".equalsIgnoreCase(method) && path.endsWith("/auto-bids")) {
                handleCreate(exchange);
            } else {
                sendJson(exchange, 404, Map.of("error", "Not Found"));
            }
        } catch (Exception e) {
            sendJson(exchange, 400, Map.of("error", readableError(e)));
        }
    }

    @SuppressWarnings("unchecked")
    private void handleCreate(HttpExchange exchange) throws Exception {
        String body = readBody(exchange);
        Map<String, Object> req = JsonUtil.fromJson(body, Map.class);

        String auctionId = getString(req, "auctionId");
        String bidderId = getString(req, "bidderId");
        double maxBid = getDouble(req, "maxBid", 0);
        double increment = getDouble(req, "increment", 0);

        autoBidService.registerAutoBid(auctionId, bidderId, maxBid, increment);
        sendJson(exchange, 201, Map.of("message", "Auto-bid configured successfully."));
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
        String text = String.valueOf(value).trim();
        return text.isBlank() ? defaultValue : Double.parseDouble(text);
    }

    private String readBody(HttpExchange exchange) throws IOException {
        try (InputStream inputStream = exchange.getRequestBody()) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
        String json = JsonUtil.toJson(body);
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.getResponseBody().close();
    }

    private String readableError(Throwable e) {
        if (e == null) {
            return "CÃƒÂ³ lÃ¡Â»â€”i xÃ¡ÂºÂ£y ra.";
        }
        Throwable current = e;
        while (current != null) {
            if (current.getMessage() != null && !current.getMessage().isBlank()) {
                return current.getMessage();
            }
            current = current.getCause();
        }
        return "CÃƒÂ³ lÃ¡Â»â€”i xÃ¡ÂºÂ£y ra.";
    }

    private void addCorsHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "POST, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }
}

