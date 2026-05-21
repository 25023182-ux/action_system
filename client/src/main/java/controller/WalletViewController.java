package controller;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import model.UserModel;
import model.WalletModel;
import model.WalletTransactionModel;
import service.ClientWalletService;
import util.AlertUtil;

import java.nio.charset.StandardCharsets;
import java.util.List;

public class WalletViewController {

    private static final int WINDOW_WIDTH = 1200;
    private static final int WINDOW_HEIGHT = 760;
    private static final String STYLE_CSS = "/css/style.css";
    private static final int POLLING_MILLIS = 10000;

    @FXML private BorderPane rootPane;

    @FXML private Label balanceLabel;
    @FXML private Label lockedBalanceLabel;
    @FXML private Label availableBalanceLabel;
    @FXML private TextField depositAmountField;
    @FXML private Button depositButton;
    @FXML private Label statusLabel;

    @FXML private VBox transactionListBox;

    private final ClientWalletService walletService = new ClientWalletService();

    private Timeline pollingTimeline;
    private boolean loading = false;

    @FXML
    public void initialize() {
        if (SessionContext.getCurrentUser() == null) {
            if (AlertUtil.showLoginRequired()) {
                navigateTo("/fxml/login.fxml", "Đăng nhập");
            }
            return;
        }

        refreshWallet();
        startPolling();
    }

    @FXML
    private void handleDeposit() {
        String userId = getCurrentUserId();

        if (userId == null || userId.isBlank()) {
            AlertUtil.showError("Không thể nạp tiền", "Vui lòng đăng nhập lại.");
            return;
        }

        double amount = readDepositAmount();

        if (amount <= 0) {
            AlertUtil.showError("Số tiền không hợp lệ", "Vui lòng nhập số tiền lớn hơn 0.");
            return;
        }

        setLoading(true);

        try {
            walletService.deposit(userId, amount);

            depositAmountField.clear();
            AlertUtil.showSuccess("Nạp tiền thành công.");

            refreshWallet();
        } catch (Exception e) {
            AlertUtil.showError("Nạp tiền thất bại", readableError(e));
        } finally {
            setLoading(false);
        }
    }

    @FXML
    private void handleRefresh() {
        refreshWallet();
    }

    @FXML
    private void handleBack() {
        stopPolling();
        navigateTo("/fxml/auction-list.fxml", "Trang chủ");
    }

    private void refreshWallet() {
        if (loading) {
            return;
        }

        String userId = getCurrentUserId();

        if (userId == null || userId.isBlank()) {
            return;
        }

        setLoading(true);

        try {
            WalletModel wallet = walletService.getWallet(userId);
            renderWallet(wallet);

            List<WalletTransactionModel> transactions =
                    walletService.getTransactions(userId);

            renderTransactions(transactions);

            setStatus("Đã cập nhật ví.");
        } catch (Exception e) {
            setStatus("Không thể tải dữ liệu ví.");
            AlertUtil.showError("Lỗi ví", readableError(e));
        } finally {
            setLoading(false);
        }
    }

    private void renderWallet(WalletModel wallet) {
        if (wallet == null) {
            balanceLabel.setText("0 VND");
            lockedBalanceLabel.setText("0 VND");
            availableBalanceLabel.setText("0 VND");
            return;
        }

        balanceLabel.setText(wallet.getFormattedBalance());
        lockedBalanceLabel.setText(wallet.getFormattedLockedBalance());
        availableBalanceLabel.setText(wallet.getFormattedAvailableBalance());
    }

    private void renderTransactions(List<WalletTransactionModel> transactions) {
        transactionListBox.getChildren().clear();

        if (transactions == null || transactions.isEmpty()) {
            VBox emptyBox = new VBox(8);
            emptyBox.setAlignment(Pos.CENTER);
            emptyBox.getStyleClass().add("bid-empty-box");

            Label title = new Label("Chưa có giao dịch nào");
            title.getStyleClass().add("section-title-small");

            Label sub = new Label("Các giao dịch nạp tiền, khóa tiền và thanh toán sẽ hiển thị tại đây.");
            sub.getStyleClass().add("hint-text");

            emptyBox.getChildren().addAll(title, sub);
            transactionListBox.getChildren().add(emptyBox);
            return;
        }

        for (int i = 0; i < transactions.size(); i++) {
            WalletTransactionModel tx = transactions.get(i);
            transactionListBox.getChildren().add(createTransactionRow(tx, i == 0));
        }
    }

