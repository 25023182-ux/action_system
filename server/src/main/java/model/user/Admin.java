package model.user;

import enums.Role;

import java.util.Collection;

/** Quáº£n trá»‹ viÃªn há»‡ thá»‘ng. */
public class Admin extends User {

    public Admin(String username, String passwordHash, String email) {
        super(username, passwordHash, email, Role.ADMIN);
    }

    public Admin(String id, String username, String passwordHash,
                 String email, boolean active) {
        super(id, username, passwordHash, email, Role.ADMIN, active);
    }

    public Admin(String id, String username, String passwordHash,
                 String email, boolean active, Collection<Role> roles) {
        super(id, username, passwordHash, email, roles, active);
        addRole(Role.ADMIN);
    }

    @Override
    public String printInfo() {
        return super.printInfo() + " [ADMIN]";
    }
}

