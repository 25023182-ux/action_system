package service;

import enums.Role;
import exception.UserNotFoundException;
import model.user.Admin;
import model.user.Bidder;
import model.user.Seller;
import model.user.User;
import repository.UserRepository;
import shared.dto.UserDTO;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Logic Ä‘Äƒng kÃ½, Ä‘Äƒng nháº­p, kiá»ƒm tra vai trÃ². */
public class UserService {

    private final UserRepository userRepo;

    public UserService(UserRepository userRepo) {
        this.userRepo = userRepo;
    }

    public UserDTO register(String username, String password, String email, Role role,
                            String extraParam) throws SQLException {
        Set<Role> roles = EnumSet.of(role == null ? Role.BIDDER : role);
        if (roles.contains(Role.SELLER)) {
            roles.add(Role.BIDDER);
        }
        return register(username, password, email, roles, extraParam, false);
    }

    public UserDTO register(String username, String password, String email,
                            Collection<Role> requestedRoles, String extraParam,
                            boolean allowAdmin) throws SQLException {
        validateRegisterInput(username, password, email);

        if (userRepo.findByUsername(username).isPresent()) {
            throw new IllegalArgumentException("Username Ä‘Ã£ tá»“n táº¡i: " + username);
        }

        Set<Role> roles = normalizeRoles(requestedRoles, allowAdmin);
        String hash = hashPassword(password);
        User user;

        if (roles.contains(Role.ADMIN)) {
            user = new Admin(username, hash, email);
        } else if (roles.contains(Role.SELLER)) {
            user = new Seller(username, hash, email,
                    extraParam != null && !extraParam.isBlank() ? extraParam : username + " Store");
        } else {
            user = new Bidder(username, hash, email);
        }

        user.setRoles(roles);
        userRepo.save(user);
        return toDTO(user);
    }

    public UserDTO login(String username, String password) throws SQLException {
        User user = userRepo.findByUsername(username)
                .orElseThrow(() -> new UserNotFoundException("KhÃ´ng tÃ¬m tháº¥y user: " + username));

        if (!user.getPasswordHash().equals(hashPassword(password))) {
            throw new IllegalArgumentException("Sai máº­t kháº©u.");
        }

        if (!user.isActive()) {
            throw new IllegalArgumentException("TÃ i khoáº£n Ä‘Ã£ bá»‹ vÃ´ hiá»‡u hÃ³a.");
        }

        return toDTO(user);
    }

    public List<UserDTO> getAllUsers() throws SQLException {
        return userRepo.findAll().stream().map(this::toDTO).collect(Collectors.toList());
    }

    public UserDTO getUserById(String id) throws SQLException {
        User user = userRepo.findById(id)
                .orElseThrow(() -> new UserNotFoundException("KhÃ´ng tÃ¬m tháº¥y user: " + id));
        return toDTO(user);
    }

    public UserDTO addRole(String userId, Role role) throws SQLException {
        if (role == null) {
            throw new IllegalArgumentException("Role khÃ´ng há»£p lá»‡.");
        }
        if (role == Role.ADMIN) {
            throw new SecurityException("KhÃ´ng Ä‘Æ°á»£c tá»± cáº¥p quyá»n ADMIN.");
        }

        User user = userRepo.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("KhÃ´ng tÃ¬m tháº¥y user: " + userId));

        Set<Role> roles = EnumSet.copyOf(user.getRoles());
        roles.add(role);
        if (role == Role.SELLER) {
            roles.add(Role.BIDDER);
        }

        user.setRoles(roles);
        userRepo.updateRoles(userId, roles);
        return toDTO(user);
    }

    public UserDTO becomeSeller(String userId) throws SQLException {
        return addRole(userId, Role.SELLER);
    }

    public void deactivateUser(String id) throws SQLException {
        User user = userRepo.findById(id)
                .orElseThrow(() -> new UserNotFoundException("KhÃ´ng tÃ¬m tháº¥y user: " + id));
        user.setActive(false);
        userRepo.update(user);
    }

    private void validateRegisterInput(String username, String password, String email) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username khÃ´ng Ä‘Æ°á»£c Ä‘á»ƒ trá»‘ng.");
        }
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Password khÃ´ng Ä‘Æ°á»£c Ä‘á»ƒ trá»‘ng.");
        }
        if (password.length() < 6) {
            throw new IllegalArgumentException("Password pháº£i cÃ³ Ã­t nháº¥t 6 kÃ½ tá»±.");
        }
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email khÃ´ng Ä‘Æ°á»£c Ä‘á»ƒ trá»‘ng.");
        }
    }

    private Set<Role> normalizeRoles(Collection<Role> requestedRoles, boolean allowAdmin) {
        Set<Role> roles = EnumSet.noneOf(Role.class);

        if (requestedRoles != null) {
            for (Role role : requestedRoles) {
                if (role == null) {
                    continue;
                }
                if (role == Role.ADMIN && !allowAdmin) {
                    throw new SecurityException("KhÃ´ng Ä‘Æ°á»£c Ä‘Äƒng kÃ½ tÃ i khoáº£n ADMIN tá»« form ngÆ°á»i dÃ¹ng.");
                }
                roles.add(role);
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

    private String hashPassword(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(password.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }

    private UserDTO toDTO(User user) {
        return new UserDTO(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getRole(),
                new ArrayList<>(user.getRoles()),
                user.isActive()
        );
    }
}
