package util;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Generates realistic high-resolution transparent PNG garment assets (both Front and Back views)
 * with fabric shading, weave lines, stitch lines, collars, pockets, stripes/plaid patterns,
 * and a studio portrait aligned to AR body landmark geometry.
 */
public final class AssetGenerator {
    private static final int GARMENT_W = 600;
    private static final int GARMENT_H = 700;

    private AssetGenerator() {
    }

    public static void main(String[] args) throws IOException {
        Path resRoot = Paths.get("src/main/resources");
        generateAllAssets(resRoot, true);
        System.out.println("Generated FitMirror AR realistic front/back assets in " + resRoot.toAbsolutePath());
    }

    public static void ensureBundledAssetsPresent() {
        if (AssetGenerator.class.getResource("/clothing/tshirt_obsidian_crew.png") != null
                && AssetGenerator.class.getResource("/clothing/tshirt_obsidian_crew_back.png") != null
                && AssetGenerator.class.getResource("/clothing/shirt_flannel_check.png") != null
                && AssetGenerator.class.getResource("/images/sample_person.png") != null) {
            return;
        }
        try {
            generateAllAssets(Paths.get("src/main/resources"), false);
        } catch (IOException ignored) {
            // Non-fatal if resources are packaged read-only at runtime.
        }
    }

    public static void generateAllAssets(Path resourcesRoot) throws IOException {
        generateAllAssets(resourcesRoot, false);
    }

