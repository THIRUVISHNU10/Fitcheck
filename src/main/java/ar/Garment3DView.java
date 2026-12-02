package ar;

import javafx.application.ConditionalFeature;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.AmbientLight;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.PointLight;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.DrawMode;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Rotate;
import model.Clothing;
import model.PoseLandmarks;
import util.ImageFxConverter;

/**
 * Hardware-accelerated JavaFX 3D Garment Mesh Viewer using TriangleMesh, PhongMaterial,
 * PerspectiveCamera, and lighting. Supports interactive 360-degree mouse orbit and
 * real-time body yaw/tilt synchronization from MoveNet pose landmarks.
 */
public class Garment3DView extends VBox {
    private static final int GRID_COLS = 28;
    private static final int GRID_ROWS = 30;

    private final Rotate rotateX = new Rotate(4, Rotate.X_AXIS);
    private final Rotate rotateY = new Rotate(0, Rotate.Y_AXIS);
    private final Rotate rotateZ = new Rotate(0, Rotate.Z_AXIS);

    private MeshView frontShell;
    private MeshView backShell;
    private PhongMaterial material;
    private Label captionLabel;
    private boolean userDragging = false;
    private double anchorMouseX;
    private double anchorMouseY;
    private double anchorAngleY;
    private double anchorAngleX;

    public Garment3DView(double width, double height) {
        setSpacing(8);
        setPadding(new Insets(10));
        getStyleClass().add("subpanel");

        HBox header = new HBox(8);
        header.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label("3D Garment Mesh Model");
        title.getStyleClass().add("field-label");
        HBox.setHgrow(title, Priority.ALWAYS);

        Button resetBtn = new Button("Reset 3D");
        resetBtn.getStyleClass().add("btn-secondary-small");
        resetBtn.setOnAction(e -> {
            rotateX.setAngle(4);
            rotateY.setAngle(0);
            rotateZ.setAngle(0);
        });
        header.getChildren().addAll(title, resetBtn);

        captionLabel = new Label("Drag to spin 360° • Syncs with live body Yaw & Tilt");
        captionLabel.getStyleClass().add("muted-caption");
        captionLabel.setWrapText(true);

        StackPane viewport = new StackPane();
        viewport.getStyleClass().add("preview-stage");
        viewport.setMinSize(width, height);
        viewport.setPrefSize(width, height);

        if (Platform.isSupported(ConditionalFeature.SCENE3D)) {
            SubScene subScene = create3DSubScene(width, height);
            viewport.getChildren().add(subScene);
        } else {
            Label fallback = new Label("3D Preview active on GPU/Desktop display.\nLive 3D AR Mesh runs directly on camera.");
            fallback.getStyleClass().add("muted-caption");
            fallback.setWrapText(true);
            viewport.getChildren().add(fallback);
        }

        getChildren().addAll(header, viewport, captionLabel);
    }

    private SubScene create3DSubScene(double width, double height) {
        material = new PhongMaterial();
        material.setSpecularColor(Color.rgb(220, 220, 240, 0.35));
        material.setSpecularPower(18.0);

        TriangleMesh frontMesh = buildContouredClothShell(true);
        TriangleMesh backMesh = buildContouredClothShell(false);

        frontShell = new MeshView(frontMesh);
        frontShell.setMaterial(material);
        frontShell.setDrawMode(DrawMode.FILL);
        frontShell.setCullFace(CullFace.NONE);

        backShell = new MeshView(backMesh);
        backShell.setMaterial(material);
        backShell.setDrawMode(DrawMode.FILL);
        backShell.setCullFace(CullFace.NONE);

        Group garmentGroup = new Group(frontShell, backShell);
        garmentGroup.getTransforms().addAll(rotateY, rotateX, rotateZ);

        AmbientLight ambient = new AmbientLight(Color.rgb(195, 195, 215));
        PointLight keyLight = new PointLight(Color.rgb(255, 248, 255));
        keyLight.setTranslateX(140);
        keyLight.setTranslateY(-180);
        keyLight.setTranslateZ(-340);

        PointLight rimLight = new PointLight(Color.rgb(167, 139, 250));
        rimLight.setTranslateX(-220);
        rimLight.setTranslateY(60);
        rimLight.setTranslateZ(180);

        Group world = new Group(garmentGroup, ambient, keyLight, rimLight);

        PerspectiveCamera camera = new PerspectiveCamera(true);
        camera.setFieldOfView(35);
        camera.setNearClip(0.1);
        camera.setFarClip(2000.0);
        camera.setTranslateZ(-500);

        SubScene subScene = new SubScene(world, width, height, true, SceneAntialiasing.BALANCED);
        subScene.setFill(Color.web("#090E1A"));
        subScene.setCamera(camera);

        subScene.setOnMousePressed(e -> {
            userDragging = true;
            anchorMouseX = e.getSceneX();
            anchorMouseY = e.getSceneY();
            anchorAngleY = rotateY.getAngle();
            anchorAngleX = rotateX.getAngle();
        });
        subScene.setOnMouseDragged(e -> {
            double dx = e.getSceneX() - anchorMouseX;
            double dy = e.getSceneY() - anchorMouseY;
            rotateY.setAngle(anchorAngleY + dx * 0.65);
            rotateX.setAngle(Math.max(-45, Math.min(45, anchorAngleX - dy * 0.45)));
        });
        subScene.setOnMouseReleased(e -> userDragging = false);

        return subScene;
    }

