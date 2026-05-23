package controller;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import model.AuctionModel;
import model.BidModel;
import service.ClientBiddingService;
import service.RealtimeClient;
import util.AlertUtil;
import util.WindowUtil;

import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class ClientBidController {

    private static final int WINDOW_WIDTH = 1200;
    private static final int WINDOW_HEIGHT = 760;
    private static final String STYLE_CSS = "/css/style.css";

    @FXML private Label lblItemName;
    @FXML private Label lblCurrentPrice;
    @FXML private Label lblLeader;
    @FXML private Label lblTimeLeft;

    @FXML private TextField bidAmountField;
    @FXML private TextField maxBidField;
    @FXML private TextField incrementField;

    @FXML private VBox bidHistoryList;

    private AuctionModel auction;

    private final ClientBiddingService clientBiddingService = new ClientBiddingService();
    private final NumberFormat currencyFormat = NumberFormat.getInstance(new Locale("vi", "VN"));
    private final DateTimeFormatter outputTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    public void setAuction(AuctionModel auction) {
        this.auction = auction;
        refresh();
        subscribeRealtime();
    }

    private void subscribeRealtime() {
        if (auction == null) {
            return;
        }

        RealtimeClient.getInstance().connect();
        RealtimeClient.getInstance().onBidUpdate(auction.getId(), update ->
                Platform.runLater(() -> {
                    auction.setCurrentPrice(update.currentPrice());
                    auction.setCurrentWinner(update.currentWinner());
                    refresh();
                })
        );
    }

    private void refresh() {
        if (auction == null) {
            return;
        }

        lblItemName.setText(safe(auction.getItemName(), "Sản phẩm đấu giá"));
        lblCurrentPrice.setText(formatCurrency(auction.getCurrentPrice()));

        lblLeader.setText(
                auction.getCurrentWinner() != null && !auction.getCurrentWinner().isBlank()
                        ? auction.getCurrentWinner()
                        : "Chưa có người giữ giá"
        );

        if (lblTimeLeft != null) {
            lblTimeLeft.setText(safe(auction.getEndTime(), "-"));
        }

        loadBidHistory();
    }

    private void loadBidHistory() {
        try {
            List<BidModel> history = clientBiddingService.getBidHistory(auction.getId());

            history.sort(
                    Comparator.comparingLong(BidModel::getTimestampEpoch)
                            .reversed()
            );

            renderBidHistory(history);
        } catch (Exception e) {
            AlertUtil.showError("Lỗi tải dữ liệu", readableError(e));
        }
    }

    private void renderBidHistory(List<BidModel> history) {
        bidHistoryList.getChildren().clear();

        if (history == null || history.isEmpty()) {
            VBox emptyBox = new VBox(8);
            emptyBox.setAlignment(Pos.CENTER);
            emptyBox.setMinHeight(360);
            emptyBox.getStyleClass().add("bid-empty-box");

            Label title = new Label("Chưa có lượt đặt giá");
            title.getStyleClass().add("section-title-small");

            Label subtitle = new Label("Hãy là người đầu tiên tham gia phiên đấu giá này.");
            subtitle.getStyleClass().add("hint-text");

            emptyBox.getChildren().addAll(title, subtitle);
            bidHistoryList.getChildren().add(emptyBox);
            return;
        }

        for (int i = 0; i < history.size(); i++) {
            BidModel bid = history.get(i);
            bidHistoryList.getChildren().add(createBidRow(bid, i));
        }
    }

    private HBox createBidRow(BidModel bid, int index) {
        HBox row = new HBox(12);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("bid-history-row");

        if (index == 0) {
            row.getStyleClass().add("bid-history-row-latest");
        }

        Label bidder = new Label(safe(bid.getBidderUsername(), "-"));
        bidder.getStyleClass().add("bid-history-bidder");
        bidder.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(bidder, Priority.ALWAYS);

        Label amount = new Label(formatCurrency(bid.getAmount()));
        amount.getStyleClass().add("bid-history-amount");
        amount.setPrefWidth(190);

        Label time = new Label(formatTime(bid.getTimestamp()));
        time.getStyleClass().add("bid-history-time");
        time.setPrefWidth(220);

        Label status = new Label("✓ Hợp lệ");
        status.getStyleClass().add("bid-history-status");
        status.setPrefWidth(140);

        row.getChildren().addAll(bidder, amount, time, status);
        return row;
    }

    @FXML
    private void handlePlaceBid() {
        if (SessionContext.getCurrentUser() == null) {
            if (AlertUtil.showLoginRequired()) {
                handleBackToLogin();
            }
            return;
        }

        String raw = bidAmountField.getText() == null ? "" : bidAmountField.getText().trim();

        if (raw.isEmpty()) {
            AlertUtil.showWarning("Vui lòng nhập số tiền muốn đặt.");
            return;
        }

        try {
            double amount = parseMoney(raw);

            if (amount <= auction.getCurrentPrice()) {
                AlertUtil.showError("Giá đặt chưa hợp lệ", "Giá đặt phải cao hơn giá hiện tại.");
                return;
            }

            clientBiddingService.placeBid(
                    auction.getId(),
                    SessionContext.getCurrentUser().getId(),
                    amount
            );

            bidAmountField.clear();
            AlertUtil.showSuccess("Đặt giá thành công.");
            refresh();
        } catch (NumberFormatException e) {
            AlertUtil.showError("Dữ liệu không hợp lệ", "Vui lòng nhập số tiền hợp lệ.");
        } catch (Exception e) {
            AlertUtil.showError("Đặt giá thất bại", readableError(e));
        }
    }

    @FXML
    private void handleSetAutoBid() {
        if (SessionContext.getCurrentUser() == null) {
            boolean shouldLogin = AlertUtil.showLoginRequired();

            if (shouldLogin) {
                handleBackToLogin();
            }

            return;
        }

        String rawMaxBid = maxBidField.getText() == null ? "" : maxBidField.getText().trim();
        String rawIncrement = incrementField.getText() == null ? "" : incrementField.getText().trim();

        if (rawMaxBid.isEmpty() || rawIncrement.isEmpty()) {
            AlertUtil.showWarning("Vui lòng nhập giá tối đa và bước giá.");
            return;
        }

        try {
            double maxBid = parseMoney(rawMaxBid);
            double increment = parseMoney(rawIncrement);

            if (maxBid <= auction.getCurrentPrice()) {
                AlertUtil.showError("Auto-Bid chưa hợp lệ", "Giá tối đa phải cao hơn giá hiện tại.");
                return;
            }

            if (increment <= 0) {
                AlertUtil.showError("Auto-Bid chưa hợp lệ", "Bước giá phải lớn hơn 0.");
                return;
            }

            clientBiddingService.setAutoBid(
                    auction.getId(),
                    SessionContext.getCurrentUser().getId(),
                    maxBid,
                    increment
            );

            AlertUtil.showSuccess("Đã kích hoạt Auto-Bid thành công.");
            maxBidField.clear();
            incrementField.clear();
            refresh();
        } catch (NumberFormatException e) {
            AlertUtil.showError("Dữ liệu không hợp lệ", "Vui lòng nhập số hợp lệ cho Auto-Bid.");
        } catch (Exception e) {
            AlertUtil.showError("Auto-Bid thất bại", readableError(e));
        }
    }

    @FXML
    private void handleBack() throws Exception {
        if (auction != null) {
            RealtimeClient.getInstance().removeBidUpdateListener(auction.getId());
        }

        FXMLLoader loader = createLoader("/fxml/auction-detail.fxml");
        Parent root = loader.load();

        AuctionDetailController controller = loader.getController();
        controller.setAuction(auction);

        applyScene(root, "Chi tiết phiên đấu giá");
    }

    @FXML
    private void handleViewBidChart() {
        if (auction == null) {
            AlertUtil.showError("Lỗi", "Chưa có phiên đấu giá.");
            return;
        }

        try {
            FXMLLoader loader = createLoader("/fxml/bid-chart.fxml");
            Parent root = loader.load();

            BidChartController controller = loader.getController();
            controller.setAuction(auction);

            applyScene(root, "Biểu đồ giá");
        } catch (Exception e) {
            AlertUtil.showError("Biểu đồ giá", "Không thể mở biểu đồ: " + readableError(e));
        }
    }

    private FXMLLoader createLoader(String fxmlPath) {
        FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
        loader.setCharset(StandardCharsets.UTF_8);
        return loader;
    }

    private void applyScene(Parent root, String title) {
        Scene scene = new Scene(root, WINDOW_WIDTH, WINDOW_HEIGHT);

        var css = getClass().getResource(STYLE_CSS);
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }

        Stage stage = (Stage) lblItemName.getScene().getWindow();
        stage.setTitle("AuctionHub - " + title);
        stage.setScene(scene);
        stage.show();
        WindowUtil.fitToScreen(stage);
    }

    private double parseMoney(String raw) {
        String normalized = raw
                .replace("VND", "")
                .replace("vnd", "")
                .replace("vnđ", "")
                .replace("VNĐ", "")
                .replace("đ", "")
                .replace("Đ", "")
                .replace("₫", "")
                .replace(".", "")
                .replace(",", "")
                .replace(" ", "")
                .trim();

        return Double.parseDouble(normalized);
    }

    private String formatCurrency(double value) {
        return currencyFormat.format(value) + " VND";
    }

    private String formatTime(String raw) {
        if (raw == null || raw.isBlank()) {
            return "-";
        }

        try {
            return LocalDateTime.parse(raw).format(outputTimeFormatter);
        } catch (Exception e) {
            return raw.replace("T", " ");
        }
    }

    private String safe(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private void handleBackToLogin() {
        try {
            FXMLLoader loader = createLoader("/fxml/login.fxml");
            Parent root = loader.load();

            applyScene(root, "Đăng nhập");
        } catch (Exception e) {
            AlertUtil.showError("Điều hướng thất bại", readableError(e));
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
}