package com.threedjava.render;

import com.threedjava.math.Mat4;
import com.threedjava.mesh.Edge;
import com.threedjava.mesh.Face;
import com.threedjava.mesh.Mesh;
import com.threedjava.scene.SceneObject;

/**
 * Screen-space element picking for **vertex / edge / face** modes. No shading. Returns indices or
 * -1. (Selection scaffold; robust element picking is later.)
 */
public final class ElementPicker {

    private ElementPicker() { }

    /** Nearest projected vertex within {@code tolPx}; else -1. */
    public static int pickVertex(SceneObject obj, Viewport vp, int sx, int sy, double tolPx) {
        Mesh mesh = obj.mesh; mesh.rebuild();
        Mat4 vp2 = vp.viewProjection(); Mat4 model = obj.modelMatrix();
        int n = mesh.vertexCount();
        double best = tolPx * tolPx; int bestIdx = -1;
        for (int i = 0; i < n; i++) {
            ScreenPoint p = vp.projectToScreen(mesh.vertex(i).position, vp2, model);
            if (p.behindCamera) continue;
            double d = (p.x - sx) * (p.x - sx) + (p.y - sy) * (p.y - sy);
            if (d <= best) { best = d; bestIdx = i; }
        }
        return bestIdx;
    }

    /** Nearest projected edge midpoint within {@code tolPx}; else -1. */
    public static int pickEdge(SceneObject obj, Viewport vp, int sx, int sy, double tolPx) {
        Mesh mesh = obj.mesh; mesh.rebuild();
        Mat4 vp2 = vp.viewProjection(); Mat4 model = obj.modelMatrix();
        double best = tolPx * tolPx; int bestIdx = -1;
        for (Edge e : mesh.edges()) {
            ScreenPoint a = vp.projectToScreen(mesh.vertex(e.a).position, vp2, model);
            ScreenPoint b = vp.projectToScreen(mesh.vertex(e.b).position, vp2, model);
            if (a.behindCamera || b.behindCamera) continue;
            double mx = (a.x + b.x) * 0.5, my = (a.y + b.y) * 0.5;
            double d = (mx - sx) * (mx - sx) + (my - sy) * (my - sy);
            if (d <= best) { best = d; bestIdx = e.id; }
        }
        return bestIdx;
    }

    /** Face under screen point (object picker logic, returns face id); else -1. */
    public static int pickFace(SceneObject obj, Viewport vp, int sx, int sy) {
        Mesh mesh = obj.mesh; mesh.rebuild();
        Mat4 vp2 = vp.viewProjection(); Mat4 model = obj.modelMatrix();
        int n = mesh.vertexCount();
        ScreenPoint[] pts = new ScreenPoint[n];
        for (int i = 0; i < n; i++) pts[i] = vp.projectToScreen(mesh.vertex(i).position, vp2, model);
        int bestFace = -1; double bestDepth = Double.POSITIVE_INFINITY;
        for (Face f : mesh.faces()) {
            // fan triangulate face; test point-in-triangle
            int[] v = f.verts;
            for (int i = 1; i + 1 < v.length; i++) {
                ScreenPoint a = pts[v[0]], b = pts[v[i]], c = pts[v[i + 1]];
                if (a.behindCamera || b.behindCamera || c.behindCamera) continue;
                if (pointInTri(sx, sy, a, b, c)) {
                    double depth = (a.depth + b.depth + c.depth) / 3.0;
                    if (depth < bestDepth) { bestDepth = depth; bestFace = f.id; }
                }
            }
        }
        return bestFace;
    }

    private static boolean pointInTri(double px, double py, ScreenPoint a, ScreenPoint b, ScreenPoint c) {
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
