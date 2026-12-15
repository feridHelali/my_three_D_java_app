package com.threedjava.app;

import com.threedjava.scene.SceneObject;

import java.awt.Color;
import java.awt.Graphics2D;

/** S39.2a: extracted viewport overlay/HUD drawing (no behavior change). */
final class ViewportOverlay {
    private ViewportOverlay() {}

    static void paint(Graphics2D g2, ViewportPanel p, int w, int h) {
        g2.setColor(new Color(35,35,35,170));
        g2.fillRoundRect(8, 8, 640, 22, 8, 8);
        g2.setColor(new Color(230,230,230));
        String header = "View: " + (p.scene.camera().orthographic ? "Ortho" : "Persp")
                + "  |  Orient: " + p.scene.orientation().label()
                + "  |  Pivot: " + p.scene.pivot()
                + "  |  Snap: " + (p.snapBase ? "ON" : "OFF")
                + (p.circleSelectMode ? "  |  CIRCLE r=" + p.circleRadius : "")
                + (p.lassoSelectMode ? "  |  LASSO" : "");
        g2.drawString(header, 14, 24);
        SceneObject ao = p.scene.active();
        if (ao != null) {
            g2.setColor(new Color(200,200,200,180));
            String mode = p.scene.editMode().name();
            String em = p.scene.editMode()==com.threedjava.scene.EditMode.EDIT ? " " + p.scene.elementMode().name() : "";
            String rm = p.renderer.renderMode.name();
            String snapLabel = p.snapBase ? " SNAP" : "";
            String sel = "";
            if (p.scene.editMode()==com.threedjava.scene.EditMode.EDIT) {
                int sv=0,se=0,sf=0;
                for (com.threedjava.mesh.Vertex v: ao.mesh.vertices()) if (v.selected) sv++;
                for (com.threedjava.mesh.Edge e: ao.mesh.edges()) if (e.selected) se++;
                for (com.threedjava.mesh.Face f: ao.mesh.faces()) if (f.selected) sf++;
                sel = " | Sel V:" + sv + " E:" + se + " F:" + sf;
            }
            int y = (p.transforming != null || p.sliding) ? h - 24 : h - 10;
            String mod = ao.modifiers.isEmpty() ? "" : " | Mods:" + ao.modifiers.size();
            String parent = ao.parent == null ? "" : " | Parent:" + ao.parent.name;
            String hidden = ao.visible ? "" : " | HIDDEN";
            g2.drawString(ao.name + parent + hidden + " | " + rm + " | " + mode + em + snapLabel + " | V:" + ao.mesh.vertexCount() + " E:" + ao.mesh.edgeCount() + " F:" + ao.mesh.faceCount() + sel + mod + " | Objects:" + p.scene.objects().size(), 10, y);
        }
        if (p.sliding) {
            g2.setColor(new Color(120, 220, 255));
            String val = p.numericInput.length() > 0 ? " " + p.numericInput : String.format(" %.3f", p.slideFactor);
            g2.drawString("EDGE/VERTEX SLIDE" + val + "  (LMB/Enter confirm, RMB/Esc cancel, Shift finer)", 10, h - 10);
        } else if (p.transforming != null) {
            g2.setColor(new Color(120, 220, 255));
            String axis = p.transforming.axis() == null ? "" : " [" + (p.transforming.planeConstraint() ? "Plane " : "") + p.transforming.axis() + "]";
            String num = p.numericInput.length() > 0 ? "  Value: " + p.numericInput : "";
            String snap = p.transforming.snap() ? "  SNAP" : "";
            String pe = p.scene.proportionalEdit() ? String.format("  PE radius=%.3f", p.scene.proportionalRadius()) : "";
            g2.drawString(p.transforming.mode() + axis + num + snap + pe + "  (LMB/Enter confirm, RMB/Esc cancel, X/Y/Z axis, Shift+X/Y/Z plane, Shift precision, Ctrl snap)", 10, h - 10);
        }
        p.gizmo.render(g2, w, h, p.scene.camera());
        if (p.boxSelecting) {
            int minX = Math.min(p.boxX1, p.boxX2), maxX = Math.max(p.boxX1, p.boxX2);
            int minY = Math.min(p.boxY1, p.boxY2), maxY = Math.max(p.boxY1, p.boxY2);
            g2.setColor(new Color(100, 160, 255, 50));
            g2.fillRect(minX, minY, maxX - minX, maxY - minY);
            g2.setColor(new Color(100, 160, 255, 200));
            g2.drawRect(minX, minY, maxX - minX, maxY - minY);
        }
        if (p.circleSelectMode) {
            g2.setColor(new Color(255, 200, 80, 200));
            g2.drawOval(p.circleX - p.circleRadius, p.circleY - p.circleRadius, p.circleRadius * 2, p.circleRadius * 2);
            g2.drawString("CIRCLE SELECT r=" + p.circleRadius + " (LMB paint, Shift add, Ctrl subtract, Wheel size, Esc exit)", 10, h - 26);
        }
        if (p.lassoActive && p.lassoPoints.size() > 1) {
            g2.setColor(new Color(120, 255, 160, 200));
            int n = p.lassoPoints.size();
            int[] xs = new int[n], ys = new int[n];
            for (int i = 0; i < n; i++) { xs[i] = p.lassoPoints.get(i).x; ys[i] = p.lassoPoints.get(i).y; }
            g2.drawPolyline(xs, ys, n);
            g2.drawString("LASSO SELECT (Shift add, Ctrl subtract, Esc cancel)", 10, h - 26);
        } else if (p.lassoSelectMode) {
            g2.setColor(new Color(120, 255, 160, 200));
            g2.drawString("LASSO MODE (drag to select, Esc exit)", 10, h - 26);
        }
        if (p.knifeMode || p.knifeDragging) {
            g2.setColor(new Color(255, 220, 80));
            String ax = p.knifeAxis == null ? "" : " axis=" + p.knifeAxis;
            g2.drawString("KNIFE (K): drag to cut, X/Y/Z axis" + ax + ", ESC cancel", 10, 20);
        }
        if (p.knifeDragging) {
            g2.setColor(new Color(255, 80, 80));
            g2.drawLine(p.knifeX0, p.knifeY0, p.knifeX1, p.knifeY1);
            g2.fillOval(p.knifeX0-3, p.knifeY0-3, 6, 6);
            g2.fillOval(p.knifeX1-3, p.knifeY1-3, 6, 6);
        }
        if (p.transforming != null) {
            g2.setColor(new Color(255, 255, 120));
            String ax = p.transforming.axis() == null ? "" : " axis=" + p.transforming.axis();
            String val = p.numericInput.length() > 0 ? " value=" + p.numericInput : "";
            g2.drawString(p.transforming.mode() + ax + val + "  (LMB/Enter confirm, RMB/Esc cancel)", 10, h - 10);
        }
    }
}
