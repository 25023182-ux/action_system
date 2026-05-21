package service;

import concurrency.BidExecutor;
import exception.AuctionNotFoundException;
import exception.InvalidBidException;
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
 * Handles auto-bidding with maxBid and increment.
 */
public class AutoBidService {

    private static final Logger logger = Logger.getLogger(AutoBidService.class.getName());

    private final AuctionRepository auctionRepo;
    private final BidRepository bidRepo;
    private final AutoBidRepository autoBidRepo;
    private final BidExecutor bidExecutor;
    private final AntiSnipingService antiSnipingService;
    private BiddingService biddingService;

    public AutoBidService(AuctionRepository auctionRepo,
                          BidRepository bidRepo,
                          AutoBidRepository autoBidRepo) {
        this.auctionRepo = auctionRepo;
        this.bidRepo = bidRepo;
        this.autoBidRepo = autoBidRepo;
        this.bidExecutor = new BidExecutor();
        this.antiSnipingService = new AntiSnipingService();
    }

    public void setBiddingService(BiddingService biddingService) {
        this.biddingService = biddingService;
    }
    /**
     * Registers auto-bid configuration for one auction.
     */
    public void registerAutoBid(String auctionId,
                                String bidderId,
                                double maxBid,
                                double increment) throws SQLException {
        if (auctionId == null || auctionId.isBlank()) {
            throw new IllegalArgumentException("auctionId không được để trống.");
        }

        if (bidderId == null || bidderId.isBlank()) {
            throw new IllegalArgumentException("bidderId không được để trống.");
        }

        if (maxBid <= 0) {
            throw new IllegalArgumentException("maxBid phải lớn hơn 0.");
        }

        if (increment <= 0) {
            throw new IllegalArgumentException("increment phải lớn hơn 0.");
        }

        Auction auction = auctionRepo.findById(auctionId)
                .orElseThrow(() -> new AuctionNotFoundException("Không tìm thấy auction: " + auctionId));

        if (auction.getSellerId() != null && auction.getSellerId().equals(bidderId)) {
            throw new InvalidBidException(
                    "Người bán không được đặt giá cho sản phẩm của chính mình."
            );
        }

        AutoBid autoBid = new AutoBid(auctionId, bidderId, maxBid, increment);
        autoBidRepo.save(autoBid);

        triggerAutoBids(auctionId);
    }

    /**
     * Triggers auto-bidding after a new bid is placed.
     * If there is no valid auto-bid, this method quietly logs the result.
     */
    public void triggerAutoBids(String auctionId) throws SQLException {
        Auction auction = auctionRepo.findById(auctionId)
                .orElseThrow(() -> new AuctionNotFoundException("Không tìm thấy auction: " + auctionId));

        List<AutoBid> autoBids = autoBidRepo.findByAuctionId(auctionId);
        if (autoBids.isEmpty()) {
            return;
        }

        AutoBidStrategy strategy = new AutoBidStrategy(autoBids);

        try {
            BidTransaction tx = bidExecutor.execute(strategy, auction, null, 0);

            if (biddingService == null) {
                throw new IllegalStateException("BiddingService chưa được cấu hình.");
            }

            biddingService.placeBidFromAutoBid(
                    auctionId,
                    tx.getBidderId(),
                    tx.getAmount()
            );
        } catch (Exception e) {
            logger.warning(
                    "[AutoBidService] Không có auto-bid hợp lệ cho auction "
                            + auctionId + ": " + e.getMessage()
            );
        }
    }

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