package controller;

import app.AppContext;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import model.Clothing;
import model.OutfitRecommendation;
import model.PoseLandmarks;
import util.DatabaseException;
import util.ImageFxConverter;

import java.util.List;
import java.util.function.Consumer;

/**
 * Module 7 Controller: AI Outfit Recommendation Studio with Color Harmony & Explainability.
 */
public class RecommendationController {
    private final AppContext context;
    private final Consumer<Clothing> onTryTopInAr;
    private final BorderPane root;

    private ComboBox<String> occasionBox;
    private ComboBox<String> colorPrefBox;
    private ComboBox<String> stylePrefBox;
    private CheckBox factorBodyCheck;
    private Label statusLabel;
    private VBox resultsContainer;

    public RecommendationController(AppContext context, Consumer<Clothing> onTryTopInAr) {
        this.context = context;
        this.onTryTopInAr = onTryTopInAr;
        this.root = buildView();
    }

    public Parent getView() {
        return root;
    }

    public void onActivated() {
        if (context.getAuthenticationService().getCurrentUser() != null) {
            var user = context.getAuthenticationService().getCurrentUser();
            if (user.getFavoriteColor() != null && colorPrefBox.getItems().contains(user.getFavoriteColor())) {
                colorPrefBox.setValue(user.getFavoriteColor());
            }
        }
        generateRecommendations();
    }