    public static void generateAllAssets(Path resourcesRoot, boolean overwrite) throws IOException {
        Path clothingDir = resourcesRoot.resolve("clothing");
        Path imagesDir = resourcesRoot.resolve("images");
        Files.createDirectories(clothingDir);
        Files.createDirectories(imagesDir);

        // T-Shirts (Front + Back)
        writePair(clothingDir, "tshirt_obsidian_crew",
                createTShirt(new Color(0x27, 0x2A, 0x36), new Color(0x11, 0x13, 0x1A), false, false, false, false),
                createTShirt(new Color(0x27, 0x2A, 0x36), new Color(0x11, 0x13, 0x1A), false, true, false, false), overwrite);

        writePair(clothingDir, "tshirt_lavender_oversize",
                createTShirt(new Color(0xA7, 0x8B, 0xFA), new Color(0x7C, 0x5C, 0xDF), false, false, false, false),
                createTShirt(new Color(0xA7, 0x8B, 0xFA), new Color(0x7C, 0x5C, 0xDF), false, true, false, false), overwrite);

        writePair(clothingDir, "tshirt_crimson_sport",
                createTShirt(new Color(0xE1, 0x1D, 0x48), new Color(0x9F, 0x12, 0x39), true, false, false, false),
                createTShirt(new Color(0xE1, 0x1D, 0x48), new Color(0x9F, 0x12, 0x39), true, true, false, false), overwrite);

        writePair(clothingDir, "tshirt_ivory_minimal",
                createTShirt(new Color(0xFA, 0xFA, 0xFC), new Color(0xD8, 0xE0, 0xEA), false, false, false, false),
                createTShirt(new Color(0xFA, 0xFA, 0xFC), new Color(0xD8, 0xE0, 0xEA), false, true, false, false), overwrite);

        writePair(clothingDir, "tshirt_sage_relaxed",
                createTShirt(new Color(0x6B, 0x90, 0x80), new Color(0x46, 0x66, 0x58), false, false, false, true),
                createTShirt(new Color(0x6B, 0x90, 0x80), new Color(0x46, 0x66, 0x58), false, true, false, true), overwrite);

        writePair(clothingDir, "tshirt_navy_stripe",
                createTShirt(new Color(0xF8, 0xFA, 0xFC), new Color(0xD8, 0xE2, 0xEE), false, false, true, false),
                createTShirt(new Color(0xF8, 0xFA, 0xFC), new Color(0xD8, 0xE2, 0xEE), false, true, true, false), overwrite);

        // Shirts (Front + Back)
        writePair(clothingDir, "shirt_navy_oxford",
                createShirt(new Color(0x23, 0x45, 0x9B), new Color(0x16, 0x26, 0x58), false, "SOLID", false),
                createShirt(new Color(0x23, 0x45, 0x9B), new Color(0x16, 0x26, 0x58), true, "SOLID", false), overwrite);

        writePair(clothingDir, "shirt_sky_linen",
                createShirt(new Color(0x52, 0xC6, 0xF8), new Color(0x0E, 0x86, 0xC1), false, "STRIPE", false),
                createShirt(new Color(0x52, 0xC6, 0xF8), new Color(0x0E, 0x86, 0xC1), true, "STRIPE", false), overwrite);

        writePair(clothingDir, "shirt_plum_party",
                createShirt(new Color(0x8E, 0x2D, 0xDE), new Color(0x55, 0x1A, 0x8B), false, "SOLID", false),
                createShirt(new Color(0x8E, 0x2D, 0xDE), new Color(0x55, 0x1A, 0x8B), true, "SOLID", false), overwrite);

        writePair(clothingDir, "shirt_white_poplin",
                createShirt(new Color(0xFF, 0xFF, 0xFF), new Color(0xE2, 0xE8, 0xF0), false, "SOLID", false),
                createShirt(new Color(0xFF, 0xFF, 0xFF), new Color(0xE2, 0xE8, 0xF0), true, "SOLID", false), overwrite);

        writePair(clothingDir, "shirt_flannel_check",
                createShirt(new Color(0xB9, 0x1C, 0x1C), new Color(0x7F, 0x1D, 0x1D), false, "PLAID", false),
                createShirt(new Color(0xB9, 0x1C, 0x1C), new Color(0x7F, 0x1D, 0x1D), true, "PLAID", false), overwrite);

        writePair(clothingDir, "shirt_olive_overshirt",
                createShirt(new Color(0x55, 0x6B, 0x4A), new Color(0x36, 0x47, 0x2E), false, "TWILL", true),
                createShirt(new Color(0x55, 0x6B, 0x4A), new Color(0x36, 0x47, 0x2E), true, "TWILL", true), overwrite);

        // Jackets (Front + Back)
        writePair(clothingDir, "jacket_charcoal_blazer",
                createJacket(new Color(0x3E, 0x4C, 0x63), new Color(0x1E, 0x29, 0x3B), true, false),
                createJacket(new Color(0x3E, 0x4C, 0x63), new Color(0x1E, 0x29, 0x3B), true, true), overwrite);

        writePair(clothingDir, "jacket_denim_indigo",
                createJacket(new Color(0x43, 0x45, 0xA8), new Color(0x23, 0x22, 0x5E), false, false),
                createJacket(new Color(0x43, 0x45, 0xA8), new Color(0x23, 0x22, 0x5E), false, true), overwrite);

        writePair(clothingDir, "jacket_burgundy_bomber",
                createJacket(new Color(0xAD, 0x1E, 0x57), new Color(0x6B, 0x0F, 0x35), false, false),
                createJacket(new Color(0xAD, 0x1E, 0x57), new Color(0x6B, 0x0F, 0x35), false, true), overwrite);

        writePair(clothingDir, "jacket_black_leather",
                createJacket(new Color(0x28, 0x2B, 0x33), new Color(0x0D, 0x0F, 0x14), true, false),
                createJacket(new Color(0x28, 0x2B, 0x33), new Color(0x0D, 0x0F, 0x14), true, true), overwrite);

        // Trousers
        writePng(clothingDir.resolve("trouser_charcoal_chino.png"),
                createTrousers(new Color(0x33, 0x41, 0x55), new Color(0x1E, 0x29, 0x3B)), overwrite);
        writePng(clothingDir.resolve("trouser_indigo_denim.png"),
                createTrousers(new Color(0x1E, 0x3A, 0x8A), new Color(0x17, 0x25, 0x54)), overwrite);
        writePng(clothingDir.resolve("trouser_beige_tailored.png"),
                createTrousers(new Color(0xD6, 0xC5, 0xA9), new Color(0xB3, 0x9E, 0x7D)), overwrite);
        writePng(clothingDir.resolve("trouser_black_slim.png"),
                createTrousers(new Color(0x18, 0x18, 0x1B), new Color(0x09, 0x09, 0x0B)), overwrite);

        // Sample Studio Portrait
        writePng(imagesDir.resolve("sample_person.png"), createSamplePortrait(), overwrite);
    }

