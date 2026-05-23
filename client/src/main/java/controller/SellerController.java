package controller;

import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import model.AuctionModel;
import service.ClientAuctionService;
import service.RealtimeClient;
import util.AlertUtil;
import util.LocalImageStore;
import util.WindowUtil;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

public class SellerController {

    private static final int WINDOW_WIDTH = 1200;
    private static final int WINDOW_HEIGHT = 760;
    private static final String STYLE_CSS = "/css/style.css";
    private static final String REALTIME_LISTENER_KEY = "seller-auction-list";

    private AuctionModel currentEditingAuction;
    private boolean editMode = false;

    @FXML private Label totalItemsLabel;
    @FXML private Label runningAuctionsLabel;
    @FXML private Label endedAuctionsLabel;
    @FXML private Label revenueLabel;

    @FXML private TextField itemNameField;
    @FXML private ComboBox<String> itemTypeBox;
    @FXML private TextField startPriceField;
    @FXML private TextField startTimeField;
    @FXML private TextField endTimeField;
    @FXML private TextField imageUrlField;
    @FXML private TextArea descriptionArea;

    @FXML private TableView<AuctionModel> sellerAuctionTable;
    @FXML private TableColumn<AuctionModel, String> itemNameColumn;
    @FXML private TableColumn<AuctionModel, String> priceColumn;
    @FXML private TableColumn<AuctionModel, String> statusColumn;
    @FXML private TableColumn<AuctionModel, String> endTimeColumn;

    private final ClientAuctionService clientAuctionService = new ClientAuctionService();
    private final ObservableList<AuctionModel> myAuctions = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        itemTypeBox.setItems(FXCollections.observableArrayList("ELECTRONICS", "ART", "VEHICLE"));
        itemTypeBox.setValue("ELECTRONICS");

        itemNameColumn.setCellValueFactory(new PropertyValueFactory<>("itemName"));

        priceColumn.setCellValueFactory(data ->
                new SimpleStringProperty(
                        formatCurrency(data.getValue().getCurrentPrice())
                )
        );

        statusColumn.setCellValueFactory(data ->
                new SimpleStringProperty(displaySellerStatus(data.getValue()))
        );

        endTimeColumn.setCellValueFactory(new PropertyValueFactory<>("endTime"));

        sellerAuctionTable.setItems(myAuctions);

