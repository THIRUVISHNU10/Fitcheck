package controller;

import app.AppContext;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.FileChooser;
import model.Clothing;
import model.Outfit;
import util.DatabaseException;
import util.ImageFxConverter;
import util.ImageValidationException;

import java.io.File;
import java.util.List;
import java.util.function.Consumer;

/**
 * Module 8 Controller: Clothing Collection Catalog & Personal Virtual Wardrobe Management.
 */
public class CollectionWardrobeController {
    private final AppContext context;
    private final Consumer<Clothing> onTryGarmentInAr;
    private final boolean wardrobeMode;
    private final BorderPane root;

    private String selectedGender = "ALL";
    private String selectedCategory = "ALL";
    private TextField searchField;
    private FlowPane itemsGrid;
    private VBox combinationsListBox;
    private Label statusBanner;

    private TextField customNameField;
    private ComboBox<String> customTypeBox;
    private TextField customColorNameField;
    private TextField customColorHexField;
    private ComboBox<String> customOccasionBox;
    private TextField customFileField;
    private File selectedCustomFile;

    private ComboBox<Clothing> comboTopBox;
    private ComboBox<Clothing> comboBottomBox;
    private ComboBox<Clothing> comboOuterBox;
    private TextField comboNameField;

    public CollectionWardrobeController(AppContext context, boolean wardrobeMode, Consumer<Clothing> onTryGarmentInAr) {
        this.context = context;
        this.wardrobeMode = wardrobeMode;
        this.onTryGarmentInAr = onTryGarmentInAr;
        this.root = buildView();
        refreshData();
    }

    public Parent getView() {
        return root;
    }

    public void refreshData() {
        refreshCatalogGrid();
        if (wardrobeMode) {
            refreshCombinationSelectors();
            refreshSavedCombinations();
        }
    }

