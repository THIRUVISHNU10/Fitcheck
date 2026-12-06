package controller;

import ar.Garment3DView;
import ar.OverlayRenderer.FitAdjustments;
import ar.OverlayRenderer.ViewSide;
import app.AppContext;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.FileChooser;
import model.Clothing;
import model.PoseLandmarks;
import model.SavedOutfit;
import org.opencv.core.Mat;
import util.DatabaseException;
import util.ImageFxConverter;
import util.ImageValidationException;
import util.ModelInferenceException;

import java.io.File;
import java.util.List;
import java.util.Optional;

/**
 * Modules 4 & 5 Controller: AI Body Landmark Detection + Dynamic AR Virtual Clothing Try-On + Comparison + PNG Export.
 */
public class TryOnStudioController {
    private final AppContext context;
    private final Runnable navigateToUpload;
    private final BorderPane root;

    private ImageView previewImageView;
    private ScrollPane previewScroll;
    private Label landmarkSummaryLabel;
    private Label landmarkDetailsLabel;
    private Label engineBadgeLabel;
    private Label selectedGarmentLabel;
    private Label statusLabel;

    private CheckBox showLandmarksCheck;
    private CheckBox mode3DCheck;
    private ComboBox<ViewSide> viewSideCombo;
    private Slider depthSlider;
    private Slider scaleSlider;
    private Slider offsetXSlider;
    private Slider offsetYSlider;
    private Slider tiltSlider;
    private Slider opacitySlider;
    private Slider zoomSlider;
    private Garment3DView garment3DView;

    private FlowPane garmentCardsPane;
    private String activeGenderFilter = "ALL";
    private String activeCategoryFilter = "ALL";
    private boolean comparisonMode = false;
    private boolean beforeAfterMode = false;

    private Mat pinnedOutfitAMat;
    private String pinnedOutfitALabel = "Outfit A";
    private Mat lastRenderedMat;

    public TryOnStudioController(AppContext context, Runnable navigateToUpload) {
        this.context = context;
        this.navigateToUpload = navigateToUpload;
        this.root = buildView();
        refreshCatalog();
    }

    public Parent getView() {
        return root;
    }

    public void onActivated() {
        refreshCatalog();
        if (context.getActivePhotoMat() != null && context.getActivePoseLandmarks() == null) {
            detectBodyLandmarks();
        } else {
            renderCurrentTryOn();
        }
    }

