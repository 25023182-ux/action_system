package controller;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import enums.Role;
import service.UserService;
import util.JsonUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class UserController implements HttpHandler {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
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
            if ("POST".equalsIgnoreCase(method) && path.endsWith("/users/login")) {
                handleLogin(exchange);
            } else if ("POST".equalsIgnoreCase(method) && path.endsWith("/users/register")) {
                handleRegister(exchange);
            } else if ("POST".equalsIgnoreCase(method)
                    && path.contains("/users/")
                    && path.endsWith("/roles/seller")) {
                handleBecomeSeller(exchange, path);
            } else if ("GET".equalsIgnoreCase(method) && path.endsWith("/users")) {
                handleGetUsers(exchange);
            } else if ("DELETE".equalsIgnoreCase(method) && path.contains("/users/")) {
                handleDeactivateUser(exchange, path);
            } else {
                sendJson(exchange, 404, Map.of("error", "Not Found"));
            }
        } catch (SecurityException e) {
            sendJson(exchange, 403, Map.of("error", readableError(e)));
        } catch (Exception e) {
            sendJson(exchange, 400, Map.of("error", readableError(e)));
        }
    }

    @SuppressWarnings("unchecked")
    private void handleLogin(HttpExchange exchange) throws Exception {
        String body = readBody(exchange);
        Map<String, Object> req = JsonUtil.fromJson(body, Map.class);

        String username = getString(req, "username");
        String password = getString(req, "password");

        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Missing username.");
        }

        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Missing password.");
        }

        sendJson(exchange, 200, userService.login(username, password));
    }

    @SuppressWarnings("unchecked")
    private void handleRegister(HttpExchange exchange) throws Exception {
        String body = readBody(exchange);
        Map<String, Object> req = JsonUtil.fromJson(body, Map.class);

        String username = getString(req, "username");
        String password = getString(req, "password");
        String email = getString(req, "email");
        String extraParam = getString(req, "extraParam");

        List<Role> roles = parseRoles(req);

        if (roles.contains(Role.ADMIN)) {
            throw new SecurityException("Không được đăng ký tài khoản ADMIN.");
        }

        sendJson(exchange, 201, userService.register(
                username,
                password,
                email == null || email.isBlank() ? username + "@auction.local" : email,
                roles,
                extraParam,
                false
        ));
    }

    private void handleBecomeSeller(HttpExchange exchange, String path) throws Exception {
        String cleanPath = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        String withoutSuffix = cleanPath.substring(0, cleanPath.lastIndexOf("/roles/seller"));
        String userId = withoutSuffix.substring(withoutSuffix.lastIndexOf('/') + 1);

        if (userId.isBlank()) {
            sendJson(exchange, 400, Map.of("error", "Missing user id."));
            return;
        }

        sendJson(exchange, 200, userService.becomeSeller(userId));
    }

    private void handleGetUsers(HttpExchange exchange) throws Exception {
        validateAdmin(exchange);
        sendJson(exchange, 200, userService.getAllUsers());
    }

    private void handleDeactivateUser(HttpExchange exchange, String path) throws Exception {
        String userId = path.substring(path.lastIndexOf('/') + 1);

        if (userId.isBlank() || "users".equals(userId)) {
            sendJson(exchange, 400, Map.of("error", "Missing user id."));
            return;
        }
        validateAdmin(exchange);


        userService.deactivateUser(userId);
        sendJson(exchange, 200, Map.of("message", "User deactivated successfully."));
    }

    private List<Role> parseRoles(Map<String, Object> req) {
        List<Role> roles = new ArrayList<>();

        Object rolesValue = req.get("roles");
        if (rolesValue instanceof Iterable<?> iterable) {
            for (Object value : iterable) {
                Role role = parseRole(value == null ? null : String.valueOf(value));
                if (role != null && !roles.contains(role)) {
                    roles.add(role);
                }
            }
        }

        String roleText = getString(req, "role");
        Role role = parseRole(roleText);
        if (role != null && !roles.contains(role)) {
            roles.add(role);
        }

        if (roles.isEmpty()) {
            roles.add(Role.BIDDER);
        }

        if (roles.contains(Role.SELLER) && !roles.contains(Role.BIDDER)) {
            roles.add(Role.BIDDER);
        }

        return roles;
    }

    private Role parseRole(String roleText) {
        if (roleText == null || roleText.isBlank()) {
            return null;
        }

        String normalized = roleText.trim().toUpperCase();
        if ("BIDDER_SELLER".equals(normalized) || "SELLER_BIDDER".equals(normalized)) {
            return Role.SELLER;
        }

        try {
            return Role.valueOf(normalized);
        } catch (Exception e) {
            return null;
        }
    }

    private String getString(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private String readBody(HttpExchange exchange) throws IOException {
        try (InputStream inputStream = exchange.getRequestBody()) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        }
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
            return "Có lỗi xảy ra.";
        }

        Throwable current = e;

        while (current != null) {

            if (current.getMessage() != null
                    && !current.getMessage().isBlank()) {

                return current.getMessage();
            }

            current = current.getCause();
        }

        return "Có lỗi xảy ra.";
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
