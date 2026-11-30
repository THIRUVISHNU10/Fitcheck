package controller;

import app.AppContext;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import model.SavedOutfit;
import util.DatabaseException;
import util.ImageFxConverter;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/**
 * Module 9 Controller: Saved Outfits Gallery from SQLite, Before/After Viewer, and Dual Outfit Comparison.
 */
public class SavedOutfitsController {
    private final AppContext context;
    private final BorderPane root;

    private VBox savedListBox;
    private ImageView leftCompareView;
    private ImageView rightCompareView;
    private Label leftCompareLabel;
    private Label rightCompareLabel;
    private Label statusLabel;

    private ComboBox<SavedOutfit> compareACombo;
    private ComboBox<SavedOutfit> compareBCombo;

    public SavedOutfitsController(AppContext context) {
        this.context = context;
        this.root = buildView();
    }

    public Parent getView() {
        return root;
    }

    public void onActivated() {
        refreshSavedOutfits();
    }

    private BorderPane buildView() {
        BorderPane pane = new BorderPane();
        pane.setPadding(new Insets(18));

        // Left Saved Outfits List from SQLite
        VBox leftPanel = new VBox(12);
        leftPanel.getStyleClass().add("card-panel");
        leftPanel.setPrefWidth(360);
        leftPanel.setPadding(new Insets(16));
        BorderPane.setMargin(leftPanel, new Insets(0, 16, 0, 0));

        Label title = new Label("Saved Outfits (SQLite)");
        title.getStyleClass().add("card-title");

        Button refreshBtn = new Button("Refresh Saved List");
        refreshBtn.getStyleClass().add("btn-secondary-small");
        refreshBtn.setOnAction(e -> refreshSavedOutfits());

        savedListBox = new VBox(10);
        ScrollPane listScroll = new ScrollPane(savedListBox);
        listScroll.setFitToWidth(true);
        listScroll.getStyleClass().add("transparent-scroll");
        VBox.setVgrow(listScroll, Priority.ALWAYS);

        leftPanel.getChildren().addAll(new HBox(10, title, refreshBtn), listScroll);
        pane.setLeft(leftPanel);

        // Right Before-and-After & Side-by-Side Comparison Workspace
        VBox rightPanel = new VBox(12);
        rightPanel.getStyleClass().add("card-panel");
        rightPanel.setPadding(new Insets(16));

        Label cmpHeading = new Label("Before / After & Outfit Comparison Studio");
        cmpHeading.getStyleClass().add("card-title");

        HBox compareControls = new HBox(10);
        compareControls.setAlignment(Pos.CENTER_LEFT);
        compareACombo = new ComboBox<>();
        compareACombo.setPromptText("Select Outfit A");
        compareACombo.setPrefWidth(200);

        compareBCombo = new ComboBox<>();
        compareBCombo.setPromptText("Select Outfit B");
        compareBCombo.setPrefWidth(200);

        Button compareTwoBtn = new Button("Compare Two Saved Outfits");
        compareTwoBtn.getStyleClass().add("btn-primary-gradient");
        compareTwoBtn.setOnAction(e -> compareSelectedTwoOutfits());

        compareControls.getChildren().addAll(compareACombo, new Label("vs"), compareBCombo, compareTwoBtn);

        statusLabel = new Label("Select a saved outfit on the left to inspect Before & After photographs, or compare any two saved outfits.");
        statusLabel.getStyleClass().add("info-banner");
        statusLabel.setWrapText(true);

        HBox imagesRow = new HBox(16);
        imagesRow.setAlignment(Pos.CENTER);
        VBox.setVgrow(imagesRow, Priority.ALWAYS);

        leftCompareLabel = new Label("Before (Original)");
        leftCompareLabel.getStyleClass().add("field-label");
        leftCompareView = new ImageView();
        leftCompareView.setPreserveRatio(true);
        leftCompareView.setFitWidth(360);
        leftCompareView.setFitHeight(480);

        VBox leftBox = new VBox(8, leftCompareLabel, leftCompareView);
        leftBox.getStyleClass().add("preview-stage");
        leftBox.setAlignment(Pos.CENTER);
        leftBox.setPadding(new Insets(12));
        HBox.setHgrow(leftBox, Priority.ALWAYS);

        rightCompareLabel = new Label("After (AR Virtual Try-On)");
        rightCompareLabel.getStyleClass().add("field-label");
        rightCompareView = new ImageView();
        rightCompareView.setPreserveRatio(true);
        rightCompareView.setFitWidth(360);
        rightCompareView.setFitHeight(480);

        VBox rightBox = new VBox(8, rightCompareLabel, rightCompareView);
        rightBox.getStyleClass().add("preview-stage");
        rightBox.setAlignment(Pos.CENTER);
        rightBox.setPadding(new Insets(12));
        HBox.setHgrow(rightBox, Priority.ALWAYS);

        imagesRow.getChildren().addAll(leftBox, rightBox);

        rightPanel.getChildren().addAll(cmpHeading, compareControls, statusLabel, imagesRow);
        pane.setCenter(rightPanel);
        return pane;
    }

