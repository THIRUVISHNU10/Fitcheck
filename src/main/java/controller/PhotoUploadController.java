package controller;

import app.AppContext;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.image.Image;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import org.opencv.core.Mat;
import util.AssetGenerator;
import util.ImageFxConverter;
import util.ImageValidationException;

import java.io.File;

/**
 * Module 3 Controller: Photograph Upload, Format Validation, Interactive Crop, Resize, and Replacement.
 */
public class PhotoUploadController {
    private final AppContext context;
    private final Runnable navigateToTryOn;
    private final BorderPane root;

    private Mat workingMat;
    private Image workingFxImage;
    private String workingLabel = "No photo selected";

    private Canvas previewCanvas;
    private Label metaLabel;
    private Label statusBanner;

    private Spinner<Integer> cropXSpinner;
    private Spinner<Integer> cropYSpinner;
    private Spinner<Integer> cropWSpinner;
    private Spinner<Integer> cropHSpinner;
    private Spinner<Integer> resizeWSpinner;
    private Spinner<Integer> resizeHSpinner;

    private double dragStartX;
    private double dragStartY;
    private double drawScale = 1.0;
    private double drawOffsetX = 0.0;
    private double drawOffsetY = 0.0;

    public PhotoUploadController(AppContext context, Runnable navigateToTryOn) {
        this.context = context;
        this.navigateToTryOn = navigateToTryOn;
        this.root = buildView();
        syncFromActiveContext();
    }

    public Parent getView() {
        return root;
    }

    public void syncFromActiveContext() {
        Mat active = context.getActivePhotoMat();
        if (active != null && !active.empty()) {
            setWorkingMat(active.clone(), context.getActivePhotoLabel());
        }
    }