    private BorderPane buildView() {
        BorderPane pane = new BorderPane();
        pane.setPadding(new Insets(18));

        VBox mainCol = new VBox(14);
        mainCol.getStyleClass().add("card-panel");
        mainCol.setPadding(new Insets(16));

        HBox headerRow = new HBox(12);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        Label heading = new Label(wardrobeMode ? "My Virtual Wardrobe" : "FitMirror Clothing Collection");
        heading.getStyleClass().add("card-title");

        searchField = new TextField();
        searchField.setPromptText("Search by name, color, style, or occasion...");
        searchField.getStyleClass().add("modern-input");
        searchField.setPrefWidth(280);
        searchField.textProperty().addListener((o, ov, nv) -> refreshCatalogGrid());
        HBox.setHgrow(searchField, Priority.ALWAYS);

        headerRow.getChildren().addAll(heading, searchField);

        HBox genderBar = new HBox(8);
        ToggleGroup genderGroup = new ToggleGroup();
        genderBar.getChildren().addAll(
                filterToggle("All", "ALL", genderGroup, true, true),
                filterToggle("Men", "MEN", genderGroup, false, true),
                filterToggle("Ladies", "LADIES", genderGroup, false, true)
        );

        HBox categoryBar = new HBox(8);
        ToggleGroup catGroup = new ToggleGroup();
        categoryBar.getChildren().addAll(
                filterToggle("All Categories", "ALL", catGroup, true, false),
                filterToggle("★ Favorites", "FAVORITES", catGroup, false, false),
                filterToggle("T-Shirts", "TSHIRT", catGroup, false, false),
                filterToggle("Shirts", "SHIRT", catGroup, false, false),
                filterToggle("Jackets", "JACKET", catGroup, false, false),
                filterToggle("Dresses", "DRESS", catGroup, false, false),
                filterToggle("Bottoms / Pants", "TROUSERS", catGroup, false, false)
        );

        statusBanner = new Label();
        statusBanner.getStyleClass().add("info-banner");
        statusBanner.setVisible(false);
        statusBanner.setManaged(false);
        statusBanner.setWrapText(true);

        itemsGrid = new FlowPane(14, 14);
        itemsGrid.setPadding(new Insets(6));
        ScrollPane scroll = new ScrollPane(itemsGrid);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("transparent-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        mainCol.getChildren().addAll(headerRow, genderBar, categoryBar, statusBanner, scroll);
        pane.setCenter(mainCol);

        if (wardrobeMode) {
            ScrollPane rightScroll = new ScrollPane(buildWardrobeSidebar());
            rightScroll.setFitToWidth(true);
            rightScroll.setPrefWidth(360);
            rightScroll.getStyleClass().add("transparent-scroll");
            BorderPane.setMargin(rightScroll, new Insets(0, 0, 0, 16));
            pane.setRight(rightScroll);
        }

        return pane;
    }

    private VBox buildWardrobeSidebar() {
        VBox side = new VBox(16);

        // Add Custom Clothing Card
        VBox addCard = new VBox(10);
        addCard.getStyleClass().add("card-panel");
        addCard.setPadding(new Insets(16));

        Label addTitle = new Label("Add Clothing Item (PNG)");
        addTitle.getStyleClass().add("card-title");

        customNameField = new TextField();
        customNameField.setPromptText("Garment Name (e.g., Mint Polo Tee)");
        customNameField.getStyleClass().add("modern-input");

        customTypeBox = new ComboBox<>();
        customTypeBox.getItems().addAll("TSHIRT", "SHIRT", "JACKET", "DRESS", "TROUSERS");
        customTypeBox.setValue("TSHIRT");
        customTypeBox.setMaxWidth(Double.MAX_VALUE);

        HBox colorRow = new HBox(8);
        customColorNameField = new TextField();
        customColorNameField.setPromptText("Color (e.g., Mint)");
        customColorNameField.getStyleClass().add("modern-input");
        customColorHexField = new TextField("#10B981");
        customColorHexField.setPromptText("#Hex");
        customColorHexField.setPrefWidth(90);
        customColorHexField.getStyleClass().add("modern-input");
        colorRow.getChildren().addAll(customColorNameField, customColorHexField);

        customOccasionBox = new ComboBox<>();
        customOccasionBox.getItems().addAll("Casual", "Formal", "Party");
        customOccasionBox.setValue("Casual");
        customOccasionBox.setMaxWidth(Double.MAX_VALUE);

        HBox fileRow = new HBox(8);
        customFileField = new TextField();
        customFileField.setPromptText("Select transparent PNG...");
        customFileField.setEditable(false);
        customFileField.getStyleClass().add("modern-input");
        HBox.setHgrow(customFileField, Priority.ALWAYS);

        Button browseBtn = new Button("Browse");
        browseBtn.getStyleClass().add("btn-secondary-small");
        browseBtn.setOnAction(e -> chooseCustomGarmentFile());
        fileRow.getChildren().addAll(customFileField, browseBtn);

        Button addBtn = new Button("Add to Wardrobe");
        addBtn.getStyleClass().add("btn-primary-gradient");
        addBtn.setMaxWidth(Double.MAX_VALUE);
        addBtn.setOnAction(e -> handleAddCustomClothing());

        addCard.getChildren().addAll(addTitle, customNameField, customTypeBox, colorRow, customOccasionBox, fileRow, addBtn);

        // Favorite Outfit Combinations Builder
        VBox comboCard = new VBox(10);
        comboCard.getStyleClass().add("card-panel");
        comboCard.setPadding(new Insets(16));

        Label comboTitle = new Label("Save Favorite Combination");
        comboTitle.getStyleClass().add("card-title");

        comboNameField = new TextField();
        comboNameField.setPromptText("Combination Name (e.g., Campus Friday)");
        comboNameField.getStyleClass().add("modern-input");

        comboTopBox = new ComboBox<>();
        comboTopBox.setMaxWidth(Double.MAX_VALUE);
        comboBottomBox = new ComboBox<>();
        comboBottomBox.setMaxWidth(Double.MAX_VALUE);
        comboOuterBox = new ComboBox<>();
        comboOuterBox.setMaxWidth(Double.MAX_VALUE);

        Button saveComboBtn = new Button("Save Combination");
        saveComboBtn.getStyleClass().add("btn-accent-pink");
        saveComboBtn.setMaxWidth(Double.MAX_VALUE);
        saveComboBtn.setOnAction(e -> handleSaveCombination());

        combinationsListBox = new VBox(8);

        comboCard.getChildren().addAll(
                comboTitle,
                comboNameField,
                new Label("Top (Shirt / T-Shirt):"), comboTopBox,
                new Label("Trousers:"), comboBottomBox,
                new Label("Optional Jacket:"), comboOuterBox,
                saveComboBtn,
                new Label("Saved Combinations:"),
                combinationsListBox
        );

        side.getChildren().addAll(addCard, comboCard);
        return side;
    }

    private ToggleButton filterToggle(String label, String code, ToggleGroup group, boolean selected, boolean isGender) {
        ToggleButton btn = new ToggleButton(label);
        btn.setToggleGroup(group);
        btn.setSelected(selected);
        btn.getStyleClass().add("filter-chip");
        btn.setOnAction(e -> {
            if (isGender) {
                selectedGender = code;
            } else {
                selectedCategory = code;
            }
            refreshCatalogGrid();
        });
        return btn;
    }

    private void refreshCatalogGrid() {
        itemsGrid.getChildren().clear();
        try {
            int uid = getCurrentUserId();
            List<Clothing> list = context.getWardrobeService().filterClothing(uid, selectedGender, selectedCategory, searchField.getText());
            if (list.isEmpty()) {
                Label empty = new Label("No garments matched your filter/search.");
                empty.getStyleClass().add("muted-caption");
                itemsGrid.getChildren().add(empty);
                return;
            }
            for (Clothing item : list) {
                itemsGrid.getChildren().add(buildItemCard(item));
            }
        } catch (DatabaseException ex) {
            showBanner(ex.getMessage(), true);
        }
    }

    private VBox buildItemCard(Clothing item) {
        VBox card = new VBox(8);
        card.getStyleClass().add("garment-card");
        card.setPrefWidth(210);
        card.setPadding(new Insets(12));
        card.setAlignment(Pos.TOP_CENTER);

        ImageView img = new ImageView(ImageFxConverter.loadFxImage(item.getImagePath(), item.isResourceAsset()));
        img.setFitWidth(148);
        img.setFitHeight(148);
        img.setPreserveRatio(true);

        Label nameLbl = new Label(item.getName());
        nameLbl.getStyleClass().add("garment-name");
        nameLbl.setWrapText(true);

        HBox colorLine = new HBox(6);
        colorLine.setAlignment(Pos.CENTER);
        Circle swatch = new Circle(6, parseColorSafe(item.getColorHex()));
        Label detailLbl = new Label(item.getCategoryDisplayName() + " • " + item.getColorName() + " • " + item.getOccasion());
        detailLbl.getStyleClass().add("garment-meta");
        detailLbl.setWrapText(true);
        colorLine.getChildren().addAll(swatch, detailLbl);

        HBox actions = new HBox(6);
        actions.setAlignment(Pos.CENTER);

        Button tryBtn = new Button("Try in AR");
        tryBtn.getStyleClass().add("btn-primary-small");
        tryBtn.setOnAction(e -> onTryGarmentInAr.accept(item));
        actions.getChildren().add(tryBtn);

        Button favBtn = new Button(item.isFavorite() ? "★" : "☆");
        favBtn.getStyleClass().add("btn-secondary-small");
        favBtn.setOnAction(e -> {
            try {
                context.getWardrobeService().toggleFavorite(item);
                refreshCatalogGrid();
            } catch (DatabaseException ex) {
                showBanner(ex.getMessage(), true);
            }
        });
        actions.getChildren().add(favBtn);

        if (wardrobeMode && item.isCustomAdded()) {
            Button delBtn = new Button("Remove");
            delBtn.getStyleClass().add("btn-outline-danger-small");
            delBtn.setOnAction(e -> {
                try {
                    context.getWardrobeService().removeClothing(item);
                    refreshData();
                    showBanner("Removed '" + item.getName() + "' from wardrobe.", false);
                } catch (DatabaseException ex) {
                    showBanner(ex.getMessage(), true);
                }
            });
            actions.getChildren().add(delBtn);
        }

        card.getChildren().addAll(img, nameLbl, colorLine, actions);
        return card;
    }

    private void chooseCustomGarmentFile() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Select Garment PNG Image");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("PNG / Image Files", "*.png", "*.jpg", "*.jpeg"));
        File f = fc.showOpenDialog(root.getScene() != null ? root.getScene().getWindow() : null);
        if (f != null) {
            selectedCustomFile = f;
            customFileField.setText(f.getName());
        }
    }

