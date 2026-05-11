import com.sun.net.httpserver.HttpServer;
import controller.AdminController;
import controller.AuctionController;
import controller.AutoBidController;
import controller.BidController;
import controller.ItemController;
import controller.UserController;
import manager.AuctionManager;
import realtime.AuctionNotifier;
import realtime.RealtimeServer;
import repository.AuctionRepository;
import repository.AutoBidRepository;
import repository.BidRepository;
import repository.ItemRepository;
import repository.UserRepository;
import service.AuctionService;
import service.AutoBidService;
import service.BiddingService;
import service.ItemService;
import service.UserService;

import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainServer {

    private static final int HTTP_PORT = 8080;
    private static final int REALTIME_PORT = 8081;
    private static final int THREAD_POOL_SIZE = 10;

    public static void main(String[] args) {
        HttpServer httpServer = null;
        RealtimeServer realtimeServer = null;
        ExecutorService executor = null;

        try {
            // Khởi tạo các repository dùng để thao tác với database.
            UserRepository userRepository = new UserRepository();
            ItemRepository itemRepository = new ItemRepository();
            AuctionRepository auctionRepository = new AuctionRepository();
            BidRepository bidRepository = new BidRepository();
            AutoBidRepository autoBidRepository = new AutoBidRepository();

            // Khởi tạo các service nghiệp vụ chính của hệ thống.
            UserService userService = new UserService(userRepository);
            ItemService itemService = new ItemService(itemRepository);
            AuctionService auctionService = new AuctionService(auctionRepository, itemRepository);

            AutoBidService autoBidService = new AutoBidService(
                    auctionRepository,
                    bidRepository,
                    autoBidRepository
            );

            BiddingService biddingService = new BiddingService(
                    auctionRepository,
                    bidRepository,
                    userRepository,
                    itemRepository,
                    auctionService,
                    autoBidService
            );

            // Khởi tạo AuctionManager để đồng bộ trạng thái phiên khi server chạy lại.
            AuctionManager auctionManager = AuctionManager.getInstance();
            auctionManager.init(
                    auctionRepository,
                    auctionService,
                    AuctionNotifier.getInstance()
            );
            auctionManager.synchronizeAuctionStatesOnStartup();

            // Khởi tạo HTTP server và đăng ký các REST API.
            httpServer = HttpServer.create(new InetSocketAddress(HTTP_PORT), 0);

            httpServer.createContext("/api/users", new UserController(userService));
            httpServer.createContext("/api/auth", new UserController(userService));
            httpServer.createContext("/api/items", new ItemController(itemService));
            httpServer.createContext("/api/auctions", new AuctionController(auctionService, itemService));
            httpServer.createContext("/api/bids", new BidController(biddingService));
            httpServer.createContext("/api/auto-bids", new AutoBidController(autoBidService));
            httpServer.createContext("/api/admin", new AdminController(userService, auctionService));

            executor = Executors.newFixedThreadPool(THREAD_POOL_SIZE);
            httpServer.setExecutor(executor);
            httpServer.start();

            System.out.println("HTTP Server started on port " + HTTP_PORT);

            // Khởi tạo WebSocket server cho realtime.
            // Quan trọng: phải đăng ký realtimeServer vào AuctionNotifier.
            // Nếu không đăng ký, BiddingService có notifyObservers nhưng client sẽ không nhận realtime ngay.
            realtimeServer = new RealtimeServer(REALTIME_PORT);
            AuctionNotifier.getInstance().register(realtimeServer);
            realtimeServer.start();

            System.out.println("Realtime Server started on port " + REALTIME_PORT);

            // Khi tắt chương trình thì dọn tài nguyên cho sạch.
            HttpServer finalHttpServer = httpServer;
            RealtimeServer finalRealtimeServer = realtimeServer;
            ExecutorService finalExecutor = executor;

            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                System.out.println("Stopping server...");

                try {
                    AuctionManager.getInstance().shutdown();
                } catch (Exception e) {
                    System.err.println("Error while shutting down AuctionManager: " + e.getMessage());
                }

                if (finalHttpServer != null) {
                    finalHttpServer.stop(0);
                }

                if (finalRealtimeServer != null) {
                    try {
                        AuctionNotifier.getInstance().unregister(finalRealtimeServer);
                        finalRealtimeServer.stop();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        System.err.println("Realtime server stop interrupted: " + e.getMessage());
                    } catch (Exception e) {
                        System.err.println("Error while stopping realtime server: " + e.getMessage());
                    }
                }

                if (finalExecutor != null) {
                    finalExecutor.shutdownNow();
                }
            }));

        } catch (Exception e) {
            System.err.println("Server failed to start: " + e.getMessage());
            e.printStackTrace();

            // Nếu server lỗi khi khởi động thì dọn tài nguyên đã mở.
            if (httpServer != null) {
                httpServer.stop(0);
            }

            if (realtimeServer != null) {
                try {
                    AuctionNotifier.getInstance().unregister(realtimeServer);
                    realtimeServer.stop();
                } catch (Exception ignored) {
                }
            }

            if (executor != null) {
                executor.shutdownNow();
            }
        }
    }
}