package ar;

import ai.ImageProcessor;
import ai.PoseDetector;
import model.Clothing;
import model.PoseLandmarks;
import model.PoseLandmarks.LandmarkPoint;
import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.Point;
import org.opencv.core.Rect;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;
import util.ImageValidationException;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dynamic AR virtual clothing overlay engine positioning, scaling, rotating, and blending
 * transparent PNG garments onto detected body landmarks.
 */
public class ClothingOverlay implements OverlayRenderer {
    private final ImageProcessor imageProcessor;
    private final PoseDetector poseDetector;
    private final Map<String, Mat> garmentCache = new ConcurrentHashMap<>();

    public ClothingOverlay(ImageProcessor imageProcessor, PoseDetector poseDetector) {
        this.imageProcessor = imageProcessor;
        this.poseDetector = poseDetector;
    }

    @Override
    public Mat renderOverlay(Mat personBgr, PoseLandmarks landmarks, Clothing garment, FitAdjustments adjustments)
            throws ImageValidationException {
        if (personBgr == null || personBgr.empty()) {
            throw new ImageValidationException("Cannot apply virtual clothing overlay to an empty image.");
        }
        Mat canvas = personBgr.clone();
        FitAdjustments adj = adjustments != null ? adjustments : FitAdjustments.defaults(false);

        if (garment != null && garment.isUpperBodyGarment() && landmarks != null) {
            Mat garmentMat = getOrLoadGarmentMat(garment);
            if (garmentMat != null && !garmentMat.empty()) {
                applyGarmentToCanvas(canvas, landmarks, garment, garmentMat, adj);
            }
        }

        if (adj.isShowLandmarks() && landmarks != null && poseDetector != null) {
            poseDetector.drawLandmarksOverlay(canvas, landmarks);
        }
        return canvas;
    }

    private Mat getOrLoadGarmentMat(Clothing garment) throws ImageValidationException {
        String cacheKey = garment.isResourceAsset() + "::" + garment.getImagePath();
        Mat cached = garmentCache.get(cacheKey);
        if (cached != null && !cached.empty()) {
            return cached;
        }
        Mat loaded = imageProcessor.loadGarmentWithAlpha(garment.getImagePath(), garment.isResourceAsset());
        garmentCache.put(cacheKey, loaded);
        return loaded;
    }

