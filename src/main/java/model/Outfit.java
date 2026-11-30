package model;

import java.time.LocalDateTime;

/**
 * Represents a curated multi-garment outfit combination (top, optional outerwear, and trousers).
 */
public class Outfit {
    private int id;
    private int userId;
    private String name;
    private Clothing top;
    private Clothing bottom;
    private Clothing outerwear;
    private String occasion;
    private boolean favorite;
    private String notes;
    private String createdAt;

    public Outfit() {
        this.createdAt = LocalDateTime.now().toString();
    }

    public Outfit(int id, int userId, String name, Clothing top, Clothing bottom,
                  Clothing outerwear, String occasion, boolean favorite, String notes, String createdAt) {
        this.id = id;
        this.userId = userId;
        this.name = name;
        this.top = top;
        this.bottom = bottom;
        this.outerwear = outerwear;
        this.occasion = occasion;
        this.favorite = favorite;
        this.notes = notes;
        this.createdAt = createdAt;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Clothing getTop() {
        return top;
    }

    public void setTop(Clothing top) {
        this.top = top;
    }

    public Clothing getBottom() {
        return bottom;
    }

    public void setBottom(Clothing bottom) {
        this.bottom = bottom;
    }

    public Clothing getOuterwear() {
        return outerwear;
    }

    public void setOuterwear(Clothing outerwear) {
        this.outerwear = outerwear;
    }

    public String getOccasion() {
        return occasion;
    }

    public void setOccasion(String occasion) {
        this.occasion = occasion;
    }

    public boolean isFavorite() {
        return favorite;
    }

    public void setFavorite(boolean favorite) {
        this.favorite = favorite;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        String topName = top != null ? top.getName() : "None";
        String bottomName = bottom != null ? bottom.getName() : "None";
        return name + " (" + topName + " + " + bottomName + ")";
    }
}
