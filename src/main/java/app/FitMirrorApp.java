package app;

import controller.AuthController;
import controller.MainDashboardController;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import util.AssetGenerator;
import util.DatabaseException;

/**
 * Main JavaFX Application class initializing FitMirror AR services, styles, and primary navigation.
 */
public class FitMirrorApp extends Application {
    private AppContext context;
    private Stage primaryStage;

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        try {
            // Ensure sample assets exist if running from a clean workspace.
            AssetGenerator.ensureBundledAssetsPresent();
            this.context = new AppContext();

            primaryStage.setTitle("FitMirror AR — AI Virtual Clothing Try-On & Outfit Studio");
            primaryStage.setMinWidth(1120);
            primaryStage.setMinHeight(720);

            showAuthView();
            primaryStage.show();
        } catch (DatabaseException e) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Startup Error");
            alert.setHeaderText("Failed to initialize FitMirror AR Database");
            alert.setContentText(e.getMessage());
            alert.showAndWait();
        }
    }

    public void showAuthView() {
        if (context != null) {
            context.getCameraManager().stopCamera();
        }
        AuthController authController = new AuthController(context, this::showDashboardView);
        Scene scene = new Scene(authController.getView(), 1160, 760);
        applyTheme(scene);
        primaryStage.setScene(scene);
        primaryStage.centerOnScreen();
    }

    public void showDashboardView() {
        MainDashboardController dashboard = new MainDashboardController(context, this::showAuthView);
        Scene scene = new Scene(dashboard.getView(), 1340, 840);
        applyTheme(scene);
        primaryStage.setScene(scene);
        primaryStage.centerOnScreen();
    }

    private void applyTheme(Scene scene) {
        var cssUrl = FitMirrorApp.class.getResource("/css/fitmirror.css");
        if (cssUrl != null) {
            scene.getStylesheets().add(cssUrl.toExternalForm());
        }
    }

    @Override
    public void stop() {
        if (context != null) {
            context.close();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
