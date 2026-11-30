package ai;

import nu.pattern.OpenCV;
import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.MatOfByte;
import org.opencv.core.Rect;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.imgproc.Imgproc;
import util.ImageValidationException;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Pure Java OpenCV image validator, cropper, resizer, and neural-network preprocessor.
 */
public class ImageProcessor {
    private static final AtomicBoolean OPENCV_LOADED = new AtomicBoolean(false);
    private static final long MAX_FILE_BYTES = 25L * 1024L * 1024L;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png");

    /**
     * Value object retaining aspect-ratio-preserving letterbox padding parameters.
     */
    public static class LetterboxResult {
        private final Mat rgbSquare;
        private final int originalWidth;
        private final int originalHeight;
        private final int targetSize;
        private final double scale;
        private final int padX;
        private final int padY;

        public LetterboxResult(Mat rgbSquare, int originalWidth, int originalHeight,
                               int targetSize, double scale, int padX, int padY) {
            this.rgbSquare = rgbSquare;
            this.originalWidth = originalWidth;
            this.originalHeight = originalHeight;
            this.targetSize = targetSize;
            this.scale = scale;
            this.padX = padX;
            this.padY = padY;
        }

        public Mat getRgbSquare() {
            return rgbSquare;
        }

        public int getOriginalWidth() {
            return originalWidth;
        }

        public int getOriginalHeight() {
            return originalHeight;
        }

        public int getTargetSize() {
            return targetSize;
        }

        public double getScale() {
            return scale;
        }

        public int getPadX() {
            return padX;
        }

        public int getPadY() {
            return padY;
        }

        public double unpadX(double normalizedX) {
            double px = (normalizedX * targetSize - padX) / scale;
            return Math.max(0.0, Math.min(originalWidth - 1.0, px));
        }

        public double unpadY(double normalizedY) {
            double py = (normalizedY * targetSize - padY) / scale;
            return Math.max(0.0, Math.min(originalHeight - 1.0, py));
        }
    }

    public ImageProcessor() {
        ensureOpenCvLoaded();
    }

    public static void ensureOpenCvLoaded() {
        if (OPENCV_LOADED.compareAndSet(false, true)) {
            OpenCV.loadLocally();
        }
    }

    /**
     * Validates image extension, file size, magic bytes, and decodes via OpenCV.
     */
    public Mat loadAndValidateImage(File file) throws ImageValidationException {
        if (file == null) {
            throw new ImageValidationException("No image file was selected.");
        }
        if (!file.exists() || !file.isFile() || !file.canRead()) {
            throw new ImageValidationException("Selected file does not exist or is unreadable: " + file.getName());
        }
        long length = file.length();
        if (length == 0) {
            throw new ImageValidationException("Selected image file is empty (0 bytes).");
        }
        if (length > MAX_FILE_BYTES) {
            throw new ImageValidationException("Image file exceeds the 25 MB upload limit.");
        }

        String ext = getExtension(file.getName());
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new ImageValidationException("Unsupported format '." + ext + "'. Only JPG, JPEG, and PNG images are allowed.");
        }

        verifyMagicHeader(file.toPath(), ext);

