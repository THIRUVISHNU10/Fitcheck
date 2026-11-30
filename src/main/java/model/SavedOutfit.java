package model;

/**
 * Persisted Virtual Try-On snapshot capturing before-and-after images and detected fit metrics.
 */
public class SavedOutfit {
    private int id;
    private int userId;
    private String outfitName;
    private int clothingId;
    private String clothingName;
    private String beforeImagePath;
    private String afterImagePath;
    private double shoulderWidthPx;
    private double torsoHeightPx;
    private String recommendedSize;
    private String notes;
    private String createdAt;

    public SavedOutfit() {
    }

    public SavedOutfit(int id, int userId, String outfitName, int clothingId, String clothingName,
                       String beforeImagePath, String afterImagePath, double shoulderWidthPx,
                       double torsoHeightPx, String recommendedSize, String notes, String createdAt) {
        this.id = id;
        this.userId = userId;
        this.outfitName = outfitName;
        this.clothingId = clothingId;
        this.clothingName = clothingName;
        this.beforeImagePath = beforeImagePath;
        this.afterImagePath = afterImagePath;
        this.shoulderWidthPx = shoulderWidthPx;
        this.torsoHeightPx = torsoHeightPx;
        this.recommendedSize = recommendedSize;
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

    public String getOutfitName() {
        return outfitName;
    }

    public void setOutfitName(String outfitName) {
        this.outfitName = outfitName;
    }

    public int getClothingId() {
        return clothingId;
    }

    public void setClothingId(int clothingId) {
        this.clothingId = clothingId;
    }

    public String getClothingName() {
        return clothingName;
    }

    public void setClothingName(String clothingName) {
        this.clothingName = clothingName;
    }

    public String getBeforeImagePath() {
        return beforeImagePath;
    }

    public void setBeforeImagePath(String beforeImagePath) {
        this.beforeImagePath = beforeImagePath;
    }

    public String getAfterImagePath() {
        return afterImagePath;
    }

    public void setAfterImagePath(String afterImagePath) {
        this.afterImagePath = afterImagePath;
    }

    public double getShoulderWidthPx() {
        return shoulderWidthPx;
    }

    public void setShoulderWidthPx(double shoulderWidthPx) {
        this.shoulderWidthPx = shoulderWidthPx;
    }

    public double getTorsoHeightPx() {
        return torsoHeightPx;
    }

    public void setTorsoHeightPx(double torsoHeightPx) {
        this.torsoHeightPx = torsoHeightPx;
    }

    public String getRecommendedSize() {
        return recommendedSize;
    }

    public void setRecommendedSize(String recommendedSize) {
        this.recommendedSize = recommendedSize;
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
        return outfitName + " [" + clothingName + "]";
    }
}
