package shared.dto;

import java.time.LocalDateTime;
import java.time.ZoneId;

public class BidDTO {
    private String id;
    private String auctionId;
    private String itemName;

    private String bidderId;
    private String bidder;
    private String bidderUsername;

    private double amount;

    private LocalDateTime bidTime;
    private String timestamp;
    private long timestampMillis;
    private String status;

    public BidDTO() {
    }

    public BidDTO(String id,
                   String auctionId,
                   String bidderId,
                   double amount,
                   LocalDateTime bidTime) {
        this.id = id;
        this.auctionId = auctionId;
        this.bidderId = bidderId;
        this.bidder = bidderId;
        this.amount = amount;
        setBidTime(bidTime);
    }

    public BidDTO(String id,
                   String auctionId,
                   String bidderId,
                   String bidder,
                   double amount,
                   LocalDateTime bidTime) {
        this.id = id;
        this.auctionId = auctionId;
        this.bidderId = bidderId;
        this.bidder = bidder;
        this.amount = amount;
        setBidTime(bidTime);
    }

    public BidDTO(String id,
                   String auctionId,
                   String itemName,
                   String bidderId,
                   String bidderUsername,
                   double amount,
                   LocalDateTime bidTime,
                   String status) {
        this.id = id;
        this.auctionId = auctionId;
        this.itemName = itemName;
        this.bidderId = bidderId;
        this.bidderUsername = bidderUsername;
        this.bidder = bidderUsername != null ? bidderUsername : bidderId;
        this.amount = amount;
        this.status = status;
        setBidTime(bidTime);
    }

    public String getId() {
        return id;
    }

    public String getAuctionId() {
        return auctionId;
    }

    public String getItemName() {
        return itemName;
    }

    public String getBidderId() {
        return bidderId;
    }

    public String getBidder() {
        return bidder;
    }

    public String getBidderUsername() {
        return bidderUsername;
    }

    public double getAmount() {
        return amount;
    }

    public LocalDateTime getBidTime() {
        return bidTime;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public long getTimestampMillis() {
        return timestampMillis;
    }

    public String getStatus() {
        return status;
    }

    public void setId(String id) {
        this.id = id;
    }

    public void setAuctionId(String auctionId) {
        this.auctionId = auctionId;
    }

    public void setItemName(String itemName) {
        this.itemName = itemName;
    }

    public void setBidderId(String bidderId) {
        this.bidderId = bidderId;
        if (this.bidder == null) {
            this.bidder = bidderId;
        }
    }

    public void setBidder(String bidder) {
        this.bidder = bidder;
    }

    public void setBidderUsername(String bidderUsername) {
        this.bidderUsername = bidderUsername;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public void setBidTime(LocalDateTime bidTime) {
        this.bidTime = bidTime;

        if (bidTime != null) {
            this.timestamp = bidTime.toString();
            this.timestampMillis = bidTime
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli();
        }
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public void setTimestampMillis(long timestampMillis) {
        this.timestampMillis = timestampMillis;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
