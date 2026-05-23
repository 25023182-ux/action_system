package controller;

import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import model.AuctionModel;
import model.UserModel;
import service.ApiClient;
import service.ClientAuctionService;
import service.RealtimeClient;
import util.AlertUtil;
import util.WindowUtil;

import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.util.Locale;

public class ClientAdminController {

    private static final int WINDOW_WIDTH = 1200;
    private static final int WINDOW_HEIGHT = 750;
    private static final String STYLE_CSS = "/css/style.css";
    private static final String REALTIME_LISTENER_KEY = "admin-auction-list";

    // Thống kê tổng quan
    @FXML private Label totalUsersLabel;
    @FXML private Label activeUsersLabel;
    @FXML private Label totalAuctionsLabel;
    @FXML private Label runningAuctionsLabel;
    @FXML private Label finishedAuctionsLabel;

    // Điều hướng Admin bằng sidebar dọc
    @FXML private VBox dashboardPage;
    @FXML private VBox usersPage;
    @FXML private VBox auctionsPage;

    @FXML private Button dashboardNavButton;
    @FXML private Button usersNavButton;
    @FXML private Button auctionsNavButton;

    // Users table
    @FXML private TableView<UserModel> usersTable;
    @FXML private TableColumn<UserModel, String> colUsername;
    @FXML private TableColumn<UserModel, String> colEmail;
    @FXML private TableColumn<UserModel, String> colRole;
    @FXML private TableColumn<UserModel, String> colUserStatus;

    // Auctions table
    @FXML private TableView<AuctionModel> auctionsTable;
    @FXML private TableColumn<AuctionModel, String> colItem;
    @FXML private TableColumn<AuctionModel, String> colStatus;
    @FXML private TableColumn<AuctionModel, String> colPrice;
    @FXML private TableColumn<AuctionModel, String> colSeller;
    @FXML private TableColumn<AuctionModel, String> colWinner;
    @FXML private TableColumn<AuctionModel, String> colEndTime;

    // Dashboard recent users
    @FXML private TableView<UserModel> recentUsersTable;
    @FXML private TableColumn<UserModel, String> colRecentUsername;
    @FXML private TableColumn<UserModel, String> colRecentEmail;
    @FXML private TableColumn<UserModel, String> colRecentRole;

    // Dashboard recent auctions
    @FXML private TableView<AuctionModel> recentAuctionsTable;
    @FXML private TableColumn<AuctionModel, String> colRecentItem;
    @FXML private TableColumn<AuctionModel, String> colRecentStatus;
    @FXML private TableColumn<AuctionModel, String> colRecentPrice;

    private final ObservableList<UserModel> users = FXCollections.observableArrayList();
    private final ObservableList<AuctionModel> auctions = FXCollections.observableArrayList();

    private final ClientAuctionService clientAuctionService = new ClientAuctionService();

    @FXML
    public void initialize() {
        setupUsersTable();
        setupAuctionsTable();
        setupRecentTables();
        setupTableResizePolicy();

        usersTable.setItems(users);
        auctionsTable.setItems(auctions);

        setupRealtimeListRefresh();
        loadData();
        handleShowDashboard();
    }

    private void setupUsersTable() {
        colUsername.setCellValueFactory(new PropertyValueFactory<>("username"));
        colEmail.setCellValueFactory(new PropertyValueFactory<>("email"));
        colRole.setCellValueFactory(new PropertyValueFactory<>("role"));

        if (colUserStatus != null) {
            colUserStatus.setCellValueFactory(data ->
                    new SimpleStringProperty(
                            isUserActive(data.getValue()) ? "Đang hoạt động" : "Đã khóa"
                    )
            );
        }
    }

