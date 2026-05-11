package model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSetter;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.util.ArrayList;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class UserModel {

    private final StringProperty id = new SimpleStringProperty();
    private final StringProperty username = new SimpleStringProperty();
    private final StringProperty email = new SimpleStringProperty();
    private final StringProperty role = new SimpleStringProperty("BIDDER");
    private final List<String> roles = new ArrayList<>();

    public UserModel() {
        roles.add("BIDDER");
    }

    public UserModel(String id, String username, String email, String role) {
        setId(id);
        setUsername(username);
        setEmail(email);
        setRole(role);
    }

    public String getId() {
        return id.get();
    }

    public void setId(String value) {
        id.set(value);
    }

    public StringProperty idProperty() {
        return id;
    }

    public String getUsername() {
        return username.get();
    }

    public void setUsername(String value) {
        username.set(value);
    }

    public StringProperty usernameProperty() {
        return username;
    }

    public String getEmail() {
        return email.get();
    }

    public void setEmail(String value) {
        email.set(value);
    }

    public StringProperty emailProperty() {
        return email;
    }

    public String getRole() {
        return role.get();
    }

    @JsonSetter("role")
    public void setRole(String value) {
        String normalized = normalizeRole(value == null || value.isBlank() ? "BIDDER" : value);
        role.set(normalized);
        addRole(normalized);
        if ("SELLER".equals(normalized)) {
            addRole("BIDDER");
        }
    }

    public StringProperty roleProperty() {
        return role;
    }

    public List<String> getRoles() {
        return new ArrayList<>(roles);
    }

    @JsonSetter("roles")
    public void setRoles(List<?> values) {
        roles.clear();

        if (values != null) {
            for (Object value : values) {
                if (value != null) {
                    addRole(String.valueOf(value));
                }
            }
        }

        if (roles.isEmpty()) {
            addRole(getRole() == null || getRole().isBlank() ? "BIDDER" : getRole());
        }

        if (hasRole("SELLER")) {
            addRole("BIDDER");
        }

        role.set(pickPrimaryRole());
    }

    public boolean hasRole(String roleName) {
        if (roleName == null) {
            return false;
        }
        return roles.contains(normalizeRole(roleName));
    }

    public boolean isAdmin() {
        return hasRole("ADMIN");
    }

    public boolean isSeller() {
        return hasRole("SELLER");
    }

    public boolean isBidder() {
        return hasRole("BIDDER");
    }

    public void addRole(String roleName) {
        String normalized = normalizeRole(roleName);
        if (!normalized.isBlank() && !roles.contains(normalized)) {
            roles.add(normalized);
        }
        role.set(pickPrimaryRole());
    }

    public String getDisplayRoles() {
        return String.join(", ", roles);
    }

    private String normalizeRole(String value) {
        return value == null ? "" : value.trim().toUpperCase();
    }

    private String pickPrimaryRole() {
        if (roles.contains("ADMIN")) {
            return "ADMIN";
        }
        if (roles.contains("SELLER")) {
            return "SELLER";
        }
        return "BIDDER";
    }
}
