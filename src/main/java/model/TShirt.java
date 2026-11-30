package model;

/**
 * Casual knit T-Shirt garment inheriting from Clothing with natural drape fit.
 */
public class TShirt extends Clothing {
    private String necklineType;

    public TShirt() {
        super();
        this.necklineType = "Crew Neck";
    }

    public TShirt(int id, String name, String colorName, String colorHex, String style,
                  String occasion, String imagePath, boolean resourceAsset,
                  double collarRatio, double shoulderSpanRatio, double fitMultiplier,
                  boolean favorite, boolean customAdded, String necklineType) {
        super(id, name, colorName, colorHex, style, occasion, imagePath, resourceAsset,
                collarRatio, shoulderSpanRatio, fitMultiplier, favorite, customAdded);
        this.necklineType = necklineType != null && !necklineType.isBlank() ? necklineType : "Crew Neck";
    }

    @Override
    public String getTypeCode() {
        return "TSHIRT";
    }

    @Override
    public String getCategoryDisplayName() {
        return "T-Shirt";
    }

    @Override
    public double getDefaultFitMultiplier() {
        return 1.00;
    }

    @Override
    public int getLayerPriority() {
        return 1;
    }

    @Override
    public String getExtraAttribute() {
        return necklineType;
    }

    public String getNecklineType() {
        return necklineType;
    }

    public void setNecklineType(String necklineType) {
        this.necklineType = necklineType;
    }
}
