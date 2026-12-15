package com.threedjava.app;

import com.threedjava.math.Mat4;
import com.threedjava.scene.SceneObject;

/** S39.2c: extracted box/circle/lasso selection logic (no behavior change). */
final class ViewportSelectionController {
    private ViewportSelectionController() {}

    static boolean pointInPolygon(int x, int y, java.util.List<java.awt.Point> poly) {
        boolean inside = false;
        int n = poly.size();
        for (int i = 0, j = n - 1; i < n; j = i++) {
            int xi = poly.get(i).x, yi = poly.get(i).y;
            int xj = poly.get(j).x, yj = poly.get(j).y;
            boolean intersect = ((yi > y) != (yj > y)) && (x < (double)(xj - xi) * (y - yi) / ((double)(yj - yi) == 0 ? 1e-9 : (double)(yj - yi)) + xi);
            if (intersect) inside = !inside;
        }
        return inside;
    }

    static void applyLassoSelect(ViewportPanel p, boolean additive, boolean subtract) {
        if (p.lassoPoints.size() < 3) return;
        p.viewport.resize(Math.max(1, p.getWidth()), Math.max(1, p.getHeight()));
        com.threedjava.math.Mat4 vp = p.viewport.viewProjection();
        if (p.scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            SceneObject obj = p.scene.active();
            if (obj == null) return;
            Mat4 model = obj.modelMatrix();
            if (!additive && !subtract) {
                for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) v.selected = false;
                for (com.threedjava.mesh.Edge ed : obj.mesh.edges()) ed.selected = false;
                for (com.threedjava.mesh.Face f : obj.mesh.faces()) f.selected = false;
            }
            com.threedjava.scene.ElementMode em = p.scene.elementMode();
            if (em == com.threedjava.scene.ElementMode.VERTEX) {
                for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) {
                    com.threedjava.render.ScreenPoint sp = p.viewport.projectToScreen(v.position, vp, model);
                    if (!sp.behindCamera && pointInPolygon((int)sp.x, (int)sp.y, p.lassoPoints)) v.selected = !subtract;
                }
            } else if (em == com.threedjava.scene.ElementMode.EDGE) {
                for (com.threedjava.mesh.Edge ed : obj.mesh.edges()) {
                    com.threedjava.render.ScreenPoint a = p.viewport.projectToScreen(obj.mesh.vertex(ed.a).position, vp, model);
                    com.threedjava.render.ScreenPoint b = p.viewport.projectToScreen(obj.mesh.vertex(ed.b).position, vp, model);
                    if (a.behindCamera || b.behindCamera) continue;
                    int mx = (int)((a.x+b.x)*0.5), my = (int)((a.y+b.y)*0.5);
                    if (pointInPolygon(mx, my, p.lassoPoints)) ed.selected = !subtract;
                }
            } else {
                for (com.threedjava.mesh.Face f : obj.mesh.faces()) {
                    com.threedjava.math.Vec3 c = com.threedjava.math.Vec3.ZERO;
                    for (int vi : f.verts) c = c.add(obj.mesh.vertex(vi).position);
                    c = c.mul(1.0 / f.verts.length);
                    com.threedjava.render.ScreenPoint sp = p.viewport.projectToScreen(c, vp, model);
                    if (!sp.behindCamera && pointInPolygon((int)sp.x, (int)sp.y, p.lassoPoints)) f.selected = !subtract;
                }
            }
        } else {
            if (!additive && !subtract) p.scene.clearSelection();
            for (SceneObject obj : p.scene.objects()) {
                com.threedjava.math.Vec3 center = obj.mesh.bounds().center();
                com.threedjava.render.ScreenPoint sp = p.viewport.projectToScreen(center, vp, obj.modelMatrix());
                if (!sp.behindCamera && pointInPolygon((int)sp.x, (int)sp.y, p.lassoPoints)) {
                    obj.selected = !subtract;
                    if (!subtract) p.scene.setActive(obj);
                }
            }
        }
    }

    static void applyCircleSelect(ViewportPanel p, int cx, int cy, boolean additive, boolean subtract) {
        p.viewport.resize(Math.max(1, p.getWidth()), Math.max(1, p.getHeight()));
        com.threedjava.math.Mat4 vp = p.viewport.viewProjection();
        double r2 = (double) p.circleRadius * p.circleRadius;
        if (p.scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            SceneObject obj = p.scene.active();
            if (obj == null) return;
            Mat4 model = obj.modelMatrix();
            com.threedjava.scene.ElementMode em = p.scene.elementMode();
            if (em == com.threedjava.scene.ElementMode.VERTEX) {
                for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) {
                    com.threedjava.render.ScreenPoint sp = p.viewport.projectToScreen(v.position, vp, model);
                    if (sp.behindCamera) continue;
                    double dx = sp.x - cx, dy = sp.y - cy;
                    if (dx*dx + dy*dy <= r2) v.selected = !subtract;
                    else if (!additive && !subtract) { /* leave as is? no, circle paint shouldn't clear others */ }
                }
            } else if (em == com.threedjava.scene.ElementMode.EDGE) {
                for (com.threedjava.mesh.Edge ed : obj.mesh.edges()) {
                    com.threedjava.render.ScreenPoint a = p.viewport.projectToScreen(obj.mesh.vertex(ed.a).position, vp, model);
                    com.threedjava.render.ScreenPoint b = p.viewport.projectToScreen(obj.mesh.vertex(ed.b).position, vp, model);
                    if (a.behindCamera || b.behindCamera) continue;
                    double mx = (a.x+b.x)*0.5, my = (a.y+b.y)*0.5;
                    double dx = mx - cx, dy = my - cy;
                    if (dx*dx + dy*dy <= r2) ed.selected = !subtract;
                }
            } else {
                for (com.threedjava.mesh.Face f : obj.mesh.faces()) {
                    com.threedjava.math.Vec3 c = com.threedjava.math.Vec3.ZERO;
                    for (int vi : f.verts) c = c.add(obj.mesh.vertex(vi).position);
                    c = c.mul(1.0 / f.verts.length);
                    com.threedjava.render.ScreenPoint sp = p.viewport.projectToScreen(c, vp, model);
                    if (sp.behindCamera) continue;
                    double dx = sp.x - cx, dy = sp.y - cy;
                    if (dx*dx + dy*dy <= r2) f.selected = !subtract;
                }
            }
        } else {
            for (SceneObject obj : p.scene.objects()) {
                com.threedjava.math.Vec3 center = obj.mesh.bounds().center();
                com.threedjava.render.ScreenPoint sp = p.viewport.projectToScreen(center, vp, obj.modelMatrix());
                if (sp.behindCamera) continue;
                double dx = sp.x - cx, dy = sp.y - cy;
                if (dx*dx + dy*dy <= r2) { obj.selected = !subtract; if (!subtract) p.scene.setActive(obj); }
            }
        }
    }

    static void boxSelect(ViewportPanel p, int x1, int y1, int x2, int y2, boolean additive, boolean subtract) {
        int minX = Math.min(x1,x2), maxX = Math.max(x1,x2);
        int minY = Math.min(y1,y2), maxY = Math.max(y1,y2);
        p.viewport.resize(Math.max(1, p.getWidth()), Math.max(1, p.getHeight()));
        com.threedjava.math.Mat4 vp = p.viewport.viewProjection();
        if (p.scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            SceneObject obj = p.scene.active();
            if (obj == null) return;
            if (!additive && !subtract) {
                for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) v.selected = false;
                for (com.threedjava.mesh.Edge ed : obj.mesh.edges()) ed.selected = false;
                for (com.threedjava.mesh.Face f : obj.mesh.faces()) f.selected = false;
            }
            com.threedjava.scene.ElementMode em = p.scene.elementMode();
            Mat4 model = obj.modelMatrix();
            if (em == com.threedjava.scene.ElementMode.VERTEX) {
                for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) {
                    com.threedjava.render.ScreenPoint sp = p.viewport.projectToScreen(v.position, vp, model);
                    if (!sp.behindCamera && sp.x >= minX && sp.x <= maxX && sp.y >= minY && sp.y <= maxY) v.selected = !subtract;
                }
            } else if (em == com.threedjava.scene.ElementMode.EDGE) {
                for (com.threedjava.mesh.Edge ed : obj.mesh.edges()) {
                    com.threedjava.render.ScreenPoint a = p.viewport.projectToScreen(obj.mesh.vertex(ed.a).position, vp, model);
                    com.threedjava.render.ScreenPoint b = p.viewport.projectToScreen(obj.mesh.vertex(ed.b).position, vp, model);
                    if (a.behindCamera || b.behindCamera) continue;
                    double mx = (a.x+b.x)*0.5, my = (a.y+b.y)*0.5;
                    if (mx >= minX && mx <= maxX && my >= minY && my <= maxY) ed.selected = !subtract;
                }
            } else {
                for (com.threedjava.mesh.Face f : obj.mesh.faces()) {
                    com.threedjava.math.Vec3 c = com.threedjava.math.Vec3.ZERO;
                    for (int vi : f.verts) c = c.add(obj.mesh.vertex(vi).position);
                    c = c.mul(1.0 / f.verts.length);
                    com.threedjava.render.ScreenPoint sp = p.viewport.projectToScreen(c, vp, model);
                    if (!sp.behindCamera && sp.x >= minX && sp.x <= maxX && sp.y >= minY && sp.y <= maxY) f.selected = !subtract;
                }
            }
        } else {
            if (!additive && !subtract) p.scene.clearSelection();
            for (SceneObject obj : p.scene.objects()) {
                com.threedjava.math.Vec3 center = obj.mesh.bounds().center();
                com.threedjava.render.ScreenPoint sp = p.viewport.projectToScreen(center, vp, obj.modelMatrix());
                if (!sp.behindCamera && sp.x >= minX && sp.x <= maxX && sp.y >= minY && sp.y <= maxY) {
                    obj.selected = !subtract;
                    if (!subtract) p.scene.setActive(obj);
                }
            }
        }
    }

}
