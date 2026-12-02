import ai.ImageProcessor;
import ai.PoseDetector;
import ar.ClothingOverlay;
import ar.OverlayRenderer.FitAdjustments;
import database.DatabaseManager;
import model.Clothing;
import model.OutfitRecommendation;
import model.PoseLandmarks;
import model.SavedOutfit;
import model.Shirt;
import model.TShirt;
import model.Jacket;
import model.User;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opencv.core.Mat;
import service.AuthenticationService;
import service.OutfitRecommendationService;
import service.TryOnExportService;
import service.WardrobeService;
import util.AssetGenerator;
import util.AuthenticationException;
import util.ImageFxConverter;
import util.ImageValidationException;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import app.AppContext;
import controller.AuthController;
import controller.MainDashboardController;
import javafx.application.Platform;
import javafx.scene.Scene;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end JUnit 5 verification covering OOP models, SQLite persistence, authentication,
 * OpenCV image validation, pose estimation, AR clothing overlay, recommendations, and PNG export.
 */
class FitMirrorIntegrationTest {

    @BeforeAll
    static void setupAssetsAndOpenCv() throws Exception {
        ImageProcessor.ensureOpenCvLoaded();
        AssetGenerator.generateAllAssets(Path.of("src/main/resources"));
    }

    @Test
    void testAuthAndDatabaseTables(@TempDir Path tempDir) throws Exception {
        Path dbFile = tempDir.resolve("test_fitmirror.db");
        DatabaseManager db = new DatabaseManager(dbFile.toString());
        db.initialize();

        AuthenticationService auth = new AuthenticationService(db);
        // Seeded demo login should work
        User demo = auth.login("demo", "Demo@123");
        assertEquals("demo", demo.getUsername());
        auth.logout();
        assertFalse(auth.isLoggedIn());

        // Invalid login should throw AuthenticationException
        assertThrows(AuthenticationException.class, () -> auth.login("demo", "wrongpass"));

        // Register new user and verify credentials
        User created = auth.register("priya_ar", "Priya Nair", "priya@example.com", "Secret123!", "Formal", "Plum");
        assertTrue(created.getId() > 0);
        assertTrue(auth.isLoggedIn());

        // Polymorphic catalog items should exist
        List<Clothing> catalog = db.getAllClothing(created.getId());
        assertTrue(catalog.size() >= 14);
        assertTrue(catalog.stream().anyMatch(c -> c instanceof TShirt));
        assertTrue(catalog.stream().anyMatch(c -> c instanceof Shirt));
        assertTrue(catalog.stream().anyMatch(c -> c instanceof Jacket));
    }

    @Test
    void testImageValidationCropResizeAndPoseOverlay(@TempDir Path tempDir) throws Exception {
        ImageProcessor processor = new ImageProcessor();

        // Reject spoofed non-PNG file
        File fakePng = tempDir.resolve("fake.png").toFile();
        Files.writeString(fakePng.toPath(), "not-actually-a-png");
        assertThrows(ImageValidationException.class, () -> processor.loadAndValidateImage(fakePng));

        // Load sample portrait & test crop/resize
        Mat sample = ImageFxConverter.loadMatFromResource("/images/sample_person.png");
        assertFalse(sample.empty());

        Mat cropped = processor.cropImage(sample, 40, 20, 560, 800);
        assertEquals(560, cropped.cols());
        assertEquals(800, cropped.rows());

        Mat resized = processor.resizeImage(cropped, 480, 680);
        assertEquals(480, resized.cols());
        assertEquals(680, resized.rows());

        try (PoseDetector detector = new PoseDetector(processor, util.AppConfig.getInstance())) {
            System.out.println("Pose Engine Status: " + detector.getEngineStatus());
            assertTrue(detector.isOnnxModelLoaded(), "ONNX MoveNet model should load cleanly: " + detector.getEngineStatus());
            PoseLandmarks pose = detector.detectPose(resized);
            System.out.println("Post-Detect Engine Status: " + detector.getEngineStatus());
            System.out.println("Detected Pose [" + pose.getDetectionMethod() + "]: " + pose.formatDimensionsSummary()
                    + " | LSh=" + pose.getLeftShoulder() + " RSh=" + pose.getRightShoulder());
            assertNotNull(pose);
            assertTrue(pose.getShoulderWidthPx() > 40.0);
            assertTrue(pose.getTorsoHeightPx() > 60.0);
            assertNotNull(pose.getNeckPosition());

            ClothingOverlay overlay = new ClothingOverlay(processor, detector);
            TShirt tee = new TShirt(1, "Lavender Tee", "Lavender", "#A78BFA", "Minimalist", "Casual",
                    "/clothing/tshirt_lavender_oversize.png", true, 0.11, 0.54, 1.04, false, false, "Crew");
            Mat rendered3D = overlay.renderOverlay(resized, pose, tee, FitAdjustments.defaults(true));
            assertEquals(resized.cols(), rendered3D.cols());
            assertEquals(resized.rows(), rendered3D.rows());

            PoseLandmarks smoothed = PoseLandmarks.smooth(pose, pose, 0.55);
            assertNotNull(smoothed);
            assertTrue(Math.abs(smoothed.getBodyYawDeg()) <= 40.0);

            Path outPng = tempDir.resolve("tryon_result_3d.png");
            ImageFxConverter.saveMatAsPng(rendered3D, outPng);
            assertTrue(Files.exists(outPng));
            assertTrue(Files.size(outPng) > 1000);
            rendered3D.release();

            Shirt oxford = new Shirt(2, "Midnight Navy Oxford Shirt", "Navy", "#1E3A8A", "Smart Casual", "Formal",
                    "/clothing/shirt_navy_oxford.png", true, 0.12, 0.52, 1.02, false, false, "Button-Down Collar");
            Mat renderedShirt3D = overlay.renderOverlay(resized, pose, oxford, FitAdjustments.defaults(false));
            assertFalse(renderedShirt3D.empty());
            renderedShirt3D.release();

            Mat renderedShirt2D = overlay.renderOverlay(resized, pose, oxford, FitAdjustments.defaults2D(false));
            assertFalse(renderedShirt2D.empty());
            renderedShirt2D.release();
        }

        sample.release();
        cropped.release();
        resized.release();
    }

