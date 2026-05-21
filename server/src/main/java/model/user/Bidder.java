package model.user;

import enums.Role;

import java.util.Collection;

public class Bidder extends User {

    private double balance;
    private double lockedBalance;

    public Bidder(String username, String passwordHash, String email) {
        super(username, passwordHash, email, Role.BIDDER);
        this.balance = 0.0;
        this.lockedBalance = 0.0;
    }

    public Bidder(String id, String username, String passwordHash,
                  String email, boolean active, double balance) {
        this(id, username, passwordHash, email, active, balance, 0.0);
    }

    public Bidder(String id, String username, String passwordHash,
                  String email, boolean active, double balance,
                  double lockedBalance) {
        super(id, username, passwordHash, email, Role.BIDDER, active);
        this.balance = balance;
        this.lockedBalance = lockedBalance;
    }

    public Bidder(String id, String username, String passwordHash,
                  String email, boolean active, double balance,
                  Collection<Role> roles) {
        this(id, username, passwordHash, email, active, balance, 0.0, roles);
    }

    public Bidder(String id, String username, String passwordHash,
                  String email, boolean active, double balance,
                  double lockedBalance,
                  Collection<Role> roles) {
        super(id, username, passwordHash, email, roles, active);
        addRole(Role.BIDDER);
        this.balance = balance;
        this.lockedBalance = lockedBalance;
    }

    public double getBalance() {
        return balance;
    }

    public void setBalance(double balance) {
        this.balance = balance;
        touch();
    }

    public double getLockedBalance() {
        return lockedBalance;
    }

    public void setLockedBalance(double lockedBalance) {
        this.lockedBalance = lockedBalance;
        touch();
    }

    public double getAvailableBalance() {
        return balance - lockedBalance;
    }

    @Override
    public String printInfo() {
        return super.printInfo() + String.format(
                " balance=%.2f lockedBalance=%.2f availableBalance=%.2f",
                balance,
                lockedBalance,
                getAvailableBalance()
        );
    }
}