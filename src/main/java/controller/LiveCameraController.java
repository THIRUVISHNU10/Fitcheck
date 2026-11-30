package controller;

import ar.OverlayRenderer.FitAdjustments;
import app.AppContext;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import model.Clothing;
import model.PoseLandmarks;
import org.opencv.core.Mat;
import util.DatabaseException;
import util.ImageFxConverter;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Module 6 Controller: Real-Time Webcam Feed, Live Pose Estimation, AR Try-On Overlay, and Snapshot Capture.
 */
public class LiveCameraController {
    private final AppContext context;
    private final Runnable navigateToTryOn;
    private final Runnable navigateToPhotoUpload;
    private final BorderPane root;

    private ImageView cameraView;
    private Label statusLabel;
    private Label telemetryLabel;
    private ComboBox<Integer> deviceCombo;
    private ComboBox<Clothing> garmentCombo;
    private CheckBox arOverlayCheck;
    private CheckBox landmarkCheck;
    private CheckBox mirrorCheck;

    private final AtomicBoolean frameBusy = new AtomicBoolean(false);
    private final AtomicInteger frameCounter = new AtomicInteger(0);
    private volatile PoseLandmarks latestCameraPose;

    public LiveCameraController(AppContext context, Runnable navigateToTryOn, Runnable navigateToPhotoUpload) {
        this.context = context;
        this.navigateToTryOn = navigateToTryOn;
        this.navigateToPhotoUpload = navigateToPhotoUpload;
        this.root = buildView();
    }

    public Parent getView() {
        return root;
    }

    public void onActivated() {
        reloadGarmentChoices();
    }

    public void onDeactivated() {
        stopCamera();
    }

    private BorderPane buildView() {
        BorderPane pane = new BorderPane();
        pane.setPadding(new Insets(18));

        VBox card = new VBox(12);
        card.getStyleClass().add("card-panel");
        card.setPadding(new Insets(16));

        HBox controls = new HBox(10);
        controls.setAlignment(Pos.CENTER_LEFT);

        Label title = new Label("Live Webcam AR Mirror");
        title.getStyleClass().add("card-title");

        deviceCombo = new ComboBox<>();
        deviceCombo.getItems().addAll(0, 1, 2);
        deviceCombo.setValue(context.getConfig().getDefaultCameraIndex());

        Button startBtn = new Button("Start Camera");
        startBtn.getStyleClass().add("btn-primary-gradient");
        startBtn.setOnAction(e -> startCamera());

        Button stopBtn = new Button("Stop Camera");
        stopBtn.getStyleClass().add("btn-outline-danger");
        stopBtn.setOnAction(e -> stopCamera());

        Button captureBtn = new Button("Capture & Open in Try-On Studio");
        captureBtn.getStyleClass().add("btn-accent-pink");
        captureBtn.setOnAction(e -> captureToTryOn());

        Button photoModeBtn = new Button("Switch to Photo Try-On");
        photoModeBtn.getStyleClass().add("btn-secondary");
        photoModeBtn.setOnAction(e -> {
            stopCamera();
            navigateToPhotoUpload.run();
        });

        controls.getChildren().addAll(title, new Label("Cam:"), deviceCombo, startBtn, stopBtn, captureBtn, photoModeBtn);

        HBox optionsBar = new HBox(14);
        optionsBar.setAlignment(Pos.CENTER_LEFT);
        optionsBar.getStyleClass().add("telemetry-bar");
        optionsBar.setPadding(new Insets(8, 12, 8, 12));

        garmentCombo = new ComboBox<>();
        garmentCombo.setPromptText("Select Garment for Live AR");
        garmentCombo.setPrefWidth(240);

        arOverlayCheck = new CheckBox("Live AR Clothing Overlay");
        arOverlayCheck.setSelected(true);
        arOverlayCheck.getStyleClass().add("modern-check");

        landmarkCheck = new CheckBox("Show Pose Skeleton");
        landmarkCheck.setSelected(true);
        landmarkCheck.getStyleClass().add("modern-check");

        mirrorCheck = new CheckBox("Mirror Feed");
        mirrorCheck.setSelected(true);
        mirrorCheck.getStyleClass().add("modern-check");
        mirrorCheck.selectedProperty().addListener((o, ov, nv) -> context.getCameraManager().setMirrorHorizontal(nv));

        optionsBar.getChildren().addAll(new Label("Live Garment:"), garmentCombo, arOverlayCheck, landmarkCheck, mirrorCheck);

        statusLabel = new Label("Camera is idle. Click 'Start Camera' to launch OpenCV VideoCapture, or use Photo Try-On as primary mode.");
        statusLabel.getStyleClass().add("info-banner");
        statusLabel.setWrapText(true);

        cameraView = new ImageView();
        cameraView.setPreserveRatio(true);
        cameraView.setFitWidth(780);
        cameraView.setFitHeight(500);

        StackPane feedStage = new StackPane(cameraView);
        feedStage.getStyleClass().add("preview-stage");
        feedStage.setMinHeight(460);
        VBox.setVgrow(feedStage, Priority.ALWAYS);

        telemetryLabel = new Label("Live Telemetry: Ready");
        telemetryLabel.getStyleClass().add("muted-caption");

        ScrollPane stageScroll = new ScrollPane(feedStage);
        stageScroll.setFitToWidth(true);
        stageScroll.setFitToHeight(true);
        stageScroll.getStyleClass().add("transparent-scroll");
        VBox.setVgrow(stageScroll, Priority.ALWAYS);

        card.getChildren().addAll(controls, optionsBar, statusLabel, stageScroll, telemetryLabel);
        pane.setCenter(card);
        return pane;
    }