    /**
     * Generates a contoured 3D volumetric cloth surface mesh (chest bulge, shoulder taper,
     * waist contour, and sleeve curvature) mapped cleanly to garment PNG UV coordinates.
     */
    private TriangleMesh buildContouredClothShell(boolean frontSide) {
        TriangleMesh mesh = new TriangleMesh();
        double meshW = 210.0;
        double meshH = 245.0;
        double zSign = frontSide ? -1.0 : 1.0;

        for (int r = 0; r <= GRID_ROWS; r++) {
            float v = (float) r / GRID_ROWS;
            double y = (v - 0.5) * meshH;

            for (int c = 0; c <= GRID_COLS; c++) {
                float u = (float) c / GRID_COLS;
                double x = (u - 0.5) * meshW;

                // Anatomical 3D torso cylinder depth profile (peaks at center chest, tapers at sides/sleeves)
                double normChest = (u - 0.5) / 0.48;
                double cyl = Math.sqrt(Math.max(0.0, 1.0 - normChest * normChest));
                double verticalProfile = 0.65 + 0.35 * Math.sin(Math.min(1.0, Math.max(0.0, v)) * Math.PI);
                double chestArch = (v > 0.14 && v < 0.55) ? Math.sin(((v - 0.14) / 0.41) * Math.PI) * 10.0 : 0.0;
                double z = zSign * (cyl * 34.0 * verticalProfile + chestArch * cyl);

                // Slight natural forward shoulder drape
                if (!frontSide) {
                    z *= 0.85;
                }

                mesh.getPoints().addAll((float) x, (float) y, (float) z);
                mesh.getTexCoords().addAll(u, v);
            }
        }

        int stride = GRID_COLS + 1;
        for (int r = 0; r < GRID_ROWS; r++) {
            for (int c = 0; c < GRID_COLS; c++) {
                int p00 = r * stride + c;
                int p10 = p00 + 1;
                int p01 = p00 + stride;
                int p11 = p01 + 1;

                if (frontSide) {
                    mesh.getFaces().addAll(
                            p00, p00, p01, p01, p11, p11,
                            p00, p00, p11, p11, p10, p10
                    );
                } else {
                    mesh.getFaces().addAll(
                            p00, p00, p11, p11, p01, p01,
                            p00, p00, p10, p10, p11, p11
                    );
                }
            }
        }
        return mesh;
    }

    public void setGarment(Clothing garment) {
        if (garment == null || material == null) {
            return;
        }
        Image texture = ImageFxConverter.loadFxImage(garment.getImagePath(), garment.isResourceAsset());
        if (texture != null) {
            material.setDiffuseMap(texture);
            captionLabel.setText("3D Model: " + garment.getName() + " • Drag to spin 360°");
        }
    }

    public void syncWithPose(PoseLandmarks pose) {
        if (pose == null || userDragging) {
            return;
        }
        rotateY.setAngle(-pose.getBodyYawDeg() * 0.9);
        rotateZ.setAngle(pose.getShoulderAngleDeg() * 0.75);
        rotateX.setAngle(4.0 + pose.getBodyPitchDeg() * 0.5);
    }
}
