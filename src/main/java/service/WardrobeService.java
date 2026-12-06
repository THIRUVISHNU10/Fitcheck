package service;

import ai.ImageProcessor;
import database.DatabaseManager;
import model.Clothing;
import model.Dress;
import model.Jacket;
import model.Outfit;
import model.Shirt;
import model.TShirt;
import model.Trousers;
import org.opencv.core.Mat;
import util.AppConfig;
import util.DatabaseException;
import util.ImageValidationException;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Manages the clothing catalog, virtual wardrobe CRUD, favorites, search, and outfit combinations.
 */
public class WardrobeService {
    private final DatabaseManager databaseManager;
    private final ImageProcessor imageProcessor;
    private final AppConfig config;

    public WardrobeService(DatabaseManager databaseManager, ImageProcessor imageProcessor) {
        this.databaseManager = databaseManager;
        this.imageProcessor = imageProcessor;
        this.config = AppConfig.getInstance();
    }

    public List<Clothing> getAllClothing(int userId) throws DatabaseException {
        return databaseManager.getAllClothing(userId);
    }

    public List<Clothing> getUpperBodyClothing(int userId) throws DatabaseException {
        return getAllClothing(userId).stream()
                .filter(Clothing::isUpperBodyGarment)
                .collect(Collectors.toList());
    }

    public List<Clothing> getTrousers(int userId) throws DatabaseException {
        return getAllClothing(userId).stream()
                .filter(c -> !c.isUpperBodyGarment())
                .collect(Collectors.toList());
    }

    public List<Clothing> filterClothing(int userId, String categoryFilter, String searchQuery)
            throws DatabaseException {
        return filterClothing(userId, "ALL", categoryFilter, searchQuery);
    }

    public List<Clothing> filterClothing(int userId, String genderFilter, String categoryFilter, String searchQuery)
            throws DatabaseException {
        String gen = genderFilter == null ? "ALL" : genderFilter.trim().toUpperCase(Locale.ROOT);
        String cat = categoryFilter == null ? "ALL" : categoryFilter.trim().toUpperCase(Locale.ROOT);
        String query = searchQuery == null ? "" : searchQuery.trim().toLowerCase(Locale.ROOT);

        return getAllClothing(userId).stream()
                .filter(item -> "ALL".equals(gen) || gen.isEmpty() || item.getGender().equalsIgnoreCase(gen))
                .filter(item -> matchesCategory(item, cat))
                .filter(item -> matchesQuery(item, query))
                .collect(Collectors.toList());
    }

    private boolean matchesCategory(Clothing item, String cat) {
        return switch (cat) {
            case "ALL", "" -> true;
            case "FAVORITES" -> item.isFavorite();
            case "SHIRTS", "SHIRT" -> "SHIRT".equals(item.getTypeCode());
            case "T-SHIRTS", "TSHIRTS", "TSHIRT" -> "TSHIRT".equals(item.getTypeCode());
            case "JACKETS", "JACKET" -> "JACKET".equals(item.getTypeCode());
            case "DRESSES", "DRESS" -> "DRESS".equals(item.getTypeCode());
            case "TROUSERS", "PANTS", "BOTTOMS", "BOTTOMS / PANTS" -> "TROUSERS".equals(item.getTypeCode());
            default -> item.getOccasion().equalsIgnoreCase(cat);
        };
    }

    private boolean matchesQuery(Clothing item, String query) {
        if (query.isEmpty()) {
            return true;
        }
        return item.getName().toLowerCase(Locale.ROOT).contains(query)
                || item.getCategoryDisplayName().toLowerCase(Locale.ROOT).contains(query)
                || item.getColorName().toLowerCase(Locale.ROOT).contains(query)
                || item.getStyle().toLowerCase(Locale.ROOT).contains(query)
                || item.getOccasion().toLowerCase(Locale.ROOT).contains(query);
    }

