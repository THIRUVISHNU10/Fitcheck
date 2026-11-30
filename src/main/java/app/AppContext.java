package app;

import ai.ImageProcessor;
import ai.PoseDetector;
import ar.ClothingOverlay;
import camera.CameraManager;
import database.DatabaseManager;
import model.Clothing;
import model.PoseLandmarks;
import org.opencv.core.Mat;
import service.AuthenticationService;
import service.OutfitRecommendationService;
import service.TryOnExportService;
import service.WardrobeService;
import util.AppConfig;
import util.DatabaseException;

/**
 * Shared application context wiring services, AI/AR engines, camera manager, and active session image state.
 */
public class AppContext implements AutoCloseable {
    private final AppConfig config;
    private final DatabaseManager databaseManager;
    private final ImageProcessor imageProcessor;
    private final PoseDetector poseDetector;
    private final ClothingOverlay clothingOverlay;
    private final CameraManager cameraManager;

    private final AuthenticationService authenticationService;
    private final WardrobeService wardrobeService;
    private final OutfitRecommendationService recommendationService;
    private final TryOnExportService tryOnExportService;

    private Mat activePhotoMat;
    private String activePhotoLabel = "No photo loaded";
    private PoseLandmarks activePoseLandmarks;
    private Clothing activeSelectedTop;

    public AppContext() throws DatabaseException {
        this.config = AppConfig.getInstance();
        this.databaseManager = new DatabaseManager();
        this.databaseManager.initialize();

        this.imageProcessor = new ImageProcessor();
        this.poseDetector = new PoseDetector(imageProcessor, config);
        this.clothingOverlay = new ClothingOverlay(imageProcessor, poseDetector);
        this.cameraManager = new CameraManager();

        this.authenticationService = new AuthenticationService(databaseManager);
        this.wardrobeService = new WardrobeService(databaseManager, imageProcessor);
        this.recommendationService = new OutfitRecommendationService(databaseManager);
        this.tryOnExportService = new TryOnExportService(databaseManager);
    }

    public AppConfig getConfig() {
        return config;
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    public ImageProcessor getImageProcessor() {
        return imageProcessor;
    }

    public PoseDetector getPoseDetector() {
        return poseDetector;
    }

    public ClothingOverlay getClothingOverlay() {
        return clothingOverlay;
    }

    public CameraManager getCameraManager() {
        return cameraManager;
    }

    public AuthenticationService getAuthenticationService() {
        return authenticationService;
    }

    public WardrobeService getWardrobeService() {
        return wardrobeService;
    }

    public OutfitRecommendationService getRecommendationService() {
        return recommendationService;
    }

    public TryOnExportService getTryOnExportService() {
        return tryOnExportService;
    }

    public synchronized Mat getActivePhotoMat() {
        return activePhotoMat;
    }

    public synchronized void setActivePhoto(Mat newPhoto, String label) {
        if (this.activePhotoMat != null && this.activePhotoMat != newPhoto) {
            this.activePhotoMat.release();
        }
        this.activePhotoMat = newPhoto != null ? newPhoto.clone() : null;
        this.activePhotoLabel = label != null ? label : "Uploaded Photo";
        this.activePoseLandmarks = null;
    }

    public synchronized String getActivePhotoLabel() {
        return activePhotoLabel;
    }

    public synchronized PoseLandmarks getActivePoseLandmarks() {
        return activePoseLandmarks;
    }

    public synchronized void setActivePoseLandmarks(PoseLandmarks activePoseLandmarks) {
        this.activePoseLandmarks = activePoseLandmarks;
    }

    public synchronized Clothing getActiveSelectedTop() {
        return activeSelectedTop;
    }

    public synchronized void setActiveSelectedTop(Clothing activeSelectedTop) {
        this.activeSelectedTop = activeSelectedTop;
    }

    @Override
    public void close() {
        cameraManager.close();
        poseDetector.close();
        clothingOverlay.clearCache();
        if (activePhotoMat != null) {
            activePhotoMat.release();
            activePhotoMat = null;
        }
    }
}
