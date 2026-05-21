package util;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

public final class AlertUtil {

    private AlertUtil() {
    }

    public static void showError(String title, String message) {
        showMessage("error", "Lỗi", title, message, "Đóng");
    }

    public static void showSuccess(String message) {
        showMessage("success", "Thành công", "Thao tác thành công", message, "Hoàn tất");
    }

    public static void showWarning(String message) {
        showMessage("warning", "Cần chú ý", "Thông báo", message, "Đóng");
    }

    public static void showInfo(String title, String message) {
        showMessage("info", "Thông báo", title, message, "Đóng");
    }

    public static boolean showConfirm(String title, String message, String confirmText) {
        return showConfirmDialog("confirm", "Xác nhận", title, message, confirmText, "Đóng");
    }

    public static boolean showLoginRequired() {
        return showConfirmDialog(
                "warning",
                "Yêu cầu đăng nhập",
                "Bạn cần đăng nhập để sử dụng chức năng này.",
                "Đăng nhập để tiếp tục, hoặc đóng thông báo để ở lại màn hình hiện tại.",
                "Đăng nhập",
                "Đóng"
        );
    }

    private static void showMessage(String type,
                                    String badge,
                                    String title,
                                    String message,
                                    String buttonText) {
        runOnFxAndWait(() -> {
            Stage dialog = createBaseDialog();

            StackPane root = createOverlay();
            VBox card = createCard(type);

            Label icon = createIcon(type);
            Label badgeLabel = createBadge(badge);
            Label titleLabel = createTitle(title);
            Label messageLabel = createMessage(message, 440);

            Button close = createPrimaryButton(buttonText);
            close.setOnAction(e -> dialog.close());

            card.getChildren().addAll(icon, badgeLabel, titleLabel, messageLabel, close);
            root.getChildren().add(card);

            Scene scene = createTransparentScene(root);
            dialog.setScene(scene);
            dialog.showAndWait();
        });
    }

    private static boolean showConfirmDialog(String type,
                                             String badge,
                                             String title,
                                             String message,
                                             String confirmText,
                                             String cancelText) {
        final boolean[] accepted = {false};

        runOnFxAndWait(() -> {
            Stage dialog = createBaseDialog();

            StackPane root = createOverlay();
            VBox card = createCard(type);

            Label icon = createIcon(type);
            Label badgeLabel = createBadge(badge);
            Label titleLabel = createTitle(title);
            Label messageLabel = createMessage(message, 460);

            Button cancel = createGhostButton(cancelText);
            cancel.setOnAction(e -> {
                accepted[0] = false;
                dialog.close();
            });

            Button confirm = createPrimaryButton(confirmText);
            confirm.setOnAction(e -> {
                accepted[0] = true;
                dialog.close();
            });

            HBox actions = new HBox(12, cancel, confirm);
            actions.setAlignment(Pos.CENTER);

            card.getChildren().addAll(icon, badgeLabel, titleLabel, messageLabel, actions);
            root.getChildren().add(card);

            Scene scene = createTransparentScene(root);
            dialog.setScene(scene);
            dialog.showAndWait();
        });

        return accepted[0];
    }

    private static Stage createBaseDialog() {
        Stage dialog = new Stage(StageStyle.TRANSPARENT);
        dialog.initStyle(StageStyle.TRANSPARENT);
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setAlwaysOnTop(true);
        return dialog;
    }

    private static Scene createTransparentScene(StackPane root) {
        Scene scene = new Scene(root, 560, 360);
        scene.setFill(Color.TRANSPARENT);
        return scene;
    }

    private static StackPane createOverlay() {
        StackPane root = new StackPane();
        root.setPrefSize(560, 360);
        root.setAlignment(Pos.CENTER);
        root.setStyle("-fx-background-color: transparent;");
        return root;
    }

    private static VBox createCard(String type) {
        VBox card = new VBox(14);
        card.setAlignment(Pos.CENTER);
        card.setMaxWidth(500);
        card.setPadding(new Insets(28, 34, 30, 34));
        card.setStyle("""
                -fx-background-color: white;
                -fx-background-radius: 26;
                -fx-border-radius: 26;
                -fx-border-width: 1;
                -fx-border-color: rgba(226, 232, 240, 0.95);
                """);

        DropShadow shadow = new DropShadow();
        shadow.setRadius(28);
        shadow.setOffsetY(12);
        shadow.setColor(Color.rgb(15, 23, 42, 0.22));
        card.setEffect(shadow);

        Region accent = new Region();
        accent.setPrefHeight(5);
        accent.setMaxWidth(150);
        accent.setStyle("-fx-background-radius: 999; -fx-background-color: " + accentColor(type) + ";");

        card.getChildren().add(accent);
        return card;
    }

    private static Label createIcon(String type) {
        Label icon = new Label(iconFor(type));
        icon.setStyle("-fx-font-size: 34px;");
        return icon;
    }

    private static Label createBadge(String badge) {
        Label badgeLabel = new Label(safe(badge));
        badgeLabel.setStyle("""
                -fx-font-size: 12px;
                -fx-font-weight: 800;
                -fx-text-fill: #64748b;
                -fx-background-color: #f1f5f9;
                -fx-padding: 6 12;
                -fx-background-radius: 999;
                """);
        return badgeLabel;
    }

    private static Label createTitle(String title) {
        Label titleLabel = new Label(safe(title));
        titleLabel.setWrapText(true);
        titleLabel.setAlignment(Pos.CENTER);
        titleLabel.setStyle("""
                -fx-font-size: 22px;
                -fx-font-weight: 900;
                -fx-text-fill: #0f172a;
                """);
        return titleLabel;
    }

    private static Label createMessage(String message, double maxWidth) {
        Label messageLabel = new Label(safe(message));
        messageLabel.setWrapText(true);
        messageLabel.setMaxWidth(maxWidth);
        messageLabel.setAlignment(Pos.CENTER);
        messageLabel.setStyle("""
                -fx-font-size: 14px;
                -fx-text-fill: #475569;
                -fx-line-spacing: 4;
                """);
        return messageLabel;
    }

    private static Button createPrimaryButton(String text) {
        Button button = new Button(safe(text));
        button.setMinWidth(130);
        button.setMinHeight(42);
        button.setStyle("""
                -fx-background-color: linear-gradient(to right, #2563eb, #7c3aed);
                -fx-text-fill: white;
                -fx-font-size: 14px;
                -fx-font-weight: 800;
                -fx-background-radius: 14;
                -fx-cursor: hand;
                -fx-padding: 10 18;
                """);
        return button;
    }

    private static Button createGhostButton(String text) {
        Button button = new Button(safe(text));
        button.setMinWidth(110);
        button.setMinHeight(42);
        button.setStyle("""
                -fx-background-color: #f8fafc;
                -fx-text-fill: #334155;
                -fx-font-size: 14px;
                -fx-font-weight: 800;
                -fx-background-radius: 14;
                -fx-border-radius: 14;
                -fx-border-color: #e2e8f0;
                -fx-cursor: hand;
                -fx-padding: 10 18;
                """);
        return button;
    }

    private static String iconFor(String type) {
        return switch (type) {
            case "success" -> "✓";
            case "warning" -> "!";
            case "error" -> "×";
            default -> "i";
        };
    }

    private static String accentColor(String type) {
        return switch (type) {
            case "success" -> "#22c55e";
            case "warning" -> "#f59e0b";
            case "error" -> "#ef4444";
            default -> "#2563eb";
        };
    }

    private static String safe(String value) {
        return value == null || value.isBlank() ? "Thông báo" : value;
    }

    private static void runOnFxAndWait(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }
}