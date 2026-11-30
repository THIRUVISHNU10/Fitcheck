package model;

/**
 * Abstraction interface defining AR garment positioning and recommendation metadata contracts.
 */
public interface RenderableGarment {
    String getName();

    String getCategoryDisplayName();

    double getCollarRatio();

    double getShoulderSpanRatio();

    double getEffectiveFitMultiplier();

    boolean isUpperBodyGarment();

    String getOccasion();

    String describeGarment();
}
