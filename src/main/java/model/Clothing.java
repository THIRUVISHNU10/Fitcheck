package model;

/**
 * Abstract base garment entity demonstrating OOP abstraction, encapsulation, and polymorphism.
 */
public abstract class Clothing implements RenderableGarment {
    private int id;
    private String name;
    private String colorName;
    private String colorHex;
    private String style;
    private String occasion;
    private String imagePath;
    private boolean resourceAsset;
    private double collarRatio;
    private double shoulderSpanRatio;
    private double fitMultiplier;
    private boolean favorite;
    private boolean customAdded;
    private Integer ownerUserId;
    private String gender;
    private String sleeveType;
    private String garmentLength;

    protected Clothing() {
        this.collarRatio = 0.11;
        this.shoulderSpanRatio = 0.54;
        this.fitMultiplier = 1.0;
        this.resourceAsset = true;
        this.gender = "MEN";
        this.sleeveType = "FULL";
        this.garmentLength = "STANDARD";
    }

    protected Clothing(int id, String name, String colorName, String colorHex, String style,
                       String occasion, String imagePath, boolean resourceAsset,
                       double collarRatio, double shoulderSpanRatio, double fitMultiplier,
                       boolean favorite, boolean customAdded) {
        this.id = id;
        this.name = name;
        this.colorName = colorName;
        this.colorHex = colorHex;
        this.style = style;
        this.occasion = occasion;
        this.imagePath = imagePath;
        this.resourceAsset = resourceAsset;
        this.collarRatio = collarRatio;
        this.shoulderSpanRatio = shoulderSpanRatio;
        this.fitMultiplier = fitMultiplier;
        this.favorite = favorite;
        this.customAdded = customAdded;
    }

    public abstract String getTypeCode();

    @Override
    public abstract String getCategoryDisplayName();

    public abstract double getDefaultFitMultiplier();

    public abstract int getLayerPriority();

    public abstract String getExtraAttribute();

    @Override
    public double getEffectiveFitMultiplier() {
        return (fitMultiplier > 0 ? fitMultiplier : 1.0) * getDefaultFitMultiplier();
    }

    @Override
    public boolean isUpperBodyGarment() {
        return true;
    }

    @Override
    public String describeGarment() {
        return String.format("%s [%s] • %s • %s", name, getCategoryDisplayName(), colorName, occasion);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    @Override
    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getColorName() {
        return colorName;
    }

    public void setColorName(String colorName) {
        this.colorName = colorName;
    }

    public String getColorHex() {
        return colorHex;
    }

    public void setColorHex(String colorHex) {
        this.colorHex = colorHex;
    }

    public String getStyle() {
        return style;
    }

    public void setStyle(String style) {
        this.style = style;
    }

    @Override
    public String getOccasion() {
        return occasion;
    }

    public void setOccasion(String occasion) {
        this.occasion = occasion;
    }

    public String getImagePath() {
        return imagePath;
    }

    public String getBackImagePath() {
        if (imagePath == null || !imagePath.endsWith(".png")) {
            return imagePath;
        }
        return imagePath.substring(0, imagePath.length() - 4) + "_back.png";
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
    }

    public boolean isResourceAsset() {
        return resourceAsset;
    }

    public void setResourceAsset(boolean resourceAsset) {
        this.resourceAsset = resourceAsset;
    }

    @Override
    public double getCollarRatio() {
        return collarRatio;
    }

    public void setCollarRatio(double collarRatio) {
        this.collarRatio = collarRatio;
    }

    @Override
    public double getShoulderSpanRatio() {
        return shoulderSpanRatio;
    }

    public void setShoulderSpanRatio(double shoulderSpanRatio) {
        this.shoulderSpanRatio = shoulderSpanRatio;
    }

    public double getFitMultiplier() {
        return fitMultiplier;
    }

    public void setFitMultiplier(double fitMultiplier) {
        this.fitMultiplier = fitMultiplier;
    }

    public boolean isFavorite() {
        return favorite;
    }

    public void setFavorite(boolean favorite) {
        this.favorite = favorite;
    }

    public boolean isCustomAdded() {
        return customAdded;
    }

    public void setCustomAdded(boolean customAdded) {
        this.customAdded = customAdded;
    }

    public Integer getOwnerUserId() {
        return ownerUserId;
    }

    public void setOwnerUserId(Integer ownerUserId) {
        this.ownerUserId = ownerUserId;
    }

    public String getGender() {
        return gender != null && !gender.isBlank() ? gender : "MEN";
    }

    public void setGender(String gender) {
        this.gender = gender != null && !gender.isBlank() ? gender.toUpperCase() : "MEN";
    }

    public String getSleeveType() {
        if (sleeveType != null && !sleeveType.isBlank()) {
            return sleeveType;
        }
        String code = getTypeCode();
        if ("TSHIRT".equals(code)) {
            return "HALF";
        }
        if ("TROUSERS".equals(code)) {
            return "NONE";
        }
        return "FULL";
    }

    public void setSleeveType(String sleeveType) {
        this.sleeveType = sleeveType != null && !sleeveType.isBlank() ? sleeveType.toUpperCase() : "FULL";
    }

    public String getGarmentLength() {
        return garmentLength != null && !garmentLength.isBlank() ? garmentLength : "STANDARD";
    }

    public void setGarmentLength(String garmentLength) {
        this.garmentLength = garmentLength != null && !garmentLength.isBlank() ? garmentLength.toUpperCase() : "STANDARD";
    }

    @Override
    public String toString() {
        return name + " (" + getCategoryDisplayName() + ")";
    }
}
