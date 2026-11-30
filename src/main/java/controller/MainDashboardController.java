package controller;

import app.AppContext;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import model.Clothing;
import model.PoseLandmarks;
import model.User;
import util.DatabaseException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Module 2 Shell Controller: Professional Fashion Dashboard, Sidebar Navigation, View Router, and User Profile.
 */
public class MainDashboardController {
    private static final String VIEW_DASHBOARD = "DASHBOARD";
    private static final String VIEW_TRYON = "TRYON";
    private static final String VIEW_UPLOAD = "UPLOAD";
    private static final String VIEW_CAMERA = "CAMERA";
    private static final String VIEW_COLLECTION = "COLLECTION";
    private static final String VIEW_RECOMMENDATIONS = "RECOMMENDATIONS";
    private static final String VIEW_WARDROBE = "WARDROBE";
    private static final String VIEW_SAVED = "SAVED";
    private static final String VIEW_PROFILE = "PROFILE";

    private final AppContext context;
    private final Runnable onLogout;
    private final BorderPane root;

    private final Map<String, Button> navButtons = new LinkedHashMap<>();
    private StackPane contentHost;
    private Label headerTitleLabel;
    private Label headerPhotoPill;

    private TryOnStudioController tryOnController;
    private PhotoUploadController uploadController;
    private LiveCameraController cameraController;
    private CollectionWardrobeController collectionController;
    private RecommendationController recommendationController;
    private CollectionWardrobeController wardrobeController;
    private SavedOutfitsController savedOutfitsController;

    private VBox dashboardHomeView;
    private VBox profileView;

    public MainDashboardController(AppContext context, Runnable onLogout) {
        this.context = context;
        this.onLogout = onLogout;
        this.root = buildView();
        navigateTo(VIEW_DASHBOARD);
    }

    public Parent getView() {
        return root;
    }

    private BorderPane buildView() {
        BorderPane shell = new BorderPane();
        shell.getStyleClass().add("dashboard-root");

        // Initialize sub-controllers
        tryOnController = new TryOnStudioController(context, () -> navigateTo(VIEW_UPLOAD));
        uploadController = new PhotoUploadController(context, () -> navigateTo(VIEW_TRYON));
        cameraController = new LiveCameraController(context, () -> navigateTo(VIEW_TRYON), () -> navigateTo(VIEW_UPLOAD));
        collectionController = new CollectionWardrobeController(context, false, this::tryGarmentInAr);
        recommendationController = new RecommendationController(context, this::tryGarmentInAr);
        wardrobeController = new CollectionWardrobeController(context, true, this::tryGarmentInAr);
        savedOutfitsController = new SavedOutfitsController(context);

        dashboardHomeView = new VBox(18);
        profileView = new VBox(18);

        // Left Sidebar Navigation
        VBox sidebar = buildSidebar();
        shell.setLeft(sidebar);

        // Center Area (Top Bar + Content Host)
        BorderPane mainArea = new BorderPane();
        mainArea.setTop(buildTopBar());

        contentHost = new StackPane();
        contentHost.getStyleClass().add("content-host");
        mainArea.setCenter(contentHost);

        shell.setCenter(mainArea);
        return shell;
    }

    private VBox buildSidebar() {
        VBox sidebar = new VBox(8);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(248);
        sidebar.setPadding(new Insets(22, 14, 18, 14));

        Label brand = new Label("✦  FitMirror AR");
        brand.getStyleClass().add("sidebar-brand");

        Label brandSub = new Label("AI Virtual Try-On Studio");
        brandSub.getStyleClass().add("muted-caption");
        VBox.setMargin(brandSub, new Insets(0, 0, 14, 4));

        sidebar.getChildren().addAll(brand, brandSub);

        addNavButton(sidebar, VIEW_DASHBOARD, "Dashboard Home");
        addNavButton(sidebar, VIEW_TRYON, "Virtual Try-On");
        addNavButton(sidebar, VIEW_UPLOAD, "Upload Photo");
        addNavButton(sidebar, VIEW_CAMERA, "Live Camera");
        addNavButton(sidebar, VIEW_COLLECTION, "Clothing Collection");
        addNavButton(sidebar, VIEW_RECOMMENDATIONS, "AI Recommendations");
        addNavButton(sidebar, VIEW_WARDROBE, "My Wardrobe");
        addNavButton(sidebar, VIEW_SAVED, "Saved Outfits");
        addNavButton(sidebar, VIEW_PROFILE, "User Profile");

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        User user = context.getAuthenticationService().getCurrentUser();
        Label userChip = new Label(user != null ? "Signed in: " + user.getFullName() : "Guest Session");
        userChip.getStyleClass().add("pill-subtle");
        userChip.setMaxWidth(Double.MAX_VALUE);

        Button logoutBtn = new Button("Logout");
        logoutBtn.getStyleClass().add("btn-outline-danger");
        logoutBtn.setMaxWidth(Double.MAX_VALUE);
        logoutBtn.setOnAction(e -> {
            cameraController.stopCamera();
            context.getAuthenticationService().logout();
            onLogout.run();
        });

        sidebar.getChildren().addAll(spacer, userChip, logoutBtn);
        return sidebar;
    }

