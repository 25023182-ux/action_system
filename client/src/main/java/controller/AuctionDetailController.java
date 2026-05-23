package controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import model.AuctionModel;
import model.UserModel;
import service.ApiClient;
import service.ClientAuctionService;
import service.RealtimeClient;
import util.AlertUtil;
import util.LocalImageStore;
import util.WindowUtil;

import java.io.File;
import java.io.FileInputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AuctionDetailController {

    private static final int WINDOW_WIDTH = 1200;
    private static final int WINDOW_HEIGHT = 760;
    private static final int AUTO_REFRESH_MILLIS = 30000;
    private static final String STYLE_CSS = "/css/style.css";

    @FXML private Label statusLabel;
    @FXML private ImageView detailImageView;
    @FXML private VBox detailPlaceholderBox;
    @FXML private Label itemIconLabel;
    @FXML private Label itemTypeLabel;
    @FXML private Label itemNameLabel;
    @FXML private Label descriptionLabel;
    @FXML private Label auctionIdLabel;
    @FXML private Label sellerLabel;
    @FXML private Label startTimeLabel;
    @FXML private Label endTimeLabel;
    @FXML private Label currentPriceLabel;
    @FXML private Label winnerLabel;
    @FXML private Label bidCountLabel;
    @FXML private Label realtimeStatusLabel;
    @FXML private TextField bidAmountField;
    @FXML private Button bidButton;

    @FXML private VBox paymentBox;
    @FXML private Label paymentNoticeLabel;
    @FXML private Button paymentButton;

    @FXML private StackPane winnerOverlay;
    @FXML private Label winnerProductLabel;
    @FXML private Label winnerPriceLabel;

    @FXML private StackPane paymentSuccessOverlay;
    @FXML private Label paymentSuccessProductLabel;
    @FXML private Label paymentSuccessPriceLabel;

    private AuctionModel auction;
    private Timeline autoRefreshTimeline;

    private int bidCount = 0;
    private boolean refreshing = false;
    private boolean winnerPopupShown = false;

    private final ApiClient apiClient = ApiClient.getInstance();
    private final ClientAuctionService auctionService = new ClientAuctionService();
    private final ObjectMapper mapper = new ObjectMapper();

    private final DateTimeFormatter inputFormatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    private final DateTimeFormatter displayFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @FXML
    public void initialize() {
        setBidCount(0);
        setBidEnabled(false);
        setPaymentVisible(false);
        hideWinnerPopup();
        hidePaymentSuccessPopup();

        if (realtimeStatusLabel != null) {
            realtimeStatusLabel.setText("Đang chờ dữ liệu phiên đấu giá...");
        }
    }

    public void setAuction(AuctionModel auction) {
        stopAutoRefresh();

        this.auction = auction;
        this.winnerPopupShown = false;

        refreshAuctionFromServer();
        renderAuction();
        loadBidCount();
        connectRealtime();
        startAutoRefresh();
        maybeShowWinnerPopup();
    }

    private void refreshAuctionFromServer() {
        if (!hasAuctionId()) {
            return;
        }

        try {
            AuctionModel latest = auctionService.getAuctionById(auction.getId());

            if (latest != null) {
                this.auction = latest;
            }
        } catch (Exception e) {
            System.err.println("[AuctionDetailController] Không tải được dữ liệu mới nhất: " + readableError(e));
        }
    }

    private void startAutoRefresh() {
        if (!hasAuctionId()) {
            return;
        }

        stopAutoRefresh();

        autoRefreshTimeline = new Timeline(
                new KeyFrame(Duration.millis(AUTO_REFRESH_MILLIS), event -> refreshAuctionSilently())
        );
        autoRefreshTimeline.setCycleCount(Timeline.INDEFINITE);
        autoRefreshTimeline.play();
    }

    private void stopAutoRefresh() {
        if (autoRefreshTimeline != null) {
            autoRefreshTimeline.stop();
            autoRefreshTimeline = null;
        }
    }

    private void refreshAuctionSilently() {
        if (refreshing || !hasAuctionId()) {
            return;
        }

        refreshing = true;

        try {
            refreshAuctionFromServer();
            renderAuction();
            loadBidCount();
            maybeShowWinnerPopup();
            setRealtimeText("Đã đồng bộ dữ liệu mới nhất.");
        } catch (Exception e) {
            renderAuction();
            maybeShowWinnerPopup();
            setRealtimeText("Đang thử đồng bộ lại dữ liệu...");
        } finally {
            refreshing = false;
        }
    }

    private void loadBidCount() {
        if (!hasAuctionId()) {
            setBidCount(0);
            return;
        }

        try {
            String response = getBidHistoryResponse(auction.getId());
            JsonNode root = mapper.readTree(response);
            setBidCount(countBidRows(root));
        } catch (Exception e) {
            setBidCount(0);
            System.err.println("[AuctionDetailController] Không tải được số lượt bid: " + readableError(e));
        }
    }

    private String getBidHistoryResponse(String auctionId) throws Exception {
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

    private int countBidRows(JsonNode root) {
        if (root == null || root.isNull()) {
            return 0;
        }

        if (root.isArray()) {
            return root.size();
        }

        if (root.has("data") && root.get("data").isArray()) {
            return root.get("data").size();
        }

        return 0;
    }

    private void renderAuction() {
        if (auction == null) {
            clearAuctionView();
            return;
        }

        String itemName = safe(auction.getItemName(), "Phiên đấu giá");
        String itemType = safe(auction.getItemType(), "");
        String status = getEffectiveStatus();

        itemNameLabel.setText(itemName);

        if (itemTypeLabel != null) {
            itemTypeLabel.setText("");
            itemTypeLabel.setVisible(false);
            itemTypeLabel.setManaged(false);
        }

        itemIconLabel.setText(pickIcon(itemName, itemType));
        descriptionLabel.setText(safe(auction.getDescription(), "Chưa có mô tả chi tiết cho sản phẩm này."));
        auctionIdLabel.setText(safe(auction.getId(), "-"));
        sellerLabel.setText(safe(auction.getSellerId(), "-"));
        startTimeLabel.setText(formatTime(auction.getStartTime()));
        endTimeLabel.setText(formatTime(auction.getEndTime()));
        statusLabel.setText(displayStatus(status, auction.getStartTime()));
        currentPriceLabel.setText(formatCurrency(auction.getCurrentPrice()));

        renderAuctionImage(itemName, itemType);
        renderWinner(status);
        renderPaymentState(status);
        setBidEnabled("RUNNING".equalsIgnoreCase(status));
    }

    private void clearAuctionView() {
        setBidEnabled(false);
        setPaymentVisible(false);
        hideWinnerPopup();
        renderPlaceholderImage();
    }

    private void renderWinner(String status) {
        String winner = getWinnerText();

        if (isCompleted(status) || isPaid(status) || isFinished(status)) {
            winnerLabel.setText(winner.isBlank() ? "Chưa có người thắng" : "Người thắng: " + winner);
            return;
        }

        if ("RUNNING".equalsIgnoreCase(status) && !winner.isBlank()) {
            winnerLabel.setText("Đang dẫn đầu: " + winner);
            return;
        }

        winnerLabel.setText("-");
    }

    private void renderPaymentState(String status) {
        if (paymentNoticeLabel == null || paymentButton == null) {
            return;
        }

        paymentButton.setVisible(true);
        paymentButton.setManaged(true);

        if (isCompleted(status)) {
            setPaymentVisible(true);
            paymentNoticeLabel.setText("Giao dịch đã hoàn tất. Người bán đã nhận tiền.");
            paymentButton.setText("Đã hoàn tất");
            paymentButton.setDisable(true);
            return;
        }

        if (isPaid(status)) {
            setPaymentVisible(true);

            if (isCurrentUserWinner()) {
                paymentNoticeLabel.setText("Bạn đã thanh toán. Nếu đã nhận hàng, hãy xác nhận để hoàn tất giao dịch.");
                paymentButton.setText("Tôi đã nhận hàng");
                paymentButton.setDisable(false);
                return;
            }

            paymentNoticeLabel.setText("Phiên đấu giá đã được thanh toán. Đang chờ người mua xác nhận nhận hàng.");
            paymentButton.setVisible(false);
            paymentButton.setManaged(false);
            return;
        }

        if (!isFinished(status)) {
            setPaymentVisible(false);
            return;
        }

        if (getWinnerText().isBlank()) {
            setPaymentVisible(true);
            paymentNoticeLabel.setText("Phiên đấu giá đã kết thúc nhưng chưa có người thắng.");
            paymentButton.setVisible(false);
            paymentButton.setManaged(false);
            return;
        }

        if (isCurrentUserWinner()) {
            setPaymentVisible(true);
            paymentNoticeLabel.setText("Bạn đã thắng phiên đấu giá. Vui lòng thanh toán để hoàn tất.");
            paymentButton.setText("Thanh toán ngay");
            paymentButton.setDisable(false);
            return;
        }

        setPaymentVisible(true);
        paymentNoticeLabel.setText("Phiên đấu giá đã kết thúc. Đang chờ người thắng thanh toán.");
        paymentButton.setVisible(false);
        paymentButton.setManaged(false);
    }

    private void renderAuctionImage(String itemName, String itemType) {
        Image image = loadAuctionImage(itemName, itemType);

        if (!isUsableImage(image)) {
            renderPlaceholderImage();
            return;
        }

        detailImageView.setImage(image);
        detailImageView.setFitWidth(720);
        detailImageView.setFitHeight(300);
        detailImageView.setPreserveRatio(false);
        detailImageView.setSmooth(true);
        detailImageView.setVisible(true);
        detailImageView.setManaged(true);

        if (detailPlaceholderBox != null) {
            detailPlaceholderBox.setVisible(false);
            detailPlaceholderBox.setManaged(false);
        }
    }

    private void renderPlaceholderImage() {
        if (detailImageView != null) {
            detailImageView.setImage(null);
            detailImageView.setVisible(false);
            detailImageView.setManaged(false);
        }

        if (detailPlaceholderBox != null) {
            detailPlaceholderBox.setVisible(true);
            detailPlaceholderBox.setManaged(true);
        }
    }

    private Image loadAuctionImage(String itemName, String itemType) {
        List<String> candidates = new ArrayList<>();

        String imageUrl = readString(auction, "getImageUrl", "getImage", "getImagePath", "getPhotoUrl", "getPhotoPath");
        String auctionId = auction == null ? "" : safe(auction.getId(), "");

        addCandidate(candidates, imageUrl);
        addCandidate(candidates, LocalImageStore.getImageForItem(auctionId));
        addCandidate(candidates, LocalImageStore.getImageForItem(itemName));
        addCandidate(candidates, pickDefaultImagePath(itemName, itemType));

        for (String candidate : candidates) {
            Image image = tryLoadImage(candidate);

            if (isUsableImage(image)) {
                return image;
            }
        }

        return null;
    }

    private void addCandidate(List<String> candidates, String value) {
        if (value != null && !value.isBlank()) {
            candidates.add(value.trim());
        }
    }

    private Image tryLoadImage(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) {
            return null;
        }

        String path = rawPath.trim();

        try {
            if (path.toLowerCase(Locale.ROOT).endsWith(".webp")) {
                System.err.println("[DETAIL IMAGE] JavaFX không hỗ trợ ổn định WEBP: " + path);
                return null;
            }

            if (path.startsWith("file:/")) {
                File file = new File(java.net.URI.create(path));
                return loadImageFromFile(file);
            }

            if (path.startsWith("http://") || path.startsWith("https://")) {
                Image image = new Image(path, false);
                return isUsableImage(image) ? image : null;
            }

            File localFile = new File(path);

            if (localFile.exists()) {
                return loadImageFromFile(localFile);
            }

            String resourcePath = path.startsWith("/") ? path : "/" + path;
            var resource = getClass().getResource(resourcePath);

            if (resource != null) {
                Image image = new Image(resource.toExternalForm(), false);
                return isUsableImage(image) ? image : null;
            }

            System.err.println("[DETAIL IMAGE] Không tìm thấy ảnh: " + path);
        } catch (Exception e) {
            System.err.println("[DETAIL IMAGE ERROR] Không load được ảnh: " + path);
            e.printStackTrace();
        }

        return null;
    }

    private Image loadImageFromFile(File file) {
        if (file == null) {
            return null;
        }

        try {
            if (!file.exists()) {
                System.err.println("[DETAIL IMAGE] File không tồn tại: " + file.getAbsolutePath());
                return null;
            }

            if (!file.isFile()) {
                System.err.println("[DETAIL IMAGE] Không phải file: " + file.getAbsolutePath());
                return null;
            }

            if (file.length() == 0) {
                System.err.println("[DETAIL IMAGE] File ảnh rỗng: " + file.getAbsolutePath());
                return null;
            }

            try (FileInputStream inputStream = new FileInputStream(file)) {
                Image image = new Image(inputStream);
                return isUsableImage(image) ? image : null;
            }
        } catch (Exception e) {
            System.err.println("[DETAIL IMAGE ERROR] Lỗi đọc file ảnh.");
            e.printStackTrace();
            return null;
        }
    }

    private boolean isUsableImage(Image image) {
        return image != null
                && !image.isError()
                && image.getWidth() > 0
                && image.getHeight() > 0;
    }

    private String pickDefaultImagePath(String itemName, String itemType) {
        String text = (safe(itemName, "") + " " + safe(itemType, "")).toLowerCase(Locale.ROOT);

        if (text.contains("iphone") || text.contains("phone") || text.contains("điện thoại")) {
            return "/images/auctions/iphone.jpg";
        }

        if (text.contains("macbook") || text.contains("laptop")) {
            return "/images/auctions/macbook.jpg";
        }

        if (text.contains("airpods") || text.contains("tai nghe")) {
            return "/images/auctions/airpods.jpg";
        }

        if (text.contains("watch") || text.contains("đồng hồ")) {
            return "/images/auctions/watch.jpg";
        }

        if (text.contains("vinfast") || text.contains("honda") || text.contains("civic")
                || text.contains("vehicle") || text.contains("xe")) {
            return "/images/auctions/car.jpg";
        }

        if (text.contains("art") || text.contains("tranh") || text.contains("starry")) {
            return "/images/auctions/painting.jpg";
        }

        return "/images/auctions/default.jpg";
    }

    @FXML
    private void handlePlaceBid() {
        UserModel user = SessionContext.getCurrentUser();

        if (user == null) {
            if (AlertUtil.showLoginRequired()) {
                navigateTo("/fxml/login.fxml", "Đăng nhập");
            }
            return;
        }

        if (auction == null) {
            showError("Không thể đặt giá", "Chưa có thông tin phiên đấu giá.");
            return;
        }

        refreshAuctionFromServer();
        renderAuction();

        if (!"RUNNING".equalsIgnoreCase(getEffectiveStatus())) {
            showError("Không thể đặt giá", "Phiên đấu giá hiện không ở trạng thái Đang diễn ra.");
            return;
        }

        double amount = readBidAmount();

        if (amount <= 0) {
            showError("Số tiền không hợp lệ", "Vui lòng nhập số tiền lớn hơn 0.");
            return;
        }

        if (amount <= auction.getCurrentPrice()) {
            showError("Giá đặt chưa hợp lệ", "Giá đặt phải cao hơn giá hiện tại.");
            return;
        }

        String bidderId = getCurrentUserId();

        if (bidderId == null || bidderId.isBlank()) {
            showError("Không xác định người dùng", "Vui lòng đăng nhập lại.");
            return;
        }

        try {
            setBidEnabled(false);

            sendBidRequest(auction.getId(), bidderId, amount);
            refreshAuctionFromServer();
            renderAuction();
            loadBidCount();

            bidAmountField.clear();
            setRealtimeText("Đặt giá thành công. Dữ liệu đã được đồng bộ.");
            AlertUtil.showSuccess("Đặt giá thành công.");
        } catch (Exception e) {
            showError("Đặt giá thất bại", readableError(e));
            refreshAuctionFromServer();
            renderAuction();
            loadBidCount();
        } finally {
            setBidEnabled("RUNNING".equalsIgnoreCase(getEffectiveStatus()));
        }
    }

    @FXML
    private void handlePayAuction() {
        UserModel user = SessionContext.getCurrentUser();

        if (user == null) {
            if (AlertUtil.showLoginRequired()) {
                navigateTo("/fxml/login.fxml", "Đăng nhập");
            }
            return;
        }

        if (!hasAuctionId()) {
            showError("Không thể thanh toán", "Chưa có thông tin phiên đấu giá.");
            return;
        }

        refreshAuctionFromServer();
        renderAuction();

        String status = getEffectiveStatus();

        if (isPaid(status)) {
            handleConfirmReceived();
            return;
        }

        if (!isCurrentUserWinner()) {
            showError("Không thể thanh toán", "Chỉ người thắng phiên đấu giá mới có thể thanh toán.");
            return;
        }

        String payerId = getCurrentUserId();

        if (payerId == null || payerId.isBlank()) {
            showError("Không thể thanh toán", "Không xác định được tài khoản hiện tại. Vui lòng đăng nhập lại.");
            return;
        }

        try {
            AuctionModel updated = auctionService.payAuction(auction.getId(), payerId);

            if (updated != null) {
                auction = updated;
            } else {
                refreshAuctionFromServer();
            }

            hideWinnerPopup();
            renderAuction();
            showPaymentSuccessPopup();
        } catch (Exception e) {
            showError("Thanh toán thất bại", readableError(e));
        }
    }

    private void handleConfirmReceived() {
        if (!hasAuctionId()) {
            showError("Không thể xác nhận", "Chưa có thông tin phiên đấu giá.");
            return;
        }

        if (!isCurrentUserWinner()) {
            showError("Không thể xác nhận", "Chỉ người thắng phiên đấu giá mới có thể xác nhận đã nhận hàng.");
            return;
        }

        String buyerId = getCurrentUserId();

        if (buyerId == null || buyerId.isBlank()) {
            showError("Không thể xác nhận", "Không xác định được tài khoản hiện tại. Vui lòng đăng nhập lại.");
            return;
        }

        try {
            paymentButton.setDisable(true);

            AuctionModel updated = auctionService.confirmReceived(auction.getId(), buyerId);

            if (updated != null) {
                auction = updated;
            } else {
                refreshAuctionFromServer();
            }

            renderAuction();
            AlertUtil.showSuccess("Xác nhận nhận hàng thành công. Giao dịch đã hoàn tất.");
        } catch (Exception e) {
            showError("Xác nhận thất bại", readableError(e));
            refreshAuctionFromServer();
            renderAuction();
        }
    }

    private double readBidAmount() {
        String raw = bidAmountField.getText() == null ? "" : bidAmountField.getText().trim();

        if (raw.isBlank()) {
            return -1;
        }

        try {
            return Double.parseDouble(raw.replace(",", "").replace(" ", ""));
        } catch (Exception e) {
            return -1;
        }
    }

    private void sendBidRequest(String auctionId, String bidderId, double amount) throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("auctionId", auctionId);
        payload.put("bidderId", bidderId);
        payload.put("amount", amount);

        apiClient.post("/bids", mapper.writeValueAsString(payload));
    }

    private void maybeShowWinnerPopup() {
        if (auction == null || winnerPopupShown) {
            return;
        }

        String status = getEffectiveStatus();

        if (isCompleted(status) || isPaid(status)) {
            hideWinnerPopup();
            return;
        }

        if (!isFinished(status) || !isCurrentUserWinner()) {
            return;
        }

        winnerPopupShown = true;
        showWinnerPopup();
    }

    private void showWinnerPopup() {
        if (winnerOverlay == null || auction == null) {
            return;
        }

        winnerProductLabel.setText(safe(auction.getItemName(), "Sản phẩm đấu giá"));
        winnerPriceLabel.setText(formatCurrency(auction.getCurrentPrice()));

        winnerOverlay.setVisible(true);
        winnerOverlay.setManaged(true);
        winnerOverlay.toFront();
    }

    private void hideWinnerPopup() {
        if (winnerOverlay != null) {
            winnerOverlay.setVisible(false);
            winnerOverlay.setManaged(false);
        }
    }

    private void showPaymentSuccessPopup() {
        if (paymentSuccessOverlay == null || auction == null) {
            return;
        }

        paymentSuccessProductLabel.setText(safe(auction.getItemName(), "Sản phẩm đấu giá"));
        paymentSuccessPriceLabel.setText(formatCurrency(auction.getCurrentPrice()));

        paymentSuccessOverlay.setVisible(true);
        paymentSuccessOverlay.setManaged(true);
        paymentSuccessOverlay.toFront();
    }

    private void hidePaymentSuccessPopup() {
        if (paymentSuccessOverlay != null) {
            paymentSuccessOverlay.setVisible(false);
            paymentSuccessOverlay.setManaged(false);
        }
    }

    @FXML
    private void handleDismissWinnerPopup() {
        hideWinnerPopup();
    }

    @FXML
    private void handleWinnerPayNow() {
        hideWinnerPopup();
        handlePayAuction();
    }

    @FXML
    private void handleClosePaymentSuccessPopup() {
        hidePaymentSuccessPopup();
    }

    private void connectRealtime() {
        if (!hasAuctionId()) {
            return;
        }

        try {
            RealtimeClient realtimeClient = RealtimeClient.getInstance();

            if (!realtimeClient.isConnected()) {
                realtimeClient.connect();
            }

            realtimeClient.subscribeAuction(auction.getId());

            realtimeClient.onBidUpdate(auction.getId(), update -> Platform.runLater(() -> {
                if (update == null || auction == null) {
                    return;
                }

                auction.setCurrentPrice(update.currentPrice());
                auction.setCurrentWinner(update.currentWinner());

                currentPriceLabel.setText(formatCurrency(update.currentPrice()));
                winnerLabel.setText("Đang dẫn đầu: " + safe(update.currentWinner(), "Chưa có"));

                loadBidCount();
                renderPaymentState(getEffectiveStatus());
                setRealtimeText("Đã nhận cập nhật realtime mới nhất.");
            }));

            setRealtimeText("Đang kết nối WebSocket cho phiên " + auction.getId());
        } catch (Exception e) {
            setRealtimeText("Không thể kết nối realtime: " + readableError(e));
        }
    }

    private void setRealtimeText(String text) {
        if (realtimeStatusLabel != null) {
            realtimeStatusLabel.setText(text);
        }
    }

    @FXML
    private void handleBack() {
        stopAutoRefresh();
        navigateTo("/fxml/auction-list.fxml", "Trang chủ");
    }

    @FXML
    private void handleViewBidHistory() {
        if (auction == null) {
            showError("Không thể mở lịch sử bid", "Chưa có thông tin phiên đấu giá.");
            return;
        }

        try {
            stopAutoRefresh();

            FXMLLoader loader = createLoader("/fxml/bid-history.fxml");
            Parent root = loader.load();

            BidHistoryController controller = loader.getController();
            controller.setAuction(auction);

            applyScene(root, "Lịch sử bid");
        } catch (Exception e) {
            showError("Không thể mở lịch sử bid", readableError(e));
        }
    }

    @FXML
    private void handleViewBidChart() {
        if (auction == null) {
            showError("Không thể mở biểu đồ", "Chưa có thông tin phiên đấu giá.");
            return;
        }

        try {
            stopAutoRefresh();

            FXMLLoader loader = createLoader("/fxml/bid-chart.fxml");
            Parent root = loader.load();

            BidChartController controller = loader.getController();
            controller.setAuction(auction);

            applyScene(root, "Biểu đồ giá");
        } catch (Exception e) {
            showError("Không thể mở biểu đồ", readableError(e));
        }
    }

    @FXML
    private void handleOpenBiddingScreen() {
        if (auction == null) {
            showError("Không thể mở đấu giá nâng cao", "Chưa có thông tin phiên đấu giá.");
            return;
        }

        try {
            stopAutoRefresh();

            FXMLLoader loader = createLoader("/fxml/bidding.fxml");
            Parent root = loader.load();

            ClientBidController controller = loader.getController();
            controller.setAuction(auction);

            applyScene(root, "Đấu giá nâng cao");
        } catch (Exception e) {
            showError("Không thể mở đấu giá nâng cao", readableError(e));
        }
    }

    private void navigateTo(String fxmlPath, String title) {
        try {
            Parent root = loadFXML(fxmlPath);
            applyScene(root, title);
        } catch (Exception e) {
            showError("Không thể chuyển trang", readableError(e));
        }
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

        Stage stage = (Stage) itemNameLabel.getScene().getWindow();
        stage.setTitle("AuctionHub - " + title);
        stage.setScene(scene);
        stage.show();
        WindowUtil.fitToScreen(stage);
    }

    private void addStylesheet(Scene scene) {
        var css = getClass().getResource(STYLE_CSS);

        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }
    }

    private boolean hasAuctionId() {
        return auction != null && auction.getId() != null && !auction.getId().isBlank();
    }

    private String getEffectiveStatus() {
        String serverStatus = safe(auction == null ? "" : auction.getStatus(), "");

        if (isCompleted(serverStatus)) {
            return "COMPLETED";
        }

        if (isPaid(serverStatus)) {
            return "PAID";
        }

        if (isFinished(serverStatus) || hasAuctionEndedByClock()) {
            return "FINISHED";
        }

        return serverStatus;
    }

    private boolean hasAuctionEndedByClock() {
        if (auction == null || auction.getEndTime() == null || auction.getEndTime().isBlank()) {
            return false;
        }

        try {
            LocalDateTime endTime = LocalDateTime.parse(auction.getEndTime(), inputFormatter);
            return !LocalDateTime.now().isBefore(endTime);
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isFinished(String status) {
        return "FINISHED".equalsIgnoreCase(status)
                || "ENDED".equalsIgnoreCase(status);
    }

    private boolean isPaid(String status) {
        return "PAID".equalsIgnoreCase(status);
    }

    private boolean isCompleted(String status) {
        return "COMPLETED".equalsIgnoreCase(status);
    }

    private boolean isCurrentUserWinner() {
        String currentUserId = safe(getCurrentUserId(), "");
        String currentUsername = safe(getCurrentUsername(), "");
        String winnerId = readString(auction, "getCurrentWinnerId", "getWinnerId");
        String winnerName = readString(auction, "getCurrentWinner", "getWinnerName", "getCurrentWinnerUsername");

        return sameText(currentUserId, winnerId)
                || sameText(currentUserId, winnerName)
                || sameText(currentUsername, winnerId)
                || sameText(currentUsername, winnerName);
    }

    private String getWinnerText() {
        String winnerName = readString(auction, "getCurrentWinner", "getWinnerName", "getCurrentWinnerUsername");

        if (!winnerName.isBlank()) {
            return winnerName;
        }

        return readString(auction, "getCurrentWinnerId", "getWinnerId");
    }

    private String getCurrentUserId() {
        Object user = SessionContext.getCurrentUser();

        if (user == null) {
            return null;
        }

        String id = String.valueOf(callGetter(user, "getId"));

        if (id != null && !id.isBlank() && !"null".equalsIgnoreCase(id)) {
            return id;
        }

        String username = String.valueOf(callGetter(user, "getUsername"));
        return "null".equalsIgnoreCase(username) ? null : username;
    }

    private String getCurrentUsername() {
        Object user = SessionContext.getCurrentUser();

        if (user == null) {
            return "";
        }

        Object username = callGetter(user, "getUsername");
        return username == null ? "" : String.valueOf(username);
    }

    private void setPaymentVisible(boolean visible) {
        if (paymentBox != null) {
            paymentBox.setVisible(visible);
            paymentBox.setManaged(visible);
        }
    }

    private void setBidEnabled(boolean enabled) {
        if (bidButton != null) {
            bidButton.setDisable(!enabled);
        }

        if (bidAmountField != null) {
            bidAmountField.setDisable(!enabled);
        }
    }

    private void setBidCount(int value) {
        bidCount = Math.max(0, value);

        if (bidCountLabel != null) {
            bidCountLabel.setText(String.valueOf(bidCount));
        }
    }

    private String formatCurrency(double value) {
        return NumberFormat.getInstance(new Locale("vi", "VN")).format(value) + " VND";
    }

    private String formatTime(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Chưa cập nhật";
        }

        try {
            LocalDateTime time = LocalDateTime.parse(raw, inputFormatter);
            return time.format(displayFormatter);
        } catch (Exception e) {
            return raw;
        }
    }

    private String displayStatus(String status, String startTimeRaw) {
        if (status == null || status.isBlank()) {
            return "Không xác định";
        }

        if ("OPEN".equalsIgnoreCase(status)) {
            try {
                LocalDateTime startTime = LocalDateTime.parse(startTimeRaw, inputFormatter);
                return LocalDateTime.now().isBefore(startTime) ? "Chưa bắt đầu" : "Đang chờ Server...";
            } catch (Exception e) {
                return "Chưa bắt đầu";
            }
        }

        return switch (status.trim().toUpperCase(Locale.ROOT)) {
            case "RUNNING" -> "Đang diễn ra";
            case "FINISHED", "ENDED" -> "Đã kết thúc";
            case "PAID" -> "Đã thanh toán";
            case "COMPLETED" -> "Hoàn tất giao dịch";
            case "CANCELED", "CANCELLED" -> "Đã hủy";
            default -> status;
        };
    }

    private String pickIcon(String itemName, String itemType) {
        String text = (safe(itemName, "") + " " + safe(itemType, "")).toLowerCase(Locale.ROOT);

        if (text.contains("iphone") || text.contains("phone") || text.contains("điện thoại")) {
            return "📱";
        }

        if (text.contains("macbook") || text.contains("laptop")) {
            return "💻";
        }

        if (text.contains("airpods") || text.contains("tai nghe")) {
            return "🎧";
        }

        if (text.contains("watch") || text.contains("đồng hồ")) {
            return "⌚";
        }

        if (text.contains("vehicle") || text.contains("xe")) {
            return "🚗";
        }

        if (text.contains("art") || text.contains("tranh")) {
            return "🖼";
        }

        return "🏷";
    }

    private String readString(Object target, String... methodNames) {
        if (target == null) {
            return "";
        }

        for (String methodName : methodNames) {
            Object value = callGetter(target, methodName);

            if (value != null) {
                return String.valueOf(value);
            }
        }

        return "";
    }

    private Object callGetter(Object target, String methodName) {
        try {
            Method method = target.getClass().getMethod(methodName);
            return method.invoke(target);
        } catch (Exception ignored) {
            return null;
        }
    }

    private boolean sameText(String a, String b) {
        return a != null
                && b != null
                && !a.isBlank()
                && !b.isBlank()
                && a.equalsIgnoreCase(b);
    }

    private String safe(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private String readableError(Exception e) {
        if (e == null) {
            return "Có lỗi xảy ra.";
        }

        Throwable cause = e.getCause();

        while (cause != null) {
            if (cause.getMessage() != null && !cause.getMessage().isBlank()) {
                return cause.getMessage();
            }

            cause = cause.getCause();
        }

        return e.getMessage() == null || e.getMessage().isBlank()
                ? "Có lỗi xảy ra."
                : e.getMessage();
    }

    private void showError(String title, String message) {
        AlertUtil.showError(
                title,
                message == null || message.isBlank()
                        ? "Có lỗi xảy ra."
                        : message
        );
    }
}