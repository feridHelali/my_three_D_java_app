package com.threedjava.render;

/**
 * Projected screen point. {@code depth} = NDC z; {@code behindCamera} = clipW <= 0.
 * Public fields; accessor methods also provided.
 */
public final class ScreenPoint {

    public final double x;
    public final double y;
    public final double depth;
    public final boolean behindCamera;

    public ScreenPoint(double x, double y, double depth, boolean behindCamera) {
        this.x = x;
        this.y = y;
        this.depth = depth;
        this.behindCamera = behindCamera;
    }

    public double x() { return x; }
    public double y() { return y; }
    public double depth() { return depth; }
    public boolean behindCamera() { return behindCamera; }

    public boolean onScreen(int width, int height) {
        return !behindCamera && x >= 0 && x <= width && y >= 0 && y <= height;
    }
}