        try {
            byte[] rawBytes = Files.readAllBytes(file.toPath());
            MatOfByte mob = new MatOfByte(rawBytes);
            try {
                Mat mat = Imgcodecs.imdecode(mob, Imgcodecs.IMREAD_COLOR);
                if (mat.empty() || mat.cols() < 32 || mat.rows() < 32) {
                    throw new ImageValidationException("Image dimensions are too small or file is corrupted.");
                }
                return mat;
            } finally {
                mob.release();
            }
        } catch (IOException e) {
            throw new ImageValidationException("Failed to read uploaded image bytes.", e);
        }
    }

    /**
     * Loads a transparent PNG garment image with 4-channel BGRA alpha preserved.
     */
    public Mat loadGarmentWithAlpha(String pathOrResource, boolean isResource) throws ImageValidationException {
        ensureOpenCvLoaded();
        Mat mat;
        if (isResource) {
            try (InputStream in = ImageProcessor.class.getResourceAsStream(pathOrResource)) {
                if (in == null) {
                    throw new ImageValidationException("Garment resource missing: " + pathOrResource);
                }
                byte[] bytes = in.readAllBytes();
                MatOfByte mob = new MatOfByte(bytes);
                try {
                    mat = Imgcodecs.imdecode(mob, Imgcodecs.IMREAD_UNCHANGED);
                } finally {
                    mob.release();
                }
            } catch (IOException e) {
                throw new ImageValidationException("Failed to read garment resource: " + pathOrResource, e);
            }
        } else {
            try {
                byte[] bytes = Files.readAllBytes(Path.of(pathOrResource));
                MatOfByte mob = new MatOfByte(bytes);
                try {
                    mat = Imgcodecs.imdecode(mob, Imgcodecs.IMREAD_UNCHANGED);
                } finally {
                    mob.release();
                }
            } catch (IOException e) {
                throw new ImageValidationException("Failed to read garment file: " + pathOrResource, e);
            }
        }

        if (mat == null || mat.empty()) {
            throw new ImageValidationException("Decoded garment image is empty: " + pathOrResource);
        }

        if (mat.channels() == 3) {
            Mat bgra = new Mat();
            Imgproc.cvtColor(mat, bgra, Imgproc.COLOR_BGR2BGRA);
            mat.release();
            return bgra;
        }
        return mat;
    }

    /**
     * Crops a rectangular region safely clamped inside image bounds.
     */
    public Mat cropImage(Mat source, int x, int y, int width, int height) throws ImageValidationException {
        if (source == null || source.empty()) {
            throw new ImageValidationException("Cannot crop an empty image.");
        }
        int safeX = Math.max(0, Math.min(x, source.cols() - 1));
        int safeY = Math.max(0, Math.min(y, source.rows() - 1));
        int safeW = Math.max(16, Math.min(width, source.cols() - safeX));
        int safeH = Math.max(16, Math.min(height, source.rows() - safeY));

        Rect roi = new Rect(safeX, safeY, safeW, safeH);
        return new Mat(source, roi).clone();
    }

    /**
     * Resizes image to exact pixel dimensions using quality-appropriate OpenCV interpolation.
     */
    public Mat resizeImage(Mat source, int targetWidth, int targetHeight) throws ImageValidationException {
        if (source == null || source.empty()) {
            throw new ImageValidationException("Cannot resize an empty image.");
        }
        if (targetWidth < 32 || targetHeight < 32 || targetWidth > 4096 || targetHeight > 4096) {
            throw new ImageValidationException("Resize dimensions must be between 32 and 4096 pixels.");
        }
        int interpolation = (targetWidth < source.cols() || targetHeight < source.rows())
                ? Imgproc.INTER_AREA
                : Imgproc.INTER_LINEAR;
        Mat resized = new Mat();
        Imgproc.resize(source, resized, new Size(targetWidth, targetHeight), 0, 0, interpolation);
        return resized;
    }

    /**
     * Scales an image down while keeping aspect ratio if its larger side exceeds maxDimension.
     */
    public Mat resizeKeepAspect(Mat source, int maxDimension) {
        if (source == null || source.empty()) {
            return source;
        }
        int w = source.cols();
        int h = source.rows();
        int maxSide = Math.max(w, h);
        if (maxSide <= maxDimension) {
            return source.clone();
        }
        double ratio = (double) maxDimension / maxSide;
        int newW = Math.max(32, (int) Math.round(w * ratio));
        int newH = Math.max(32, (int) Math.round(h * ratio));
        Mat resized = new Mat();
        Imgproc.resize(source, resized, new Size(newW, newH), 0, 0, Imgproc.INTER_AREA);
        return resized;
    }

    /**
     * Produces a square RGB letterbox Mat suitable for MoveNet ONNX pose inference without aspect distortion.
     */
    public LetterboxResult prepareLetterbox(Mat bgrImage, int targetSize) throws ImageValidationException {
        if (bgrImage == null || bgrImage.empty()) {
            throw new ImageValidationException("Input image for pose preprocessing is empty.");
        }
        int origW = bgrImage.cols();
        int origH = bgrImage.rows();
        double scale = Math.min((double) targetSize / origW, (double) targetSize / origH);
        int scaledW = Math.max(1, (int) Math.round(origW * scale));
        int scaledH = Math.max(1, (int) Math.round(origH * scale));
        int padX = (targetSize - scaledW) / 2;
        int padY = (targetSize - scaledH) / 2;

        Mat resized = new Mat();
        Mat rgb = new Mat();
        try {
            Imgproc.resize(bgrImage, resized, new Size(scaledW, scaledH), 0, 0,
                    scale < 1.0 ? Imgproc.INTER_AREA : Imgproc.INTER_LINEAR);
            if (resized.channels() == 4) {
                Imgproc.cvtColor(resized, rgb, Imgproc.COLOR_BGRA2RGB);
            } else if (resized.channels() == 3) {
                Imgproc.cvtColor(resized, rgb, Imgproc.COLOR_BGR2RGB);
            } else {
                Imgproc.cvtColor(resized, rgb, Imgproc.COLOR_GRAY2RGB);
            }

            Mat square = new Mat(targetSize, targetSize, CvType.CV_8UC3, new Scalar(0, 0, 0));
            Rect dstRoi = new Rect(padX, padY, scaledW, scaledH);
            Mat submat = new Mat(square, dstRoi);
            try {
                rgb.copyTo(submat);
            } finally {
                submat.release();
            }
            return new LetterboxResult(square, origW, origH, targetSize, scale, padX, padY);
        } finally {
            resized.release();
            rgb.release();
        }
    }

    private void verifyMagicHeader(Path path, String ext) throws ImageValidationException {
        byte[] header = new byte[8];
        try (InputStream in = Files.newInputStream(path)) {
            int read = in.read(header);
            if (read < 4) {
                throw new ImageValidationException("File is too short to be a valid image.");
            }
            boolean isJpeg = (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF;
            boolean isPng = read >= 8
                    && (header[0] & 0xFF) == 0x89
                    && header[1] == 0x50 && header[2] == 0x4E && header[3] == 0x47
                    && header[4] == 0x0D && header[5] == 0x0A && header[6] == 0x1A && header[7] == 0x0A;

            if ((ext.equals("jpg") || ext.equals("jpeg")) && !isJpeg) {
                throw new ImageValidationException("File signature does not match a valid JPEG image.");
            }
            if (ext.equals("png") && !isPng) {
                throw new ImageValidationException("File signature does not match a valid PNG image.");
            }
        } catch (IOException e) {
            throw new ImageValidationException("Unable to verify image header.", e);
        }
    }

    private String getExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public static void releaseQuietly(Mat mat) {
        if (mat != null) {
            mat.release();
        }
    }
}
