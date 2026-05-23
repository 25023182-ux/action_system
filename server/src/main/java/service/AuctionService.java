package service;

import enums.AuctionStatus;
import enums.ItemType;
import exception.AuctionNotFoundException;
import manager.AuctionManager;
import model.auction.Auction;
import model.item.Item;
import model.user.User;
import repository.AuctionRepository;
import repository.ItemRepository;
import repository.UserRepository;
import shared.dto.AuctionDTO;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import config.DatabaseConfig;
import java.sql.Connection;

/**
 * Service xử lý nghiệp vụ chính của phiên đấu giá.
 * File này tập trung vào tạo phiên, cập nhật trạng thái theo thời gian,
 * xóa/hủy phiên và xử lý thanh toán sau khi phiên kết thúc.
 */
public class AuctionService {

    private final AuctionRepository auctionRepo;
    private final ItemRepository itemRepo;
    private final UserRepository userRepo;
    private final AuctionManager auctionManager;
    private final WalletService walletService;

    public AuctionService(
            AuctionRepository auctionRepo,
            ItemRepository itemRepo
    ) {
        this.auctionRepo = auctionRepo;
        this.itemRepo = itemRepo;
        this.userRepo = new UserRepository();
        this.auctionManager = AuctionManager.getInstance();

        this.walletService = new WalletService();
    }

    public AuctionDTO createAuction(String itemId,
                                    String sellerId,
                                    double startingPrice,
                                    LocalDateTime startTime,
                                    LocalDateTime endTime) throws SQLException {
        validateCreateAuction(itemId, sellerId, startingPrice, startTime, endTime);

        // Constructor của Auction tự xác định trạng thái ban đầu dựa theo thời gian.
        Auction auction = new Auction(itemId, sellerId, startingPrice, startTime, endTime);
        auctionRepo.save(auction);

        // Nếu phiên bắt đầu ngay thì cần hẹn giờ kết thúc luôn.
        if (auction.getStatus() == AuctionStatus.RUNNING) {
            auctionManager.scheduleAuctionEnd(auction);
        }

        return toDTO(auction);
    }

    /**
     * Cập nhật trạng thái phiên theo thời gian hiện tại.
     * Đây là hàm chính để xử lý các trạng thái OPEN -> RUNNING -> FINISHED.
     */
    public Auction updateAuctionStatus(String auctionId) throws SQLException {
        Auction auction = findAuctionOrThrow(auctionId);

        LocalDateTime now = LocalDateTime.now();
        AuctionStatus currentStatus = auction.getStatus();

        if (currentStatus == AuctionStatus.OPEN && !now.isBefore(auction.getStartTime())) {
            return handleOpenAuctionStatus(auction, now);
        }

        if (currentStatus == AuctionStatus.RUNNING && !now.isBefore(auction.getEndTime())) {
            return finishRunningAuction(auction);
        }

        return auction;
    }

    private Auction handleOpenAuctionStatus(Auction auction, LocalDateTime now) throws SQLException {
        if (now.isBefore(auction.getEndTime())) {
            System.out.printf("[AuctionService] Chuyển phiên %s từ OPEN sang RUNNING.%n", auction.getId());

            auction.setStatus(AuctionStatus.RUNNING);
            auctionRepo.updateStatus(auction.getId(), AuctionStatus.RUNNING);
            auctionManager.scheduleAuctionEnd(auction);

            return auction;
        }

        System.out.printf("[AuctionService] Chuyển phiên %s từ OPEN sang FINISHED do đã hết hạn.%n", auction.getId());

        auction.setStatus(AuctionStatus.FINISHED);
        auctionRepo.updateStatus(auction.getId(), AuctionStatus.FINISHED);

        return auction;
    }

