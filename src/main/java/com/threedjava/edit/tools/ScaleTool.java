package com.threedjava.edit.tools;

import com.threedjava.edit.CommandStack;
import com.threedjava.edit.Tool;
import com.threedjava.edit.TransformCommand;
import com.threedjava.math.Vec3;
import com.threedjava.scene.SceneObject;
import com.threedjava.scene.Transform;

/** Scale (S) tool. Object mode; optional snap; pivot=object origin; emits {@link TransformCommand}. */
public final class ScaleTool implements Tool {

    private boolean snap = false;
    private double snapIncrement = 0.1;

    @Override public String id() { return "scale"; }
    @Override public String name() { return "Scale"; }

    public boolean snap() { return snap; }
    public void setSnap(boolean snap) { this.snap = snap; }
    public double snapIncrement() { return snapIncrement; }
    public void setSnapIncrement(double v) { this.snapIncrement = v; }

    /** Scale by factor {@code s} per axis (1 = unchanged). */
    public void scale(SceneObject obj, Vec3 s, CommandStack stack) {
        if (obj == null || stack == null) return;
        Transform before = obj.transform.copy();
        Vec3 newScale = before.scale.mul(s);
        if (snap && snapIncrement > 0) newScale = snapVec(newScale, snapIncrement);
        Transform after = before.copy();
        after.scale = newScale;
        stack.execute(new TransformCommand(obj, before, after, "Scale " + obj.name));
    }

    /** Uniform scale. */
    public void scaleUniform(SceneObject obj, double factor, CommandStack stack) {
        scale(obj, new Vec3(factor, factor, factor), stack);
    }

    private static Vec3 snapVec(Vec3 v, double inc) {
        return new Vec3(Math.round(v.x / inc) * inc, Math.round(v.y / inc) * inc, Math.round(v.z / inc) * inc);
    }
}
