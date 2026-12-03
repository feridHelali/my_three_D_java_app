package com.threedjava.render;

import com.threedjava.math.Mat4;
import com.threedjava.math.Vec3;
import com.threedjava.mesh.Edge;
import com.threedjava.mesh.Mesh;
import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Pure-Java **wireframe** renderer. Software projection; no shading, no shadows, no materials, no
 * lights, no shader pipeline. Draws grid + RGB axes + edges + vertices + selection + optional
 * UNLIT flat fill.
 */
public final class WireframeRenderer implements Renderer {

    public final RenderStyle style = new RenderStyle();
    /** render mode. */
    public com.threedjava.render.RenderMode renderMode = com.threedjava.render.RenderMode.WIREFRAME;

    @Override public void render(Scene scene, Viewport viewport, Graphics2D g) {
        if (viewport.width <= 0 || viewport.height <= 0) return;
        RenderingHints hints = g.getRenderingHints();
        if (style.antialias) {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        }

        g.setColor(style.background);
        g.fillRect(0, 0, viewport.width, viewport.height);

        Mat4 vp = viewport.viewProjection();
        if (style.grid) drawGrid(g, viewport, vp);
        if (style.axes) drawAxes(g, viewport, vp);

        for (SceneObject obj : scene.objects()) {
            if (!obj.visible) continue;
            renderObject(scene, obj, viewport, vp, g);
        }

        g.setRenderingHints(hints);
    }

    // ---------------------------------------------------------------- object

    private void renderObject(Scene scene, SceneObject obj, Viewport vp, Mat4 viewProj, Graphics2D g) {
        Mesh mesh = obj.mesh;
        mesh.rebuild();
        int n = mesh.vertexCount();
        if (n == 0) return;

        Mat4 model = obj.modelMatrix();
        ScreenPoint[] pts = new ScreenPoint[n];
        for (int i = 0; i < n; i++) {
            pts[i] = vp.projectToScreen(mesh.vertex(i).position, viewProj, model);
        }

        boolean sel = obj.selected;

        // render mode: WIREFRAME=no fill; SOLID=fill; EDIT=wireframe+elements
        boolean solid = renderMode == com.threedjava.render.RenderMode.SOLID;
        boolean edit = renderMode == com.threedjava.render.RenderMode.EDIT || (scene != null && scene.editMode() == com.threedjava.scene.EditMode.EDIT);
        if (style.flatFill || solid) {
            Vec3 lightDir = new Vec3(0.4, 0.3, 0.85).normalized();
            java.awt.Color base = style.flatFillColor;
            for (com.threedjava.mesh.Face f : mesh.faces()) {
                // simple Lambert shading for solid mode
                java.awt.Color fc = base;
                if (solid) {
                    Vec3 wn = model.transformVector(f.normal).normalized();
                    double diff = Math.max(0.0, wn.dot(lightDir));
                    double shade = 0.25 + 0.75 * diff;
                    fc = shadeColor(base, shade);
                }
                g.setColor(fc);
                int[] vIds = f.verts;
                for (int i = 1; i + 1 < vIds.length; i++) {
                    ScreenPoint a = pts[vIds[0]], b = pts[vIds[i]], c = pts[vIds[i + 1]];
                    if (a.behindCamera || b.behindCamera || c.behindCamera) continue;
                    int[] xs = {(int) Math.round(a.x), (int) Math.round(b.x), (int) Math.round(c.x)};
                    int[] ys = {(int) Math.round(a.y), (int) Math.round(b.y), (int) Math.round(c.y)};
                    g.fillPolygon(xs, ys, 3);
                }
            }
        }

        // draw selected face highlights in edit mode
        if (edit) {
            g.setColor(new Color(255, 200, 0, 90));
            for (com.threedjava.mesh.Face f : mesh.faces()) {
                if (!f.selected) continue;
                int[] vIds = f.verts;
                for (int i = 1; i + 1 < vIds.length; i++) {
                    ScreenPoint a = pts[vIds[0]], b = pts[vIds[i]], c = pts[vIds[i + 1]];
                    if (a.behindCamera || b.behindCamera || c.behindCamera) continue;
                    int[] xs = {(int) Math.round(a.x), (int) Math.round(b.x), (int) Math.round(c.x)};
                    int[] ys = {(int) Math.round(a.y), (int) Math.round(b.y), (int) Math.round(c.y)};
                    g.fillPolygon(xs, ys, 3);
                }
            }
        }

        // edges (wireframe + edit; solid keeps outline too)
        g.setStroke(new BasicStroke(edit ? 1.5f : 1.0f));
        for (Edge e : mesh.edges()) {
            ScreenPoint a = pts[e.a];
            ScreenPoint b = pts[e.b];
            if (a.behindCamera || b.behindCamera) continue;
            Color c;
            if (edit && e.selected) {
                c = new Color(255, 140, 0); // highlight selected edge
            } else {
                c = sel ? style.edgeSelected : (e.isBoundary() ? style.boundaryEdge : style.edge);
            }
            g.setColor(c);
            g.drawLine((int) Math.round(a.x), (int) Math.round(a.y), (int) Math.round(b.x), (int) Math.round(b.y));
        }

        // vertices
        if (style.vertices || edit) {
            for (int i = 0; i < n; i++) {
                ScreenPoint p = pts[i];
                if (p.behindCamera) continue;
                boolean vsel = mesh.vertex(i).selected;
                int r = (edit && vsel) ? 4 : (sel ? 3 : 2);
                if (edit && vsel) g.setColor(new Color(255, 220, 0));
                else g.setColor(sel ? style.vertexSelected : style.vertexColor);
                g.fillRect((int) Math.round(p.x) - r, (int) Math.round(p.y) - r, r * 2, r * 2);
            }
        }
    }

