package com.threedjava.render;

import com.threedjava.math.Mat4;
import com.threedjava.mesh.Mesh;
import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

/**
 * Screen-space object picking. Projects triangulated faces; 2D point-in-triangle; nearest
 * {@link ScreenPoint#depth()}. No matrix inverse needed. Returns null if nothing hit.
 */
public final class Picker {

    private Picker() { }

    public static SceneObject pickObject(Scene scene, Viewport vp, int sx, int sy) {
        Mat4 viewProj = vp.viewProjection();
        SceneObject best = null;
        double bestDepth = Double.POSITIVE_INFINITY;

        for (SceneObject obj : scene.objects()) {
            if (!obj.visible) continue;
            Mesh mesh = obj.mesh;
            mesh.rebuild();
            int n = mesh.vertexCount();
            if (n == 0) continue;

            Mat4 model = obj.modelMatrix();
            ScreenPoint[] pts = new ScreenPoint[n];
            for (int i = 0; i < n; i++) {
                pts[i] = vp.projectToScreen(mesh.vertex(i).position, viewProj, model);
            }

            for (int[] tri : mesh.triangulated()) {
                ScreenPoint a = pts[tri[0]];
                ScreenPoint b = pts[tri[1]];
                ScreenPoint c = pts[tri[2]];
                if (a.behindCamera || b.behindCamera || c.behindCamera) continue;
                if (!pointInTriangle(sx, sy, a, b, c)) continue;
                double depth = (a.depth + b.depth + c.depth) / 3.0;
                if (depth < bestDepth) {
                    bestDepth = depth;
                    best = obj;
                }
            }
        }
        return best;
    }

    /** 2D point-in-triangle (barycentric sign test). */
    static boolean pointInTriangle(double px, double py, ScreenPoint a, ScreenPoint b, ScreenPoint c) {
        double d1 = sign(px, py, a.x, a.y, b.x, b.y);
        double d2 = sign(px, py, b.x, b.y, c.x, c.y);
        double d3 = sign(px, py, c.x, c.y, a.x, a.y);
        boolean hasNeg = (d1 < 0) || (d2 < 0) || (d3 < 0);
        boolean hasPos = (d1 > 0) || (d2 > 0) || (d3 > 0);
        return !(hasNeg && hasPos);
    }

    private static double sign(double px, double py, double ax, double ay, double bx, double by) {
        return (px - bx) * (ay - by) - (ax - bx) * (py - by);
    }
}