    private void applyGarmentToCanvas(Mat canvas, PoseLandmarks landmarks, Clothing garment,
                                      Mat rawGarmentBgra, FitAdjustments adj) {
        double shoulderWidth = landmarks.getShoulderWidthPx();
        double torsoHeight = landmarks.getTorsoHeightPx();

        // Pose models detect internal shoulder joints (~80% of outer deltoid width); scale to full garment shoulder span.
        double outerShoulderSpan = shoulderWidth * 1.24;
        double targetW = (outerShoulderSpan / Math.max(0.25, garment.getShoulderSpanRatio()))
                * garment.getEffectiveFitMultiplier()
                * adj.getScaleFactor();
        targetW = Math.max(40.0, Math.min(canvas.cols() * 2.2, targetW));

        double aspect = (double) rawGarmentBgra.rows() / Math.max(1, rawGarmentBgra.cols());
        double naturalH = targetW * aspect;

        // Adjust vertical proportion softly to match detected torso length without extreme distortion.
        double collarRatio = Math.max(0.03, Math.min(0.30, garment.getCollarRatio()));
        double desiredGarmentH = (torsoHeight * 1.18) / Math.max(0.35, 1.0 - collarRatio);
        double heightScale = desiredGarmentH / Math.max(1.0, naturalH);
        heightScale = Math.max(0.90, Math.min(1.18, heightScale));
        double targetH = Math.max(40.0, naturalH * heightScale);

        int scaledW = Math.max(16, (int) Math.round(targetW));
        int scaledH = Math.max(16, (int) Math.round(targetH));

        Mat scaledGarment = new Mat();
        Mat rotatedGarment = new Mat();
        try {
            Imgproc.resize(rawGarmentBgra, scaledGarment, new Size(scaledW, scaledH), 0, 0,
                    scaledW < rawGarmentBgra.cols() ? Imgproc.INTER_AREA : Imgproc.INTER_LINEAR);

            double pivotX = scaledW * 0.5;
            double pivotY = scaledH * collarRatio;
            double totalAngleDeg = landmarks.getShoulderAngleDeg() + adj.getRotationOffsetDeg();

            // OpenCV positive angle is counter-clockwise; negate screen-clockwise tilt angle.
            Mat rotMat = Imgproc.getRotationMatrix2D(new Point(pivotX, pivotY), -totalAngleDeg, 1.0);
            try {
                double[] cornersX = {0, scaledW, scaledW, 0};
                double[] cornersY = {0, 0, scaledH, scaledH};
                double minX = Double.MAX_VALUE;
                double minY = Double.MAX_VALUE;
                double maxX = -Double.MAX_VALUE;
                double maxY = -Double.MAX_VALUE;

                for (int i = 0; i < 4; i++) {
                    double rx = rotMat.get(0, 0)[0] * cornersX[i] + rotMat.get(0, 1)[0] * cornersY[i] + rotMat.get(0, 2)[0];
                    double ry = rotMat.get(1, 0)[0] * cornersX[i] + rotMat.get(1, 1)[0] * cornersY[i] + rotMat.get(1, 2)[0];
                    minX = Math.min(minX, rx);
                    minY = Math.min(minY, ry);
                    maxX = Math.max(maxX, rx);
                    maxY = Math.max(maxY, ry);
                }

                int boundW = Math.max(1, (int) Math.ceil(maxX - minX));
                int boundH = Math.max(1, (int) Math.ceil(maxY - minY));

                rotMat.put(0, 2, rotMat.get(0, 2)[0] - minX);
                rotMat.put(1, 2, rotMat.get(1, 2)[0] - minY);

                double transformedPivotX = rotMat.get(0, 0)[0] * pivotX + rotMat.get(0, 1)[0] * pivotY + rotMat.get(0, 2)[0];
                double transformedPivotY = rotMat.get(1, 0)[0] * pivotX + rotMat.get(1, 1)[0] * pivotY + rotMat.get(1, 2)[0];

                Imgproc.warpAffine(scaledGarment, rotatedGarment, rotMat, new Size(boundW, boundH),
                        Imgproc.INTER_LINEAR, Core.BORDER_CONSTANT, new Scalar(0, 0, 0, 0));

                // Anchor collar pivot cleanly at neck-base/collarbone between neck landmark and shoulder midpoint.
                LandmarkPoint neck = landmarks.getNeckPosition();
                LandmarkPoint sMid = landmarks.getShoulderMidpoint();
                double anchorX = (neck.getX() * 0.65 + sMid.getX() * 0.35) + adj.getOffsetXRatio() * shoulderWidth;
                double anchorY = (neck.getY() * 0.88 + sMid.getY() * 0.12) + adj.getOffsetYRatio() * torsoHeight;

                int pasteX = (int) Math.round(anchorX - transformedPivotX);
                int pasteY = (int) Math.round(anchorY - transformedPivotY);

                double lightingFactor = estimateTorsoLightingFactor(canvas, landmarks);
                alphaBlendBgraOntoBgr(canvas, rotatedGarment, pasteX, pasteY, adj.getOpacity(), lightingFactor);
            } finally {
                rotMat.release();
            }
        } finally {
            scaledGarment.release();
            rotatedGarment.release();
        }
    }

    private double estimateTorsoLightingFactor(Mat canvasBgr, PoseLandmarks landmarks) {
        LandmarkPoint sMid = landmarks.getShoulderMidpoint();
        int roiW = Math.max(16, (int) Math.round(landmarks.getShoulderWidthPx() * 0.5));
        int roiH = Math.max(16, (int) Math.round(landmarks.getTorsoHeightPx() * 0.5));
        int x = Math.max(0, Math.min(canvasBgr.cols() - roiW, (int) Math.round(sMid.getX() - roiW * 0.5)));
        int y = Math.max(0, Math.min(canvasBgr.rows() - roiH, (int) Math.round(sMid.getY() + 6)));

        if (roiW <= 0 || roiH <= 0 || x + roiW > canvasBgr.cols() || y + roiH > canvasBgr.rows()) {
            return 1.0;
        }
        Mat roi = new Mat(canvasBgr, new Rect(x, y, roiW, roiH));
        try {
            Scalar mean = Core.mean(roi);
            double luma = 0.114 * mean.val[0] + 0.587 * mean.val[1] + 0.299 * mean.val[2];
            // Softly adapt garment brightness by +-10% to blend naturally with photo exposure.
            double factor = 0.90 + (luma / 255.0) * 0.20;
            return Math.max(0.90, Math.min(1.10, factor));
        } finally {
            roi.release();
        }
    }