    private BorderPane buildView() {
        BorderPane pane = new BorderPane();
        pane.setPadding(new Insets(18));

        // Left/Center Photo Canvas & Drop Zone
        VBox previewCard = new VBox(12);
        previewCard.getStyleClass().add("card-panel");
        previewCard.setPadding(new Insets(16));

        HBox topActions = new HBox(10);
        topActions.setAlignment(Pos.CENTER_LEFT);
        Label heading = new Label("Upload & Prepare Your Photograph");
        heading.getStyleClass().add("card-title");

        Button uploadBtn = new Button("Choose Photo (JPG / PNG)");
        uploadBtn.getStyleClass().add("btn-primary-gradient");
        uploadBtn.setOnAction(e -> openPhotoChooser());

        Button sampleBtn = new Button("Load Studio Sample Photo");
        sampleBtn.getStyleClass().add("btn-secondary");
        sampleBtn.setOnAction(e -> loadSamplePhoto());

        Button sendBtn = new Button("Detect Landmarks & Try On →");
        sendBtn.getStyleClass().add("btn-accent-pink");
        sendBtn.setOnAction(e -> applyToTryOnStudio());

        topActions.getChildren().addAll(heading, uploadBtn, sampleBtn, sendBtn);

        metaLabel = new Label("Drag & drop a JPG/JPEG/PNG photo below, or click 'Choose Photo'. Tip: Drag directly on the image to draw a crop box.");
        metaLabel.getStyleClass().add("muted-caption");
        metaLabel.setWrapText(true);

        statusBanner = new Label();
        statusBanner.getStyleClass().add("info-banner");
        statusBanner.setVisible(false);
        statusBanner.setManaged(false);
        statusBanner.setWrapText(true);

        StackPane canvasHolder = new StackPane();
        canvasHolder.getStyleClass().add("preview-stage");
        canvasHolder.setMinHeight(460);
        VBox.setVgrow(canvasHolder, Priority.ALWAYS);

        previewCanvas = new Canvas(680, 500);
        setupCanvasMouseCrop();
        canvasHolder.getChildren().add(previewCanvas);

        canvasHolder.widthProperty().addListener((o, ov, nv) -> {
            previewCanvas.setWidth(Math.max(320, nv.doubleValue() - 20));
            redrawCanvas();
        });
        canvasHolder.heightProperty().addListener((o, ov, nv) -> {
            previewCanvas.setHeight(Math.max(300, nv.doubleValue() - 20));
            redrawCanvas();
        });

        // Drag and Drop Support
        canvasHolder.setOnDragOver(event -> {
            if (event.getDragboard().hasFiles()) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });
        canvasHolder.setOnDragDropped(event -> {
            Dragboard db = event.getDragboard();
            if (db.hasFiles() && !db.getFiles().isEmpty()) {
                loadFile(db.getFiles().get(0));
                event.setDropCompleted(true);
            } else {
                event.setDropCompleted(false);
            }
            event.consume();
        });

        previewCard.getChildren().addAll(topActions, metaLabel, statusBanner, canvasHolder);
        pane.setCenter(previewCard);

        // Right Crop & Resize Tools Panel
        VBox toolsPanel = new VBox(16);
        toolsPanel.getStyleClass().add("card-panel");
        toolsPanel.setPrefWidth(320);
        toolsPanel.setPadding(new Insets(18));
        BorderPane.setMargin(toolsPanel, new Insets(0, 0, 0, 16));

        Label toolsTitle = new Label("Crop & Resize Controls");
        toolsTitle.getStyleClass().add("card-title");

        cropXSpinner = createIntSpinner(0, 4096, 0);
        cropYSpinner = createIntSpinner(0, 4096, 0);
        cropWSpinner = createIntSpinner(32, 4096, 500);
        cropHSpinner = createIntSpinner(32, 4096, 650);

        cropXSpinner.valueProperty().addListener((o, ov, nv) -> redrawCanvas());
        cropYSpinner.valueProperty().addListener((o, ov, nv) -> redrawCanvas());
        cropWSpinner.valueProperty().addListener((o, ov, nv) -> redrawCanvas());
        cropHSpinner.valueProperty().addListener((o, ov, nv) -> redrawCanvas());

        Button cropBtn = new Button("Apply Crop Region");
        cropBtn.getStyleClass().add("btn-secondary");
        cropBtn.setMaxWidth(Double.MAX_VALUE);
        cropBtn.setOnAction(e -> applyCrop());

        resizeWSpinner = createIntSpinner(64, 4096, 720);
        resizeHSpinner = createIntSpinner(64, 4096, 960);

        Button resizeBtn = new Button("Apply Resize Dimensions");
        resizeBtn.getStyleClass().add("btn-secondary");
        resizeBtn.setMaxWidth(Double.MAX_VALUE);
        resizeBtn.setOnAction(e -> applyResize());

        Button autoFitBtn = new Button("Auto-Normalize (Max 960px)");
        autoFitBtn.getStyleClass().add("btn-secondary");
        autoFitBtn.setMaxWidth(Double.MAX_VALUE);
        autoFitBtn.setOnAction(e -> applyAutoNormalize());

        Button replaceBtn = new Button("Replace Photo");
        replaceBtn.getStyleClass().add("btn-outline-danger");
        replaceBtn.setMaxWidth(Double.MAX_VALUE);
        replaceBtn.setOnAction(e -> openPhotoChooser());

        toolsPanel.getChildren().addAll(
                toolsTitle,
                new Label("Crop Origin (X, Y px)"),
                new HBox(8, cropXSpinner, cropYSpinner),
                new Label("Crop Size (Width × Height px)"),
                new HBox(8, cropWSpinner, cropHSpinner),
                cropBtn,
                new Label("Resize Target (Width × Height px)"),
                new HBox(8, resizeWSpinner, resizeHSpinner),
                resizeBtn,
                autoFitBtn,
                replaceBtn
        );

        ScrollPane rightScroll = new ScrollPane(toolsPanel);
        rightScroll.setFitToWidth(true);
        rightScroll.getStyleClass().add("transparent-scroll");
        pane.setRight(rightScroll);

        return pane;
    }

