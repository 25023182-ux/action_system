package model.user;

import enums.Role;
import model.base.Entity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Abstract class User.
 *
 * Má»™t account cÃ³ thá»ƒ cÃ³ nhiá»u quyá»n nghiá»‡p vá»¥ cÃ¹ng lÃºc, vÃ­ dá»¥ BIDDER + SELLER.
 * Váº«n giá»¯ cÃ¢y káº¿ thá»«a Bidder/Seller/Admin Ä‘á»ƒ Ä‘Ãºng yÃªu cáº§u OOP cá»§a bÃ i lá»›n,
 * nhÆ°ng quyá»n thá»±c táº¿ Ä‘Æ°á»£c kiá»ƒm tra báº±ng roles thay vÃ¬ chá»‰ má»™t field role.
 */
public abstract class User extends Entity {

    private String username;
    private String passwordHash;
    private String email;
    private final Set<Role> roles = EnumSet.noneOf(Role.class);
    private boolean active;

    protected User(String username, String passwordHash, String email, Role primaryRole) {
        super();
        this.username = username;
        this.passwordHash = passwordHash;
        this.email = email;
        this.active = true;
        addRole(primaryRole == null ? Role.BIDDER : primaryRole);
    }

    protected User(String id, String username, String passwordHash, String email,
                   Role primaryRole, boolean active) {
        super(id);
        this.username = username;
        this.passwordHash = passwordHash;
        this.email = email;
        this.active = active;
        addRole(primaryRole == null ? Role.BIDDER : primaryRole);
    }

    protected User(String id, String username, String passwordHash, String email,
                   Collection<Role> roles, boolean active) {
        super(id);
        this.username = username;
        this.passwordHash = passwordHash;
        this.email = email;
        this.active = active;
        setRoles(roles);
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getEmail() {
        return email;
    }

    /**
     * Role chÃ­nh Ä‘á»ƒ tÆ°Æ¡ng thÃ­ch vá»›i code cÅ©.
     * ADMIN Æ°u tiÃªn cao nháº¥t, sau Ä‘Ã³ SELLER, cuá»‘i cÃ¹ng BIDDER.
     */
    public Role getRole() {
        if (roles.contains(Role.ADMIN)) {
            return Role.ADMIN;
        }
        if (roles.contains(Role.SELLER)) {
            return Role.SELLER;
        }
        return Role.BIDDER;
    }

    public List<Role> getRoles() {
        return new ArrayList<>(roles);
    }

    public boolean hasRole(Role role) {
        return role != null && roles.contains(role);
    }

    public boolean isBidder() {
        return hasRole(Role.BIDDER);
    }

    public boolean isSeller() {
        return hasRole(Role.SELLER);
    }

    public boolean isAdmin() {
        return hasRole(Role.ADMIN);
    }

    public boolean isActive() {
        return active;
    }

    public void setUsername(String username) {
        this.username = username;
        touch();
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
        touch();
    }

    public void setEmail(String email) {
        this.email = email;
        touch();
    }

    public void setActive(boolean active) {
        this.active = active;
        touch();
    }

    public void addRole(Role role) {
        if (role != null) {
            roles.add(role);
            touch();
        }
    }

    public void removeRole(Role role) {
        if (role != null && role != Role.BIDDER) {
            roles.remove(role);
            touch();
        }
        if (roles.isEmpty()) {
            roles.add(Role.BIDDER);
        }
    }

    public void setRoles(Collection<Role> newRoles) {
        roles.clear();
        if (newRoles != null) {
            for (Role role : newRoles) {
                if (role != null) {
                    roles.add(role);
                }
            }
        }
        if (roles.isEmpty()) {
            roles.add(Role.BIDDER);
        }
        touch();
    }

    @Override
    public String printInfo() {
        return String.format("roles=%s id=%s username=%s email=%s active=%b",
                roles, getId(), username, email, active);
    }
}