    private BorderPane buildView() {
        BorderPane pane = new BorderPane();
        pane.setPadding(new Insets(16));

        // Center Large AR Preview Workspace
        VBox centerCard = new VBox(12);
        centerCard.getStyleClass().add("card-panel");
        centerCard.setPadding(new Insets(14));

        HBox toolbar = new HBox(8);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        Button uploadJumpBtn = new Button("Upload / Replace Photo");
        uploadJumpBtn.getStyleClass().add("btn-secondary");
        uploadJumpBtn.setOnAction(e -> navigateToUpload.run());

        Button detectBtn = new Button("Detect Body Landmarks");
        detectBtn.getStyleClass().add("btn-primary-gradient");
        detectBtn.setOnAction(e -> detectBodyLandmarks());

        showLandmarksCheck = new CheckBox("Show AI Landmarks");
        showLandmarksCheck.setSelected(true);
        showLandmarksCheck.getStyleClass().add("modern-check");
        showLandmarksCheck.selectedProperty().addListener((o, ov, nv) -> renderCurrentTryOn());

        mode3DCheck = new CheckBox("3D Cloth Mesh");
        mode3DCheck.setSelected(true);
        mode3DCheck.getStyleClass().add("modern-check");
        mode3DCheck.selectedProperty().addListener((o, ov, nv) -> renderCurrentTryOn());

        viewSideCombo = new ComboBox<>();
        viewSideCombo.getItems().addAll(ViewSide.AUTO, ViewSide.FRONT, ViewSide.BACK);
        viewSideCombo.setValue(ViewSide.AUTO);
        viewSideCombo.valueProperty().addListener((o, ov, nv) -> renderCurrentTryOn());

        ToggleButton model3DBtn = new ToggleButton("3D Model");
        model3DBtn.getStyleClass().add("btn-toggle");
        model3DBtn.selectedProperty().addListener((o, ov, nv) -> {
            if (garment3DView != null) {
                garment3DView.setVisible(nv);
                garment3DView.setManaged(nv);
                if (nv && context.getActiveSelectedTop() != null) {
                    garment3DView.setGarment(context.getActiveSelectedTop());
                    garment3DView.syncWithPose(context.getActivePoseLandmarks());
                }
            }
        });

        Button pinABtn = new Button("Pin Outfit A");
        pinABtn.getStyleClass().add("btn-secondary");
        pinABtn.setOnAction(e -> pinCurrentAsOutfitA());

        ToggleButton compareOutfitsBtn = new ToggleButton("Compare A vs B");
        compareOutfitsBtn.getStyleClass().add("btn-toggle");
        compareOutfitsBtn.selectedProperty().addListener((o, ov, nv) -> {
            comparisonMode = nv;
            if (nv) {
                beforeAfterMode = false;
            }
            renderCurrentTryOn();
        });

        ToggleButton beforeAfterBtn = new ToggleButton("Before / After");
        beforeAfterBtn.getStyleClass().add("btn-toggle");
        beforeAfterBtn.selectedProperty().addListener((o, ov, nv) -> {
            beforeAfterMode = nv;
            if (nv) {
                comparisonMode = false;
                compareOutfitsBtn.setSelected(false);
            }
            renderCurrentTryOn();
        });

        Button savePngBtn = new Button("Save Outfit (PNG + DB)");
        savePngBtn.getStyleClass().add("btn-accent-pink");
        savePngBtn.setOnAction(e -> saveCurrentTryOn());

        toolbar.getChildren().addAll(uploadJumpBtn, detectBtn, showLandmarksCheck, mode3DCheck, viewSideCombo, model3DBtn,
                pinABtn, compareOutfitsBtn, beforeAfterBtn, savePngBtn);

        // Landmark Telemetry Bar
        HBox telemetryBar = new HBox(12);
        telemetryBar.getStyleClass().add("telemetry-bar");
        telemetryBar.setAlignment(Pos.CENTER_LEFT);
        telemetryBar.setPadding(new Insets(8, 12, 8, 12));

        engineBadgeLabel = new Label(context.getPoseDetector().isOnnxModelLoaded() ? "ONNX AI" : "OPENCV CV");
        engineBadgeLabel.getStyleClass().add("pill-accent");

        landmarkSummaryLabel = new Label("Upload a person's photo or select a garment to begin AR Virtual Try-On.");
        landmarkSummaryLabel.getStyleClass().add("telemetry-text");
        landmarkSummaryLabel.setWrapText(true);
        HBox.setHgrow(landmarkSummaryLabel, Priority.ALWAYS);

        telemetryBar.getChildren().addAll(engineBadgeLabel, landmarkSummaryLabel);

        // Large Photograph Preview Stage
        previewImageView = new ImageView();
        previewImageView.setPreserveRatio(true);
        previewImageView.setSmooth(true);
        previewImageView.setFitWidth(620);
        previewImageView.setFitHeight(520);

        StackPane previewContainer = new StackPane(previewImageView);
        previewContainer.getStyleClass().add("preview-stage");
        previewContainer.setAlignment(Pos.CENTER);

        previewScroll = new ScrollPane(previewContainer);
        previewScroll.setFitToWidth(true);
        previewScroll.setFitToHeight(true);
        previewScroll.getStyleClass().add("transparent-scroll");
        HBox.setHgrow(previewScroll, Priority.ALWAYS);

        garment3DView = new Garment3DView(250, 280);
        garment3DView.setVisible(false);
        garment3DView.setManaged(false);

        HBox stageRow = new HBox(12, previewScroll, garment3DView);
        VBox.setVgrow(stageRow, Priority.ALWAYS);

        // Bottom Zoom & Status Controls
        HBox bottomControls = new HBox(12);
        bottomControls.setAlignment(Pos.CENTER_LEFT);
        Label zoomLbl = new Label("Preview Zoom:");
        zoomLbl.getStyleClass().add("field-label");
        zoomSlider = new Slider(0.5, 2.2, 1.0);
        zoomSlider.setPrefWidth(180);
        zoomSlider.valueProperty().addListener((o, ov, nv) -> {
            double z = nv.doubleValue();
            previewImageView.setFitWidth(620 * z);
            previewImageView.setFitHeight(520 * z);
        });

        Button resetZoomBtn = new Button("Reset Zoom");
        resetZoomBtn.getStyleClass().add("btn-secondary-small");
        resetZoomBtn.setOnAction(e -> zoomSlider.setValue(1.0));

        Button exportAsBtn = new Button("Export PNG As...");
        exportAsBtn.getStyleClass().add("btn-secondary-small");
        exportAsBtn.setOnAction(e -> exportPngWithChooser());

        statusLabel = new Label();
        statusLabel.getStyleClass().add("muted-caption");
        HBox.setHgrow(statusLabel, Priority.ALWAYS);

        bottomControls.getChildren().addAll(zoomLbl, zoomSlider, resetZoomBtn, exportAsBtn, statusLabel);

        landmarkDetailsLabel = new Label("Landmarks: Waiting for photo...");
        landmarkDetailsLabel.getStyleClass().add("muted-caption");
        landmarkDetailsLabel.setWrapText(true);

        centerCard.getChildren().addAll(toolbar, telemetryBar, stageRow, landmarkDetailsLabel, bottomControls);
        pane.setCenter(centerCard);

        // Right Outfit Selection & AR Fitting Panel
        VBox rightPanel = new VBox(12);
        rightPanel.getStyleClass().add("card-panel");
        rightPanel.setPrefWidth(360);
        rightPanel.setPadding(new Insets(16));
        BorderPane.setMargin(rightPanel, new Insets(0, 0, 0, 14));

        Label rightTitle = new Label("Outfit Selection Panel");
        rightTitle.getStyleClass().add("card-title");

        selectedGarmentLabel = new Label("Active Garment: None selected");
        selectedGarmentLabel.getStyleClass().add("pill-subtle");
        selectedGarmentLabel.setWrapText(true);

        HBox genderRow = new HBox(6);
        ToggleGroup genderGroup = new ToggleGroup();
        genderRow.getChildren().addAll(
                createGenderChip("All Wear", "ALL", genderGroup, true),
                createGenderChip("Men", "MEN", genderGroup, false),
                createGenderChip("Ladies", "LADIES", genderGroup, false)
        );

        FlowPane filterRow = new FlowPane(6, 6);
        ToggleGroup filterGroup = new ToggleGroup();
        filterRow.getChildren().addAll(
                createFilterChip("All", "ALL", filterGroup, true),
                createFilterChip("T-Shirts", "TSHIRT", filterGroup, false),
                createFilterChip("Shirts", "SHIRT", filterGroup, false),
                createFilterChip("Jackets", "JACKET", filterGroup, false),
                createFilterChip("Dresses", "DRESS", filterGroup, false),
                createFilterChip("Pants", "TROUSERS", filterGroup, false)
        );

        garmentCardsPane = new FlowPane(10, 10);
        garmentCardsPane.setPrefWrapLength(320);
        ScrollPane cardsScroll = new ScrollPane(garmentCardsPane);
        cardsScroll.setFitToWidth(true);
        cardsScroll.setPrefHeight(300);
        cardsScroll.getStyleClass().add("transparent-scroll");
        VBox.setVgrow(cardsScroll, Priority.ALWAYS);

        // Dynamic AR Fit Fine-Tuning Sliders
        VBox adjustBox = new VBox(6);
        adjustBox.getStyleClass().add("subpanel");
        adjustBox.setPadding(new Insets(10));

        Label adjTitle = new Label("AR Fit & Proportion Tuning");
        adjTitle.getStyleClass().add("field-label");

        scaleSlider = createFitSlider(0.75, 1.35, 1.00);
        depthSlider = createFitSlider(0.2, 1.6, 1.05);
        offsetXSlider = createFitSlider(-0.25, 0.25, 0.0);
        offsetYSlider = createFitSlider(-0.25, 0.25, 0.0);
        tiltSlider = createFitSlider(-20.0, 20.0, 0.0);
        opacitySlider = createFitSlider(0.55, 1.0, 1.0);

        Button resetFitBtn = new Button("Reset Fit & Remove Garment");
        resetFitBtn.getStyleClass().add("btn-secondary-small");
        resetFitBtn.setMaxWidth(Double.MAX_VALUE);
        resetFitBtn.setOnAction(e -> {
            scaleSlider.setValue(1.0);
            depthSlider.setValue(1.05);
            offsetXSlider.setValue(0.0);
            offsetYSlider.setValue(0.0);
            tiltSlider.setValue(0.0);
            opacitySlider.setValue(1.0);
            context.setActiveSelectedTop(null);
            selectedGarmentLabel.setText("Active Garment: None selected");
            renderCurrentTryOn();
        });

        adjustBox.getChildren().addAll(
                adjTitle,
                sliderRow("Width Scale", scaleSlider),
                sliderRow("3D Curve Depth", depthSlider),
                sliderRow("Vertical Shift", offsetYSlider),
                sliderRow("Horizontal Shift", offsetXSlider),
                sliderRow("Tilt Angle", tiltSlider),
                sliderRow("Fabric Opacity", opacitySlider),
                resetFitBtn
        );

        rightPanel.getChildren().addAll(rightTitle, selectedGarmentLabel, genderRow, filterRow, cardsScroll, adjustBox);
        pane.setRight(rightPanel);

        return pane;
    }

