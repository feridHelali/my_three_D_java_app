package com.threedjava.render;

import com.threedjava.math.Vec3;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;

/**
 * 3-axis **transform gizmo**: three arrows (X/Y/Z) + center, drawn in a viewport **corner**
 * (Blender-style). Commands **movement, rotation, scaling**. No shading/shadows.
 *
 * <p>Rendering + hit-testing are pure Java; `Gizmo.Mode` selects MOVE/ROTATE/SCALE visuals.
 */
public final class Gizmo {

    public enum Mode { MOVE, ROTATE, SCALE }

    public enum Handle { NONE, X, Y, Z, CENTER }

    public enum Corner { TOP_LEFT, BOTTOM_LEFT, TOP_RIGHT, BOTTOM_RIGHT }

    // Blender RGB axes
    public static final Color X_COLOR = new Color(0xE0, 0x3A, 0x3A);
    public static final Color Y_COLOR = new Color(0x5F, 0xCF, 0x5F);
    public static final Color Z_COLOR = new Color(0x3A, 0x6F, 0xE0);

    private int size = 60;          // pixels
    private int margin = 12;
    private Corner corner = Corner.TOP_LEFT;   // user requested left corner
    private Mode mode = Mode.MOVE;

    public int size() { return size; }
    public void setSize(int size) { this.size = Math.max(16, size); }
    public Corner corner() { return corner; }
    public void setCorner(Corner corner) { this.corner = corner == null ? Corner.TOP_LEFT : corner; }
    public Mode mode() { return mode; }
    public void setMode(Mode mode) { this.mode = mode == null ? Mode.MOVE : mode; }

    /** Origin (center) pixel of the gizmo for a viewport of {@code w}x{@code h}. */
    public int[] origin(int w, int h) {
        int ox, oy;
        int half = size / 2 + margin;
        switch (corner) {
            case TOP_LEFT -> { ox = half; oy = half; }
            case BOTTOM_LEFT -> { ox = half; oy = h - half; }
            case TOP_RIGHT -> { ox = w - half; oy = half; }
            default -> { ox = w - half; oy = h - half; }
        }
        return new int[]{ox, oy};
    }

    public void render(Graphics2D g, int w, int h) {
        int[] o = origin(w, h);
        int ox = o[0], oy = o[1];
        int len = size / 2;

        // background chip
        g.setColor(new Color(0, 0, 0, 0x40));
        g.fillRoundRect(ox - len - 4, oy - len - 4, size + 8, size + 8, 6, 6);

        g.setStroke(new BasicStroke(2.0f));
        // Y up on screen for readability (simple schematic; not tied to camera here)
        // X -> right, Y -> up, Z -> down-right diagonal (scaffold; full view-synced gizmo later)
        drawAxis(g, ox, oy, ox + len, oy, X_COLOR, 'X');                 // X
        drawAxis(g, ox, oy, ox, oy - len, Y_COLOR, 'Y');                 // Y
        drawAxis(g, ox, oy, ox + len * 3 / 4, oy + len * 3 / 4, Z_COLOR, 'Z'); // Z

        // center handle
        g.setColor(Color.WHITE);
        int r = 3;
        g.fillRect(ox - r, oy - r, r * 2, r * 2);

        // mode hint
        g.setColor(Color.WHITE);
        g.setFont(g.getFont().deriveFont(9f));
        g.drawString(modeLabel(mode), ox - len, oy + len + 10);
    }

    private void drawAxis(Graphics2D g, int x0, int y0, int x1, int y1, Color c, char label) {
        g.setColor(c);
        g.drawLine(x0, y0, x1, y1);
        // arrowhead
        double ang = Math.atan2(y1 - y0, x1 - x0);
        int ah = 5;
        int ax = x1 - (int) (Math.cos(ang) * ah);
        int ay = y1 - (int) (Math.sin(ang) * ah);
        g.drawLine(x1, y1, ax + (int) (Math.sin(ang) * ah / 2), ay - (int) (Math.cos(ang) * ah / 2));
        g.drawLine(x1, y1, ax - (int) (Math.sin(ang) * ah / 2), ay + (int) (Math.cos(ang) * ah / 2));
        // label
        g.drawString(String.valueOf(label), x1 + 3, y1 + 3);
        // mode-specific handle
        switch (mode) {
            case MOVE -> { int s = 3; g.fillRect(x1 - s, y1 - s, s * 2, s * 2); }
            case ROTATE -> { int rr = 4; g.drawOval(x1 - rr, y1 - rr, rr * 2, rr * 2); }
            case SCALE -> { int s = 3; g.fillRect(x1 - s, y1 - s, s * 2, s * 2); g.drawRect(x1 - s - 1, y1 - s - 1, s * 2 + 2, s * 2 + 2); }
        }
    }

    private static String modeLabel(Mode m) {
        return switch (m) { case MOVE -> "Move"; case ROTATE -> "Rotate"; case SCALE -> "Scale"; };
    }

    /** Hit-test which handle is under (x,y); scaffold (corner orientation only). */
    public Handle hitTest(int x, int y, int w, int h) {
        int[] o = origin(w, h);
        int ox = o[0], oy = o[1];
        int len = size / 2;
        if (dist(x, y, ox, oy) <= 4) return Handle.CENTER;
        if (dist(x, y, ox + len, oy) <= 6) return Handle.X;
        if (dist(x, y, ox, oy - len) <= 6) return Handle.Y;
        if (dist(x, y, ox + len * 3 / 4, oy + len * 3 / 4) <= 6) return Handle.Z;
        return Handle.NONE;
    }

    private static int dist(int x, int y, int ax, int ay) {
        int dx = x - ax, dy = y - ay;
        return (int) Math.sqrt(dx * dx + dy * dy);
    }

    // keep Vec3 referenced for future world-synced gizmo
    @SuppressWarnings("unused") private static Vec3 noop() { return Vec3.ZERO; }
}
