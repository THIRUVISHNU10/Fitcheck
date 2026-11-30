package controller;

import app.AppContext;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import util.AuthenticationException;
import util.DatabaseException;

/**
 * Handles Login and User Registration screens backed by SQLite authentication.
 */
public class AuthController {
    private final AppContext context;
    private final Runnable onLoginSuccess;
    private final BorderPane root;

    public AuthController(AppContext context, Runnable onLoginSuccess) {
        this.context = context;
        this.onLoginSuccess = onLoginSuccess;
        this.root = buildView();
    }

    public Parent getView() {
        return root;
    }

    private BorderPane buildView() {
        BorderPane pane = new BorderPane();
        pane.getStyleClass().add("auth-root");

        HBox container = new HBox(32);
        container.setAlignment(Pos.CENTER);
        container.setPadding(new Insets(40));

        // Left Brand Showcase Panel
        VBox brandPanel = new VBox(18);
        brandPanel.getStyleClass().add("auth-brand-card");
        brandPanel.setPrefWidth(460);
        brandPanel.setMaxWidth(480);
        brandPanel.setAlignment(Pos.CENTER_LEFT);
        brandPanel.setPadding(new Insets(38));

        Label badge = new Label("100% PURE JAVA  •  AI + AR ENGINE");
        badge.getStyleClass().add("pill-accent");

        Label title = new Label("FitMirror AR");
        title.getStyleClass().add("hero-title");

        Label subtitle = new Label("AI-Powered Virtual Clothing Try-On & Intelligent Outfit Recommendation System");
        subtitle.getStyleClass().add("hero-subtitle");
        subtitle.setWrapText(true);

        VBox featureList = new VBox(12);
        featureList.setPadding(new Insets(10, 0, 8, 0));
        featureList.getChildren().addAll(
                buildFeatureRow("ONNX Pose Estimation", "Detects shoulders, hips, neck & torso proportions in Java"),
                buildFeatureRow("Dynamic AR Try-On", "Scales, rotates & blends PNG garments over body landmarks"),
                buildFeatureRow("Live Webcam & Compare", "Real-time OpenCV capture, before/after & dual outfit compare"),
                buildFeatureRow("AI Style Advisor", "HSV color harmony + occasion-aware outfit recommendations")
        );

        Label engineInfo = new Label("AI Status: " + context.getPoseDetector().getEngineStatus());
        engineInfo.getStyleClass().add("muted-caption");
        engineInfo.setWrapText(true);

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        brandPanel.getChildren().addAll(badge, title, subtitle, featureList, spacer, engineInfo);

        // Right Login / Register Form Card
        VBox formCard = new VBox(16);
        formCard.getStyleClass().add("auth-form-card");
        formCard.setPrefWidth(440);
        formCard.setMaxWidth(460);
        formCard.setPadding(new Insets(32));

        Label formHeading = new Label("Welcome Back");
        formHeading.getStyleClass().add("section-title");

        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getStyleClass().add("modern-tabs");

        Tab loginTab = new Tab("Sign In", buildLoginPane());
        Tab registerTab = new Tab("Create Account", buildRegisterPane());
        tabs.getTabs().addAll(loginTab, registerTab);

        tabs.getSelectionModel().selectedItemProperty().addListener((obs, oldT, newT) -> {
            formHeading.setText(newT == loginTab ? "Welcome Back" : "Join FitMirror AR");
        });

        formCard.getChildren().addAll(formHeading, tabs);
        container.getChildren().addAll(brandPanel, formCard);
        pane.setCenter(container);
        return pane;
    }

    private VBox buildFeatureRow(String heading, String detail) {
        VBox box = new VBox(2);
        box.getStyleClass().add("feature-item");
        Label h = new Label("✦  " + heading);
        h.getStyleClass().add("feature-heading");
        Label d = new Label(detail);
        d.getStyleClass().add("feature-detail");
        d.setWrapText(true);
        box.getChildren().addAll(h, d);
        return box;
    }

