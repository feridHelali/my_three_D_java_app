package com.threedjava.edit;

import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

/** Remove an object; undo re-adds it. */
public final class RemoveObjectCommand implements Command {

    private final Scene scene;
    private final SceneObject obj;

    public RemoveObjectCommand(Scene scene, SceneObject obj) {
        this.scene = scene;
        this.obj = obj;
    }

    @Override public void execute() { scene.remove(obj); }
    @Override public void undo() { scene.add(obj); }
    @Override public String name() { return "Delete " + obj.name; }
}