    public void refreshSavedOutfits() {
        savedListBox.getChildren().clear();
        compareACombo.getItems().clear();
        compareBCombo.getItems().clear();

        try {
            int uid = context.getAuthenticationService().getCurrentUser() != null
                    ? context.getAuthenticationService().getCurrentUser().getId() : 1;
            List<SavedOutfit> list = context.getTryOnExportService().getSavedOutfits(uid);
            compareACombo.getItems().addAll(list);
            compareBCombo.getItems().addAll(list);

            if (list.isEmpty()) {
                Label empty = new Label("No saved outfits yet. Try on a garment in Virtual Try-On Studio and click 'Save Outfit (PNG + DB)'.");
                empty.getStyleClass().add("muted-caption");
                empty.setWrapText(true);
                savedListBox.getChildren().add(empty);
                return;
            }

            if (list.size() >= 1) {
                compareACombo.setValue(list.get(0));
                showBeforeAfter(list.get(0));
            }
            if (list.size() >= 2) {
                compareBCombo.setValue(list.get(1));
            }

            for (SavedOutfit item : list) {
                savedListBox.getChildren().add(buildSavedCard(item));
            }
        } catch (DatabaseException ex) {
            statusLabel.setText("Error loading saved outfits: " + ex.getMessage());
        }
    }

    private HBox buildSavedCard(SavedOutfit saved) {
        HBox card = new HBox(10);
        card.getStyleClass().add("garment-card");
        card.setPadding(new Insets(10));
        card.setAlignment(Pos.CENTER_LEFT);

        ImageView thumb = new ImageView(ImageFxConverter.loadFxImage(saved.getAfterImagePath(), false));
        thumb.setFitWidth(72);
        thumb.setFitHeight(88);
        thumb.setPreserveRatio(true);

        VBox info = new VBox(4);
        HBox.setHgrow(info, Priority.ALWAYS);

        Label nameLbl = new Label(saved.getOutfitName());
        nameLbl.getStyleClass().add("garment-name");
        nameLbl.setWrapText(true);

        Label garmentLbl = new Label(saved.getClothingName() + " • Size " + saved.getRecommendedSize());
        garmentLbl.getStyleClass().add("garment-meta");

        Label dimsLbl = new Label(String.format("Shoulder: %.0f px | Torso: %.0f px",
                saved.getShoulderWidthPx(), saved.getTorsoHeightPx()));
        dimsLbl.getStyleClass().add("muted-caption");

        HBox btns = new HBox(6);
        Button viewBtn = new Button("Before/After");
        viewBtn.getStyleClass().add("btn-primary-small");
        viewBtn.setOnAction(e -> showBeforeAfter(saved));

        Button exportBtn = new Button("Export PNG");
        exportBtn.getStyleClass().add("btn-secondary-small");
        exportBtn.setOnAction(e -> copyPngToDestination(saved));

        Button delBtn = new Button("Delete");
        delBtn.getStyleClass().add("btn-outline-danger-small");
        delBtn.setOnAction(e -> {
            try {
                context.getTryOnExportService().deleteSavedOutfit(saved);
                refreshSavedOutfits();
            } catch (DatabaseException ex) {
                statusLabel.setText("Delete failed: " + ex.getMessage());
            }
        });

        btns.getChildren().addAll(viewBtn, exportBtn, delBtn);
        info.getChildren().addAll(nameLbl, garmentLbl, dimsLbl, btns);

        card.getChildren().addAll(thumb, info);
        return card;
    }

    private void showBeforeAfter(SavedOutfit saved) {
        Image beforeImg = ImageFxConverter.loadFxImage(saved.getBeforeImagePath(), false);
        Image afterImg = ImageFxConverter.loadFxImage(saved.getAfterImagePath(), false);
        leftCompareLabel.setText("Before (Original Photo)");
        rightCompareLabel.setText("After (" + saved.getOutfitName() + ")");
        leftCompareView.setImage(beforeImg);
        rightCompareView.setImage(afterImg);
        statusLabel.setText("Showing Before & After for '" + saved.getOutfitName() + "' (" + saved.getClothingName() + ").");
    }

    private void compareSelectedTwoOutfits() {
        SavedOutfit a = compareACombo.getValue();
        SavedOutfit b = compareBCombo.getValue();
        if (a == null || b == null) {
            statusLabel.setText("Save at least two outfits to compare them side by side.");
            return;
        }
        leftCompareLabel.setText("Outfit A: " + a.getOutfitName());
        rightCompareLabel.setText("Outfit B: " + b.getOutfitName());
        leftCompareView.setImage(ImageFxConverter.loadFxImage(a.getAfterImagePath(), false));
        rightCompareView.setImage(ImageFxConverter.loadFxImage(b.getAfterImagePath(), false));
        statusLabel.setText("Comparing '" + a.getOutfitName() + "' vs '" + b.getOutfitName() + "'.");
    }

    private void copyPngToDestination(SavedOutfit saved) {
        Path source = Path.of(saved.getAfterImagePath());
        if (!Files.exists(source)) {
            statusLabel.setText("PNG file no longer exists on disk: " + source);
            return;
        }
        FileChooser fc = new FileChooser();
        fc.setTitle("Save Copy of Outfit PNG");
        fc.setInitialFileName(source.getFileName().toString());
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("PNG Image (*.png)", "*.png"));
        File out = fc.showSaveDialog(root.getScene() != null ? root.getScene().getWindow() : null);
        if (out != null) {
            try {
                Files.copy(source, out.toPath(), StandardCopyOption.REPLACE_EXISTING);
                statusLabel.setText("Exported PNG copy to " + out.getAbsolutePath());
            } catch (Exception ex) {
                statusLabel.setText("Failed to export copy: " + ex.getMessage());
            }
        }
    }
}
