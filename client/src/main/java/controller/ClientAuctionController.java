package controller;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.TilePane;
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
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class ClientAuctionController {

    private static final int WINDOW_WIDTH = 1200;
    private static final int WINDOW_HEIGHT = 760;
    private static final int AUTO_REFRESH_MILLIS = 30000;
    private static final String STYLE_CSS = "/css/style.css";
    private static final String REALTIME_LISTENER_KEY = "home-auction-list";

    private static final String FILTER_ALL = "Tất cả";
    private static final String FILTER_OPEN = "Sắp mở";
    private static final String FILTER_RUNNING = "Đang diễn ra";
    private static final String FILTER_ENDING_SOON = "Sắp kết thúc";
    private static final String FILTER_FINISHED = "Chờ thanh toán";
    private static final String FILTER_PAID = "Đã thanh toán";
    private static final String FILTER_COMPLETED = "Hoàn tất";
    private static final String FILTER_CANCELED = "Đã hủy";

    private static final String CATEGORY_ALL = "Tất cả loại";
    private static final String CATEGORY_ELECTRONICS = "ELECTRONICS";
    private static final String CATEGORY_VEHICLE = "VEHICLE";
    private static final String CATEGORY_ART = "ART";

    private static final String SORT_NEWEST = "Mới nhất";
    private static final String SORT_ENDING_SOON = "Sắp kết thúc";
    private static final String SORT_PRICE_ASC = "Giá tăng dần";
    private static final String SORT_PRICE_DESC = "Giá giảm dần";

    @FXML private TextField searchField;
    @FXML private ComboBox<String> statusFilter;
    @FXML private ComboBox<String> categoryFilter;
    @FXML private ComboBox<String> sortFilter;
    @FXML private TilePane auctionTilePane;
    @FXML private StackPane emptyStatePane;

    @FXML private Label resultCountLabel;
    @FXML private Label liveCountLabel;
    @FXML private Label upcomingCountLabel;
    @FXML private Label endedCountLabel;
    @FXML private Label usernameLabel;
    @FXML private Label roleLabel;

    @FXML private Button homeNavButton;
    @FXML private Button runningNavButton;
    @FXML private Button endingSoonNavButton;
    @FXML private Button authButton;
    @FXML private Button loginButton;
    @FXML private Button registerButton;

    @FXML private HBox authBox;
    @FXML private VBox userBox;

    private final ClientAuctionService auctionService = new ClientAuctionService();
    private final ObservableList<AuctionModel> allAuctions = FXCollections.observableArrayList();

    private final DateTimeFormatter inputFormatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    private final DateTimeFormatter displayFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private Timeline autoRefreshTimeline;
    private boolean refreshing = false;
    private String lastSnapshot = "";

    @FXML
    public void initialize() {
        setupUserInfo();
        setupFilter();
        setupRealtimeListRefresh();
        loadAuctions(false);
        startAutoRefresh();
    }

    private void setupUserInfo() {
        UserModel user = SessionContext.getCurrentUser();
        boolean loggedIn = user != null;

        if (authBox != null) {
            authBox.setVisible(!loggedIn);
            authBox.setManaged(!loggedIn);
        }

        if (userBox != null) {
            userBox.setVisible(loggedIn);
            userBox.setManaged(loggedIn);
        }

        if (authButton != null) {
            authButton.setVisible(loggedIn);
            authButton.setManaged(loggedIn);
            authButton.setText("Đăng xuất");
        }

        if (!loggedIn) {
            return;
        }

        usernameLabel.setText(user.getUsername());
        roleLabel.setText(user.getDisplayRoles());
    }

    private void setupFilter() {
        categoryFilter.setItems(FXCollections.observableArrayList(
                CATEGORY_ALL,
                CATEGORY_ELECTRONICS,
                CATEGORY_VEHICLE,
                CATEGORY_ART
        ));
        categoryFilter.setValue(CATEGORY_ALL);

        statusFilter.setItems(FXCollections.observableArrayList(
                FILTER_ALL,
                FILTER_OPEN,
                FILTER_RUNNING,
                FILTER_ENDING_SOON,
                FILTER_FINISHED,
                FILTER_PAID,
                FILTER_COMPLETED,
                FILTER_CANCELED
        ));
        statusFilter.setValue(FILTER_ALL);

        sortFilter.setItems(FXCollections.observableArrayList(
                SORT_NEWEST,
                SORT_ENDING_SOON,
                SORT_PRICE_ASC,
                SORT_PRICE_DESC
        ));
        sortFilter.setValue(SORT_NEWEST);

        sortFilter.valueProperty().addListener((obs, oldValue, newValue) -> applyFilters());

        setActiveNav(homeNavButton);

        searchField.textProperty().addListener((obs, oldText, newText) -> applyFilters());

        categoryFilter.valueProperty().addListener((obs, oldValue, newValue) -> applyFilters());

        statusFilter.valueProperty().addListener((obs, oldValue, newValue) -> {
            syncNavWithFilter(newValue);
            applyFilters();
        });
    }

    private void startAutoRefresh() {
        if (autoRefreshTimeline != null) {
            autoRefreshTimeline.stop();
            autoRefreshTimeline = null;
        }

        autoRefreshTimeline = new Timeline(
                new KeyFrame(Duration.millis(AUTO_REFRESH_MILLIS), e -> loadAuctions(true))
        );
        autoRefreshTimeline.setCycleCount(Timeline.INDEFINITE);
        autoRefreshTimeline.play();
    }

    private void stopAutoRefresh() {
        if (autoRefreshTimeline != null) {
            autoRefreshTimeline.stop();
            autoRefreshTimeline = null;
        }

        cleanupRealtimeListRefresh();
    }

    private void setupRealtimeListRefresh() {
        RealtimeClient realtimeClient = RealtimeClient.getInstance();

        if (!realtimeClient.isConnected()) {
            realtimeClient.connect();
        }

        realtimeClient.addAuctionEventListener(REALTIME_LISTENER_KEY, message -> {
            if (message == null || message.isBlank()) {
                return;
            }

            Platform.runLater(() -> loadAuctions(true));
        });
    }

    @FXML
    private void handleHome() {
        searchField.clear();
        chooseFilter(FILTER_ALL);
    }

    @FXML
    private void handleLogin() {
        stopAutoRefresh();
        navigateTo("/fxml/login.fxml", "Đăng nhập");
    }

    @FXML
    private void handleRegister() {
        try {
            stopAutoRefresh();

            FXMLLoader loader = createLoader("/fxml/login.fxml");
            Parent root = loader.load();

            LoginController controller = loader.getController();
            controller.openRegisterTab();

            applyScene(root, "Đăng ký");
        } catch (Exception e) {
            showError("Không thể mở màn đăng ký", readableError(e));
        }
    }

    @FXML
    private void handleOpenAuctions() {
        chooseFilter(FILTER_RUNNING);
    }

    @FXML
    private void handleEndingSoon() {
        chooseFilter(FILTER_ENDING_SOON);
    }

    @FXML
    private void handleSearch() {
        applyFilters();
    }

    @FXML
    private void handleRefresh() {
        loadAuctions(false);
    }

    @FXML
    private void handleNotifications() {
        showInfo("Thông báo", "Bạn chưa có thông báo mới.");
    }

    @FXML
    private void handleBidHistory() {
        try {
            stopAutoRefresh();

            FXMLLoader loader = createLoader("/fxml/bid-history.fxml");
            Parent root = loader.load();

            BidHistoryController controller = loader.getController();
            UserModel user = SessionContext.getCurrentUser();

            if (user != null && user.getId() != null && !user.getId().isBlank()) {
                controller.setCurrentUser(user.getId());
            } else {
                controller.setGuestHistory();
            }

            applyScene(root, "Lịch sử đặt giá");
        } catch (Exception e) {
            showError("Không thể mở lịch sử đặt giá", readableError(e));
        }
    }

    @FXML
    private void handleWallet() {
        try {
            UserModel user = SessionContext.getCurrentUser();

            if (user == null) {
                showLoginRequiredThenRedirect();
                return;
            }

            stopAutoRefresh();
            navigateTo("/fxml/wallet.fxml", "Ví của tôi");
        } catch (Exception e) {
            showError("Không thể mở ví", readableError(e));
        }
    }

    @FXML
    private void handleSellerDashboard() {
        try {
            UserModel user = SessionContext.getCurrentUser();

            if (user == null) {
                showLoginRequiredThenRedirect();
                return;
            }

            if (!user.isSeller() && !confirmBecomeSeller()) {
                return;
            }

            stopAutoRefresh();
            navigateTo("/fxml/seller-dashboard.fxml", "Sản phẩm của tôi");
        } catch (Exception e) {
            showError("Không thể mở Seller Dashboard", readableError(e));
        }
    }

    @FXML
    private void handleLogout() {
        try {
            ApiClient.getInstance().logout();
            SessionContext.clear();
            stopAutoRefresh();
            navigateTo("/fxml/login.fxml", "Đăng nhập");
        } catch (Exception e) {
            showError("Đăng xuất thất bại", readableError(e));
        }
    }

    private void showLoginRequiredThenRedirect() {
        if (AlertUtil.showLoginRequired()) {
            stopAutoRefresh();
            navigateTo("/fxml/login.fxml", "Đăng nhập");
        }
    }

    private boolean confirmBecomeSeller() throws Exception {
        boolean confirmed = AlertUtil.showConfirm(
                "Bật quyền Seller",
                "Tài khoản này hiện là Bidder. Bạn có muốn bật thêm quyền Seller để đăng sản phẩm không?",
                "Bật Seller"
        );

        if (!confirmed) {
            return false;
        }

        UserModel updated = ApiClient.getInstance()
                .becomeSeller(SessionContext.getCurrentUser().getId());

        SessionContext.setCurrentUser(updated);
        setupUserInfo();

        return true;
    }

    private void loadAuctions(boolean silent) {
        if (refreshing) {
            return;
        }

        refreshing = true;

        try {
            List<AuctionModel> data = auctionService.getAllAuctions();
            String snapshot = buildSnapshot(data);

            if (silent && snapshot.equals(lastSnapshot)) {
                return;
            }

            lastSnapshot = snapshot;
            allAuctions.setAll(data);

            updateSummary();
            applyFilters();
        } catch (Exception e) {
            if (!silent) {
                allAuctions.clear();
                updateSummary();
                renderCards(List.of());
                showError("Không thể tải danh sách đấu giá", readableError(e));
            }
        } finally {
            refreshing = false;
        }
    }

    private String buildSnapshot(List<AuctionModel> data) {
        if (data == null || data.isEmpty()) {
            return "";
        }

        return data.stream()
                .map(a -> a.getId()
                        + "|"
                        + a.getStatus()
                        + "|"
                        + a.getCurrentPrice()
                        + "|"
                        + a.getCurrentWinner()
                        + "|"
                        + a.getImageUrl())
                .collect(Collectors.joining(";"));
    }

    private void updateSummary() {
        long running = allAuctions.stream().filter(a -> status(a).equals("RUNNING")).count();
        long upcoming = allAuctions.stream().filter(a -> status(a).equals("OPEN")).count();
        long ended = allAuctions.stream().filter(a -> isTerminalStatus(status(a))).count();

        liveCountLabel.setText(String.valueOf(running));
        upcomingCountLabel.setText(String.valueOf(upcoming));
        endedCountLabel.setText(String.valueOf(ended));
    }

    private void applyFilters() {
        String keyword = searchField.getText() == null
                ? ""
                : searchField.getText().trim().toLowerCase();

        String category = categoryFilter.getValue() == null
                ? CATEGORY_ALL
                : categoryFilter.getValue();

        String filter = statusFilter.getValue() == null
                ? FILTER_ALL
                : statusFilter.getValue();

        String sort = sortFilter.getValue() == null
                ? SORT_NEWEST
                : sortFilter.getValue();

        List<AuctionModel> filtered = allAuctions.stream()
                .filter(a -> matchKeyword(a, keyword))
                .filter(a -> matchCategory(a, category))
                .filter(a -> matchStatus(a, filter))
                .collect(Collectors.toList());

        sortAuctions(filtered, sort);

        resultCountLabel.setText(
                "Hiển thị: "
                        + filtered.size()
                        + " / "
                        + allAuctions.size()
                        + " phiên đấu giá"
        );

        renderCards(filtered);
    }

    private boolean matchKeyword(AuctionModel auction, String keyword) {
        if (keyword.isBlank()) {
            return true;
        }

        String text = (safe(auction.getItemName()) + " "
                + safe(auction.getItemType()) + " "
                + safe(auction.getSellerId())).toLowerCase();

        return text.contains(keyword);
    }

    private boolean matchCategory(AuctionModel auction, String category) {
        if (CATEGORY_ALL.equals(category)) {
            return true;
        }

        String itemType = auction == null || auction.getItemType() == null
                ? ""
                : auction.getItemType().trim().toUpperCase();

        return itemType.equals(category);
    }

    private boolean matchStatus(AuctionModel auction, String filter) {
        return switch (filter) {
            case FILTER_OPEN -> status(auction).equals("OPEN");
            case FILTER_RUNNING -> status(auction).equals("RUNNING");
            case FILTER_ENDING_SOON -> isEndingSoon(auction);
            case FILTER_FINISHED -> status(auction).equals("FINISHED");
            case FILTER_PAID -> status(auction).equals("PAID");
            case FILTER_COMPLETED -> status(auction).equals("COMPLETED");
            case FILTER_CANCELED -> status(auction).equals("CANCELED");
            default -> true;
        };
    }

    private void sortAuctions(List<AuctionModel> auctions, String sort) {
        if (auctions == null || auctions.size() <= 1) {
            return;
        }

        switch (sort) {
            case SORT_ENDING_SOON -> auctions.sort((a, b) -> {
                LocalDateTime aEnd = parseTime(a.getEndTime());
                LocalDateTime bEnd = parseTime(b.getEndTime());

                if (aEnd == null && bEnd == null) {
                    return 0;
                }

                if (aEnd == null) {
                    return 1;
                }

                if (bEnd == null) {
                    return -1;
                }

                return aEnd.compareTo(bEnd);
            });

            case SORT_PRICE_ASC -> auctions.sort(
                    (a, b) -> Double.compare(a.getCurrentPrice(), b.getCurrentPrice())
            );

            case SORT_PRICE_DESC -> auctions.sort(
                    (a, b) -> Double.compare(b.getCurrentPrice(), a.getCurrentPrice())
            );

            default -> auctions.sort((a, b) -> {
                LocalDateTime aStart = parseTime(a.getStartTime());
                LocalDateTime bStart = parseTime(b.getStartTime());

                if (aStart == null && bStart == null) {
                    return 0;
                }

                if (aStart == null) {
                    return 1;
                }

                if (bStart == null) {
                    return -1;
                }

                return bStart.compareTo(aStart);
            });
        }
    }

    private boolean isEndingSoon(AuctionModel auction) {
        if (!status(auction).equals("RUNNING")) {
            return false;
        }

        LocalDateTime end = parseTime(auction.getEndTime());

        if (end == null) {
            return false;
        }

        java.time.Duration remain = java.time.Duration.between(LocalDateTime.now(), end);
        return !remain.isNegative() && remain.toHours() < 24;
    }

    private void chooseFilter(String filter) {
        statusFilter.setValue(filter);
        syncNavWithFilter(filter);
        applyFilters();
    }

    private void syncNavWithFilter(String filter) {
        if (FILTER_RUNNING.equals(filter)) {
            setActiveNav(runningNavButton);
        } else if (FILTER_ENDING_SOON.equals(filter)) {
            setActiveNav(endingSoonNavButton);
        } else {
            setActiveNav(homeNavButton);
        }
    }

    private void setActiveNav(Button activeButton) {
        for (Button button : List.of(homeNavButton, runningNavButton, endingSoonNavButton)) {
            if (button == null) {
                continue;
            }

            button.getStyleClass().remove("nav-chip-active");

            if (button == activeButton) {
                button.getStyleClass().add("nav-chip-active");
            }
        }
    }

    private void renderCards(List<AuctionModel> auctions) {
        auctionTilePane.getChildren().clear();

        boolean empty = auctions == null || auctions.isEmpty();
        emptyStatePane.setVisible(empty);
        emptyStatePane.setManaged(empty);

        if (empty) {
            return;
        }

        for (AuctionModel auction : auctions) {
            auctionTilePane.getChildren().add(createAuctionCard(auction));
        }
    }

    private VBox createAuctionCard(AuctionModel auction) {
        VBox card = new VBox();
        card.setPrefWidth(360);
        card.setFillWidth(true);
        card.getStyleClass().add("auction-card");

        card.getChildren().addAll(createImageBox(auction), createInfoBox(auction));
        return card;
    }

    private StackPane createImageBox(AuctionModel auction) {
        StackPane box = new StackPane();
        box.setPrefHeight(170);
        box.getStyleClass().add("auction-card-media");

        Image image = loadAuctionImage(auction);

        if (isUsableImage(image)) {
            ImageView imageView = new ImageView(image);
            imageView.setFitWidth(360);
            imageView.setFitHeight(170);
            imageView.setPreserveRatio(false);
            imageView.setSmooth(true);
            imageView.setCache(true);
            box.getChildren().add(imageView);
        } else {
            box.getStyleClass().add(pickMediaStyle(auction.getItemName()));
            Label icon = new Label(pickIcon(auction.getItemName()));
            icon.getStyleClass().add("media-icon");
            box.getChildren().add(icon);
        }

        Label statusBadge = new Label(displayStatus(auction));
        statusBadge.getStyleClass().addAll("status-badge-floating", statusStyle(auction));
        StackPane.setAlignment(statusBadge, Pos.TOP_RIGHT);
        StackPane.setMargin(statusBadge, new Insets(12, 12, 0, 0));

        box.getChildren().add(statusBadge);
        return box;
    }

    private VBox createInfoBox(AuctionModel auction) {
        VBox body = new VBox(10);
        body.getStyleClass().add("card-body");

        Label title = new Label(safe(auction.getItemName()));
        title.setWrapText(true);
        title.getStyleClass().add("card-title");

        Label code = new Label("Mã phiên: " + safe(auction.getId()));
        code.getStyleClass().add("card-subtitle");

        Label priceTitle = new Label(isFinishedStatus(status(auction)) ? "Giá cuối cùng" : "Giá hiện tại");
        priceTitle.getStyleClass().add("price-label");

        Label price = new Label(formatCurrency(auction.getCurrentPrice()));
        price.getStyleClass().add("price-value");

        body.getChildren().addAll(
                title,
                code,
                priceTitle,
                price,
                createMetaBox(auction),
                createActionButtons(auction)
        );

        return body;
    }

    private VBox createMetaBox(AuctionModel auction) {
        VBox meta = new VBox(7);
        meta.getStyleClass().add("meta-box");

        meta.getChildren().addAll(
                metaText("Giá khởi điểm: " + formatCurrency(auction.getStartPrice())),
                metaText(getTimeline(auction)),
                metaText("Người bán: " + safe(auction.getSellerId()))
        );

        if (isFinishedStatus(status(auction))) {
            Label winner = metaText(getWinnerText(auction));
            winner.getStyleClass().add("winner-line");
            meta.getChildren().add(winner);
        }

        return meta;
    }

    private Label metaText(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("meta-small");
        return label;
    }

    private HBox createActionButtons(AuctionModel auction) {
        HBox actions = new HBox(10);
        actions.getStyleClass().add("card-actions");

        boolean running = status(auction).equals("RUNNING");

        Button detailButton = new Button(running ? "Đấu giá ngay" : "Xem chi tiết");
        detailButton.getStyleClass().add(running ? "card-bid-btn" : "card-primary-btn");
        detailButton.setMaxWidth(Double.MAX_VALUE);
        detailButton.setOnAction(e -> openDetail(auction));
        HBox.setHgrow(detailButton, Priority.ALWAYS);

        if (isTerminalStatus(status(auction))) {
            actions.getChildren().add(detailButton);
            return actions;
        }

        Button saveButton = new Button("♡ Quan tâm");
        saveButton.getStyleClass().add("card-secondary-btn");
        saveButton.setMaxWidth(Double.MAX_VALUE);
        saveButton.setOnAction(e -> showInfo("Đã lưu", "Đã thêm phiên đấu giá này vào danh sách quan tâm."));
        HBox.setHgrow(saveButton, Priority.ALWAYS);

        actions.getChildren().addAll(detailButton, saveButton);
        return actions;
    }

    private Image loadAuctionImage(AuctionModel auction) {
        if (auction == null) {
            return null;
        }

        String imageUrl = safeImagePath(auction.getImageUrl());

        if (imageUrl.isBlank()) {
            imageUrl = safeImagePath(LocalImageStore.getImageForItem(auction.getItemName()));
        }

        if (imageUrl.isBlank()) {
            imageUrl = defaultImage(auction.getItemName(), auction.getItemType());
        }

        return loadImageFromAnySource(imageUrl);
    }

    private Image loadImageFromAnySource(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) {
            return null;
        }

        String path = rawPath.trim();

        try {
            if (path.toLowerCase(Locale.ROOT).endsWith(".webp")) {
                System.err.println("[IMAGE] JavaFX không hỗ trợ ổn định WEBP, bỏ qua: " + path);
                return null;
            }

            if (path.startsWith("file:/")) {
                File file = new File(URI.create(path));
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

            System.err.println("[IMAGE] Không tìm thấy ảnh: " + path);
        } catch (Exception e) {
            System.err.println("[IMAGE] Không load được ảnh: " + path);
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
                System.err.println("[IMAGE] File không tồn tại: " + file.getAbsolutePath());
                return null;
            }

            if (!file.isFile()) {
                System.err.println("[IMAGE] Không phải file ảnh: " + file.getAbsolutePath());
                return null;
            }

            if (file.length() == 0) {
                System.err.println("[IMAGE] File ảnh rỗng: " + file.getAbsolutePath());
                return null;
            }

            try (FileInputStream inputStream = new FileInputStream(file)) {
                Image image = new Image(inputStream);
                return isUsableImage(image) ? image : null;
            }
        } catch (Exception e) {
            System.err.println("[IMAGE] Lỗi đọc file ảnh: " + file.getAbsolutePath());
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

    private String safeImagePath(String value) {
        return value == null ? "" : value.trim();
    }

    private String defaultImage(String itemName, String itemType) {
        String text = (safe(itemName) + " " + safe(itemType)).toLowerCase(Locale.ROOT);

        if (text.contains("iphone") || text.contains("điện thoại")) return "/images/auctions/iphone.jpg";
        if (text.contains("macbook") || text.contains("laptop")) return "/images/auctions/macbook.jpg";
        if (text.contains("airpods") || text.contains("tai nghe")) return "/images/auctions/airpods.jpg";
        if (text.contains("watch") || text.contains("đồng hồ")) return "/images/auctions/watch.jpg";
        if (text.contains("camera")) return "/images/auctions/camera.jpg";
        if (text.contains("tranh") || text.contains("art")) return "/images/auctions/painting.jpg";
        if (text.contains("xe") || text.contains("car") || text.contains("scooter")) return "/images/auctions/car.jpg";

        return "/images/auctions/default.jpg";
    }

    private String getTimeline(AuctionModel auction) {
        LocalDateTime end = parseTime(auction.getEndTime());

        if (end == null) {
            return "Kết thúc: Chưa cập nhật";
        }

        if (isTerminalStatus(status(auction))) {
            return "Kết thúc: " + end.format(displayFormatter);
        }

        java.time.Duration duration = java.time.Duration.between(LocalDateTime.now(), end);

        if (duration.isNegative()) {
            return "Đã hết thời gian";
        }

        long hours = duration.toHours();
        long minutes = duration.toMinutesPart();

        return hours > 0
                ? String.format("Kết thúc sau: %d giờ %d phút", hours, minutes)
                : String.format("Kết thúc sau: %d phút", minutes);
    }

    private String getWinnerText(AuctionModel auction) {
        String winner = auction.getCurrentWinner();

        return winner == null || winner.isBlank()
                ? "Người thắng: Chưa có người thắng"
                : "Người thắng: " + winner;
    }

    private String displayStatus(AuctionModel auction) {
        String s = status(auction);

        if (s.equals("OPEN")) {
            LocalDateTime start = parseTime(auction.getStartTime());

            if (start != null && LocalDateTime.now().isAfter(start)) {
                return "Đang chờ Server...";
            }

            return "Sắp diễn ra";
        }

        return switch (s) {
            case "RUNNING" -> "Đang diễn ra";
            case "FINISHED" -> "Chờ thanh toán";
            case "PAID" -> "Đã thanh toán";
            case "COMPLETED" -> "Hoàn tất";
            case "CANCELED" -> "Đã hủy";
            default -> s.isBlank() ? "Không xác định" : s;
        };
    }

    private String statusStyle(AuctionModel auction) {
        return switch (status(auction)) {
            case "RUNNING" -> "status-live";
            case "OPEN" -> "status-upcoming";
            case "FINISHED" -> "status-ended";
            case "PAID" -> "status-paid";
            case "COMPLETED" -> "status-completed";
            case "CANCELED" -> "status-canceled";
            default -> "status-live";
        };
    }

    private String pickIcon(String title) {
        String text = safe(title).toLowerCase(Locale.ROOT);

        if (text.contains("iphone") || text.contains("điện thoại")) return "📱";
        if (text.contains("macbook") || text.contains("laptop")) return "💻";
        if (text.contains("airpods") || text.contains("tai nghe")) return "🎧";
        if (text.contains("watch") || text.contains("đồng hồ")) return "⌚";
        if (text.contains("xe")) return "🚗";
        if (text.contains("tranh")) return "🖼";

        return "🏷";
    }

    private String pickMediaStyle(String title) {
        String text = safe(title).toLowerCase(Locale.ROOT);

        if (text.contains("iphone")) return "media-gradient-violet";
        if (text.contains("macbook")) return "media-gradient-blue";
        if (text.contains("airpods")) return "media-gradient-teal";

        return "media-gradient-amber";
    }

    private void openDetail(AuctionModel auction) {
        try {
            stopAutoRefresh();

            FXMLLoader loader = createLoader("/fxml/auction-detail.fxml");
            Parent root = loader.load();

            AuctionDetailController controller = loader.getController();
            controller.setAuction(auction);

            applyScene(root, "Chi tiết phiên đấu giá");
        } catch (Exception e) {
            showError("Không thể mở chi tiết", readableError(e));
        }
    }

    private void navigateTo(String fxmlPath, String title) {
        try {
            Parent root = createLoader(fxmlPath).load();
            applyScene(root, title);
        } catch (Exception e) {
            showError("Không thể chuyển trang", readableError(e));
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

        Stage stage = (Stage) searchField.getScene().getWindow();
        stage.setTitle("AuctionHub - " + title);
        stage.setScene(scene);
        stage.show();
        WindowUtil.fitToScreen(stage);
    }

    private String status(AuctionModel auction) {
        return auction == null || auction.getStatus() == null
                ? ""
                : auction.getStatus().trim().toUpperCase(Locale.ROOT);
    }

    private boolean isTerminalStatus(String status) {
        return List.of(
                "FINISHED",
                "PAID",
                "COMPLETED",
                "CANCELED"
        ).contains(status);
    }

    private boolean isFinishedStatus(String status) {
        return List.of(
                "FINISHED",
                "PAID",
                "COMPLETED"
        ).contains(status);
    }

    private LocalDateTime parseTime(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }

        try {
            return LocalDateTime.parse(raw, inputFormatter);
        } catch (Exception e) {
            return null;
        }
    }

    private String formatCurrency(double value) {
        return NumberFormat.getInstance(new Locale("vi", "VN")).format(value) + " VND";
    }

    private String safe(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    private String readableError(Exception e) {
        return e == null || e.getMessage() == null || e.getMessage().isBlank()
                ? "Có lỗi xảy ra."
                : e.getMessage();
    }

    private void showInfo(String title, String message) {
        AlertUtil.showInfo(title, message);
    }

    private void showError(String title, String message) {
        AlertUtil.showError(title, message);
    }

    private void cleanupRealtimeListRefresh() {
        RealtimeClient.getInstance().removeAuctionEventListener(REALTIME_LISTENER_KEY);
    }
}