    private HBox createTransactionRow(WalletTransactionModel tx, boolean latest) {
        HBox row = new HBox(12);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("bid-history-row");

        if (latest) {
            row.getStyleClass().add("bid-history-row-latest");
        }

        Label date = cell(tx.getFormattedDate(), 145, "bid-history-time");
        Label type = cell(tx.getTypeLabel(), 115, getTypeStyle(tx.getType()));
        Label amount = cell(tx.getFormattedAmount(), 150, "bid-history-amount");
        Label description = cell(tx.getDescription(), -1, "bid-history-bidder");
        Label balance = cell(tx.getFormattedBalanceChange(), 225, "bid-history-time");
        Label locked = cell(tx.getFormattedLockedChange(), 225, "bid-history-time");

        HBox.setHgrow(description, Priority.ALWAYS);

        row.getChildren().addAll(
                date,
                type,
                amount,
                description,
                balance,
                locked
        );

        return row;
    }

    private Label cell(String text, double width, String styleClass) {
        Label label = new Label(text == null || text.isBlank() ? "-" : text);
        label.setWrapText(true);
        label.getStyleClass().add(styleClass);

        if (width > 0) {
            label.setPrefWidth(width);
            label.setMinWidth(width);
            label.setMaxWidth(width);
        } else {
            label.setMaxWidth(Double.MAX_VALUE);
        }

        return label;
    }

    private String getTypeStyle(String type) {
        if (type == null) {
            return "bid-history-status";
        }

        return switch (type.trim().toUpperCase()) {
            case "DEPOSIT" -> "wallet-type-deposit";
            case "LOCK" -> "wallet-type-lock";
            case "UNLOCK" -> "wallet-type-unlock";
            case "PAYMENT" -> "wallet-type-payment";
            default -> "bid-history-status";
        };
    }

    private void startPolling() {
        stopPolling();

        pollingTimeline = new Timeline(
                new KeyFrame(Duration.millis(POLLING_MILLIS), event -> refreshWallet())
        );

        pollingTimeline.setCycleCount(Timeline.INDEFINITE);
        pollingTimeline.play();
    }

    private void stopPolling() {
        if (pollingTimeline != null) {
            pollingTimeline.stop();
            pollingTimeline = null;
        }
    }

    private double readDepositAmount() {
        if (depositAmountField == null || depositAmountField.getText() == null) {
            return -1;
        }

        String raw = depositAmountField.getText()
                .trim()
                .replace(",", "")
                .replace(" ", "");

        if (raw.isBlank()) {
            return -1;
        }

        try {
            return Double.parseDouble(raw);
        } catch (Exception e) {
            return -1;
        }
    }

    private String getCurrentUserId() {
        UserModel user = SessionContext.getCurrentUser();

        if (user == null) {
            return null;
        }

        return user.getId();
    }

    private void setLoading(boolean value) {
        loading = value;

        if (depositButton != null) {
            depositButton.setDisable(value);
        }
    }

    private void setStatus(String text) {
        if (statusLabel != null) {
            statusLabel.setText(text == null ? "" : text);
        }
    }

    private void navigateTo(String fxmlPath, String title) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
            loader.setCharset(StandardCharsets.UTF_8);
            Parent root = loader.load();

            Scene scene = new Scene(root, WINDOW_WIDTH, WINDOW_HEIGHT);
            addStylesheet(scene);

            Stage stage = (Stage) rootPane.getScene().getWindow();
            stage.setTitle("AuctionHub - " + title);
            stage.setScene(scene);
            stage.show();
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

    private String readableError(Exception e) {
        if (e == null || e.getMessage() == null || e.getMessage().isBlank()) {
            return "Có lỗi xảy ra.";
        }

        return e.getMessage();
    }
}