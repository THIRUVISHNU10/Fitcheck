package util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Central application configuration loader backed by config.properties.
 */
public final class AppConfig {
    private static final AppConfig INSTANCE = new AppConfig();
    private final Properties properties = new Properties();

    private AppConfig() {
        try (InputStream in = AppConfig.class.getResourceAsStream("/config.properties")) {
            if (in != null) {
                properties.load(in);
            }
        } catch (IOException ignored) {
            // Use safe hardcoded defaults if config resource cannot be read.
        }
    }

    public static AppConfig getInstance() {
        return INSTANCE;
    }

    public String get(String key, String defaultValue) {
        return properties.getProperty(key, defaultValue);
    }

    public int getInt(String key, int defaultValue) {
        String val = properties.getProperty(key);
        if (val == null || val.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public double getDouble(String key, double defaultValue) {
        String val = properties.getProperty(key);
        if (val == null || val.isBlank()) {
            return defaultValue;
        }
        try {
            return Double.parseDouble(val.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public String getAppName() {
        return get("app.name", "FitMirror AR");
    }

    public String getDatabasePath() {
        return get("db.path", "data/fitmirror.db");
    }

    public Path getExportDirectory() {
        return ensureDirectory(Paths.get(get("export.dir", "exports")));
    }

    public Path getUploadDirectory() {
        return ensureDirectory(Paths.get(get("upload.dir", "uploads")));
    }

    public Path getDataDirectory() {
        Path dbPath = Paths.get(getDatabasePath()).toAbsolutePath();
        return ensureDirectory(dbPath.getParent() != null ? dbPath.getParent() : Paths.get("data"));
    }

    public String getPoseModelPath() {
        return get("pose.model.path", "models/movenet_singlepose_lightning.onnx");
    }

    public String getPoseModelResource() {
        return get("pose.model.resource", "/models/movenet_singlepose_lightning.onnx");
    }

    public double getPoseConfidenceThreshold() {
        return getDouble("pose.confidence.threshold", 0.25);
    }

    public int getDefaultCameraIndex() {
        return getInt("camera.default.index", 0);
    }

    public int getCameraTargetFps() {
        return getInt("camera.target.fps", 24);
    }

    public int getCameraPoseIntervalFrames() {
        return getInt("camera.pose.interval.frames", 2);
    }

    private Path ensureDirectory(Path dir) {
        try {
            if (!Files.exists(dir)) {
                Files.createDirectories(dir);
            }
        } catch (IOException ignored) {
            // Caller will handle directory write errors if permissions restrict creation.
        }
        return dir;
    }
}
