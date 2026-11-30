package model;

/**
 * Encapsulates detected body landmarks and derived anthropometric dimensions from AI pose estimation.
 */
public class PoseLandmarks {

    /**
     * Represents a 2D image-space keypoint with model confidence in [0.0, 1.0].
     */
    public static class LandmarkPoint {
        private final double x;
        private final double y;
        private final double confidence;

        public LandmarkPoint(double x, double y, double confidence) {
            this.x = x;
            this.y = y;
            this.confidence = confidence;
        }

        public double getX() {
            return x;
        }

        public double getY() {
            return y;
        }

        public double getConfidence() {
            return confidence;
        }

        public LandmarkPoint scale(double sx, double sy) {
            return new LandmarkPoint(x * sx, y * sy, confidence);
        }

        public double distanceTo(LandmarkPoint other) {
            double dx = this.x - other.x;
            double dy = this.y - other.y;
            return Math.hypot(dx, dy);
        }

        @Override
        public String toString() {
            return String.format("(%.1f, %.1f | %.0f%%)", x, y, confidence * 100.0);
        }
    }

    private final LandmarkPoint nose;
    private final LandmarkPoint leftShoulder;
    private final LandmarkPoint rightShoulder;
    private final LandmarkPoint leftHip;
    private final LandmarkPoint rightHip;
    private final LandmarkPoint neckPosition;
    private final int imageWidth;
    private final int imageHeight;
    private final double shoulderWidthPx;
    private final double torsoHeightPx;
    private final double hipWidthPx;
    private final double shoulderAngleDeg;
    private final double overallConfidence;
    private final boolean hipsEstimated;
    private final String detectionMethod;
    private final String estimatedBodyBuild;
    private final String recommendedSize;

    public PoseLandmarks(
            LandmarkPoint nose,
            LandmarkPoint leftShoulder,
            LandmarkPoint rightShoulder,
            LandmarkPoint leftHip,
            LandmarkPoint rightHip,
            LandmarkPoint neckPosition,
            int imageWidth,
            int imageHeight,
            boolean hipsEstimated,
            String detectionMethod) {
        this.nose = nose;
        this.leftShoulder = leftShoulder;
        this.rightShoulder = rightShoulder;
        this.leftHip = leftHip;
        this.rightHip = rightHip;
        this.neckPosition = neckPosition;
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
        this.hipsEstimated = hipsEstimated;
        this.detectionMethod = detectionMethod;

        this.shoulderWidthPx = Math.max(20.0, leftShoulder.distanceTo(rightShoulder));
        this.hipWidthPx = Math.max(18.0, leftHip.distanceTo(rightHip));

        LandmarkPoint shoulderMid = getShoulderMidpoint();
        LandmarkPoint hipMid = getHipMidpoint();
        this.torsoHeightPx = Math.max(30.0, shoulderMid.distanceTo(hipMid));

        // Order shoulders left-to-right in image X coordinates so tilt angle stays bounded in [-45, +45].
        LandmarkPoint imgLeft = rightShoulder.getX() <= leftShoulder.getX() ? rightShoulder : leftShoulder;
        LandmarkPoint imgRight = rightShoulder.getX() <= leftShoulder.getX() ? leftShoulder : rightShoulder;
        double rawAngle = Math.toDegrees(Math.atan2(imgRight.getY() - imgLeft.getY(), imgRight.getX() - imgLeft.getX()));
        this.shoulderAngleDeg = Math.max(-35.0, Math.min(35.0, rawAngle));

        this.overallConfidence = (leftShoulder.getConfidence() + rightShoulder.getConfidence()
                + leftHip.getConfidence() + rightHip.getConfidence() + neckPosition.getConfidence()) / 5.0;

        double ratio = this.shoulderWidthPx / Math.max(1.0, this.torsoHeightPx);
        if (ratio >= 0.80) {
            this.estimatedBodyBuild = "Broad / Athletic";
        } else if (ratio >= 0.66) {
            this.estimatedBodyBuild = "Balanced / Regular";
        } else {
            this.estimatedBodyBuild = "Slim / Tailored";
        }

        double relativeShoulder = this.shoulderWidthPx / Math.max(1.0, this.imageWidth);
        if (relativeShoulder < 0.23) {
            this.recommendedSize = "S";
        } else if (relativeShoulder < 0.31) {
            this.recommendedSize = "M";
        } else if (relativeShoulder < 0.39) {
            this.recommendedSize = "L";
        } else {
            this.recommendedSize = "XL";
        }
    }

    public LandmarkPoint getNose() {
        return nose;
    }

    public LandmarkPoint getLeftShoulder() {
        return leftShoulder;
    }

    public LandmarkPoint getRightShoulder() {
        return rightShoulder;
    }

    public LandmarkPoint getLeftHip() {
        return leftHip;
    }

    public LandmarkPoint getRightHip() {
        return rightHip;
    }

    public LandmarkPoint getNeckPosition() {
        return neckPosition;
    }

    public LandmarkPoint getShoulderMidpoint() {
        return new LandmarkPoint(
                (leftShoulder.getX() + rightShoulder.getX()) / 2.0,
                (leftShoulder.getY() + rightShoulder.getY()) / 2.0,
                (leftShoulder.getConfidence() + rightShoulder.getConfidence()) / 2.0
        );
    }

    public LandmarkPoint getHipMidpoint() {
        return new LandmarkPoint(
                (leftHip.getX() + rightHip.getX()) / 2.0,
                (leftHip.getY() + rightHip.getY()) / 2.0,
                (leftHip.getConfidence() + rightHip.getConfidence()) / 2.0
        );
    }

    public int getImageWidth() {
        return imageWidth;
    }

    public int getImageHeight() {
        return imageHeight;
    }

    public double getShoulderWidthPx() {
        return shoulderWidthPx;
    }

    public double getTorsoHeightPx() {
        return torsoHeightPx;
    }

    public double getHipWidthPx() {
        return hipWidthPx;
    }

    public double getShoulderAngleDeg() {
        return shoulderAngleDeg;
    }

    public double getOverallConfidence() {
        return overallConfidence;
    }

    public boolean isHipsEstimated() {
        return hipsEstimated;
    }

    public String getDetectionMethod() {
        return detectionMethod;
    }

    public String getEstimatedBodyBuild() {
        return estimatedBodyBuild;
    }

    public String getRecommendedSize() {
        return recommendedSize;
    }

    public String formatDimensionsSummary() {
        return String.format(
                "Shoulder Width: %.0f px | Torso Height: %.0f px | Hip Width: %.0f px | Tilt: %.1f° | Build: %s (Size %s)",
                shoulderWidthPx, torsoHeightPx, hipWidthPx, shoulderAngleDeg, estimatedBodyBuild, recommendedSize
        );
    }
}
