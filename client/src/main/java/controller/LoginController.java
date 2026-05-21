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

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;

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
            statusLabel.managedProperty().bind(statusLabel.visibleProperty());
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
            AlertUtil.showError("Login Failed", e.getMessage());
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
            AlertUtil.showError("Đăng ký", "Vui lòng nhập đầy đủ thông tin.");            AlertUtil.showError("Register", "All fields are required.");
            return;
        }

        if (!isValidEmail(email)) {
            showStatus("Email không hợp lệ.");
            AlertUtil.showError("Đăng ký", "Vui lòng nhập email hợp lệ.");            AlertUtil.showError("Register", "Please enter a valid email address.");
            return;
        }

        if (password.length() < 6) {
            showStatus("Mật khẩu quá ngắn.");
            AlertUtil.showError("Đăng ký", "Mật khẩu phải có ít nhất 6 ký tự.");            AlertUtil.showError("Register", "Password must be at least 6 characters.");
            return;
        }

        if (!password.equals(confirmPassword)) {
            showStatus("Mật khẩu nhập lại không khớp.");
            AlertUtil.showError("Đăng ký", "Mật khẩu và xác nhận mật khẩu không khớp.");            AlertUtil.showError("Register", "Password and confirm password do not match.");
            return;
        }

        if ("ADMIN".equalsIgnoreCase(role)) {
            showStatus("Không được đăng ký tài khoản Admin.");
            AlertUtil.showError("Đăng ký", "Tài khoản Admin phải được tạo sẵn bởi hệ thống.");            AlertUtil.showError("Register", "Admin account must be created by system seed/database.");
            return;
        }

        // Run registration in background task to avoid blocking UI thread
        Task<?> registerTask = new Task<Void>() {
            @Override
            protected Void call() throws Exception {
                ApiClient.getInstance().register(username, password, email, role);
                return null;
            }
        };

        // On registration success (runs on FX thread)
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

        // On registration failure (runs on FX thread)
        registerTask.setOnFailed(event -> {
            Throwable exception = registerTask.getException();
            if (exception != null) {
                exception.printStackTrace();
                String errorMessage = getErrorMessage(exception);
                showStatus("Đăng ký thất bại.");
                AlertUtil.showError("Đăng ký thất bại", errorMessage);
            }
        });

        // Start registration task on background thread (non-blocking)
        new Thread(registerTask, "RegisterTask").start();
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

        Parent root = FXMLLoader.load(getClass().getResource(fxml));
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
            statusLabel.setText(message == null ? "" : message);
            statusLabel.setVisible(message != null && !message.isBlank());
        }
    }
    /**
     * Convert exception to user-readable error message
     */
    private String getErrorMessage(Throwable exception) {
        if (exception instanceof ConnectException) {
            // Server not reachable
            return "Không kết nối được server. Hãy kiểm tra server hoặc API URL.";        } else if (exception instanceof SocketTimeoutException) {
            // Connection timeout
            return "Kết nối server quá lâu. Vui lòng thử lại.";
        } else if (exception instanceof IOException) {
            // IO error - check for auth failure in message
            String msg = exception.getMessage();
            if (msg != null && (msg.contains("401") || msg.contains("403") || msg.contains("Unauthorized"))) {
                return "Tên đăng nhập hoặc mật khẩu không đúng.";
            }
            return "Lỗi kết nối: " + msg;
        } else {
            // Generic error - try to use exception message
            String msg = exception.getMessage();
            if (msg != null && !msg.isEmpty()) {
                return msg;
            }
            return "Thao tác thất bại. Vui lòng thử lại.";
        }
    }
}
