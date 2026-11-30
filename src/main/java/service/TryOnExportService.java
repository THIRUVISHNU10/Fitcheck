package service;

import database.DatabaseManager;
import model.Clothing;
import model.PoseLandmarks;
import model.SavedOutfit;
import org.opencv.core.Mat;
import util.AppConfig;
import util.DatabaseException;
import util.ImageFxConverter;
import util.ImageValidationException;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Persists virtual try-on composite PNGs, before/after snapshots, and SQLite records.
 */
public class TryOnExportService {
    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private final DatabaseManager databaseManager;
    private final AppConfig config;

    public TryOnExportService(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
        this.config = AppConfig.getInstance();
    }

    public SavedOutfit saveTryOnResult(int userId, String outfitName, Clothing garment,
                                       PoseLandmarks landmarks, Mat beforeBgr, Mat afterBgr, String notes)
            throws ImageValidationException, DatabaseException {
        if (afterBgr == null || afterBgr.empty()) {
            throw new ImageValidationException("No rendered outfit image is available to export.");
        }
        String timestamp = LocalDateTime.now().format(FILE_TS);
        String safeTag = outfitName == null || outfitName.isBlank()
                ? "tryon"
                : outfitName.trim().replaceAll("[^a-zA-Z0-9_-]+", "_");

        Path exportDir = config.getExportDirectory();
        Path beforePath = exportDir.resolve(safeTag + "_before_" + timestamp + ".png");
        Path afterPath = exportDir.resolve(safeTag + "_after_" + timestamp + ".png");

        if (beforeBgr != null && !beforeBgr.empty()) {
            ImageFxConverter.saveMatAsPng(beforeBgr, beforePath);
        } else {
            ImageFxConverter.saveMatAsPng(afterBgr, beforePath);
        }
        ImageFxConverter.saveMatAsPng(afterBgr, afterPath);

        SavedOutfit record = new SavedOutfit(
                0,
                userId,
                outfitName != null && !outfitName.isBlank() ? outfitName.trim() : garment.getName() + " Look",
                garment != null ? garment.getId() : 0,
                garment != null ? garment.getName() : "Custom Look",
                beforePath.toAbsolutePath().toString(),
                afterPath.toAbsolutePath().toString(),
                landmarks != null ? landmarks.getShoulderWidthPx() : 0.0,
                landmarks != null ? landmarks.getTorsoHeightPx() : 0.0,
                landmarks != null ? landmarks.getRecommendedSize() : "M",
                notes != null ? notes : "",
                LocalDateTime.now().toString()
        );
        return databaseManager.insertSavedOutfit(record);
    }

    public void exportSinglePng(Mat image, Path destination) throws ImageValidationException {
        ImageFxConverter.saveMatAsPng(image, destination);
    }

    public List<SavedOutfit> getSavedOutfits(int userId) throws DatabaseException {
        return databaseManager.getSavedOutfitsForUser(userId);
    }

    public void deleteSavedOutfit(SavedOutfit saved) throws DatabaseException {
        databaseManager.deleteSavedOutfit(saved.getId());
    }
}
