package config;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Cấu hình kết nối database.
 *
 * Thứ tự ưu tiên:
 * 1. Environment variables
 * 2. JVM system properties
 * 3. application.properties
 *
 * Nếu thiếu cấu hình thì báo lỗi.
 */
public class DatabaseConfig {

    private static DatabaseConfig instance;

    private final String url;
    private final String username;
    private final String password;

    private DatabaseConfig() {
        try {
            // Đọc application.properties nếu có
            Properties props = loadApplicationProperties();

            // Ưu tiên 1: Environment variables
            this.url = getConfigValue("DB_URL", System.getenv("DB_URL"),
                    () -> System.getProperty("db.url"),
                    () -> props.getProperty("db.url"),
                    "DB_URL (environment variable)");

            this.username = getConfigValue("DB_USERNAME", System.getenv("DB_USERNAME"),
                    () -> System.getProperty("db.username"),
                    () -> props.getProperty("db.username"),
                    "DB_USERNAME (environment variable)");

            this.password = getConfigValue("DB_PASSWORD", System.getenv("DB_PASSWORD"),
                    () -> System.getProperty("db.password"),
                    () -> props.getProperty("db.password"),
                    "DB_PASSWORD (environment variable)");

            // Extract host, port, database name from URL for logging
            String logInfo = extractDatabaseInfo(url);
            System.out.println("========================================");
            System.out.println("[DatabaseConfig] Database configuration loaded successfully");
            System.out.println("[DatabaseConfig] " + logInfo);
            System.out.println("[DatabaseConfig] Username: " + username);
            System.out.println("========================================");
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load database configuration: " + e.getMessage(), e);
        }
    }

    /**
     * Lấy thông tin database từ JDBC URL để log.
     */
    private String extractDatabaseInfo(String jdbcUrl) {
        try {
            // Example: jdbc:mysql://localhost:3306/auction_db?useSSL=false
            String[] parts = jdbcUrl.split("\\/\\/");
            if (parts.length < 2) {
                return "URL: " + jdbcUrl;
            }
            String hostPart = parts[1].split("\\?")[0]; // Remove query params
            String dbPart = hostPart.substring(hostPart.lastIndexOf("/") + 1);
            String hostAndPort = hostPart.substring(0, hostPart.lastIndexOf("/"));

            return "Database: " + dbPart + " | Host: " + hostAndPort;
        } catch (Exception e) {
            return "URL: " + jdbcUrl;
        }
    }

    /**
     * Đọc application.properties trong resources.
     */
    private Properties loadApplicationProperties() {
        Properties props = new Properties();
        try (InputStream input = DatabaseConfig.class.getClassLoader()
                .getResourceAsStream("application.properties")) {
            if (input != null) {
                props.load(input);
                System.out.println("[DB Config] Loaded application.properties");
            } else {
                System.out.println("[DB Config] application.properties not found, relying on env vars or JVM properties");
            }
        } catch (IOException e) {
            System.out.println("[DB Config] Warning: Could not read application.properties: " + e.getMessage());
        }
        return props;
    }

    /**
     * Lấy giá trị config theo thứ tự ưu tiên.
     */
    private String getConfigValue(String envVarName, String envValue,
                                  ConfigProvider systemPropProvider,
                                  ConfigProvider propsProvider,
                                  String configName) {
        // Ưu tiên 1: Environment variable
        if (envValue != null && !envValue.trim().isEmpty()) {
            return envValue;
        }

        // Ưu tiên 2: JVM system property
        String systemValue = systemPropProvider.get();
        if (systemValue != null && !systemValue.trim().isEmpty()) {
            return systemValue;
        }

        // Ưu tiên 3: application.properties
        String propsValue = propsProvider.get();
        if (propsValue != null && !propsValue.trim().isEmpty()) {
            return propsValue;
        }

        // Lỗi: không tìm thấy giá trị
        throw new IllegalStateException(
                String.format("Missing required database configuration: %s. " +
                                "Please set one of the following:\n" +
                                "  1. Environment variable: %s\n" +
                                "  2. JVM system property: %s\n" +
                                "  3. application.properties: %s",
                        configName, envVarName, configName.split("\\(")[0].trim().toLowerCase(), configName.split("\\(")[0].trim().toLowerCase()));
    }

    @FunctionalInterface
    private interface ConfigProvider {
        String get();
    }

    public static synchronized DatabaseConfig getInstance() {
        if (instance == null) {
            instance = new DatabaseConfig();
        }
        return instance;
    }

    public Connection getConnection() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("MySQL JDBC Driver not found. Please ensure mysql-connector-j is in classpath.", e);
        }
        return DriverManager.getConnection(url, username, password);
    }
}