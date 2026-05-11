package service;

import com.fasterxml.jackson.databind.ObjectMapper;
import model.UserModel;
import util.ClientConfig;
import util.ClientJsonUtil;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Singleton HTTP client giao tiáº¿p vá»›i REST server. */
public class ApiClient {

    private static final String BASE_URL = resolveBaseUrl();
    private static ApiClient instance;

    /**
     * Resolve BASE_URL from multiple sources:
     * 1. System property: api.base.url (highest priority)
     * 2. Environment variable: API_BASE_URL
     * 3. Default: http://localhost:8080/api
     */
    private static String resolveBaseUrl() {
        String url = ClientConfig.get("api.base.url", "http://localhost:8080/api");
        // Trim trailing slash
        url = url.replaceAll("/+$", "");
        System.out.println("[ApiClient] BASE_URL = " + url);
        return url;
    }

    private final HttpClient httpClient;
    private final ObjectMapper mapper = new ObjectMapper();
    private String authToken;

    private ApiClient() {
        httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public static synchronized ApiClient getInstance() {
        if (instance == null) {
            instance = new ApiClient();
        }
        return instance;
    }

    public UserModel login(String username, String password) throws Exception {
        String body = mapper.writeValueAsString(
                Map.of("username", username, "password", password)
        );
        String response = post("/users/login", body);
        var node = mapper.readTree(response);
        authToken = node.has("token") ? node.get("token").asText() : "dummy-token";
        return ClientJsonUtil.fromJson(response, UserModel.class);
    }

    public void register(String username, String password, String email, String role) throws Exception {
        List<String> roles = new ArrayList<>();
        String normalizedRole = role == null || role.isBlank() ? "BIDDER" : role.trim().toUpperCase();

        if ("SELLER".equals(normalizedRole) || "BIDDER_SELLER".equals(normalizedRole)) {
            roles.add("BIDDER");
            roles.add("SELLER");
        } else {
            roles.add("BIDDER");
        }

        String body = mapper.writeValueAsString(Map.of(
                "username", username,
                "password", password,
                "email", email,
                "roles", roles,
                "role", roles.contains("SELLER") ? "SELLER" : "BIDDER"
        ));

        post("/users/register", body);
    }

    public UserModel becomeSeller(String userId) throws Exception {
        String response = post("/users/" + userId + "/roles/seller", "{}");
        return ClientJsonUtil.fromJson(response, UserModel.class);
    }

    public void logout() {
        authToken = null;
    }

    public List<UserModel> getAllUsers() throws Exception {
        String response = get("/users");
        return ClientJsonUtil.fromJsonList(response, UserModel.class);
    }

    public void deleteUser(String userId) throws Exception {
        delete("/users/" + userId);
    }

    public String get(String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + path))
                .header("Authorization", "Bearer " + safeToken())
                .GET()
                .build();
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        checkStatus(resp);
        return resp.body();
    }

    public String post(String path, String jsonBody) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + path))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + safeToken())
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        checkStatus(resp);
        return resp.body();
    }

    public String put(String path, String jsonBody) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + path))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + safeToken())
                .PUT(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        checkStatus(resp);
        return resp.body();
    }

    public void delete(String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + path))
                .header("Authorization", "Bearer " + safeToken())
                .DELETE()
                .build();
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        checkStatus(resp);
    }

    private String safeToken() {
        return authToken == null ? "" : authToken;
    }

    private void checkStatus(HttpResponse<String> resp) throws Exception {
        if (resp.statusCode() >= 400) {
            try {
                var node = mapper.readTree(resp.body());
                if (node.has("error")) {
                    throw new RuntimeException(node.get("error").asText());
                }
                if (node.has("message")) {
                    throw new RuntimeException(node.get("message").asText());
                }
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception ignored) {
            }
            throw new RuntimeException(resp.body());
        }
    }

    public String getAuthToken() {
        return authToken;
    }

    public String getBidsByUser(String userId) throws Exception {
        return get("/bids/user/" + userId);
    }

    public String payAuction(String auctionId, String payerId) throws Exception {
        String body = mapper.writeValueAsString(Map.of(
                "payerId", payerId
        ));
        return post("/auctions/" + auctionId + "/pay", body);
    }
}
