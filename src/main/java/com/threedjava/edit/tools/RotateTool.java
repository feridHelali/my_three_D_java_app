package com.threedjava.edit.tools;

import com.threedjava.edit.CommandStack;
import com.threedjava.edit.RotationController;
import com.threedjava.edit.Tool;
import com.threedjava.math.Vec3;
import com.threedjava.mesh.Axis;
import com.threedjava.scene.SceneObject;

/**
 * Rotate (R) tool. Uses {@link RotationController}; object mode; snapping; axis constraints.
 * Contextual mouse-button resolution lives in
 * {@link com.threedjava.input.ContextualMouseButton}. Scaffold-grade; full gizmo interaction S2.
 */
public final class RotateTool implements Tool {

    private final RotationController controller = new RotationController();
    private boolean snap = false;
    private Axis constraintAxis = null; // null = free

    @Override public String id() { return "rotate"; }
    @Override public String name() { return "Rotate"; }

    public RotationController controller() { return controller; }

    public boolean snap() { return snap; }
    public void setSnap(boolean snap) { this.snap = snap; }

    public Axis constraintAxis() { return constraintAxis; }
    public void setConstraintAxis(Axis axis) { this.constraintAxis = axis; }
    public void clearConstraint() { this.constraintAxis = null; }

    /** Apply a free euler delta to {@code obj}. */
    public void rotate(SceneObject obj, Vec3 deltaEulerRad, CommandStack stack) {
        if (constraintAxis != null) {
            double angle = component(deltaEulerRad, constraintAxis);
            controller.rotateObjectAroundAxis(obj, constraintAxis, angle, snap, stack);
        } else {
            controller.rotateObject(obj, deltaEulerRad, snap, stack);
        }
    }

    /** Apply rotation around a principal axis. */
    public void rotateAround(SceneObject obj, Axis axis, double angleRad, CommandStack stack) {
        controller.rotateObjectAroundAxis(obj, axis, angleRad, snap, stack);
    }

    private static double component(Vec3 v, Axis axis) {
        return switch (axis) { case X -> v.x; case Y -> v.y; case Z -> v.z; };
    }
}
