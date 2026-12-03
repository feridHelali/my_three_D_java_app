package com.threedjava.app;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Simple procedural icons (no external assets). Contrast + fallback; renders reliably. */
public final class ToolbarIcons {

    public static final int SIZE = 24;

    private ToolbarIcons() { }

    public static Icon forCommand(String id) { return new ImageIcon(render(id)); }

    public static BufferedImage render(String id) {
        BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            // background chip for contrast on any LAF/theme
            g.setColor(new Color(0xF0F0F0));
            g.fillRect(0, 0, SIZE, SIZE);
            g.setColor(new Color(0xC8C8C8));
            g.drawRect(0, 0, SIZE - 1, SIZE - 1);
            g.setColor(new Color(0x202020)); // dark foreground
            g.setStroke(new java.awt.BasicStroke(2.0f));
            drawGlyph(g, id == null ? "" : id);
            // fallback letter if unknown
            if (!known(id)) {
                g.setColor(new Color(0x202020));
                g.setFont(g.getFont().deriveFont(java.awt.Font.BOLD, 12f));
                String ch = (id == null || id.isEmpty()) ? "?" : id.substring(0, 1).toUpperCase();
                g.drawString(ch, 7, 17);
            }
        } finally { g.dispose(); }
        return img;
    }

    private static boolean known(String id) {
        return switch (id == null ? "" : id) {
            case "select","move","rotate","scale","add","extrude","subdivide","mesh","select-vertex","select-edge","select-hole","select-face" -> true;
            default -> false;
        };
    }

    private static void drawGlyph(Graphics2D g, String id) {
        int s = SIZE;
        switch (id) {
            case "select" -> { int[] xs={5,5,17,11,17,5}; int[] ys={4,19,13,13,19,4}; g.fillPolygon(xs,ys,6); }
            case "move" -> { g.drawLine(s/2,3,s/2,s-3); g.drawLine(3,s/2,s-3,s/2); g.drawLine(s/2,3,s/2-3,6); g.drawLine(s/2,3,s/2+3,6); g.drawLine(s/2,s-3,s/2-3,s-6); g.drawLine(s/2,s-3,s/2+3,s-6); g.drawLine(3,s/2,6,s/2-3); g.drawLine(3,s/2,6,s/2+3); g.drawLine(s-3,s/2,s-6,s/2-3); g.drawLine(s-3,s/2,s-6,s/2+3); }
            case "rotate" -> { g.drawArc(4,4,s-8,s-8,30,240); g.drawLine(s-6,6,s-4,9); g.drawLine(s-6,6,s-3,4); }
            case "scale" -> { g.drawRect(4,4,5,5); g.drawRect(s-9,s-9,5,5); g.drawLine(9,9,s-9,s-9); }
            case "add" -> { g.drawRect(4,4,s-8,s-8); g.drawLine(s/2,7,s/2,s-7); g.drawLine(7,s/2,s-7,s/2); }
            case "extrude" -> { g.drawRect(4,11,8,8); g.drawLine(8,11,8,4); g.drawLine(8,4,14,4); }
            case "subdivide" -> { g.drawRect(4,4,s-8,s-8); g.drawLine(s/2,4,s/2,s-4); g.drawLine(4,s/2,s-4,s/2); }
            case "mesh" -> { g.drawRect(4,4,s-8,s-8); g.drawLine(4,s/2,s-4,s/2); g.drawLine(s/2,4,s/2,s-4); }
            case "select-vertex" -> { g.fillOval(s/2-3,s/2-3,6,6); g.drawRect(4,4,s-8,s-8); }
            case "select-edge" -> { g.drawRect(4,4,s-8,s-8); g.setColor(new java.awt.Color(0x0063E1)); g.setStroke(new java.awt.BasicStroke(3f)); g.drawLine(4,4,s-4,4); }
            case "select-hole", "select-face" -> { g.drawRect(4,4,s-8,s-8); g.setColor(new java.awt.Color(0x0063E1)); g.fillRect(8,8,s-16,s-16); }
            default -> { }
        }
    }
}
