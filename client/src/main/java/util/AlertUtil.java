package util;

import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;

public final class AlertUtil {

    private AlertUtil() {}

    public static void showError(String title, String message) {
        show(AlertType.ERROR, title, message);
    }

    public static void showSuccess(String message) {
        show(AlertType.INFORMATION, "Success", message);
    }

    public static void showWarning(String message) {
        show(AlertType.WARNING, "Warning", message);
    }

    private static void show(AlertType type, String title, String message) {
        if (Platform.isFxApplicationThread()) {
            // Safe to show alert directly on FX thread
            Alert alert = new Alert(type);
            alert.setTitle(title);
            alert.setHeaderText(null);
            alert.setContentText(message);
            alert.showAndWait();
        } else {
            // Must show alert on FX thread - use Platform.runLater()
            Platform.runLater(() -> {
                Alert alert = new Alert(type);
                alert.setTitle(title);
                alert.setHeaderText(null);
                alert.setContentText(message);
                alert.showAndWait();
            });
        }
    }
}
