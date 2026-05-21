package model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.text.NumberFormat;
import java.util.Locale;

@JsonIgnoreProperties(ignoreUnknown = true)
public class WalletModel {

    private double balance;
    private double lockedBalance;
    private double availableBalance;

    public WalletModel() {
    }

    public double getBalance() {
        return balance;
    }

    public void setBalance(double balance) {
        this.balance = balance;
    }

    public double getLockedBalance() {
        return lockedBalance;
    }

    public void setLockedBalance(double lockedBalance) {
        this.lockedBalance = lockedBalance;
    }

    public double getAvailableBalance() {
        return availableBalance;
    }

    public void setAvailableBalance(double availableBalance) {
        this.availableBalance = availableBalance;
    }

    public String getFormattedBalance() {
        return formatCurrency(balance);
    }

    public String getFormattedLockedBalance() {
        return formatCurrency(lockedBalance);
    }

    public String getFormattedAvailableBalance() {
        return formatCurrency(availableBalance);
    }

    private String formatCurrency(double value) {
        return NumberFormat
                .getInstance(new Locale("vi", "VN"))
                .format(value) + " VND";
    }
}