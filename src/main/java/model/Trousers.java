package model;

/**
 * Lower-body Trousers garment used in wardrobe management and AI outfit recommendation pairing.
 */
public class Trousers extends Clothing {
    private String fitCut;

    public Trousers() {
        super();
        this.fitCut = "Slim Tapered";
    }

    public Trousers(int id, String name, String colorName, String colorHex, String style,
                    String occasion, String imagePath, boolean resourceAsset,
                    double collarRatio, double shoulderSpanRatio, double fitMultiplier,
                    boolean favorite, boolean customAdded, String fitCut) {
        super(id, name, colorName, colorHex, style, occasion, imagePath, resourceAsset,
                collarRatio, shoulderSpanRatio, fitMultiplier, favorite, customAdded);
        this.fitCut = fitCut != null && !fitCut.isBlank() ? fitCut : "Slim Tapered";
    }

    @Override
    public String getTypeCode() {
        return "TROUSERS";
    }

    @Override
    public String getCategoryDisplayName() {
        return "Trousers";
    }

    @Override
    public double getDefaultFitMultiplier() {
        return 1.0;
    }

    @Override
    public int getLayerPriority() {
        return 0;
    }

    @Override
    public boolean isUpperBodyGarment() {
        return false;
    }

    @Override
    public String getExtraAttribute() {
        return fitCut;
    }

    public String getFitCut() {
        return fitCut;
    }

    public void setFitCut(String fitCut) {
        this.fitCut = fitCut;
    }
}
