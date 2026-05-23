package controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.stage.Stage;
import model.AuctionModel;
import service.ApiClient;
import util.AlertUtil;
import util.WindowUtil;

import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class BidHistoryController {

    private static final int WINDOW_WIDTH = 1200;
    private static final int WINDOW_HEIGHT = 760;
    private static final String HOME_FXML = "/fxml/auction-list.fxml";
    private static final String STYLE_CSS = "/css/style.css";

    @FXML private Label subtitleLabel;
    @FXML private Label itemNameLabel;
    @FXML private Label currentPriceLabel;
    @FXML private Label totalBidLabel;
    @FXML private Label statusLabel;

    @FXML private TableView<BidHistoryRow> bidTable;
    @FXML private TableColumn<BidHistoryRow, String> bidderColumn;
    @FXML private TableColumn<BidHistoryRow, String> amountColumn;
    @FXML private TableColumn<BidHistoryRow, String> timeColumn;
    @FXML private TableColumn<BidHistoryRow, String> statusColumn;

    private final ObservableList<BidHistoryRow> rows = FXCollections.observableArrayList();
    private final ApiClient apiClient = ApiClient.getInstance();
    private final ObjectMapper mapper = new ObjectMapper();

    private AuctionModel auction;
    private String currentUserId;
    private boolean myBidHistoryMode = false;
    private boolean fromAuctionDetail = false;

    @FXML
    public void initialize() {
        setupTable();
    }

    private void setupTable() {
        bidderColumn.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().bidder()));
        amountColumn.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().amount()));
        timeColumn.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().time()));
        statusColumn.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().status()));

        bidTable.setItems(rows);
    }

    public void setAuction(AuctionModel auction) {
        this.auction = auction;
        this.currentUserId = null;
        this.myBidHistoryMode = false;
        this.fromAuctionDetail = true;

        if (auction == null) {
            renderEmptyAuction();
            return;
        }

        itemNameLabel.setText(safe(auction.getItemName(), "Phiên đấu giá"));
        currentPriceLabel.setText(formatCurrency(auction.getCurrentPrice()));
        statusLabel.setText(displayAuctionStatus(auction.getStatus()));
        subtitleLabel.setText("Phiên: " + safe(auction.getId(), "-"));

        loadBidHistory();
    }

    public void setCurrentUser(String userId) {
        this.currentUserId = userId;
        this.auction = null;
        this.myBidHistoryMode = true;
        this.fromAuctionDetail = false;

        hideAuctionSummary();

        subtitleLabel.setText("Lịch sử đặt giá của tôi");
        statusLabel.setText("Lịch sử cá nhân");
        itemNameLabel.setText("Lịch sử đặt giá của tôi");
        currentPriceLabel.setText(formatCurrency(0));
        totalBidLabel.setText("0");

        loadBidHistory();
    }

    public void setGuestHistory() {
        this.currentUserId = null;
        this.auction = null;
        this.myBidHistoryMode = true;
        this.fromAuctionDetail = false;

        hideAuctionSummary();

        rows.clear();

        subtitleLabel.setText("Lịch sử đặt giá của tôi");
        statusLabel.setText("Chưa đăng nhập");
        itemNameLabel.setText("Lịch sử đặt giá của tôi");
        currentPriceLabel.setText(formatCurrency(0));
        totalBidLabel.setText("0");
    }

    private void renderEmptyAuction() {
        rows.clear();

        itemNameLabel.setText("Phiên đấu giá");
        currentPriceLabel.setText(formatCurrency(0));
        statusLabel.setText("Chưa có dữ liệu");
        subtitleLabel.setText("Phiên: -");
        totalBidLabel.setText("0");
    }

    @FXML
    private void handleRefresh() {
        loadBidHistory();
    }

    @FXML
    private void handleBack() {
        if (fromAuctionDetail && auction != null) {
            navigateToAuctionDetail();
            return;
        }

        navigateToHome();
    }

    private void navigateToAuctionDetail() {
        try {
            if (auction == null || auction.getId() == null || auction.getId().isBlank()) {
                showError("Dữ liệu phiên không hợp lệ", "Không thể quay lại chi tiết phiên đấu giá.");
                navigateToHome();
                return;
            }

            FXMLLoader loader = createLoader("/fxml/auction-detail.fxml");
            Parent root = loader.load();

            AuctionDetailController controller = loader.getController();
            controller.setAuction(auction);

            Scene scene = new Scene(root, WINDOW_WIDTH, WINDOW_HEIGHT);
            addStylesheet(scene);

            Stage stage = (Stage) bidTable.getScene().getWindow();
            stage.setTitle("AuctionHub - Chi tiết phiên đấu giá");
            stage.setScene(scene);
            stage.show();
            WindowUtil.fitToScreen(stage);
        } catch (Exception e) {
            showError("Không thể quay lại phiên đấu giá", readableError(e));
        }
    }

    private void navigateToHome() {
        try {
            FXMLLoader loader = createLoader(HOME_FXML);
            Parent root = loader.load();

            Scene scene = new Scene(root, WINDOW_WIDTH, WINDOW_HEIGHT);
            addStylesheet(scene);

            Stage stage = (Stage) bidTable.getScene().getWindow();
            stage.setTitle("AuctionHub - Trang chủ");
            stage.setScene(scene);
            stage.show();
            WindowUtil.fitToScreen(stage);
        } catch (Exception e) {
            showError("Không thể quay lại", readableError(e));
        }
    }

    private FXMLLoader createLoader(String fxmlPath) {
        FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
        loader.setCharset(StandardCharsets.UTF_8);
        return loader;
    }

    private void addStylesheet(Scene scene) {
        var css = getClass().getResource(STYLE_CSS);

        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }
    }

    private void hideAuctionSummary() {
        try {
            var summaryNode = itemNameLabel.getParent().getParent();
            summaryNode.setVisible(false);
            summaryNode.setManaged(false);
        } catch (Exception ignored) {
        }
    }

    private void loadBidHistory() {
        rows.clear();

        if (myBidHistoryMode) {
            loadMyBidHistory();
        } else {
            loadAuctionBidHistory();
        }
    }

    private void loadMyBidHistory() {
        if (currentUserId == null || currentUserId.isBlank()) {
            totalBidLabel.setText("0");
            return;
        }

        try {
            String response = apiClient.getBidsByUser(currentUserId);
            readRowsFromResponse(response, true);
            totalBidLabel.setText(String.valueOf(rows.size()));

            if (rows.isEmpty()) {
                showInfo("Lịch sử đặt giá", "Bạn chưa đặt giá phiên nào.");
            }
        } catch (Exception e) {
            totalBidLabel.setText("0");
            showError(
                    "Chưa tải được lịch sử đặt giá",
                    "Không thể lấy lịch sử đặt giá của bạn.\n" + readableError(e)
            );
        }
    }

    private void loadAuctionBidHistory() {
        if (auction == null || auction.getId() == null || auction.getId().isBlank()) {
            totalBidLabel.setText("0");
            return;
        }

        try {
            String response = tryGetBidHistory(auction.getId());
            readRowsFromResponse(response, false);
            totalBidLabel.setText(String.valueOf(rows.size()));
        } catch (Exception e) {
            totalBidLabel.setText("0");
            showError(
                    "Chưa tải được lịch sử đặt giá",
                    "Server có thể chưa có API lịch sử đặt giá cho phiên này.\n" + readableError(e)
            );
        }
    }

    private void readRowsFromResponse(String response, boolean myBidsMode) throws Exception {
        JsonNode root = mapper.readTree(response);

        if (root.isArray()) {
            addRows(root, myBidsMode);
            return;
        }

        if (root.has("data") && root.get("data").isArray()) {
            addRows(root.get("data"), myBidsMode);
        }
    }

    private void addRows(JsonNode arrayNode, boolean myBidsMode) {
        for (JsonNode node : arrayNode) {
            BidHistoryRow row = myBidsMode ? parseMyBidRow(node) : parseAuctionBidRow(node);
            rows.add(row);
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

    private BidHistoryRow parseAuctionBidRow(JsonNode node) {
        String bidder = firstText(node, "bidderUsername", "bidder", "username", "bidderId", "userId", "currentWinner");
        String amountRaw = firstText(node, "amount", "bidAmount", "price", "currentPrice");
        String timeRaw = firstText(node, "createdAt", "created_at", "bidTime", "time", "timestamp");
        String statusRaw = firstText(node, "status");

        double amount = parseAmount(amountRaw);

        return new BidHistoryRow(
                safe(bidder, "-"),
                amount > 0 ? formatCurrency(amount) : safe(amountRaw, "-"),
                formatTime(timeRaw),
                displayBidStatus(statusRaw)
        );
    }

    private BidHistoryRow parseMyBidRow(JsonNode node) {
        String itemName = firstText(node, "itemName", "item", "name");
        String auctionId = firstText(node, "auctionId", "id");
        String amountRaw = firstText(node, "amount", "bidAmount", "price", "currentPrice");
        String timeRaw = firstText(node, "createdAt", "created_at", "bidTime", "time", "timestamp");
        String statusRaw = firstText(node, "status");

        double amount = parseAmount(amountRaw);
        String target = safe(itemName, "-") + " (" + safe(auctionId, "?") + ")";

        return new BidHistoryRow(
                target,
                amount > 0 ? formatCurrency(amount) : safe(amountRaw, "-"),
                formatTime(timeRaw),
                displayBidStatus(statusRaw)
        );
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

    private String formatCurrency(double value) {
        NumberFormat format = NumberFormat.getInstance(new Locale("vi", "VN"));
        return format.format(value) + " VND";
    }

    private String formatTime(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Chưa cập nhật";
        }

        try {
            return LocalDateTime
                    .parse(raw)
                    .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
        } catch (Exception e) {
            return raw;
        }
    }

    private String displayAuctionStatus(String status) {
        if (status == null || status.isBlank()) {
            return "Không xác định";
        }

        return switch (status.trim().toUpperCase(Locale.ROOT)) {
            case "LIVE", "RUNNING" -> "Đang diễn ra";
            case "OPEN", "UPCOMING" -> "Sắp mở";
            case "ENDED", "FINISHED" -> "Đã kết thúc";
            case "PAID" -> "Đã thanh toán";
            case "CANCELED", "CANCELLED" -> "Đã hủy";
            default -> status;
        };
    }

    private String displayBidStatus(String status) {
        if (status == null || status.isBlank()) {
            return "Hợp lệ";
        }

        String normalized = status.trim().toUpperCase(Locale.ROOT);

        return switch (normalized) {
            case "VALID", "ACCEPTED", "SUCCESS", "OK" -> "Hợp lệ";
            case "WINNING", "HIGHEST" -> "Đang dẫn đầu";
            case "OUTBID" -> "Đã bị vượt";
            case "REJECTED", "FAILED", "INVALID" -> "Không hợp lệ";
            case "CANCELED", "CANCELLED" -> "Đã hủy";
            default -> "Hợp lệ";
        };
    }

    private String safe(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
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
        AlertUtil.showError(
                title,
                message == null || message.isBlank() ? "Có lỗi xảy ra." : message
        );
    }

    private void showInfo(String title, String message) {
        AlertUtil.showInfo(title, message);
    }

    public record BidHistoryRow(
            String bidder,
            String amount,
            String time,
            String status
    ) {
    }
}