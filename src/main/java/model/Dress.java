package model;

/**
 * Full-body Ladies Dress / Ethnic garment spanning bodice (shoulders to hips) and skirt flare (knees/ankles).
 */
public class Dress extends Clothing {
    private String silhouette;

    public Dress() {
        super();
        this.silhouette = "A-Line Midi";
        setGender("LADIES");
        setSleeveType("HALF");
        setGarmentLength("MIDI");
    }

    public Dress(int id, String name, String colorName, String colorHex, String style,
                 String occasion, String imagePath, boolean resourceAsset,
                 double collarRatio, double shoulderSpanRatio, double fitMultiplier,
                 boolean favorite, boolean customAdded, String silhouette) {
        super(id, name, colorName, colorHex, style, occasion, imagePath, resourceAsset,
                collarRatio, shoulderSpanRatio, fitMultiplier, favorite, customAdded);
        this.silhouette = silhouette != null && !silhouette.isBlank() ? silhouette : "A-Line Midi";
        setGender("LADIES");
        setSleeveType("HALF");
        setGarmentLength("MIDI");
    }

    @Override
    public String getTypeCode() {
        return "DRESS";
    }

    @Override
    public String getCategoryDisplayName() {
        return "Dresses";
    }

    @Override
    public double getDefaultFitMultiplier() {
        return 1.02;
    }

    @Override
    public int getLayerPriority() {
        return 1;
    }

    @Override
    public String getExtraAttribute() {
        return silhouette;
    }

    public String getSilhouette() {
        return silhouette;
    }

    public void setSilhouette(String silhouette) {
        this.silhouette = silhouette;
    }
}
