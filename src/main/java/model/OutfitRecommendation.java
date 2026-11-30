package model;

import java.time.LocalDateTime;

/**
 * AI-generated outfit recommendation pairing upper-body and lower-body garments with explainability.
 */
public class OutfitRecommendation {
    private int id;
    private int userId;
    private Clothing topGarment;
    private Clothing bottomGarment;
    private Clothing optionalOuterwear;
    private String occasion;
    private double compatibilityScore;
    private String colorHarmonyType;
    private String reason;
    private String styleTip;
    private String createdAt;

    public OutfitRecommendation() {
        this.createdAt = LocalDateTime.now().toString();
    }

    public OutfitRecommendation(int id, int userId, Clothing topGarment, Clothing bottomGarment,
                                Clothing optionalOuterwear, String occasion, double compatibilityScore,
                                String colorHarmonyType, String reason, String styleTip, String createdAt) {
        this.id = id;
        this.userId = userId;
        this.topGarment = topGarment;
        this.bottomGarment = bottomGarment;
        this.optionalOuterwear = optionalOuterwear;
        this.occasion = occasion;
        this.compatibilityScore = compatibilityScore;
        this.colorHarmonyType = colorHarmonyType;
        this.reason = reason;
        this.styleTip = styleTip;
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

    public Clothing getTopGarment() {
        return topGarment;
    }

    public void setTopGarment(Clothing topGarment) {
        this.topGarment = topGarment;
    }

    public Clothing getBottomGarment() {
        return bottomGarment;
    }

    public void setBottomGarment(Clothing bottomGarment) {
        this.bottomGarment = bottomGarment;
    }

    public Clothing getOptionalOuterwear() {
        return optionalOuterwear;
    }

    public void setOptionalOuterwear(Clothing optionalOuterwear) {
        this.optionalOuterwear = optionalOuterwear;
    }

    public String getOccasion() {
        return occasion;
    }

    public void setOccasion(String occasion) {
        this.occasion = occasion;
    }

    public double getCompatibilityScore() {
        return compatibilityScore;
    }

    public void setCompatibilityScore(double compatibilityScore) {
        this.compatibilityScore = compatibilityScore;
    }

    public String getColorHarmonyType() {
        return colorHarmonyType;
    }

    public void setColorHarmonyType(String colorHarmonyType) {
        this.colorHarmonyType = colorHarmonyType;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getStyleTip() {
        return styleTip;
    }

    public void setStyleTip(String styleTip) {
        this.styleTip = styleTip;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getFormattedScore() {
        return String.format("%.0f%% Match", compatibilityScore);
    }
}