    private void addNavButton(VBox sidebar, String key, String label) {
        Button btn = new Button(label);
        btn.getStyleClass().add("nav-button");
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setAlignment(Pos.CENTER_LEFT);
        btn.setOnAction(e -> navigateTo(key));
        navButtons.put(key, btn);
        sidebar.getChildren().add(btn);
    }

    private HBox buildTopBar() {
        HBox bar = new HBox(14);
        bar.getStyleClass().add("topbar");
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(14, 22, 14, 22));

        headerTitleLabel = new Label("Dashboard");
        headerTitleLabel.getStyleClass().add("section-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        headerPhotoPill = new Label("Photo: None loaded");
        headerPhotoPill.getStyleClass().add("pill-subtle");

        Label aiPill = new Label(context.getPoseDetector().isOnnxModelLoaded() ? "ONNX Pose Ready" : "OpenCV Fallback Ready");
        aiPill.getStyleClass().add("pill-accent");

        bar.getChildren().addAll(headerTitleLabel, spacer, headerPhotoPill, aiPill);
        return bar;
    }

    private void tryGarmentInAr(Clothing garment) {
        context.setActiveSelectedTop(garment);
        navigateTo(VIEW_TRYON);
    }

    public void navigateTo(String viewKey) {
        if (!VIEW_CAMERA.equals(viewKey)) {
            cameraController.onDeactivated();
        }

        for (Map.Entry<String, Button> entry : navButtons.entrySet()) {
            entry.getValue().getStyleClass().remove("nav-button-active");
            if (entry.getKey().equals(viewKey)) {
                entry.getValue().getStyleClass().add("nav-button-active");
            }
        }

        headerPhotoPill.setText("Photo: " + context.getActivePhotoLabel());

        switch (viewKey) {
            case VIEW_DASHBOARD -> {
                headerTitleLabel.setText("Fashion Studio Dashboard");
                rebuildDashboardHome();
                ScrollPane sp = new ScrollPane(dashboardHomeView);
                sp.setFitToWidth(true);
                sp.getStyleClass().add("transparent-scroll");
                contentHost.getChildren().setAll(sp);
            }
            case VIEW_TRYON -> {
                headerTitleLabel.setText("AR Virtual Clothing Try-On");
                tryOnController.onActivated();
                contentHost.getChildren().setAll(tryOnController.getView());
            }
            case VIEW_UPLOAD -> {
                headerTitleLabel.setText("Photo Upload, Crop & Resize");
                uploadController.syncFromActiveContext();
                contentHost.getChildren().setAll(uploadController.getView());
            }
            case VIEW_CAMERA -> {
                headerTitleLabel.setText("Live Webcam AR Mirror");
                cameraController.onActivated();
                contentHost.getChildren().setAll(cameraController.getView());
            }
            case VIEW_COLLECTION -> {
                headerTitleLabel.setText("Clothing Collection");
                collectionController.refreshData();
                contentHost.getChildren().setAll(collectionController.getView());
            }
            case VIEW_RECOMMENDATIONS -> {
                headerTitleLabel.setText("AI Outfit Recommendations");
                recommendationController.onActivated();
                contentHost.getChildren().setAll(recommendationController.getView());
            }
            case VIEW_WARDROBE -> {
                headerTitleLabel.setText("My Virtual Wardrobe");
                wardrobeController.refreshData();
                contentHost.getChildren().setAll(wardrobeController.getView());
            }
            case VIEW_SAVED -> {
                headerTitleLabel.setText("Saved Outfits & Before/After Compare");
                savedOutfitsController.onActivated();
                contentHost.getChildren().setAll(savedOutfitsController.getView());
            }
            case VIEW_PROFILE -> {
                headerTitleLabel.setText("User Profile & Fit Summary");
                rebuildProfileView();
                ScrollPane sp = new ScrollPane(profileView);
                sp.setFitToWidth(true);
                sp.getStyleClass().add("transparent-scroll");
                contentHost.getChildren().setAll(sp);
            }
            default -> {
            }
        }
    }

