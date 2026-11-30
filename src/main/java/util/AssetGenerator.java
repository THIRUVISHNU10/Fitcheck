package util;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Generates high-resolution transparent PNG garment assets and a sample studio portrait
 * when missing, ensuring every bundled asset matches exact AR shoulder/collar anchor geometry.
 */
public final class AssetGenerator {
    private static final int GARMENT_W = 600;
    private static final int GARMENT_H = 700;

    private AssetGenerator() {
    }

    public static void main(String[] args) throws IOException {
        Path resRoot = Paths.get("src/main/resources");
        generateAllAssets(resRoot);
        System.out.println("Generated FitMirror AR sample assets in " + resRoot.toAbsolutePath());
    }

    public static void ensureBundledAssetsPresent() {
        // Check if classpath resources already exist (packaged JAR or populated resources).
        if (AssetGenerator.class.getResource("/clothing/tshirt_obsidian_crew.png") != null
                && AssetGenerator.class.getResource("/images/sample_person.png") != null) {
            return;
        }
        try {
            generateAllAssets(Paths.get("src/main/resources"));
        } catch (IOException ignored) {
            // Non-fatal if resources are read-only at runtime.
        }
    }

    public static void generateAllAssets(Path resourcesRoot) throws IOException {
        Path clothingDir = resourcesRoot.resolve("clothing");
        Path imagesDir = resourcesRoot.resolve("images");
        Files.createDirectories(clothingDir);
        Files.createDirectories(imagesDir);

        // T-Shirts
        writeGarmentIfMissing(clothingDir.resolve("tshirt_obsidian_crew.png"),
                createTShirtImage(new Color(0x1F, 0x24, 0x30), new Color(0x11, 0x13, 0x1A), false));
        writeGarmentIfMissing(clothingDir.resolve("tshirt_lavender_oversize.png"),
                createTShirtImage(new Color(0xA7, 0x8B, 0xFA), new Color(0x7C, 0x5C, 0xDF), false));
        writeGarmentIfMissing(clothingDir.resolve("tshirt_crimson_sport.png"),
                createTShirtImage(new Color(0xE1, 0x1D, 0x48), new Color(0x9F, 0x12, 0x39), true));
        writeGarmentIfMissing(clothingDir.resolve("tshirt_ivory_minimal.png"),
                createTShirtImage(new Color(0xF8, 0xFA, 0xFC), new Color(0xCB, 0xD5, 0xE1), false));

        // Shirts
        writeGarmentIfMissing(clothingDir.resolve("shirt_navy_oxford.png"),
                createShirtImage(new Color(0x1E, 0x3A, 0x8A), new Color(0x17, 0x25, 0x54)));
        writeGarmentIfMissing(clothingDir.resolve("shirt_sky_linen.png"),
                createShirtImage(new Color(0x38, 0xBD, 0xF8), new Color(0x02, 0x84, 0xC7)));
        writeGarmentIfMissing(clothingDir.resolve("shirt_plum_party.png"),
                createShirtImage(new Color(0x7E, 0x22, 0xCE), new Color(0x58, 0x1C, 0x87)));

        // Jackets
        writeGarmentIfMissing(clothingDir.resolve("jacket_charcoal_blazer.png"),
                createJacketImage(new Color(0x33, 0x41, 0x55), new Color(0x1E, 0x29, 0x3B), true));
        writeGarmentIfMissing(clothingDir.resolve("jacket_denim_indigo.png"),
                createJacketImage(new Color(0x37, 0x30, 0xA3), new Color(0x1E, 0x1B, 0x4B), false));
        writeGarmentIfMissing(clothingDir.resolve("jacket_burgundy_bomber.png"),
                createJacketImage(new Color(0x9D, 0x17, 0x4D), new Color(0x6B, 0x0F, 0x35), false));

        // Trousers (for Wardrobe & AI Recommendation Cards)
        writeGarmentIfMissing(clothingDir.resolve("trouser_charcoal_chino.png"),
                createTrousersImage(new Color(0x33, 0x41, 0x55), new Color(0x1E, 0x29, 0x3B)));
        writeGarmentIfMissing(clothingDir.resolve("trouser_indigo_denim.png"),
                createTrousersImage(new Color(0x1E, 0x3A, 0x8A), new Color(0x17, 0x25, 0x54)));
        writeGarmentIfMissing(clothingDir.resolve("trouser_beige_tailored.png"),
                createTrousersImage(new Color(0xD6, 0xC5, 0xA9), new Color(0xB3, 0x9E, 0x7D)));
        writeGarmentIfMissing(clothingDir.resolve("trouser_black_slim.png"),
                createTrousersImage(new Color(0x18, 0x18, 0x1B), new Color(0x09, 0x09, 0x0B)));

        // Sample Studio Portrait
        writeGarmentIfMissing(imagesDir.resolve("sample_person.png"), createSamplePortrait());
    }