    private void handleAddCustomClothing() {
        if (selectedCustomFile == null) {
            showBanner("Please browse and select a PNG garment image first.", true);
            return;
        }
        try {
            Clothing added = context.getWardrobeService().addCustomClothing(
                    getCurrentUserId(),
                    customNameField.getText(),
                    customTypeBox.getValue(),
                    customColorNameField.getText(),
                    customColorHexField.getText(),
                    "Custom",
                    customOccasionBox.getValue(),
                    selectedCustomFile,
                    0.11,
                    0.53
            );
            customNameField.clear();
            customColorNameField.clear();
            customFileField.clear();
            selectedCustomFile = null;
            refreshData();
            showBanner("Added '" + added.getName() + "' to your SQLite Wardrobe!", false);
        } catch (ImageValidationException | DatabaseException ex) {
            showBanner(ex.getMessage(), true);
        }
    }

    private void refreshCombinationSelectors() {
        try {
            int uid = getCurrentUserId();
            List<Clothing> all = context.getWardrobeService().getAllClothing(uid);
            comboTopBox.getItems().clear();
            comboBottomBox.getItems().clear();
            comboOuterBox.getItems().clear();
            comboOuterBox.getItems().add(null);

            for (Clothing c : all) {
                if ("TROUSERS".equals(c.getTypeCode())) {
                    comboBottomBox.getItems().add(c);
                } else if ("JACKET".equals(c.getTypeCode())) {
                    comboOuterBox.getItems().add(c);
                    comboTopBox.getItems().add(c);
                } else {
                    comboTopBox.getItems().add(c);
                }
            }
            if (!comboTopBox.getItems().isEmpty()) {
                comboTopBox.setValue(comboTopBox.getItems().get(0));
            }
            if (!comboBottomBox.getItems().isEmpty()) {
                comboBottomBox.setValue(comboBottomBox.getItems().get(0));
            }
            comboOuterBox.setValue(null);
        } catch (DatabaseException ex) {
            showBanner(ex.getMessage(), true);
        }
    }