    private VBox buildLoginPane() {
        VBox box = new VBox(14);
        box.setPadding(new Insets(18, 4, 4, 4));

        Label userLbl = new Label("Username or Email");
        userLbl.getStyleClass().add("field-label");
        TextField userField = new TextField();
        userField.setPromptText("Enter username or email");
        userField.getStyleClass().add("modern-input");

        Label passLbl = new Label("Password");
        passLbl.getStyleClass().add("field-label");
        PasswordField passField = new PasswordField();
        passField.setPromptText("Enter your password");
        passField.getStyleClass().add("modern-input");

        Label statusLabel = new Label();
        statusLabel.getStyleClass().add("error-banner");
        statusLabel.setVisible(false);
        statusLabel.setManaged(false);
        statusLabel.setWrapText(true);

        Button loginBtn = new Button("Sign In to FitMirror Studio");
        loginBtn.getStyleClass().add("btn-primary-gradient");
        loginBtn.setMaxWidth(Double.MAX_VALUE);

        Button demoBtn = new Button("Quick Fill Demo Account (demo / Demo@123)");
        demoBtn.getStyleClass().add("btn-secondary");
        demoBtn.setMaxWidth(Double.MAX_VALUE);
        demoBtn.setOnAction(e -> {
            userField.setText("demo");
            passField.setText("Demo@123");
            statusLabel.setVisible(false);
            statusLabel.setManaged(false);
        });

        Runnable attemptLogin = () -> {
            try {
                context.getAuthenticationService().login(userField.getText(), passField.getText());
                onLoginSuccess.run();
            } catch (AuthenticationException | DatabaseException ex) {
                statusLabel.setText(ex.getMessage());
                statusLabel.setVisible(true);
                statusLabel.setManaged(true);
            }
        };

        loginBtn.setOnAction(e -> attemptLogin.run());
        passField.setOnAction(e -> attemptLogin.run());

        box.getChildren().addAll(userLbl, userField, passLbl, passField, statusLabel, loginBtn, demoBtn);
        return box;
    }

    private VBox buildRegisterPane() {
        VBox box = new VBox(10);
        box.setPadding(new Insets(14, 4, 4, 4));

        TextField fullNameField = new TextField();
        fullNameField.setPromptText("Full Name (e.g., Priya Sharma)");
        fullNameField.getStyleClass().add("modern-input");

        TextField usernameField = new TextField();
        usernameField.setPromptText("Username (letters, numbers, _)");
        usernameField.getStyleClass().add("modern-input");

        TextField emailField = new TextField();
        emailField.setPromptText("Email Address");
        emailField.getStyleClass().add("modern-input");

        PasswordField passField = new PasswordField();
        passField.setPromptText("Password (min 6 characters)");
        passField.getStyleClass().add("modern-input");

        HBox prefRow = new HBox(10);
        ComboBox<String> styleBox = new ComboBox<>();
        styleBox.getItems().addAll("Casual", "Smart Casual", "Formal", "Streetwear", "Minimalist", "Evening");
        styleBox.setValue("Smart Casual");
        styleBox.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(styleBox, Priority.ALWAYS);

        ComboBox<String> colorBox = new ComboBox<>();
        colorBox.getItems().addAll("Navy", "Black", "Lavender", "White", "Crimson", "Indigo", "Plum");
        colorBox.setValue("Navy");
        colorBox.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(colorBox, Priority.ALWAYS);
        prefRow.getChildren().addAll(styleBox, colorBox);

        Label statusLabel = new Label();
        statusLabel.getStyleClass().add("error-banner");
        statusLabel.setVisible(false);
        statusLabel.setManaged(false);
        statusLabel.setWrapText(true);

        Button registerBtn = new Button("Create Account & Launch Studio");
        registerBtn.getStyleClass().add("btn-primary-gradient");
        registerBtn.setMaxWidth(Double.MAX_VALUE);

        registerBtn.setOnAction(e -> {
            try {
                context.getAuthenticationService().register(
                        usernameField.getText(),
                        fullNameField.getText(),
                        emailField.getText(),
                        passField.getText(),
                        styleBox.getValue(),
                        colorBox.getValue()
                );
                onLoginSuccess.run();
            } catch (AuthenticationException | DatabaseException ex) {
                statusLabel.setText(ex.getMessage());
                statusLabel.setVisible(true);
                statusLabel.setManaged(true);
            }
        });

        box.getChildren().addAll(
                labeledField("Full Name", fullNameField),
                labeledField("Username", usernameField),
                labeledField("Email", emailField),
                labeledField("Password", passField),
                labeledField("Preferred Style & Favorite Color", prefRow),
                statusLabel,
                registerBtn
        );
        return box;
    }

    private VBox labeledField(String caption, javafx.scene.Node control) {
        VBox wrapper = new VBox(4);
        Label lbl = new Label(caption);
        lbl.getStyleClass().add("field-label");
        wrapper.getChildren().addAll(lbl, control);
        return wrapper;
    }
}
