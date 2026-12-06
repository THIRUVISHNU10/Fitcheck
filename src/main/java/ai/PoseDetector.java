package ai;

import ai.onnxruntime.NodeInfo;
import ai.onnxruntime.OnnxJavaType;
import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import ai.onnxruntime.TensorInfo;
import model.PoseLandmarks;
import model.PoseLandmarks.LandmarkPoint;
import org.opencv.core.Core;
import org.opencv.core.Mat;
import org.opencv.core.MatOfPoint;
import org.opencv.core.MatOfRect;
import org.opencv.core.Point;
import org.opencv.core.Rect;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;
import org.opencv.objdetect.CascadeClassifier;
import util.AppConfig;
import util.ImageValidationException;
import util.ModelInferenceException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * AI body landmark detector powered by ONNX Runtime Java (MoveNet SinglePose)
 * with an OpenCV computer-vision contour/silhouette fallback when the ONNX model is unavailable.
 */
public class PoseDetector implements PoseEstimationEngine, AutoCloseable {
    private static final int MOVENET_SIZE = 192;
    private static final int IDX_NOSE = 0;
    private static final int IDX_LEFT_EYE = 1;
    private static final int IDX_RIGHT_EYE = 2;
    private static final int IDX_LEFT_EAR = 3;
    private static final int IDX_RIGHT_EAR = 4;
    private static final int IDX_LEFT_SHOULDER = 5;
    private static final int IDX_RIGHT_SHOULDER = 6;
    private static final int IDX_LEFT_ELBOW = 7;
    private static final int IDX_RIGHT_ELBOW = 8;
    private static final int IDX_LEFT_WRIST = 9;
    private static final int IDX_RIGHT_WRIST = 10;
    private static final int IDX_LEFT_HIP = 11;
    private static final int IDX_RIGHT_HIP = 12;
    private static final int IDX_LEFT_KNEE = 13;
    private static final int IDX_RIGHT_KNEE = 14;
    private static final int IDX_LEFT_ANKLE = 15;
    private static final int IDX_RIGHT_ANKLE = 16;

    private final ImageProcessor imageProcessor;
    private final double confidenceThreshold;

    private OrtEnvironment ortEnv;
    private OrtSession ortSession;
    private String inputName = "input";
    private OnnxJavaType inputType = OnnxJavaType.INT32;
    private long[] inputShape = new long[]{1, MOVENET_SIZE, MOVENET_SIZE, 3};
    private boolean onnxLoaded = false;
    private String statusMessage = "Initializing pose engine...";

    private CascadeClassifier faceCascade;

    public PoseDetector() {
        this(new ImageProcessor(), AppConfig.getInstance());
    }

    public PoseDetector(ImageProcessor imageProcessor, AppConfig config) {
        this.imageProcessor = imageProcessor;
        this.confidenceThreshold = config.getPoseConfidenceThreshold();
        initializeOnnxSession(config.getPoseModelPath(), config.getPoseModelResource());
        initializeCascadeFallback();
    }

