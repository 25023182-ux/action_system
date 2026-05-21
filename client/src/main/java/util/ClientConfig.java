package util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Utility đọc config cho client.
 *
 * Thứ tự ưu tiên:
 * 1. System property
 * 2. Environment variable
 * 3. client-config.properties
 * 4. bundled config
 * 5. default
 *
 * Tìm client-config.properties ở:
 * 1. current working directory
 * 2. user.dir
 * 3. classpath resources
 */
public class ClientConfig {

    public static String get(String key, String defaultValue) {
        // 1. System property (highest priority)
        String value = System.getProperty(key);
        if (value != null && !value.trim().isEmpty()) {
            return value;
        }

        // 2. Environment variable (key.replace('.', '_').toUpperCase())
        value = System.getenv(key.replace('.', '_').toUpperCase());
        if (value != null && !value.trim().isEmpty()) {
            return value;
        }

        // 3. client-config.properties cạnh file exe
        value = loadFromConfigFile(key, Paths.get("client-config.properties"));
        if (value != null) {
            return value;
        }

        // 4. client-config.properties ở user.dir
        String userDir = System.getProperty("user.dir");
        if (userDir != null && !userDir.isBlank()) {
            value = loadFromConfigFile(key, Paths.get(userDir, "client-config.properties"));
            if (value != null) {
                return value;
            }
        }

        // 5. Bundled config trong resources
        value = loadFromResources(key);
        if (value != null) {
            return value;
        }

        // 6. Default
        return defaultValue;
    }

    private static String loadFromConfigFile(String key, Path configFile) {
        if (!Files.exists(configFile)) {
            return null;
        }

        try (InputStream in = Files.newInputStream(configFile)) {
            Properties props = new Properties();
            props.load(in);
            String value = props.getProperty(key);
            if (value != null && !value.trim().isEmpty()) {
                System.out.println("[ClientConfig] Loaded " + key + " from " + configFile.toAbsolutePath());
                return value;
            }
        } catch (IOException e) {
            System.err.println("[ClientConfig] Warning: Could not load " + configFile + ": " + e.getMessage());
        }

        return null;
    }

    private static String loadFromResources(String key) {
        try (InputStream in = ClientConfig.class.getResourceAsStream("/client-config.properties")) {
            if (in != null) {
                Properties props = new Properties();
                props.load(in);
                String value = props.getProperty(key);
                if (value != null && !value.trim().isEmpty()) {
                    System.out.println("[ClientConfig] Loaded " + key + " from bundled config");
                    return value;
                }
            }
        } catch (IOException e) {
            System.err.println("[ClientConfig] Warning: Could not load bundled config: " + e.getMessage());
        }

        return null;
    }
}
