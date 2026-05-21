package repository;

import config.DatabaseConfig;
import enums.Role;
import model.user.Admin;
import model.user.Bidder;
import model.user.Seller;
import model.user.User;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public class UserRepository {

    private Connection conn() throws SQLException {
        return DatabaseConfig.getInstance().getConnection();
    }

    public void save(User user) throws SQLException {
        String sql = """
                INSERT INTO users(
                    id,
                    username,
                    password_hash,
                    email,
                    role,
                    active,
                    balance,
                    locked_balance
                )
                VALUES(?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, user.getId());
            ps.setString(2, user.getUsername());
            ps.setString(3, user.getPasswordHash());
            ps.setString(4, user.getEmail());
            ps.setString(5, user.getRole().name());
            ps.setBoolean(6, user.isActive());

            if (user instanceof Bidder bidder) {
                ps.setDouble(7, bidder.getBalance());
                ps.setDouble(8, bidder.getLockedBalance());
            } else {
                ps.setDouble(7, 0.0);
                ps.setDouble(8, 0.0);
            }

            ps.executeUpdate();
            saveRolesIfSupported(c, user);
        }
    }

    public Optional<User> findById(String id) throws SQLException {
        String sql = "SELECT * FROM users WHERE id = ?";

        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(c, rs));
                }
            }
        }

        return Optional.empty();
    }

    public Optional<User> findByUsername(String username) throws SQLException {
        String sql = "SELECT * FROM users WHERE username = ?";

        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(c, rs));
                }
            }
        }

        return Optional.empty();
    }

    public List<User> findAll() throws SQLException {
        List<User> list = new ArrayList<>();
        String sql = "SELECT * FROM users ORDER BY created_at DESC";

        try (Connection c = conn();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(mapRow(c, rs));
            }
        }

        return list;
    }

    public void update(User user) throws SQLException {
        String sql = """
                UPDATE users
                SET username = ?,
                    email = ?,
                    role = ?,
                    active = ?,
                    balance = ?,
                    locked_balance = ?
                WHERE id = ?
                """;

        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, user.getUsername());
            ps.setString(2, user.getEmail());
            ps.setString(3, user.getRole().name());
            ps.setBoolean(4, user.isActive());

            if (user instanceof Bidder bidder) {
                ps.setDouble(5, bidder.getBalance());
                ps.setDouble(6, bidder.getLockedBalance());
            } else {
                ps.setDouble(5, 0.0);
                ps.setDouble(6, 0.0);
            }

            ps.setString(7, user.getId());

            ps.executeUpdate();
            saveRolesIfSupported(c, user);
        }
    }

    public void updateRoles(String userId, Set<Role> roles) throws SQLException {
        if (roles == null || roles.isEmpty()) {
            roles = EnumSet.of(Role.BIDDER);
        }

        Role primaryRole = pickPrimaryRole(roles);

        String sql = "UPDATE users SET role = ? WHERE id = ?";

        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, primaryRole.name());
            ps.setString(2, userId);
            ps.executeUpdate();

            if (hasUserRolesTable(c)) {
                try (PreparedStatement delete = c.prepareStatement(
                        "DELETE FROM user_roles WHERE user_id = ?"
                )) {
                    delete.setString(1, userId);
                    delete.executeUpdate();
                }

                try (PreparedStatement insert = c.prepareStatement(
                        "INSERT INTO user_roles(user_id, role) VALUES(?, ?)"
                )) {
                    for (Role role : roles) {
                        insert.setString(1, userId);
                        insert.setString(2, role.name());
                        insert.addBatch();
                    }

                    insert.executeBatch();
                }
            }
        }
    }

    public void delete(String id) throws SQLException {
        String sql = "DELETE FROM users WHERE id = ?";

        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.executeUpdate();
        }
    }

    private User mapRow(Connection c, ResultSet rs) throws SQLException {
        String id = rs.getString("id");
        String username = rs.getString("username");
        String passwordHash = rs.getString("password_hash");
        String email = rs.getString("email");
        Role role = Role.valueOf(rs.getString("role"));
        boolean active = rs.getBoolean("active");

        double balance = readDoubleSafely(rs, "balance");
        double lockedBalance = readDoubleSafely(rs, "locked_balance");

        Set<Role> roles = loadRoles(c, id, role);
        Role primaryRole = pickPrimaryRole(roles);

        return switch (primaryRole) {
            case ADMIN -> new Admin(
                    id,
                    username,
                    passwordHash,
                    email,
                    active,
                    roles
            );

            case SELLER -> new Seller(
                    id,
                    username,
                    passwordHash,
                    email,
                    active,
                    username + " Store",
                    roles
            );

            case BIDDER -> new Bidder(
                    id,
                    username,
                    passwordHash,
                    email,
                    active,
                    balance,
                    lockedBalance,
                    roles
            );
        };
    }

    private double readDoubleSafely(ResultSet rs, String columnName) {
        try {
            return rs.getDouble(columnName);
        } catch (Exception ignored) {
            return 0.0;
        }
    }

    private Set<Role> loadRoles(Connection c, String userId, Role fallback) throws SQLException {
        Set<Role> roles = EnumSet.noneOf(Role.class);

        if (fallback != null) {
            roles.add(fallback);
        }

        if (!hasUserRolesTable(c)) {
            if (roles.isEmpty()) {
                roles.add(Role.BIDDER);
            }

            if (roles.contains(Role.SELLER)) {
                roles.add(Role.BIDDER);
            }

            return roles;
        }

        String sql = "SELECT role FROM user_roles WHERE user_id = ?";

        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, userId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    roles.add(Role.valueOf(rs.getString("role")));
                }
            }
        }

        if (roles.isEmpty()) {
            roles.add(Role.BIDDER);
        }

        if (roles.contains(Role.SELLER)) {
            roles.add(Role.BIDDER);
        }

        return roles;
    }

    private void saveRolesIfSupported(Connection c, User user) throws SQLException {
        if (!hasUserRolesTable(c)) {
            return;
        }

        try (PreparedStatement delete = c.prepareStatement(
                "DELETE FROM user_roles WHERE user_id = ?"
        )) {
            delete.setString(1, user.getId());
            delete.executeUpdate();
        }

        try (PreparedStatement insert = c.prepareStatement(
                "INSERT INTO user_roles(user_id, role) VALUES(?, ?)"
        )) {
            for (Role role : user.getRoles()) {
                insert.setString(1, user.getId());
                insert.setString(2, role.name());
                insert.addBatch();
            }

            insert.executeBatch();
        }
    }

    private boolean hasUserRolesTable(Connection c) throws SQLException {
        DatabaseMetaData metaData = c.getMetaData();

        try (ResultSet rs = metaData.getTables(c.getCatalog(), null, "user_roles", null)) {
            if (rs.next()) {
                return true;
            }
        }

        try (ResultSet rs = metaData.getTables(c.getCatalog(), null, "USER_ROLES", null)) {
            return rs.next();
        }
    }

    private Role pickPrimaryRole(Set<Role> roles) {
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
}