package controller;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import service.AuctionService;
import service.UserService;
import util.JsonUtil;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * HTTP handler cho /api/admin.
 *
 * Hỗ trợ:
 * GET    /api/admin/users
 * DELETE /api/admin/users/{id}
 * GET    /api/admin/auctions
 * POST   /api/admin/auctions/{id}/cancel
 */
public class AdminController implements HttpHandler {

    private final UserService userService;
    private final AuctionService auctionService;

    public AdminController(UserService userService, AuctionService auctionService) {
        this.userService = userService;
        this.auctionService = auctionService;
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
            if ("GET".equalsIgnoreCase(method) && path.endsWith("/admin/users")) {
                handleGetUsers(exchange);

            } else if ("DELETE".equalsIgnoreCase(method) && path.contains("/admin/users/")) {
                handleDeleteUser(exchange, path);

            } else if ("GET".equalsIgnoreCase(method) && path.endsWith("/admin/auctions")) {
                handleGetAuctions(exchange);

            } else if ("POST".equalsIgnoreCase(method)
                    && path.contains("/admin/auctions/")
                    && path.endsWith("/cancel")) {
                handleCancelAuction(exchange, path);

            } else {
                sendJson(exchange, 404, Map.of("error", "Not Found"));
            }

        } catch (SecurityException e) {
            sendJson(exchange, 403, Map.of("error", e.getMessage()));
        } catch (Exception e) {
            sendJson(exchange, 400, Map.of("error", e.getMessage()));
        }
    }

    private void handleGetUsers(HttpExchange exchange) throws Exception {
        validateAdmin(exchange);
        sendJson(exchange, 200, userService.getAllUsers());
    }

    private void handleGetAuctions(HttpExchange exchange) throws Exception {
        validateAdmin(exchange);
        sendJson(exchange, 200, auctionService.getAllAuctions());
    }

    private void handleDeleteUser(HttpExchange exchange, String path) throws Exception {
        validateAdmin(exchange);
        String userId = path.substring(path.lastIndexOf('/') + 1);

        if (userId.isBlank()) {
            sendJson(exchange, 400, Map.of("error", "Missing user id."));
            return;
        }

        validateAdmin(exchange);

        userService.deactivateUser(userId);
        sendJson(exchange, 200, Map.of("message", "User deactivated successfully."));
    }

    private void handleCancelAuction(HttpExchange exchange, String path) throws Exception {
        String cleanPath = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        String withoutCancel = cleanPath.substring(0, cleanPath.lastIndexOf("/cancel"));
        String auctionId = withoutCancel.substring(withoutCancel.lastIndexOf('/') + 1);

        if (auctionId.isBlank()) {
            sendJson(exchange, 400, Map.of("error", "Missing auction id."));
            return;
        }
        validateAdmin(exchange);

        auctionService.cancelAuction(auctionId);
        sendJson(exchange, 200, Map.of("message", "Auction cancelled successfully."));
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

    private String resolveAdminId(HttpExchange exchange) {
        return getQueryParam(
                exchange.getRequestURI().getQuery(),
                "adminId"
        );
    }

    private void validateAdmin(HttpExchange exchange) throws Exception {
        String adminId = resolveAdminId(exchange);
        userService.validateAdmin(adminId);
    }

    private void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
        String json = toJsonSafely(body);
        sendResponse(exchange, status, json);
    }

    private String toJsonSafely(Object object) {
        try {
            return JsonUtil.toJson(object);
        } catch (Exception e) {
            String message = e.getMessage() == null ? "JSON serialization error" : e.getMessage();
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

    private void addCorsHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, DELETE, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }
}