    private BorderPane buildView() {
        BorderPane pane = new BorderPane();
        pane.setPadding(new Insets(18));

        VBox outer = new VBox(14);
        outer.getStyleClass().add("card-panel");
        outer.setPadding(new Insets(18));

        Label heading = new Label("AI Outfit Recommendation Engine");
        heading.getStyleClass().add("card-title");

        Label sub = new Label("Pure Java HSV color-wheel harmony + occasion classification + anthropometric body-fit scoring.");
        sub.getStyleClass().add("muted-caption");

        HBox filterBar = new HBox(12);
        filterBar.setAlignment(Pos.CENTER_LEFT);
        filterBar.getStyleClass().add("telemetry-bar");
        filterBar.setPadding(new Insets(12));

        occasionBox = new ComboBox<>();
        occasionBox.getItems().addAll("Casual", "Formal", "Party");
        occasionBox.setValue("Casual");

        colorPrefBox = new ComboBox<>();
        colorPrefBox.getItems().addAll("Any", "Black", "Navy", "Lavender", "White", "Crimson", "Sky Blue", "Plum", "Charcoal", "Indigo", "Burgundy");
        colorPrefBox.setValue("Any");

        stylePrefBox = new ComboBox<>();
        stylePrefBox.getItems().addAll("Any", "Streetwear", "Smart Casual", "Minimalist", "Executive", "Evening", "Urban", "Classic", "Sporty");
        stylePrefBox.setValue("Any");

        factorBodyCheck = new CheckBox("Use Detected Body Build");
        factorBodyCheck.setSelected(true);
        factorBodyCheck.getStyleClass().add("modern-check");

        Button genBtn = new Button("Generate AI Recommendations");
        genBtn.getStyleClass().add("btn-primary-gradient");
        genBtn.setOnAction(e -> generateRecommendations());

        filterBar.getChildren().addAll(
                new Label("Occasion:"), occasionBox,
                new Label("Color:"), colorPrefBox,
                new Label("Style:"), stylePrefBox,
                factorBodyCheck,
                genBtn
        );

        statusLabel = new Label();
        statusLabel.getStyleClass().add("info-banner");
        statusLabel.setWrapText(true);

        resultsContainer = new VBox(12);
        ScrollPane scroll = new ScrollPane(resultsContainer);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("transparent-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        outer.getChildren().addAll(heading, sub, filterBar, statusLabel, scroll);
        pane.setCenter(outer);
        return pane;
    }

    public void generateRecommendations() {
        resultsContainer.getChildren().clear();
        try {
            int uid = context.getAuthenticationService().getCurrentUser() != null
                    ? context.getAuthenticationService().getCurrentUser().getId() : 1;
            List<Clothing> catalog = context.getWardrobeService().getAllClothing(uid);
            PoseLandmarks body = factorBodyCheck.isSelected() ? context.getActivePoseLandmarks() : null;

            List<OutfitRecommendation> recs = context.getRecommendationService().recommendOutfits(
                    uid,
                    catalog,
                    occasionBox.getValue(),
                    colorPrefBox.getValue(),
                    stylePrefBox.getValue(),
                    body,
                    8
            );

            String bodyInfo = body != null
                    ? "Body Fit Active: " + body.getEstimatedBodyBuild() + " (Size " + body.getRecommendedSize() + ")"
                    : "No body scan active yet — upload a photo for personalized fit sizing.";
            statusLabel.setText(String.format("Generated %d ranked %s outfit pairings. %s",
                    recs.size(), occasionBox.getValue(), bodyInfo));

            for (int i = 0; i < recs.size(); i++) {
                resultsContainer.getChildren().add(buildRecommendationCard(i + 1, recs.get(i)));
            }
        } catch (DatabaseException ex) {
            statusLabel.setText("Failed to generate recommendations: " + ex.getMessage());
        }
    }

    private HBox buildRecommendationCard(int rank, OutfitRecommendation rec) {
        HBox card = new HBox(16);
        card.getStyleClass().add("recommendation-card");
        card.setPadding(new Insets(14));
        card.setAlignment(Pos.CENTER_LEFT);

        // Top + Trousers visual thumbnails
        HBox thumbnails = new HBox(8);
        thumbnails.setAlignment(Pos.CENTER);

        ImageView topImg = new ImageView(ImageFxConverter.loadFxImage(
                rec.getTopGarment().getImagePath(), rec.getTopGarment().isResourceAsset()));
        topImg.setFitWidth(90);
        topImg.setFitHeight(98);
        topImg.setPreserveRatio(true);

        Label plusLbl = new Label("+");
        plusLbl.getStyleClass().add("card-title");

        ImageView botImg = new ImageView(ImageFxConverter.loadFxImage(
                rec.getBottomGarment().getImagePath(), rec.getBottomGarment().isResourceAsset()));
        botImg.setFitWidth(90);
        botImg.setFitHeight(98);
        botImg.setPreserveRatio(true);

        thumbnails.getChildren().addAll(topImg, plusLbl, botImg);

        // Details & Explainability
        VBox info = new VBox(6);
        HBox.setHgrow(info, Priority.ALWAYS);

        HBox titleRow = new HBox(10);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        Label rankBadge = new Label("#" + rank + "  " + rec.getFormattedScore());
        rankBadge.getStyleClass().add("pill-accent");

        Label harmonyBadge = new Label(rec.getColorHarmonyType());
        harmonyBadge.getStyleClass().add("pill-subtle");

        Label titleLbl = new Label(rec.getTopGarment().getName() + "  +  " + rec.getBottomGarment().getName());
        titleLbl.getStyleClass().add("garment-name");

        titleRow.getChildren().addAll(rankBadge, harmonyBadge, titleLbl);

        HBox swatchRow = new HBox(10);
        swatchRow.setAlignment(Pos.CENTER_LEFT);
        Circle topDot = new Circle(6, parseColorSafe(rec.getTopGarment().getColorHex()));
        Circle botDot = new Circle(6, parseColorSafe(rec.getBottomGarment().getColorHex()));
        Label colorsLbl = new Label("Palette: " + rec.getTopGarment().getColorName() + " & " + rec.getBottomGarment().getColorName());
        colorsLbl.getStyleClass().add("muted-caption");

        ProgressBar scoreBar = new ProgressBar(rec.getCompatibilityScore() / 100.0);
        scoreBar.setPrefWidth(130);
        scoreBar.getStyleClass().add("score-bar");

        swatchRow.getChildren().addAll(topDot, botDot, colorsLbl, scoreBar);

        Label reasonLbl = new Label("Why Recommended: " + rec.getReason());
        reasonLbl.getStyleClass().add("feature-detail");
        reasonLbl.setWrapText(true);

        Label tipLbl = new Label("Style Tip: " + rec.getStyleTip());
        tipLbl.getStyleClass().add("muted-caption");
        tipLbl.setWrapText(true);

        info.getChildren().addAll(titleRow, swatchRow, reasonLbl, tipLbl);

        // Action Buttons
        VBox actions = new VBox(8);
        actions.setAlignment(Pos.CENTER);

        Button tryBtn = new Button("Try Top in AR");
        tryBtn.getStyleClass().add("btn-accent-pink");
        tryBtn.setPrefWidth(145);
        tryBtn.setOnAction(e -> onTryTopInAr.accept(rec.getTopGarment()));

        Button saveRecBtn = new Button("Save Look");
        saveRecBtn.getStyleClass().add("btn-secondary");
        saveRecBtn.setPrefWidth(145);
        saveRecBtn.setOnAction(e -> {
            try {
                context.getRecommendationService().saveRecommendation(rec);
                context.getWardrobeService().saveOutfitCombination(
                        rec.getUserId(),
                        rec.getOccasion() + ": " + rec.getTopGarment().getName(),
                        rec.getTopGarment(),
                        rec.getBottomGarment(),
                        rec.getOptionalOuterwear(),
                        rec.getOccasion(),
                        true,
                        rec.getReason()
                );
                saveRecBtn.setText("Saved ✓");
                saveRecBtn.setDisable(true);
            } catch (DatabaseException ex) {
                statusLabel.setText("Error saving recommendation: " + ex.getMessage());
            }
        });

        actions.getChildren().addAll(tryBtn, saveRecBtn);
        card.getChildren().addAll(thumbnails, info, actions);
        return card;
    }

    private Color parseColorSafe(String hex) {
        try {
            return Color.web(hex);
        } catch (Exception e) {
            return Color.web("#8B5CF6");
        }
    }
}
