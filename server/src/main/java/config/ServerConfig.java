package config;

/**
 * Cáº¥u hÃ¬nh server: HTTP API port vÃ  realtime event port.
 *
 * LÆ°u Ã½:
 * - Server hiá»‡n dÃ¹ng SSE, khÃ´ng pháº£i WebSocket tháº­t.
 * - Giá»¯ thÃªm getWsPort() Ä‘á»ƒ MainServer cÅ© váº«n khÃ´ng lá»—i náº¿u chá»— khÃ¡c Ä‘ang gá»i.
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

    /**
     * Backward compatible: code cÅ© gá»i getWsPort() váº«n cháº¡y.
     */
    public int getWsPort() {
        return realtimePort;
    }
}
