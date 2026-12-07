package com.threedjava.render;

import com.threedjava.math.Mat4;
import com.threedjava.math.Vec3;
import com.threedjava.mesh.Edge;
import com.threedjava.mesh.Face;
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
    /** lights (S11). */
    public final java.util.List<com.threedjava.rendering.Light> lights = new java.util.ArrayList<>(
            java.util.List.of(com.threedjava.rendering.Light.directional(new Vec3(-0.4, -0.3, -0.85), Vec3.ONE, 1.0)));

    // simple z-buffer for solid pass
    private float[] zDepth;
    private int[] zPixels;
    private int zW, zH;
    private java.awt.image.BufferedImage zImg;
    // shadow map (basic)
    private float[] shadowDepth;
    private int shadowSize = 512;
    private Mat4 shadowVP = Mat4.identity();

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

        boolean useZ = renderMode == com.threedjava.render.RenderMode.SOLID;
        if (useZ) beginZBuffer(viewport.width, viewport.height);
        if (useZ && style.shadows) buildShadowMap(scene);
        for (SceneObject obj : scene.objects()) {
            if (!obj.visible) continue;
            renderObject(scene, obj, viewport, vp, g, useZ, useZ ? 1 : 0);
        }
        if (useZ) {
            g.drawImage(zImg, 0, 0, null);
            for (SceneObject obj : scene.objects()) {
                if (!obj.visible) continue;
                renderObject(scene, obj, viewport, vp, g, useZ, 2);
            }
        }
        drawOverlays(scene, viewport, vp, g);

        g.setRenderingHints(hints);
    }

    private void drawOverlays(Scene scene, Viewport vp, Mat4 viewProj, Graphics2D g) {
        if (style.show3dCursor) {
            drawMarker(g, vp, viewProj, scene.cursor().position, new java.awt.Color(0xFF, 0x66, 0x66), 6, true);
        }
        if (style.showOrigins) {
            for (SceneObject obj : scene.objects()) {
                if (!obj.visible) continue;
                Vec3 p = obj.transform.toMatrix().transformPoint(Vec3.ZERO);
                drawMarker(g, vp, viewProj, p, obj == scene.active() ? new java.awt.Color(0xFF, 0xCC, 0x40) : new java.awt.Color(0xFF, 0xA0, 0x20), 4, false);
            }
        }
    }

    private void drawMarker(Graphics2D g, Viewport vp, Mat4 viewProj, Vec3 world, java.awt.Color color, int r, boolean crosshair) {
        Vec3 clip = viewProj.transformPoint(world);
        if (clip.z < -1 || clip.z > 1) return;
        double sx = (clip.x * 0.5 + 0.5) * vp.width;
        double sy = (1.0 - (clip.y * 0.5 + 0.5)) * vp.height;
        int x = (int) Math.round(sx), y = (int) Math.round(sy);
        g.setColor(color);
        g.drawOval(x - r, y - r, r * 2, r * 2);
        if (crosshair) {
            g.drawLine(x - r - 2, y, x + r + 2, y);
            g.drawLine(x, y - r - 2, x, y + r + 2);
        } else {
            g.drawLine(x - 2, y, x + 2, y);
            g.drawLine(x, y - 2, x, y + 2);
        }
    }

    private void buildShadowMap(Scene scene) {
        shadowDepth = new float[shadowSize * shadowSize];
        java.util.Arrays.fill(shadowDepth, Float.POSITIVE_INFINITY);
        Vec3 lightDir = new Vec3(-0.4, -0.3, -0.85).normalized(); // shine direction
        for (com.threedjava.rendering.Light l : lights) {
            if (l.type == com.threedjava.rendering.Light.Type.DIRECTIONAL) { lightDir = l.direction.normalized(); break; }
        }
        // light looks toward scene center along lightDir
        com.threedjava.math.Bounds b = scene.worldBounds();
        Vec3 center = b.isEmpty() ? Vec3.ZERO : b.center();
        double r = b.isEmpty() ? 10 : Math.max(10, b.radius() * 2.0);
        Vec3 lightPos = center.sub(lightDir.mul(r));
        Vec3 up = Math.abs(lightDir.dot(Vec3.UNIT_Y)) > 0.9 ? Vec3.UNIT_Z : Vec3.UNIT_Y;
        Mat4 view = Mat4.lookAt(lightPos, center, up);
        Mat4 proj = Mat4.orthographic(-r, r, -r, r, 0.1, r * 4.0);
        shadowVP = proj.multiply(view);

        // rasterize scene into shadow depth
        for (SceneObject obj : scene.objects()) {
            if (!obj.visible) continue;
            Mesh mesh = (renderMode == com.threedjava.render.RenderMode.EDIT ? obj.mesh : obj.evaluatedMesh());
            mesh.rebuild();
            Mat4 model = obj.modelMatrix();
            int n = mesh.vertexCount();
            ScreenPoint[] pts = new ScreenPoint[n];
            for (int i = 0; i < n; i++) {
                pts[i] = projectToShadow(mesh.vertex(i).position, shadowVP, model);
            }
            for (com.threedjava.mesh.Face f : mesh.faces()) {
                int[] vIds = f.verts;
                for (int i = 1; i + 1 < vIds.length; i++) {
                    ScreenPoint sa = pts[vIds[0]], sb = pts[vIds[i]], sc = pts[vIds[i+1]];
                    if (sa.behindCamera || sb.behindCamera || sc.behindCamera) continue;
                    rasterizeShadowTri(sa, sb, sc);
                }
            }
        }
    }

    private ScreenPoint projectToShadow(Vec3 local, Mat4 vp, Mat4 model) {
        Vec3 world = model.transformPoint(local);
        Vec3 clip = vp.transformPoint(world);
        double x = (clip.x * 0.5 + 0.5) * (shadowSize - 1);
        double y = (1.0 - (clip.y * 0.5 + 0.5)) * (shadowSize - 1);
        return new ScreenPoint(x, y, clip.z, false);
    }

    private void rasterizeShadowTri(ScreenPoint a, ScreenPoint b, ScreenPoint c) {
        int minX = Math.max(0, (int) Math.floor(Math.min(a.x, Math.min(b.x, c.x))));
        int maxX = Math.min(shadowSize - 1, (int) Math.ceil(Math.max(a.x, Math.max(b.x, c.x))));
        int minY = Math.max(0, (int) Math.floor(Math.min(a.y, Math.min(b.y, c.y))));
        int maxY = Math.min(shadowSize - 1, (int) Math.ceil(Math.max(a.y, Math.max(b.y, c.y))));
        double area = edgeFn(a.x, a.y, b.x, b.y, c.x, c.y);
        if (Math.abs(area) < 1e-8) return;
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                double px = x + 0.5, py = y + 0.5;
                double w0 = edgeFn(b.x, b.y, c.x, c.y, px, py);
                double w1 = edgeFn(c.x, c.y, a.x, a.y, px, py);
                double w2 = edgeFn(a.x, a.y, b.x, b.y, px, py);
                if ((w0 >= 0 && w1 >= 0 && w2 >= 0 && area > 0) || (w0 <= 0 && w1 <= 0 && w2 <= 0 && area < 0)) {
                    w0 /= area; w1 /= area; w2 /= area;
                    float depth = (float) (w0 * a.depth + w1 * b.depth + w2 * c.depth);
                    int idx = y * shadowSize + x;
                    if (depth < shadowDepth[idx]) shadowDepth[idx] = depth;
                }
            }
        }
    }

    private double shadowFactor(Vec3 worldPos) {
        if (shadowDepth == null || !style.shadows) return 1.0;
        Vec3 clip = shadowVP.transformPoint(worldPos);
        double sx = (clip.x * 0.5 + 0.5) * (shadowSize - 1);
        double sy = (1.0 - (clip.y * 0.5 + 0.5)) * (shadowSize - 1);
        int ix = (int) Math.round(sx), iy = (int) Math.round(sy);
        if (ix < 1 || iy < 1 || ix >= shadowSize - 1 || iy >= shadowSize - 1) return 1.0;
        float d = (float) clip.z;
        float bias = 0.0025f;
        int lit = 0;
        for (int oy = -1; oy <= 1; oy++) {
            for (int ox = -1; ox <= 1; ox++) {
                if (d - bias <= shadowDepth[(iy + oy) * shadowSize + (ix + ox)]) lit++;
            }
        }
        return lit / 9.0;
    }

    private void beginZBuffer(int w, int h) {
        if (zImg == null || zW != w || zH != h) {
            zW = w; zH = h;
            zImg = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            zPixels = ((java.awt.image.DataBufferInt) zImg.getRaster().getDataBuffer()).getData();
            zDepth = new float[w * h];
        } else {
            zPixels = ((java.awt.image.DataBufferInt) zImg.getRaster().getDataBuffer()).getData();
        }
        java.util.Arrays.fill(zPixels, 0);
        java.util.Arrays.fill(zDepth, Float.POSITIVE_INFINITY);
    }

    // ---------------------------------------------------------------- object
    // pass: 0=all, 1=solid fill only (z-buffer), 2=lines/verts only

    private void renderObject(Scene scene, SceneObject obj, Viewport vp, Mat4 viewProj, Graphics2D g, boolean useZ, int pass) {
        Mesh mesh = (renderMode == com.threedjava.render.RenderMode.EDIT ? obj.mesh : obj.evaluatedMesh());
        mesh.rebuild();
        int n = mesh.vertexCount();
        if (n == 0) return;

        Mat4 model = obj.modelMatrix();
        ScreenPoint[] pts = new ScreenPoint[n];
        for (int i = 0; i < n; i++) {
            pts[i] = vp.projectToScreen(mesh.vertex(i).position, viewProj, model);
        }

        boolean sel = obj.selected;
        boolean solid = renderMode == com.threedjava.render.RenderMode.SOLID;
        boolean edit = renderMode == com.threedjava.render.RenderMode.EDIT || (scene != null && scene.editMode() == com.threedjava.scene.EditMode.EDIT);

        boolean doFill = (pass == 0 || pass == 1) && (style.flatFill || solid);
        boolean doLines = (pass == 0 || pass == 2);

        if (doFill) {
            java.awt.Color base = style.flatFillColor;
            if (obj.material != null && obj.material.albedo != null) {
                Vec3 a = obj.material.albedo;
                base = new java.awt.Color((int)(clamp01(a.x)*255),(int)(clamp01(a.y)*255),(int)(clamp01(a.z)*255));
            }
            Vec3 camEye = scene == null ? null : scene.camera().eye();
            for (com.threedjava.mesh.Face f : mesh.faces()) {
                Vec3 wnFace = model.transformVector(f.normal).normalized();
                boolean front = camEye == null || wnFace.dot(camEye.sub(model.transformPoint(f.center))) >= 0;
                if (style.backfaceCulling && solid && camEye != null) {
                    if (!front) continue;
                }
                java.awt.Color faceBase = base;
                if (style.faceOrientation) {
                    faceBase = front ? new java.awt.Color(0x60, 0x90, 0xD8) : new java.awt.Color(0xD8, 0x60, 0x60);
                }
                int[] vIds = f.verts;
                for (int i = 1; i + 1 < vIds.length; i++) {
                    ScreenPoint a = pts[vIds[0]], b = pts[vIds[i]], c = pts[vIds[i + 1]];
                    if (a.behindCamera || b.behindCamera || c.behindCamera) continue;
                    if (useZ && pass == 1) {
                        Vec3 n0, n1, n2;
                        if (style.smoothShading && obj.smoothShading) {
                            n0 = model.transformVector(mesh.vertex(vIds[0]).normal).normalized();
                            n1 = model.transformVector(mesh.vertex(vIds[i]).normal).normalized();
                            n2 = model.transformVector(mesh.vertex(vIds[i + 1]).normal).normalized();
                        } else {
                            Vec3 fn = model.transformVector(f.normal).normalized();
                            n0 = fn; n1 = fn; n2 = fn;
                        }
                        Vec3 wp0 = model.transformPoint(mesh.vertex(vIds[0]).position);
                        Vec3 wp1 = model.transformPoint(mesh.vertex(vIds[i]).position);
                        Vec3 wp2 = model.transformPoint(mesh.vertex(vIds[i + 1]).position);
                        com.threedjava.mesh.Vertex vv0 = mesh.vertex(vIds[0]);
                        com.threedjava.mesh.Vertex vv1 = mesh.vertex(vIds[i]);
                        com.threedjava.mesh.Vertex vv2 = mesh.vertex(vIds[i + 1]);
                        boolean hasUvs = vv0.hasUv() && vv1.hasUv() && vv2.hasUv();
                        rasterizeTri(a, b, c, n0, n1, n2, wp0, wp1, wp2, faceBase, solid && !style.faceOrientation, obj.material == null ? null : obj.material.texture,
                                vv0.u, vv0.v, vv1.u, vv1.v, vv2.u, vv2.v, hasUvs);
                    } else {
                        java.awt.Color fc = faceBase;
                        if (solid && !style.faceOrientation) {
                            Vec3 wn = model.transformVector(f.normal).normalized();
                            fc = shadeColorLit(faceBase, wn);
                        }
                        g.setColor(fc);
                        int[] xs = {(int) Math.round(a.x), (int) Math.round(b.x), (int) Math.round(c.x)};
                        int[] ys = {(int) Math.round(a.y), (int) Math.round(b.y), (int) Math.round(c.y)};
                        g.fillPolygon(xs, ys, 3);
                    }
                }
            }
        }

        if (!doLines) return;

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

        // edges (wireframe/edit always; solid uses overlay mode)
        boolean drawEdges = !solid || style.solidWireOverlay != RenderStyle.SolidWireOverlay.OFF || obj.showWire;
        if (drawEdges) {
            g.setStroke(new BasicStroke(edit ? 1.5f : 1.0f));
            for (Edge e : mesh.edges()) {
                ScreenPoint a = pts[e.a];
                ScreenPoint b = pts[e.b];
                if (a.behindCamera || b.behindCamera) continue;
                boolean selectedEdge = edit && e.selected;
                if (solid && !edit && !obj.showWire && style.solidWireOverlay == RenderStyle.SolidWireOverlay.SELECTED_ONLY && !selectedEdge) continue;
                Color c;
                if (selectedEdge) {
                    c = new Color(255, 140, 0);
                } else if (solid && !edit) {
                    if (obj.showWire && style.solidWireOverlay == RenderStyle.SolidWireOverlay.OFF) c = new Color(150, 150, 150);
                    else if (style.solidWireOverlay == RenderStyle.SolidWireOverlay.LIGHT) c = new Color(150, 150, 150);
                    else if (style.solidWireOverlay == RenderStyle.SolidWireOverlay.DARK) c = style.edge;
                    else if (style.solidWireOverlay == RenderStyle.SolidWireOverlay.SELECTED_ONLY) c = new Color(255, 160, 64);
                    else c = new Color(150, 150, 150);
                } else {
                    c = sel ? style.edgeSelected : (e.isBoundary() ? style.boundaryEdge : style.edge);
                }
                g.setColor(c);
                g.drawLine((int) Math.round(a.x), (int) Math.round(a.y), (int) Math.round(b.x), (int) Math.round(b.y));
            }
        }

        // vertices: show in wireframe/edit; hide in SOLID/shaded view unless editing elements
        boolean showVerts = edit || (renderMode == com.threedjava.render.RenderMode.WIREFRAME && style.vertices);
        if (showVerts) {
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

        if (style.showNormals && (pass == 0 || pass == 2)) {
            g.setColor(new Color(0x80, 0xD0, 0xFF));
            double len = 0.3;
            for (Face f : mesh.faces()) {
                int[] vIds = f.verts;
                if (vIds.length < 3) continue;
                Vec3 p0 = mesh.vertex(vIds[0]).position;
                Vec3 p1 = mesh.vertex(vIds[1]).position;
                Vec3 p2 = mesh.vertex(vIds[2]).position;
                Vec3 nrm = p1.sub(p0).cross(p2.sub(p0));
                double nl = Math.sqrt(nrm.x*nrm.x+nrm.y*nrm.y+nrm.z*nrm.z);
                if (nl < 1e-9) continue;
                nrm = nrm.mul(1.0/nl);
                Vec3 center = Vec3.ZERO;
                for (int vi : vIds) center = center.add(mesh.vertex(vi).position);
                center = center.mul(1.0 / vIds.length);
                Vec3 tip = center.add(nrm.mul(len));
                ScreenPoint sc = vp.projectToScreen(center, viewProj, model);
                ScreenPoint st = vp.projectToScreen(tip, viewProj, model);
                if (sc.behindCamera || st.behindCamera) continue;
                g.drawLine((int)Math.round(sc.x),(int)Math.round(sc.y),(int)Math.round(st.x),(int)Math.round(st.y));
            }
        }
    }

    private void rasterizeTri(ScreenPoint a, ScreenPoint b, ScreenPoint c,
                               Vec3 n0, Vec3 n1, Vec3 n2,
                               Vec3 wp0, Vec3 wp1, Vec3 wp2,
                               java.awt.Color base, boolean shaded, java.awt.image.BufferedImage texture,
                               double u0,double v0,double u1,double v1,double u2,double v2, boolean hasUvs) {
        int minX = Math.max(0, (int) Math.floor(Math.min(a.x, Math.min(b.x, c.x))));
        int maxX = Math.min(zW - 1, (int) Math.ceil(Math.max(a.x, Math.max(b.x, c.x))));
        int minY = Math.max(0, (int) Math.floor(Math.min(a.y, Math.min(b.y, c.y))));
        int maxY = Math.min(zH - 1, (int) Math.ceil(Math.max(a.y, Math.max(b.y, c.y))));
        double area = edgeFn(a.x, a.y, b.x, b.y, c.x, c.y);
        if (Math.abs(area) < 1e-8) return;
        int baseRgb = base.getRGB();
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                double px = x + 0.5, py = y + 0.5;
                double w0 = edgeFn(b.x, b.y, c.x, c.y, px, py);
                double w1 = edgeFn(c.x, c.y, a.x, a.y, px, py);
                double w2 = edgeFn(a.x, a.y, b.x, b.y, px, py);
                if ((w0 >= 0 && w1 >= 0 && w2 >= 0 && area > 0) || (w0 <= 0 && w1 <= 0 && w2 <= 0 && area < 0)) {
                    w0 /= area; w1 /= area; w2 /= area;
                    float depth = (float) (w0 * a.depth + w1 * b.depth + w2 * c.depth);
                    int idx = y * zW + x;
                    if (depth < zDepth[idx]) {
                        zDepth[idx] = depth;
                        if (shaded) {
                            Vec3 n = new Vec3(
                                    n0.x * w0 + n1.x * w1 + n2.x * w2,
                                    n0.y * w0 + n1.y * w1 + n2.y * w2,
                                    n0.z * w0 + n1.z * w1 + n2.z * w2).normalized();
                            Vec3 worldPos = new Vec3(
                                    wp0.x * w0 + wp1.x * w1 + wp2.x * w2,
                                    wp0.y * w0 + wp1.y * w1 + wp2.y * w2,
                                    wp0.z * w0 + wp1.z * w1 + wp2.z * w2);
                            java.awt.Color texBase = base;
                            if (texture != null) {
                                double uu, vv;
                                if (hasUvs) {
                                    uu = u0 * w0 + u1 * w1 + u2 * w2;
                                    vv = v0 * w0 + v1 * w1 + v2 * w2;
                                    uu = uu - Math.floor(uu);
                                    vv = vv - Math.floor(vv);
                                } else {
                                    uu = worldPos.x - Math.floor(worldPos.x);
                                    vv = worldPos.z - Math.floor(worldPos.z);
                                }
                                int tx = Math.min(texture.getWidth()-1, Math.max(0, (int)(uu * texture.getWidth())));
                                int ty = Math.min(texture.getHeight()-1, Math.max(0, (int)((1.0 - vv) * texture.getHeight())));
                                texBase = new java.awt.Color(texture.getRGB(tx, ty), true);
                            }
                            zPixels[idx] = shadeColorLit(texBase, n, worldPos).getRGB();
                        } else {
                            zPixels[idx] = baseRgb;
                        }
                    }
                }
            }
        }
    }

    private static double edgeFn(double ax, double ay, double bx, double by, double cx, double cy) {
        return (cx - ax) * (by - ay) - (cy - ay) * (bx - ax);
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

    private java.awt.Color shadeColorLit(java.awt.Color base, Vec3 normal) { return shadeColorLit(base, normal, null); }

    private java.awt.Color shadeColorLit(java.awt.Color base, Vec3 normal, Vec3 worldPos) {
        Vec3 albedo = new Vec3(base.getRed()/255.0, base.getGreen()/255.0, base.getBlue()/255.0);
        Vec3 sum = new Vec3(0,0,0);
        double ambient = 0.0;
        boolean hasLight = false;
        double sf = worldPos != null ? shadowFactor(worldPos) : 1.0;
        for (com.threedjava.rendering.Light l : lights) {
            hasLight = true;
            if (l.type == com.threedjava.rendering.Light.Type.AMBIENT) {
                ambient += l.intensity;
                sum = sum.add(albedo.mul(l.color).mul(l.intensity));
            } else if (l.type == com.threedjava.rendering.Light.Type.DIRECTIONAL) {
                Vec3 lc = l.color.mul(l.intensity * (0.2 + 0.8 * sf));
                sum = sum.add(com.threedjava.rendering.ShadingModel.lambert(normal, l.direction, lc, albedo, 1.0, 0.0));
            } else {
                Vec3 dir = l.direction;
                Vec3 lc = l.color.mul(l.intensity);
                sum = sum.add(com.threedjava.rendering.ShadingModel.lambert(normal, dir, lc, albedo, 1.0, 0.0));
            }
        }
        if (!hasLight) sum = albedo;
        sum = sum.add(albedo.mul(Math.max(0.0, 0.18 - ambient)));
        sum = sum.clamp(0, 1);
        int rr = (int) Math.max(0, Math.min(255, sum.x * 255));
        int gg = (int) Math.max(0, Math.min(255, sum.y * 255));
        int bb = (int) Math.max(0, Math.min(255, sum.z * 255));
        return new java.awt.Color(rr, gg, bb, base.getAlpha());
    }

    private static double clamp01(double v) { return Math.max(0, Math.min(1, v)); }

    private static java.awt.Color shadeColor(java.awt.Color c, double factor) {
        int r = (int) Math.max(0, Math.min(255, c.getRed() * factor));
        int g = (int) Math.max(0, Math.min(255, c.getGreen() * factor));
        int b = (int) Math.max(0, Math.min(255, c.getBlue() * factor));
        return new java.awt.Color(r, g, b, c.getAlpha());
    }

}