    private static void writePair(Path dir, String baseName, BufferedImage front, BufferedImage back, boolean overwrite)
            throws IOException {
        writePng(dir.resolve(baseName + ".png"), front, overwrite);
        writePng(dir.resolve(baseName + "_back.png"), back, overwrite);
    }

    private static void writePng(Path file, BufferedImage img, boolean overwrite) throws IOException {
        if (overwrite || !Files.exists(file)) {
            ImageIO.write(img, "png", file.toFile());
        }
    }

    private static BufferedImage createTShirt(Color light, Color dark, boolean vNeck, boolean backView,
                                              boolean striped, boolean poloAccent) {
        BufferedImage img = new BufferedImage(GARMENT_W, GARMENT_H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupGraphics(img);

        GeneralPath body = new GeneralPath();
        body.moveTo(222, 68);
        if (backView) {
            body.quadTo(300, 86, 378, 68);
        } else if (vNeck) {
            body.lineTo(300, 148);
            body.lineTo(378, 68);
        } else {
            body.quadTo(300, 128, 378, 68);
        }
        body.lineTo(459, 98);
        body.lineTo(568, 224);
        body.lineTo(494, 292);
        body.lineTo(448, 240);
        body.lineTo(454, 650);
        body.quadTo(300, 668, 146, 650);
        body.lineTo(152, 240);
        body.lineTo(106, 292);
        body.lineTo(32, 224);
        body.lineTo(141, 98);
        body.closePath();

        g.setPaint(new GradientPaint(140, 70, light, 460, 660, dark));
        g.fill(body);

        Shape prevClip = g.getClip();
        g.setClip(body);

        if (striped) {
            g.setColor(new Color(0x1E, 0x3A, 0x8A, 220));
            for (int y = 96; y < 670; y += 34) {
                g.fillRect(0, y, GARMENT_W, 13);
            }
        }

        // Volumetric side shadows and natural fabric drape creases
        applyFabricShadingAndTexture(g);

        if (backView) {
            // Back shoulder yoke seam & center spine fold
            g.setColor(new Color(255, 255, 255, 36));
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[]{6f, 5f}, 0f));
            g.drawLine(146, 152, 454, 152);
            g.setColor(new Color(0, 0, 0, 28));
            g.setStroke(new BasicStroke(2.2f));
            g.drawLine(300, 154, 300, 650);
        } else {
            if (poloAccent) {
                g.setColor(dark.darker());
                g.fillRoundRect(288, 114, 24, 108, 6, 6);
                g.setColor(new Color(248, 250, 252, 220));
                g.fill(new Ellipse2D.Double(295, 134, 10, 10));
                g.fill(new Ellipse2D.Double(295, 174, 10, 10));
            } else {
                g.setColor(new Color(255, 255, 255, 42));
                g.fillRoundRect(352, 232, 54, 62, 10, 10);
            }
        }
        g.setClip(prevClip);

