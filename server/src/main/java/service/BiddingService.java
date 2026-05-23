package service;

import concurrency.BidExecutor;
import config.DatabaseConfig;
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

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class BiddingService {

    private static final Logger logger =
            Logger.getLogger(BiddingService.class.getName());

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

    // Bid thường, sau khi thành công thì có thể trigger auto-bid
    public BidDTO placeBid(String auctionId,
                           String bidderId,
                           double amount) throws SQLException {

        return placeBidInternal(
                auctionId,
                bidderId,
                amount,
                true
        );
    }

    // Bid do hệ thống auto-bid tạo ra, không trigger auto-bid tiếp để tránh vòng lặp
    public BidDTO placeBidFromAutoBid(String auctionId,
                                      String bidderId,
                                      double amount) throws SQLException {

        return placeBidInternal(
                auctionId,
                bidderId,
                amount,
                false
        );
    }

    // Xử lý đặt giá trong 1 transaction
    private BidDTO placeBidInternal(String auctionId,
                                    String bidderId,
                                    double amount,
                                    boolean shouldTriggerAutoBid)
            throws SQLException {

        validateBidInput(auctionId, bidderId, amount);

        // Cập nhật trạng thái trước khi bắt đầu transaction chính
        auctionService.updateAuctionStatus(auctionId);

        BidTransaction transaction;

        try (Connection connection =
                     DatabaseConfig.getInstance().getConnection()) {

            connection.setAutoCommit(false);

            try {
                // Lock auction row để tránh nhiều request cùng sửa 1 phiên
                Auction latestAuction = auctionRepo
                        .lockByIdForUpdate(connection, auctionId)
                        .orElseThrow(() ->
                                new AuctionNotFoundException(
                                        "Không tìm thấy phiên đấu giá: " + auctionId
                                )
                        );

                // Người bán không được bid sản phẩm của chính mình
                if (latestAuction.getSellerId() != null
                        && latestAuction.getSellerId().equals(bidderId)) {

                    throw new InvalidBidException(
                            "Người bán không được đặt giá cho sản phẩm của chính mình."
                    );
                }

                String oldWinnerId = latestAuction.getCurrentWinnerId();
                double oldPrice = latestAuction.getCurrentPrice();

                // Strategy chỉ validate nghiệp vụ bid và tạo transaction object
                BidStrategy strategy = new NormalBidStrategy();

                transaction = bidExecutor.execute(
                        strategy,
                        latestAuction,
                        bidderId,
                        amount
                );

                // Xử lý ví trước khi update auction trong DB
                updateWalletAfterSuccessfulBid(
                        connection,
                        oldWinnerId,
                        oldPrice,
                        bidderId,
                        amount,
                        auctionId
                );

                // Update auction trong cùng transaction
                boolean updated = auctionRepo.updateBidStateIfHigher(
                        connection,
                        auctionId,
                        transaction.getAmount(),
                        transaction.getBidderId()
                );

                if (!updated) {
                    throw new InvalidBidException(
                            String.format(
                                    "Giá đặt %.2f phải cao hơn giá hiện tại %.2f.",
                                    amount,
                                    oldPrice
                            )
                    );
                }

                // Lưu lịch sử bid trong cùng transaction
                bidRepo.save(connection, transaction);

                connection.commit();

            } catch (Exception e) {
                connection.rollback();

                if (e instanceof SQLException sqlException) {
                    throw sqlException;
                }

                if (e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }

                throw new SQLException(e);
            }
        }

        // Sau khi commit mới xử lý các side-effect bên ngoài transaction
        Auction freshAuction = auctionRepo.findById(auctionId)
                .orElseThrow(() ->
                        new AuctionNotFoundException(
                                "Không tìm thấy phiên sau khi đặt giá: " + auctionId
                        )
                );

        antiSnipingService.checkAndExtend(freshAuction, 30, 60);

        BidDTO bidDTO = toDTOWithDetails(transaction);

        AuctionNotifier.getInstance()
                .notifyObservers(auctionId, bidDTO);

        if (shouldTriggerAutoBid) {
            triggerAutoBidSafely(auctionId);
        }

        return bidDTO;
    }

    public List<BidDTO> getBidHistory(String auctionId)
            throws SQLException {

        if (auctionId == null || auctionId.isBlank()) {
            throw new IllegalArgumentException(
                    "auctionId không được để trống."
            );
        }

        return bidRepo.findByAuctionId(auctionId)
                .stream()
                .map(this::toDTOWithDetails)
                .collect(Collectors.toList());
    }

    public List<BidDTO> getBidsByBidderId(String bidderId)
            throws SQLException {

        if (bidderId == null || bidderId.isBlank()) {
            throw new IllegalArgumentException(
                    "bidderId không được để trống."
            );
        }

        return bidRepo.findByBidderId(bidderId)
                .stream()
                .map(this::toDTOWithDetails)
                .collect(Collectors.toList());
    }

    // Cập nhật ví trong cùng transaction với bid
    private void updateWalletAfterSuccessfulBid(Connection connection,
                                                String oldWinnerId,
                                                double oldPrice,
                                                String newWinnerId,
                                                double newAmount,
                                                String auctionId)
            throws SQLException {

        // Người cũ bị vượt giá thì mở khóa tiền cũ
        if (oldWinnerId != null
                && !oldWinnerId.isBlank()
                && !oldWinnerId.equals(newWinnerId)) {

            walletService.unlockAmount(
                    connection,
                    oldWinnerId,
                    oldPrice,
                    auctionId,
                    "Bị vượt giá trong phiên đấu giá"
            );
        }

        // Người đang dẫn đầu tự nâng giá thì mở khóa giá cũ trước
        if (oldWinnerId != null
                && oldWinnerId.equals(newWinnerId)) {

            walletService.unlockAmount(
                    connection,
                    newWinnerId,
                    oldPrice,
                    auctionId,
                    "Tự nâng giá - mở khóa giá cũ"
            );
        }

        // Khóa số tiền mới
        walletService.lockAmount(
                connection,
                newWinnerId,
                newAmount,
                auctionId,
                "Đang dẫn đầu phiên đấu giá"
        );
    }

    private void validateBidInput(String auctionId,
                                  String bidderId,
                                  double amount) {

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

        if (amount <= 0) {
            throw new IllegalArgumentException(
                    "Số tiền đặt giá phải lớn hơn 0."
            );
        }
    }

    private void triggerAutoBidSafely(String auctionId) {
        if (autoBidService == null) {
            return;
        }

        try {
            autoBidService.triggerAutoBids(auctionId);
        } catch (Exception e) {
            logger.warning(
                    "[BiddingService] Bỏ qua auto-bid do lỗi: "
                            + e.getMessage()
            );
        }
    }

    private BidDTO toDTOWithDetails(BidTransaction transaction) {
        String bidderUsername =
                resolveBidderUsername(transaction.getBidderId());

        String itemName =
                resolveItemName(transaction.getAuctionId());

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
        if (bidderId == null
                || bidderId.isBlank()
                || userRepo == null) {

            return bidderId;
        }

        try {
            var user = userRepo.findById(bidderId);

            if (user.isPresent()) {
                return user.get().getUsername();
            }
        } catch (Exception e) {
            logger.warning(
                    "[BiddingService] Không lấy được username của bidder: "
                            + e.getMessage()
            );
        }

        return bidderId;
    }

    private String resolveItemName(String auctionId) {
        if (auctionId == null
                || auctionId.isBlank()
                || auctionRepo == null
                || itemRepo == null) {

            return null;
        }

        try {
            var auction = auctionRepo.findById(auctionId);

            if (auction.isEmpty()) {
                return null;
            }

            var item = itemRepo.findById(
                    auction.get().getItemId()
            );

            if (item.isPresent()) {
                return item.get().getName();
            }
        } catch (Exception e) {
            logger.warning(
                    "[BiddingService] Không lấy được tên sản phẩm: "
                            + e.getMessage()
            );
        }

        return null;
    }
}