    private void rebuildDashboardHome() {
        dashboardHomeView.getChildren().clear();
        dashboardHomeView.setPadding(new Insets(22));

        User user = context.getAuthenticationService().getCurrentUser();
        int uid = user != null ? user.getId() : 1;

        int garmentCount = 0;
        int favCount = 0;
        int savedCount = 0;
        int comboCount = 0;
        try {
            var clothes = context.getWardrobeService().getAllClothing(uid);
            garmentCount = clothes.size();
            favCount = (int) clothes.stream().filter(Clothing::isFavorite).count();
            savedCount = context.getTryOnExportService().getSavedOutfits(uid).size();
            comboCount = context.getWardrobeService().getSavedCombinations(uid).size();
        } catch (DatabaseException ignored) {
        }

        // Welcome Hero Card
        VBox hero = new VBox(8);
        hero.getStyleClass().add("hero-card");
        hero.setPadding(new Insets(24));
        Label welcome = new Label("Welcome back, " + (user != null ? user.getFullName() : "Stylist") + "!");
        welcome.getStyleClass().add("hero-title-sm");
        Label heroSub = new Label("Upload a photograph or launch your webcam, detect body landmarks with ONNX AI, try on virtual Shirts, T-Shirts & Jackets, and generate AI outfit pairings.");
        heroSub.getStyleClass().add("hero-subtitle");
        heroSub.setWrapText(true);

        HBox heroBtns = new HBox(12);
        Button startUploadBtn = new Button("Start: Upload Photo");
        startUploadBtn.getStyleClass().add("btn-primary-gradient");
        startUploadBtn.setOnAction(e -> navigateTo(VIEW_UPLOAD));

        Button openTryOnBtn = new Button("Open AR Try-On Studio");
        openTryOnBtn.getStyleClass().add("btn-accent-pink");
        openTryOnBtn.setOnAction(e -> navigateTo(VIEW_TRYON));

        Button aiRecBtn = new Button("AI Outfit Recommendations");
        aiRecBtn.getStyleClass().add("btn-secondary");
        aiRecBtn.setOnAction(e -> navigateTo(VIEW_RECOMMENDATIONS));

        heroBtns.getChildren().addAll(startUploadBtn, openTryOnBtn, aiRecBtn);
        hero.getChildren().addAll(welcome, heroSub, heroBtns);

        // KPI Metrics Row
        HBox kpiRow = new HBox(14);
        kpiRow.getChildren().addAll(
                buildKpiCard("Clothing Catalog", String.valueOf(garmentCount), "Shirts, Tees, Jackets & Trousers"),
                buildKpiCard("Favorites", String.valueOf(favCount), "Curated personal picks"),
                buildKpiCard("Saved AR Looks", String.valueOf(savedCount), "Stored with Before/After PNGs"),
                buildKpiCard("Wardrobe Combos", String.valueOf(comboCount), "Saved multi-piece outfits")
        );

        // All 8 Module Quick Launch Tiles
        Label modulesTitle = new Label("Studio Modules");
        modulesTitle.getStyleClass().add("card-title");

        FlowPane tiles = new FlowPane(14, 14);
        tiles.getChildren().addAll(
                buildModuleTile("Virtual Try-On", "Fit Shirts, T-Shirts & Jackets onto detected landmarks", VIEW_TRYON),
                buildModuleTile("Upload Photo", "Validate JPG/PNG photos, crop & resize cleanly", VIEW_UPLOAD),
                buildModuleTile("Live Camera", "Real-time OpenCV webcam capture & live AR overlay", VIEW_CAMERA),
                buildModuleTile("Clothing Collection", "Browse all styles, colors & garment categories", VIEW_COLLECTION),
                buildModuleTile("AI Outfit Recommendations", "HSV color harmony + occasion & body-build pairing", VIEW_RECOMMENDATIONS),
                buildModuleTile("My Wardrobe", "Add custom PNG garments & save favorite combos", VIEW_WARDROBE),
                buildModuleTile("Saved Outfits", "Inspect Before/After PNGs & compare two outfits", VIEW_SAVED),
                buildModuleTile("User Profile", "Manage preferences, body fit metrics & session", VIEW_PROFILE)
        );

        // 8-Step Demonstration Guide
        VBox demoCard = new VBox(8);
        demoCard.getStyleClass().add("card-panel");
        demoCard.setPadding(new Insets(18));
        Label demoTitle = new Label("Quick Demonstration Flow");
        demoTitle.getStyleClass().add("card-title");
        Label demoSteps = new Label(
                "1. Upload Photo (or load the bundled Studio Sample Portrait)   →   " +
                "2. Detect Body Landmarks (Shoulders, Hips, Neck & Dimensions)   →   " +
                "3. Select a T-Shirt, Shirt, or Jacket in Virtual Try-On   →   " +
                "4. Switch Outfits & Compare A vs B   →   " +
                "5. Generate AI Outfit Recommendations   →   " +
                "6. Save Final Outfit PNG & View Before/After in Saved Outfits"
        );
        demoSteps.getStyleClass().add("feature-detail");
        demoSteps.setWrapText(true);
        demoCard.getChildren().addAll(demoTitle, demoSteps);

        dashboardHomeView.getChildren().addAll(hero, kpiRow, modulesTitle, tiles, demoCard);
    }

