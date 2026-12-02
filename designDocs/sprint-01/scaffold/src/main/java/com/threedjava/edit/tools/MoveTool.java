package com.threedjava.edit.tools;

import com.threedjava.edit.CommandStack;
import com.threedjava.edit.Tool;
import com.threedjava.edit.TransformCommand;
import com.threedjava.math.Vec3;
import com.threedjava.scene.SceneObject;
import com.threedjava.scene.Transform;

/** Move (G) tool. Object mode; optional snap; emits {@link TransformCommand}. */
public final class MoveTool implements Tool {

    private boolean snap = false;
    private double snapIncrement = 1.0;

    @Override public String id() { return "move"; }
    @Override public String name() { return "Move"; }

    public boolean snap() { return snap; }
    public void setSnap(boolean snap) { this.snap = snap; }
    public double snapIncrement() { return snapIncrement; }
    public void setSnapIncrement(double v) { this.snapIncrement = v; }

    public void move(SceneObject obj, Vec3 delta, CommandStack stack) {
        if (obj == null || stack == null) return;
        Transform before = obj.transform.copy();
        Vec3 newPos = before.position.add(delta);
        if (snap && snapIncrement > 0) newPos = snapVec(newPos, snapIncrement);
        Transform after = before.copy();
        after.position = newPos;
        stack.execute(new TransformCommand(obj, before, after, "Move " + obj.name));
    }

    private static Vec3 snapVec(Vec3 v, double inc) {
        return new Vec3(Math.round(v.x / inc) * inc, Math.round(v.y / inc) * inc, Math.round(v.z / inc) * inc);
    }
}
