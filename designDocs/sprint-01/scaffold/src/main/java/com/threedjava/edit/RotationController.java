package com.threedjava.edit;

import com.threedjava.math.Vec3;
import com.threedjava.mesh.Axis;
import com.threedjava.scene.SceneObject;
import com.threedjava.scene.Transform;

/**
 * Rotation control core. Pure Java (no AWT/Swing). Angle snapping + principal-axis + pivot; emits
 * undoable {@link TransformCommand}s. **No shading/shadows.**
 */
public final class RotationController {

    /** Default snap increment in degrees. */
    public double snapIncrementDeg = 15.0;

    // ---------------------------------------------------------------- snapping

    /** Snap an angle (radians) to {@code incrementDeg} grid if {@code snap}. */
    public double snapAngleRad(double angleRad, double incrementDeg, boolean snap) {
        if (!snap || incrementDeg <= 0.0) return angleRad;
        double inc = Math.toRadians(incrementDeg);
        return Math.round(angleRad / inc) * inc;
    }

    /** Snap each euler component to {@code incrementDeg}. */
    public Vec3 snapEuler(Vec3 euler, double incrementDeg, boolean snap) {
        if (!snap || incrementDeg <= 0.0) return euler;
        double inc = Math.toRadians(incrementDeg);
        return new Vec3(
                Math.round(euler.x / inc) * inc,
                Math.round(euler.y / inc) * inc,
                Math.round(euler.z / inc) * inc);
    }

    // ---------------------------------------------------------------- transform math

    /** Euler delta for rotating {@code angleRad} around a principal {@code axis}. */
    public Vec3 eulerDeltaForAxis(Axis axis, double angleRad) {
        return switch (axis) {
            case X -> new Vec3(angleRad, 0, 0);
            case Y -> new Vec3(0, angleRad, 0);
            case Z -> new Vec3(0, 0, angleRad);
        };
    }

    /** Unit vector for a principal axis. */
    public Vec3 axisVector(Axis axis) {
        return switch (axis) {
            case X -> Vec3.UNIT_X;
            case Y -> Vec3.UNIT_Y;
            case Z -> Vec3.UNIT_Z;
        };
    }

    /** Return a copy of {@code before} with {@code deltaEulerRad} added to rotation. */
    public Transform rotatedTransform(Transform before, Vec3 deltaEulerRad) {
        Transform t = before.copy();
        t.rotation = t.rotation.add(deltaEulerRad);
        return t;
    }

    // ---------------------------------------------------------------- apply

    /**
     * Rotate {@code obj} by {@code deltaEulerRad}; optional snap to resulting euler; undoable.
     */
    public void rotateObject(SceneObject obj, Vec3 deltaEulerRad, boolean snap, CommandStack stack) {
        if (obj == null || stack == null) return;
        Transform before = obj.transform.copy();
        Vec3 newRotation = before.rotation.add(deltaEulerRad);
        newRotation = snapEuler(newRotation, snapIncrementDeg, snap);
        Transform after = before.copy();
        after.rotation = newRotation;
        stack.execute(new TransformCommand(obj, before, after, "Rotate " + obj.name));
    }

    /** Rotate {@code obj} around a principal {@code axis} by {@code angleRad}. */
    public void rotateObjectAroundAxis(SceneObject obj, Axis axis, double angleRad, boolean snap, CommandStack stack) {
        rotateObject(obj, eulerDeltaForAxis(axis, snapAngleRad(angleRad, snapIncrementDeg, snap)), false, stack);
    }
}
