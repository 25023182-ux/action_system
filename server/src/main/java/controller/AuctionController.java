package controller;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import service.AuctionService;
import service.ItemService;
import service.UserService;
import enums.ItemType;
import util.JsonUtil;
import util.TimeUtil;
import repository.UserRepository;
import realtime.AuctionNotifier;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

public class AuctionController implements HttpHandler {

    private final AuctionService auctionService;
    private final ItemService itemService;
    private final UserService userService;

    public AuctionController(AuctionService auctionService) {
        this(auctionService, null);
    }

    public AuctionController(AuctionService auctionService, ItemService itemService) {
        this.auctionService = auctionService;
        this.itemService = itemService;
        this.userService = new UserService(new UserRepository());    }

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
            if ("GET".equalsIgnoreCase(method) && path.endsWith("/auctions")) {
                handleList(exchange);

            } else if ("GET".equalsIgnoreCase(method) && path.matches(".*/auctions/[^/]+$")) {
                handleGetById(exchange, path);

            } else if ("POST".equalsIgnoreCase(method) && path.endsWith("/auctions")) {
                handleCreate(exchange);

            } else if ("POST".equalsIgnoreCase(method) && path.endsWith("/cancel")) {
                handleCancel(exchange, path);

            } else if ("POST".equalsIgnoreCase(method) && path.endsWith("/pay")) {
                handlePay(exchange, path);
            } else if ("POST".equalsIgnoreCase(method) && path.endsWith("/confirm-received")) {
                handleConfirmReceived(exchange, path);

            } else if ("PUT".equalsIgnoreCase(method)) {
                handleUpdate(exchange, path);

            } else if ("DELETE".equalsIgnoreCase(method)) {
                handleDelete(exchange, path);

            } else {
                sendJson(exchange, 404, Map.of("error", "Not Found"));
            }

        } catch (SecurityException e) {
            sendJson(exchange, 403, Map.of("error", e.getMessage()));
        } catch (Exception e) {
            sendJson(exchange, 400, Map.of("error", e.getMessage()));
        }
    }

    private void handleList(HttpExchange exchange) throws Exception {
        String query = exchange.getRequestURI().getQuery();
        String sellerId = getQueryParam(query, "sellerId");

        if (sellerId != null && !sellerId.isBlank()) {
            sendJson(exchange, 200, auctionService.getAuctionsBySeller(sellerId));
            return;
        }

        sendJson(exchange, 200, auctionService.getAllAuctions());
    }

    private void handleGetById(HttpExchange exchange, String path) throws Exception {
        String cleanPath = path.endsWith("/")
                ? path.substring(0, path.length() - 1)
                : path;

        String auctionId = cleanPath.substring(cleanPath.lastIndexOf('/') + 1);

        if (auctionId.isBlank() || "auctions".equals(auctionId)) {
            sendJson(exchange, 400, Map.of("error", "Missing auction id."));
            return;
        }

        sendJson(exchange, 200, auctionService.getAuction(auctionId));
    }

    @SuppressWarnings("unchecked")
    private void handleCreate(HttpExchange exchange) throws Exception {
        String body = readBody(exchange);
        Map<String, Object> req = JsonUtil.fromJson(body, Map.class);

        String sellerId = getString(req, "sellerId");
        String itemId = getString(req, "itemId");

        String itemName = getString(req, "itemName");
        String description = getString(req, "description");
        String itemTypeRaw = getString(req, "itemType");

        double startPrice = getDouble(
                req,
                "startPrice",
                getDouble(req, "startingPrice", 0)
        );

        String startRaw = getString(req, "startTime");
        String endRaw = getString(req, "endTime");

        if (sellerId == null || sellerId.isBlank()) {
            throw new IllegalArgumentException("Missing sellerId.");
        }

        if (startPrice <= 0) {
            throw new IllegalArgumentException("Starting price must be greater than 0.");
        }

        LocalDateTime startTime = TimeUtil.parse(startRaw);
        LocalDateTime endTime = TimeUtil.parse(endRaw);

        if (itemId == null || itemId.isBlank()) {
            if (itemService == null) {
                throw new IllegalArgumentException("ItemService is not available.");
            }

            if (itemName == null || itemName.isBlank()) {
                throw new IllegalArgumentException("Missing itemName.");
            }

            if (description == null) {
                description = "";
            }

            ItemType itemType = parseItemType(itemTypeRaw);

            String imageUrl = getString(req, "imageUrl");

            Map<String, String> itemProps = new HashMap<>();

            if (imageUrl != null && !imageUrl.isBlank()) {
                itemProps.put("imageUrl", imageUrl.trim());
            }

            Object createdItem = itemService.createItem(
                    itemName,
                    description,
                    startPrice,
                    sellerId,
                    itemType,
                    itemProps
            );

            itemId = extractId(createdItem);

            System.out.println("DEBUG createdItem = " + createdItem);
            System.out.println("DEBUG createdItem class = " + (createdItem == null ? "null" : createdItem.getClass().getName()));
            System.out.println("DEBUG itemId after createItem = " + itemId);

            if (itemId == null || itemId.isBlank()) {
                throw new IllegalStateException("Cannot create item before creating auction.");
            }
        }

        auctionService.createAuction(
                itemId,
                sellerId,
                startPrice,
                startTime,
                endTime
        );

        notifyAuctionListChanged("CREATED", itemId);

        sendJson(exchange, 201, Map.of(
                "message", "Auction created successfully.",
                "itemId", itemId
        ));
    }

    private void handleCancel(HttpExchange exchange, String path) throws Exception {
        String cleanPath = path.endsWith("/")
                ? path.substring(0, path.length() - 1)
                : path;

        String withoutCancel = cleanPath.substring(0, cleanPath.lastIndexOf("/cancel"));
        String auctionId = withoutCancel.substring(withoutCancel.lastIndexOf('/') + 1);

        if (auctionId.isBlank()) {
            sendJson(exchange, 400, Map.of("error", "Missing auction id."));
            return;
        }
        validateAdmin(exchange);

        auctionService.cancelAuction(auctionId);
        notifyAuctionListChanged("CANCELED", auctionId);
        sendJson(exchange, 200, Map.of("message", "Auction cancelled successfully."));
    }
    @SuppressWarnings("unchecked")
    private void handlePay(HttpExchange exchange, String path) throws Exception {
        String cleanPath = path.endsWith("/")
                ? path.substring(0, path.length() - 1)
                : path;

        String withoutPay = cleanPath.substring(0, cleanPath.lastIndexOf("/pay"));
        String auctionId = withoutPay.substring(withoutPay.lastIndexOf('/') + 1);

        if (auctionId.isBlank()) {
            sendJson(exchange, 400, Map.of("error", "Missing auction id."));
            return;
        }

        String body = readBody(exchange);
        Map<String, Object> req = body == null || body.isBlank()
                ? Map.of()
                : JsonUtil.fromJson(body, Map.class);

        String payerId = getString(req, "payerId");

        if (payerId == null || payerId.isBlank()) {
            payerId = getString(req, "userId");
        }

        if (payerId == null || payerId.isBlank()) {
            payerId = getString(req, "bidderId");
        }

        if (payerId == null || payerId.isBlank()) {
            throw new IllegalArgumentException("Missing payerId.");
        }

        Object result = auctionService.payAuction(auctionId, payerId);

        sendJson(exchange, 200, Map.of(
                "message", "Payment successful.",
                "auction", result
        ));
    }

    @SuppressWarnings("unchecked")
    private void handleConfirmReceived(HttpExchange exchange, String path) throws Exception {
        String cleanPath = path.endsWith("/")
                ? path.substring(0, path.length() - 1)
                : path;

        String withoutConfirm = cleanPath.substring(0, cleanPath.lastIndexOf("/confirm-received"));
        String auctionId = withoutConfirm.substring(withoutConfirm.lastIndexOf('/') + 1);

        if (auctionId.isBlank()) {
            sendJson(exchange, 400, Map.of("error", "Missing auction id."));
            return;
        }

        String body = readBody(exchange);
        Map<String, Object> req = body == null || body.isBlank()
                ? Map.of()
                : JsonUtil.fromJson(body, Map.class);

        String buyerId = getString(req, "buyerId");

        if (buyerId == null || buyerId.isBlank()) {
            buyerId = getString(req, "userId");
        }

        if (buyerId == null || buyerId.isBlank()) {
            buyerId = getString(req, "bidderId");
        }

        if (buyerId == null || buyerId.isBlank()) {
            throw new IllegalArgumentException("Missing buyerId.");
        }

        Object result = auctionService.confirmReceived(auctionId, buyerId);

        sendJson(exchange, 200, Map.of(
                "message", "Confirm received successful.",
                "auction", result
        ));
    }
    @SuppressWarnings("unchecked")
    private void handleUpdate(HttpExchange exchange, String path) throws Exception {
        String auctionId = path.substring(path.lastIndexOf('/') + 1);

        if (auctionId.isBlank() || "auctions".equals(auctionId)) {
            sendJson(exchange, 400, Map.of("error", "Missing auction id."));
            return;
        }

        String body = readBody(exchange);
        Map<String, Object> req = JsonUtil.fromJson(body, Map.class);

        String sellerId = getString(req, "sellerId");

        if (sellerId == null || sellerId.isBlank()) {
            throw new IllegalArgumentException("Missing sellerId.");
        }

        String itemName = getString(req, "itemName");
        String description = getString(req, "description");
        String imageUrl = getString(req, "imageUrl");
        String itemTypeRaw = getString(req, "itemType");

        double startPrice = getDouble(
                req,
                "startPrice",
                getDouble(req, "startingPrice", 0)
        );

        LocalDateTime startTime = TimeUtil.parse(getString(req, "startTime"));
        LocalDateTime endTime = TimeUtil.parse(getString(req, "endTime"));

        Object updated = auctionService.updateAuction(
                auctionId,
                sellerId,
                itemName,
                description,
                startPrice,
                startTime,
                endTime,
                imageUrl,
                itemTypeRaw
        );

        notifyAuctionListChanged("UPDATED", auctionId);
        sendJson(exchange, 200, updated);
    }


    private void handleDelete(HttpExchange exchange, String path) throws Exception {
        String auctionId = path.substring(path.lastIndexOf('/') + 1);

        if (auctionId.isBlank()) {
            sendJson(exchange, 400, Map.of("error", "Missing auction id."));
            return;
        }

        String query = exchange.getRequestURI().getQuery();
        String sellerId = getQueryParam(query, "sellerId");

        if (sellerId == null || sellerId.isBlank()) {
            throw new IllegalArgumentException("Missing sellerId.");
        }

        auctionService.deleteAuction(auctionId, sellerId);
        notifyAuctionListChanged("DELETED", auctionId);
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

    private String extractId(Object object) {
        if (object == null) {
            return null;
        }

        try {
            Method getId = object.getClass().getMethod("getId");
            Object id = getId.invoke(object);
            return id == null ? null : String.valueOf(id);
        } catch (Exception ignored) {
        }

        try {
            Method getItemId = object.getClass().getMethod("getItemId");
            Object id = getItemId.invoke(object);
            return id == null ? null : String.valueOf(id);
        } catch (Exception ignored) {
        }

        return null;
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

    private void validateAdmin(HttpExchange exchange) throws Exception {
        String adminId = getQueryParam(
                exchange.getRequestURI().getQuery(),
                "adminId"
        );

        userService.validateAdmin(adminId);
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

    private void notifyAuctionListChanged(String action, String auctionId) {
        AuctionNotifier.getInstance().notifyAuctionListChanged(action, auctionId);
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
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }
}