    private Auction finishRunningAuction(Auction auction) throws SQLException {
        System.out.printf("[AuctionService] Chuyển phiên %s từ RUNNING sang FINISHED.%n", auction.getId());

        auction.setStatus(AuctionStatus.FINISHED);
        auctionRepo.updateStatus(auction.getId(), AuctionStatus.FINISHED);
        auctionManager.notifyAuctionFinished(auction);

        return auction;
    }
    public AuctionDTO updateAuction(String auctionId,
                                    String sellerId,
                                    String itemName,
                                    String description,
                                    double startPrice,
                                    LocalDateTime startTime,
                                    LocalDateTime endTime,
                                    String imageUrl,
                                    String itemTypeRaw) throws SQLException {
        Auction auction = findAuctionOrThrow(auctionId);

        validateSellerOwnership(auction, sellerId);

        if (auction.getStatus() != AuctionStatus.OPEN) {
            throw new IllegalStateException("Chỉ được sửa phiên đấu giá khi phiên chưa bắt đầu.");
        }

        validateCreateAuction(
                auction.getItemId(),
                auction.getSellerId(),
                startPrice,
                startTime,
                endTime
        );

        Item item = itemRepo.findById(auction.getItemId())
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy sản phẩm của phiên đấu giá."));
        ItemType newItemType = parseItemType(itemTypeRaw, item.getItemType());

        item.setName(itemName);
        item.setDescription(description == null ? "" : description);
        item.setStartingPrice(startPrice);
        item.setImageUrl(imageUrl);

        itemRepo.update(item);
        itemRepo.updateItemType(item.getId(), newItemType);
        // Vì auction còn OPEN nên current_price phải khớp với giá khởi điểm mới
        auctionRepo.updateCurrentPrice(auctionId, startPrice);

        auctionRepo.updateAuctionTimes(auctionId, startTime, endTime);

        Auction updated = auctionRepo.findById(auctionId)
                .orElseThrow(() -> new AuctionNotFoundException("Không tìm thấy phiên sau khi cập nhật."));

        return toDTO(updated);
    }

    public void deleteAuction(String auctionId, String sellerId) throws SQLException {
        Auction auction = findAuctionOrThrow(auctionId);

        validateSellerOwnership(auction, sellerId);

        if (auction.getStatus() == AuctionStatus.RUNNING) {
            throw new IllegalStateException("Không thể xóa phiên đang diễn ra.");
        }

        auctionRepo.delete(auctionId);
    }

    public void cancelAuction(String auctionId) throws SQLException {
        auctionManager.cancelAuction(auctionId);
    }

