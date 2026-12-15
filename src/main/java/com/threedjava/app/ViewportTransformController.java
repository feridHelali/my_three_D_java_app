package com.threedjava.app;

import com.threedjava.math.Vec3;
import com.threedjava.scene.Camera;
import com.threedjava.scene.Scene;

import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;

/** S39.2b: extracted transform-drag policy/state application (no behavior change). */
final class ViewportTransformController {
    private ViewportTransformController() {}

    static final class DragState {
        int dx;
        int dy;
        double worldPerPixel = 0.01;
        Vec3 right = Vec3.UNIT_X;
        Vec3 up = Vec3.UNIT_Y;
    }

    static void applyDrag(Scene scene, com.threedjava.edit.TransformSession transforming,
                          boolean snapBase, int dx, int dy, MouseEvent e, DragState state) {
        Camera cam = scene.camera();
        Vec3 fwd = cam.target.sub(cam.eye()).normalized();
        Vec3 right = fwd.cross(cam.up).normalized();
        Vec3 upv = right.cross(fwd).normalized();
        double worldPerPixel = Math.max(0.0001, cam.distance) * 0.002;
        boolean shift = (e.getModifiersEx() & InputEvent.SHIFT_DOWN_MASK) != 0;
        boolean ctrl = (e.getModifiersEx() & InputEvent.CTRL_DOWN_MASK) != 0;
        boolean effectiveSnap = snapBase != ctrl; // S38.1: Ctrl toggles snap during transform
        double precision = shift ? 0.1 : 1.0;       // S38.1: Shift = precision
        transforming.setSnap(effectiveSnap);
        state.dx = dx; state.dy = dy; state.worldPerPixel = worldPerPixel; state.right = right; state.up = upv;
        transforming.drag(dx * precision, dy * precision, worldPerPixel, right, upv);
    }
}
