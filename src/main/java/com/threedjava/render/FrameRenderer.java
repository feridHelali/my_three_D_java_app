package com.threedjava.render;

import com.threedjava.scene.Scene;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Renders scene frames to images (S32 MVP). Pure JDK. */
public final class FrameRenderer {

    private FrameRenderer() { }

    public static BufferedImage render(Scene scene, WireframeRenderer renderer, int width, int height) {
        BufferedImage img = new BufferedImage(Math.max(1, width), Math.max(1, height), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Viewport vp = new Viewport(width, height, scene.camera());
            vp.resize(width, height);
            renderer.render(scene, vp, g);
        } finally {
            g.dispose();
        }
        return img;
    }

    public static void renderPngSequence(Scene scene, WireframeRenderer renderer, int width, int height,
                                         int startFrame, int endFrame, Path dir, String prefix) throws IOException {
        Files.createDirectories(dir);
        for (int f = startFrame; f <= endFrame; f++) {
            BufferedImage img = render(scene, renderer, width, height);
            Path out = dir.resolve(String.format("%s_%05d.png", prefix, f));
            ImageIO.write(img, "png", out.toFile());
        }
    }
}
