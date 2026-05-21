package shared.dto;

import enums.Role;

import java.util.List;

public class UserDTO {

    private String id;
    private String username;
    private String email;
    private Role role;
    private List<Role> roles;
    private boolean active;

    public UserDTO() {
    }

    public UserDTO(String id, String username, String role) {
        this.id = id;
        this.username = username;
        this.role = role == null ? null : Role.valueOf(role);
        this.active = true;
    }

    public UserDTO(String id,
                   String username,
                   String email,
                   Role role,
                   List<Role> roles,
                   boolean active) {
        this.id = id;
        this.username = username;
        this.email = email;
        this.role = role;
        this.roles = roles;
        this.active = active;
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
        this.role = role;
    }

    public void setRoles(List<Role> roles) {
        this.roles = roles;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}