    @Test
    void testRecommendationsAndSavedOutfitsPersistence(@TempDir Path tempDir) throws Exception {
        Path dbFile = tempDir.resolve("rec_test.db");
        DatabaseManager db = new DatabaseManager(dbFile.toString());
        db.initialize();

        ImageProcessor processor = new ImageProcessor();
        WardrobeService wardrobe = new WardrobeService(db, processor);
        OutfitRecommendationService recService = new OutfitRecommendationService(db);
        TryOnExportService exportService = new TryOnExportService(db);

        List<Clothing> catalog = wardrobe.getAllClothing(1);
        List<OutfitRecommendation> formalRecs = recService.recommendOutfits(
                1, catalog, "Formal", "Navy", "Smart Casual", null, 5);
        assertFalse(formalRecs.isEmpty());
        OutfitRecommendation topPick = formalRecs.get(0);
        assertTrue(topPick.getCompatibilityScore() >= 60.0);
        assertFalse(topPick.getReason().isBlank());

        recService.saveRecommendation(topPick);
        assertFalse(recService.getSavedRecommendations(1).isEmpty());

        Mat sample = ImageFxConverter.loadMatFromResource("/images/sample_person.png");
        SavedOutfit saved = exportService.saveTryOnResult(1, "Unit Test Look", topPick.getTopGarment(),
                null, sample, sample, "Verified");
        assertTrue(saved.getId() > 0);
        assertFalse(exportService.getSavedOutfits(1).isEmpty());
        sample.release();
    }

    @Test
    void testBundledResourcesAndPolymorphism() {
        assertNotNull(FitMirrorIntegrationTest.class.getResource("/css/fitmirror.css"));
        assertNotNull(FitMirrorIntegrationTest.class.getResource("/config.properties"));
        assertNotNull(FitMirrorIntegrationTest.class.getResource("/models/movenet_singlepose_lightning.onnx"));
        assertNotNull(FitMirrorIntegrationTest.class.getResource("/images/sample_person.png"));

        Clothing tee = new TShirt(1, "Tee", "Black", "#000000", "Casual", "Casual", "/clothing/tshirt_obsidian_crew.png", true, 0.11, 0.53, 1.0, false, false, "Crew");
        Clothing shirt = new Shirt(2, "Shirt", "Navy", "#1E3A8A", "Formal", "Formal", "/clothing/shirt_navy_oxford.png", true, 0.12, 0.52, 1.0, false, false, "Button-Down");
        Clothing jacket = new Jacket(3, "Jacket", "Charcoal", "#334155", "Executive", "Formal", "/clothing/jacket_charcoal_blazer.png", true, 0.11, 0.54, 1.0, false, false, "Blazer");

        assertTrue(jacket.getEffectiveFitMultiplier() > shirt.getEffectiveFitMultiplier());
        assertTrue(shirt.getEffectiveFitMultiplier() > tee.getEffectiveFitMultiplier());
        assertEquals(2, jacket.getLayerPriority());
        assertEquals(1, shirt.getLayerPriority());
    }

    @Test
    void testJavaFxUiControllersAndNavigation() throws Exception {
        System.setProperty("javafx.cachedir", Path.of("target/jfx-cache").toAbsolutePath().toString());
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> uiError = new AtomicReference<>();

        try {
            Platform.startup(() -> {
            });
        } catch (IllegalStateException alreadyStarted) {
            // Toolkit already initialized in this JVM.
        }
        Platform.setImplicitExit(false);

        Platform.runLater(() -> {
            try (AppContext ctx = new AppContext()) {
                AuthController authController = new AuthController(ctx, () -> {
                });
                Scene authScene = new Scene(authController.getView(), 1100, 720);
                var cssUrl = FitMirrorIntegrationTest.class.getResource("/css/fitmirror.css");
                assertNotNull(cssUrl);
                authScene.getStylesheets().add(cssUrl.toExternalForm());

                ctx.getAuthenticationService().login("demo", "Demo@123");
                MainDashboardController dashboard = new MainDashboardController(ctx, () -> {
                });
                Scene dashScene = new Scene(dashboard.getView(), 1280, 800);
                dashScene.getStylesheets().add(cssUrl.toExternalForm());

                dashboard.navigateTo("UPLOAD");
                dashboard.navigateTo("TRYON");
                dashboard.navigateTo("CAMERA");
                dashboard.navigateTo("COLLECTION");
                dashboard.navigateTo("RECOMMENDATIONS");
                dashboard.navigateTo("WARDROBE");
                dashboard.navigateTo("SAVED");
                dashboard.navigateTo("PROFILE");
                dashboard.navigateTo("DASHBOARD");
            } catch (Throwable t) {
                uiError.set(t);
            } finally {
                latch.countDown();
            }
        });

        assertTrue(latch.await(20, TimeUnit.SECONDS), "JavaFX UI verification timed out");
        if (uiError.get() != null) {
            fail("JavaFX UI error: " + uiError.get().getMessage(), uiError.get());
        }
    }
}
