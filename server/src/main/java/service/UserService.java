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

/** Logic đăng ký, đăng nhập, kiểm tra role. */public class UserService {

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
            throw new IllegalArgumentException("Username đã tồn tại: " + username);        }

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
                .orElseThrow(() -> new UserNotFoundException("Không tìm thấy user: " + username));
        if (!user.getPasswordHash().equals(hashPassword(password))) {
            throw new IllegalArgumentException("Sai mật khẩu.");        }

        if (!user.isActive()) {
            throw new IllegalArgumentException("Tài khoản đã bị vô hiệu hóa.");
        }

        return toDTO(user);
    }

    public List<UserDTO> getAllUsers() throws SQLException {
        return userRepo.findAll().stream().map(this::toDTO).collect(Collectors.toList());
    }

    public UserDTO getUserById(String id) throws SQLException {
        User user = userRepo.findById(id)
                .orElseThrow(() -> new UserNotFoundException("Không tìm thấy user: " + id));
        return toDTO(user);
    }

    public UserDTO addRole(String userId, Role role) throws SQLException {
        if (role == null) {
            throw new IllegalArgumentException("Role không hợp lệ.");        }
        if (role == Role.ADMIN) {
            throw new SecurityException("Không được tự cấp quyền ADMIN.");        }

        User user = userRepo.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("Không tìm thấy user: " + userId));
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
                .orElseThrow(() -> new UserNotFoundException("Không tìm thấy user: " + id));
        user.setActive(false);
        userRepo.update(user);
    }

    private void validateRegisterInput(String username, String password, String email) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username không được để trống.");
        }
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Password không được để trống.");
        }
        if (password.length() < 6) {
            throw new IllegalArgumentException("Password phải có ít nhất 6 ký tự.");
        }
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email không được để trống.");
        }
    }

    // Kiểm tra tài khoản có quyền Admin không
    public void validateAdmin(String adminId) throws SQLException {
        if (adminId == null || adminId.isBlank()) {
            throw new SecurityException("Thiếu thông tin admin.");
        }

        User admin = userRepo.findById(adminId)
                .orElseThrow(() ->
                        new SecurityException("Tài khoản admin không tồn tại.")
                );

        if (!admin.isActive()) {
            throw new SecurityException("Tài khoản admin đã bị khóa.");
        }

        if (admin.getRole() != Role.ADMIN) {
            throw new SecurityException("Bạn không có quyền admin.");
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
                    throw new SecurityException("Không được đăng ký tài khoản ADMIN từ form người dùng.");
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
