package com.threedjava.edit;

import com.threedjava.math.Vec3;
import com.threedjava.mesh.Axis;
import com.threedjava.scene.SceneObject;
import com.threedjava.scene.Transform;

/**
 * Interactive transform session for **Grab (G) / Rotate (R) / Scale (S)**. Mutates the object
 * live; produces a **single** undoable {@link TransformCommand} on {@link #commit}; {@link #cancel}
 * restores. Pure Java (no AWT). No shading/shadows.
 */
public final class TransformSession {

    public enum Mode { GRAB, ROTATE, SCALE }

    private final SceneObject object;
    private final Transform before;
    private final Mode mode;
    private Axis axis = null;          // constraint: null = free/view; X/Y/Z world
    private boolean snap = false;
    private final double snapIncrementDeg;
    private final double snapGrid;
    private final RotationController rotation = new RotationController();

    public TransformSession(SceneObject object, Mode mode, Axis axis, boolean snap) {
        this.object = object;
        this.before = object.transform.copy();
        this.mode = mode;
        this.axis = axis;
        this.snap = snap;
        this.snapIncrementDeg = rotation.snapIncrementDeg;
        this.snapGrid = 1.0;
    }

    // ---------------------------------------------------------------- state

    public SceneObject object() { return object; }
    public Mode mode() { return mode; }
    public Transform before() { return before; }
    public Axis axis() { return axis; }
    public boolean snap() { return snap; }
    public void setAxis(Axis axis) { this.axis = axis; }
    public void clearAxis() { this.axis = null; }
    public void setSnap(boolean snap) { this.snap = snap; }
    public void toggleSnap() { this.snap = !this.snap; }

    // ---------------------------------------------------------------- drag

    /**
     * @param dx screen drag x (pixels, +right)
     * @param dy screen drag y (pixels, +down)
     * @param worldPerPixel world units per screen pixel
     * @param right camera right (world)
     * @param up camera up (world)
     */
    public void drag(double dx, double dy, double worldPerPixel, Vec3 right, Vec3 up) {
        switch (mode) {
            case GRAB -> grab(dx, dy, worldPerPixel, right, up);
            case ROTATE -> rotate(dx, dy);
            case SCALE -> scale(dx, dy);
        }
    }

    private void grab(double dx, double dy, double worldPerPixel, Vec3 right, Vec3 up) {
        // move object WITH the mouse: +screen-x -> +right; +screen-y(down) -> -up
        Vec3 move = right.mul(dx * worldPerPixel).add(up.mul(-dy * worldPerPixel));
        move = constrainVector(move);
        Vec3 newPos = before.position.add(move);
        if (snap && snapGrid > 0) newPos = snapVec(newPos, snapGrid);
        object.transform.position = newPos;
    }

    private void rotate(double dx, double dy) {
        double angle = (dx + dy) * 0.01;
        // apply around principal axis if constrained, else view-ish (apply to all euler? use Z for free scaffold)
        if (axis != null) {
            Vec3 delta = rotation.eulerDeltaForAxis(axis, angle);
            object.transform.rotation = before.rotation.add(delta);
        } else {
            object.transform.rotation = before.rotation.add(new Vec3(angle * 0.3, angle * 0.3, angle));
        }
        if (snap) object.transform.rotation = rotation.snapEuler(object.transform.rotation, snapIncrementDeg, true);
    }

    private void scale(double dx, double dy) {
        double factor = Math.max(0.01, 1.0 + (dx - dy) * 0.005);
        Vec3 newScale;
        if (axis != null) {
            newScale = before.scale;
            double s = Math.max(0.01, switch (axis) {
                case X -> before.scale.x; case Y -> before.scale.y; case Z -> before.scale.z;
            } * factor);
            newScale = switch (axis) {
                case X -> new Vec3(s, before.scale.y, before.scale.z);
                case Y -> new Vec3(before.scale.x, s, before.scale.z);
                case Z -> new Vec3(before.scale.x, before.scale.y, s);
            };
        } else {
            newScale = before.scale.mul(factor);
        }
        object.transform.scale = newScale;
    }

    private Vec3 constrainVector(Vec3 v) {
        if (axis == null) return v;
        Vec3 a = switch (axis) { case X -> Vec3.UNIT_X; case Y -> Vec3.UNIT_Y; case Z -> Vec3.UNIT_Z; };
        return a.mul(v.dot(a));
    }

    private static Vec3 snapVec(Vec3 v, double inc) {
        return new Vec3(Math.round(v.x / inc) * inc, Math.round(v.y / inc) * inc, Math.round(v.z / inc) * inc);
    }

    // ---------------------------------------------------------------- finish

    /** Commit as a single undoable {@link TransformCommand}. */
    public void commit(CommandStack stack) {
        if (stack != null) {
            stack.execute(new TransformCommand(object, before, object.transform.copy(), name()));
        }
    }

    /** Restore original transform. */
    public void cancel() { object.transform.copyFrom(before); }

    public String name() {
        return switch (mode) { case GRAB -> "Grab"; case ROTATE -> "Rotate"; case SCALE -> "Scale"; }
                + " " + object.name;
    }
}
