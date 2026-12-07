package ar;

import ai.ImageProcessor;
import ai.PoseDetector;
import model.Clothing;
import model.PoseLandmarks;
import model.PoseLandmarks.LandmarkPoint;
import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.MatOfPoint2f;
import org.opencv.core.Point;
import org.opencv.core.Rect;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;
import util.ImageValidationException;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dynamic AR virtual clothing overlay engine supporting both classic 2D affine fitting
 * and 3D Volumetric Cloth Mesh Warping (cylindrical torso relief, elbow-aware sleeves,
 * 3D perspective homography, and Lambertian surface shading).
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

        if (garment != null && landmarks != null) {
            boolean useBack = adj.getViewSide() == ViewSide.BACK
                    || (adj.getViewSide() == ViewSide.AUTO && landmarks.isBackFacing());
            Mat garmentMat = getOrLoadGarmentMat(garment, useBack);
            if (garmentMat != null && !garmentMat.empty()) {
                if ("TROUSERS".equals(garment.getTypeCode())) {
                    apply3DPantsOverlayToCanvas(canvas, landmarks, garment, garmentMat, adj);
                } else if (adj.isMode3D()) {
                    apply3DClothMeshToCanvas(canvas, landmarks, garment, garmentMat, adj);
                } else {
                    apply2DAffineToCanvas(canvas, landmarks, garment, garmentMat, adj);
                }
            }
        }

        if (adj.isShowLandmarks() && landmarks != null && poseDetector != null) {
            poseDetector.drawLandmarksOverlay(canvas, landmarks);
        }
        return canvas;
    }

    private Mat getOrLoadGarmentMat(Clothing garment, boolean useBack) throws ImageValidationException {
        String path = useBack ? garment.getBackImagePath() : garment.getImagePath();
        String cacheKey = garment.isResourceAsset() + "::" + path;
        Mat cached = garmentCache.get(cacheKey);
        if (cached != null && !cached.empty()) {
            return cached;
        }
        try {
            Mat loaded = imageProcessor.loadGarmentWithAlpha(path, garment.isResourceAsset());
            garmentCache.put(cacheKey, loaded);
            return loaded;
        } catch (ImageValidationException missingBack) {
            if (useBack) {
                return getOrLoadGarmentMat(garment, false);
            }
            throw missingBack;
        }
    }

    /**
     * 3D AR Cloth Pipeline:
     * 1. Cylindrical torso curve + elbow-articulated sleeve warp via OpenCV remap.
     * 2. 3D surface-normal Lambertian lighting & fabric drape depth shading.
     * 3. 3D torso perspective homography across detected shoulders & hips.
     */
    private void apply3DClothMeshToCanvas(Mat canvas, PoseLandmarks landmarks, Clothing garment,
                                          Mat rawGarmentBgra, FitAdjustments adj) {
        double shoulderWidth = landmarks.getShoulderWidthPx();
        double torsoHeight = landmarks.getTorsoHeightPx();

        double outerShoulderSpan = shoulderWidth * 1.24;
        double spanRatio = Math.max(0.25, garment.getShoulderSpanRatio());
        double targetW = (outerShoulderSpan / spanRatio) * garment.getEffectiveFitMultiplier() * adj.getScaleFactor();
        targetW = Math.max(48.0, Math.min(canvas.cols() * 2.2, targetW));

        double aspect = (double) rawGarmentBgra.rows() / Math.max(1, rawGarmentBgra.cols());
        double naturalH = targetW * aspect;
        double collarRatio = Math.max(0.03, Math.min(0.30, garment.getCollarRatio()));
        double desiredGarmentH = (torsoHeight * 1.18) / Math.max(0.35, 1.0 - collarRatio);
        if ("DRESS".equals(garment.getTypeCode())) {
            LandmarkPoint sMidTmp = landmarks.getShoulderMidpoint();
            LandmarkPoint hemTarget = "MAXI".equals(garment.getGarmentLength())
                    ? landmarks.getAnkleMidpoint()
                    : landmarks.getKneeMidpoint();
            double legDrop = Math.max(torsoHeight * 1.45, Math.hypot(hemTarget.getX() - sMidTmp.getX(), hemTarget.getY() - sMidTmp.getY()));
            desiredGarmentH = legDrop / Math.max(0.35, 1.0 - collarRatio);
        }
        double heightScale = Math.max(0.90, Math.min(1.22, desiredGarmentH / Math.max(1.0, naturalH)));
        double targetH = Math.max(48.0, naturalH * heightScale);

        int scaledW = Math.max(24, (int) Math.round(targetW));
        int scaledH = Math.max(24, (int) Math.round(targetH));

        Mat scaledGarment = new Mat();
        Mat curvedGarment = new Mat();
        Mat warpedGarment = new Mat();

        try {
            Imgproc.resize(rawGarmentBgra, scaledGarment, new Size(scaledW, scaledH), 0, 0,
                    scaledW < rawGarmentBgra.cols() ? Imgproc.INTER_AREA : Imgproc.INTER_LINEAR);

            // Step 1 & 2: Cylindrical 3D chest curve + smooth curved sleeve articulation (half-sleeve clamped)
            double depth = Math.max(0.2, Math.min(1.8, adj.getDepthIntensity()));
            double yawRad = Math.toRadians(landmarks.getBodyYawDeg());
            boolean halfSleeve = "HALF".equals(garment.getSleeveType());
            boolean sleeveless = "SLEEVELESS".equals(garment.getSleeveType()) || "NONE".equals(garment.getSleeveType());
            double leftArmDeltaDeg = sleeveless ? 0.0 : computeSleeveBendDeg(landmarks, true, halfSleeve);
            double rightArmDeltaDeg = sleeveless ? 0.0 : computeSleeveBendDeg(landmarks, false, halfSleeve);
            int sleevePad = sleeveless ? 16 : Math.max(24, (int) Math.round(scaledW * 0.35));

            applyCylindricalMeshAnd3DShading(scaledGarment, curvedGarment, collarRatio, spanRatio,
                    yawRad, depth, leftArmDeltaDeg, rightArmDeltaDeg, halfSleeve, sleevePad);

            // Step 3: 3D Perspective Homography onto detected torso quad
            LandmarkPoint[] imgShoulders = orderLeftRight(landmarks.getLeftShoulder(), landmarks.getRightShoulder());
            LandmarkPoint[] imgHips = orderLeftRight(landmarks.getLeftHip(), landmarks.getRightHip());

            LandmarkPoint imgLSh = imgShoulders[0];
            LandmarkPoint imgRSh = imgShoulders[1];
            LandmarkPoint imgLHip = imgHips[0];
            LandmarkPoint imgRHip = imgHips[1];

            LandmarkPoint neck = landmarks.getNeckPosition();
            LandmarkPoint sMid = landmarks.getShoulderMidpoint();
            double anchorX = (neck.getX() * 0.65 + sMid.getX() * 0.35) + adj.getOffsetXRatio() * shoulderWidth;
            double anchorY = (neck.getY() * 0.88 + sMid.getY() * 0.12) + adj.getOffsetYRatio() * torsoHeight;

            double shiftX = anchorX - sMid.getX();
            double shiftY = anchorY - sMid.getY();

            // Expand internal shoulder joints to outer garment deltoid span & apply yaw perspective scaling
            double widthExpand = 1.24 * garment.getEffectiveFitMultiplier() * adj.getScaleFactor();
            double yawSin = Math.sin(yawRad);
            double nearScaleL = 1.0 - 0.08 * yawSin * depth;
            double nearScaleR = 1.0 + 0.08 * yawSin * depth;

            Point dstTopL = expandAroundMid(sMid, imgLSh, widthExpand, shiftX, shiftY, nearScaleL);
            Point dstTopR = expandAroundMid(sMid, imgRSh, widthExpand, shiftX, shiftY, nearScaleR);

            // Derive bottom torso anchors blending detected hips with proportional garment drop
            LandmarkPoint hMid = landmarks.getHipMidpoint();
            double torsoDrop = Math.max(torsoHeight * 1.10, scaledH * (0.90 - collarRatio));
            double hipExpand = Math.max(widthExpand * 0.92, (shoulderWidth * widthExpand * 0.86) / Math.max(20.0, landmarks.getHipWidthPx()));
            Point rawBotL = expandAroundMid(hMid, imgLHip, hipExpand, shiftX, shiftY + (torsoDrop - torsoHeight) * 0.82, nearScaleL);
            Point rawBotR = expandAroundMid(hMid, imgRHip, hipExpand, shiftX, shiftY + (torsoDrop - torsoHeight) * 0.82, nearScaleR);

            // Apply optional manual tilt adjustment around collarbone anchor
            if (Math.abs(adj.getRotationOffsetDeg()) > 0.05) {
                double rad = Math.toRadians(adj.getRotationOffsetDeg());
                dstTopL = rotatePoint(dstTopL, anchorX, anchorY, rad);
                dstTopR = rotatePoint(dstTopR, anchorX, anchorY, rad);
                rawBotL = rotatePoint(rawBotL, anchorX, anchorY, rad);
                rawBotR = rotatePoint(rawBotR, anchorX, anchorY, rad);
            }

            double halfSpanW = scaledW * spanRatio * 0.5;
            double topY = scaledH * collarRatio + sleevePad;
            double botY = scaledH * 0.90 + sleevePad;
            double centerSrcX = scaledW * 0.5 + sleevePad;

            MatOfPoint2f srcPts = new MatOfPoint2f(
                    new Point(centerSrcX - halfSpanW, topY),
                    new Point(centerSrcX + halfSpanW, topY),
                    new Point(centerSrcX + halfSpanW * 0.88, botY),
                    new Point(centerSrcX - halfSpanW * 0.88, botY)
            );
            MatOfPoint2f dstPts = new MatOfPoint2f(dstTopL, dstTopR, rawBotR, rawBotL);

            Mat homography = Imgproc.getPerspectiveTransform(srcPts, dstPts);
            srcPts.release();
            dstPts.release();

            try {
                int cW = curvedGarment.cols();
                int cH = curvedGarment.rows();
                // Transform padded garment corners to get exact clipped-free bounding box in canvas
                MatOfPoint2f cornersIn = new MatOfPoint2f(
                        new Point(0, 0),
                        new Point(cW, 0),
                        new Point(cW, cH),
                        new Point(0, cH)
                );
                MatOfPoint2f cornersOut = new MatOfPoint2f();
                Core.perspectiveTransform(cornersIn, cornersOut, homography);
                Point[] pts = cornersOut.toArray();
                cornersIn.release();
                cornersOut.release();

                double minX = Double.MAX_VALUE;
                double minY = Double.MAX_VALUE;
                double maxX = -Double.MAX_VALUE;
                double maxY = -Double.MAX_VALUE;
                for (Point p : pts) {
                    minX = Math.min(minX, p.x);
                    minY = Math.min(minY, p.y);
                    maxX = Math.max(maxX, p.x);
                    maxY = Math.max(maxY, p.y);
                }

                int pasteX = (int) Math.floor(minX);
                int pasteY = (int) Math.floor(minY);
                int boundW = Math.max(16, Math.min(canvas.cols() * 2, (int) Math.ceil(maxX - minX)));
                int boundH = Math.max(16, Math.min(canvas.rows() * 2, (int) Math.ceil(maxY - minY)));

                // Shift homography translation into local bounding box coordinates
                Mat shiftMat = Mat.eye(3, 3, CvType.CV_64F);
                shiftMat.put(0, 2, -pasteX);
                shiftMat.put(1, 2, -pasteY);
                Mat localH = new Mat();
                Core.gemm(shiftMat, homography, 1.0, new Mat(), 0.0, localH);
                shiftMat.release();

                Imgproc.warpPerspective(curvedGarment, warpedGarment, localH, new Size(boundW, boundH),
                        Imgproc.INTER_LINEAR, Core.BORDER_CONSTANT, new Scalar(0, 0, 0, 0));
                localH.release();

                double lightingFactor = estimateTorsoLightingFactor(canvas, landmarks);
                alphaBlendBgraOntoBgr(canvas, warpedGarment, pasteX, pasteY, adj.getOpacity(), lightingFactor);
            } finally {
                homography.release();
            }
        } finally {
            scaledGarment.release();
            curvedGarment.release();
            warpedGarment.release();
        }
    }

    private void apply3DPantsOverlayToCanvas(Mat canvas, PoseLandmarks landmarks, Clothing garment,
                                             Mat rawPantsBgra, FitAdjustments adj) {
        LandmarkPoint[] imgHips = orderLeftRight(landmarks.getLeftHip(), landmarks.getRightHip());
        double hipW = Math.max(28.0, imgHips[0].distanceTo(imgHips[1]));
        LandmarkPoint hMid = landmarks.getHipMidpoint();
        LandmarkPoint ankleMid = landmarks.getAnkleMidpoint();

        double shiftX = adj.getOffsetXRatio() * landmarks.getShoulderWidthPx();
        double shiftY = adj.getOffsetYRatio() * landmarks.getTorsoHeightPx();
        double waistExpand = 1.42 * garment.getEffectiveFitMultiplier() * adj.getScaleFactor();
        double hemExpand = waistExpand * 1.10;

        Point dstTopL = new Point(hMid.getX() + (imgHips[0].getX() - hMid.getX()) * waistExpand + shiftX,
                imgHips[0].getY() - landmarks.getTorsoHeightPx() * 0.14 + shiftY);
        Point dstTopR = new Point(hMid.getX() + (imgHips[1].getX() - hMid.getX()) * waistExpand + shiftX,
                imgHips[1].getY() - landmarks.getTorsoHeightPx() * 0.14 + shiftY);

        double legDrop = Math.max(landmarks.getTorsoHeightPx() * 1.55, ankleMid.getY() - hMid.getY());
        double halfHem = hipW * 0.5 * hemExpand;
        Point dstBotL = new Point(ankleMid.getX() - halfHem + shiftX, hMid.getY() + legDrop + shiftY);
        Point dstBotR = new Point(ankleMid.getX() + halfHem + shiftX, hMid.getY() + legDrop + shiftY);

        int pw = rawPantsBgra.cols();
        int ph = rawPantsBgra.rows();
        Mat shaded = rawPantsBgra.clone();
        // Apply 3D cylindrical hip wrap shading, curved waistband arch & ankle graceful fade
        byte[] px = new byte[pw * ph * 4];
        shaded.get(0, 0, px);
        double depth = Math.max(0.2, Math.min(1.6, adj.getDepthIntensity()));
        double yawSinP = Math.sin(Math.toRadians(landmarks.getBodyYawDeg()));
        int fadeStart = (int) (ph * 0.56);
        for (int y = 0; y < ph; y++) {
            double v = (double) y / Math.max(1, ph);
            double waistLower = Math.max(0.0, Math.min(1.0, (v - 0.05) / 0.35));
            for (int x = 0; x < pw; x++) {
                int idx = (y * pw + x) * 4;
                int a = px[idx + 3] & 0xFF;
                if (a == 0) {
                    continue;
                }
                double u = (double) x / Math.max(1, pw);
                double t = Math.max(-1.0, Math.min(1.0, (u - 0.5) / 0.28));
                double tYaw = Math.max(-1.0, Math.min(1.0, t - yawSinP * 0.30 * Math.min(1.4, depth)));
                double edgeWrap = 1.0 - 0.14 * Math.pow(Math.abs(tYaw), 1.65) * Math.min(1.45, depth) * (0.65 + 0.35 * (1.0 - waistLower));
                double frontLift = 0.032 * (1.0 - tYaw * tYaw) * Math.min(1.3, depth);
                double shade = Math.max(0.70, Math.min(1.10, (0.94 + frontLift) * edgeWrap));
                px[idx] = clampByte((px[idx] & 0xFF) * shade);
                px[idx + 1] = clampByte((px[idx + 1] & 0xFF) * shade);
                px[idx + 2] = clampByte((px[idx + 2] & 0xFF) * shade);
                if (!landmarks.areAnklesVisible() && y >= fadeStart) {
                    double keep = Math.max(0.0, 1.0 - (double) (y - fadeStart) / Math.max(1, ph - fadeStart));
                    px[idx + 3] = clampByte(a * keep);
                }
            }
        }
        shaded.put(0, 0, px);

        double hipDropPx = ph * 0.018 * (0.45 + 0.55 * depth);
        MatOfPoint2f srcPts = new MatOfPoint2f(
                new Point(pw * 0.24, ph * 0.06 - hipDropPx),
                new Point(pw * 0.76, ph * 0.06 - hipDropPx),
                new Point(pw * 0.78, ph * 0.94),
                new Point(pw * 0.22, ph * 0.94)
        );
        MatOfPoint2f dstPts = new MatOfPoint2f(dstTopL, dstTopR, dstBotR, dstBotL);
        Mat hMat = Imgproc.getPerspectiveTransform(srcPts, dstPts);
        Mat warped = new Mat();
        try {
            Imgproc.warpPerspective(shaded, warped, hMat, new Size(canvas.cols(), canvas.rows()),
                    Imgproc.INTER_LINEAR, Core.BORDER_CONSTANT, new Scalar(0, 0, 0, 0));
            double lightingFactor = estimateTorsoLightingFactor(canvas, landmarks);
            alphaBlendBgraOntoBgr(canvas, warped, 0, 0, adj.getOpacity(), lightingFactor);
        } finally {
            srcPts.release();
            dstPts.release();
            hMat.release();
            shaded.release();
            warped.release();
        }
    }

    private void applyCylindricalMeshAnd3DShading(Mat srcBgra, Mat dstBgra, double collarRatio, double spanRatio,
                                                  double yawRad, double depth, double leftArmDeltaDeg,
                                                  double rightArmDeltaDeg, boolean halfSleeve, int pad) {
        int sw = srcBgra.cols();
        int sh = srcBgra.rows();
        int w = sw + pad * 2;
        int h = sh + pad * 2;
        Mat mapX = new Mat(h, w, CvType.CV_32FC1);
        Mat mapY = new Mat(h, w, CvType.CV_32FC1);

        float[] mx = new float[w * h];
        float[] my = new float[w * h];

        double halfCore = Math.max(0.20, spanRatio * 0.54);
        double leftPivotX = (0.5 - halfCore * 0.92) * sw;
        double rightPivotX = (0.5 + halfCore * 0.92) * sw;
        double shoulderPivotY = (collarRatio + 0.06) * sh;

        double leftArmRad = Math.toRadians(leftArmDeltaDeg);
        double rightArmRad = Math.toRadians(rightArmDeltaDeg);

        for (int y = 0; y < h; y++) {
            double ly = y - pad;
            double v = ly / sh;
            double nv = Math.max(0.0, Math.min(1.0, (v - collarRatio) / Math.max(0.25, 0.92 - collarRatio)));
            double chestWeight = Math.max(0.0, Math.sin(Math.min(1.0, Math.max(0.0, (v - collarRatio) / 0.78)) * Math.PI));
            double waistBell = Math.exp(-Math.pow((nv - 0.56) / 0.21, 2.0));
            double hipSwell = Math.sin(Math.max(0.0, (nv - 0.62) / 0.38) * Math.PI * 0.58);
            double contourScale = 1.0 - 0.042 * waistBell + 0.036 * hipSwell;
            double hemProgress = Math.pow(Math.max(0.0, (nv - 0.25) / 0.75), 1.45);

            for (int x = 0; x < w; x++) {
                double lx = x - pad;
                double u = lx / sw;
                int idx = y * w + x;

                double sx = lx;
                double sy = ly;

                double du = u - 0.5;
                if (u >= 0.0 && u <= 1.0 && v >= 0.0 && v <= 1.0 && Math.abs(du) <= halfCore) {
                    double t = Math.max(-1.0, Math.min(1.0, du / (halfCore * contourScale)));
                    double cylArc = (2.0 / Math.PI) * Math.asin(Math.max(-0.99, Math.min(0.99, t)));
                    double blendedT = t * (1.0 - 0.42 * depth) + cylArc * (0.42 * depth);
                    blendedT += Math.sin(yawRad) * 0.10 * (1.0 - t * t) * depth;
                    sx = (0.5 + blendedT * halfCore) * sw;

                    double zBulge = Math.sqrt(Math.max(0.0, 1.0 - t * t));
                    double hemCurve = ((1.0 - t * t) * 0.65 + zBulge * 0.35 - t * t * 0.42)
                            * 0.042 * sw * (0.42 + 0.58 * depth) * hemProgress;
                    sy = ly - zBulge * chestWeight * 0.022 * sh * depth - hemCurve;
                } else if (u < 0.5 - halfCore) {
                    double rawReach = Math.min(1.0, ((0.5 - halfCore) - u) / (halfSleeve ? 0.24 : 0.20));
                    double smoothCurve = rawReach * rawReach * (3.0 - 2.0 * rawReach);
                    double reachScale = halfSleeve ? 0.44 : 1.0;
                    double ang = leftArmRad * (0.25 + 0.75 * smoothCurve) * (halfSleeve ? 0.72 : 1.0);
                    double dx = (lx - leftPivotX) * (halfSleeve ? (0.45 + 0.55 * reachScale) : 1.0);
                    double dy = ly - shoulderPivotY;
                    sx = leftPivotX + dx * Math.cos(ang) + dy * Math.sin(ang);
                    sy = shoulderPivotY - dx * Math.sin(ang) + dy * Math.cos(ang);
                    if (sx > leftPivotX + 2.0) {
                        sx = -10.0f;
                    }
                } else if (u > 0.5 + halfCore) {
                    double rawReach = Math.min(1.0, (u - (0.5 + halfCore)) / (halfSleeve ? 0.24 : 0.20));
                    double smoothCurve = rawReach * rawReach * (3.0 - 2.0 * rawReach);
                    double reachScale = halfSleeve ? 0.44 : 1.0;
                    double ang = rightArmRad * (0.25 + 0.75 * smoothCurve) * (halfSleeve ? 0.72 : 1.0);
                    double dx = (lx - rightPivotX) * (halfSleeve ? (0.45 + 0.55 * reachScale) : 1.0);
                    double dy = ly - shoulderPivotY;
                    sx = rightPivotX + dx * Math.cos(ang) + dy * Math.sin(ang);
                    sy = shoulderPivotY - dx * Math.sin(ang) + dy * Math.cos(ang);
                    if (sx < rightPivotX - 2.0) {
                        sx = -10.0f;
                    }
                }

                mx[idx] = (float) sx;
                my[idx] = (float) sy;
            }
        }

        mapX.put(0, 0, mx);
        mapY.put(0, 0, my);
        Imgproc.remap(srcBgra, dstBgra, mapX, mapY, Imgproc.INTER_LINEAR, Core.BORDER_CONSTANT, new Scalar(0, 0, 0, 0));
        mapX.release();
        mapY.release();

        // Apply 3D Lambertian surface normal shading directly to curved BGRA pixels
        byte[] pixels = new byte[w * h * 4];
        dstBgra.get(0, 0, pixels);

        double yawSin = Math.sin(yawRad);
        double lx = 0.16;
        double ly = -0.24;
        double lz = 0.957;

        for (int y = 0; y < h; y++) {
            double v = (double) (y - pad) / sh;
            double ny = (Math.max(0.0, Math.min(1.0, v)) - 0.36) * 0.34 * depth;
            double hemDrop = v > 0.78 ? (1.0 - Math.min(0.22, (v - 0.78) * 0.22) * depth) : 1.0;
            double waistLowerRaw = Math.max(0.0, Math.min(1.0, (v - 0.32) / 0.22));
            double waistLower = waistLowerRaw * waistLowerRaw * (3.0 - 2.0 * waistLowerRaw);

            for (int x = 0; x < w; x++) {
                int pIdx = (y * w + x) * 4;
                int a = pixels[pIdx + 3] & 0xFF;
                if (a == 0) {
                    continue;
                }
                double u = (double) (x - pad) / sw;
                double t = Math.max(-1.0, Math.min(1.0, (u - 0.5) / Math.max(0.28, halfCore * 1.12)));
                double tYaw = Math.max(-1.0, Math.min(1.0, t - yawSin * 0.34 * Math.min(1.4, depth)));
                double nx = Math.max(-0.92, Math.min(0.92, t * 0.72 * depth - yawSin * 0.36));
                double nz = Math.sqrt(Math.max(0.12, 1.0 - nx * nx - ny * ny));

                double ndotl = Math.max(0.0, nx * lx + ny * ly + nz * lz);
                double fold = Math.sin(u * 22.0) * 0.018 * depth;
                double edgeWrap = 1.0 - 0.14 * waistLower * Math.pow(Math.abs(tYaw), 1.65) * Math.min(1.45, depth);
                double frontLift = 0.032 * waistLower * (1.0 - tYaw * tYaw) * Math.min(1.3, depth);
                double shade = Math.max(0.68, Math.min(1.12, (0.76 + 0.32 * ndotl + fold + frontLift) * hemDrop * edgeWrap));

                pixels[pIdx] = clampByte((pixels[pIdx] & 0xFF) * shade);
                pixels[pIdx + 1] = clampByte((pixels[pIdx + 1] & 0xFF) * shade);
                pixels[pIdx + 2] = clampByte((pixels[pIdx + 2] & 0xFF) * shade);
            }
        }
        dstBgra.put(0, 0, pixels);
    }

    private double computeSleeveBendDeg(PoseLandmarks pose, boolean imageLeftSide, boolean halfSleeve) {
        LandmarkPoint[] sh = orderLeftRight(pose.getLeftShoulder(), pose.getRightShoulder());
        LandmarkPoint targetSh = imageLeftSide ? sh[0] : sh[1];
        boolean matchedAnatomicalLeft = (targetSh == pose.getLeftShoulder());
        LandmarkPoint elbow = matchedAnatomicalLeft ? pose.getLeftElbow() : pose.getRightElbow();
        LandmarkPoint wrist = matchedAnatomicalLeft ? pose.getLeftWrist() : pose.getRightWrist();

        if (elbow == null || elbow.getConfidence() < 0.18) {
            return 0.0;
        }
        double targetX = elbow.getX();
        double targetY = elbow.getY();
        if (!halfSleeve && wrist != null && wrist.getConfidence() >= 0.18) {
            targetX = elbow.getX() * 0.60 + wrist.getX() * 0.40;
            targetY = elbow.getY() * 0.60 + wrist.getY() * 0.40;
        }

        double dx = targetX - targetSh.getX();
        double dy = targetY - targetSh.getY();
        if (Math.hypot(dx, dy) < 14.0) {
            return 0.0;
        }
        double armAngleDeg = Math.toDegrees(Math.atan2(dy, dx));
        double defaultDeg = imageLeftSide ? 110.0 : 70.0;
        double delta = armAngleDeg - defaultDeg;
        while (delta > 180.0) {
            delta -= 360.0;
        }
        while (delta < -180.0) {
            delta += 360.0;
        }
        // Apply armpit pivot constraint above 60 deg lift so half sleeves pivot smoothly without batwing distortion
        if (halfSleeve && Math.abs(delta) > 60.0) {
            double excess = Math.abs(delta) - 60.0;
            delta = Math.signum(delta) * (60.0 + excess * 0.55);
        }
        return Math.max(-125.0, Math.min(125.0, delta * 0.88));
    }

    private LandmarkPoint[] orderLeftRight(LandmarkPoint a, LandmarkPoint b) {
        return a.getX() <= b.getX() ? new LandmarkPoint[]{a, b} : new LandmarkPoint[]{b, a};
    }

    private Point expandAroundMid(LandmarkPoint mid, LandmarkPoint corner, double scaleX,
                                  double shiftX, double shiftY, double perspectiveScale) {
        double dx = (corner.getX() - mid.getX()) * scaleX * perspectiveScale;
        double dy = (corner.getY() - mid.getY()) * perspectiveScale;
        return new Point(mid.getX() + dx + shiftX, mid.getY() + dy + shiftY);
    }

    private Point rotatePoint(Point p, double cx, double cy, double rad) {
        double dx = p.x - cx;
        double dy = p.y - cy;
        return new Point(cx + dx * Math.cos(rad) - dy * Math.sin(rad),
                cy + dx * Math.sin(rad) + dy * Math.cos(rad));
    }

    /**
     * Classic 2D affine overlay mode (retained for 2D vs 3D side-by-side comparison).
     */
    private void apply2DAffineToCanvas(Mat canvas, PoseLandmarks landmarks, Clothing garment,
                                       Mat rawGarmentBgra, FitAdjustments adj) {
        double shoulderWidth = landmarks.getShoulderWidthPx();
        double torsoHeight = landmarks.getTorsoHeightPx();

        double outerShoulderSpan = shoulderWidth * 1.24;
        double targetW = (outerShoulderSpan / Math.max(0.25, garment.getShoulderSpanRatio()))
                * garment.getEffectiveFitMultiplier()
                * adj.getScaleFactor();
        targetW = Math.max(40.0, Math.min(canvas.cols() * 2.2, targetW));

        double aspect = (double) rawGarmentBgra.rows() / Math.max(1, rawGarmentBgra.cols());
        double naturalH = targetW * aspect;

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
                    new Scalar(251, 246, 244)); // Light slate #F4F6FB in BGR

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
                    0.75, new Scalar(42, 23, 15), 2, Imgproc.LINE_AA);
            Imgproc.putText(combined, rightTitle, new Point(targetLeftW + gap + 16, 29), Imgproc.FONT_HERSHEY_SIMPLEX,
                    0.75, new Scalar(153, 72, 236), 2, Imgproc.LINE_AA);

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
