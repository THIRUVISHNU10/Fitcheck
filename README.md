# FitMirror AR — AI-Powered Virtual Clothing Try-On & Outfit Recommendation System

**100% Pure Java Desktop Application** built with **JavaFX**, **OpenCV Java**, **ONNX Runtime Java**, **SQLite JDBC**, and **Maven** (ready for Eclipse IDE).

---

## Key Capabilities (All 9 Modules)

1. **Login & Registration (`AuthController`, `AuthenticationService`)**:
   - PBKDF2-HMAC-SHA256 password hashing with per-user salt stored in SQLite `users`.
   - Starter demo account included: **`demo` / `Demo@123`** (or register a new account anytime).
2. **Fashion Studio Dashboard (`MainDashboardController`)**:
   - Dark navy & crisp white theme with soft purple (`#8B5CF6`) and pink (`#EC4899`) accents.
   - Sidebar navigation covering all 8 functional workspaces + logout.
3. **Photo Upload, Crop & Resize (`PhotoUploadController`, `ImageProcessor`)**:
   - Validates `.jpg`, `.jpeg`, `.png` extensions and magic-byte signatures.
   - Drag-and-drop upload, interactive mouse-drag cropping, resizing, replacement, and bundled studio portrait.
4. **AI Body Landmark Detection (`PoseDetector`)**:
   - Executes **MoveNet SinglePose Lightning (`movenet_singlepose_lightning.onnx`)** in Java via **ONNX Runtime Java**.
   - Detects `leftShoulder`, `rightShoulder`, `leftHip`, `rightHip`, `neckPosition`, shoulder width (px), torso height (px), shoulder tilt angle, body build, and recommended size (`S`/`M`/`L`/`XL`).
   - Includes an automatic **OpenCV Vision Fallback** (Haar face + torso contour silhouette scanner) if the ONNX file is absent or confidence is too low.
5. **AR Virtual Clothing Try-On (`TryOnStudioController`, `ClothingOverlay`)**:
   - Dynamically scales, rotates (`Imgproc.warpAffine`), and alpha-blends transparent PNG garments (`TShirt`, `Shirt`, `Jacket`) anchored to detected neck & shoulder landmarks.
   - Interactive fit tuning (scale, X/Y shift, tilt, opacity), zoom/reset, Pin Outfit A & Compare A vs B, Before/After mode, and PNG export.
6. **Live Webcam AR Mirror (`LiveCameraController`, `CameraManager`)**:
   - Real-time OpenCV `VideoCapture` stream with live pose landmarks, AR garment overlay, horizontal mirror toggle, and snapshot capture into the Try-On Studio.
7. **AI Outfit Recommendation (`RecommendationController`, `OutfitRecommendationService`)**:
   - Pure Java HSV color-wheel harmony scoring, occasion matching (`Casual`, `Formal`, `Party`), style/color preference alignment, and anthropometric body-fit synergy with plain-English explanations.
8. **Clothing Collection & My Wardrobe (`CollectionWardrobeController`, `WardrobeService`)**:
   - Browse catalog by category or search keyword, toggle favorites, upload custom transparent PNG garments, remove custom items, and save multi-garment outfit combinations.
9. **Saved Outfits & Before/After Compare (`SavedOutfitsController`, `TryOnExportService`)**:
   - Saves composite PNGs + before/after snapshots to `exports/` and SQLite `saved_outfits`, enabling side-by-side comparison of any two saved looks.

---

## Java OOP Architecture

| Package | Key Classes & Interfaces | OOP Concepts Demonstrated |
|---|---|---|
| `app` | `Launcher`, `FitMirrorApp`, `AppContext` | Entrypoint decoupling, Dependency Injection |
| `model` | `RenderableGarment` (interface), `Clothing` (abstract), `Shirt`, `TShirt`, `Jacket`, `Trousers`, `User`, `Outfit`, `OutfitRecommendation`, `PoseLandmarks`, `SavedOutfit` | Abstraction, Inheritance, Polymorphism, Encapsulation, Interfaces |
| `ai` | `PoseEstimationEngine` (interface), `PoseDetector`, `ImageProcessor` | Interface-driven engine abstraction, ONNX & OpenCV Vision |
| `ar` | `OverlayRenderer` (interface), `ClothingOverlay` | Dynamic landmark math & affine warping |
| `camera` | `CameraManager` | Concurrent background capture, `AutoCloseable` |
| `database` | `DatabaseManager` | SQLite JDBC (`users`, `clothing`, `outfits`, `saved_outfits`, `recommendations`) |
| `service` | `AuthenticationService`, `WardrobeService`, `RecommendationEngine`, `OutfitRecommendationService`, `TryOnExportService` | Service layer separation, business logic |
| `controller` | `AuthController`, `MainDashboardController`, `TryOnStudioController`, `PhotoUploadController`, `LiveCameraController`, `CollectionWardrobeController`, `RecommendationController`, `SavedOutfitsController` | MVC UI separation |
| `util` | `FitMirrorException` hierarchy, `AppConfig`, `PasswordHasher`, `ImageFxConverter`, `AssetGenerator` | Custom exception handling, file & image I/O |

---

## Running in Eclipse IDE

1. Open **Eclipse IDE** -> **File -> Import... -> Maven -> Existing Maven Projects**.
2. Browse to `d:\FITCHECK_VR` and click **Finish** (wait for Eclipse `m2e` to resolve Maven dependencies).
3. Ensure Project JRE is **Java 21+** (tested with OpenJDK 25 / Java 21).
4. Expand `src/main/java/app/Launcher.java` -> Right-click -> **Run As -> Java Application**.
   - *(Using `Launcher.java` avoids manual `--module-path` VM flags in Eclipse.)*

### Running from Terminal (Maven / Maven Wrapper)

```powershell
# Run automated JUnit 5 verification suite
.\mvnw.cmd test

# Launch JavaFX Desktop App
.\mvnw.cmd javafx:run
```

---

## Pretrained ONNX Pose Model Setup

The project uses **MoveNet SinglePose Lightning (ONNX)** placed at:
- `src/main/resources/models/movenet_singlepose_lightning.onnx`

If the ONNX model file is missing, `PoseDetector` automatically falls back to its built-in **OpenCV Computer Vision Fallback** so the application never crashes. To obtain or restore the official model manually:

```powershell
curl.exe -L "https://huggingface.co/Xenova/movenet-singlepose-lightning/resolve/main/onnx/model.onnx" -o "src/main/resources/models/movenet_singlepose_lightning.onnx"
```

---

## 8-Step Live Demonstration Script

1. Launch **FitMirror AR** (`Launcher.java`) and click **Quick Fill Demo Account (`demo` / `Demo@123`)** -> **Sign In**.
2. Click **Upload Photo**, upload any upright JPG/PNG photograph (or click **Load Studio Sample Photo**), optionally crop/resize, and click **Detect Landmarks & Try On →**.
3. Inspect the detected **Left Shoulder, Right Shoulder, Left Hip, Right Hip, Neck**, shoulder width (`px`), and recommended size.
4. Select any **T-Shirt** from the right **Outfit Selection Panel** — observe the garment automatically scaled and rotated onto the body.
5. Click **Pin Outfit A**, select a **Shirt** or **Jacket**, and toggle **Compare A vs B** or **Before / After**.
6. Open **AI Recommendations**, choose **Casual / Formal / Party**, click **Generate AI Recommendations**, and review compatibility scores and explanations.
7. Click **Try Top in AR** on any recommended outfit.
8. Click **Save Outfit (PNG + DB)**, then open **Saved Outfits** to inspect the saved Before/After PNGs.
