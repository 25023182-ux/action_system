package service;

import concurrency.BidExecutor;
import exception.AuctionNotFoundException;
import exception.InvalidBidException;
import model.auction.Auction;
import model.bid.BidTransaction;
import realtime.AuctionNotifier;
import repository.AuctionRepository;
import repository.BidRepository;
import repository.ItemRepository;
import repository.UserRepository;
import shared.dto.BidDTO;
import strategy.BidStrategy;
import strategy.NormalBidStrategy;

import java.sql.SQLException;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Service xử lý nghiệp vụ đặt giá.
 *
 * Luồng đặt giá:
 * 1. Kiểm tra input.
 * 2. Đồng bộ trạng thái phiên theo thời gian.
 * 3. Validate bid bằng strategy.
 * 4. Cập nhật giá trong DB bằng câu UPDATE có điều kiện.
 * 5. Chỉ khi update giá thành công mới lưu lịch sử bid.
 * 6. Gửi realtime update cho client.
 */
public class BiddingService {

    private static final Logger logger = Logger.getLogger(BiddingService.class.getName());

    private final AuctionRepository auctionRepo;
    private final BidRepository bidRepo;
    private final UserRepository userRepo;
    private final ItemRepository itemRepo;
    private final AuctionService auctionService;
    private final BidExecutor bidExecutor;
    private final AntiSnipingService antiSnipingService;

    private AutoBidService autoBidService;

    public BiddingService(AuctionRepository auctionRepo,
                          BidRepository bidRepo,
                          UserRepository userRepo,
                          ItemRepository itemRepo,
                          AuctionService auctionService) {
        this.auctionRepo = auctionRepo;
        this.bidRepo = bidRepo;
        this.userRepo = userRepo;
        this.itemRepo = itemRepo;
        this.auctionService = auctionService;
        this.bidExecutor = new BidExecutor();
        this.antiSnipingService = new AntiSnipingService();
    }

    public BiddingService(AuctionRepository auctionRepo,
                          BidRepository bidRepo,
                          UserRepository userRepo,
                          ItemRepository itemRepo,
                          AuctionService auctionService,
                          AutoBidService autoBidService) {
        this(auctionRepo, bidRepo, userRepo, itemRepo, auctionService);
        this.autoBidService = autoBidService;
    }

    public void setAutoBidService(AutoBidService autoBidService) {
        this.autoBidService = autoBidService;
    }

    /**
     * Đặt giá thủ công cho một phiên đấu giá.
     *
     * Điểm quan trọng để chống lỗi concurrency:
     * - Strategy vẫn validate trên object Auction.
     * - Nhưng DB update dùng updateBidStateIfHigher(...), tức là chỉ update nếu
     *   giá mới thật sự cao hơn current_price mới nhất trong database.
     * - Vì vậy 2 request cùng giá hoặc request thấp hơn sẽ không cùng thành công.
     */
    public BidDTO placeBid(String auctionId, String bidderId, double amount) throws SQLException {
        validateBidInput(auctionId, bidderId, amount);

        // Cập nhật trạng thái trước khi bid để tránh DB vẫn OPEN dù thời gian đã RUNNING.
        auctionService.updateAuctionStatus(auctionId);

        Auction latestAuction = auctionRepo.findById(auctionId)
                .orElseThrow(() -> new AuctionNotFoundException("Không tìm thấy phiên đấu giá: " + auctionId));

        BidStrategy strategy = new NormalBidStrategy();
        BidTransaction transaction = bidExecutor.execute(strategy, latestAuction, bidderId, amount);

        /*
         * Update DB theo điều kiện current_price < amount.
         * Nếu một request khác đã cập nhật giá trước, affected rows sẽ bằng 0.
         */
        boolean updated = auctionRepo.updateBidStateIfHigher(
                auctionId,
                transaction.getAmount(),
                transaction.getBidderId()
        );

        if (!updated) {
            Auction freshAuction = auctionRepo.findById(auctionId)
                    .orElseThrow(() -> new AuctionNotFoundException("Không tìm thấy phiên đấu giá: " + auctionId));

            throw new InvalidBidException(
                    String.format(
                            "Giá đặt %.2f phải cao hơn giá hiện tại %.2f.",
                            amount,
                            freshAuction.getCurrentPrice()
                    )
            );
        }

        // Chỉ lưu lịch sử bid sau khi DB update giá thành công.
        bidRepo.save(transaction);

        Auction freshAuction = auctionRepo.findById(auctionId)
                .orElseThrow(() -> new AuctionNotFoundException("Không tìm thấy phiên sau khi đặt giá: " + auctionId));

        antiSnipingService.checkAndExtend(freshAuction, 30, 60);

        BidDTO bidDTO = toDTOWithDetails(transaction);

        // Gửi realtime update cho các client đang theo dõi phiên này.
        AuctionNotifier.getInstance().notifyObservers(auctionId, bidDTO);

        // Nếu có auto-bid thì kích hoạt sau bid thủ công.
        triggerAutoBidSafely(auctionId);

        return bidDTO;
    }

