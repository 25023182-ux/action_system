package app;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import service.RealtimeClient;
import controller.SessionContext;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class MainApp extends Application {

    private static final String APP_TITLE = "AuctionHub - Online Bidding Platform";
    private static final int WINDOW_WIDTH = 1200;
    private static final int WINDOW_HEIGHT = 750;

    @Override
    public void start(Stage primaryStage) throws Exception {
        Locale.setDefault(new Locale("vi", "VN"));

        SessionContext.clear();

        Parent root = loadFXML("/fxml/auction-list.fxml");
        Scene scene = new Scene(root, WINDOW_WIDTH, WINDOW_HEIGHT);
        addStylesheet(scene, "/css/style.css");

        primaryStage.setTitle(APP_TITLE);
        primaryStage.setScene(scene);
        primaryStage.setMinWidth(1000);
        primaryStage.setMinHeight(650);
        primaryStage.setResizable(true);

        // Không bắt buộc. Nếu chưa có icon thì app vẫn chạy bình thường.
        addAppIcon(primaryStage, "/images/app-icon.png");

        primaryStage.show();
    }

    @Override
    public void stop() {
        RealtimeClient.getInstance().disconnect();
    }

    private Parent loadFXML(String path) throws Exception {
        URL resource = getClass().getResource(path);

        if (resource == null) {
            throw new IllegalStateException("FXML file not found: " + path);
        }

        FXMLLoader loader = new FXMLLoader(resource);
        loader.setCharset(StandardCharsets.UTF_8);
        return loader.load();
    }

    private void addStylesheet(Scene scene, String path) {
        URL css = getClass().getResource(path);

        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        } else {
            System.err.println("CSS file not found: " + path);
        }
    }

    private void addAppIcon(Stage stage, String path) {
        URL icon = getClass().getResource(path);

        if (icon != null) {
            stage.getIcons().add(new Image(icon.toExternalForm()));
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}