    private Spinner<Integer> createIntSpinner(int min, int max, int initial) {
        Spinner<Integer> sp = new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(min, max, initial, 10));
        sp.setEditable(true);
        sp.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(sp, Priority.ALWAYS);
        return sp;
    }

    private void openPhotoChooser() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select Person Photograph (JPG, JPEG, PNG)");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Supported Images (*.jpg, *.jpeg, *.png)", "*.jpg", "*.jpeg", "*.png")
        );
        File selected = chooser.showOpenDialog(root.getScene() != null ? root.getScene().getWindow() : null);
        if (selected != null) {
            loadFile(selected);
        }
    }

    public void loadFile(File file) {
        try {
            Mat loaded = context.getImageProcessor().loadAndValidateImage(file);
            Mat normalized = context.getImageProcessor().resizeKeepAspect(loaded, 1280);
            loaded.release();
            setWorkingMat(normalized, file.getName());
            context.setActivePhoto(normalized, file.getName());
            showStatus("Validated & loaded '" + file.getName() + "' (" + normalized.cols() + "×" + normalized.rows() + " px).", false);
        } catch (ImageValidationException ex) {
            showStatus(ex.getMessage(), true);
        }
    }

    private void loadSamplePhoto() {
        try {
            AssetGenerator.ensureBundledAssetsPresent();
            Mat sample = ImageFxConverter.loadMatFromResource("/images/sample_person.png");
            setWorkingMat(sample, "Studio Sample Portrait");
            context.setActivePhoto(sample, "Studio Sample Portrait");
            showStatus("Loaded bundled studio portrait (" + sample.cols() + "×" + sample.rows() + " px).", false);
        } catch (Exception ex) {
            showStatus("Unable to load sample portrait: " + ex.getMessage(), true);
        }
    }

    private void setWorkingMat(Mat mat, String label) {
        if (this.workingMat != null && this.workingMat != mat) {
            this.workingMat.release();
        }
        this.workingMat = mat;
        this.workingLabel = label;
        this.workingFxImage = ImageFxConverter.matToFxImage(mat);

        int w = mat.cols();
        int h = mat.rows();
        cropXSpinner.getValueFactory().setValue(0);
        cropYSpinner.getValueFactory().setValue(0);
        cropWSpinner.getValueFactory().setValue(w);
        cropHSpinner.getValueFactory().setValue(h);
        resizeWSpinner.getValueFactory().setValue(w);
        resizeHSpinner.getValueFactory().setValue(h);

        metaLabel.setText(String.format("Photo: %s  |  Resolution: %d × %d px  |  Drag on preview to adjust crop area.",
                label, w, h));
        redrawCanvas();
    }

    private void applyCrop() {
        if (workingMat == null || workingMat.empty()) {
            showStatus("Upload a photograph before cropping.", true);
            return;
        }
        try {
            Mat cropped = context.getImageProcessor().cropImage(
                    workingMat,
                    cropXSpinner.getValue(),
                    cropYSpinner.getValue(),
                    cropWSpinner.getValue(),
                    cropHSpinner.getValue()
            );
            setWorkingMat(cropped, workingLabel + " (Cropped)");
            context.setActivePhoto(cropped, workingLabel);
            showStatus("Cropped photo to " + cropped.cols() + "×" + cropped.rows() + " px.", false);
        } catch (ImageValidationException ex) {
            showStatus(ex.getMessage(), true);
        }
    }

    private void applyResize() {
        if (workingMat == null || workingMat.empty()) {
            showStatus("Upload a photograph before resizing.", true);
            return;
        }
        try {
            Mat resized = context.getImageProcessor().resizeImage(
                    workingMat,
                    resizeWSpinner.getValue(),
                    resizeHSpinner.getValue()
            );
            setWorkingMat(resized, workingLabel);
            context.setActivePhoto(resized, workingLabel);
            showStatus("Resized photo to " + resized.cols() + "×" + resized.rows() + " px.", false);
        } catch (ImageValidationException ex) {
            showStatus(ex.getMessage(), true);
        }
    }

    private void applyAutoNormalize() {
        if (workingMat == null || workingMat.empty()) {
            showStatus("Upload a photograph first.", true);
            return;
        }
        Mat normalized = context.getImageProcessor().resizeKeepAspect(workingMat, 960);
        setWorkingMat(normalized, workingLabel);
        context.setActivePhoto(normalized, workingLabel);
        showStatus("Auto-normalized photo to " + normalized.cols() + "×" + normalized.rows() + " px.", false);
    }

    private void applyToTryOnStudio() {
        if (workingMat == null || workingMat.empty()) {
            showStatus("Please upload a photo or load the studio sample first.", true);
            return;
        }
        context.setActivePhoto(workingMat, workingLabel);
        navigateToTryOn.run();
    }

    private void setupCanvasMouseCrop() {
        previewCanvas.setOnMousePressed(e -> {
            if (workingMat == null) {
                return;
            }
            dragStartX = e.getX();
            dragStartY = e.getY();
        });
        previewCanvas.setOnMouseDragged(e -> {
            if (workingMat == null || drawScale <= 0) {
                return;
            }
            double x1 = Math.min(dragStartX, e.getX());
            double y1 = Math.min(dragStartY, e.getY());
            double x2 = Math.max(dragStartX, e.getX());
            double y2 = Math.max(dragStartY, e.getY());

            int imgX = clamp((int) Math.round((x1 - drawOffsetX) / drawScale), 0, workingMat.cols() - 16);
            int imgY = clamp((int) Math.round((y1 - drawOffsetY) / drawScale), 0, workingMat.rows() - 16);
            int imgW = clamp((int) Math.round((x2 - x1) / drawScale), 32, workingMat.cols() - imgX);
            int imgH = clamp((int) Math.round((y2 - y1) / drawScale), 32, workingMat.rows() - imgY);

            cropXSpinner.getValueFactory().setValue(imgX);
            cropYSpinner.getValueFactory().setValue(imgY);
            cropWSpinner.getValueFactory().setValue(imgW);
            cropHSpinner.getValueFactory().setValue(imgH);
            redrawCanvas();
        });
    }

    private void redrawCanvas() {
        GraphicsContext gc = previewCanvas.getGraphicsContext2D();
        double cw = previewCanvas.getWidth();
        double ch = previewCanvas.getHeight();
        gc.setFill(Color.web("#0B1120"));
        gc.fillRect(0, 0, cw, ch);

        if (workingFxImage == null) {
            gc.setStroke(Color.web("#334155"));
            gc.setLineDashes(8);
            gc.strokeRoundRect(24, 24, cw - 48, ch - 48, 18, 18);
            gc.setLineDashes(null);
            gc.setFill(Color.web("#94A3B8"));
            gc.fillText("Drop a JPG / JPEG / PNG Photo Here or Click 'Choose Photo'", Math.max(40, cw / 2 - 190), ch / 2);
            return;
        }

        double iw = workingFxImage.getWidth();
        double ih = workingFxImage.getHeight();
        drawScale = Math.min((cw - 24) / iw, (ch - 24) / ih);
        double dw = iw * drawScale;
        double dh = ih * drawScale;
        drawOffsetX = (cw - dw) / 2.0;
        drawOffsetY = (ch - dh) / 2.0;

        gc.drawImage(workingFxImage, drawOffsetX, drawOffsetY, dw, dh);

        // Draw active crop rectangle overlay.
        double rx = drawOffsetX + cropXSpinner.getValue() * drawScale;
        double ry = drawOffsetY + cropYSpinner.getValue() * drawScale;
        double rw = cropWSpinner.getValue() * drawScale;
        double rh = cropHSpinner.getValue() * drawScale;

        gc.setStroke(Color.web("#EC4899"));
        gc.setLineWidth(2.0);
        gc.setLineDashes(6);
        gc.strokeRect(rx, ry, rw, rh);
        gc.setLineDashes(null);
    }

    private int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    private void showStatus(String msg, boolean error) {
        statusBanner.setText(msg);
        statusBanner.getStyleClass().removeAll("error-banner", "info-banner");
        statusBanner.getStyleClass().add(error ? "error-banner" : "info-banner");
        statusBanner.setVisible(true);
        statusBanner.setManaged(true);
    }
}
