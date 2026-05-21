package util;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class LocalImageStore {

    private static final Path STORE_FILE = Path.of("client-image-map.properties");

    private LocalImageStore() {
    }

    public static void saveImageForItem(String itemName, String imageUrl) {
        if (itemName == null || itemName.isBlank() || imageUrl == null || imageUrl.isBlank()) {
            return;
        }

        Properties properties = loadProperties();
        properties.setProperty(normalizeKey(itemName), imageUrl.trim());
        saveProperties(properties);
    }

    public static String getImageForItem(String itemName) {
        if (itemName == null || itemName.isBlank()) {
            return "";
        }

        Properties properties = loadProperties();
        return properties.getProperty(normalizeKey(itemName), "");
    }

    private static Properties loadProperties() {
        Properties properties = new Properties();

        if (!Files.exists(STORE_FILE)) {
            return properties;
        }

        try (InputStream inputStream = Files.newInputStream(STORE_FILE)) {
            properties.load(inputStream);
        } catch (IOException ignored) {
        }

        return properties;
    }

    private static void saveProperties(Properties properties) {
        try (OutputStream outputStream = Files.newOutputStream(STORE_FILE)) {
            properties.store(outputStream, "Local auction image map");
        } catch (IOException e) {
            throw new IllegalStateException("Cannot save local image map: " + e.getMessage(), e);
        }
    }

    private static String normalizeKey(String value) {
        return value.trim().toLowerCase()
                .replaceAll("\\s+", " ")
                .replace("đ", "d");
    }
}

