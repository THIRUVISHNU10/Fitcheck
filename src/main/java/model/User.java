package model;

import java.time.LocalDateTime;

/**
 * Encapsulates an authenticated FitMirror AR user account and style profile.
 */
public class User {
    private int id;
    private String username;
    private String fullName;
    private String email;
    private String passwordHash;
    private String preferredStyle;
    private String favoriteColor;
    private String createdAt;

    public User() {
        this.preferredStyle = "Casual";
        this.favoriteColor = "Navy";
        this.createdAt = LocalDateTime.now().toString();
    }

    public User(int id, String username, String fullName, String email, String passwordHash,
                String preferredStyle, String favoriteColor, String createdAt) {
        this.id = id;
        this.username = username;
        this.fullName = fullName;
        this.email = email;
        this.passwordHash = passwordHash;
        this.preferredStyle = preferredStyle != null ? preferredStyle : "Casual";
        this.favoriteColor = favoriteColor != null ? favoriteColor : "Navy";
        this.createdAt = createdAt;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getPreferredStyle() {
        return preferredStyle;
    }

    public void setPreferredStyle(String preferredStyle) {
        this.preferredStyle = preferredStyle;
    }

    public String getFavoriteColor() {
        return favoriteColor;
    }

    public void setFavoriteColor(String favoriteColor) {
        this.favoriteColor = favoriteColor;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return fullName + " (@" + username + ")";
    }
}
