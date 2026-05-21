package model.wallet;

import java.time.LocalDateTime;

public class WalletTransaction {

    private String id;

    private String userId;

    private WalletTransactionType type;

    private double amount;

    private double balanceBefore;

    private double balanceAfter;

    private double lockedBefore;

    private double lockedAfter;

    private String auctionId;

    private String description;

    private LocalDateTime createdAt;

    public WalletTransaction() {
    }

    public WalletTransaction(
            String id,
            String userId,
            WalletTransactionType type,
            double amount,
            double balanceBefore,
            double balanceAfter,
            double lockedBefore,
            double lockedAfter,
            String auctionId,
            String description,
            LocalDateTime createdAt
    ) {
        this.id = id;
        this.userId = userId;
        this.type = type;
        this.amount = amount;
        this.balanceBefore = balanceBefore;
        this.balanceAfter = balanceAfter;
        this.lockedBefore = lockedBefore;
        this.lockedAfter = lockedAfter;
        this.auctionId = auctionId;
        this.description = description;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public WalletTransactionType getType() {
        return type;
    }

    public void setType(WalletTransactionType type) {
        this.type = type;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public double getBalanceBefore() {
        return balanceBefore;
    }

    public void setBalanceBefore(double balanceBefore) {
        this.balanceBefore = balanceBefore;
    }

    public double getBalanceAfter() {
        return balanceAfter;
    }

    public void setBalanceAfter(double balanceAfter) {
        this.balanceAfter = balanceAfter;
    }

    public double getLockedBefore() {
        return lockedBefore;
    }

    public void setLockedBefore(double lockedBefore) {
        this.lockedBefore = lockedBefore;
    }

    public double getLockedAfter() {
        return lockedAfter;
    }

    public void setLockedAfter(double lockedAfter) {
        this.lockedAfter = lockedAfter;
    }

    public String getAuctionId() {
        return auctionId;
    }

    public void setAuctionId(String auctionId) {
        this.auctionId = auctionId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}