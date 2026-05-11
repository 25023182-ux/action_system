package controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import model.AuctionModel;
import service.ApiClient;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

public class BidChartController {

    private static final int WINDOW_WIDTH = 1200;
    private static final int WINDOW_HEIGHT = 760;
    private static final String STYLE_CSS = "/css/style.css";

    @FXML private LineChart<Number, Number> priceChart;
    @FXML private NumberAxis xAxis;
    @FXML private NumberAxis yAxis;
    @FXML private Label noBidsLabel;
    @FXML private Button backButton;

    private final ApiClient apiClient = ApiClient.getInstance();
    private final ObjectMapper mapper = new ObjectMapper();

    private String auctionId;
    private AuctionModel auction;
    private XYChart.Series<Number, Number> priceSeries;
    private long startTimeMillis = 0;

    @FXML
    public void initialize() {
        setupChart();

        if (noBidsLabel != null) {
            noBidsLabel.setText("Chưa có dữ liệu đặt giá.");
        }

        if (backButton != null) {
            backButton.setOnAction(e -> handleBack());
        }
    }

    private void setupChart() {
        if (priceChart == null) {
            return;
        }

        priceSeries = new XYChart.Series<>();
        priceSeries.setName("Mức giá");

        priceChart.setTitle("Biểu đồ giá theo thời gian");
        priceChart.setAnimated(true);
        priceChart.setLegendVisible(true);
        priceChart.getData().setAll(priceSeries);

        if (xAxis != null) {
            xAxis.setLabel("Thời gian từ lượt bid đầu tiên (giây)");
            xAxis.setForceZeroInRange(false);
        }

        if (yAxis != null) {
            yAxis.setLabel("Số tiền (VND)");
            yAxis.setForceZeroInRange(false);
        }
    }

    public void setAuction(AuctionModel auction) {
        this.auction = auction;

        if (auction == null || auction.getId() == null || auction.getId().isBlank()) {
            this.auctionId = null;
            showNoDataMessage();
            return;
        }

        this.auctionId = auction.getId();
        loadChart();
    }

    public void setAuctionId(String auctionId) {
        this.auctionId = auctionId;
        loadChart();
    }

    @FXML
    private void handleBack() {
        try {
            if (auction != null) {
                FXMLLoader loader = createLoader("/fxml/auction-detail.fxml");
                Parent root = loader.load();

                AuctionDetailController controller = loader.getController();
                controller.setAuction(auction);

                applyScene(root, "Chi tiết phiên đấu giá");
                return;
            }

            navigateToHome();
        } catch (Exception e) {
            showError("Không thể quay lại", readableError(e));
        }
    }

    private void navigateToHome() throws Exception {
        Parent root = loadFXML("/fxml/auction-list.fxml");
        applyScene(root, "Trang chủ");
    }

    private void loadChart() {
        if (auctionId == null || auctionId.isBlank()) {
            showNoDataMessage();
            return;
        }

        try {
            String response = tryGetBidHistory(auctionId);
            JsonNode root = mapper.readTree(response);

            clearChart();

            int bidCount = readBids(root);

            if (bidCount == 0) {
                showNoDataMessage();
            } else {
                showChart();
            }
        } catch (Exception e) {
            showError("Lỗi tải biểu đồ", readableError(e));
            showNoDataMessage();
        }
    }

    private String tryGetBidHistory(String auctionId) throws Exception {
        try {
            return apiClient.get("/bids?auctionId=" + auctionId);
        } catch (Exception ignored) {
        }

        try {
            return apiClient.get("/bids/history?auctionId=" + auctionId);
        } catch (Exception ignored) {
        }

        return apiClient.get("/auctions/" + auctionId + "/bids");
    }

    private int readBids(JsonNode root) {
        if (root == null || root.isNull()) {
            return 0;
        }

        if (root.isArray()) {
            return addArrayToChart(root);
        }

        if (root.has("data") && root.get("data").isArray()) {
            return addArrayToChart(root.get("data"));
        }

        return 0;
    }

    private int addArrayToChart(JsonNode arrayNode) {
        int count = 0;

        for (JsonNode node : arrayNode) {
            if (addBidToChart(node)) {
                count++;
            }
        }

        return count;
    }

