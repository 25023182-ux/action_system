package service;

import concurrency.BidExecutor;
import exception.AuctionNotFoundException;
import model.auction.Auction;
import model.bid.AutoBid;
import model.bid.BidTransaction;
import realtime.AuctionNotifier;
import repository.AuctionRepository;
import repository.AutoBidRepository;
import repository.BidRepository;
import shared.dto.BidDTO;
import strategy.AutoBidStrategy;

import java.sql.SQLException;
import java.util.List;
import java.util.logging.Logger;

/**
 * Xá»­ lÃ½ auto-bidding vá»›i maxBid vÃ  increment.
 */
public class AutoBidService {

    private static final Logger logger = Logger.getLogger(AutoBidService.class.getName());

    private final AuctionRepository  auctionRepo;
    private final BidRepository      bidRepo;
    private final AutoBidRepository  autoBidRepo;
    private final BidExecutor        bidExecutor;
    private final AntiSnipingService antiSnipingService;

    public AutoBidService(AuctionRepository auctionRepo,
                          BidRepository bidRepo,
                          AutoBidRepository autoBidRepo) {
        this.auctionRepo        = auctionRepo;
        this.bidRepo            = bidRepo;
        this.autoBidRepo        = autoBidRepo;
        this.bidExecutor        = new BidExecutor();
        this.antiSnipingService = new AntiSnipingService();
    }

    /** ÄÄƒng kÃ½ cáº¥u hÃ¬nh auto-bid cho má»™t phiÃªn. */
    public void registerAutoBid(String auctionId,
                                String bidderId,
                                double maxBid,
                                double increment) throws SQLException {
        if (auctionId == null || auctionId.isBlank())
            throw new IllegalArgumentException("auctionId khÃ´ng Ä‘Æ°á»£c Ä‘á»ƒ trá»‘ng.");
        if (bidderId == null || bidderId.isBlank())
            throw new IllegalArgumentException("bidderId khÃ´ng Ä‘Æ°á»£c Ä‘á»ƒ trá»‘ng.");
        if (maxBid <= 0)
            throw new IllegalArgumentException("maxBid pháº£i lá»›n hÆ¡n 0.");
        if (increment <= 0)
            throw new IllegalArgumentException("increment pháº£i lá»›n hÆ¡n 0.");

        AutoBid autoBid = new AutoBid(auctionId, bidderId, maxBid, increment);
        autoBidRepo.save(autoBid);
        triggerAutoBids(auctionId);
    }

    /**
     * KÃ­ch hoáº¡t auto-bid cho má»™t phiÃªn sau khi cÃ³ bid má»›i.
     * Náº¿u khÃ´ng cÃ³ auto-bid há»£p lá»‡ thÃ¬ im láº·ng (khÃ´ng pháº£i lá»—i).
     */
    public void triggerAutoBids(String auctionId) throws SQLException {
        Auction auction = auctionRepo.findById(auctionId)
                .orElseThrow(() -> new AuctionNotFoundException("KhÃ´ng tÃ¬m tháº¥y auction: " + auctionId));

        List<AutoBid> autoBids = autoBidRepo.findByAuctionId(auctionId);
        if (autoBids.isEmpty()) return;

        AutoBidStrategy strategy = new AutoBidStrategy(autoBids);
        try {
            BidTransaction tx = bidExecutor.execute(strategy, auction, null, 0);
            bidRepo.save(tx);
            auctionRepo.updateBidState(auctionId, tx.getAmount(), tx.getBidderId());

            // FIX: Reload auction sau updateBidState Ä‘á»ƒ check anti-sniping vá»›i endTime má»›i nháº¥t
            Auction freshAuction = auctionRepo.findById(auctionId)
                    .orElseThrow(() -> new AuctionNotFoundException("Auction biáº¿n máº¥t sau auto-bid: " + auctionId));
            antiSnipingService.checkAndExtend(freshAuction, 30, 60);

            AuctionNotifier.getInstance().notifyObservers(auctionId, toDTO(tx));
        } catch (Exception e) {
            // KhÃ´ng cÃ³ auto-bid há»£p lá»‡ lÃ  tÃ¬nh huá»‘ng bÃ¬nh thÆ°á»ng, log á»Ÿ WARNING
            logger.warning("[AutoBidService] KhÃ´ng cÃ³ auto-bid há»£p lá»‡ cho auction " + auctionId + ": " + e.getMessage());
        }
    }

    // â”€â”€ Private helpers â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    private BidDTO toDTO(BidTransaction tx) {
        return new BidDTO(
                tx.getId(),
                tx.getAuctionId(),
                tx.getBidderId(),
                tx.getAmount(),
                tx.getBidTime()
        );
    }
}
