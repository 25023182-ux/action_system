package service;

import manager.AuctionManager;
import model.auction.Auction;
import enums.AuctionStatus;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.logging.Logger;

/**
 * Anti-sniping:
 * Nếu có bid trong mấy giây cuối thì gia hạn thêm thời gian.
 */
public class AntiSnipingService {

    private static final Logger logger = Logger.getLogger(AntiSnipingService.class.getName());
    private static final int MAX_EXTENSIONS = 10;
    private final AuctionManager auctionManager;

    public AntiSnipingService() {
        this.auctionManager = AuctionManager.getInstance();
    }

    /**
     * Kiểm tra và gia hạn phiên nếu cần.
     *
     * @param auction phiên đấu giá
     * @param thresholdSec số giây cuối để kích hoạt gia hạn
     * @param extensionSec số giây được gia hạn thêm
     * @return true nếu đã gia hạn
     */
    public boolean checkAndExtend(Auction auction, long thresholdSec, long extensionSec) {
        if (auction == null) return false;
        if (auction.getStatus() != AuctionStatus.RUNNING) return false;
        if (auction.getAntiSnipingExtensions() >= MAX_EXTENSIONS) {
            logger.info(
                    "[AntiSniping] Auction "
                            + auction.getId()
                            + " đã đạt giới hạn gia hạn."
            );

            return false;
        }

        long secondsLeft = ChronoUnit.SECONDS.between(LocalDateTime.now(), auction.getEndTime());
        if (secondsLeft <= 0 || secondsLeft > thresholdSec) return false;

        try {
            // Gia hạn phiên và cập nhật lại timer
            auctionManager.extendAuction(auction, extensionSec);

            logger.info(String.format(
                    "[AntiSniping] Gia hạn auction %s thêm %ds. Còn %ds khi bid.",
                    auction.getId(),
                    extensionSec,
                    secondsLeft
            ));

            return true;

        } catch (Exception e) {
            logger.warning(
                    "[AntiSniping] Lỗi gia hạn auction "
                            + auction.getId()
                            + ": "
                            + e.getMessage()
            );
            return false;
        }
    }
}