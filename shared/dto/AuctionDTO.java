package shared.dto;
import enums.AuctionStatus;

import java.time.LocalDateTime;

public class AuctionDTO {

    private String id;
    private String itemId;
    private String itemName;
    private String imageUrl;
    private String itemType;
    private String sellerId;

    private double startPrice;
    private double currentPrice;

    private String currentWinnerId;
    private String currentWinner;
    private String lastBidder;

    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private AuctionStatus status;

    public AuctionDTO() {
    }

    public AuctionDTO(String id,
                      String itemId,
                      String sellerId,
                      double currentPrice,
                      String currentWinnerId,
                      LocalDateTime startTime,
                      LocalDateTime endTime,
                      AuctionStatus status) {
        this.id = id;
        this.itemId = itemId;
        this.sellerId = sellerId;
        this.currentPrice = currentPrice;
        this.currentWinnerId = currentWinnerId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
    }

    public AuctionDTO(String id,
                      String itemId,
                      String itemName,
                      String sellerId,
                      double startPrice,
                      double currentPrice,
                      String currentWinnerId,
                      String currentWinner,
                      String lastBidder,
                      LocalDateTime startTime,
                      LocalDateTime endTime,
                      AuctionStatus status) {
        this(id, itemId, itemName, null, sellerId, startPrice, currentPrice,
                currentWinnerId, currentWinner, lastBidder, startTime, endTime, status);
    }

    public AuctionDTO(String id,
                      String itemId,
                      String itemName,
                      String imageUrl,
                      String sellerId,
                      double startPrice,
                      double currentPrice,
                      String currentWinnerId,
                      String currentWinner,
                      String lastBidder,
                      LocalDateTime startTime,
                      LocalDateTime endTime,
                      AuctionStatus status) {
        this.id = id;
        this.itemId = itemId;
        this.itemName = itemName;
        this.imageUrl = imageUrl;
        this.sellerId = sellerId;
        this.startPrice = startPrice;
        this.currentPrice = currentPrice;
        this.currentWinnerId = currentWinnerId;
        this.currentWinner = currentWinner;
        this.lastBidder = lastBidder;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
    }

    public String getId() {
        return id;
    }

    public String getItemId() {
        return itemId;
    }

    public String getItemName() {
        return itemName;
    }

    public String getImageUrl() {
        return imageUrl;
    }
    public String getItemType() {
        return itemType;
    }
    public String getSellerId() {
        return sellerId;
    }

    public double getStartPrice() {
        return startPrice;
    }

    public double getCurrentPrice() {
        return currentPrice;
    }

    public String getCurrentWinnerId() {
        return currentWinnerId;
    }

    public String getCurrentWinner() {
        return currentWinner;
    }

    public String getLastBidder() {
        return lastBidder;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public AuctionStatus getStatus() {
        return status;
    }


    public void setId(String id) {
        this.id = id;
    }

    public void setItemId(String itemId) {
        this.itemId = itemId;
    }

    public void setItemName(String itemName) {
        this.itemName = itemName;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public void setItemType(String itemType) {
        this.itemType = itemType;
    }

    public void setSellerId(String sellerId) {
        this.sellerId = sellerId;
    }

    public void setStartPrice(double startPrice) {
        this.startPrice = startPrice;
    }

    public void setCurrentPrice(double currentPrice) {
        this.currentPrice = currentPrice;
    }

    public void setCurrentWinnerId(String currentWinnerId) {
        this.currentWinnerId = currentWinnerId;
    }

    public void setCurrentWinner(String currentWinner) {
        this.currentWinner = currentWinner;
    }

    public void setLastBidder(String lastBidder) {
        this.lastBidder = lastBidder;
    }

    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    public void setStatus(AuctionStatus status) {
        this.status = status;
    }
}