    private void setupAuctionsTable() {
        colItem.setCellValueFactory(new PropertyValueFactory<>("itemName"));
        colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));

        colPrice.setCellValueFactory(data ->
                new SimpleStringProperty(
                        formatCurrency(data.getValue().getCurrentPrice())
                )
        );

        if (colSeller != null) {
            colSeller.setCellValueFactory(data ->
                    new SimpleStringProperty(
                            readTextProperty(data.getValue(), "getSellerId", "getSeller")
                    )
            );
        }

        if (colWinner != null) {
            colWinner.setCellValueFactory(data ->
                    new SimpleStringProperty(
                            readTextProperty(
                                    data.getValue(),
                                    "getCurrentWinner",
                                    "getCurrentWinnerId",
                                    "getLastBidder"
                            )
                    )
            );
        }

        if (colEndTime != null) {
            colEndTime.setCellValueFactory(data ->
                    new SimpleStringProperty(
                            readTextProperty(data.getValue(), "getEndTime")
                    )
            );
        }
    }

    private void setupRecentTables() {
        if (recentUsersTable != null) {
            colRecentUsername.setCellValueFactory(new PropertyValueFactory<>("username"));
            colRecentEmail.setCellValueFactory(new PropertyValueFactory<>("email"));
            colRecentRole.setCellValueFactory(new PropertyValueFactory<>("role"));
        }

        if (recentAuctionsTable != null) {
            colRecentItem.setCellValueFactory(new PropertyValueFactory<>("itemName"));
            colRecentStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
            colRecentPrice.setCellValueFactory(data ->
                    new SimpleStringProperty(
                            formatCurrency(data.getValue().getCurrentPrice())
                    )
            );
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void setupTableResizePolicy() {
        if (usersTable != null) {
            usersTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        }

        if (auctionsTable != null) {
            auctionsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        }

        if (recentUsersTable != null) {
            recentUsersTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        }

        if (recentAuctionsTable != null) {
            recentAuctionsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        }

        if (colRecentPrice != null) {
            colRecentPrice.setMinWidth(180);
            colRecentPrice.setPrefWidth(200);
        }

        if (colPrice != null) {
            colPrice.setMinWidth(180);
            colPrice.setPrefWidth(200);
        }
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

            Platform.runLater(this::loadData);
        });
    }

    private void cleanupRealtimeListRefresh() {
        RealtimeClient.getInstance().removeAuctionEventListener(REALTIME_LISTENER_KEY);
    }

    private void loadData() {
        try {
            String adminId = getCurrentAdminId();

            users.setAll(
                    ApiClient.getInstance().getAllUsers(adminId)
            );

            auctions.setAll(
                    clientAuctionService.getAllAuctions()
            );

            updateStats();
            updateRecentTables();
        } catch (Exception e) {
            AlertUtil.showError(
                    "Không thể tải dữ liệu Admin",
                    readableError(e)
            );
        }
    }

    private void updateStats() {
        int totalUsers = users.size();

        long activeUsers = users.stream()
                .filter(this::isUserActive)
                .count();

        int totalAuctions = auctions.size();

        long runningAuctions = auctions.stream()
                .filter(auction -> hasStatus(auction, "RUNNING"))
                .count();

        long finishedAuctions = auctions.stream()
                .filter(auction ->
                        hasStatus(auction, "FINISHED")
                                || hasStatus(auction, "PAID")
                                || hasStatus(auction, "COMPLETED")
                                || hasStatus(auction, "CANCELED")
                                || hasStatus(auction, "CANCELLED")
                )
                .count();

        setLabel(totalUsersLabel, totalUsers);
        setLabel(activeUsersLabel, activeUsers);
        setLabel(totalAuctionsLabel, totalAuctions);
        setLabel(runningAuctionsLabel, runningAuctions);
        setLabel(finishedAuctionsLabel, finishedAuctions);
    }

    private void updateRecentTables() {
        if (recentUsersTable != null) {
            recentUsersTable.setItems(
                    FXCollections.observableArrayList(
                            users.stream()
                                    .limit(10)
                                    .toList()
                    )
            );
        }

        if (recentAuctionsTable != null) {
            recentAuctionsTable.setItems(
                    FXCollections.observableArrayList(
                            auctions.stream()
                                    .limit(10)
                                    .toList()
                    )
            );
        }
    }

    @FXML
    private void handleDeleteUser() {
        UserModel selected = usersTable.getSelectionModel().getSelectedItem();

        if (selected == null) {
            AlertUtil.showWarning("Vui lòng chọn một người dùng trước.");
            return;
        }

        if ("ADMIN".equalsIgnoreCase(String.valueOf(selected.getRole()))) {
            AlertUtil.showWarning("Không nên xóa tài khoản Admin.");
            return;
        }

        try {
            ApiClient.getInstance().deleteUser(
                    selected.getId(),
                    getCurrentAdminId()
            );

            AlertUtil.showSuccess("Đã vô hiệu hóa người dùng.");
            loadData();
        } catch (Exception e) {
            AlertUtil.showError(
                    "Xóa người dùng thất bại",
                    readableError(e)
            );
        }
    }

    @FXML
    private void handleCancelAuction() {
        AuctionModel selected = auctionsTable.getSelectionModel().getSelectedItem();

        if (selected == null) {
            AlertUtil.showWarning("Vui lòng chọn một phiên đấu giá trước.");
            return;
        }

        try {
            clientAuctionService.cancelAuction(
                    selected.getId(),
                    getCurrentAdminId()
            );

            AlertUtil.showSuccess("Đã hủy phiên đấu giá.");
            loadData();
        } catch (Exception e) {
            AlertUtil.showError(
                    "Hủy phiên thất bại",
                    readableError(e)
            );
        }
    }

    @FXML
    private void handleRefresh() {
        loadData();
    }

    @FXML
    private void handleShowDashboard() {
        showPage(dashboardPage);
        setActiveNav(dashboardNavButton);
    }

    @FXML
    private void handleShowUsers() {
        showPage(usersPage);
        setActiveNav(usersNavButton);
    }

    @FXML
    private void handleShowAuctions() {
        showPage(auctionsPage);
        setActiveNav(auctionsNavButton);
    }

    private void showPage(VBox selectedPage) {
        setPageVisible(dashboardPage, selectedPage == dashboardPage);
        setPageVisible(usersPage, selectedPage == usersPage);
        setPageVisible(auctionsPage, selectedPage == auctionsPage);
    }

    private void setPageVisible(VBox page, boolean visible) {
        if (page != null) {
            page.setVisible(visible);
            page.setManaged(visible);
        }
    }

    private void setActiveNav(Button selectedButton) {
        setNavStyle(dashboardNavButton, selectedButton == dashboardNavButton);
        setNavStyle(usersNavButton, selectedButton == usersNavButton);
        setNavStyle(auctionsNavButton, selectedButton == auctionsNavButton);
    }

    private void setNavStyle(Button button, boolean active) {
        if (button == null) {
            return;
        }

        button.getStyleClass().removeAll(
                "admin-nav-button",
                "admin-nav-button-active"
        );

        button.getStyleClass().add(
                active ? "admin-nav-button-active" : "admin-nav-button"
        );
    }

    @FXML
    private void handleLogout() {
        try {
            cleanupRealtimeListRefresh();
            SessionContext.clear();

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/fxml/login.fxml")
            );
            loader.setCharset(StandardCharsets.UTF_8);

            Parent root = loader.load();
            Scene scene = new Scene(root, WINDOW_WIDTH, WINDOW_HEIGHT);

            var css = getClass().getResource(STYLE_CSS);
            if (css != null) {
                scene.getStylesheets().add(css.toExternalForm());
            }

            Stage stage = (Stage) usersTable.getScene().getWindow();
            stage.setTitle("AuctionHub - Đăng nhập");
            stage.setScene(scene);
            stage.show();
            WindowUtil.fitToScreen(stage);
        } catch (Exception e) {
            AlertUtil.showError(
                    "Đăng xuất thất bại",
                    readableError(e)
            );
        }
    }

    private String getCurrentAdminId() {
        if (SessionContext.getCurrentUser() == null
                || SessionContext.getCurrentUser().getId() == null
                || SessionContext.getCurrentUser().getId().isBlank()) {
            throw new IllegalStateException(
                    "Không xác định được tài khoản Admin. Vui lòng đăng nhập lại."
            );
        }

        return SessionContext.getCurrentUser().getId();
    }

    private boolean isUserActive(UserModel user) {
        if (user == null) {
            return false;
        }

        try {
            Object value = user.getClass().getMethod("isActive").invoke(user);
            return Boolean.TRUE.equals(value);
        } catch (Exception ignored) {
        }

        try {
            Object value = user.getClass().getMethod("getActive").invoke(user);
            return Boolean.TRUE.equals(value);
        } catch (Exception ignored) {
        }

        return true;
    }

    private boolean hasStatus(AuctionModel auction, String expectedStatus) {
        if (auction == null || expectedStatus == null) {
            return false;
        }

        String status = readTextProperty(auction, "getStatus");

        return expectedStatus.equalsIgnoreCase(status);
    }

    private String readTextProperty(Object object, String... getters) {
        if (object == null || getters == null) {
            return "";
        }

        for (String getter : getters) {
            try {
                Object value = object.getClass().getMethod(getter).invoke(object);

                if (value != null && !String.valueOf(value).isBlank()) {
                    return String.valueOf(value);
                }
            } catch (Exception ignored) {
            }
        }

        return "";
    }

    private void setLabel(Label label, long value) {
        if (label != null) {
            label.setText(String.valueOf(value));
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

    private String formatCurrency(double value) {
        NumberFormat format = NumberFormat.getInstance(new Locale("vi", "VN"));
        return format.format(value) + " VND";
    }
}