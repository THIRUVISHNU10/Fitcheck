package ai;

import model.PoseLandmarks;
import org.opencv.core.Mat;
import util.ModelInferenceException;

/**
 * Abstraction interface for AI body landmark detection engines.
 */
public interface PoseEstimationEngine {
    PoseLandmarks detectPose(Mat bgrImage) throws ModelInferenceException;

    boolean isOnnxModelLoaded();

    String getEngineStatus();
}