        fillDefaultTimes();
        setupRealtimeListRefresh();
        loadMyAuctions();
    }

    @FXML
    private void handleChooseImage() {
        try {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Chọn ảnh sản phẩm");
            chooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter(
                            "Image Files",
                            "*.png",
                            "*.jpg",
                            "*.jpeg"
                    )
            );

            File selected = chooser.showOpenDialog(itemNameField.getScene().getWindow());

            if (selected == null) {
                return;
            }

            if (!selected.exists() || !selected.isFile()) {
                throw new IllegalStateException("File ảnh không tồn tại.");
            }

            if (selected.length() == 0) {
                throw new IllegalStateException("File ảnh đang rỗng, vui lòng chọn ảnh khác.");
            }

            String lowerName = selected.getName().toLowerCase(Locale.ROOT);
            if (!(lowerName.endsWith(".png") || lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg"))) {
                throw new IllegalStateException("Chỉ hỗ trợ ảnh PNG, JPG hoặc JPEG.");
            }

            Path uploadDir = Path.of("uploads", "auctions");
            Files.createDirectories(uploadDir);

            String safeFileName = System.currentTimeMillis()
                    + "_"
                    + selected.getName().replaceAll("[^a-zA-Z0-9._-]", "_");

            Path target = uploadDir.resolve(safeFileName);
            Files.copy(selected.toPath(), target, StandardCopyOption.REPLACE_EXISTING);

            if (!Files.exists(target) || Files.size(target) == 0) {
                throw new IllegalStateException("Ảnh upload bị lỗi hoặc rỗng.");
            }

            imageUrlField.setText("uploads/auctions/" + target.getFileName().toString());
        } catch (Exception e) {
            AlertUtil.showError("Lỗi chọn ảnh", readableError(e));
        }
    }

    @FXML
    private void handleCreateAuction() {
        try {
            AuctionForm form = readAndValidateForm();

            if (editMode && currentEditingAuction != null) {
                String currentSellerId = getCurrentSellerId();

                clientAuctionService.updateAuction(
                        currentEditingAuction.getId(),
                        currentSellerId,
                        form.itemName(),
                        form.description(),
                        form.startPrice(),
                        form.startTime(),
                        form.endTime(),
                        form.imageUrl(),
                        form.itemType()
                );

                if (form.imageUrl() != null && !form.imageUrl().isBlank()) {
                    LocalImageStore.saveImageForItem(
                            form.itemName(),
                            form.imageUrl()
                    );
                }

                AlertUtil.showSuccess("Cập nhật phiên đấu giá thành công.");

                editMode = false;
                currentEditingAuction = null;
                itemTypeBox.setDisable(false);
            } else {
                String sellerId = getCurrentSellerId();

                clientAuctionService.createAuction(
                        form.itemName(),
                        form.description(),
                        form.startPrice(),
                        form.itemType(),
                        form.startTime(),
                        form.endTime(),
                        sellerId,
                        form.imageUrl()
                );

                if (form.imageUrl() != null && !form.imageUrl().isBlank()) {
                    LocalImageStore.saveImageForItem(
                            form.itemName(),
                            form.imageUrl()
                    );
                }

                AlertUtil.showSuccess("Tạo phiên đấu giá thành công.");
            }

            clearForm();
            loadMyAuctions();
        } catch (Exception e) {
            AlertUtil.showError(
                    "Thao tác thất bại",
                    readableError(e)
            );
        }
    }

    @FXML
    private void handleDeleteAuction() {
        AuctionModel selected = sellerAuctionTable.getSelectionModel().getSelectedItem();

        if (selected == null) {
            AlertUtil.showWarning("Vui lòng chọn một phiên đấu giá trước.");
            return;
        }

        try {
            clientAuctionService.deleteAuction(
                    selected.getId(),
                    getCurrentSellerId()
            );

            AlertUtil.showSuccess("Xóa phiên đấu giá thành công.");
            loadMyAuctions();
        } catch (Exception e) {
            AlertUtil.showError("Xóa phiên thất bại", readableError(e));
        }
    }

    @FXML
    private void handleEditAuction() {
        AuctionModel selected = sellerAuctionTable.getSelectionModel().getSelectedItem();

        if (selected == null) {
            AlertUtil.showWarning("Vui lòng chọn một phiên đấu giá trước.");
            return;
        }

        if (!"OPEN".equalsIgnoreCase(selected.getStatus())) {
            AlertUtil.showWarning("Chỉ được sửa phiên đấu giá khi phiên chưa bắt đầu.");
            return;
        }

        currentEditingAuction = selected;
        editMode = true;

        itemNameField.setText(selected.getItemName());
        descriptionArea.setText(selected.getDescription());
        startPriceField.setText(String.valueOf(selected.getStartPrice()));
        startTimeField.setText(selected.getStartTime());
        endTimeField.setText(selected.getEndTime());
        imageUrlField.setText(selected.getImageUrl());

        String type = selected.getItemType();

        if (type == null || type.isBlank()) {
            type = "ELECTRONICS";
        }

        itemTypeBox.setValue(type);
        itemTypeBox.setDisable(false);

        AlertUtil.showInfo(
                "Chế độ chỉnh sửa",
                "Bạn đang chỉnh sửa phiên: " + selected.getItemName()
        );
    }

    @FXML
    private void handleRefresh() {
        loadMyAuctions();
    }

    @FXML
    private void handleBack() {
        cleanupRealtimeListRefresh();
        navigateTo("/fxml/auction-list.fxml", "Trang chủ", false);
    }

    @FXML
    private void handleLogout() {
        try {
            cleanupRealtimeListRefresh();
            SessionContext.clear();
            navigateTo("/fxml/login.fxml", "Đăng nhập", false);
        } catch (Exception e) {
            AlertUtil.showError("Đăng xuất thất bại", readableError(e));
        }
    }

    private void loadMyAuctions() {
        try {
            String sellerId = getCurrentSellerId();
            List<AuctionModel> list = clientAuctionService.getAuctionsBySeller(sellerId);

            myAuctions.setAll(list);
            updateSummary(list);
        } catch (Exception e) {
            AlertUtil.showError("Không thể tải danh sách phiên", readableError(e));
        }
    }

    private String getCurrentSellerId() {
        if (SessionContext.getCurrentUser() == null || SessionContext.getCurrentUser().getId() == null) {
            throw new IllegalStateException("Không xác định được tài khoản Seller. Vui lòng đăng nhập lại.");
        }

        return SessionContext.getCurrentUser().getId();
    }

    private AuctionForm readAndValidateForm() {
        String itemName = text(itemNameField);
        String itemType = itemTypeBox.getValue();

        if ((itemType == null || itemType.isBlank())
                && editMode
                && currentEditingAuction != null) {
            itemType = currentEditingAuction.getItemType();
        }

        String description = descriptionArea.getText() == null ? "" : descriptionArea.getText().trim();
        String imageUrl = text(imageUrlField);

        if (itemName.isBlank()) {
            throw new IllegalArgumentException("Tên sản phẩm không được để trống.");
        }

        if (itemType == null || itemType.isBlank()) {
            throw new IllegalArgumentException("Loại sản phẩm không được để trống.");
        }

        double startPrice = parseStartPrice();

        if (startPrice <= 0) {
            throw new IllegalArgumentException("Giá khởi điểm phải lớn hơn 0.");
        }

        LocalDateTime startTime;
        LocalDateTime endTime;

        try {
            startTime = LocalDateTime.parse(text(startTimeField));
            endTime = LocalDateTime.parse(text(endTimeField));
        } catch (Exception e) {
            throw new IllegalArgumentException("Thời gian phải đúng dạng yyyy-MM-ddTHH:mm:ss.");
        }

        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("Thời gian kết thúc phải sau thời gian bắt đầu.");
        }

        return new AuctionForm(
                itemName,
                description,
                startPrice,
                itemType,
                startTime,
                endTime,
                imageUrl
        );
    }

    private double parseStartPrice() {
        try {
            return Double.parseDouble(text(startPriceField).replace(",", "").replace(" ", ""));
        } catch (Exception e) {
            throw new IllegalArgumentException("Giá khởi điểm không hợp lệ.");
        }
    }

    private void updateSummary(List<AuctionModel> auctions) {
        int total = auctions == null ? 0 : auctions.size();

        long running = auctions == null
                ? 0
                : auctions.stream()
                .filter(a -> isRunning(a.getStatus()))
                .count();

        long ended = auctions == null
                ? 0
                : auctions.stream()
                .filter(a -> isEnded(a.getStatus()))
                .count();

        double revenue = auctions == null
                ? 0
                : auctions.stream()
                .filter(a -> isEnded(a.getStatus()))
                .mapToDouble(AuctionModel::getCurrentPrice)
                .sum();

        totalItemsLabel.setText(String.valueOf(total));
        runningAuctionsLabel.setText(String.valueOf(running));
        endedAuctionsLabel.setText(String.valueOf(ended));
        revenueLabel.setText(formatCurrency(revenue));
    }

    private String displaySellerStatus(AuctionModel auction) {
        if (auction == null || auction.getStatus() == null) {
            return "Không xác định";
        }

        String status = auction.getStatus().trim().toUpperCase(Locale.ROOT);

        return switch (status) {
            case "OPEN" -> "Sắp diễn ra";
            case "RUNNING", "LIVE" -> "Đang diễn ra";
            case "PAID" -> "Đã thanh toán";
            case "FINISHED", "ENDED" -> hasWinner(auction) ? "Chờ thanh toán" : "Đã kết thúc";
            case "CANCELED", "CANCELLED" -> "Đã hủy";
            default -> auction.getStatus();
        };
    }

    private boolean hasWinner(AuctionModel auction) {
        if (auction == null) {
            return false;
        }

        String winner = auction.getCurrentWinner();
        if (winner != null && !winner.isBlank()) {
            return true;
        }

        try {
            Object winnerId = auction.getClass().getMethod("getCurrentWinnerId").invoke(auction);
            return winnerId != null && !String.valueOf(winnerId).isBlank();
        } catch (Exception ignored) {
            return false;
        }
    }

    private boolean isRunning(String status) {
        if (status == null) {
            return false;
        }

        String s = status.toUpperCase(Locale.ROOT);
        return s.equals("RUNNING") || s.equals("OPEN") || s.equals("LIVE");
    }

    private boolean isEnded(String status) {
        if (status == null) {
            return false;
        }

        String s = status.toUpperCase(Locale.ROOT);
        return s.equals("FINISHED") || s.equals("ENDED") || s.equals("PAID");
    }

    private void clearForm() {
        itemNameField.clear();
        descriptionArea.clear();
        startPriceField.clear();
        imageUrlField.clear();

        itemTypeBox.setDisable(false);
        itemTypeBox.setValue("ELECTRONICS");

        editMode = false;
        currentEditingAuction = null;

        fillDefaultTimes();
    }

    private void fillDefaultTimes() {
        LocalDateTime start = LocalDateTime.now().plusMinutes(1).withSecond(0).withNano(0);
        LocalDateTime end = start.plusDays(3);

        startTimeField.setText(start.toString());
        endTimeField.setText(end.toString());
    }

    private void navigateTo(String fxmlPath, String title, boolean clearSession) {
        try {
            if (clearSession) {
                SessionContext.clear();
            }

            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
            loader.setCharset(StandardCharsets.UTF_8);
            Parent root = loader.load();

            Scene scene = new Scene(root, WINDOW_WIDTH, WINDOW_HEIGHT);
            addStylesheet(scene);

            Stage stage = (Stage) sellerAuctionTable.getScene().getWindow();
            stage.setTitle("AuctionHub - " + title);
            stage.setScene(scene);
            stage.show();
            WindowUtil.fitToScreen(stage);
        } catch (Exception e) {
            AlertUtil.showError("Không thể chuyển trang", readableError(e));
        }
    }

    private void addStylesheet(Scene scene) {
        var css = getClass().getResource(STYLE_CSS);

        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }
    }

    private String text(TextField field) {
        return field.getText() == null ? "" : field.getText().trim();
    }

    private String formatCurrency(double value) {
        NumberFormat format = NumberFormat.getInstance(new Locale("vi", "VN"));
        return format.format(value) + " VND";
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

    private record AuctionForm(
            String itemName,
            String description,
            double startPrice,
            String itemType,
            LocalDateTime startTime,
            LocalDateTime endTime,
            String imageUrl
    ) {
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

            Platform.runLater(this::loadMyAuctions);
        });
    }

    private void cleanupRealtimeListRefresh() {
        RealtimeClient.getInstance().removeAuctionEventListener(REALTIME_LISTENER_KEY);
    }
}