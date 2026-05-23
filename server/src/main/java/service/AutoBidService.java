package service;

import concurrency.BidExecutor;
import exception.AuctionNotFoundException;
import exception.InvalidBidException;
import model.auction.Auction;
import model.bid.AutoBid;
import model.bid.BidTransaction;
import model.wallet.WalletSnapshot;
import repository.AuctionRepository;
import repository.AutoBidRepository;
import repository.BidRepository;
import strategy.AutoBidStrategy;

import java.sql.SQLException;
import java.util.List;
import java.util.logging.Logger;

// Service xử lý Auto-Bid
public class AutoBidService {

    private static final Logger logger =
            Logger.getLogger(AutoBidService.class.getName());

    private final AuctionRepository auctionRepo;
    private final BidRepository bidRepo;
    private final AutoBidRepository autoBidRepo;

    private final BidExecutor bidExecutor;
    private final AntiSnipingService antiSnipingService;
    private final WalletService walletService;

    private BiddingService biddingService;

    public AutoBidService(AuctionRepository auctionRepo,
                          BidRepository bidRepo,
                          AutoBidRepository autoBidRepo) {

        this.auctionRepo = auctionRepo;
        this.bidRepo = bidRepo;
        this.autoBidRepo = autoBidRepo;

        this.bidExecutor = new BidExecutor();
        this.antiSnipingService = new AntiSnipingService();
        this.walletService = new WalletService();
    }

    public void setBiddingService(BiddingService biddingService) {
        this.biddingService = biddingService;
    }

    // Đăng ký Auto-Bid cho auction
    public void registerAutoBid(String auctionId,
                                String bidderId,
                                double maxBid,
                                double increment) throws SQLException {

        // Kiểm tra dữ liệu đầu vào
        if (auctionId == null || auctionId.isBlank()) {
            throw new IllegalArgumentException(
                    "auctionId không được để trống."
            );
        }

        if (bidderId == null || bidderId.isBlank()) {
            throw new IllegalArgumentException(
                    "bidderId không được để trống."
            );
        }

        if (maxBid <= 0) {
            throw new IllegalArgumentException(
                    "maxBid phải lớn hơn 0."
            );
        }

        if (increment <= 0) {
            throw new IllegalArgumentException(
                    "increment phải lớn hơn 0."
            );
        }

        // Lấy auction mới nhất từ DB
        Auction auction = auctionRepo.findById(auctionId)
                .orElseThrow(() ->
                        new AuctionNotFoundException(
                                "Không tìm thấy auction: " + auctionId
                        )
                );

        // Người bán không được tự auto-bid sản phẩm của mình
        if (auction.getSellerId() != null
                && auction.getSellerId().equals(bidderId)) {

            throw new InvalidBidException(
                    "Người bán không được đặt giá cho sản phẩm của chính mình."
            );
        }

        // Giá tối đa phải cao hơn giá hiện tại
        if (maxBid <= auction.getCurrentPrice()) {
            throw new InvalidBidException(
                    "Giá tối đa phải cao hơn giá hiện tại."
            );
        }

        // Kiểm tra số dư khả dụng trong ví
        WalletSnapshot wallet =
                walletService.getWallet(bidderId);

        double available =
                wallet.getBalance()
                        - wallet.getLockedBalance();

        if (maxBid > available) {
            throw new InvalidBidException(
                    "Số dư khả dụng không đủ để đặt Auto-Bid."
            );
        }

        // Lưu cấu hình Auto-Bid
        AutoBid autoBid = new AutoBid(
                auctionId,
                bidderId,
                maxBid,
                increment
        );

        autoBidRepo.save(autoBid);

        // Sau khi đăng ký thì thử kích hoạt Auto-Bid luôn
        triggerAutoBids(auctionId);
    }

    // Trigger Auto-Bid khi có bid mới hoặc vừa đăng ký Auto-Bid
    public void triggerAutoBids(String auctionId)
            throws SQLException {

        Auction auction = auctionRepo.findById(auctionId)
                .orElseThrow(() ->
                        new AuctionNotFoundException(
                                "Không tìm thấy auction: " + auctionId
                        )
                );

        List<AutoBid> autoBids =
                autoBidRepo.findByAuctionId(auctionId);

        // Không có cấu hình Auto-Bid thì bỏ qua
        if (autoBids.isEmpty()) {
            return;
        }

        AutoBidStrategy strategy =
                new AutoBidStrategy(autoBids);

        try {
            // Tính ra lượt bid tự động tiếp theo
            BidTransaction tx = bidExecutor.execute(
                    strategy,
                    auction,
                    null,
                    0
            );

            if (biddingService == null) {
                throw new IllegalStateException(
                        "BiddingService chưa được cấu hình."
                );
            }

            // Gửi lượt bid tự động qua BiddingService
            biddingService.placeBidFromAutoBid(
                    auctionId,
                    tx.getBidderId(),
                    tx.getAmount()
            );

        } catch (Exception e) {
            logger.warning(
                    "[AutoBidService] Không có auto-bid hợp lệ cho auction "
                            + auctionId
                            + ": "
                            + e.getMessage()
            );
        }
    }
}