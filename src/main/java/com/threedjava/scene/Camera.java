package com.threedjava.scene;

import com.threedjava.math.Bounds;
import com.threedjava.math.Mat4;
import com.threedjava.math.MathUtil;
import com.threedjava.math.Vec3;

/**
 * Orbit camera. **Z-up**. `eye()` orbits {@link #target} by yaw/pitch at {@link #distance}.
 * Perspective or orthographic. No shading/shadows involved.
 */
public final class Camera {

    public Vec3 target = Vec3.ZERO;
    public double distance = 8.0;
    public double yaw = Math.toRadians(45.0);     // azimuth around +Z
    public double pitch = Math.toRadians(30.0);   // elevation; clamped
    public double fovY = Math.toRadians(50.0);
    public boolean orthographic = false;
    public double orthoScale = 5.0;
    public double near = 0.05;
    public double far = 10000.0;
    public Vec3 up = Vec3.UNIT_Z;

    private static final double PITCH_LIMIT = Math.toRadians(89.5);

    public Vec3 eye() {
        double cp = Math.cos(pitch);
        Vec3 dir = new Vec3(cp * Math.cos(yaw), cp * Math.sin(yaw), Math.sin(pitch));
        return target.add(dir.mul(distance));
    }

    public Mat4 viewMatrix() { return Mat4.lookAt(eye(), target, up); }

    public Mat4 projectionMatrix(double aspect) {
        if (aspect <= 0.0 || !MathUtil.isFinite(aspect)) aspect = 1.0;
        if (orthographic) {
            double halfH = Math.max(0.0001, orthoScale);
            double halfW = halfH * aspect;
            return Mat4.orthographic(-halfW, halfW, -halfH, halfH, near, far);
        }
        return Mat4.perspective(fovY, aspect, near, far);
    }

    public Mat4 viewProjection(double aspect) { return projectionMatrix(aspect).multiply(viewMatrix()); }

    // ---------------------------------------------------------------- navigation

    public void orbit(double dYaw, double dPitch) {
        yaw += dYaw;
        pitch = MathUtil.clamp(pitch + dPitch, -PITCH_LIMIT, PITCH_LIMIT);
    }

    /** Pan target in the camera plane. {@code dx}/{@code dy} in pixels; scale by distance. */
    public void reset() {
        target = Vec3.ZERO;
        distance = 8.0;
        yaw = Math.toRadians(45.0);
        pitch = Math.toRadians(30.0);
        fovY = Math.toRadians(50.0);
        orthographic = false;
        orthoScale = 5.0;
        near = 0.05;
        far = 10000.0;
        up = Vec3.UNIT_Z;
    }

    public void pan(double dx, double dy, double pixelScale) {
        Vec3 fwd = target.sub(eye()).normalized();
        Vec3 right = fwd.cross(up).normalized();
        Vec3 upv = right.cross(fwd).normalized();
        double k = distance * pixelScale;
        target = target.add(right.mul(-dx * k)).add(upv.mul(dy * k));
    }

    public void zoom(double factor) {
        if (factor <= 0.0 || !MathUtil.isFinite(factor)) return;
        distance = Math.max(0.001, distance * factor);
        orthoScale = Math.max(0.0001, orthoScale * factor);
    }

    /** Frame a bounding box: center target, set distance/orthoScale to fit. */
    public void frame(Bounds b) {
        if (b == null || b.isEmpty()) {
            target = Vec3.ZERO;
            distance = 8.0;
            orthoScale = 5.0;
            return;
        }
        target = b.center();
        double r = Math.max(b.radius(), 0.001);
        distance = r / Math.sin(fovY * 0.5) * 1.2;
        distance = Math.max(distance, 0.01);
        orthoScale = r * 1.2;
    }

    /** Apply a Blender-style view preset (numeric pad). Keeps target/distance. */
    public void applyViewPreset(ViewPreset preset) {
        switch (preset == null ? ViewPreset.FRONT_RIGHT_TOP_USER : preset) {
            case FRONT -> { yaw = Math.toRadians(90); pitch = 0; }      // look along +Y? front
            case BACK -> { yaw = Math.toRadians(-90); pitch = 0; }
            case LEFT -> { yaw = Math.toRadians(180); pitch = 0; }
            case RIGHT -> { yaw = 0; pitch = 0; }
            case TOP -> { yaw = 0; pitch = Math.toRadians(89.5); }
            case BOTTOM -> { yaw = 0; pitch = Math.toRadians(-89.5); }
            case FRONT_RIGHT_TOP_USER -> { yaw = Math.toRadians(45); pitch = Math.toRadians(30); }
        }
    }

    /** Zoom region scaffold: frame a sub-rectangle of the view. */
    public void zoomRegion(double left, double top, double right, double bottom, int viewWidth, int viewHeight) {
        // scaffold: zoom in proportionally to region size
        double w = Math.max(1.0, Math.abs(right - left)), h = Math.max(1.0, Math.abs(bottom - top));
        double viewW = Math.max(1, viewWidth), viewH = Math.max(1, viewHeight);
        double factor = Math.min(viewW / w, viewH / h);
        if (factor > 1.0) zoom(1.0 / Math.sqrt(factor));
    }

    public Camera copy() {
        Camera c = new Camera();
        c.target = target; c.distance = distance; c.yaw = yaw; c.pitch = pitch;
        c.fovY = fovY; c.orthographic = orthographic; c.orthoScale = orthoScale;
        c.near = near; c.far = far; c.up = up;
        return c;
    }
}
