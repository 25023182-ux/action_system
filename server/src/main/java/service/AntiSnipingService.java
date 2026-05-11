package service;

import manager.AuctionManager;
import model.auction.Auction;
import enums.AuctionStatus;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.logging.Logger;

/**
 * Anti-sniping:
 * Náº¿u cÃ³ bid trong X giÃ¢y cuá»‘i â†’ gia háº¡n thÃªm Y giÃ¢y.
 */
public class AntiSnipingService {

    private static final Logger logger = Logger.getLogger(AntiSnipingService.class.getName());
    private final AuctionManager auctionManager;

    public AntiSnipingService() {
        this.auctionManager = AuctionManager.getInstance();
    }

    /**
     * Kiá»ƒm tra vÃ  gia háº¡n phiÃªn náº¿u cáº§n.
     *
     * @param auction      phiÃªn Ä‘áº¥u giÃ¡ (Ä‘Ã£ Ä‘Æ°á»£c reload tá»« DB sau bid)
     * @param thresholdSec sá»‘ giÃ¢y cuá»‘i Ä‘á»ƒ kÃ­ch hoáº¡t gia háº¡n (vÃ­ dá»¥: 30)
     * @param extensionSec sá»‘ giÃ¢y gia háº¡n thÃªm (vÃ­ dá»¥: 60)
     * @return true náº¿u Ä‘Ã£ gia háº¡n
     */
    public boolean checkAndExtend(Auction auction, long thresholdSec, long extensionSec) {
        if (auction == null) return false;
        if (auction.getStatus() != AuctionStatus.RUNNING) return false;

        long secondsLeft = ChronoUnit.SECONDS.between(LocalDateTime.now(), auction.getEndTime());
        if (secondsLeft <= 0 || secondsLeft > thresholdSec) return false;

        try {
            // Gá»i overload nháº­n Auction object â€” cáº­p nháº­t cáº£ object láº«n DB vÃ  reset timer
            auctionManager.extendAuction(auction, extensionSec);
            logger.info(String.format("[AntiSniping] Gia háº¡n auction %s thÃªm %ds. CÃ²n %ds khi bid.",
                    auction.getId(), extensionSec, secondsLeft));
            return true;
        } catch (Exception e) {
            logger.warning("[AntiSniping] Lá»—i gia háº¡n auction " + auction.getId() + ": " + e.getMessage());
            return false;
        }
    }
}