    private boolean addBidToChart(JsonNode node) {
        try {
            String amountRaw = firstText(node, "amount", "bidAmount", "price", "currentPrice");
            String timeRaw = firstText(node, "createdAt", "created_at", "bidTime", "time", "timestamp");

            double amount = parseAmount(amountRaw);
            if (amount <= 0) {
                return false;
            }

            long timeMillis = parseTimestamp(timeRaw);
            if (startTimeMillis == 0) {
                startTimeMillis = timeMillis;
            }

            long secondsElapsed = Math.max(0, (timeMillis - startTimeMillis) / 1000);
            priceSeries.getData().add(new XYChart.Data<>(secondsElapsed, amount));

            return true;
        } catch (Exception e) {
            System.err.println("[BidChartController] Không thể thêm bid vào biểu đồ: " + e.getMessage());
            return false;
        }
    }

    public void addNewBid(String amount, String timestamp) {
        Platform.runLater(() -> {
            try {
                double bidAmount = parseAmount(amount);
                if (bidAmount <= 0) {
                    return;
                }

                long timeMillis = parseTimestamp(timestamp);

                if (startTimeMillis == 0) {
                    startTimeMillis = timeMillis;
                }

                long secondsElapsed = Math.max(0, (timeMillis - startTimeMillis) / 1000);
                priceSeries.getData().add(new XYChart.Data<>(secondsElapsed, bidAmount));

                showChart();
            } catch (Exception e) {
                System.err.println("[BidChartController] Không thể thêm bid realtime: " + e.getMessage());
            }
        });
    }

    private void clearChart() {
        startTimeMillis = 0;

        if (priceSeries != null) {
            priceSeries.getData().clear();
        }
    }

    private double parseAmount(String raw) {
        if (raw == null || raw.isBlank()) {
            return 0;
        }

        try {
            return Double.parseDouble(raw.replace(",", "").replace(" ", ""));
        } catch (Exception ignored) {
            return 0;
        }
    }

    private long parseTimestamp(String timeRaw) {
        if (timeRaw == null || timeRaw.isBlank()) {
            return System.currentTimeMillis();
        }

        try {
            LocalDateTime localDateTime = LocalDateTime.parse(timeRaw);
            return localDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (Exception ignored) {
        }

        try {
            return ZonedDateTime.parse(timeRaw).toInstant().toEpochMilli();
        } catch (Exception ignored) {
        }

        return System.currentTimeMillis();
    }

    private void showChart() {
        if (priceChart != null) {
            priceChart.setVisible(true);
            priceChart.setManaged(true);
        }

        if (noBidsLabel != null) {
            noBidsLabel.setVisible(false);
            noBidsLabel.setManaged(false);
        }
    }

    private void showNoDataMessage() {
        if (priceChart != null) {
            priceChart.setVisible(false);
            priceChart.setManaged(false);
        }

        if (noBidsLabel != null) {
            noBidsLabel.setVisible(true);
            noBidsLabel.setManaged(true);
        }
    }

    private String firstText(JsonNode node, String... fields) {
        if (node == null) {
            return "";
        }

        for (String field : fields) {
            JsonNode value = node.get(field);
            if (value != null && !value.isNull()) {
                return value.asText();
            }
        }

        return "";
    }

    private Parent loadFXML(String fxmlPath) throws Exception {
        FXMLLoader loader = createLoader(fxmlPath);
        return loader.load();
    }

    private FXMLLoader createLoader(String fxmlPath) {
        FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
        loader.setCharset(StandardCharsets.UTF_8);
        return loader;
    }

    private void applyScene(Parent root, String title) {
        Scene scene = new Scene(root, WINDOW_WIDTH, WINDOW_HEIGHT);
        addStylesheet(scene);

        Stage stage = (Stage) priceChart.getScene().getWindow();
        stage.setTitle("AuctionHub - " + title);
        stage.setScene(scene);
        stage.show();
    }

    private void addStylesheet(Scene scene) {
        var css = getClass().getResource(STYLE_CSS);
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }
    }

    private String readableError(Exception e) {
        if (e == null) {
            return "Có lỗi xảy ra.";
        }

        if (e.getMessage() != null && !e.getMessage().isBlank()) {
            return e.getMessage();
        }

        return "Có lỗi xảy ra.";
    }

    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setHeaderText(title);
        alert.setContentText(message == null || message.isBlank() ? "Có lỗi xảy ra." : message);
        alert.showAndWait();
    }
}