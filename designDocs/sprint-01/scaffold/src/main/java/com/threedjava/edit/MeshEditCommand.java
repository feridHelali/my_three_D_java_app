package com.threedjava.edit;

import com.threedjava.mesh.Mesh;
import com.threedjava.scene.SceneObject;

import java.util.function.Consumer;

/**
 * Mesh edit via snapshot. Captures {@code before}; runs {@code edit}; captures {@code after}.
 * Undo restores {@code before}; redo re-applies deterministic edit (re-capturing). 
 */
public final class MeshEditCommand implements Command {

    private final SceneObject obj;
    private final String name;
    private final Consumer<Mesh> edit;
    private Mesh before;
    private Mesh after;

    public MeshEditCommand(SceneObject obj, String name, Consumer<Mesh> edit) {
        this.obj = obj;
        this.name = name;
        this.edit = edit;
    }

    @Override public void execute() {
        before = obj.mesh.copy();
        edit.accept(obj.mesh);
        obj.mesh.rebuild();
        after = obj.mesh.copy();
    }

    @Override public void undo() {
        obj.mesh = before.copy();
    }

    // CommandStack redo re-invokes execute(): deterministic edit on restored 'before' -> same result.
    @Override public String name() { return name; }

    public Mesh before() { return before; }
    public Mesh after() { return after; }
}
