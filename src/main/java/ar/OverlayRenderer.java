package ar;

import model.Clothing;
import model.PoseLandmarks;
import org.opencv.core.Mat;
import util.ImageValidationException;

/**
 * Contract for AR clothing fitting and rendering over a detected human pose.
 */
public interface OverlayRenderer {

    /**
     * Configuration parameters for interactive AR garment fitting.
     */
    class FitAdjustments {
        private final double scaleFactor;
        private final double offsetXRatio;
        private final double offsetYRatio;
        private final double rotationOffsetDeg;
        private final double opacity;
        private final boolean showLandmarks;

        public FitAdjustments(double scaleFactor, double offsetXRatio, double offsetYRatio,
                              double rotationOffsetDeg, double opacity, boolean showLandmarks) {
            this.scaleFactor = scaleFactor;
            this.offsetXRatio = offsetXRatio;
            this.offsetYRatio = offsetYRatio;
            this.rotationOffsetDeg = rotationOffsetDeg;
            this.opacity = opacity;
            this.showLandmarks = showLandmarks;
        }

        public static FitAdjustments defaults(boolean showLandmarks) {
            return new FitAdjustments(1.0, 0.0, 0.0, 0.0, 1.0, showLandmarks);
        }

        public double getScaleFactor() {
            return scaleFactor;
        }

        public double getOffsetXRatio() {
            return offsetXRatio;
        }

        public double getOffsetYRatio() {
            return offsetYRatio;
        }

        public double getRotationOffsetDeg() {
            return rotationOffsetDeg;
        }

        public double getOpacity() {
            return opacity;
        }

        public boolean isShowLandmarks() {
            return showLandmarks;
        }
    }

    Mat renderOverlay(Mat personBgr, PoseLandmarks landmarks, Clothing garment, FitAdjustments adjustments)
            throws ImageValidationException;
}
