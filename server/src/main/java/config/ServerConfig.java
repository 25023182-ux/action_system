package config;

/**
 * Cấu hình port cho server.
 *
 * Lưu ý:
 * - Server đang dùng SSE realtime.
 * - Giữ getWsPort() để code cũ vẫn chạy.
 */
public class ServerConfig {

    private static ServerConfig instance;

    private final int httpPort;
    private final int realtimePort;

    private ServerConfig() {
        this.httpPort = Integer.parseInt(
                System.getProperty("server.http.port", "8080")
        );

        this.realtimePort = Integer.parseInt(
                System.getProperty("server.realtime.port",
                        System.getProperty("server.ws.port", "8081"))
        );
    }

    public static synchronized ServerConfig getInstance() {
        if (instance == null) {
            instance = new ServerConfig();
        }
        return instance;
    }

    public int getHttpPort() {
        return httpPort;
    }

    public int getRealtimePort() {
        return realtimePort;
    }

    public int getWsPort() {
        return realtimePort;
    }
}