package controller;

import ar.Garment3DView;
import ar.OverlayRenderer.FitAdjustments;
import ar.OverlayRenderer.ViewSide;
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
import javafx.scene.control.Slider;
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
 * Module 6 Controller: Real-Time Webcam Feed, Live Pose Estimation, 3D Volumetric AR Try-On Overlay,
 * Interactive Pose-Synced 3D Garment Mesh Preview, and Snapshot Capture.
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
    private ComboBox<String> genderFilterCombo;
    private ComboBox<Clothing> garmentCombo;
    private ComboBox<ViewSide> viewSideCombo;
    private CheckBox arOverlayCheck;
    private CheckBox mode3DCheck;
    private CheckBox landmarkCheck;
    private CheckBox mirrorCheck;
    private Slider depthSlider;
    private Slider fitScaleSlider;
    private Garment3DView garment3DView;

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

        Label title = new Label("Live Webcam 3D AR Mirror");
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

        HBox optionsBar = new HBox(12);
        optionsBar.setAlignment(Pos.CENTER_LEFT);
        optionsBar.getStyleClass().add("telemetry-bar");
        optionsBar.setPadding(new Insets(8, 12, 8, 12));

        genderFilterCombo = new ComboBox<>();
        genderFilterCombo.getItems().addAll("All", "Men", "Ladies");
        genderFilterCombo.setValue("All");
        genderFilterCombo.valueProperty().addListener((o, ov, nv) -> reloadGarmentChoices());

        garmentCombo = new ComboBox<>();
        garmentCombo.setPromptText("Select Garment for Live 3D AR");
        garmentCombo.setPrefWidth(220);
        garmentCombo.valueProperty().addListener((o, ov, nv) -> {
            if (nv != null && garment3DView != null) {
                garment3DView.setGarment(nv);
            }
        });

        arOverlayCheck = new CheckBox("Live AR Try-On");
        arOverlayCheck.setSelected(true);
        arOverlayCheck.getStyleClass().add("modern-check");

        mode3DCheck = new CheckBox("3D Cloth Mesh");
        mode3DCheck.setSelected(true);
        mode3DCheck.getStyleClass().add("modern-check");

        landmarkCheck = new CheckBox("Pose Skeleton");
        landmarkCheck.setSelected(true);
        landmarkCheck.getStyleClass().add("modern-check");

        mirrorCheck = new CheckBox("Mirror");
        mirrorCheck.setSelected(true);
        mirrorCheck.getStyleClass().add("modern-check");
        mirrorCheck.selectedProperty().addListener((o, ov, nv) -> context.getCameraManager().setMirrorHorizontal(nv));

        viewSideCombo = new ComboBox<>();
        viewSideCombo.getItems().addAll(ViewSide.AUTO, ViewSide.FRONT, ViewSide.BACK);
        viewSideCombo.setValue(ViewSide.AUTO);

        optionsBar.getChildren().addAll(new Label("Collection:"), genderFilterCombo,
                new Label("Garment:"), garmentCombo,
                new Label("Side:"), viewSideCombo,
                arOverlayCheck, mode3DCheck, landmarkCheck, mirrorCheck);

        statusLabel = new Label("Camera is idle. Click 'Start Camera' for real-time 3D AR Try-On (cylindrical torso wrap, yaw perspective, arm follow & 3D shading).");
        statusLabel.getStyleClass().add("info-banner");
        statusLabel.setWrapText(true);

        // Main horizontal split: Live Camera feed on left + Live 3D Mesh Inspector & Controls on right
        HBox liveWorkspace = new HBox(14);
        VBox.setVgrow(liveWorkspace, Priority.ALWAYS);

        cameraView = new ImageView();
        cameraView.setPreserveRatio(true);
        cameraView.setFitWidth(700);
        cameraView.setFitHeight(480);

        StackPane feedStage = new StackPane(cameraView);
        feedStage.getStyleClass().add("preview-stage");
        feedStage.setMinHeight(440);

        ScrollPane stageScroll = new ScrollPane(feedStage);
        stageScroll.setFitToWidth(true);
        stageScroll.setFitToHeight(true);
        stageScroll.getStyleClass().add("transparent-scroll");
        HBox.setHgrow(stageScroll, Priority.ALWAYS);

        VBox right3DPanel = new VBox(12);
        right3DPanel.setPrefWidth(270);
        right3DPanel.setMinWidth(250);

        garment3DView = new Garment3DView(250, 260);

        VBox tuningBox = new VBox(8);
        tuningBox.getStyleClass().add("subpanel");
        tuningBox.setPadding(new Insets(10));

        Label tuneLbl = new Label("Live 3D Fit Tuning");
        tuneLbl.getStyleClass().add("field-label");

        depthSlider = new Slider(0.3, 1.6, 1.1);
        fitScaleSlider = new Slider(0.80, 1.30, 1.0);
        depthSlider.valueProperty().addListener((o, ov, nv) -> garment3DView.setTuning(fitScaleSlider.getValue(), nv.doubleValue()));
        fitScaleSlider.valueProperty().addListener((o, ov, nv) -> garment3DView.setTuning(nv.doubleValue(), depthSlider.getValue()));

        tuningBox.getChildren().addAll(
                tuneLbl,
                new Label("3D Depth & Shading"),
                depthSlider,
                new Label("Garment Width Scale"),
                fitScaleSlider
        );

        right3DPanel.getChildren().addAll(garment3DView, tuningBox);
        liveWorkspace.getChildren().addAll(stageScroll, right3DPanel);

        telemetryLabel = new Label("Live 3D Telemetry: Ready");
        telemetryLabel.getStyleClass().add("muted-caption");

        card.getChildren().addAll(controls, optionsBar, statusLabel, liveWorkspace, telemetryLabel);
        pane.setCenter(card);
        return pane;
    }

    private void reloadGarmentChoices() {
        try {
            int uid = context.getAuthenticationService().getCurrentUser() != null
                    ? context.getAuthenticationService().getCurrentUser().getId() : 1;
            List<Clothing> items = context.getWardrobeService().getAllClothing(uid);
            String gf = genderFilterCombo != null && genderFilterCombo.getValue() != null
                    ? genderFilterCombo.getValue().toUpperCase() : "ALL";
            if (!"ALL".equals(gf)) {
                items = items.stream().filter(c -> gf.equalsIgnoreCase(c.getGender())).toList();
            }
            Clothing prev = garmentCombo.getValue();
            garmentCombo.getItems().setAll(items);
            if (prev != null && items.stream().anyMatch(c -> c.getId() == prev.getId())) {
                garmentCombo.setValue(prev);
            } else if (!items.isEmpty()) {
                garmentCombo.setValue(items.get(0));
            }
            if (garmentCombo.getValue() != null) {
                garment3DView.setGarment(garmentCombo.getValue());
            }
        } catch (DatabaseException ex) {
            statusLabel.setText("Could not load garments: " + ex.getMessage());
        }
    }

    private void startCamera() {
        int idx = deviceCombo.getValue() != null ? deviceCombo.getValue() : 0;
        latestCameraPose = null;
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
            PoseLandmarks detected = context.getPoseDetector().detectPose(working);
            latestCameraPose = PoseLandmarks.smooth(latestCameraPose, detected, 0.72);

            Mat output = working;
            boolean renderedSeparate = false;
            Clothing selected = garmentCombo.getValue();
            if (arOverlayCheck.isSelected() && latestCameraPose != null) {
                FitAdjustments liveAdj = new FitAdjustments(
                        fitScaleSlider.getValue(),
                        0.0,
                        0.0,
                        0.0,
                        1.0,
                        landmarkCheck.isSelected(),
                        mode3DCheck.isSelected(),
                        depthSlider.getValue(),
                        viewSideCombo.getValue()
                );
                output = context.getClothingOverlay().renderOverlay(
                        working,
                        latestCameraPose,
                        selected,
                        liveAdj
                );
                renderedSeparate = true;
            }

            Image fxImage = ImageFxConverter.matToFxImage(output);
            PoseLandmarks snapPose = latestCameraPose;
            Platform.runLater(() -> {
                cameraView.setImage(fxImage);
                if (snapPose != null) {
                    garment3DView.syncWithPose(snapPose);
                    telemetryLabel.setText("Live 3D Telemetry: " + snapPose.formatDimensionsSummary()
                            + " [" + snapPose.getDetectionMethod() + "]");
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
