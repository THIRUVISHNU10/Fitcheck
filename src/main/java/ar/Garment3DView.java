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
 * Hardware-accelerated JavaFX 3D Garment Mesh Viewer using separate Front and Back
 * textured TriangleMesh shells, PhongMaterial, PerspectiveCamera, and 360-degree spin.
 */
public class Garment3DView extends VBox {
    private static final int GRID_COLS = 28;
    private static final int GRID_ROWS = 30;

    private final Rotate rotateX = new Rotate(4, Rotate.X_AXIS);
    private final Rotate rotateY = new Rotate(0, Rotate.Y_AXIS);
    private final Rotate rotateZ = new Rotate(0, Rotate.Z_AXIS);

    private MeshView frontShell;
    private MeshView backShell;
    private Group garmentGroup;
    private PhongMaterial frontMaterial;
    private PhongMaterial backMaterial;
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

        HBox header = new HBox(6);
        header.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label("3D Garment (Front & Back)");
        title.getStyleClass().add("field-label");
        HBox.setHgrow(title, Priority.ALWAYS);

        Button flipBtn = new Button("Flip 180°");
        flipBtn.getStyleClass().add("btn-secondary-small");
        flipBtn.setOnAction(e -> rotateY.setAngle((rotateY.getAngle() + 180.0) % 360.0));

        Button resetBtn = new Button("Reset");
        resetBtn.getStyleClass().add("btn-secondary-small");
        resetBtn.setOnAction(e -> {
            rotateX.setAngle(4);
            rotateY.setAngle(0);
            rotateZ.setAngle(0);
        });
        header.getChildren().addAll(title, flipBtn, resetBtn);

        captionLabel = new Label("Drag 360° or click Flip 180° to inspect Front & Back in 3D");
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
            Label fallback = new Label("3D Preview active on Desktop display.\nLive 3D AR Mesh runs directly on camera.");
            fallback.getStyleClass().add("muted-caption");
            fallback.setWrapText(true);
            viewport.getChildren().add(fallback);
        }

        getChildren().addAll(header, viewport, captionLabel);
    }

    private SubScene create3DSubScene(double width, double height) {
        frontMaterial = new PhongMaterial();
        frontMaterial.setSpecularColor(Color.rgb(255, 255, 255, 0.25));
        frontMaterial.setSpecularPower(22.0);

        backMaterial = new PhongMaterial();
        backMaterial.setSpecularColor(Color.rgb(255, 255, 255, 0.22));
        backMaterial.setSpecularPower(22.0);

        TriangleMesh frontMesh = buildContouredClothShell(true);
        TriangleMesh backMesh = buildContouredClothShell(false);

        frontShell = new MeshView(frontMesh);
        frontShell.setMaterial(frontMaterial);
        frontShell.setDrawMode(DrawMode.FILL);
        frontShell.setCullFace(CullFace.BACK);

        backShell = new MeshView(backMesh);
        backShell.setMaterial(backMaterial);
        backShell.setDrawMode(DrawMode.FILL);
        backShell.setCullFace(CullFace.BACK);

        garmentGroup = new Group(frontShell, backShell);
        garmentGroup.getTransforms().addAll(rotateY, rotateX, rotateZ);

        AmbientLight ambient = new AmbientLight(Color.rgb(215, 215, 225));
        PointLight keyLight = new PointLight(Color.rgb(255, 252, 255));
        keyLight.setTranslateX(140);
        keyLight.setTranslateY(-180);
        keyLight.setTranslateZ(-340);

        PointLight backLight = new PointLight(Color.rgb(245, 240, 255));
        backLight.setTranslateX(-140);
        backLight.setTranslateY(-120);
        backLight.setTranslateZ(340);

        Group world = new Group(garmentGroup, ambient, keyLight, backLight);

        PerspectiveCamera camera = new PerspectiveCamera(true);
        camera.setFieldOfView(35);
        camera.setNearClip(0.1);
        camera.setFarClip(2000.0);
        camera.setTranslateZ(-500);

        SubScene subScene = new SubScene(world, width, height, true, SceneAntialiasing.BALANCED);
        subScene.setFill(Color.web("#EEF2FF"));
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

                double normChest = (u - 0.5) / 0.48;
                double cyl = Math.sqrt(Math.max(0.0, 1.0 - normChest * normChest));
                double verticalProfile = 0.65 + 0.35 * Math.sin(Math.min(1.0, Math.max(0.0, v)) * Math.PI);
                double chestArch = (v > 0.14 && v < 0.55) ? Math.sin(((v - 0.14) / 0.41) * Math.PI) * 10.0 : 0.0;
                double z = zSign * (cyl * 34.0 * verticalProfile + chestArch * cyl);
                if (!frontSide) {
                    z *= 0.88;
                }

                mesh.getPoints().addAll((float) x, (float) y, (float) z);
                // Mirror U on back shell so texture reads left-to-right when viewed from behind
                float texU = frontSide ? u : (1.0f - u);
                mesh.getTexCoords().addAll(texU, v);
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

    public void setTuning(double widthScale, double depthScale) {
        if (garmentGroup == null) {
            return;
        }
        garmentGroup.setScaleX(Math.max(0.7, Math.min(1.4, widthScale)));
        garmentGroup.setScaleZ(Math.max(0.25, Math.min(1.6, depthScale)));
    }

    public void setGarment(Clothing garment) {
        if (garment == null || frontMaterial == null) {
            return;
        }
        if (garmentGroup != null) {
            double hScale = "DRESS".equals(garment.getTypeCode()) ? 1.14
                    : "TROUSERS".equals(garment.getTypeCode()) ? 1.10 : 1.0;
            garmentGroup.setScaleY(hScale);
        }
        Image frontTex = ImageFxConverter.loadFxImage(garment.getImagePath(), garment.isResourceAsset());
        Image backTex = ImageFxConverter.loadFxImage(garment.getBackImagePath(), garment.isResourceAsset());
        if (frontTex != null) {
            frontMaterial.setDiffuseMap(frontTex);
        }
        if (backTex != null) {
            backMaterial.setDiffuseMap(backTex);
        } else if (frontTex != null) {
            backMaterial.setDiffuseMap(frontTex);
        }
        captionLabel.setText("3D Front & Back: " + garment.getName());
    }

    public void syncWithPose(PoseLandmarks pose) {
        if (pose == null || userDragging) {
            return;
        }
        double targetYaw = pose.isBackFacing() ? (180.0 - pose.getBodyYawDeg()) : (-pose.getBodyYawDeg() * 0.9);
        rotateY.setAngle(targetYaw);
        rotateZ.setAngle(pose.getShoulderAngleDeg() * 0.75);
        rotateX.setAngle(4.0 + pose.getBodyPitchDeg() * 0.5);
    }
}