    // ---------------------------------------------------------------- grid

    private void drawGrid(Graphics2D g, Viewport vp, Mat4 viewProj) {
        int n = style.gridLines;
        double step = style.gridStep;
        double extent = n * step;
        g.setStroke(new BasicStroke(1.0f));
        for (int i = -n; i <= n; i++) {
            double d = i * step;
            boolean major = (i == 0) || (i % 5 == 0);
            g.setColor(major ? style.gridMajor : style.gridColor);
            // line parallel to X at y=d
            drawWorldLine(g, vp, viewProj, new Vec3(-extent, d, 0), new Vec3(extent, d, 0));
            // line parallel to Y at x=d
            drawWorldLine(g, vp, viewProj, new Vec3(d, -extent, 0), new Vec3(d, extent, 0));
        }
    }

    // ---------------------------------------------------------------- axes

    private void drawAxes(Graphics2D g, Viewport vp, Mat4 viewProj) {
        double len = style.gridLines * style.gridStep;
        g.setStroke(new BasicStroke(2.0f));
        g.setColor(style.axisX);
        drawWorldLine(g, vp, viewProj, Vec3.ZERO, new Vec3(len, 0, 0));
        g.setColor(style.axisY);
        drawWorldLine(g, vp, viewProj, Vec3.ZERO, new Vec3(0, len, 0));
        g.setColor(style.axisZ);
        drawWorldLine(g, vp, viewProj, Vec3.ZERO, new Vec3(0, 0, len));
    }

    private void drawWorldLine(Graphics2D g, Viewport vp, Mat4 viewProj, Vec3 a, Vec3 b) {
        ScreenPoint pa = vp.projectToScreen(a, viewProj);
        ScreenPoint pb = vp.projectToScreen(b, viewProj);
        if (pa.behindCamera || pb.behindCamera) return;
        g.drawLine((int) Math.round(pa.x), (int) Math.round(pa.y), (int) Math.round(pb.x), (int) Math.round(pb.y));
    }

    private static java.awt.Color shadeColor(java.awt.Color c, double factor) {
        int r = (int) Math.max(0, Math.min(255, c.getRed() * factor));
        int g = (int) Math.max(0, Math.min(255, c.getGreen() * factor));
        int b = (int) Math.max(0, Math.min(255, c.getBlue() * factor));
        return new java.awt.Color(r, g, b, c.getAlpha());
    }

}
