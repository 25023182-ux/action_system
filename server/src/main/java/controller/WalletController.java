package controller;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import model.wallet.WalletSnapshot;
import model.wallet.WalletTransaction;
import service.WalletService;
import util.JsonUtil;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

public class WalletController implements HttpHandler {

    private final WalletService walletService =
            new WalletService();

    @Override
    public void handle(HttpExchange exchange)
            throws IOException {

        try {

            String method =
                    exchange.getRequestMethod();

            String path =
                    exchange.getRequestURI().getPath();

            // GET /api/wallet/{userId}
            if ("GET".equalsIgnoreCase(method)
                    && path.matches(".*/transactions$")) {

                handleGetTransactions(exchange);
                return;
            }

            // GET /api/wallet/{userId}
            if ("GET".equalsIgnoreCase(method)) {

                handleGetWallet(exchange);
                return;
            }

            // POST /api/wallet/deposit
            if ("POST".equalsIgnoreCase(method)
                    && path.endsWith("/deposit")) {

                handleDeposit(exchange);
                return;
            }

            sendJson(
                    exchange,
                    404,
                    Map.of("message", "Endpoint not found")
            );

        } catch (Exception e) {

            e.printStackTrace();

            sendJson(
                    exchange,
                    500,
                    Map.of(
                            "message",
                            e.getMessage()
                    )
            );
        }
    }

    /**
     * Lấy thông tin ví
     */
    private void handleGetWallet(
            HttpExchange exchange
    ) throws IOException, SQLException {

        String path =
                exchange.getRequestURI().getPath();

        String[] parts = path.split("/");

        String userId =
                parts[parts.length - 1];

        WalletSnapshot snapshot =
                walletService.getWallet(userId);

        sendJson(exchange, 200, snapshot);
    }

    /**
     * Lấy lịch sử giao dịch ví
     */
    private void handleGetTransactions(
            HttpExchange exchange
    ) throws IOException, SQLException {

        String path =
                exchange.getRequestURI().getPath();

        String[] parts = path.split("/");

        String userId =
                parts[parts.length - 2];

        List<WalletTransaction> list =
                walletService.getHistory(userId);

        sendJson(exchange, 200, list);
    }

    /**
     * Nạp tiền demo
     */
    private void handleDeposit(
            HttpExchange exchange
    ) throws IOException, SQLException {

        String body =
                new String(
                        exchange.getRequestBody()
                                .readAllBytes(),
                        StandardCharsets.UTF_8
                );

        Map<?, ?> map =
                JsonUtil.fromJson(body, Map.class);

        String userId =
                String.valueOf(map.get("userId"));

        double amount =
                Double.parseDouble(
                        String.valueOf(
                                map.get("amount")
                        )
                );

        walletService.deposit(
                userId,
                amount,
                "Demo wallet deposit"
        );

        sendJson(
                exchange,
                200,
                Map.of(
                        "message",
                        "Deposit successful"
                )
        );
    }

    /**
     * Trả JSON response
     */
    private void sendJson(
            HttpExchange exchange,
            int status,
            Object body
    ) throws IOException {

        String json =
                JsonUtil.toJson(body);

        byte[] bytes =
                json.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders()
                .set(
                        "Content-Type",
                        "application/json"
                );

        exchange.sendResponseHeaders(
                status,
                bytes.length
        );

        exchange.getResponseBody()
                .write(bytes);

        exchange.close();
    }
}