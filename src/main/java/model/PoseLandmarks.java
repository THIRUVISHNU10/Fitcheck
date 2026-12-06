package model;

/**
 * Encapsulates detected body landmarks, 3D orientation estimates (roll, yaw, pitch),
 * and derived anthropometric dimensions from AI pose estimation.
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

        public static LandmarkPoint lerp(LandmarkPoint prev, LandmarkPoint curr, double alpha) {
            if (prev == null) {
                return curr;
            }
            if (curr == null) {
                return prev;
            }
            double a = Math.max(0.0, Math.min(1.0, alpha));
            return new LandmarkPoint(
                    prev.x * (1.0 - a) + curr.x * a,
                    prev.y * (1.0 - a) + curr.y * a,
                    prev.confidence * (1.0 - a) + curr.confidence * a
            );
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
    private final LandmarkPoint leftElbow;
    private final LandmarkPoint rightElbow;
    private final LandmarkPoint leftWrist;
    private final LandmarkPoint rightWrist;
    private final LandmarkPoint leftEar;
    private final LandmarkPoint rightEar;
    private final LandmarkPoint leftKnee;
    private final LandmarkPoint rightKnee;
    private final LandmarkPoint leftAnkle;
    private final LandmarkPoint rightAnkle;

    private final int imageWidth;
    private final int imageHeight;
    private final double shoulderWidthPx;
    private final double torsoHeightPx;
    private final double hipWidthPx;
    private final double shoulderAngleDeg;
    private final double bodyYawDeg;
    private final double bodyPitchDeg;
    private final boolean backFacing;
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
        this(nose, leftShoulder, rightShoulder, leftHip, rightHip, neckPosition,
                null, null, null, null, null, null,
                imageWidth, imageHeight, hipsEstimated, detectionMethod);
    }

    public PoseLandmarks(
            LandmarkPoint nose,
            LandmarkPoint leftShoulder,
            LandmarkPoint rightShoulder,
            LandmarkPoint leftHip,
            LandmarkPoint rightHip,
            LandmarkPoint neckPosition,
            LandmarkPoint leftElbow,
            LandmarkPoint rightElbow,
            LandmarkPoint leftWrist,
            LandmarkPoint rightWrist,
            LandmarkPoint leftEar,
            LandmarkPoint rightEar,
            int imageWidth,
            int imageHeight,
            boolean hipsEstimated,
            String detectionMethod) {
        this(nose, leftShoulder, rightShoulder, leftHip, rightHip, neckPosition,
                leftElbow, rightElbow, leftWrist, rightWrist, leftEar, rightEar,
                null, null, null, null,
                imageWidth, imageHeight, hipsEstimated, detectionMethod);
    }

    public PoseLandmarks(
            LandmarkPoint nose,
            LandmarkPoint leftShoulder,
            LandmarkPoint rightShoulder,
            LandmarkPoint leftHip,
            LandmarkPoint rightHip,
            LandmarkPoint neckPosition,
            LandmarkPoint leftElbow,
            LandmarkPoint rightElbow,
            LandmarkPoint leftWrist,
            LandmarkPoint rightWrist,
            LandmarkPoint leftEar,
            LandmarkPoint rightEar,
            LandmarkPoint leftKnee,
            LandmarkPoint rightKnee,
            LandmarkPoint leftAnkle,
            LandmarkPoint rightAnkle,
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
        this.leftElbow = leftElbow;
        this.rightElbow = rightElbow;
        this.leftWrist = leftWrist;
        this.rightWrist = rightWrist;
        this.leftEar = leftEar;
        this.rightEar = rightEar;
        this.leftKnee = leftKnee;
        this.rightKnee = rightKnee;
        this.leftAnkle = leftAnkle;
        this.rightAnkle = rightAnkle;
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

        // Estimate 3D body yaw (left/right rotation) from nose/ear asymmetry relative to shoulder midpoint.
        double halfSh = Math.max(12.0, this.shoulderWidthPx * 0.5);
        double noseOffsetNorm = (nose != null && nose.getConfidence() >= 0.20)
                ? (nose.getX() - shoulderMid.getX()) / halfSh
                : 0.0;
        double earBias = 0.0;
        if (leftEar != null && rightEar != null) {
            if (leftEar.getConfidence() >= 0.25 && rightEar.getConfidence() < 0.20) {
                earBias = -0.25;
            } else if (rightEar.getConfidence() >= 0.25 && leftEar.getConfidence() < 0.20) {
                earBias = 0.25;
            }
        }
        double combinedYaw = Math.max(-1.0, Math.min(1.0, noseOffsetNorm * 1.15 + earBias));
        this.bodyYawDeg = combinedYaw * 38.0;

        // Estimate subtle forward/backward lean pitch from shoulder-to-neck vertical compression.
        double neckRatio = Math.abs(shoulderMid.getY() - neckPosition.getY()) / Math.max(20.0, this.shoulderWidthPx);
        double rawPitch = (0.18 - neckRatio) * 75.0;
        this.bodyPitchDeg = Math.max(-18.0, Math.min(18.0, rawPitch));

        // Detect back-facing posture when facial keypoints are occluded while shoulders remain confident.
        double noseConf = nose != null ? nose.getConfidence() : 0.0;
        this.backFacing = noseConf < 0.22 && leftShoulder.getConfidence() >= 0.35 && rightShoulder.getConfidence() >= 0.35;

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

    /**
     * Temporally smooths pose landmarks across consecutive webcam frames to eliminate 3D mesh jitter.
     */
    public static PoseLandmarks smooth(PoseLandmarks prev, PoseLandmarks curr, double alpha) {
        if (prev == null || curr == null || prev.imageWidth != curr.imageWidth || prev.imageHeight != curr.imageHeight) {
            return curr;
        }
        return new PoseLandmarks(
                LandmarkPoint.lerp(prev.nose, curr.nose, alpha),
                LandmarkPoint.lerp(prev.leftShoulder, curr.leftShoulder, alpha),
                LandmarkPoint.lerp(prev.rightShoulder, curr.rightShoulder, alpha),
                LandmarkPoint.lerp(prev.leftHip, curr.leftHip, alpha),
                LandmarkPoint.lerp(prev.rightHip, curr.rightHip, alpha),
                LandmarkPoint.lerp(prev.neckPosition, curr.neckPosition, alpha),
                LandmarkPoint.lerp(prev.leftElbow, curr.leftElbow, alpha),
                LandmarkPoint.lerp(prev.rightElbow, curr.rightElbow, alpha),
                LandmarkPoint.lerp(prev.leftWrist, curr.leftWrist, alpha),
                LandmarkPoint.lerp(prev.rightWrist, curr.rightWrist, alpha),
                LandmarkPoint.lerp(prev.leftEar, curr.leftEar, alpha),
                LandmarkPoint.lerp(prev.rightEar, curr.rightEar, alpha),
                LandmarkPoint.lerp(prev.leftKnee, curr.leftKnee, alpha),
                LandmarkPoint.lerp(prev.rightKnee, curr.rightKnee, alpha),
                LandmarkPoint.lerp(prev.leftAnkle, curr.leftAnkle, alpha),
                LandmarkPoint.lerp(prev.rightAnkle, curr.rightAnkle, alpha),
                curr.imageWidth,
                curr.imageHeight,
                curr.hipsEstimated,
                curr.detectionMethod
        );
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

    public LandmarkPoint getLeftElbow() {
        return leftElbow;
    }

    public LandmarkPoint getRightElbow() {
        return rightElbow;
    }

    public LandmarkPoint getLeftWrist() {
        return leftWrist;
    }

    public LandmarkPoint getRightWrist() {
        return rightWrist;
    }

    public LandmarkPoint getLeftEar() {
        return leftEar;
    }

    public LandmarkPoint getRightEar() {
        return rightEar;
    }

    public LandmarkPoint getLeftKnee() {
        return leftKnee;
    }

    public LandmarkPoint getRightKnee() {
        return rightKnee;
    }

    public LandmarkPoint getLeftAnkle() {
        return leftAnkle;
    }

    public LandmarkPoint getRightAnkle() {
        return rightAnkle;
    }

    public boolean areKneesVisible() {
        return leftKnee != null && rightKnee != null
                && leftKnee.getConfidence() >= 0.22 && rightKnee.getConfidence() >= 0.22
                && leftKnee.getY() < imageHeight * 0.98 && rightKnee.getY() < imageHeight * 0.98;
    }

    public boolean areAnklesVisible() {
        return leftAnkle != null && rightAnkle != null
                && leftAnkle.getConfidence() >= 0.22 && rightAnkle.getConfidence() >= 0.22
                && leftAnkle.getY() < imageHeight * 0.98 && rightAnkle.getY() < imageHeight * 0.98;
    }

    public LandmarkPoint getKneeMidpoint() {
        if (leftKnee != null && rightKnee != null) {
            return new LandmarkPoint(
                    (leftKnee.getX() + rightKnee.getX()) / 2.0,
                    (leftKnee.getY() + rightKnee.getY()) / 2.0,
                    (leftKnee.getConfidence() + rightKnee.getConfidence()) / 2.0
            );
        }
        LandmarkPoint hMid = getHipMidpoint();
        return new LandmarkPoint(hMid.getX(), hMid.getY() + Math.max(torsoHeightPx * 0.85, hipWidthPx * 1.40), 0.35);
    }

    public LandmarkPoint getAnkleMidpoint() {
        if (leftAnkle != null && rightAnkle != null) {
            return new LandmarkPoint(
                    (leftAnkle.getX() + rightAnkle.getX()) / 2.0,
                    (leftAnkle.getY() + rightAnkle.getY()) / 2.0,
                    (leftAnkle.getConfidence() + rightAnkle.getConfidence()) / 2.0
            );
        }
        LandmarkPoint kMid = getKneeMidpoint();
        return new LandmarkPoint(kMid.getX(), kMid.getY() + Math.max(torsoHeightPx * 0.82, hipWidthPx * 1.32), 0.25);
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

    public double getBodyYawDeg() {
        return bodyYawDeg;
    }

    public double getBodyPitchDeg() {
        return bodyPitchDeg;
    }

    public boolean isBackFacing() {
        return backFacing;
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
                "Shoulder: %.0f px | Torso: %.0f px | Tilt: %.1f° | 3D Yaw: %.1f° | %s (Size %s)",
                shoulderWidthPx, torsoHeightPx, shoulderAngleDeg, bodyYawDeg, estimatedBodyBuild, recommendedSize
        );
    }
}
