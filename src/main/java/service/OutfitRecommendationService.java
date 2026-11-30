package service;

import database.DatabaseManager;
import model.Clothing;
import model.OutfitRecommendation;
import model.PoseLandmarks;
import util.DatabaseException;

import java.awt.Color;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Pure Java AI outfit recommendation engine combining HSV color wheel harmony scoring,
 * occasion-silhouette classification, user style affinity, and anthropometric body fit logic.
 */
public class OutfitRecommendationService implements RecommendationEngine {
    private final DatabaseManager databaseManager;

    public OutfitRecommendationService(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    @Override
    public List<OutfitRecommendation> recommendOutfits(int userId, List<Clothing> catalog,
                                                     String targetOccasion, String preferredColor,
                                                     String preferredStyle, PoseLandmarks bodyLandmarks,
                                                     int maxResults) {
        List<Clothing> tops = new ArrayList<>();
        List<Clothing> bottoms = new ArrayList<>();
        List<Clothing> jackets = new ArrayList<>();

        for (Clothing item : catalog) {
            if ("TROUSERS".equals(item.getTypeCode())) {
                bottoms.add(item);
            } else if ("JACKET".equals(item.getTypeCode())) {
                jackets.add(item);
                tops.add(item);
            } else {
                tops.add(item);
            }
        }

        List<OutfitRecommendation> scored = new ArrayList<>();
        String occasion = (targetOccasion == null || targetOccasion.isBlank()) ? "Casual" : targetOccasion.trim();

        for (Clothing top : tops) {
            for (Clothing bottom : bottoms) {
                ScoredPairing pairing = evaluatePairing(top, bottom, jackets, occasion, preferredColor, preferredStyle, bodyLandmarks);
                scored.add(new OutfitRecommendation(
                        0,
                        userId,
                        top,
                        bottom,
                        pairing.suggestedLayer,
                        occasion,
                        pairing.score,
                        pairing.harmonyType,
                        pairing.reason,
                        pairing.styleTip,
                        LocalDateTime.now().toString()
                ));
            }
        }

        scored.sort(Comparator.comparingDouble(OutfitRecommendation::getCompatibilityScore).reversed());
        int limit = Math.max(1, Math.min(maxResults, scored.size()));
        return new ArrayList<>(scored.subList(0, limit));
    }

    public OutfitRecommendation saveRecommendation(OutfitRecommendation recommendation) throws DatabaseException {
        return databaseManager.insertRecommendation(recommendation);
    }

    public List<OutfitRecommendation> getSavedRecommendations(int userId) throws DatabaseException {
        return databaseManager.getRecommendationsForUser(userId);
    }

    private ScoredPairing evaluatePairing(Clothing top, Clothing bottom, List<Clothing> jackets,
                                          String targetOccasion, String preferredColor,
                                          String preferredStyle, PoseLandmarks landmarks) {
        double[] topHsv = hexToHsv(top.getColorHex());
        double[] botHsv = hexToHsv(bottom.getColorHex());

        // 1. Color Harmony Score (0..42)
        ColorEvaluation colorEval = evaluateColorHarmony(top.getColorName(), topHsv, bottom.getColorName(), botHsv);

        // 2. Occasion Fit Score (0..30)
        double occasionScore = computeOccasionScore(top, bottom, targetOccasion);

        // 3. User Preference Alignment (0..18)
        double prefScore = computePreferenceScore(top, bottom, preferredColor, preferredStyle);

        // 4. Anthropometric / Body Proportion Synergy (0..10)
        BodyFitNote bodyNote = computeBodyFitSynergy(top, bottom, landmarks);

        double total = Math.max(52.0, Math.min(99.0, colorEval.score + occasionScore + prefScore + bodyNote.score));

        // Suggest optional jacket when pairing a base Shirt/TShirt in Formal or Evening/Party context.
        Clothing suggestedLayer = null;
        if (!"JACKET".equals(top.getTypeCode())) {
            for (Clothing j : jackets) {
                if (j.getOccasion().equalsIgnoreCase(targetOccasion)) {
                    suggestedLayer = j;
                    break;
                }
            }
        }

        StringBuilder reason = new StringBuilder();
        reason.append(String.format("Pairs %s (%s) with %s (%s) using %s color balance. ",
                top.getName(), top.getColorName(), bottom.getName(), bottom.getColorName(), colorEval.harmonyType.toLowerCase(Locale.ROOT)));
        reason.append(colorEval.explanation).append(" ");
        if (top.getOccasion().equalsIgnoreCase(targetOccasion) || bottom.getOccasion().equalsIgnoreCase(targetOccasion)) {
            reason.append(String.format("Tailored specifically for %s settings with cohesive %s styling. ",
                    targetOccasion, top.getStyle().toLowerCase(Locale.ROOT)));
        }
        if (preferredColor != null && !preferredColor.isBlank() && !"Any".equalsIgnoreCase(preferredColor)
                && (top.getColorName().toLowerCase(Locale.ROOT).contains(preferredColor.toLowerCase(Locale.ROOT))
                || bottom.getColorName().toLowerCase(Locale.ROOT).contains(preferredColor.toLowerCase(Locale.ROOT)))) {
            reason.append("Matches your color preference (" + preferredColor + "). ");
        }
        reason.append(bodyNote.note);

        String tip = buildStyleTip(top, bottom, suggestedLayer, targetOccasion, landmarks);
        return new ScoredPairing(total, colorEval.harmonyType, reason.toString().trim(), tip, suggestedLayer);
    }

    private ColorEvaluation evaluateColorHarmony(String topName, double[] topHsv, String botName, double[] botHsv) {
        boolean topNeutral = isNeutral(topHsv);
        boolean botNeutral = isNeutral(botHsv);

        double valDiff = Math.abs(topHsv[2] - botHsv[2]);
        double hueDiff = Math.abs(topHsv[0] - botHsv[0]);
        if (hueDiff > 180.0) {
            hueDiff = 360.0 - hueDiff;
        }

        if (topNeutral && botNeutral) {
            if (valDiff >= 0.28) {
                return new ColorEvaluation(40.0, "High-Contrast Neutral",
                        "Crisp tonal separation between " + topName + " and " + botName + " creates an effortless modern silhouette.");
            }
            return new ColorEvaluation(34.0, "Monochrome Neutral",
                    "Layered dark/tonal neutrals deliver a sleek, minimalist aesthetic.");
        }

        if (topNeutral || botNeutral) {
            return new ColorEvaluation(41.0, "Balanced Accent + Neutral",
                    "The neutral anchor lets the " + (topNeutral ? botName : topName) + " tone stand out cleanly without visual clutter.");
        }

        if (hueDiff >= 145.0 && hueDiff <= 215.0) {
            return new ColorEvaluation(39.0, "Complementary Contrast",
                    "Opposing hue contrast energizes the outfit while preserving structured visual balance.");
        }

        if (hueDiff <= 45.0 && valDiff >= 0.20) {
            return new ColorEvaluation(37.0, "Analogous Tonal",
                    "Adjacent shades on the color wheel create a refined, cohesive palette.");
        }

        if (hueDiff >= 100.0 && hueDiff < 145.0) {
            return new ColorEvaluation(33.0, "Triadic Statement",
                    "Dynamic triadic contrast suited for expressive smart-casual or evening styling.");
        }

        return new ColorEvaluation(27.0, "Experimental Contrast",
                "Distinct hues create bold contrast; balance with minimalist footwear.");
    }

    private double computeOccasionScore(Clothing top, Clothing bottom, String occasion) {
        double score = 12.0;
        if (top.getOccasion().equalsIgnoreCase(occasion)) {
            score += 10.0;
        } else if ("Formal".equalsIgnoreCase(occasion) && "TSHIRT".equals(top.getTypeCode())) {
            score -= 2.0;
        } else {
            score += 4.0;
        }

        if (bottom.getOccasion().equalsIgnoreCase(occasion)) {
            score += 8.0;
        } else {
            score += 3.0;
        }

        if ("Formal".equalsIgnoreCase(occasion) && ("SHIRT".equals(top.getTypeCode()) || "JACKET".equals(top.getTypeCode()))) {
            score += 2.0;
        }
        return Math.max(8.0, Math.min(30.0, score));
    }

    private double computePreferenceScore(Clothing top, Clothing bottom, String prefColor, String prefStyle) {
        double score = 8.0;
        if (prefColor != null && !prefColor.isBlank() && !"Any".equalsIgnoreCase(prefColor)) {
            String pc = prefColor.toLowerCase(Locale.ROOT);
            if (top.getColorName().toLowerCase(Locale.ROOT).contains(pc)
                    || bottom.getColorName().toLowerCase(Locale.ROOT).contains(pc)) {
                score += 6.0;
            }
        } else {
            score += 3.0;
        }

        if (prefStyle != null && !prefStyle.isBlank() && !"Any".equalsIgnoreCase(prefStyle)) {
            String ps = prefStyle.toLowerCase(Locale.ROOT);
            if (top.getStyle().toLowerCase(Locale.ROOT).contains(ps)
                    || bottom.getStyle().toLowerCase(Locale.ROOT).contains(ps)) {
                score += 4.0;
            }
        } else {
            score += 2.0;
        }
        return Math.min(18.0, score);
    }

    private BodyFitNote computeBodyFitSynergy(Clothing top, Clothing bottom, PoseLandmarks landmarks) {
        if (landmarks == null) {
            return new BodyFitNote(7.5, "Proportionally balanced upper-to-lower garment cut.");
        }
        String build = landmarks.getEstimatedBodyBuild();
        String size = landmarks.getRecommendedSize();
        if (build.contains("Broad")) {
            double bonus = ("TSHIRT".equals(top.getTypeCode()) || "SHIRT".equals(top.getTypeCode())) ? 9.5 : 8.5;
            return new BodyFitNote(bonus, String.format("Recommended Size %s complements your %s shoulder frame cleanly.", size, build));
        }
        if (build.contains("Slim")) {
            double bonus = ("JACKET".equals(top.getTypeCode()) || "SHIRT".equals(top.getTypeCode())) ? 9.5 : 8.5;
            return new BodyFitNote(bonus, String.format("Recommended Size %s adds clean upper-body structure for your %s build.", size, build));
        }
        return new BodyFitNote(9.0, String.format("Recommended Size %s aligns naturally with your detected %s torso ratio.", size, build));
    }

    private String buildStyleTip(Clothing top, Clothing bottom, Clothing layer,
                                 String occasion, PoseLandmarks landmarks) {
        StringBuilder sb = new StringBuilder();
        if ("Formal".equalsIgnoreCase(occasion)) {
            sb.append("Tuck the ").append(top.getCategoryDisplayName().toLowerCase(Locale.ROOT))
              .append(" cleanly and pair with dark leather loafers or Derby shoes.");
        } else if ("Party".equalsIgnoreCase(occasion)) {
            sb.append("Elevate the look with minimalist metallic accessories and crisp Chelsea boots or clean sneakers.");
        } else {
            sb.append("Finish with clean white low-top sneakers and a subtle everyday watch.");
        }
        if (layer != null) {
            sb.append(" Optional layer: ").append(layer.getName()).append(".");
        }
        if (landmarks != null) {
            sb.append(" Detected AR Fit: Size ").append(landmarks.getRecommendedSize()).append(".");
        }
        return sb.toString();
    }

    private boolean isNeutral(double[] hsv) {
        // Low saturation OR very dark (navy/black/charcoal) OR near-white counts as wardrobe neutral.
        return hsv[1] < 0.24 || hsv[2] < 0.24 || (hsv[0] >= 205 && hsv[0] <= 245 && hsv[2] < 0.58);
    }

    private double[] hexToHsv(String hex) {
        try {
            Color c = Color.decode(hex != null && hex.startsWith("#") ? hex : "#334155");
            float[] hsb = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);
            return new double[]{hsb[0] * 360.0, hsb[1], hsb[2]};
        } catch (Exception e) {
            return new double[]{220.0, 0.2, 0.4};
        }
    }

    private record ColorEvaluation(double score, String harmonyType, String explanation) {
    }

    private record BodyFitNote(double score, String note) {
    }

    private record ScoredPairing(double score, String harmonyType, String reason,
                                 String styleTip, Clothing suggestedLayer) {
    }
}
