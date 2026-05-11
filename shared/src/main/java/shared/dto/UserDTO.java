package shared.dto;

import enums.Role;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public class UserDTO {
    private String id;
    private String username;
    private String email;
    /**
     * Giá»¯ láº¡i field role Ä‘á»ƒ code cÅ© váº«n cháº¡y. Vá»›i tÃ i khoáº£n cÃ³ nhiá»u role,
     * role sáº½ lÃ  role chÃ­nh Ä‘á»ƒ Ä‘iá»u hÆ°á»›ng nhanh trÃªn client.
     */
    private Role role;
    private List<Role> roles = new ArrayList<>();
    private boolean active;

    public UserDTO() {
    }

    public UserDTO(String id, String username, String email, Role role, boolean active) {
        this(id, username, email, role,
                role == null ? List.of(Role.BIDDER) : List.of(role),
                active);
    }

    public UserDTO(String id, String username, String email, Role role, List<Role> roles, boolean active) {
        this.id = id;
        this.username = username;
        this.email = email;
        this.roles = normalizeRoles(roles, role);
        this.role = role == null ? pickPrimaryRole(this.roles) : role;
        this.active = active;
    }

    private List<Role> normalizeRoles(List<Role> input, Role fallback) {
        Set<Role> normalized = EnumSet.noneOf(Role.class);

        if (input != null) {
            for (Role role : input) {
                if (role != null) {
                    normalized.add(role);
                }
            }
        }

        if (fallback != null) {
            normalized.add(fallback);
        }

        if (normalized.isEmpty()) {
            normalized.add(Role.BIDDER);
        }

        // Náº¿u cÃ³ SELLER thÃ¬ pháº£i cÃ³ BIDDER
        if (normalized.contains(Role.SELLER)) {
            normalized.add(Role.BIDDER);
        }

        return new ArrayList<>(normalized);
    }

    private Role pickPrimaryRole(List<Role> roles) {
        if (roles == null || roles.isEmpty()) {
            return Role.BIDDER;
        }

        if (roles.contains(Role.ADMIN)) {
            return Role.ADMIN;
        }

        if (roles.contains(Role.SELLER)) {
            return Role.SELLER;
        }

        return Role.BIDDER;
    }

    public boolean hasRole(Role role) {
        return roles != null && roles.contains(role);
    }

    public boolean isAdmin() {
        return hasRole(Role.ADMIN);
    }

    public boolean isSeller() {
        return hasRole(Role.SELLER);
    }

    public boolean isBidder() {
        return hasRole(Role.BIDDER);
    }

    public void addRole(Role role) {
        if (role != null && !this.roles.contains(role)) {
            this.roles.add(role);
            this.roles = normalizeRoles(this.roles, this.role);
            this.role = pickPrimaryRole(this.roles);
        }
    }

    public String getDisplayRoles() {
        if (roles == null || roles.isEmpty()) {
            return "No roles";
        }
        return roles.stream()
                .map(Role::name)
                .reduce((a, b) -> a + ", " + b)
                .orElse("");
    }

    public String getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }

    public Role getRole() {
        return role;
    }

    public List<Role> getRoles() {
        return roles;
    }

    public boolean isActive() {
        return active;
    }

    public void setId(String id) {
        this.id = id;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public void setRole(Role role) {
        this.role = role == null ? pickPrimaryRole(this.roles) : role;
        if (this.roles == null || this.roles.isEmpty()) {
            this.roles = normalizeRoles(null, this.role);
        } else if (role != null && !this.roles.contains(role)) {
            this.roles.add(role);
        }
    }

    public void setRoles(List<Role> roles) {
        this.roles = normalizeRoles(roles, this.role);
        this.role = pickPrimaryRole(this.roles);
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
