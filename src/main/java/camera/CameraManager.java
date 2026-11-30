package camera;

import ai.ImageProcessor;
import org.opencv.core.Core;
import org.opencv.core.Mat;
import org.opencv.videoio.VideoCapture;
import org.opencv.videoio.Videoio;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;

/**
 * Manages live laptop webcam capture using OpenCV VideoCapture on a dedicated background thread.
 */
public class CameraManager implements AutoCloseable {
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final ReentrantLock frameLock = new ReentrantLock();

    private VideoCapture capture;
    private ScheduledExecutorService executor;
    private Mat latestFrame;
    private boolean mirrorHorizontal = true;

    public CameraManager() {
        ImageProcessor.ensureOpenCvLoaded();
    }

    public boolean startCamera(int cameraIndex, int targetFps,
                               Consumer<Mat> onFrameCallback,
                               Consumer<String> onStatusCallback) {
        stopCamera();

        VideoCapture vc = new VideoCapture();
        boolean opened = vc.open(cameraIndex, Videoio.CAP_DSHOW);
        if (!opened) {
            opened = vc.open(cameraIndex, Videoio.CAP_ANY);
        }
        if (!opened || !vc.isOpened()) {
            vc.release();
            if (onStatusCallback != null) {
                onStatusCallback.accept("No accessible webcam found at device index " + cameraIndex
                        + ". Use Photo Upload Try-On or connect a camera.");
            }
            return false;
        }

        vc.set(Videoio.CAP_PROP_FRAME_WIDTH, 640);
        vc.set(Videoio.CAP_PROP_FRAME_HEIGHT, 480);

        this.capture = vc;
        this.running.set(true);

        int fps = Math.max(5, Math.min(30, targetFps));
        long periodMs = Math.max(33L, 1000L / fps);

        this.executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "FitMirror-Webcam-Thread");
            t.setDaemon(true);
            return t;
        });

        if (onStatusCallback != null) {
            onStatusCallback.accept("Live Camera Active (Device #" + cameraIndex + ")");
        }

        executor.scheduleAtFixedRate(() -> {
            if (!running.get() || capture == null || !capture.isOpened()) {
                return;
            }
            Mat frame = new Mat();
            try {
                if (capture.read(frame) && !frame.empty()) {
                    if (mirrorHorizontal) {
                        Core.flip(frame, frame, 1);
                    }
                    frameLock.lock();
                    try {
                        if (latestFrame != null) {
                            latestFrame.release();
                        }
                        latestFrame = frame.clone();
                    } finally {
                        frameLock.unlock();
                    }
                    if (onFrameCallback != null) {
                        onFrameCallback.accept(frame);
                    }
                }
            } catch (Exception e) {
                if (onStatusCallback != null) {
                    onStatusCallback.accept("Camera frame error: " + e.getMessage());
                }
            } finally {
                frame.release();
            }
        }, 0, periodMs, TimeUnit.MILLISECONDS);

        return true;
    }

    public Mat captureSnapshot() {
        frameLock.lock();
        try {
            if (latestFrame == null || latestFrame.empty()) {
                return null;
            }
            return latestFrame.clone();
        } finally {
            frameLock.unlock();
        }
    }

    public void setMirrorHorizontal(boolean mirrorHorizontal) {
        this.mirrorHorizontal = mirrorHorizontal;
    }

    public boolean isMirrorHorizontal() {
        return mirrorHorizontal;
    }

    public boolean isRunning() {
        return running.get();
    }

    public synchronized void stopCamera() {
        running.set(false);
        if (executor != null) {
            executor.shutdownNow();
            try {
                executor.awaitTermination(500, TimeUnit.MILLISECONDS);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            executor = null;
        }
        if (capture != null) {
            capture.release();
            capture = null;
        }
        frameLock.lock();
        try {
            if (latestFrame != null) {
                latestFrame.release();
                latestFrame = null;
            }
        } finally {
            frameLock.unlock();
        }
    }

    @Override
    public void close() {
        stopCamera();
    }
}