    private VBox buildKpiCard(String title, String value, String caption) {
        VBox card = new VBox(4);
        card.getStyleClass().add("kpi-card");
        card.setPadding(new Insets(16));
        HBox.setHgrow(card, Priority.ALWAYS);

        Label v = new Label(value);
        v.getStyleClass().add("kpi-value");
        Label t = new Label(title);
        t.getStyleClass().add("garment-name");
        Label c = new Label(caption);
        c.getStyleClass().add("muted-caption");
        c.setWrapText(true);

        card.getChildren().addAll(v, t, c);
        return card;
    }

    private VBox buildModuleTile(String title, String desc, String targetView) {
        VBox tile = new VBox(8);
        tile.getStyleClass().add("module-tile");
        tile.setPrefWidth(250);
        tile.setPadding(new Insets(16));

        Label t = new Label(title);
        t.getStyleClass().add("garment-name");
        Label d = new Label(desc);
        d.getStyleClass().add("garment-meta");
        d.setWrapText(true);

        Button openBtn = new Button("Open Module →");
        openBtn.getStyleClass().add("btn-secondary-small");
        openBtn.setOnAction(e -> navigateTo(targetView));

        tile.setOnMouseClicked(e -> navigateTo(targetView));
        tile.getChildren().addAll(t, d, openBtn);
        return tile;
    }

    private void rebuildProfileView() {
        profileView.getChildren().clear();
        profileView.setPadding(new Insets(22));

        User user = context.getAuthenticationService().getCurrentUser();
        if (user == null) {
            return;
        }

        VBox card = new VBox(14);
        card.getStyleClass().add("card-panel");
        card.setPadding(new Insets(24));
        card.setMaxWidth(720);

        Label heading = new Label("User Profile & Style Preferences");
        heading.getStyleClass().add("card-title");

        Label info = new Label(String.format(
                "Full Name: %s\nUsername: @%s\nEmail: %s\nMember Since: %s",
                user.getFullName(), user.getUsername(), user.getEmail(), user.getCreatedAt()
        ));
        info.getStyleClass().add("feature-detail");

        ComboBox<String> styleBox = new ComboBox<>();
        styleBox.getItems().addAll("Casual", "Smart Casual", "Formal", "Streetwear", "Minimalist", "Evening");
        styleBox.setValue(user.getPreferredStyle());

        ComboBox<String> colorBox = new ComboBox<>();
        colorBox.getItems().addAll("Navy", "Black", "Lavender", "White", "Crimson", "Indigo", "Plum");
        colorBox.setValue(user.getFavoriteColor());

        Label saveStatus = new Label();
        saveStatus.getStyleClass().add("info-banner");
        saveStatus.setVisible(false);
        saveStatus.setManaged(false);

        Button savePrefBtn = new Button("Save Style Preferences");
        savePrefBtn.getStyleClass().add("btn-primary-gradient");
        savePrefBtn.setOnAction(e -> {
            try {
                context.getAuthenticationService().updateProfilePreferences(styleBox.getValue(), colorBox.getValue());
                saveStatus.setText("Saved style preferences to SQLite!");
                saveStatus.setVisible(true);
                saveStatus.setManaged(true);
            } catch (DatabaseException ex) {
                saveStatus.setText("Failed to update preferences: " + ex.getMessage());
                saveStatus.setVisible(true);
                saveStatus.setManaged(true);
            }
        });

        PoseLandmarks pose = context.getActivePoseLandmarks();
        Label bodySummary = new Label(pose != null
                ? "Active Body Scan: " + pose.formatDimensionsSummary() + " (" + pose.getDetectionMethod() + ")"
                : "No body landmarks detected in current session yet.");
        bodySummary.getStyleClass().add("muted-caption");
        bodySummary.setWrapText(true);

        Button logoutBtn = new Button("Sign Out of FitMirror AR");
        logoutBtn.getStyleClass().add("btn-outline-danger");
        logoutBtn.setOnAction(e -> {
            cameraController.stopCamera();
            context.getAuthenticationService().logout();
            onLogout.run();
        });

        card.getChildren().addAll(
                heading, info,
                new HBox(12, new VBox(4, new Label("Preferred Style"), styleBox),
                        new VBox(4, new Label("Favorite Color"), colorBox)),
                savePrefBtn, saveStatus, bodySummary, logoutBtn
        );

        profileView.getChildren().add(card);
    }
}
