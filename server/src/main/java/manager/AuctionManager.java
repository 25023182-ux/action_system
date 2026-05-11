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
 * Singleton quáº£n lÃ½ vÃ²ng Ä‘á»i cÃ¡c phiÃªn Ä‘áº¥u giÃ¡ Ä‘ang cháº¡y.
 *
 * Chuyá»ƒn tráº¡ng thÃ¡i:
 *   OPEN â†’ RUNNING â†’ FINISHED â†’ PAID     (cÃ³ winner)
 *                             â†’ CANCELED  (khÃ´ng cÃ³ bid)
 */
public class AuctionManager {

    private static final Logger logger = Logger.getLogger(AuctionManager.class.getName());

    // â”€â”€ Singleton (double-checked locking) â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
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

    // â”€â”€ Dependencies (inject tá»« MainServer) â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    private AuctionRepository auctionRepository;
    private AuctionService    auctionService;
    private AuctionNotifier   auctionNotifier;

    /** Gá»i má»™t láº§n duy nháº¥t trong MainServer.java sau khi khá»Ÿi táº¡o. */
    public void init(AuctionRepository auctionRepository, AuctionService auctionService, AuctionNotifier auctionNotifier) {
        this.auctionRepository = auctionRepository;
        this.auctionService    = auctionService;
        this.auctionNotifier   = auctionNotifier;
    }

    // â”€â”€ Scheduler â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    private final ScheduledExecutorService scheduler =
            Executors.newScheduledThreadPool(4, r -> {
                Thread t = new Thread(r, "auction-scheduler");
                t.setDaemon(true);
                return t;
            });

    /** auctionId â†’ ScheduledFuture task tá»± Ä‘Ã³ng phiÃªn */
    private final Map<String, ScheduledFuture<?>> auctionTimers = new ConcurrentHashMap<>();

    // â”€â”€ VÃ²ng Ä‘á»i phiÃªn â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    /**
     * Schedules the automatic closing of a running auction.
     * If the auction's end time has already passed, it will be closed immediately.
     *
     * @param auction The auction to schedule.
     */
    public void scheduleAuctionEnd(Auction auction) {
        if (auction.getStatus() != AuctionStatus.RUNNING) {
            logger.warning("Cannot schedule end for auction not in RUNNING state: " + auction.getId());
            return;
        }

        long delaySeconds = Duration.between(LocalDateTime.now(), auction.getEndTime()).toSeconds();

        // Cancel any existing timer for this auction first.
        cancelTimer(auction.getId());

        if (delaySeconds <= 0) {
            // End time is in the past, close it now in a separate thread.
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
     * Handles the logic for when an auction finishes, either by timer or manual trigger.
     * It updates the status to FINISHED and notifies observers.
     *
     * @param auction The auction that has finished.
     */
    public synchronized void notifyAuctionFinished(Auction auction) throws SQLException {
        // Reload from DB to get the absolute latest state
        Auction freshAuction = getAuctionOrThrow(auction.getId());

        if (freshAuction.getStatus() == AuctionStatus.RUNNING) {
            logger.info("Closing auction: " + freshAuction.getId());
            auctionRepository.updateStatus(freshAuction.getId(), AuctionStatus.FINISHED);
            freshAuction.setStatus(AuctionStatus.FINISHED); // Update in-memory object

            if (auctionNotifier != null) {
                // Notify clients that the auction is now FINISHED
                auctionNotifier.notifyObservers(freshAuction.getId(), null);
            }
        }
        // Clean up the timer regardless
        cancelTimer(freshAuction.getId());
    }


    /** Admin há»§y phiÃªn thá»§ cÃ´ng â†’ CANCELED. */
    public synchronized void cancelAuction(String auctionId) throws SQLException {
        Auction auction = getAuctionOrThrow(auctionId);
        if (isTerminalStatus(auction.getStatus())) {
            throw new IllegalStateException("Auction Ä‘Ã£ káº¿t thÃºc, khÃ´ng thá»ƒ há»§y.");
        }
        auctionRepository.updateStatus(auctionId, AuctionStatus.CANCELED);
        cancelTimer(auctionId);
        logger.info("Auction " + auctionId + " bá»‹ há»§y bá»Ÿi Admin.");
        if (auctionNotifier != null) {
            auctionNotifier.notifyObservers(auctionId, null);
        }
    }

    /**
     * Extends the end time of a running auction (for anti-sniping).
     * This method updates the auction object, saves the change to the database,
     * and reschedules the closing timer.
     *
     * @param auction      The auction to extend.
     * @param extraSeconds The number of seconds to add to the end time.
     * @throws SQLException if a database error occurs.
     */
    public synchronized void extendAuction(Auction auction, long extraSeconds) throws SQLException {
        if (auction == null || auction.getStatus() != AuctionStatus.RUNNING) {
            logger.warning("Cannot extend auction that is not in RUNNING state: " + (auction != null ? auction.getId() : "null"));
            return;
        }
        // Update the in-memory object's end time
        auction.extendEndTime(extraSeconds);
        // Persist the new end time to the database
        auctionRepository.updateEndTime(auction.getId(), auction.getEndTime());
        // Reschedule the auction's closing timer with the new end time
        scheduleAuctionEnd(auction);

        logger.info(String.format("Auction %s extended by %d seconds. New end time: %s",
                auction.getId(), extraSeconds, auction.getEndTime()));
    }

    /**
     * Synchronizes auction states on server startup.
     * - Transitions OPEN auctions to RUNNING if their start time has passed.
     * - Transitions RUNNING auctions to FINISHED if their end time has passed.
     * - Schedules timers for all correctly RUNNING auctions.
     */
    public void synchronizeAuctionStatesOnStartup() throws SQLException {
        if (auctionRepository == null || auctionService == null) {
            logger.warning("AuctionManager not initialized. Skipping startup synchronization.");
            return;
        }
        logger.info("Synchronizing auction states on startup...");

        List<Auction> openAuctions = auctionRepository.findByStatus(AuctionStatus.OPEN);
        List<Auction> runningAuctions = auctionRepository.findByStatus(AuctionStatus.RUNNING);

        // Combine and process all non-terminal auctions
        Stream.concat(openAuctions.stream(), runningAuctions.stream()).forEach(auction -> {
            try {
                logger.info("Checking status for auction: " + auction.getId());
                // This will handle all transitions (OPEN->RUNNING, RUNNING->FINISHED)
                Auction updatedAuction = auctionService.updateAuctionStatus(auction.getId());

                // If the auction is now running, ensure its timer is scheduled.
                if (updatedAuction.getStatus() == AuctionStatus.RUNNING) {
                    scheduleAuctionEnd(updatedAuction);
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to update status on startup for auction: " + auction.getId(), e);
            }
        });
        logger.info("Auction state synchronization complete.");
    }


    /** Táº¯t scheduler khi server shutdown. */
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

    // â”€â”€ Private helpers â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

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
