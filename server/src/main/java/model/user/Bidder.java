package model.user;

import enums.Role;

import java.util.Collection;

/** NgÆ°á»i tham gia Ä‘áº¥u giÃ¡. */
public class Bidder extends User {

    private double balance;

    public Bidder(String username, String passwordHash, String email) {
        super(username, passwordHash, email, Role.BIDDER);
        this.balance = 0.0;
    }

    public Bidder(String id, String username, String passwordHash,
                  String email, boolean active, double balance) {
        super(id, username, passwordHash, email, Role.BIDDER, active);
        this.balance = balance;
    }

    public Bidder(String id, String username, String passwordHash,
                  String email, boolean active, double balance,
                  Collection<Role> roles) {
        super(id, username, passwordHash, email, roles, active);
        addRole(Role.BIDDER);
        this.balance = balance;
    }

    public double getBalance() {
        return balance;
    }

    public void setBalance(double balance) {
        this.balance = balance;
        touch();
    }

    @Override
    public String printInfo() {
        return super.printInfo() + String.format(" balance=%.2f", balance);
    }
}

