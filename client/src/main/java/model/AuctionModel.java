package model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class AuctionModel {

    private String id;
    private String itemId;
    private String itemName;
    private String description;
    private String sellerId;
    private String itemType;
    private String imageUrl;

    private double startPrice;
    private double currentPrice;

    private String currentWinner;
    private String currentWinnerId;
    private String lastBidder;
    private String status;

    private Object startTime;
    private Object endTime;

    public AuctionModel() {
    }

    public String getId() {
        return id;
    }

    public String getAuctionId() {
        return id;
    }

    public String getItemId() {
        return itemId;
    }

    public String getItemName() {
        return itemName;
    }

    public String getTitle() {
        return itemName;
    }

    public String getName() {
        return itemName;
    }

    public String getDescription() {
        return description;
    }

    public String getSellerId() {
        return sellerId;
    }

    public String getItemType() {
        return itemType;
    }

    public String getCategory() {
        return itemType;
    }

    public String getType() {
        return itemType;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public double getStartPrice() {
        return startPrice;
    }

    public double getStartingPrice() {
        return startPrice;
    }

    public double getCurrentPrice() {
        return currentPrice;
    }

    public double getPrice() {
        return currentPrice;
    }

    public String getCurrentWinner() {
        if (currentWinner != null && !currentWinner.isBlank()) {
            return currentWinner;
        }

        return currentWinnerId;
    }

    public String getCurrentWinnerId() {
        return currentWinnerId;
    }

    public String getLastBidder() {
        return lastBidder;
    }

    public String getStatus() {
        return status;
    }

    public String getStartTime() {
        return normalizeTime(startTime);
    }

    public String getEndTime() {
        return normalizeTime(endTime);
    }

    public String getAuctionEndTime() {
        return getEndTime();
    }

    public Object getStartTimeRaw() {
        return startTime;
    }

    public Object getEndTimeRaw() {
        return endTime;
    }

    public void setId(String id) {
        this.id = id;
    }

    public void setAuctionId(String id) {
        this.id = id;
    }

    public void setItemId(String itemId) {
        this.itemId = itemId;
    }

    public void setItemName(String itemName) {
        this.itemName = itemName;
    }

    public void setTitle(String itemName) {
        this.itemName = itemName;
    }

    public void setName(String itemName) {
        this.itemName = itemName;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setSellerId(String sellerId) {
        this.sellerId = sellerId;
    }

    public void setItemType(String itemType) {
        this.itemType = itemType;
    }

    public void setCategory(String itemType) {
        this.itemType = itemType;
    }

    public void setType(String itemType) {
        this.itemType = itemType;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public void setStartPrice(double startPrice) {
        this.startPrice = startPrice;
    }

    public void setStartingPrice(double startPrice) {
        this.startPrice = startPrice;
    }

    public void setCurrentPrice(double currentPrice) {
        this.currentPrice = currentPrice;
    }

    public void setPrice(double currentPrice) {
        this.currentPrice = currentPrice;
    }

    public void setCurrentWinner(String currentWinner) {
        this.currentWinner = currentWinner;
    }

    public void setCurrentWinnerId(String currentWinnerId) {
        this.currentWinnerId = currentWinnerId;
    }

    public void setLastBidder(String lastBidder) {
        this.lastBidder = lastBidder;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void setStartTime(Object startTime) {
        this.startTime = startTime;
    }

    public void setEndTime(Object endTime) {
        this.endTime = endTime;
    }

    public void setAuctionEndTime(Object endTime) {
        this.endTime = endTime;
    }

    private String normalizeTime(Object value) {
        if (value == null) {
            return "";
        }

        if (value instanceof String text) {
            return text;
        }

        if (value instanceof List<?> list) {
            return formatTimeList(list);
        }

        return String.valueOf(value);
    }

    private String formatTimeList(List<?> list) {
        if (list.size() < 3) {
            return "";
        }

        int year = getInt(list, 0);
        int month = getInt(list, 1);
        int day = getInt(list, 2);
        int hour = list.size() > 3 ? getInt(list, 3) : 0;
        int minute = list.size() > 4 ? getInt(list, 4) : 0;
        int second = list.size() > 5 ? getInt(list, 5) : 0;

        return String.format(
                "%04d-%02d-%02dT%02d:%02d:%02d",
                year,
                month,
                day,
                hour,
                minute,
                second
        );
    }

    private int getInt(List<?> list, int index) {
        Object value = list.get(index);

        if (value instanceof Number number) {
            return number.intValue();
        }

        return Integer.parseInt(String.valueOf(value));
    }
}