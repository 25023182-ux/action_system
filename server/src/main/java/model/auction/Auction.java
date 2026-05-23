package model.auction;

import model.base.Entity;
import enums.AuctionStatus;

import java.time.LocalDateTime;


public class Auction extends Entity {

    private final String itemId;
    private final String sellerId;
    private double currentPrice;
    private String currentWinnerId;
    private final LocalDateTime startTime;
    private LocalDateTime endTime;
    private AuctionStatus status;
    private int antiSnipingExtensions;

    public Auction(String itemId, String sellerId, double startingPrice,
                   LocalDateTime startTime, LocalDateTime endTime) {
        super();
        this.itemId          = itemId;
        this.sellerId        = sellerId;
        this.currentPrice    = startingPrice;
        this.currentWinnerId = null;
        this.startTime       = startTime;
        this.endTime         = endTime;
        // Initialize status based on timing (not hardcoded OPEN)
        this.status          = computeInitialStatus(startTime, endTime);
        this.antiSnipingExtensions = 0;
    }

    public Auction(String id, String itemId, String sellerId, double currentPrice,
                   String currentWinnerId, LocalDateTime startTime,
                   LocalDateTime endTime, AuctionStatus status) {
        this(
                id,
                itemId,
                sellerId,
                currentPrice,
                currentWinnerId,
                startTime,
                endTime,
                status,
                0
        );
    }

    /**
     * Tính trạng thái ban đầu khi tạo phiên.
     *
     * Nếu chưa tới giờ bắt đầu thì OPEN.
     * Nếu đang trong thời gian đấu giá thì RUNNING.
     *
     * Các trạng thái như FINISHED, COMPLETED, PAID, CANCELED
     * sẽ được xử lý ở các bước sau.
     */
    private static AuctionStatus computeInitialStatus(LocalDateTime startTime, LocalDateTime endTime) {
        if (startTime == null || endTime == null) {
            throw new IllegalArgumentException("Thời gian bắt đầu và kết thúc không được để trống");
        }

        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("Thời gian kết thúc phải sau thời gian bắt đầu");
        }

        LocalDateTime now = LocalDateTime.now();

        if (!endTime.isAfter(now)) {
            throw new IllegalArgumentException("Không thể tạo phiên đấu giá đã kết thúc");
        }

        if (now.isBefore(startTime)) {
            return AuctionStatus.OPEN;
        }

        return AuctionStatus.RUNNING;
    }

    public Auction(String id, String itemId, String sellerId, double currentPrice,
                   String currentWinnerId, LocalDateTime startTime,
                   LocalDateTime endTime, AuctionStatus status,
                   int antiSnipingExtensions) {
        super(id);
        this.itemId          = itemId;
        this.sellerId        = sellerId;
        this.currentPrice    = currentPrice;
        this.currentWinnerId = currentWinnerId;
        this.startTime       = startTime;
        this.endTime         = endTime;
        this.status          = status;
        this.antiSnipingExtensions = antiSnipingExtensions;
    }

    public String        getItemId()          { return itemId; }
    public String        getSellerId()        { return sellerId; }
    public double        getCurrentPrice()    { return currentPrice; }
    public String        getCurrentWinnerId() { return currentWinnerId; }
    public LocalDateTime getStartTime()       { return startTime; }
    public LocalDateTime getEndTime()         { return endTime; }
    public AuctionStatus getStatus()          { return status; }
    public int getAntiSnipingExtensions()     {return antiSnipingExtensions;}

    public synchronized void updateBid(double newPrice, String bidderId) {
        this.currentPrice    = newPrice;
        this.currentWinnerId = bidderId;
        touch();
    }

    public synchronized void extendEndTime(long extraSeconds) {
        this.endTime = endTime.plusSeconds(extraSeconds);
        touch();
    }

    public synchronized void incrementAntiSnipingExtensions() {
        this.antiSnipingExtensions++;
        touch();
    }

    public void setStatus(AuctionStatus status) {
        this.status = status;
        touch();
    }

    @Override
    public String printInfo() {
        return String.format("Auction[%s] item=%s status=%s price=%.2f winner=%s end=%s",
                getId(), itemId, status, currentPrice, currentWinnerId, endTime);
    }
}

