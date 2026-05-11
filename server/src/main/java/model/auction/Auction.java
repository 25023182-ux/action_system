package model.auction;

import model.base.Entity;
import enums.AuctionStatus;

import java.time.LocalDateTime;

/**
 * Entity phiÃªn Ä‘áº¥u giÃ¡.
 */
public class Auction extends Entity {

    private final String itemId;
    private final String sellerId;
    private double currentPrice;
    private String currentWinnerId; // null náº¿u chÆ°a cÃ³ bid
    private final LocalDateTime startTime;
    private LocalDateTime endTime;
    private AuctionStatus status;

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
    }

    /**
     * Compute initial status based on start/end times.
     * OPEN: now < startTime (chá» báº¯t Ä‘áº§u)
     * RUNNING: startTime <= now < endTime (Ä‘ang diá»…n ra)
     * FINISHED: now >= endTime (quÃ¡ giá», sáº½ Ä‘Æ°á»£c close)
     * Note: FINISHED khÃ´ng lÆ°u trá»±c tiáº¿p; server sáº½ close async
     */
    private static AuctionStatus computeInitialStatus(LocalDateTime startTime, LocalDateTime endTime) {
        LocalDateTime now = LocalDateTime.now();
        if (now.isAfter(endTime)) {
            throw new IllegalArgumentException("KhÃ´ng thá»ƒ táº¡o phiÃªn Ä‘áº¥u giÃ¡ Ä‘Ã£ káº¿t thÃºc (End time is in the past).");
        }
        if (now.isBefore(startTime)) {
            return AuctionStatus.OPEN;
        } else {
            return AuctionStatus.RUNNING;
        }
    }

    public Auction(String id, String itemId, String sellerId, double currentPrice,
                   String currentWinnerId, LocalDateTime startTime,
                   LocalDateTime endTime, AuctionStatus status) {
        super(id);
        this.itemId          = itemId;
        this.sellerId        = sellerId;
        this.currentPrice    = currentPrice;
        this.currentWinnerId = currentWinnerId;
        this.startTime       = startTime;
        this.endTime         = endTime;
        this.status          = status;
    }

    // â”€â”€ Getters â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    public String        getItemId()          { return itemId; }
    public String        getSellerId()        { return sellerId; }
    public double        getCurrentPrice()    { return currentPrice; }
    public String        getCurrentWinnerId() { return currentWinnerId; }
    public LocalDateTime getStartTime()       { return startTime; }
    public LocalDateTime getEndTime()         { return endTime; }
    public AuctionStatus getStatus()          { return status; }

    // â”€â”€ Setters (nghiá»‡p vá»¥) â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    public synchronized void updateBid(double newPrice, String bidderId) {
        this.currentPrice    = newPrice;
        this.currentWinnerId = bidderId;
        touch();
    }

    public synchronized void extendEndTime(long extraSeconds) {
        this.endTime = endTime.plusSeconds(extraSeconds);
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

