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
        }
    }

    @FXML
    private void handleLogin() {
        String username = text(usernameField);
        String password = passwordField.getText() == null ? "" : passwordField.getText();

        if (username.isEmpty() || password.isEmpty()) {
            showStatus("Vui lÃ²ng nháº­p tÃªn Ä‘Äƒng nháº­p vÃ  máº­t kháº©u.");
            AlertUtil.showError("Login", "Username and password are required.");
            return;
        }

        try {
            UserModel user = ApiClient.getInstance().login(username, password);
            SessionContext.setCurrentUser(user);

            String token = ApiClient.getInstance().getAuthToken();
            RealtimeClient.getInstance().connect(token);

            showStatus("ÄÄƒng nháº­p thÃ nh cÃ´ng.");
            navigateToDashboard(user);
        } catch (Exception e) {
            showStatus("ÄÄƒng nháº­p tháº¥t báº¡i.");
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
            showStatus("Vui lÃ²ng nháº­p Ä‘áº§y Ä‘á»§ thÃ´ng tin.");
            AlertUtil.showError("Register", "All fields are required.");
            return;
        }

        if (!isValidEmail(email)) {
            showStatus("Email khÃ´ng há»£p lá»‡.");
            AlertUtil.showError("Register", "Please enter a valid email address.");
            return;
        }

        if (password.length() < 6) {
            showStatus("Máº­t kháº©u quÃ¡ ngáº¯n.");
            AlertUtil.showError("Register", "Password must be at least 6 characters.");
            return;
        }

        if (!password.equals(confirmPassword)) {
            showStatus("Máº­t kháº©u nháº­p láº¡i khÃ´ng khá»›p.");
            AlertUtil.showError("Register", "Password and confirm password do not match.");
            return;
        }

        if ("ADMIN".equalsIgnoreCase(role)) {
            showStatus("KhÃ´ng Ä‘Æ°á»£c Ä‘Äƒng kÃ½ tÃ i khoáº£n Admin.");
            AlertUtil.showError("Register", "Admin account must be created by system seed/database.");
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
            showStatus("ÄÄƒng kÃ½ thÃ nh cÃ´ng. Vui lÃ²ng Ä‘Äƒng nháº­p.");
            AlertUtil.showSuccess("Registration successful! Please log in.");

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
                showStatus("ÄÄƒng kÃ½ tháº¥t báº¡i.");
                AlertUtil.showError("Registration Failed", errorMessage);
            }
        });

        // Start registration task on background thread (non-blocking)
        new Thread(registerTask, "RegisterTask").start();
    }

    @FXML
    private void handleGoToRegister() {
        if (tabPane != null) {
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
            statusLabel.setText(message);
        }
    }

    /**
     * Convert exception to user-readable error message
     */
    private String getErrorMessage(Throwable exception) {
        if (exception instanceof ConnectException) {
            // Server not reachable
            return "KhÃ´ng káº¿t ná»‘i Ä‘Æ°á»£c server. HÃ£y kiá»ƒm tra server/API URL.";
        } else if (exception instanceof SocketTimeoutException) {
            // Connection timeout
            return "Káº¿t ná»‘i server quÃ¡ lÃ¢u. Vui lÃ²ng thá»­ láº¡i.";
        } else if (exception instanceof IOException) {
            // IO error - check for auth failure in message
            String msg = exception.getMessage();
            if (msg != null && (msg.contains("401") || msg.contains("403") || msg.contains("Unauthorized"))) {
                return "TÃªn Ä‘Äƒng nháº­p hoáº·c máº­t kháº©u khÃ´ng Ä‘Ãºng.";
            }
            return "Lá»—i káº¿t ná»‘i: " + msg;
        } else {
            // Generic error - try to use exception message
            String msg = exception.getMessage();
            if (msg != null && !msg.isEmpty()) {
                return msg;
            }
            return "Thao tÃ¡c tháº¥t báº¡i. Vui lÃ²ng thá»­ láº¡i.";
        }
    }
}
