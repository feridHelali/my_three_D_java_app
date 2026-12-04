package com.threedjava.edit;

import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

/** Duplicate a scene object; undo removes the copy. */
public final class DuplicateObjectCommand implements Command {

    private final Scene scene;
    private final SceneObject source;
    private SceneObject created;

    public DuplicateObjectCommand(Scene scene, SceneObject source) {
        this.scene = scene;
        this.source = source;
    }

    @Override public void execute() {
        created = scene.duplicate(source);
        if (created != null) {
            scene.clearSelection();
            created.selected = true;
            scene.setActive(created);
        }
    }

    @Override public void undo() {
        if (created != null) scene.remove(created);
    }

    @Override public String name() { return "Duplicate " + (source == null ? "Object" : source.name); }

    public SceneObject created() { return created; }
}