    private void handleSaveCombination() {
        Clothing top = comboTopBox.getValue();
        Clothing bottom = comboBottomBox.getValue();
        if (top == null) {
            showBanner("Select a top garment for your outfit combination.", true);
            return;
        }
        String name = comboNameField.getText();
        if (name == null || name.isBlank()) {
            name = top.getName() + (bottom != null ? " + " + bottom.getColorName() : "");
        }
        try {
            context.getWardrobeService().saveOutfitCombination(
                    getCurrentUserId(),
                    name,
                    top,
                    bottom,
                    comboOuterBox.getValue(),
                    top.getOccasion(),
                    true,
                    "Saved in My Wardrobe"
            );
            comboNameField.clear();
            refreshSavedCombinations();
            showBanner("Saved combination '" + name + "'!", false);
        } catch (DatabaseException ex) {
            showBanner(ex.getMessage(), true);
        }
    }

    private void refreshSavedCombinations() {
        combinationsListBox.getChildren().clear();
        try {
            List<Outfit> outfits = context.getWardrobeService().getSavedCombinations(getCurrentUserId());
            if (outfits.isEmpty()) {
                Label empty = new Label("No saved combinations yet.");
                empty.getStyleClass().add("muted-caption");
                combinationsListBox.getChildren().add(empty);
                return;
            }
            for (Outfit o : outfits) {
                HBox row = new HBox(8);
                row.getStyleClass().add("subpanel");
                row.setPadding(new Insets(8));
                row.setAlignment(Pos.CENTER_LEFT);

                VBox text = new VBox(2);
                Label n = new Label("★ " + o.getName());
                n.getStyleClass().add("garment-name");
                String detail = (o.getTop() != null ? o.getTop().getName() : "-")
                        + (o.getBottom() != null ? " + " + o.getBottom().getName() : "");
                Label d = new Label(detail);
                d.getStyleClass().add("garment-meta");
                d.setWrapText(true);
                text.getChildren().addAll(n, d);
                HBox.setHgrow(text, Priority.ALWAYS);

                Button tryBtn = new Button("Try");
                tryBtn.getStyleClass().add("btn-secondary-small");
                tryBtn.setOnAction(e -> {
                    if (o.getTop() != null) {
                        onTryGarmentInAr.accept(o.getTop());
                    }
                });

                Button delBtn = new Button("✕");
                delBtn.getStyleClass().add("btn-outline-danger-small");
                delBtn.setOnAction(e -> {
                    try {
                        context.getWardrobeService().deleteOutfitCombination(o.getId());
                        refreshSavedCombinations();
                    } catch (DatabaseException ex) {
                        showBanner(ex.getMessage(), true);
                    }
                });

                row.getChildren().addAll(text, tryBtn, delBtn);
                combinationsListBox.getChildren().add(row);
            }
        } catch (DatabaseException ex) {
            showBanner(ex.getMessage(), true);
        }
    }

    private int getCurrentUserId() {
        return context.getAuthenticationService().getCurrentUser() != null
                ? context.getAuthenticationService().getCurrentUser().getId() : 1;
    }

    private Color parseColorSafe(String hex) {
        try {
            return Color.web(hex);
        } catch (Exception e) {
            return Color.web("#8B5CF6");
        }
    }

    private void showBanner(String text, boolean error) {
        statusBanner.setText(text);
        statusBanner.getStyleClass().removeAll("error-banner", "info-banner");
        statusBanner.getStyleClass().add(error ? "error-banner" : "info-banner");
        statusBanner.setVisible(true);
        statusBanner.setManaged(true);
    }
}
