package model;

/**
 * Outerwear Jacket garment inheriting from Clothing with broader shoulder allowance and higher layer priority.
 */
public class Jacket extends Clothing {
    private String jacketCut;

    public Jacket() {
        super();
        this.jacketCut = "Tailored Outerwear";
    }

    public Jacket(int id, String name, String colorName, String colorHex, String style,
                  String occasion, String imagePath, boolean resourceAsset,
                  double collarRatio, double shoulderSpanRatio, double fitMultiplier,
                  boolean favorite, boolean customAdded, String jacketCut) {
        super(id, name, colorName, colorHex, style, occasion, imagePath, resourceAsset,
                collarRatio, shoulderSpanRatio, fitMultiplier, favorite, customAdded);
        this.jacketCut = jacketCut != null && !jacketCut.isBlank() ? jacketCut : "Tailored Outerwear";
    }

    @Override
    public String getTypeCode() {
        return "JACKET";
    }

    @Override
    public String getCategoryDisplayName() {
        return "Jacket";
    }

    @Override
    public double getDefaultFitMultiplier() {
        return 1.13;
    }

    @Override
    public int getLayerPriority() {
        return 2;
    }

    @Override
    public String getExtraAttribute() {
        return jacketCut;
    }

    public String getJacketCut() {
        return jacketCut;
    }

    public void setJacketCut(String jacketCut) {
        this.jacketCut = jacketCut;
    }
}
