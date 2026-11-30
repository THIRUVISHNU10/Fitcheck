package util;

import javafx.embed.swing.SwingFXUtils;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.MatOfByte;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.imgproc.Imgproc;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * High-speed conversion utilities between OpenCV Mat, JavaFX Image, and BufferedImage.
 */
public final class ImageFxConverter {

    private ImageFxConverter() {
    }

    /**
     * Converts a 3-channel BGR or 4-channel BGRA OpenCV Mat directly into a JavaFX WritableImage.
     */
    public static Image matToFxImage(Mat mat) {
        if (mat == null || mat.empty()) {
            return null;
        }
        Mat bgra = new Mat();
        try {
            if (mat.channels() == 4) {
                mat.copyTo(bgra);
            } else if (mat.channels() == 3) {
                Imgproc.cvtColor(mat, bgra, Imgproc.COLOR_BGR2BGRA);
            } else if (mat.channels() == 1) {
                Imgproc.cvtColor(mat, bgra, Imgproc.COLOR_GRAY2BGRA);
            } else {
                mat.convertTo(bgra, CvType.CV_8UC4);
            }

            int width = bgra.cols();
            int height = bgra.rows();
            byte[] buffer = new byte[width * height * 4];
            bgra.get(0, 0, buffer);

            WritableImage writableImage = new WritableImage(width, height);
            PixelWriter writer = writableImage.getPixelWriter();
            writer.setPixels(0, 0, width, height, PixelFormat.getByteBgraInstance(), buffer, 0, width * 4);
            return writableImage;
        } finally {
            bgra.release();
        }
    }

    /**
     * Loads a classpath resource PNG/JPG image into an OpenCV Mat preserving alpha channel if present.
     */
    public static Mat loadMatFromResource(String resourcePath) throws ImageValidationException {
        try (InputStream in = ImageFxConverter.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                throw new ImageValidationException("Resource image not found: " + resourcePath);
            }
            byte[] bytes = in.readAllBytes();
            MatOfByte mob = new MatOfByte(bytes);
            try {
                Mat decoded = Imgcodecs.imdecode(mob, Imgcodecs.IMREAD_UNCHANGED);
                if (decoded.empty()) {
                    throw new ImageValidationException("Failed to decode image resource: " + resourcePath);
                }
                return decoded;
            } finally {
                mob.release();
            }
        } catch (IOException e) {
            throw new ImageValidationException("Error reading image resource: " + resourcePath, e);
        }
    }

    /**
     * Loads a classpath or filesystem image as a JavaFX Image.
     */
    public static Image loadFxImage(String pathOrResource, boolean isResource) {
        try {
            if (isResource) {
                try (InputStream in = ImageFxConverter.class.getResourceAsStream(pathOrResource)) {
                    if (in != null) {
                        return new Image(in);
                    }
                }
            } else {
                Path file = Path.of(pathOrResource);
                if (Files.exists(file)) {
                    try (InputStream in = Files.newInputStream(file)) {
                        return new Image(in);
                    }
                }
            }
        } catch (IOException ignored) {
            // Return null so UI card can display clean fallback placeholder.
        }
        return null;
    }

    /**
     * Saves an OpenCV Mat cleanly as a PNG file.
     */
    public static void saveMatAsPng(Mat mat, Path destination) throws ImageValidationException {
        if (mat == null || mat.empty()) {
            throw new ImageValidationException("Cannot save an empty image.");
        }
        try {
            if (destination.getParent() != null) {
                Files.createDirectories(destination.getParent());
            }
            boolean ok = Imgcodecs.imwrite(destination.toAbsolutePath().toString(), mat);
            if (!ok) {
                // Fallback via BufferedImage + ImageIO in case non-ASCII path affects OpenCV imwrite on Windows.
                BufferedImage buffered = matToBufferedImage(mat);
                ImageIO.write(buffered, "png", destination.toFile());
            }
        } catch (IOException e) {
            throw new ImageValidationException("Failed to save PNG image to " + destination, e);
        }
    }

    public static BufferedImage matToBufferedImage(Mat mat) {
        if (mat.channels() == 4) {
            Mat rgba = new Mat();
            Imgproc.cvtColor(mat, rgba, Imgproc.COLOR_BGRA2RGBA);
            try {
                BufferedImage img = new BufferedImage(rgba.cols(), rgba.rows(), BufferedImage.TYPE_4BYTE_ABGR);
                // Convert via JavaFX WritableImage for exact byte order safety.
                Image fx = matToFxImage(mat);
                return SwingFXUtils.fromFXImage(fx, img);
            } finally {
                rgba.release();
            }
        }
        Mat rgb = new Mat();
        try {
            if (mat.channels() == 3) {
                Imgproc.cvtColor(mat, rgb, Imgproc.COLOR_BGR2RGB);
            } else {
                Imgproc.cvtColor(mat, rgb, Imgproc.COLOR_GRAY2RGB);
            }
            byte[] data = new byte[rgb.cols() * rgb.rows() * 3];
            rgb.get(0, 0, data);
            BufferedImage image = new BufferedImage(rgb.cols(), rgb.rows(), BufferedImage.TYPE_3BYTE_BGR);
            // Convert RGB buffer to BGR for TYPE_3BYTE_BGR or set RGB directly.
            int idx = 0;
            for (int y = 0; y < rgb.rows(); y++) {
                for (int x = 0; x < rgb.cols(); x++) {
                    int r = data[idx++] & 0xFF;
                    int g = data[idx++] & 0xFF;
                    int b = data[idx++] & 0xFF;
                    image.setRGB(x, y, (r << 16) | (g << 8) | b);
                }
            }
            return image;
        } finally {
            rgb.release();
        }
    }

    public static Mat bytesToMat(byte[] encodedBytes) throws ImageValidationException {
        MatOfByte mob = new MatOfByte(encodedBytes);
        try {
            Mat mat = Imgcodecs.imdecode(mob, Imgcodecs.IMREAD_UNCHANGED);
            if (mat.empty()) {
                throw new ImageValidationException("Encoded bytes could not be decoded into an image.");
            }
            return mat;
        } finally {
            mob.release();
        }
    }

    public static Image bytesToFxImage(byte[] encodedBytes) {
        return new Image(new ByteArrayInputStream(encodedBytes));
    }
}