    private ToggleButton createGenderChip(String title, String code, ToggleGroup group, boolean selected) {
        ToggleButton tb = new ToggleButton(title);
        tb.setToggleGroup(group);
        tb.setSelected(selected);
        tb.getStyleClass().add("filter-chip");
        tb.setOnAction(e -> {
            activeGenderFilter = code;
            refreshCatalog();
        });
        return tb;
    }

    private ToggleButton createFilterChip(String title, String code, ToggleGroup group, boolean selected) {
        ToggleButton tb = new ToggleButton(title);
        tb.setToggleGroup(group);
        tb.setSelected(selected);
        tb.getStyleClass().add("filter-chip");
        tb.setOnAction(e -> {
            activeCategoryFilter = code;
            refreshCatalog();
        });
        return tb;
    }

    private Slider createFitSlider(double min, double max, double val) {
        Slider s = new Slider(min, max, val);
        s.valueProperty().addListener((o, ov, nv) -> renderCurrentTryOn());
        HBox.setHgrow(s, Priority.ALWAYS);
        return s;
    }

    private HBox sliderRow(String labelText, Slider slider) {
        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER_LEFT);
        Label l = new Label(labelText);
        l.getStyleClass().add("muted-caption");
        l.setPrefWidth(100);
        row.getChildren().addAll(l, slider);
        return row;
    }

    public void refreshCatalog() {
        garmentCardsPane.getChildren().clear();
        try {
            int userId = context.getAuthenticationService().getCurrentUser() != null
                    ? context.getAuthenticationService().getCurrentUser().getId() : 1;
            List<Clothing> all = context.getWardrobeService().getAllClothing(userId);
            for (Clothing item : all) {
                if (!"ALL".equals(activeGenderFilter) && !item.getGender().equalsIgnoreCase(activeGenderFilter)) {
                    continue;
                }
                if (!"ALL".equals(activeCategoryFilter) && !item.getTypeCode().equalsIgnoreCase(activeCategoryFilter)) {
                    continue;
                }
                garmentCardsPane.getChildren().add(buildGarmentCard(item));
            }
        } catch (DatabaseException ex) {
            statusLabel.setText("Error loading garments: " + ex.getMessage());
        }
    }

    private VBox buildGarmentCard(Clothing item) {
        VBox card = new VBox(6);
        card.getStyleClass().add("garment-card");
        if (context.getActiveSelectedTop() != null && context.getActiveSelectedTop().getId() == item.getId()) {
            card.getStyleClass().add("garment-card-selected");
        }
        card.setPrefWidth(152);
        card.setPadding(new Insets(10));
        card.setAlignment(Pos.TOP_CENTER);

        ImageView thumb = new ImageView(ImageFxConverter.loadFxImage(item.getImagePath(), item.isResourceAsset()));
        thumb.setFitWidth(112);
        thumb.setFitHeight(112);
        thumb.setPreserveRatio(true);

        Label nameLbl = new Label(item.getName());
        nameLbl.getStyleClass().add("garment-name");
        nameLbl.setWrapText(true);
        nameLbl.setMaxWidth(134);

        HBox metaRow = new HBox(6);
        metaRow.setAlignment(Pos.CENTER_LEFT);
        Circle dot = new Circle(5, parseColorSafe(item.getColorHex()));
        Label catLbl = new Label(item.getCategoryDisplayName() + " • " + item.getOccasion());
        catLbl.getStyleClass().add("garment-meta");
        metaRow.getChildren().addAll(dot, catLbl);

        Button tryBtn = new Button("Try On");
        tryBtn.getStyleClass().add("btn-secondary-small");
        tryBtn.setMaxWidth(Double.MAX_VALUE);
        tryBtn.setOnAction(e -> selectGarment(item));

        card.setOnMouseClicked(e -> selectGarment(item));
        card.getChildren().addAll(thumb, nameLbl, metaRow, tryBtn);
        return card;
    }

    public void selectGarment(Clothing item) {
        context.setActiveSelectedTop(item);
        selectedGarmentLabel.setText("Active: " + item.describeGarment());
        if (garment3DView != null) {
            garment3DView.setGarment(item);
        }
        refreshCatalog();
        if (context.getActivePhotoMat() != null && context.getActivePoseLandmarks() == null) {
            detectBodyLandmarks();
        } else {
            renderCurrentTryOn();
        }
    }

    public void detectBodyLandmarks() {
        Mat photo = context.getActivePhotoMat();
        if (photo == null || photo.empty()) {
            statusLabel.setText("No photograph loaded. Click 'Upload / Replace Photo' first.");
            return;
        }
        try {
            PoseLandmarks pose = context.getPoseDetector().detectPose(photo);
            context.setActivePoseLandmarks(pose);
            landmarkSummaryLabel.setText(pose.formatDimensionsSummary());
            landmarkDetailsLabel.setText(String.format(
                    "Engine: %s | L-Shoulder: %s | R-Shoulder: %s | Neck: %s | L-Hip: %s | R-Hip: %s",
                    pose.getDetectionMethod(),
                    pose.getLeftShoulder(), pose.getRightShoulder(), pose.getNeckPosition(),
                    pose.getLeftHip(), pose.getRightHip()
            ));
            statusLabel.setText("Body landmarks detected cleanly (" + String.format("%.0f%%", pose.getOverallConfidence() * 100) + " confidence).");
            renderCurrentTryOn();
        } catch (ModelInferenceException ex) {
            statusLabel.setText("Pose detection error: " + ex.getMessage());
        }
    }

    public void renderCurrentTryOn() {
        Mat photo = context.getActivePhotoMat();
        if (photo == null || photo.empty()) {
            previewImageView.setImage(null);
            return;
        }
        PoseLandmarks pose = context.getActivePoseLandmarks();
        Clothing garment = context.getActiveSelectedTop();
        if (garment3DView != null && garment3DView.isVisible()) {
            garment3DView.setGarment(garment);
            garment3DView.setTuning(scaleSlider.getValue(), depthSlider.getValue());
            garment3DView.syncWithPose(pose);
        }
        FitAdjustments adj = new FitAdjustments(
                scaleSlider.getValue(),
                offsetXSlider.getValue(),
                offsetYSlider.getValue(),
                tiltSlider.getValue(),
                opacitySlider.getValue(),
                showLandmarksCheck.isSelected(),
                mode3DCheck.isSelected(),
                depthSlider.getValue(),
                viewSideCombo.getValue()
        );

        try {
            Mat rendered = context.getClothingOverlay().renderOverlay(photo, pose, garment, adj);
            if (lastRenderedMat != null) {
                lastRenderedMat.release();
            }
            lastRenderedMat = rendered;

            Mat displayMat = rendered;
            boolean tempDisplay = false;

            if (beforeAfterMode) {
                String labelB = garment != null ? garment.getName() : "Try-On View";
                displayMat = context.getClothingOverlay().createSideBySideComparison(photo, rendered, "Before (Original)", "After (" + labelB + ")");
                tempDisplay = true;
            } else if (comparisonMode && pinnedOutfitAMat != null && !pinnedOutfitAMat.empty()) {
                String labelB = garment != null ? garment.getName() : "Current Outfit B";
                displayMat = context.getClothingOverlay().createSideBySideComparison(pinnedOutfitAMat, rendered,
                        "A: " + pinnedOutfitALabel, "B: " + labelB);
                tempDisplay = true;
            }

            Image fx = ImageFxConverter.matToFxImage(displayMat);
            previewImageView.setImage(fx);
            if (tempDisplay) {
                displayMat.release();
            }
        } catch (ImageValidationException ex) {
            statusLabel.setText("Overlay render error: " + ex.getMessage());
        }
    }

    private void pinCurrentAsOutfitA() {
        if (lastRenderedMat == null || lastRenderedMat.empty()) {
            statusLabel.setText("Render an outfit on a photo before pinning as Outfit A.");
            return;
        }
        if (pinnedOutfitAMat != null) {
            pinnedOutfitAMat.release();
        }
        pinnedOutfitAMat = lastRenderedMat.clone();
        Clothing g = context.getActiveSelectedTop();
        pinnedOutfitALabel = g != null ? g.getName() : "Original Look";
        statusLabel.setText("Pinned '" + pinnedOutfitALabel + "' as Outfit A. Select another item & toggle 'Compare A vs B'!");
    }

    private void saveCurrentTryOn() {
        Mat photo = context.getActivePhotoMat();
        if (photo == null || lastRenderedMat == null || lastRenderedMat.empty()) {
            statusLabel.setText("Upload a photo and try on a garment before saving.");
            return;
        }
        if (context.getAuthenticationService().getCurrentUser() == null) {
            return;
        }
        Clothing garment = context.getActiveSelectedTop();
        String defaultTitle = (garment != null ? garment.getName() : "Custom") + " Try-On";
        TextInputDialog dialog = new TextInputDialog(defaultTitle);
        dialog.setTitle("Save Virtual Try-On Outfit");
        dialog.setHeaderText("Save high-resolution PNG & store in Saved Outfits database");
        dialog.setContentText("Outfit Look Name:");

        Optional<String> result = dialog.showAndWait();
        if (result.isPresent()) {
            try {
                // Save clean output without landmark skeleton lines for portfolio-ready image.
                Mat cleanSave = context.getClothingOverlay().renderOverlay(
                        photo,
                        context.getActivePoseLandmarks(),
                        garment,
                        new FitAdjustments(scaleSlider.getValue(), offsetXSlider.getValue(),
                                offsetYSlider.getValue(), tiltSlider.getValue(), opacitySlider.getValue(),
                                false, mode3DCheck.isSelected(), depthSlider.getValue(), viewSideCombo.getValue())
                );
                SavedOutfit saved = context.getTryOnExportService().saveTryOnResult(
                        context.getAuthenticationService().getCurrentUser().getId(),
                        result.get(),
                        garment,
                        context.getActivePoseLandmarks(),
                        photo,
                        cleanSave,
                        "Generated in FitMirror AR Studio"
                );
                cleanSave.release();
                statusLabel.setText("Saved '" + saved.getOutfitName() + "' -> " + saved.getAfterImagePath());
            } catch (ImageValidationException | DatabaseException ex) {
                statusLabel.setText("Failed to save outfit: " + ex.getMessage());
            }
        }
    }

    private void exportPngWithChooser() {
        if (lastRenderedMat == null || lastRenderedMat.empty()) {
            statusLabel.setText("No rendered image to export.");
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export Virtual Try-On Result as PNG");
        chooser.setInitialFileName("fitmirror_tryon.png");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PNG Image (*.png)", "*.png"));
        File out = chooser.showSaveDialog(root.getScene() != null ? root.getScene().getWindow() : null);
        if (out != null) {
            try {
                context.getTryOnExportService().exportSinglePng(lastRenderedMat, out.toPath());
                statusLabel.setText("Exported PNG to " + out.getAbsolutePath());
            } catch (ImageValidationException ex) {
                statusLabel.setText("Export failed: " + ex.getMessage());
            }
        }
    }

    private Color parseColorSafe(String hex) {
        try {
            return Color.web(hex);
        } catch (Exception e) {
            return Color.web("#8B5CF6");
        }
    }
}
