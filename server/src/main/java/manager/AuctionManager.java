package manager;

import enums.AuctionStatus;
import exception.AuctionNotFoundException;
import model.auction.Auction;
import realtime.AuctionNotifier;
import repository.AuctionRepository;
import service.AuctionService;

import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

/**
 * Quản lý vòng đời các phiên đấu giá.
 *
 * Trạng thái chính:
 * OPEN -> RUNNING -> FINISHED
 * Có thể chuyển sang PAID hoặc CANCELED ở bước sau.
 */
public class AuctionManager {

    private static final Logger logger = Logger.getLogger(AuctionManager.class.getName());

    // Singleton
    private static volatile AuctionManager instance;

    private AuctionManager() {}

    public static AuctionManager getInstance() {
        if (instance == null) {
            synchronized (AuctionManager.class) {
                if (instance == null) {
                    instance = new AuctionManager();
                }
            }
        }
        return instance;
    }

    // Các service cần dùng
    private AuctionRepository auctionRepository;
    private AuctionService auctionService;
    private AuctionNotifier auctionNotifier;

    /** Gọi một lần khi khởi động server. */
    public void init(AuctionRepository auctionRepository, AuctionService auctionService, AuctionNotifier auctionNotifier) {
        this.auctionRepository = auctionRepository;
        this.auctionService = auctionService;
        this.auctionNotifier = auctionNotifier;
    }

    // Scheduler tự đóng phiên
    private final ScheduledExecutorService scheduler =
            Executors.newScheduledThreadPool(4, r -> {
                Thread t = new Thread(r, "auction-scheduler");
                t.setDaemon(true);
                return t;
            });

    /** Lưu timer tự đóng phiên theo auctionId. */
    private final Map<String, ScheduledFuture<?>> auctionTimers = new ConcurrentHashMap<>();

    /**
     * Hẹn giờ tự đóng phiên đấu giá.
     * Nếu đã quá giờ kết thúc thì đóng luôn.
     */
    public void scheduleAuctionEnd(Auction auction) {
        if (auction.getStatus() != AuctionStatus.RUNNING) {
            logger.warning("Cannot schedule end for auction not in RUNNING state: " + auction.getId());
            return;
        }

        long delaySeconds = Duration.between(LocalDateTime.now(), auction.getEndTime()).toSeconds();

        // Hủy timer cũ nếu có
        cancelTimer(auction.getId());

        if (delaySeconds <= 0) {
            // Quá giờ thì đóng ngay
            scheduler.execute(() -> {
                try {
                    notifyAuctionFinished(auction);
                } catch (Exception e) {
                    logger.log(Level.SEVERE, "Error closing expired auction immediately: " + auction.getId(), e);
                }
            });
            return;
        }

        ScheduledFuture<?> future = scheduler.schedule(() -> {
            try {
                notifyAuctionFinished(auction);
            } catch (Exception e) {
                logger.log(Level.SEVERE, "Error in scheduled auction closure: " + auction.getId(), e);
            }
        }, delaySeconds, TimeUnit.SECONDS);

        auctionTimers.put(auction.getId(), future);
        logger.info(String.format("Scheduled auto-close for auction %s in %d seconds.", auction.getId(), delaySeconds));
    }

    /**
     * Xử lý khi phiên kết thúc.
     * Cập nhật trạng thái sang FINISHED và thông báo cho client.
     */
    public synchronized void notifyAuctionFinished(Auction auction) throws SQLException {
        // Load lại từ DB để lấy dữ liệu mới nhất
        Auction freshAuction = getAuctionOrThrow(auction.getId());

        if (freshAuction.getStatus() == AuctionStatus.RUNNING) {
            logger.info("Closing auction: " + freshAuction.getId());
            auctionRepository.updateStatus(freshAuction.getId(), AuctionStatus.FINISHED);
            freshAuction.setStatus(AuctionStatus.FINISHED);

            if (auctionNotifier != null) {
                // Báo cho client biết phiên đã kết thúc
                auctionNotifier.notifyObservers(freshAuction.getId(), null);
            }
        }

        // Xóa timer sau khi xử lý
        cancelTimer(freshAuction.getId());
    }

