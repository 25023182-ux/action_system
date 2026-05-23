package controller;

import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import model.UserModel;
import service.ApiClient;
import service.RealtimeClient;
import util.AlertUtil;
import util.WindowUtil;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

public class LoginController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;

    @FXML private TextField registerUsernameField;
    @FXML private TextField emailField;
    @FXML private PasswordField registerPasswordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private ComboBox<String> roleBox;

    @FXML private TabPane tabPane;
    @FXML private Label statusLabel;

    @FXML
    public void initialize() {
        if (roleBox != null) {
            roleBox.getItems().setAll(
                    "BIDDER",
                    "SELLER"
            );
            roleBox.setValue("BIDDER");
        }

        if (statusLabel != null) {
            statusLabel.setText("");
            statusLabel.setVisible(false);
            statusLabel.setManaged(false);
        }
    }

    @FXML
    private void handleLogin() {
        String username = text(usernameField);
        String password = passwordField.getText() == null ? "" : passwordField.getText();

        if (username.isEmpty() || password.isEmpty()) {
            showStatus("Vui lòng nhập tên đăng nhập và mật khẩu.");
            AlertUtil.showError("Đăng nhập", "Tên đăng nhập và mật khẩu là bắt buộc.");
            return;
        }

        try {
            UserModel user = ApiClient.getInstance().login(username, password);
            SessionContext.setCurrentUser(user);

            String token = ApiClient.getInstance().getAuthToken();
            RealtimeClient.getInstance().connect(token);

            showStatus("Đăng nhập thành công.");
            navigateToDashboard(user);
        } catch (Exception e) {
            showStatus("Đăng nhập thất bại.");
            AlertUtil.showError("Đăng nhập thất bại", getErrorMessage(e));
        }
    }

    @FXML
    private void handleRegister() {
        String username = text(registerUsernameField);
        String email = text(emailField);
        String password = registerPasswordField.getText() == null ? "" : registerPasswordField.getText();
        String confirmPassword = confirmPasswordField.getText() == null ? "" : confirmPasswordField.getText();
        String role = roleBox == null || roleBox.getValue() == null ? "BIDDER" : roleBox.getValue();

        if (username.isEmpty() || email.isEmpty() || password.isEmpty() || confirmPassword.isEmpty()) {
            showStatus("Vui lòng nhập đầy đủ thông tin.");
            AlertUtil.showError("Đăng ký", "Vui lòng nhập đầy đủ thông tin.");
            return;
        }

        if (!isValidEmail(email)) {
            showStatus("Email không hợp lệ.");
            AlertUtil.showError("Đăng ký", "Vui lòng nhập email hợp lệ.");
            return;
        }

        if (password.length() < 6) {
            showStatus("Mật khẩu quá ngắn.");
            AlertUtil.showError("Đăng ký", "Mật khẩu phải có ít nhất 6 ký tự.");
            return;
        }

        if (!password.equals(confirmPassword)) {
            showStatus("Mật khẩu nhập lại không khớp.");
            AlertUtil.showError("Đăng ký", "Mật khẩu và xác nhận mật khẩu không khớp.");
            return;
        }

        if ("ADMIN".equalsIgnoreCase(role)) {
            showStatus("Không được đăng ký tài khoản Admin.");
            AlertUtil.showError("Đăng ký", "Tài khoản Admin phải được tạo sẵn bởi hệ thống.");
            return;
        }

        Task<Void> registerTask = new Task<>() {
            @Override
            protected Void call() throws Exception {
                ApiClient.getInstance().register(username, password, email, role);
                return null;
            }
        };

        registerTask.setOnSucceeded(event -> {
            clearRegisterForm();
            showStatus("Đăng ký thành công. Vui lòng đăng nhập.");
            AlertUtil.showSuccess("Đăng ký thành công. Vui lòng đăng nhập.");

            if (tabPane != null) {
                tabPane.getSelectionModel().select(0);
            }

            usernameField.setText(username);
            passwordField.clear();
        });

        registerTask.setOnFailed(event -> {
            Throwable exception = registerTask.getException();

            if (exception != null) {
                exception.printStackTrace();
                String errorMessage = getErrorMessage(exception);
                showStatus("Đăng ký thất bại.");
                AlertUtil.showError("Đăng ký thất bại", errorMessage);
            }
        });

        Thread thread = new Thread(registerTask, "RegisterTask");
        thread.setDaemon(true);
        thread.start();
    }

    @FXML
    private void handleGoToRegister() {
        openRegisterTab();
    }

    public void openRegisterTab() {
        if (tabPane != null && tabPane.getTabs().size() > 1) {
            tabPane.getSelectionModel().select(1);
        }
    }

    @FXML
    private void handleGoToLogin() {
        if (tabPane != null) {
            tabPane.getSelectionModel().select(0);
        }
    }

    private void navigateToDashboard(UserModel user) throws Exception {
        String fxml = user.isAdmin()
                ? "/fxml/admin-dashboard.fxml"
                : "/fxml/auction-list.fxml";

        FXMLLoader loader = new FXMLLoader(getClass().getResource(fxml));
        loader.setCharset(StandardCharsets.UTF_8);

        Parent root = loader.load();
        Scene scene = new Scene(root, 1200, 760);

        var css = getClass().getResource("/css/style.css");
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }

        Stage stage = (Stage) usernameField.getScene().getWindow();
        stage.setScene(scene);
        stage.setMinWidth(1100);
        stage.setMinHeight(700);
        stage.show();
        WindowUtil.fitToScreen(stage);
    }

    private void clearRegisterForm() {
        registerUsernameField.clear();
        emailField.clear();
        registerPasswordField.clear();
        confirmPasswordField.clear();

        if (roleBox != null) {
            roleBox.setValue("BIDDER");
        }
    }

    private String text(TextField field) {
        return field == null || field.getText() == null ? "" : field.getText().trim();
    }

    private boolean isValidEmail(String email) {
        return email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$");
    }

    private void showStatus(String message) {
        if (statusLabel != null) {
            statusLabel.setText("");
            statusLabel.setVisible(false);
            statusLabel.setManaged(false);
        }
    }

    private String getErrorMessage(Throwable exception) {
        if (exception instanceof ConnectException) {
            return "Không kết nối được server. Hãy kiểm tra server hoặc API URL.";
        }

        if (exception instanceof SocketTimeoutException) {
            return "Kết nối server quá lâu. Vui lòng thử lại.";
        }

        if (exception instanceof IOException) {
            String msg = exception.getMessage();

            if (msg != null && (msg.contains("401") || msg.contains("403") || msg.contains("Unauthorized"))) {
                return "Tên đăng nhập hoặc mật khẩu không đúng.";
            }

            return msg == null || msg.isBlank()
                    ? "Lỗi kết nối. Vui lòng thử lại."
                    : "Lỗi kết nối: " + msg;
        }

        String msg = exception == null ? null : exception.getMessage();

        if (msg != null && !msg.isBlank()) {
            return msg;
        }

        return "Thao tác thất bại. Vui lòng thử lại.";
    }
}