package model;

/**
 * Tailored collared Shirt garment inheriting from Clothing with structured shoulder fit.
 */
public class Shirt extends Clothing {
    private String collarStyle;

    public Shirt() {
        super();
        this.collarStyle = "Button-Down";
    }

    public Shirt(int id, String name, String colorName, String colorHex, String style,
                 String occasion, String imagePath, boolean resourceAsset,
                 double collarRatio, double shoulderSpanRatio, double fitMultiplier,
                 boolean favorite, boolean customAdded, String collarStyle) {
        super(id, name, colorName, colorHex, style, occasion, imagePath, resourceAsset,
                collarRatio, shoulderSpanRatio, fitMultiplier, favorite, customAdded);
        this.collarStyle = collarStyle != null && !collarStyle.isBlank() ? collarStyle : "Button-Down";
    }

    @Override
    public String getTypeCode() {
        return "SHIRT";
    }

    @Override
    public String getCategoryDisplayName() {
        return "Shirt";
    }

    @Override
    public double getDefaultFitMultiplier() {
        return 1.05;
    }

    @Override
    public int getLayerPriority() {
        return 1;
    }

    @Override
    public String getExtraAttribute() {
        return collarStyle;
    }

    public String getCollarStyle() {
        return collarStyle;
    }

    public void setCollarStyle(String collarStyle) {
        this.collarStyle = collarStyle;
    }
}