    /** Admin hủy phiên thủ công. */
    public synchronized void cancelAuction(String auctionId) throws SQLException {
        Auction auction = getAuctionOrThrow(auctionId);
        if (isTerminalStatus(auction.getStatus())) {
            throw new IllegalStateException("Auction đã kết thúc, không thể hủy.");
        }

        auctionRepository.updateStatus(auctionId, AuctionStatus.CANCELED);
        cancelTimer(auctionId);

        logger.info("Auction " + auctionId + " bị hủy bởi Admin.");

        if (auctionNotifier != null) {
            auctionNotifier.notifyObservers(auctionId, null);
        }
    }

    /**
     * Gia hạn phiên đấu giá.
     * Dùng cho anti-sniping.
     */
    public synchronized void extendAuction(Auction auction, long extraSeconds) throws SQLException {
        if (auction == null || auction.getStatus() != AuctionStatus.RUNNING) {
            logger.warning("Cannot extend auction that is not in RUNNING state: " + (auction != null ? auction.getId() : "null"));
            return;
        }

        // Cập nhật thời gian kết thúc và tăng số lần gia hạn trong object
        auction.extendEndTime(extraSeconds);
        auction.incrementAntiSnipingExtensions();

        // Lưu thời gian mới và số lần gia hạn vào DB
        auctionRepository.updateEndTimeAndExtensionCount(
                auction.getId(),
                auction.getEndTime(),
                auction.getAntiSnipingExtensions()
        );

        // Hẹn lại timer theo thời gian mới
        scheduleAuctionEnd(auction);

        logger.info(String.format("Auction %s extended by %d seconds. New end time: %s",
                auction.getId(), extraSeconds, auction.getEndTime()));
    }

    /**
     * Đồng bộ trạng thái phiên khi server khởi động.
     * OPEN đủ giờ thì chuyển RUNNING.
     * RUNNING quá giờ thì chuyển FINISHED.
     */
    public void synchronizeAuctionStatesOnStartup() throws SQLException {
        if (auctionRepository == null || auctionService == null) {
            logger.warning("AuctionManager not initialized. Skipping startup synchronization.");
            return;
        }

        logger.info("Synchronizing auction states on startup...");

        List<Auction> openAuctions = auctionRepository.findByStatus(AuctionStatus.OPEN);
        List<Auction> runningAuctions = auctionRepository.findByStatus(AuctionStatus.RUNNING);

        // Xử lý các phiên chưa kết thúc
        Stream.concat(openAuctions.stream(), runningAuctions.stream()).forEach(auction -> {
            try {
                logger.info("Checking status for auction: " + auction.getId());

                // Cập nhật trạng thái nếu cần
                Auction updatedAuction = auctionService.updateAuctionStatus(auction.getId());

                // Nếu phiên đang chạy thì hẹn giờ đóng
                if (updatedAuction.getStatus() == AuctionStatus.RUNNING) {
                    scheduleAuctionEnd(updatedAuction);
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to update status on startup for auction: " + auction.getId(), e);
            }
        });

        logger.info("Auction state synchronization complete.");
    }

    /** Tắt scheduler khi shutdown server. */
    public void shutdown() {
        logger.info("AuctionManager shutting down...");
        scheduler.shutdown();

        try {
            if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    // Helper

    private void cancelTimer(String auctionId) {
        ScheduledFuture<?> existing = auctionTimers.remove(auctionId);
        if (existing != null) {
            existing.cancel(false);
        }
    }

    private Auction getAuctionOrThrow(String auctionId) throws SQLException {
        return auctionRepository.findById(auctionId)
                .orElseThrow(() -> new AuctionNotFoundException("Auction not found: " + auctionId));
    }

    private boolean isTerminalStatus(AuctionStatus status) {
        return status == AuctionStatus.FINISHED
                || status == AuctionStatus.PAID
                || status == AuctionStatus.CANCELED;
    }
}