    /**
     * Lấy lịch sử bid của một phiên đấu giá.
     */
    public List<BidDTO> getBidHistory(String auctionId) throws SQLException {
        if (auctionId == null || auctionId.isBlank()) {
            throw new IllegalArgumentException("auctionId không được để trống.");
        }

        return bidRepo.findByAuctionId(auctionId)
                .stream()
                .map(this::toDTOWithDetails)
                .collect(Collectors.toList());
    }

    /**
     * Lấy lịch sử bid của một người dùng.
     */
    public List<BidDTO> getBidsByBidderId(String bidderId) throws SQLException {
        if (bidderId == null || bidderId.isBlank()) {
            throw new IllegalArgumentException("bidderId không được để trống.");
        }

        return bidRepo.findByBidderId(bidderId)
                .stream()
                .map(this::toDTOWithDetails)
                .collect(Collectors.toList());
    }

    private void validateBidInput(String auctionId, String bidderId, double amount) {
        if (auctionId == null || auctionId.isBlank()) {
            throw new IllegalArgumentException("auctionId không được để trống.");
        }

        if (bidderId == null || bidderId.isBlank()) {
            throw new IllegalArgumentException("bidderId không được để trống.");
        }

        if (amount <= 0) {
            throw new IllegalArgumentException("Số tiền đặt giá phải lớn hơn 0.");
        }
    }

    private void triggerAutoBidSafely(String auctionId) {
        if (autoBidService == null) {
            return;
        }

        try {
            autoBidService.triggerAutoBids(auctionId);
        } catch (Exception e) {
            logger.warning("[BiddingService] Bỏ qua auto-bid do lỗi: " + e.getMessage());
        }
    }

    private BidDTO toDTOWithDetails(BidTransaction transaction) {
        String bidderUsername = resolveBidderUsername(transaction.getBidderId());
        String itemName = resolveItemName(transaction.getAuctionId());

        return new BidDTO(
                transaction.getId(),
                transaction.getAuctionId(),
                itemName,
                transaction.getBidderId(),
                bidderUsername == null || bidderUsername.isBlank()
                        ? transaction.getBidderId()
                        : bidderUsername,
                transaction.getAmount(),
                transaction.getBidTime(),
                "Hợp lệ"
        );
    }

    private String resolveBidderUsername(String bidderId) {
        if (bidderId == null || bidderId.isBlank() || userRepo == null) {
            return bidderId;
        }

        try {
            var user = userRepo.findById(bidderId);

            if (user.isPresent()) {
                return user.get().getUsername();
            }
        } catch (Exception e) {
            logger.warning("[BiddingService] Không lấy được username của bidder: " + e.getMessage());
        }

        return bidderId;
    }

    private String resolveItemName(String auctionId) {
        if (auctionId == null || auctionId.isBlank() || auctionRepo == null || itemRepo == null) {
            return null;
        }

        try {
            var auction = auctionRepo.findById(auctionId);

            if (auction.isEmpty()) {
                return null;
            }

            var item = itemRepo.findById(auction.get().getItemId());

            if (item.isPresent()) {
                return item.get().getName();
            }
        } catch (Exception e) {
            logger.warning("[BiddingService] Không lấy được tên sản phẩm: " + e.getMessage());
        }

        return null;
    }
}