    private static void writeGarmentIfMissing(Path file, BufferedImage img) throws IOException {
        if (!Files.exists(file)) {
            ImageIO.write(img, "png", file.toFile());
        }
    }

    private static BufferedImage createTShirtImage(Color light, Color dark, boolean vNeck) {
        BufferedImage img = new BufferedImage(GARMENT_W, GARMENT_H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupGraphics(img);

        // Outer silhouette aligned to collar Y=77 (ratio 0.11) and shoulder seams X=141..459 (span ratio 0.53)
        GeneralPath body = new GeneralPath();
        body.moveTo(222, 68);
        if (vNeck) {
            body.lineTo(300, 148);
            body.lineTo(378, 68);
        } else {
            body.quadTo(300, 128, 378, 68);
        }
        body.lineTo(459, 98);   // Right shoulder seam
        body.lineTo(568, 224);  // Right sleeve outer hem
        body.lineTo(494, 292);  // Right sleeve inner hem
        body.lineTo(448, 240);  // Right armpit
        body.lineTo(454, 650);  // Right torso hem
        body.quadTo(300, 668, 146, 650);
        body.lineTo(152, 240);  // Left armpit
        body.lineTo(106, 292);
        body.lineTo(32, 224);
        body.lineTo(141, 98);   // Left shoulder seam
        body.closePath();

        GradientPaint gp = new GradientPaint(140, 70, light, 460, 660, dark);
        g.setPaint(gp);
        g.fill(body);

        // Subtle collar ribbing & chest shadow fold
        g.setColor(dark.darker());
        g.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        GeneralPath collar = new GeneralPath();
        collar.moveTo(222, 68);
        if (vNeck) {
            collar.lineTo(300, 148);
            collar.lineTo(378, 68);
        } else {
            collar.quadTo(300, 128, 378, 68);
        }
        g.draw(collar);

        // Soft fabric highlights and outline
        g.setColor(new Color(255, 255, 255, 45));
        g.setStroke(new BasicStroke(2.5f));
        g.draw(body);
        g.drawLine(148, 245, 141, 98);
        g.drawLine(452, 245, 459, 98);

        // Minimal chest pocket/emblem accent
        g.setColor(new Color(255, 255, 255, 60));
        g.fillRoundRect(352, 232, 54, 62, 10, 10);

        g.dispose();
        return img;
    }

    private static BufferedImage createShirtImage(Color light, Color dark) {
        BufferedImage img = new BufferedImage(GARMENT_W, GARMENT_H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupGraphics(img);

        // Long-sleeve tailored shirt silhouette aligned to collar Y=84 (0.12) and shoulder span 0.52
        GeneralPath shirt = new GeneralPath();
        shirt.moveTo(228, 72);
        shirt.quadTo(300, 118, 372, 72);
        shirt.lineTo(456, 104);  // Right shoulder
        shirt.lineTo(576, 520);  // Right cuff outer
        shirt.lineTo(506, 540);  // Right cuff inner
        shirt.lineTo(446, 254);  // Right armpit
        shirt.lineTo(450, 662);
        shirt.quadTo(300, 682, 150, 662);
        shirt.lineTo(154, 254);
        shirt.lineTo(94, 540);
        shirt.lineTo(24, 520);
        shirt.lineTo(144, 104);  // Left shoulder
        shirt.closePath();

        g.setPaint(new GradientPaint(140, 80, light, 460, 660, dark));
        g.fill(shirt);

        // Collar flaps
        g.setColor(light.brighter());
        GeneralPath leftCollar = new GeneralPath();
        leftCollar.moveTo(228, 72);
        leftCollar.lineTo(298, 122);
        leftCollar.lineTo(246, 152);
        leftCollar.closePath();
        g.fill(leftCollar);

        GeneralPath rightCollar = new GeneralPath();
        rightCollar.moveTo(372, 72);
        rightCollar.lineTo(302, 122);
        rightCollar.lineTo(354, 152);
        rightCollar.closePath();
        g.fill(rightCollar);

        // Center placket & buttons
        g.setColor(new Color(0, 0, 0, 55));
        g.fillRect(291, 120, 18, 540);
        g.setColor(new Color(248, 250, 252, 230));
        for (int y = 148; y <= 610; y += 76) {
            g.fill(new Ellipse2D.Double(295, y, 10, 10));
        }

        // Chest pocket
        g.setColor(new Color(255, 255, 255, 55));
        g.setStroke(new BasicStroke(2.2f));
        g.drawRoundRect(354, 224, 62, 72, 8, 8);
        g.draw(shirt);

        g.dispose();
        return img;
    }

    private static BufferedImage createJacketImage(Color light, Color dark, boolean blazer) {
        BufferedImage img = new BufferedImage(GARMENT_W, GARMENT_H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupGraphics(img);

        GeneralPath jacket = new GeneralPath();
        jacket.moveTo(214, 64);
        jacket.lineTo(270, 96);
        jacket.lineTo(300, 280);
        jacket.lineTo(330, 96);
        jacket.lineTo(386, 64);
        jacket.lineTo(464, 96);
        jacket.lineTo(582, 535);
        jacket.lineTo(506, 555);
        jacket.lineTo(448, 260);
        jacket.lineTo(458, 668);
        jacket.lineTo(304, 668);
        jacket.lineTo(304, 286);
        jacket.lineTo(296, 286);
        jacket.lineTo(296, 668);
        jacket.lineTo(142, 668);
        jacket.lineTo(152, 260);
        jacket.lineTo(94, 555);
        jacket.lineTo(18, 535);
        jacket.lineTo(136, 96);
        jacket.closePath();

        g.setPaint(new GradientPaint(120, 70, light, 480, 660, dark));
        g.fill(jacket);

        // Lapels or Zipper trim
        if (blazer) {
            g.setColor(dark.darker());
            GeneralPath leftLapel = new GeneralPath();
            leftLapel.moveTo(214, 64);
            leftLapel.lineTo(296, 280);
            leftLapel.lineTo(234, 232);
            leftLapel.closePath();
            g.fill(leftLapel);

            GeneralPath rightLapel = new GeneralPath();
            rightLapel.moveTo(386, 64);
            rightLapel.lineTo(304, 280);
            rightLapel.lineTo(366, 232);
            rightLapel.closePath();
            g.fill(rightLapel);
        } else {
            g.setColor(new Color(226, 232, 240, 200));
            g.setStroke(new BasicStroke(4f));
            g.drawLine(300, 120, 300, 662);
        }

        // Side pocket flaps
        g.setColor(new Color(255, 255, 255, 50));
        g.setStroke(new BasicStroke(2.5f));
        g.drawRoundRect(172, 460, 78, 22, 6, 6);
        g.drawRoundRect(350, 460, 78, 22, 6, 6);
        g.draw(jacket);

        g.dispose();
        return img;
    }

    private static BufferedImage createTrousersImage(Color light, Color dark) {
        BufferedImage img = new BufferedImage(GARMENT_W, GARMENT_H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupGraphics(img);

        GeneralPath pants = new GeneralPath();
        pants.moveTo(150, 48);
        pants.lineTo(450, 48);
        pants.lineTo(474, 650);
        pants.lineTo(356, 650);
        pants.lineTo(300, 260);
        pants.lineTo(244, 650);
        pants.lineTo(126, 650);
        pants.closePath();

        g.setPaint(new GradientPaint(140, 50, light, 460, 650, dark));
        g.fill(pants);

        // Waistband & belt loops
        g.setColor(dark.darker());
        g.fill(new RoundRectangle2D.Double(150, 48, 300, 40, 8, 8));
        g.setColor(new Color(255, 255, 255, 65));
        g.setStroke(new BasicStroke(2.5f));
        g.draw(pants);
        g.drawLine(300, 88, 300, 260);

        g.dispose();
        return img;
    }

    private static BufferedImage createSamplePortrait() {
        int w = 640;
        int h = 860;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = setupGraphics(img);

        // Studio dark gradient backdrop (smooth, no hard circle edge)
        g.setPaint(new GradientPaint(0, 0, new Color(0x1E, 0x29, 0x3B), 0, h, new Color(0x0F, 0x17, 0x2A)));
        g.fillRect(0, 0, w, h);

        // Head & Neck
        Color skinLight = new Color(0xE8, 0xBE, 0xA5);
        Color skinShadow = new Color(0xC6, 0x92, 0x76);
        g.setPaint(new GradientPaint(280, 90, skinLight, 360, 290, skinShadow));
        g.fillRect(288, 224, 64, 70); // Neck
        g.fill(new Ellipse2D.Double(255, 88, 130, 158)); // Head

        // Hair silhouette
        g.setColor(new Color(0x1F, 0x24, 0x33));
        g.fillArc(252, 78, 136, 110, 0, 180);

        // Facial features
        g.setColor(new Color(0x1E, 0x29, 0x3B));
        g.fillOval(288, 152, 14, 10);
        g.fillOval(338, 152, 14, 10);
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(skinShadow.darker());
        g.drawLine(320, 158, 320, 186);
        g.drawArc(302, 194, 36, 16, 195, 150);

        // Natural skin arms underneath sleeves (so T-shirts and long-sleeve shirts both look great)
        g.setPaint(new GradientPaint(160, 320, skinLight, 480, 620, skinShadow));
        GeneralPath leftArm = new GeneralPath();
        leftArm.moveTo(205, 316);
        leftArm.lineTo(154, 608);
        leftArm.lineTo(200, 616);
        leftArm.lineTo(234, 412);
        leftArm.closePath();
        g.fill(leftArm);

        GeneralPath rightArm = new GeneralPath();
        rightArm.moveTo(435, 316);
        rightArm.lineTo(486, 608);
        rightArm.lineTo(440, 616);
        rightArm.lineTo(406, 412);
        rightArm.closePath();
        g.fill(rightArm);

        // Neutral fitted short-sleeve base tee
        GeneralPath torso = new GeneralPath();
        torso.moveTo(270, 278);
        torso.quadTo(320, 308, 370, 278);
        torso.lineTo(444, 306);
        torso.lineTo(474, 412);
        torso.lineTo(426, 434);
        torso.lineTo(416, 400);
        torso.lineTo(416, 668);
        torso.lineTo(224, 668);
        torso.lineTo(224, 400);
        torso.lineTo(214, 434);
        torso.lineTo(166, 412);
        torso.lineTo(196, 306);
        torso.closePath();

        g.setPaint(new GradientPaint(180, 280, new Color(0x94, 0xA3, 0xB8), 460, 670, new Color(0x64, 0x74, 0x8B)));
        g.fill(torso);

        // Jeans below waist
        g.setColor(new Color(0x28, 0x35, 0x4E));
        g.fillRect(224, 666, 90, 194);
        g.fillRect(326, 666, 90, 194);

        g.dispose();
        return img;
    }

    private static Graphics2D setupGraphics(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        return g;
    }
}