    public Clothing addCustomClothing(int userId, String name, String typeCode, String colorName,
                                      String colorHex, String style, String occasion,
                                      File sourceImageFile, double collarRatio, double shoulderSpanRatio)
            throws ImageValidationException, DatabaseException {
        if (name == null || name.isBlank()) {
            throw new ImageValidationException("Clothing item name is required.");
        }
        // Validate image via OpenCV first.
        Mat validated = imageProcessor.loadAndValidateImage(sourceImageFile);
        validated.release();

        Path wardrobeDir = config.getUploadDirectory().resolve("clothing");
        try {
            Files.createDirectories(wardrobeDir);
            String ext = getFileExtension(sourceImageFile.getName());
            String storedName = "garment_" + UUID.randomUUID().toString().substring(0, 8) + "." + ext;
            Path dest = wardrobeDir.resolve(storedName);
            Files.copy(sourceImageFile.toPath(), dest, StandardCopyOption.REPLACE_EXISTING);

            String normalizedHex = (colorHex != null && colorHex.startsWith("#")) ? colorHex : "#6366F1";
            String cleanColor = (colorName != null && !colorName.isBlank()) ? colorName.trim() : "Custom";
            String cleanStyle = (style != null && !style.isBlank()) ? style.trim() : "Modern";
            String cleanOccasion = (occasion != null && !occasion.isBlank()) ? occasion.trim() : "Casual";

            Clothing item = switch (typeCode.toUpperCase(Locale.ROOT)) {
                case "SHIRT" -> new Shirt(0, name.trim(), cleanColor, normalizedHex, cleanStyle, cleanOccasion,
                        dest.toAbsolutePath().toString(), false, collarRatio, shoulderSpanRatio, 1.0, false, true, "Custom Collar");
                case "JACKET" -> new Jacket(0, name.trim(), cleanColor, normalizedHex, cleanStyle, cleanOccasion,
                        dest.toAbsolutePath().toString(), false, collarRatio, shoulderSpanRatio, 1.0, false, true, "Custom Outerwear");
                case "DRESS" -> new Dress(0, name.trim(), cleanColor, normalizedHex, cleanStyle, cleanOccasion,
                        dest.toAbsolutePath().toString(), false, collarRatio, shoulderSpanRatio, 1.0, false, true, "Custom Dress");
                case "TROUSERS" -> new Trousers(0, name.trim(), cleanColor, normalizedHex, cleanStyle, cleanOccasion,
                        dest.toAbsolutePath().toString(), false, 0.05, 0.80, 1.0, false, true, "Custom Fit");
                default -> new TShirt(0, name.trim(), cleanColor, normalizedHex, cleanStyle, cleanOccasion,
                        dest.toAbsolutePath().toString(), false, collarRatio, shoulderSpanRatio, 1.0, false, true, "Crew Neck");
            };
            item.setOwnerUserId(userId);
            return databaseManager.insertClothing(item);
        } catch (IOException e) {
            throw new ImageValidationException("Failed to copy custom garment file to wardrobe directory.", e);
        }
    }

    public void toggleFavorite(Clothing item) throws DatabaseException {
        boolean next = !item.isFavorite();
        databaseManager.toggleClothingFavorite(item.getId(), next);
        item.setFavorite(next);
    }

    public void removeClothing(Clothing item) throws DatabaseException {
        databaseManager.deleteClothing(item.getId());
    }

    public Outfit saveOutfitCombination(int userId, String outfitName, Clothing top, Clothing bottom,
                                        Clothing outerwear, String occasion, boolean favorite, String notes)
            throws DatabaseException {
        Outfit outfit = new Outfit(0, userId, outfitName, top, bottom, outerwear, occasion, favorite, notes,
                LocalDateTime.now().toString());
        return databaseManager.insertOutfit(outfit);
    }

    public List<Outfit> getSavedCombinations(int userId) throws DatabaseException {
        return databaseManager.getOutfitsForUser(userId);
    }

    public void deleteOutfitCombination(int outfitId) throws DatabaseException {
        databaseManager.deleteOutfit(outfitId);
    }

    private String getFileExtension(String fileName) {
        int idx = fileName.lastIndexOf('.');
        return idx >= 0 ? fileName.substring(idx + 1).toLowerCase(Locale.ROOT) : "png";
    }
}
