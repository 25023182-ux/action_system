package util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Utility Ä‘á»ƒ Ä‘á»c config cho client exe.
 * Thá»© tá»± Æ°u tiÃªn: system property > env > client-config.properties (multiple locations) > bundled config > default.
 *
 * TÃ¬m client-config.properties á»Ÿ:
 * 1. current working directory
 * 2. user.dir (system property java.user.dir)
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

        // 3. client-config.properties cáº¡nh exe/current working directory
        value = loadFromConfigFile(key, Paths.get("client-config.properties"));
        if (value != null) {
            return value;
        }

        // 4. client-config.properties á»Ÿ user.dir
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
