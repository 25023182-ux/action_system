package service;

import concurrency.BidExecutor;
import exception.AuctionNotFoundException;
import exception.InvalidBidException;
import model.auction.Auction;
import model.bid.BidTransaction;
import model.user.Bidder;
import model.user.User;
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

public class BiddingService {

    private static final Logger logger = Logger.getLogger(BiddingService.class.getName());

    private final AuctionRepository auctionRepo;
    private final BidRepository bidRepo;
    private final UserRepository userRepo;
    private final ItemRepository itemRepo;
    private final AuctionService auctionService;
    private final WalletService walletService;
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
        this.walletService = new WalletService();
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

    public BidDTO placeBid(String auctionId, String bidderId, double amount) throws SQLException {
        validateBidInput(auctionId, bidderId, amount);

        auctionService.updateAuctionStatus(auctionId);

        Auction latestAuction = auctionRepo.findById(auctionId)
                .orElseThrow(() -> new AuctionNotFoundException("Không tìm thấy phiên đấu giá: " + auctionId));

        if (latestAuction.getSellerId() != null && latestAuction.getSellerId().equals(bidderId)) {
            throw new InvalidBidException("Người bán không được đặt giá cho sản phẩm của chính mình.");
        }

        String oldWinnerId = latestAuction.getCurrentWinnerId();
        double oldPrice = latestAuction.getCurrentPrice();

        validateWalletBalance(bidderId, amount, oldWinnerId, oldPrice);

        BidStrategy strategy = new NormalBidStrategy();
        BidTransaction transaction = bidExecutor.execute(strategy, latestAuction, bidderId, amount);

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

        updateWalletAfterSuccessfulBid(oldWinnerId, oldPrice, bidderId, amount, auctionId);

        bidRepo.save(transaction);

        Auction freshAuction = auctionRepo.findById(auctionId)
                .orElseThrow(() -> new AuctionNotFoundException("Không tìm thấy phiên sau khi đặt giá: " + auctionId));

        antiSnipingService.checkAndExtend(freshAuction, 30, 60);

        BidDTO bidDTO = toDTOWithDetails(transaction);

        AuctionNotifier.getInstance().notifyObservers(auctionId, bidDTO);

        triggerAutoBidSafely(auctionId);

        return bidDTO;
    }
    public BidDTO placeBidFromAutoBid(String auctionId, String bidderId, double amount) throws SQLException {
        validateBidInput(auctionId, bidderId, amount);

        auctionService.updateAuctionStatus(auctionId);

        Auction latestAuction = auctionRepo.findById(auctionId)
                .orElseThrow(() -> new AuctionNotFoundException("Không tìm thấy phiên đấu giá: " + auctionId));

        if (latestAuction.getSellerId() != null && latestAuction.getSellerId().equals(bidderId)) {
            throw new InvalidBidException("Người bán không được đặt giá cho sản phẩm của chính mình.");
        }

        String oldWinnerId = latestAuction.getCurrentWinnerId();
        double oldPrice = latestAuction.getCurrentPrice();

        validateWalletBalance(bidderId, amount, oldWinnerId, oldPrice);

        BidStrategy strategy = new NormalBidStrategy();
        BidTransaction transaction = bidExecutor.execute(strategy, latestAuction, bidderId, amount);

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

        updateWalletAfterSuccessfulBid(oldWinnerId, oldPrice, bidderId, amount, auctionId);

        bidRepo.save(transaction);

        Auction freshAuction = auctionRepo.findById(auctionId)
                .orElseThrow(() -> new AuctionNotFoundException("Không tìm thấy phiên sau khi auto-bid: " + auctionId));

        antiSnipingService.checkAndExtend(freshAuction, 30, 60);

        BidDTO bidDTO = toDTOWithDetails(transaction);

        AuctionNotifier.getInstance().notifyObservers(auctionId, bidDTO);

        return bidDTO;
    }

    public List<BidDTO> getBidHistory(String auctionId) throws SQLException {
        if (auctionId == null || auctionId.isBlank()) {
            throw new IllegalArgumentException("auctionId không được để trống.");
        }

        return bidRepo.findByAuctionId(auctionId)
                .stream()
                .map(this::toDTOWithDetails)
                .collect(Collectors.toList());
    }

    public List<BidDTO> getBidsByBidderId(String bidderId) throws SQLException {
        if (bidderId == null || bidderId.isBlank()) {
            throw new IllegalArgumentException("bidderId không được để trống.");
        }

        return bidRepo.findByBidderId(bidderId)
                .stream()
                .map(this::toDTOWithDetails)
                .collect(Collectors.toList());
    }

    private void validateWalletBalance(String bidderId,
                                       double amount,
                                       String oldWinnerId,
                                       double oldPrice) throws SQLException {
        User bidder = userRepo.findById(bidderId)
                .orElseThrow(() -> new InvalidBidException("Không tìm thấy bidder."));

        if (!(bidder instanceof Bidder realBidder)) {
            return;
        }

        double available = realBidder.getAvailableBalance();

        double requiredAmount;

        if (oldWinnerId != null && oldWinnerId.equals(bidderId)) {
            requiredAmount = amount - oldPrice;
        } else {
            requiredAmount = amount;
        }

        if (requiredAmount <= 0) {
            return;
        }

        if (available < requiredAmount) {
            throw new InvalidBidException(
                    String.format(
                            "Số dư khả dụng không đủ. Cần thêm: %.2f, khả dụng hiện tại: %.2f",
                            requiredAmount,
                            available
                    )
            );
        }
    }
    private void updateWalletAfterSuccessfulBid(String oldWinnerId,
                                                double oldPrice,
                                                String newWinnerId,
                                                double newAmount,
                                                String auctionId) throws SQLException {

        // Người cũ bị vượt giá
        if (oldWinnerId != null
                && !oldWinnerId.isBlank()
                && !oldWinnerId.equals(newWinnerId)) {

            walletService.unlockAmount(
                    oldWinnerId,
                    oldPrice,
                    auctionId,
                    "Bị vượt giá trong phiên đấu giá"
            );
        }

        // Người dùng tự nâng giá
        else if (oldWinnerId != null
                && oldWinnerId.equals(newWinnerId)) {

            walletService.unlockAmount(
                    newWinnerId,
                    oldPrice,
                    auctionId,
                    "Tự nâng giá - mở khóa giá cũ"
            );
        }

        walletService.lockAmount(
                newWinnerId,
                newAmount,
                auctionId,
                "Đang dẫn đầu phiên đấu giá"
        );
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