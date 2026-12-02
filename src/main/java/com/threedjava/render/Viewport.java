package com.threedjava.render;

import com.threedjava.math.Mat4;
import com.threedjava.math.Vec3;
import com.threedjava.math.Vec4;
import com.threedjava.scene.Camera;

/** Viewport size + camera; software projection world->screen. */
public final class Viewport {

    public int width;
    public int height;
    public Camera camera;

    public Viewport(int width, int height, Camera camera) {
        this.width = width;
        this.height = height;
        this.camera = camera;
    }

    public double aspect() { return height == 0 ? 1.0 : (double) width / height; }

    public Mat4 viewProjection() { return camera.viewProjection(aspect()); }

    /** Project world point using {@code vp} (view-projection) and {@code model}. */
    public ScreenPoint projectToScreen(Vec3 world, Mat4 vp, Mat4 model) {
        Mat4 mvp = vp.multiply(model);
        Vec4 clip = mvp.transform(new Vec4(world.x, world.y, world.z, 1.0));
        boolean behind = clip.w <= 0.0;
        double invW = clip.w == 0.0 ? 1.0 : 1.0 / clip.w;
        double nx = clip.x * invW;
        double ny = clip.y * invW;
        double nz = clip.z * invW;
        double sx = (nx + 1.0) * 0.5 * width;
        double sy = (1.0 - ny) * 0.5 * height;
        return new ScreenPoint(sx, sy, nz, behind);
    }

    public ScreenPoint projectToScreen(Vec3 world, Mat4 vp) {
        return projectToScreen(world, vp, Mat4.identity());
    }

    public void resize(int w, int h) { this.width = Math.max(1, w); this.height = Math.max(1, h); }
}
