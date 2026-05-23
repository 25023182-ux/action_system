package util;

import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.stage.Screen;
import javafx.stage.Stage;

public final class WindowUtil {

    private static Stage primaryStage;

    private WindowUtil() {
    }

    public static void init(Stage stage) {
        if (stage == null) {
            return;
        }

        primaryStage = stage;
        primaryStage.setResizable(true);

        primaryStage.sceneProperty().addListener((obs, oldScene, newScene) -> {
            fitToScreen(primaryStage);
        });

        fitToScreen(primaryStage);
    }

    public static void fitToScreen(Stage stage) {
        if (stage == null) {
            return;
        }

        Runnable action = () -> {
            Rectangle2D bounds = Screen.getPrimary().getVisualBounds();

            stage.setResizable(true);
            stage.setIconified(false);

            stage.setX(bounds.getMinX());
            stage.setY(bounds.getMinY());
            stage.setWidth(bounds.getWidth());
            stage.setHeight(bounds.getHeight());
        };

        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }

    public static void fitPrimaryStageToScreen() {
        fitToScreen(primaryStage);
    }
}