    private void alphaBlendBgraOntoBgr(Mat dstBgr, Mat srcBgra, int offsetX, int offsetY,
                                        double globalOpacity, double lightingFactor) {
        int dstW = dstBgr.cols();
        int dstH = dstBgr.rows();
        int srcW = srcBgra.cols();
        int srcH = srcBgra.rows();

        int xStart = Math.max(0, offsetX);
        int yStart = Math.max(0, offsetY);
        int xEnd = Math.min(dstW, offsetX + srcW);
        int yEnd = Math.min(dstH, offsetY + srcH);

        if (xStart >= xEnd || yStart >= yEnd) {
            return;
        }

        int roiW = xEnd - xStart;
        int roiH = yEnd - yStart;
        int srcX = xStart - offsetX;
        int srcY = yStart - offsetY;

        Rect dstRect = new Rect(xStart, yStart, roiW, roiH);
        Rect srcRect = new Rect(srcX, srcY, roiW, roiH);

        Mat dstRoi = new Mat(dstBgr, dstRect);
        Mat srcRoi = new Mat(srcBgra, srcRect);
        byte[] dstBytes = new byte[roiW * roiH * 3];
        byte[] srcBytes = new byte[roiW * roiH * 4];
        dstRoi.get(0, 0, dstBytes);
        srcRoi.get(0, 0, srcBytes);

        double opacity = Math.max(0.0, Math.min(1.0, globalOpacity));
        int totalPixels = roiW * roiH;
        for (int p = 0; p < totalPixels; p++) {
            int sIdx = p * 4;
            int alphaByte = srcBytes[sIdx + 3] & 0xFF;
            if (alphaByte == 0) {
                continue;
            }
            double alpha = (alphaByte / 255.0) * opacity;
            double invAlpha = 1.0 - alpha;

            int dIdx = p * 3;
            double sb = (srcBytes[sIdx] & 0xFF) * lightingFactor;
            double sg = (srcBytes[sIdx + 1] & 0xFF) * lightingFactor;
            double sr = (srcBytes[sIdx + 2] & 0xFF) * lightingFactor;

            double db = dstBytes[dIdx] & 0xFF;
            double dg = dstBytes[dIdx + 1] & 0xFF;
            double dr = dstBytes[dIdx + 2] & 0xFF;

            dstBytes[dIdx] = clampByte(sb * alpha + db * invAlpha);
            dstBytes[dIdx + 1] = clampByte(sg * alpha + dg * invAlpha);
            dstBytes[dIdx + 2] = clampByte(sr * alpha + dr * invAlpha);
        }

        dstRoi.put(0, 0, dstBytes);
        dstRoi.release();
        srcRoi.release();
    }

    private byte clampByte(double val) {
        int clamped = (int) Math.round(Math.max(0.0, Math.min(255.0, val)));
        return (byte) clamped;
    }

    /**
     * Builds a labeled side-by-side comparison canvas (Before vs After, or Outfit A vs Outfit B).
     */
    public Mat createSideBySideComparison(Mat leftBgr, Mat rightBgr, String leftTitle, String rightTitle) {
        if (leftBgr == null || leftBgr.empty() || rightBgr == null || rightBgr.empty()) {
            return leftBgr != null ? leftBgr.clone() : new Mat();
        }
        int targetH = Math.max(leftBgr.rows(), rightBgr.rows());
        int targetLeftW = (int) Math.round(leftBgr.cols() * ((double) targetH / leftBgr.rows()));
        int targetRightW = (int) Math.round(rightBgr.cols() * ((double) targetH / rightBgr.rows()));
        int headerH = 44;
        int gap = 8;

        Mat resizedLeft = new Mat();
        Mat resizedRight = new Mat();
        try {
            Imgproc.resize(leftBgr, resizedLeft, new Size(targetLeftW, targetH));
            Imgproc.resize(rightBgr, resizedRight, new Size(targetRightW, targetH));

            Mat combined = new Mat(targetH + headerH, targetLeftW + targetRightW + gap, CvType.CV_8UC3,
                    new Scalar(32, 23, 15)); // Dark navy #0F172A in BGR

            Mat leftRoi = new Mat(combined, new Rect(0, headerH, targetLeftW, targetH));
            Mat rightRoi = new Mat(combined, new Rect(targetLeftW + gap, headerH, targetRightW, targetH));
            try {
                resizedLeft.copyTo(leftRoi);
                resizedRight.copyTo(rightRoi);
            } finally {
                leftRoi.release();
                rightRoi.release();
            }

            Imgproc.putText(combined, leftTitle, new Point(16, 29), Imgproc.FONT_HERSHEY_SIMPLEX,
                    0.75, new Scalar(248, 250, 252), 2, Imgproc.LINE_AA);
            Imgproc.putText(combined, rightTitle, new Point(targetLeftW + gap + 16, 29), Imgproc.FONT_HERSHEY_SIMPLEX,
                    0.75, new Scalar(246, 92, 139), 2, Imgproc.LINE_AA);

            return combined;
        } finally {
            resizedLeft.release();
            resizedRight.release();
        }
    }

    public void clearCache() {
        for (Mat m : garmentCache.values()) {
            m.release();
        }
        garmentCache.clear();
    }
}
