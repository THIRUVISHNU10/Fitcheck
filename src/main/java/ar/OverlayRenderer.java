package ar;

import model.Clothing;
import model.PoseLandmarks;
import org.opencv.core.Mat;
import util.ImageValidationException;

/**
 * Contract for AR clothing fitting and rendering over a detected human pose.
 */
public interface OverlayRenderer {

    enum ViewSide {
        AUTO,
        FRONT,
        BACK
    }

    /**
     * Configuration parameters for interactive 2D/3D AR garment fitting.
     */
    class FitAdjustments {
        private final double scaleFactor;
        private final double offsetXRatio;
        private final double offsetYRatio;
        private final double rotationOffsetDeg;
        private final double opacity;
        private final boolean showLandmarks;
        private final boolean mode3D;
        private final double depthIntensity;
        private final ViewSide viewSide;

        public FitAdjustments(double scaleFactor, double offsetXRatio, double offsetYRatio,
                              double rotationOffsetDeg, double opacity, boolean showLandmarks) {
            this(scaleFactor, offsetXRatio, offsetYRatio, rotationOffsetDeg, opacity, showLandmarks, true, 1.0, ViewSide.AUTO);
        }

        public FitAdjustments(double scaleFactor, double offsetXRatio, double offsetYRatio,
                              double rotationOffsetDeg, double opacity, boolean showLandmarks,
                              boolean mode3D, double depthIntensity) {
            this(scaleFactor, offsetXRatio, offsetYRatio, rotationOffsetDeg, opacity, showLandmarks, mode3D, depthIntensity, ViewSide.AUTO);
        }

        public FitAdjustments(double scaleFactor, double offsetXRatio, double offsetYRatio,
                              double rotationOffsetDeg, double opacity, boolean showLandmarks,
                              boolean mode3D, double depthIntensity, ViewSide viewSide) {
            this.scaleFactor = scaleFactor;
            this.offsetXRatio = offsetXRatio;
            this.offsetYRatio = offsetYRatio;
            this.rotationOffsetDeg = rotationOffsetDeg;
            this.opacity = opacity;
            this.showLandmarks = showLandmarks;
            this.mode3D = mode3D;
            this.depthIntensity = depthIntensity;
            this.viewSide = viewSide != null ? viewSide : ViewSide.AUTO;
        }

        public static FitAdjustments defaults(boolean showLandmarks) {
            return new FitAdjustments(1.0, 0.0, 0.0, 0.0, 1.0, showLandmarks, true, 1.0, ViewSide.AUTO);
        }

        public static FitAdjustments defaults2D(boolean showLandmarks) {
            return new FitAdjustments(1.0, 0.0, 0.0, 0.0, 1.0, showLandmarks, false, 0.0, ViewSide.AUTO);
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

        public boolean isMode3D() {
            return mode3D;
        }

        public double getDepthIntensity() {
            return depthIntensity;
        }

        public ViewSide getViewSide() {
            return viewSide;
        }
    }

    Mat renderOverlay(Mat personBgr, PoseLandmarks landmarks, Clothing garment, FitAdjustments adjustments)
            throws ImageValidationException;
}
