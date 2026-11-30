package service;

import model.Clothing;
import model.OutfitRecommendation;
import model.PoseLandmarks;

import java.util.List;

/**
 * Contract for pure Java AI outfit recommendation algorithms.
 */
public interface RecommendationEngine {
    List<OutfitRecommendation> recommendOutfits(
            int userId,
            List<Clothing> catalog,
            String targetOccasion,
            String preferredColor,
            String preferredStyle,
            PoseLandmarks bodyLandmarks,
            int maxResults
    );
}
