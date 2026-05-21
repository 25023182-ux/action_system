package model;

import javafx.beans.property.*;

public class BidModel {

    private final StringProperty id = new SimpleStringProperty();
    private final StringProperty auctionId = new SimpleStringProperty();
    private final StringProperty bidderUsername = new SimpleStringProperty();
    private final DoubleProperty amount = new SimpleDoubleProperty();
    private final StringProperty timestamp = new SimpleStringProperty();
    private long timestampEpoch;

    public BidModel() {}

    public BidModel(String id, String auctionId, String bidderUsername, double amount,
                    String timestamp, long timestampEpoch) {
        this.id.set(id);
        this.auctionId.set(auctionId);
        this.bidderUsername.set(bidderUsername);
        this.amount.set(amount);
        this.timestamp.set(timestamp);
        this.timestampEpoch = timestampEpoch;
    }

    public String getId() {
        return id.get();
    }

    public String getAuctionId() {
        return auctionId.get();
    }

    public String getBidderUsername() {
        return bidderUsername.get();
    }

    public void setBidderUsername(String value) {
        bidderUsername.set(value);
    }

    public StringProperty bidderUsernameProperty() {
        return bidderUsername;
    }

    public double getAmount() {
        return amount.get();
    }

    public void setAmount(double value) {
        amount.set(value);
    }

    public DoubleProperty amountProperty() {
        return amount;
    }

    public String getTimestamp() {
        return timestamp.get();
    }

    public void setTimestamp(String value) {
        timestamp.set(value);
    }

    public StringProperty timestampProperty() {
        return timestamp;
    }

    public long getTimestampEpoch() {
        return timestampEpoch;
    }

    public void setTimestampEpoch(long value) {
        this.timestampEpoch = value;
    }
}