    private void reloadGarmentChoices() {
        try {
            int uid = context.getAuthenticationService().getCurrentUser() != null
                    ? context.getAuthenticationService().getCurrentUser().getId() : 1;
            List<Clothing> tops = context.getWardrobeService().getUpperBodyClothing(uid);
            Clothing prev = garmentCombo.getValue();
            garmentCombo.getItems().setAll(tops);
            if (prev != null && tops.stream().anyMatch(c -> c.getId() == prev.getId())) {
                garmentCombo.setValue(prev);
            } else if (!tops.isEmpty()) {
                garmentCombo.setValue(tops.get(0));
            }
        } catch (DatabaseException ex) {
            statusLabel.setText("Could not load garments: " + ex.getMessage());
        }
    }

    private void startCamera() {
        int idx = deviceCombo.getValue() != null ? deviceCombo.getValue() : 0;
        context.getCameraManager().setMirrorHorizontal(mirrorCheck.isSelected());
        boolean started = context.getCameraManager().startCamera(
                idx,
                context.getConfig().getCameraTargetFps(),
                this::processIncomingFrame,
                msg -> Platform.runLater(() -> statusLabel.setText(msg))
        );
        if (!started) {
            statusLabel.getStyleClass().removeAll("info-banner");
            statusLabel.getStyleClass().add("error-banner");
        } else {
            statusLabel.getStyleClass().removeAll("error-banner");
            statusLabel.getStyleClass().add("info-banner");
        }
    }

    public void stopCamera() {
        context.getCameraManager().stopCamera();
        frameBusy.set(false);
    }

    private void processIncomingFrame(Mat rawFrame) {
        if (!frameBusy.compareAndSet(false, true)) {
            return;
        }
        Mat working = rawFrame.clone();
        try {
            int tick = frameCounter.incrementAndGet();
            int interval = Math.max(1, context.getConfig().getCameraPoseIntervalFrames());
            if (tick % interval == 0 || latestCameraPose == null) {
                latestCameraPose = context.getPoseDetector().detectPose(working);
            }

            Mat output = working;
            boolean renderedSeparate = false;
            Clothing selected = garmentCombo.getValue();
            if (arOverlayCheck.isSelected() && latestCameraPose != null) {
                output = context.getClothingOverlay().renderOverlay(
                        working,
                        latestCameraPose,
                        selected,
                        FitAdjustments.defaults(landmarkCheck.isSelected())
                );
                renderedSeparate = true;
            }

            Image fxImage = ImageFxConverter.matToFxImage(output);
            PoseLandmarks snapPose = latestCameraPose;
            Platform.runLater(() -> {
                cameraView.setImage(fxImage);
                if (snapPose != null) {
                    telemetryLabel.setText("Live Telemetry: " + snapPose.formatDimensionsSummary() + " [" + snapPose.getDetectionMethod() + "]");
                }
            });

            if (renderedSeparate) {
                output.release();
            }
        } catch (Exception e) {
            Platform.runLater(() -> telemetryLabel.setText("Live processing note: " + e.getMessage()));
        } finally {
            working.release();
            frameBusy.set(false);
        }
    }

    private void captureToTryOn() {
        Mat snapshot = context.getCameraManager().captureSnapshot();
        if (snapshot == null || snapshot.empty()) {
            statusLabel.setText("Start the camera first to capture a live frame.");
            return;
        }
        context.setActivePhoto(snapshot, "Webcam Capture");
        if (garmentCombo.getValue() != null) {
            context.setActiveSelectedTop(garmentCombo.getValue());
        }
        snapshot.release();
        stopCamera();
        navigateToTryOn.run();
    }
}
