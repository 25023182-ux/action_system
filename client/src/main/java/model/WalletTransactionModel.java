package model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@JsonIgnoreProperties(ignoreUnknown = true)
public class WalletTransactionModel {

    private String id;
    private String userId;
    private String type;
    private double amount;
    private double balanceBefore;
    private double balanceAfter;
    private double lockedBefore;
    private double lockedAfter;
    private String auctionId;
    private String description;
    private String createdAt;

    private static final DateTimeFormatter INPUT_FORMATTER =
            DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private static final DateTimeFormatter DISPLAY_FORMATTER =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public WalletTransactionModel() {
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

    public String getType() {
        return type;
    }

    public void setType(String type) {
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
        return description == null ? "" : description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getTypeLabel() {
        if (type == null || type.isBlank()) {
            return "Không xác định";
        }

        return switch (type.trim().toUpperCase()) {
            case "DEPOSIT" -> "Nạp tiền";
            case "LOCK" -> "Khóa tiền";
            case "UNLOCK" -> "Mở khóa";
            case "PAYMENT" -> "Thanh toán";
            default -> type;
        };
    }

    public String getFormattedAmount() {
        return formatCurrency(amount);
    }

    public String getFormattedBalanceChange() {
        return formatCurrency(balanceBefore)
                + " → "
                + formatCurrency(balanceAfter);
    }

    public String getFormattedLockedChange() {
        return formatCurrency(lockedBefore)
                + " → "
                + formatCurrency(lockedAfter);
    }

    public String getFormattedDate() {
        if (createdAt == null || createdAt.isBlank()) {
            return "-";
        }

        try {
            LocalDateTime time =
                    LocalDateTime.parse(createdAt, INPUT_FORMATTER);

            return time.format(DISPLAY_FORMATTER);
        } catch (Exception e) {
            return createdAt;
        }
    }

    private String formatCurrency(double value) {
        return NumberFormat
                .getInstance(new Locale("vi", "VN"))
                .format(value) + " VND";
    }
}