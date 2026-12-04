package com.threedjava.render;

import com.threedjava.math.Vec3;
import com.threedjava.scene.Camera;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;

/**
 * 3-axis **transform gizmo**: three arrows (X/Y/Z) + center, drawn in a viewport **corner**.
 * View-synced when camera is provided. Commands **movement, rotation, scaling**.
 */
public final class Gizmo {

    public enum Mode { MOVE, ROTATE, SCALE }
    public enum Handle { NONE, X, Y, Z, CENTER }
    public enum Corner { TOP_LEFT, BOTTOM_LEFT, TOP_RIGHT, BOTTOM_RIGHT }

    public static final Color X_COLOR = new Color(0xE0, 0x3A, 0x3A);
    public static final Color Y_COLOR = new Color(0x5F, 0xCF, 0x5F);
    public static final Color Z_COLOR = new Color(0x3A, 0x6F, 0xE0);

    private int size = 60;
    private int margin = 12;
    private Corner corner = Corner.TOP_RIGHT;
    private Mode mode = Mode.MOVE;
    private Handle activeHandle = Handle.NONE;

    public int size() { return size; }
    public void setSize(int size) { this.size = Math.max(16, size); }
    public Corner corner() { return corner; }
    public void setCorner(Corner corner) { this.corner = corner == null ? Corner.TOP_RIGHT : corner; }
    public Mode mode() { return mode; }
    public void setMode(Mode mode) { this.mode = mode == null ? Mode.MOVE : mode; }
    public Handle activeHandle() { return activeHandle; }
    public void setActiveHandle(Handle h) { this.activeHandle = h == null ? Handle.NONE : h; }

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

    /** Backward-compatible render (schematic). */
    public void render(Graphics2D g, int w, int h) { render(g, w, h, null); }

    /** View-synced render. */
    public void render(Graphics2D g, int w, int h, Camera cam) {
        int[] o = origin(w, h);
        int ox = o[0], oy = o[1];
        int len = size / 2;

        g.setColor(new Color(0, 0, 0, 0x40));
        g.fillRoundRect(ox - len - 4, oy - len - 4, size + 8, size + 8, 6, 6);

        int[] ex = axisEnd(ox, oy, len, Vec3.UNIT_X, cam);
        int[] ey = axisEnd(ox, oy, len, Vec3.UNIT_Y, cam);
        int[] ez = axisEnd(ox, oy, len, Vec3.UNIT_Z, cam);
        g.setStroke(new BasicStroke(activeHandle == Handle.X ? 3.5f : 2.0f));
        drawAxis(g, ox, oy, ex[0], ex[1], activeHandle == Handle.X ? Color.WHITE : X_COLOR, 'X');
        g.setStroke(new BasicStroke(activeHandle == Handle.Y ? 3.5f : 2.0f));
        drawAxis(g, ox, oy, ey[0], ey[1], activeHandle == Handle.Y ? Color.WHITE : Y_COLOR, 'Y');
        g.setStroke(new BasicStroke(activeHandle == Handle.Z ? 3.5f : 2.0f));
        drawAxis(g, ox, oy, ez[0], ez[1], activeHandle == Handle.Z ? Color.WHITE : Z_COLOR, 'Z');

        g.setColor(activeHandle == Handle.CENTER ? Color.YELLOW : Color.WHITE);
        int r = activeHandle == Handle.CENTER ? 4 : 3;
        g.fillRect(ox - r, oy - r, r * 2, r * 2);

        g.setColor(Color.WHITE);
        g.setFont(g.getFont().deriveFont(9f));
        g.drawString(modeLabel(mode), ox - len, oy + len + 10);
    }

    private int[] axisEnd(int ox, int oy, int len, Vec3 axis, Camera cam) {
        if (cam == null) {
            // fallback schematic
            if (axis.x == 1) return new int[]{ox + len, oy};
            if (axis.y == 1) return new int[]{ox, oy - len};
            return new int[]{ox + len * 3 / 4, oy + len * 3 / 4};
        }
        Vec3 fwd = cam.target.sub(cam.eye()).normalized();
        Vec3 right = fwd.cross(cam.up).normalized();
        Vec3 upv = right.cross(fwd).normalized();
        double sx = axis.dot(right);
        double sy = -axis.dot(upv); // screen y down
        double mag = Math.sqrt(sx * sx + sy * sy);
        if (mag < 1e-6) { sx = 0; sy = 0; mag = 1; }
        sx /= mag; sy /= mag;
        // foreshortening: if axis points toward/away from camera, shorten
        double depth = Math.abs(axis.dot(fwd));
        double l = len * (0.35 + 0.65 * Math.sqrt(Math.max(0, 1 - depth * depth)));
        return new int[]{(int) Math.round(ox + sx * l), (int) Math.round(oy + sy * l)};
    }

    private void drawAxis(Graphics2D g, int x0, int y0, int x1, int y1, Color c, char label) {
        g.setColor(c);
        g.drawLine(x0, y0, x1, y1);
        double ang = Math.atan2(y1 - y0, x1 - x0);
        int ah = 5;
        int ax = x1 - (int) (Math.cos(ang) * ah);
        int ay = y1 - (int) (Math.sin(ang) * ah);
        g.drawLine(x1, y1, ax + (int) (Math.sin(ang) * ah / 2), ay - (int) (Math.cos(ang) * ah / 2));
        g.drawLine(x1, y1, ax - (int) (Math.sin(ang) * ah / 2), ay + (int) (Math.cos(ang) * ah / 2));
        g.drawString(String.valueOf(label), x1 + 3, y1 + 3);
        switch (mode) {
            case MOVE -> { int s = 3; g.fillRect(x1 - s, y1 - s, s * 2, s * 2); }
            case ROTATE -> { int rr = 4; g.drawOval(x1 - rr, y1 - rr, rr * 2, rr * 2); }
            case SCALE -> { int s = 3; g.fillRect(x1 - s, y1 - s, s * 2, s * 2); g.drawRect(x1 - s - 1, y1 - s - 1, s * 2 + 2, s * 2 + 2); }
        }
    }

    private static String modeLabel(Mode m) {
        return switch (m) { case MOVE -> "Move"; case ROTATE -> "Rotate"; case SCALE -> "Scale"; };
    }

    /** Backward-compatible hit-test (schematic). */
    public Handle hitTest(int x, int y, int w, int h) { return hitTest(x, y, w, h, null); }

    /** View-synced hit-test. */
    public Handle hitTest(int x, int y, int w, int h, Camera cam) {
        int[] o = origin(w, h);
        int ox = o[0], oy = o[1];
        int len = size / 2;
        if (dist(x, y, ox, oy) <= 5) return Handle.CENTER;
        int[] ex = axisEnd(ox, oy, len, Vec3.UNIT_X, cam);
        int[] ey = axisEnd(ox, oy, len, Vec3.UNIT_Y, cam);
        int[] ez = axisEnd(ox, oy, len, Vec3.UNIT_Z, cam);
        // check closest axis end
        int dx = dist(x, y, ex[0], ex[1]), dy = dist(x, y, ey[0], ey[1]), dz = dist(x, y, ez[0], ez[1]);
        int best = Math.min(dx, Math.min(dy, dz));
        if (best > 8) return Handle.NONE;
        if (best == dx) return Handle.X;
        if (best == dy) return Handle.Y;
        return Handle.Z;
    }

    private static int dist(int x, int y, int ax, int ay) {
        int dx = x - ax, dy = y - ay;
        return (int) Math.sqrt(dx * dx + dy * dy);
    }
}