    public List<AuctionDTO> getAllAuctions() throws SQLException {
        return auctionRepo.findAll()
                .stream()
                .map(auction -> {
                    try {
                        return updateAuctionStatus(auction.getId());
                    } catch (SQLException e) {
                        System.err.println("[AuctionService] Không thể cập nhật trạng thái phiên "
                                + auction.getId() + ": " + e.getMessage());
                        return auction;
                    }
                })
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public AuctionDTO getAuction(String auctionId) throws SQLException {
        // Khi lấy chi tiết một phiên thì cập nhật trạng thái trước để dữ liệu không bị cũ.
        Auction auction = updateAuctionStatus(auctionId);
        return toDTO(auction);
    }

    public List<AuctionDTO> getAuctionsByStatus(AuctionStatus status) throws SQLException {
        return auctionRepo.findByStatus(status)
                .stream()
                .map(auction -> {
                    try {
                        return updateAuctionStatus(auction.getId());
                    } catch (SQLException e) {
                        System.err.println("[AuctionService] Không thể cập nhật trạng thái phiên "
                                + auction.getId() + ": " + e.getMessage());
                        return auction;
                    }
                })
                .filter(auction -> auction.getStatus() == status)
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public List<AuctionDTO> getAuctionsBySeller(String sellerId) throws SQLException {
        return auctionRepo.findBySellerId(sellerId)
                .stream()
                .map(auction -> {
                    try {
                        return updateAuctionStatus(auction.getId());
                    } catch (SQLException e) {
                        System.err.println("[AuctionService] Không thể cập nhật trạng thái phiên "
                                + auction.getId() + ": " + e.getMessage());
                        return auction;
                    }
                })
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public AuctionDTO payAuction(String auctionId, String payerId)
            throws SQLException {

        Auction updatedAuction;

        try (Connection connection =
                     DatabaseConfig.getInstance().getConnection()) {

            connection.setAutoCommit(false);

            try {
                Auction auction = auctionRepo.lockByIdForUpdate(
                                connection,
                                auctionId
                        )
                        .orElseThrow(() ->
                                new AuctionNotFoundException(
                                        "Không tìm thấy phiên đấu giá: " + auctionId
                                )
                        );

                // Nếu đã thanh toán/hoàn tất rồi thì không xử lý lại
                if (auction.getStatus() == AuctionStatus.PAID
                        || auction.getStatus() == AuctionStatus.COMPLETED) {

                    connection.commit();
                    return toDTO(auction);
                }

                validatePayment(auction, payerId);

                double paymentAmount = auction.getCurrentPrice();

                walletService.payFromLockedInTransaction(
                        connection,
                        payerId,
                        paymentAmount,
                        auctionId,
                        "Thanh toán phiên đấu giá"
                );

                auctionRepo.updateStatus(
                        connection,
                        auctionId,
                        AuctionStatus.PAID
                );

                updatedAuction = auctionRepo.lockByIdForUpdate(
                                connection,
                                auctionId
                        )
                        .orElseThrow(() ->
                                new AuctionNotFoundException(
                                        "Không tìm thấy phiên sau khi thanh toán."
                                )
                        );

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

        return toDTO(updatedAuction);
    }

    public AuctionDTO confirmReceived(
            String auctionId,
            String buyerId
    ) throws SQLException {

        Auction auction = findAuctionOrThrow(auctionId);

        validateConfirmReceived(auction, buyerId);

        // Đã completed rồi thì không xử lý thêm
        if (auction.getStatus() == AuctionStatus.COMPLETED) {
            return toDTO(auction);
        }

        double releaseAmount = auction.getCurrentPrice();

        walletService.releaseToSeller(
                auction.getSellerId(),
                releaseAmount,
                auctionId,
                "Hệ thống release tiền cho người bán"
        );

        auctionRepo.updateStatus(
                auctionId,
                AuctionStatus.COMPLETED
        );

        Auction updated =
                auctionRepo.findById(auctionId)
                        .orElseThrow(() ->
                                new AuctionNotFoundException(
                                        "Không tìm thấy phiên sau khi hoàn tất giao dịch."
                                )
                        );

        return toDTO(updated);
    }

    private void validateSellerOwnership(Auction auction, String sellerId) {
        if (sellerId == null || sellerId.isBlank()) {
            throw new IllegalArgumentException("Không xác định được người bán.");
        }

        if (auction.getSellerId() == null || !auction.getSellerId().equals(sellerId)) {
            throw new SecurityException("Bạn không có quyền thao tác phiên đấu giá này.");
        }
    }

    private void validatePayment(Auction auction, String payerId) {
        if (auction.getStatus() != AuctionStatus.FINISHED && auction.getStatus() != AuctionStatus.PAID) {
            throw new IllegalStateException("Phiên đấu giá phải kết thúc trước khi thanh toán.");
        }

        if (auction.getCurrentWinnerId() == null || auction.getCurrentWinnerId().isBlank()) {
            throw new IllegalStateException("Phiên đấu giá này chưa có người thắng.");
        }

        if (payerId == null || payerId.isBlank()) {
            throw new IllegalArgumentException("Không xác định được người thanh toán.");
        }

        if (!auction.getCurrentWinnerId().equals(payerId)) {
            throw new IllegalArgumentException("Chỉ người thắng phiên đấu giá mới có thể thanh toán.");
        }
    }

    private void validateConfirmReceived(
            Auction auction,
            String buyerId
    ) {

        if (auction.getStatus() != AuctionStatus.PAID
                && auction.getStatus() != AuctionStatus.COMPLETED) {

            throw new IllegalStateException(
                    "Phiên đấu giá phải ở trạng thái PAID."
            );
        }

        if (auction.getCurrentWinnerId() == null
                || auction.getCurrentWinnerId().isBlank()) {

            throw new IllegalStateException(
                    "Phiên đấu giá chưa có người thắng."
            );
        }

        if (buyerId == null || buyerId.isBlank()) {

            throw new IllegalArgumentException(
                    "Không xác định được người xác nhận."
            );
        }

        if (!auction.getCurrentWinnerId().equals(buyerId)) {

            throw new IllegalArgumentException(
                    "Chỉ người thắng mới có thể xác nhận đã nhận hàng."
            );
        }
    }

    private void validateCreateAuction(String itemId,
                                       String sellerId,
                                       double startingPrice,
                                       LocalDateTime startTime,
                                       LocalDateTime endTime) {
        if (itemId == null || itemId.isBlank()) {
            throw new IllegalArgumentException("itemId không được để trống.");
        }

        if (sellerId == null || sellerId.isBlank()) {
            throw new IllegalArgumentException("sellerId không được để trống.");
        }

        if (startingPrice <= 0) {
            throw new IllegalArgumentException("Giá khởi điểm phải lớn hơn 0.");
        }

        if (startTime == null || endTime == null) {
            throw new IllegalArgumentException("Thời gian bắt đầu/kết thúc không được để trống.");
        }

        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("Thời gian kết thúc phải sau thời gian bắt đầu.");
        }
    }

    private Auction findAuctionOrThrow(String auctionId) throws SQLException {
        if (auctionId == null || auctionId.isBlank()) {
            throw new IllegalArgumentException("Mã phiên đấu giá không được để trống.");
        }

        return auctionRepo.findById(auctionId)
                .orElseThrow(() -> new AuctionNotFoundException("Không tìm thấy phiên đấu giá: " + auctionId));
    }

    private AuctionDTO toDTO(Auction auction) {
        String itemName = auction.getItemId();
        String imageUrl = null;
        String itemType = null;
        double startPrice = auction.getCurrentPrice();

        String winnerId = auction.getCurrentWinnerId();
        String winnerDisplay = resolveWinnerDisplay(winnerId);

        if (itemRepo != null) {
            try {
                Optional<Item> itemOpt = itemRepo.findById(auction.getItemId());

                if (itemOpt.isPresent()) {
                    Item item = itemOpt.get();
                    itemName = item.getName();
                    imageUrl = item.getImageUrl();
                    startPrice = item.getStartingPrice();
                    itemType = item.getItemType() == null ? null : item.getItemType().name();
                }
            } catch (SQLException e) {
                System.err.println("[AuctionService] Không lấy được thông tin sản phẩm: " + e.getMessage());
            }
        }

        AuctionDTO dto = new AuctionDTO(
                auction.getId(),
                auction.getItemId(),
                itemName,
                imageUrl,
                auction.getSellerId(),
                startPrice,
                auction.getCurrentPrice(),
                winnerId,
                winnerDisplay,
                winnerDisplay,
                auction.getStartTime(),
                auction.getEndTime(),
                auction.getStatus()
        );

        dto.setItemType(itemType);

        return dto;
    }
    private ItemType parseItemType(String raw, ItemType fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }

        try {
            return ItemType.valueOf(raw.trim().toUpperCase());
        } catch (Exception e) {
            throw new IllegalArgumentException("Loại sản phẩm không hợp lệ.");
        }
    }

    private String resolveWinnerDisplay(String winnerId) {
        if (winnerId == null || winnerId.isBlank()) {
            return winnerId;
        }

        try {
            Optional<User> userOpt = userRepo.findById(winnerId);

            if (userOpt.isPresent()) {
                User user = userOpt.get();

                if (user.getUsername() != null && !user.getUsername().isBlank()) {
                    return user.getUsername();
                }
            }
        } catch (SQLException e) {
            System.err.println("[AuctionService] Không lấy được tên người thắng: " + e.getMessage());
        }

        return winnerId;
    }
}