package controller;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import service.ItemService;
import enums.ItemType;
import util.JsonUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class ItemController implements HttpHandler {

    private final ItemService itemService;

    public ItemController(ItemService itemService) {
        this.itemService = itemService;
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
            if ("GET".equalsIgnoreCase(method) && path.endsWith("/items")) {
                handleGetAll(exchange);

            } else if ("POST".equalsIgnoreCase(method) && path.endsWith("/items")) {
                handleCreate(exchange);

            } else if ("GET".equalsIgnoreCase(method)) {
                handleGetOne(exchange, path);

            } else if ("DELETE".equalsIgnoreCase(method)) {
                handleDelete(exchange, path);

            } else {
                sendJson(exchange, 404, Map.of("error", "Not Found"));
            }

        } catch (Exception e) {
            sendJson(exchange, 400, Map.of("error", e.getMessage()));
        }
    }

    private void handleGetAll(HttpExchange exchange) throws Exception {
        sendJson(exchange, 200, itemService.getAllItems());
    }

    @SuppressWarnings("unchecked")
    private void handleCreate(HttpExchange exchange) throws Exception {
        String body = readBody(exchange);
        Map<String, Object> req = JsonUtil.fromJson(body, Map.class);

        String name = getString(req, "name");
        if (name == null || name.isBlank()) {
            name = getString(req, "itemName");
        }

        String description = getString(req, "description");
        String sellerId = getString(req, "sellerId");
        String itemTypeRaw = getString(req, "itemType");

        double startingPrice = getDouble(
                req,
                "startingPrice",
                getDouble(req, "startPrice", 0)
        );

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Missing item name.");
        }

        if (sellerId == null || sellerId.isBlank()) {
            throw new IllegalArgumentException("Missing sellerId.");
        }

        if (startingPrice <= 0) {
            throw new IllegalArgumentException("Starting price must be greater than 0.");
        }

        ItemType itemType = parseItemType(itemTypeRaw);

        Object item = itemService.createItem(
                name,
                description == null ? "" : description,
                startingPrice,
                sellerId,
                itemType,
                new HashMap<>()
        );

        sendJson(exchange, 201, item);
    }

    private void handleGetOne(HttpExchange exchange, String path) throws Exception {
        String itemId = path.substring(path.lastIndexOf('/') + 1);

        if (itemId.isBlank() || "items".equals(itemId)) {
            sendJson(exchange, 400, Map.of("error", "Missing item id."));
            return;
        }

        sendJson(exchange, 200, itemService.getItem(itemId));
    }

    private void handleDelete(HttpExchange exchange, String path) throws Exception {
        String itemId = path.substring(path.lastIndexOf('/') + 1);

        if (itemId.isBlank() || "items".equals(itemId)) {
            sendJson(exchange, 400, Map.of("error", "Missing item id."));
            return;
        }

        String query = exchange.getRequestURI().getQuery();
        String sellerId = getQueryParam(query, "sellerId");

        if (sellerId == null || sellerId.isBlank()) {
            sellerId = exchange.getRequestHeaders().getFirst("X-Seller-Id");
        }

        if (sellerId == null || sellerId.isBlank()) {
            sendJson(exchange, 400, Map.of("error", "Missing sellerId."));
            return;
        }

        itemService.deleteItem(itemId, sellerId);
        sendNoContent(exchange);
    }

    private ItemType parseItemType(String raw) {
        if (raw == null || raw.isBlank()) {
            return ItemType.ELECTRONICS;
        }

        try {
            return ItemType.valueOf(raw.trim().toUpperCase());
        } catch (Exception e) {
            return ItemType.ELECTRONICS;
        }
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
            String message = e.getMessage() == null
                    ? "JSON serialization error"
                    : e.getMessage();

            message = message.replace("\"", "'");

            return "{\"error\":\"" + message + "\"}";
        }
    }

    private void sendResponse(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.getResponseBody().close();
    }

    private void sendNoContent(HttpExchange exchange) throws IOException {
        exchange.sendResponseHeaders(204, -1);
        exchange.close();
    }

    private void addCorsHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, DELETE, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type, Authorization");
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
}