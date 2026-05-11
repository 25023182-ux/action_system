package model.user;

import enums.Role;

import java.util.Collection;

/** NgÆ°á»i Ä‘Äƒng vÃ  quáº£n lÃ½ sáº£n pháº©m Ä‘áº¥u giÃ¡. */
public class Seller extends User {

    private String storeName;

    public Seller(String username, String passwordHash, String email, String storeName) {
        super(username, passwordHash, email, Role.SELLER);
        addRole(Role.BIDDER);
        this.storeName = storeName;
    }

    public Seller(String id, String username, String passwordHash,
                  String email, boolean active, String storeName) {
        super(id, username, passwordHash, email, Role.SELLER, active);
        addRole(Role.BIDDER);
        this.storeName = storeName;
    }

    public Seller(String id, String username, String passwordHash,
                  String email, boolean active, String storeName,
                  Collection<Role> roles) {
        super(id, username, passwordHash, email, roles, active);
        addRole(Role.SELLER);
        addRole(Role.BIDDER);
        this.storeName = storeName;
    }

    public String getStoreName() {
        return storeName;
    }

    public void setStoreName(String name) {
        this.storeName = name;
        touch();
    }

    @Override
    public String printInfo() {
        return super.printInfo() + " store=" + storeName;
    }
}

