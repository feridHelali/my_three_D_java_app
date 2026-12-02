package com.threedjava.edit;

import com.threedjava.mesh.PrimitiveType;
import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

/** Add a primitive object to a scene; undo removes it. */
public final class AddPrimitiveCommand implements Command {

    private final Scene scene;
    private final PrimitiveType type;
    private final String name;
    private SceneObject created;

    public AddPrimitiveCommand(Scene scene, PrimitiveType type, String name) {
        this.scene = scene;
        this.type = type;
        this.name = name;
    }

    @Override public void execute() {
        created = scene.addPrimitive(type, name);
        scene.clearSelection();
        created.selected = true;
        scene.setActive(created);
    }

    @Override public void undo() {
        if (created != null) scene.remove(created);
    }

    @Override public String name() { return "Add " + type.label(); }

    public SceneObject created() { return created; }
}