    private void initializeOnnxSession(String externalModelPath, String resourcePath) {
        try {
            byte[] modelBytes = loadModelBytes(externalModelPath, resourcePath);
            if (modelBytes == null || modelBytes.length < 1024) {
                onnxLoaded = false;
                statusMessage = "ONNX model not found at '" + externalModelPath + "'. Running OpenCV Vision Fallback.";
                return;
            }
            ortEnv = OrtEnvironment.getEnvironment();
            OrtSession.SessionOptions options = new OrtSession.SessionOptions();
            options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT);
            ortSession = ortEnv.createSession(modelBytes, options);

            Map<String, NodeInfo> inputInfoMap = ortSession.getInputInfo();
            if (!inputInfoMap.isEmpty()) {
                Map.Entry<String, NodeInfo> firstInput = inputInfoMap.entrySet().iterator().next();
                inputName = firstInput.getKey();
                if (firstInput.getValue().getInfo() instanceof TensorInfo ti) {
                    inputType = ti.type;
                    long[] shape = ti.getShape();
                    if (shape != null && shape.length == 4) {
                        inputShape = shape.clone();
                        for (int i = 0; i < inputShape.length; i++) {
                            if (inputShape[i] <= 0) {
                                inputShape[i] = (i == 0) ? 1 : (i == 3 ? 3 : MOVENET_SIZE);
                            }
                        }
                    }
                }
            }
            onnxLoaded = true;
            statusMessage = String.format("ONNX MoveNet Ready (%s %s)", inputName, inputType);
        } catch (Throwable ex) {
            onnxLoaded = false;
            statusMessage = "ONNX init fallback active (" + ex.getMessage() + ")";
        }
    }

    private byte[] loadModelBytes(String externalModelPath, String resourcePath) throws IOException {
        Path external = Paths.get(externalModelPath);
        if (Files.exists(external) && Files.isRegularFile(external)) {
            return Files.readAllBytes(external);
        }
        Path devRes = Paths.get("src/main/resources", resourcePath.startsWith("/") ? resourcePath.substring(1) : resourcePath);
        if (Files.exists(devRes) && Files.isRegularFile(devRes)) {
            return Files.readAllBytes(devRes);
        }
        try (InputStream in = PoseDetector.class.getResourceAsStream(resourcePath)) {
            if (in != null) {
                return in.readAllBytes();
            }
        }
        return null;
    }

    private void initializeCascadeFallback() {
        try {
            // Try loading OpenCV Haar cascade if bundled or placed under resources/models.
            String cascadeRes = "/models/haarcascade_frontalface_alt2.xml";
            try (InputStream in = PoseDetector.class.getResourceAsStream(cascadeRes)) {
                if (in != null) {
                    Path temp = Files.createTempFile("fitmirror_face_", ".xml");
                    Files.write(temp, in.readAllBytes());
                    temp.toFile().deleteOnExit();
                    CascadeClassifier cc = new CascadeClassifier(temp.toAbsolutePath().toString());
                    if (!cc.empty()) {
                        faceCascade = cc;
                    }
                }
            }
        } catch (Exception ignored) {
            // Contour + proportion OpenCV fallback does not require external XML.
        }
    }

    @Override
    public PoseLandmarks detectPose(Mat bgrImage) throws ModelInferenceException {
        if (bgrImage == null || bgrImage.empty()) {
            throw new ModelInferenceException("Cannot detect body landmarks on an empty image.");
        }

        if (onnxLoaded && ortSession != null) {
            try {
                PoseLandmarks onnxPose = detectWithOnnx(bgrImage);
                if (onnxPose != null && onnxPose.getLeftShoulder().getConfidence() >= confidenceThreshold
                        && onnxPose.getRightShoulder().getConfidence() >= confidenceThreshold
                        && onnxPose.getShoulderWidthPx() >= bgrImage.cols() * 0.08) {
                    return onnxPose;
                }
            } catch (Exception e) {
                // Fall through cleanly to OpenCV Vision Fallback while logging diagnostic message.
                statusMessage = "ONNX fallback used: " + e.getMessage();
            }
        }

        return detectWithOpenCvFallback(bgrImage);
    }

    private PoseLandmarks detectWithOnnx(Mat bgrImage) throws ImageValidationException, OrtException {
        boolean isNchw = inputShape.length == 4 && inputShape[1] == 3;
        int modelH = isNchw ? (int) inputShape[2] : (int) inputShape[1];
        int modelW = isNchw ? (int) inputShape[3] : (int) inputShape[2];
        int targetSize = Math.max(128, Math.min(modelH, modelW));

        ImageProcessor.LetterboxResult prep = imageProcessor.prepareLetterbox(bgrImage, targetSize);
        Mat rgb = prep.getRgbSquare();
        byte[] rgbBytes = new byte[targetSize * targetSize * 3];
        rgb.get(0, 0, rgbBytes);
        rgb.release();

        long[] tensorShape = isNchw
                ? new long[]{1, 3, targetSize, targetSize}
                : new long[]{1, targetSize, targetSize, 3};

        try (OnnxTensor inputTensor = createInputTensor(rgbBytes, targetSize, isNchw, tensorShape);
             OrtSession.Result result = ortSession.run(Collections.singletonMap(inputName, inputTensor))) {

            OnnxTensor outTensor = (OnnxTensor) result.get(0);
            FloatBuffer fb = outTensor.getFloatBuffer();
            float[] raw = new float[fb.remaining()];
            fb.get(raw);

            if (raw.length < 17 * 3) {
                return null;
            }

            LandmarkPoint nose = extractKeypoint(raw, IDX_NOSE, prep);
            LandmarkPoint leftEye = extractKeypoint(raw, IDX_LEFT_EYE, prep);
            LandmarkPoint rightEye = extractKeypoint(raw, IDX_RIGHT_EYE, prep);
            LandmarkPoint leftEar = extractKeypoint(raw, IDX_LEFT_EAR, prep);
            LandmarkPoint rightEar = extractKeypoint(raw, IDX_RIGHT_EAR, prep);
            LandmarkPoint leftShoulder = extractKeypoint(raw, IDX_LEFT_SHOULDER, prep);
            LandmarkPoint rightShoulder = extractKeypoint(raw, IDX_RIGHT_SHOULDER, prep);
            LandmarkPoint leftElbow = extractKeypoint(raw, IDX_LEFT_ELBOW, prep);
            LandmarkPoint rightElbow = extractKeypoint(raw, IDX_RIGHT_ELBOW, prep);
            LandmarkPoint leftWrist = extractKeypoint(raw, IDX_LEFT_WRIST, prep);
            LandmarkPoint rightWrist = extractKeypoint(raw, IDX_RIGHT_WRIST, prep);
            LandmarkPoint leftHip = extractKeypoint(raw, IDX_LEFT_HIP, prep);
            LandmarkPoint rightHip = extractKeypoint(raw, IDX_RIGHT_HIP, prep);
            LandmarkPoint leftKnee = extractKeypoint(raw, IDX_LEFT_KNEE, prep);
            LandmarkPoint rightKnee = extractKeypoint(raw, IDX_RIGHT_KNEE, prep);
            LandmarkPoint leftAnkle = extractKeypoint(raw, IDX_LEFT_ANKLE, prep);
            LandmarkPoint rightAnkle = extractKeypoint(raw, IDX_RIGHT_ANKLE, prep);

            // Estimate hips anatomically if upper-body portrait hides hips below frame.
            boolean hipsEstimated = false;
            double shoulderWidth = Math.max(24.0, leftShoulder.distanceTo(rightShoulder));
            if (leftHip.getConfidence() < confidenceThreshold || rightHip.getConfidence() < confidenceThreshold) {
                hipsEstimated = true;
                double sMidX = (leftShoulder.getX() + rightShoulder.getX()) / 2.0;
                double sMidY = (leftShoulder.getY() + rightShoulder.getY()) / 2.0;
                double estTorsoH = Math.min(bgrImage.rows() - sMidY - 8.0, shoulderWidth * 1.42);
                estTorsoH = Math.max(shoulderWidth * 0.95, estTorsoH);
                double halfHipW = shoulderWidth * 0.42;

                double leftSideX = Math.min(bgrImage.cols() - 1.0, sMidX + halfHipW);
                double rightSideX = Math.max(0.0, sMidX - halfHipW);
                if (leftShoulder.getX() < rightShoulder.getX()) {
                    double tmp = leftSideX;
                    leftSideX = rightSideX;
                    rightSideX = tmp;
                }
                double hipY = Math.min(bgrImage.rows() - 4.0, sMidY + estTorsoH);
                leftHip = new LandmarkPoint(leftSideX, hipY, 0.50);
                rightHip = new LandmarkPoint(rightSideX, hipY, 0.50);
            }

            LandmarkPoint neck = computeNeckPosition(nose, leftEye, rightEye, leftShoulder, rightShoulder, shoulderWidth);

            return new PoseLandmarks(
                    nose,
                    leftShoulder,
                    rightShoulder,
                    leftHip,
                    rightHip,
                    neck,
                    leftElbow,
                    rightElbow,
                    leftWrist,
                    rightWrist,
                    leftEar,
                    rightEar,
                    leftKnee,
                    rightKnee,
                    leftAnkle,
                    rightAnkle,
                    bgrImage.cols(),
                    bgrImage.rows(),
                    hipsEstimated,
                    "ONNX MoveNet SinglePose"
            );
        }
    }

    private OnnxTensor createInputTensor(byte[] rgbBytes, int size, boolean isNchw, long[] shape) throws OrtException {
        int pixels = size * size;
        if (inputType == OnnxJavaType.INT32) {
            int[] data = new int[pixels * 3];
            if (!isNchw) {
                for (int i = 0; i < data.length; i++) {
                    data[i] = rgbBytes[i] & 0xFF;
                }
            } else {
                for (int p = 0; p < pixels; p++) {
                    data[p] = rgbBytes[p * 3] & 0xFF;
                    data[pixels + p] = rgbBytes[p * 3 + 1] & 0xFF;
                    data[2 * pixels + p] = rgbBytes[p * 3 + 2] & 0xFF;
                }
            }
            return OnnxTensor.createTensor(ortEnv, IntBuffer.wrap(data), shape);
        } else if (inputType == OnnxJavaType.UINT8 || inputType == OnnxJavaType.INT8) {
            ByteBuffer bb = ByteBuffer.allocateDirect(rgbBytes.length);
            if (!isNchw) {
                bb.put(rgbBytes);
            } else {
                for (int c = 0; c < 3; c++) {
                    for (int p = 0; p < pixels; p++) {
                        bb.put(rgbBytes[p * 3 + c]);
                    }
                }
            }
            bb.rewind();
            return OnnxTensor.createTensor(ortEnv, bb, shape, inputType);
        } else {
            // FLOAT tensor: MoveNet TF2ONNX exports preserve [0..255] cast internally or [0..1];
            // Xenova MoveNet Lightning ONNX expects uint8/int32 or float32 [0..255].
            float[] data = new float[pixels * 3];
            if (!isNchw) {
                for (int i = 0; i < data.length; i++) {
                    data[i] = (rgbBytes[i] & 0xFF);
                }
            } else {
                for (int p = 0; p < pixels; p++) {
                    data[p] = (rgbBytes[p * 3] & 0xFF);
                    data[pixels + p] = (rgbBytes[p * 3 + 1] & 0xFF);
                    data[2 * pixels + p] = (rgbBytes[p * 3 + 2] & 0xFF);
                }
            }
            return OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(data), shape);
        }
    }

    private LandmarkPoint extractKeypoint(float[] raw, int index, ImageProcessor.LetterboxResult prep) {
        int base = index * 3;
        double yNorm = raw[base];
        double xNorm = raw[base + 1];
        double conf = raw[base + 2];
        double px = prep.unpadX(xNorm);
        double py = prep.unpadY(yNorm);
        return new LandmarkPoint(px, py, conf);
    }

    private LandmarkPoint computeNeckPosition(LandmarkPoint nose, LandmarkPoint leftEye, LandmarkPoint rightEye,
                                              LandmarkPoint leftShoulder, LandmarkPoint rightShoulder,
                                              double shoulderWidth) {
        double midX = (leftShoulder.getX() + rightShoulder.getX()) / 2.0;
        double midY = (leftShoulder.getY() + rightShoulder.getY()) / 2.0;

        if (nose.getConfidence() >= confidenceThreshold) {
            double neckX = midX + 0.18 * (nose.getX() - midX);
            double neckY = midY - Math.max(shoulderWidth * 0.14, Math.min(shoulderWidth * 0.25, (midY - nose.getY()) * 0.24));
            double conf = Math.min(1.0, (leftShoulder.getConfidence() + rightShoulder.getConfidence() + nose.getConfidence()) / 3.0);
            return new LandmarkPoint(neckX, Math.max(0.0, neckY), conf);
        }
        if (leftEye.getConfidence() >= confidenceThreshold && rightEye.getConfidence() >= confidenceThreshold) {
            double eyeMidY = (leftEye.getY() + rightEye.getY()) / 2.0;
            double neckY = midY - Math.max(shoulderWidth * 0.14, (midY - eyeMidY) * 0.20);
            return new LandmarkPoint(midX, Math.max(0.0, neckY), 0.72);
        }
        return new LandmarkPoint(midX, Math.max(0.0, midY - shoulderWidth * 0.16),
                (leftShoulder.getConfidence() + rightShoulder.getConfidence()) / 2.0);
    }

    /**
     * OpenCV computer-vision fallback using face detection (when available) + edge/foreground torso contour scanning.
     */
    private PoseLandmarks detectWithOpenCvFallback(Mat bgrImage) {
        int w = bgrImage.cols();
        int h = bgrImage.rows();

        Rect detectedFace = detectFaceWithCascade(bgrImage);
        if (detectedFace != null) {
            double faceCenterX = detectedFace.x + detectedFace.width * 0.5;
            double noseY = detectedFace.y + detectedFace.height * 0.58;
            double neckY = Math.min(h - 30.0, detectedFace.y + detectedFace.height * 1.18);
            double shoulderY = Math.min(h - 24.0, detectedFace.y + detectedFace.height * 1.48);
            double halfShoulder = Math.min(w * 0.44, detectedFace.width * 1.25);

            double leftShX = Math.min(w - 8.0, faceCenterX + halfShoulder);
            double rightShX = Math.max(8.0, faceCenterX - halfShoulder);
            double torsoH = Math.min(h - shoulderY - 8.0, halfShoulder * 2.0 * 1.38);
            double hipY = Math.min(h - 4.0, shoulderY + Math.max(40.0, torsoH));
            double halfHip = halfShoulder * 0.85;

            return new PoseLandmarks(
                    new LandmarkPoint(faceCenterX, noseY, 0.82),
                    new LandmarkPoint(leftShX, shoulderY, 0.78),
                    new LandmarkPoint(rightShX, shoulderY, 0.78),
                    new LandmarkPoint(Math.min(w - 8.0, faceCenterX + halfHip), hipY, 0.65),
                    new LandmarkPoint(Math.max(8.0, faceCenterX - halfHip), hipY, 0.65),
                    new LandmarkPoint(faceCenterX, neckY, 0.80),
                    w, h, true,
                    "OpenCV Face-Anchored Vision"
            );
        }

        // Pure contour + silhouette foreground scan fallback (no external files needed).
        Mat gray = new Mat();
        Mat blurred = new Mat();
        Mat edges = new Mat();
        try {
            Imgproc.cvtColor(bgrImage, gray, Imgproc.COLOR_BGR2GRAY);
            Imgproc.GaussianBlur(gray, blurred, new Size(7, 7), 1.5);
            Imgproc.Canny(blurred, edges, 35, 110);

            // Find upper-middle horizontal silhouette span around shoulder band (y ~ 25%..45% of image height).
            List<MatOfPoint> contours = new ArrayList<>();
            Mat hierarchy = new Mat();
            Imgproc.findContours(edges, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE);
            hierarchy.release();

            double minX = w * 0.24;
            double maxX = w * 0.76;
            double topY = h * 0.14;
            double bottomY = h * 0.88;

            double bestArea = 0;
            Rect bestRect = null;
            for (MatOfPoint mop : contours) {
                Rect r = Imgproc.boundingRect(mop);
                double area = r.width * (double) r.height;
                if (area > bestArea && r.width > w * 0.15 && r.height > h * 0.20) {
                    bestArea = area;
                    bestRect = r;
                }
                mop.release();
            }

            if (bestRect != null) {
                minX = Math.max(w * 0.08, bestRect.x + bestRect.width * 0.14);
                maxX = Math.min(w * 0.92, bestRect.x + bestRect.width * 0.86);
                topY = Math.max(h * 0.06, bestRect.y);
                bottomY = Math.min(h * 0.94, bestRect.y + bestRect.height);
            }

            double centerX = (minX + maxX) / 2.0;
            double bodySpanH = bottomY - topY;
            double shoulderY = topY + bodySpanH * 0.29;
            double neckY = topY + bodySpanH * 0.23;
            double noseY = topY + bodySpanH * 0.11;
            double hipY = Math.min(h - 6.0, shoulderY + (maxX - minX) * 1.28);
            double halfHip = (maxX - minX) * 0.42;

            return new PoseLandmarks(
                    new LandmarkPoint(centerX, noseY, 0.55),
                    new LandmarkPoint(maxX, shoulderY, 0.58),
                    new LandmarkPoint(minX, shoulderY, 0.58),
                    new LandmarkPoint(centerX + halfHip, hipY, 0.52),
                    new LandmarkPoint(centerX - halfHip, hipY, 0.52),
                    new LandmarkPoint(centerX, neckY, 0.60),
                    w, h, true,
                    "OpenCV Contour Vision Fallback"
            );
        } finally {
            gray.release();
            blurred.release();
            edges.release();
        }
    }

    private Rect detectFaceWithCascade(Mat bgrImage) {
        if (faceCascade == null || faceCascade.empty()) {
            return null;
        }
        Mat gray = new Mat();
        MatOfRect faces = new MatOfRect();
        try {
            Imgproc.cvtColor(bgrImage, gray, Imgproc.COLOR_BGR2GRAY);
            Imgproc.equalizeHist(gray, gray);
            faceCascade.detectMultiScale(gray, faces, 1.1, 3, 0,
                    new Size(Math.max(24, bgrImage.cols() * 0.07), Math.max(24, bgrImage.rows() * 0.07)),
                    new Size());
            Rect[] arr = faces.toArray();
            if (arr.length == 0) {
                return null;
            }
            Rect largest = arr[0];
            for (Rect r : arr) {
                if (r.width * r.height > largest.width * largest.height) {
                    largest = r;
                }
            }
            return largest;
        } finally {
            gray.release();
            faces.release();
        }
    }

    /**
     * Renders detected body landmarks, skeleton lines, and measurements cleanly onto a canvas Mat.
     */
    public void drawLandmarksOverlay(Mat canvas, PoseLandmarks pose) {
        if (canvas == null || canvas.empty() || pose == null) {
            return;
        }
        Scalar purple = new Scalar(246, 92, 139); // #8B5CF6 in BGR
        Scalar pink = new Scalar(153, 72, 236);   // #EC4899 in BGR
        Scalar cyan = new Scalar(248, 189, 56);   // #38BDF8 in BGR
        Scalar white = new Scalar(255, 255, 255);

        Point ls = toPoint(pose.getLeftShoulder());
        Point rs = toPoint(pose.getRightShoulder());
        Point lh = toPoint(pose.getLeftHip());
        Point rh = toPoint(pose.getRightHip());
        Point neck = toPoint(pose.getNeckPosition());
        Point sMid = toPoint(pose.getShoulderMidpoint());

        int lineThick = Math.max(2, canvas.cols() / 280);
        int radius = Math.max(5, canvas.cols() / 110);

        Imgproc.line(canvas, rs, ls, cyan, lineThick, Imgproc.LINE_AA);
        Imgproc.line(canvas, ls, lh, purple, lineThick, Imgproc.LINE_AA);
        Imgproc.line(canvas, rs, rh, purple, lineThick, Imgproc.LINE_AA);
        Imgproc.line(canvas, rh, lh, purple, lineThick, Imgproc.LINE_AA);
        Imgproc.line(canvas, sMid, neck, pink, lineThick, Imgproc.LINE_AA);

        drawJoint(canvas, ls, radius, cyan, white);
        drawJoint(canvas, rs, radius, cyan, white);
        drawJoint(canvas, lh, radius, purple, white);
        drawJoint(canvas, rh, radius, purple, white);
        drawJoint(canvas, neck, radius + 1, pink, white);

        if (pose.getLeftElbow() != null && pose.getLeftElbow().getConfidence() >= 0.18) {
            Point le = toPoint(pose.getLeftElbow());
            Imgproc.line(canvas, ls, le, cyan, Math.max(1, lineThick - 1), Imgproc.LINE_AA);
            drawJoint(canvas, le, Math.max(3, radius - 1), cyan, white);
            if (pose.getLeftWrist() != null && pose.getLeftWrist().getConfidence() >= 0.18) {
                Point lw = toPoint(pose.getLeftWrist());
                Imgproc.line(canvas, le, lw, pink, Math.max(1, lineThick - 1), Imgproc.LINE_AA);
                drawJoint(canvas, lw, Math.max(3, radius - 1), pink, white);
            }
        }
        if (pose.getRightElbow() != null && pose.getRightElbow().getConfidence() >= 0.18) {
            Point re = toPoint(pose.getRightElbow());
            Imgproc.line(canvas, rs, re, cyan, Math.max(1, lineThick - 1), Imgproc.LINE_AA);
            drawJoint(canvas, re, Math.max(3, radius - 1), cyan, white);
            if (pose.getRightWrist() != null && pose.getRightWrist().getConfidence() >= 0.18) {
                Point rw = toPoint(pose.getRightWrist());
                Imgproc.line(canvas, re, rw, pink, Math.max(1, lineThick - 1), Imgproc.LINE_AA);
                drawJoint(canvas, rw, Math.max(3, radius - 1), pink, white);
            }
        }
        if (pose.areKneesVisible()) {
            Point lk = toPoint(pose.getLeftKnee());
            Point rk = toPoint(pose.getRightKnee());
            Imgproc.line(canvas, lh, lk, purple, Math.max(1, lineThick - 1), Imgproc.LINE_AA);
            Imgproc.line(canvas, rh, rk, purple, Math.max(1, lineThick - 1), Imgproc.LINE_AA);
            drawJoint(canvas, lk, Math.max(3, radius - 1), purple, white);
            drawJoint(canvas, rk, Math.max(3, radius - 1), purple, white);
            if (pose.areAnklesVisible()) {
                Point la = toPoint(pose.getLeftAnkle());
                Point ra = toPoint(pose.getRightAnkle());
                Imgproc.line(canvas, lk, la, cyan, Math.max(1, lineThick - 1), Imgproc.LINE_AA);
                Imgproc.line(canvas, rk, ra, cyan, Math.max(1, lineThick - 1), Imgproc.LINE_AA);
                drawJoint(canvas, la, Math.max(3, radius - 1), cyan, white);
                drawJoint(canvas, ra, Math.max(3, radius - 1), cyan, white);
            }
        }

        String sideTag = pose.isBackFacing() ? "BACK" : "FRONT";
        String label = String.format("W: %.0fpx  Yaw: %.0f deg  [%s] Size: %s",
                pose.getShoulderWidthPx(), pose.getBodyYawDeg(), sideTag, pose.getRecommendedSize());
        double fontScale = Math.max(0.45, canvas.cols() / 1100.0);
        double labelX = Math.max(10, Math.min(canvas.cols() - 250, sMid.x - 105));
        double labelY = Math.max(24, neck.y - 16);
        Imgproc.rectangle(canvas, new Point(labelX - 6, labelY - 18), new Point(labelX + 250, labelY + 6),
                new Scalar(42, 23, 15), -1);
        Imgproc.putText(canvas, label, new Point(labelX, labelY), Imgproc.FONT_HERSHEY_SIMPLEX,
                fontScale, white, Math.max(1, lineThick - 1), Imgproc.LINE_AA);
    }

    private void drawJoint(Mat canvas, Point p, int radius, Scalar fill, Scalar border) {
        Imgproc.circle(canvas, p, radius + 2, border, -1, Imgproc.LINE_AA);
        Imgproc.circle(canvas, p, radius, fill, -1, Imgproc.LINE_AA);
    }

    private Point toPoint(LandmarkPoint pt) {
        return new Point(pt.getX(), pt.getY());
    }

    @Override
    public boolean isOnnxModelLoaded() {
        return onnxLoaded;
    }

    @Override
    public String getEngineStatus() {
        return statusMessage;
    }

    @Override
    public void close() {
        try {
            if (ortSession != null) {
                ortSession.close();
            }
        } catch (Exception ignored) {
            // Safe cleanup on shutdown.
        }
    }
}
