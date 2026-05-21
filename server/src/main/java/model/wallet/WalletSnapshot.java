package model.wallet;

public class WalletSnapshot {

    private double balance;

    private double lockedBalance;

    public WalletSnapshot() {
    }

    public WalletSnapshot(double balance, double lockedBalance) {
        this.balance = balance;
        this.lockedBalance = lockedBalance;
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
        return balance - lockedBalance;
    }

    @Override
    public String toString() {
        return "WalletSnapshot{" +
                "balance=" + balance +
                ", lockedBalance=" + lockedBalance +
                ", availableBalance=" + getAvailableBalance() +
                '}';
    }
}