        // Collar ribbing
        g.setColor(dark.darker());
        g.setStroke(new BasicStroke(7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        GeneralPath collar = new GeneralPath();
        collar.moveTo(222, 68);
        if (backView) {
            collar.quadTo(300, 86, 378, 68);
        } else if (vNeck) {
            collar.lineTo(300, 148);
            collar.lineTo(378, 68);
        } else {
            collar.quadTo(300, 128, 378, 68);
        }
        g.draw(collar);

        // Clean sleeve & shoulder stitch lines
        g.setColor(new Color(255, 255, 255, 48));
        g.setStroke(new BasicStroke(2.2f));
        g.draw(body);
        g.drawLine(148, 245, 141, 98);
        g.drawLine(452, 245, 459, 98);

        g.dispose();
        return img;
    }

    private static BufferedImage createShirt(Color light, Color dark, boolean backView, String pattern, boolean doublePocket) {
        BufferedImage img = new BufferedImage(GARMENT_W, GARMENT_H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupGraphics(img);

        GeneralPath shirt = new GeneralPath();
        shirt.moveTo(228, 72);
        shirt.quadTo(300, backView ? 88 : 118, 372, 72);
        shirt.lineTo(456, 104);
        shirt.lineTo(576, 520);
        shirt.lineTo(506, 540);
        shirt.lineTo(446, 254);
        shirt.lineTo(450, 662);
        shirt.quadTo(300, 682, 150, 662);
        shirt.lineTo(154, 254);
        shirt.lineTo(94, 540);
        shirt.lineTo(24, 520);
        shirt.lineTo(144, 104);
        shirt.closePath();

        g.setPaint(new GradientPaint(140, 80, light, 460, 660, dark));
        g.fill(shirt);

        Shape prevClip = g.getClip();
        g.setClip(shirt);

        if ("STRIPE".equals(pattern)) {
            g.setColor(new Color(255, 255, 255, 95));
            for (int x = 20; x < GARMENT_W; x += 18) {
                g.fillRect(x, 0, 5, GARMENT_H);
            }
        } else if ("PLAID".equals(pattern)) {
            g.setColor(new Color(0x0F, 0x17, 0x2A, 125));
            for (int x = 16; x < GARMENT_W; x += 44) {
                g.fillRect(x, 0, 16, GARMENT_H);
            }
            for (int y = 20; y < GARMENT_H; y += 44) {
                g.fillRect(0, y, GARMENT_W, 16);
            }
            g.setColor(new Color(248, 250, 252, 42));
            for (int x = 36; x < GARMENT_W; x += 44) {
                g.fillRect(x, 0, 3, GARMENT_H);
            }
            for (int y = 40; y < GARMENT_H; y += 44) {
                g.fillRect(0, y, GARMENT_W, 3);
            }
        } else if ("TWILL".equals(pattern)) {
            g.setColor(new Color(0, 0, 0, 20));
            g.setStroke(new BasicStroke(1.5f));
            for (int d = -GARMENT_H; d < GARMENT_W + GARMENT_H; d += 12) {
                g.drawLine(d, 0, d - GARMENT_H / 2, GARMENT_H);
            }
        }

        applyFabricShadingAndTexture(g);

        // Cuffs
        g.setColor(new Color(0, 0, 0, 42));
        g.fillRect(20, 492, 95, 52);
        g.fillRect(485, 492, 95, 52);

        if (backView) {
            // Back collar stand, yoke seam & center box pleat
            g.setColor(light.brighter());
            g.fillRoundRect(226, 66, 148, 28, 12, 12);
            g.setColor(new Color(0, 0, 0, 45));
            g.setStroke(new BasicStroke(2.2f));
            g.drawLine(144, 164, 456, 164);
            g.setColor(new Color(0, 0, 0, 30));
            g.fillRect(294, 166, 12, 495);
        } else {
            // Collar flaps
            g.setColor(light);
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

            g.setColor(new Color(0, 0, 0, 45));
            g.setStroke(new BasicStroke(1.6f));
            g.draw(leftCollar);
            g.draw(rightCollar);

            // Placket & Buttons
            g.setColor(new Color(0, 0, 0, 42));
            g.fillRect(291, 120, 18, 540);
            g.setColor(new Color(241, 245, 249, 240));
            for (int y = 148; y <= 610; y += 76) {
                g.fill(new Ellipse2D.Double(295, y, 10, 10));
            }

            // Pockets
            g.setColor(new Color(0, 0, 0, 35));
            g.setStroke(new BasicStroke(2.0f));
            g.drawRoundRect(354, 224, 64, 74, 8, 8);
            if (doublePocket) {
                g.drawRoundRect(182, 224, 64, 74, 8, 8);
                g.drawLine(182, 244, 246, 244);
                g.drawLine(354, 244, 418, 244);
            }
        }
        g.setClip(prevClip);

        g.setColor(new Color(148, 163, 184, 95));
        g.setStroke(new BasicStroke(2.2f));
        g.draw(shirt);

        g.dispose();
        return img;
    }

    private static BufferedImage createJacket(Color light, Color dark, boolean blazer, boolean backView) {
        BufferedImage img = new BufferedImage(GARMENT_W, GARMENT_H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupGraphics(img);

        GeneralPath jacket = new GeneralPath();
        jacket.moveTo(214, 64);
        if (backView) {
            jacket.quadTo(300, 86, 386, 64);
            jacket.lineTo(464, 96);
            jacket.lineTo(582, 535);
            jacket.lineTo(506, 555);
            jacket.lineTo(448, 260);
            jacket.lineTo(458, 668);
            jacket.lineTo(142, 668);
            jacket.lineTo(152, 260);
            jacket.lineTo(94, 555);
            jacket.lineTo(18, 535);
            jacket.lineTo(136, 96);
            jacket.closePath();
        } else {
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
        }

        g.setPaint(new GradientPaint(120, 70, light, 480, 660, dark));
        g.fill(jacket);

        Shape prevClip = g.getClip();
        g.setClip(jacket);
        applyFabricShadingAndTexture(g);

        if (backView) {
            g.setColor(dark.darker());
            g.fillRoundRect(216, 58, 168, 30, 10, 10);
            g.setColor(new Color(255, 255, 255, 34));
            g.setStroke(new BasicStroke(2.2f));
            g.drawLine(300, 90, 300, 662);
            g.drawLine(146, 174, 454, 174);
            // Center back vent
            g.setColor(new Color(0, 0, 0, 70));
            g.fillRect(297, 520, 6, 148);
        } else if (blazer) {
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

            g.setColor(new Color(255, 255, 255, 50));
            g.setStroke(new BasicStroke(2.5f));
            g.drawRoundRect(172, 460, 78, 22, 6, 6);
            g.drawRoundRect(350, 460, 78, 22, 6, 6);
        } else {
            g.setColor(new Color(226, 232, 240, 210));
            g.setStroke(new BasicStroke(4f));
            g.drawLine(300, 120, 300, 662);
            g.setColor(new Color(255, 255, 255, 50));
            g.setStroke(new BasicStroke(2.5f));
            g.drawRoundRect(172, 460, 78, 22, 6, 6);
            g.drawRoundRect(350, 460, 78, 22, 6, 6);
        }
        g.setClip(prevClip);

        g.setColor(new Color(255, 255, 255, 50));
        g.setStroke(new BasicStroke(2.4f));
        g.draw(jacket);
        g.dispose();
        return img;
    }

    private static BufferedImage createTrousers(Color light, Color dark) {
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

        g.setColor(dark.darker());
        g.fill(new RoundRectangle2D.Double(150, 48, 300, 40, 8, 8));
        g.setColor(new Color(255, 255, 255, 65));
        g.setStroke(new BasicStroke(2.5f));
        g.draw(pants);
        g.drawLine(300, 88, 300, 260);

        g.dispose();
        return img;
    }

    private static void applyFabricShadingAndTexture(Graphics2D g) {
        // Subtle 3D chest highlight and side shading inside clipped garment
        g.setPaint(new GradientPaint(140, 0, new Color(0, 0, 0, 48), 300, 0, new Color(255, 255, 255, 28)));
        g.fillRect(0, 0, 300, GARMENT_H);
        g.setPaint(new GradientPaint(300, 0, new Color(255, 255, 255, 28), 460, 0, new Color(0, 0, 0, 52)));
        g.fillRect(300, 0, 300, GARMENT_H);

        // Subtle horizontal micro-weave lines for realistic cloth texture
        g.setColor(new Color(255, 255, 255, 9));
        for (int y = 0; y < GARMENT_H; y += 5) {
            g.drawLine(0, y, GARMENT_W, y);
        }
    }

    private static BufferedImage createSamplePortrait() {
        int w = 640;
        int h = 860;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = setupGraphics(img);

        // Clean light neutral studio backdrop
        g.setPaint(new GradientPaint(0, 0, new Color(0xEC, 0xF1, 0xF8), 0, h, new Color(0xD8, 0xE2, 0xEF)));
        g.fillRect(0, 0, w, h);

        // Head & Neck
        Color skinLight = new Color(0xE8, 0xBE, 0xA5);
        Color skinShadow = new Color(0xC6, 0x92, 0x76);
        g.setPaint(new GradientPaint(280, 90, skinLight, 360, 290, skinShadow));
        g.fillRect(288, 224, 64, 70);
        g.fill(new Ellipse2D.Double(255, 88, 130, 158));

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

        // Natural skin arms underneath sleeves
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
