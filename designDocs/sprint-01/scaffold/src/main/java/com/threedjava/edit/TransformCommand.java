package com.threedjava.edit;

import com.threedjava.scene.SceneObject;
import com.threedjava.scene.Transform;

/** Apply a before->after transform change; undo restores before. */
public final class TransformCommand implements Command {

    private final SceneObject obj;
    private final Transform before;
    private final Transform after;
    private final String name;

    public TransformCommand(SceneObject obj, Transform before, Transform after) {
        this(obj, before, after, "Transform " + obj.name);
    }

    public TransformCommand(SceneObject obj, Transform before, Transform after, String name) {
        this.obj = obj;
        this.before = before.copy();
        this.after = after.copy();
        this.name = name;
    }

    @Override public void execute() { obj.transform.copyFrom(after); }
    @Override public void undo() { obj.transform.copyFrom(before); }
    @Override public String name() { return name; }
}
