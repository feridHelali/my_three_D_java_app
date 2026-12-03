package com.threedjava.app;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Simple procedural icons (no external assets). 16x16. */
public final class ToolbarIcons {

    public static final int SIZE = 16;

    private ToolbarIcons() { }

    public static Icon forCommand(String id) {
        BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        switch (id) {
            case "select" -> { g.drawRect(3,3,9,9); }
            case "move" -> { g.drawLine(8,2,8,14); g.drawLine(2,8,14,8); g.drawLine(8,2,6,4); g.drawLine(8,2,10,4); g.drawLine(8,14,6,12); g.drawLine(8,14,10,12); }
            case "rotate" -> { g.drawArc(3,3,10,10,30,240); }
            case "scale" -> { g.drawRect(3,3,5,5); g.drawRect(8,8,5,5); }
            case "add" -> { g.drawRect(3,3,10,10); g.drawLine(8,5,8,11); g.drawLine(5,8,11,8); }
            case "extrude" -> { g.drawRect(3,8,6,5); g.drawLine(6,8,6,3); g.drawLine(6,3,10,3); }
            case "subdivide" -> { g.drawRect(3,3,10,10); g.drawLine(8,3,8,13); g.drawLine(3,8,13,8); }
            case "mesh" -> { g.drawRect(3,3,10,10); g.drawLine(3,8,13,8); g.drawLine(8,3,8,13); }
            default -> { g.drawRect(3,3,10,10); }
        }
        g.dispose();
        return new ImageIcon(img);
    }

    // referenced to keep Component import
    @SuppressWarnings("unused") private static Component noop() { return null; }
}
