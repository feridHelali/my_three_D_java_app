package com.threedjava.scene;

import com.threedjava.math.Bounds;
import com.threedjava.mesh.PrimitiveFactory;
import com.threedjava.mesh.PrimitiveType;
import com.threedjava.util.IdGenerator;

import java.util.ArrayList;
import java.util.List;

/** A scene: list of {@link SceneObject}s + a {@link Camera}. */
public final class Scene {

    private final List<SceneObject> objects = new ArrayList<>();
    private final Camera camera = new Camera();
    private final IdGenerator ids = new IdGenerator();
    private SceneObject active;
    private EditMode editMode = EditMode.OBJECT;
    private ElementMode elementMode = ElementMode.VERTEX;
    private TransformOrientation orientation = TransformOrientation.GLOBAL;
    private final Cursor3D cursor = new Cursor3D();
    private Pivot pivot = Pivot.OBJECT_ORIGIN;
    private boolean proportionalEdit = false;
    private double proportionalRadius = 1.0;
    private boolean autoKey = false;

    public Camera camera() { return camera; }
    public List<SceneObject> objects() { return objects; }
    public SceneObject active() { return active; }
    public EditMode editMode() { return editMode; }
    public void setEditMode(EditMode mode) { this.editMode = mode; }
    public ElementMode elementMode() { return elementMode; }
    public void setElementMode(ElementMode mode) { this.elementMode = mode; }
    public TransformOrientation orientation() { return orientation; }
    public void setOrientation(TransformOrientation o) { this.orientation = o == null ? TransformOrientation.GLOBAL : o; }

    public SceneObject add(SceneObject obj) {
        objects.add(obj);
        if (active == null) active = obj;
        return obj;
    }

    public SceneObject addPrimitive(PrimitiveType type, String name) {
        SceneObject obj = new SceneObject(ids.next(), name, PrimitiveFactory.create(type));
        obj.mesh.rebuild();
        return add(obj);
    }

    public SceneObject addMesh(String name, com.threedjava.mesh.Mesh mesh) {
        mesh.rebuild();
        String unique = name == null || name.isBlank() ? "Object" : name;
        boolean exists = true;
        while (exists) {
            exists = false;
            for (SceneObject o : objects) { if (o.name != null && o.name.equals(unique)) { exists = true; break; } }
            if (exists) unique = unique + "_1";
        }
        return add(new SceneObject(ids.next(), unique, mesh));
    }

    /** Duplicate an object (mesh + transform) with a new id. */
    public SceneObject duplicate(SceneObject src) {
        if (src == null) return null;
        SceneObject copy = new SceneObject(ids.next(), src.name + "_copy", src.mesh.copy());
        copy.transform.copyFrom(src.transform);
        copy.visible = src.visible;
        copy.smoothShading = src.smoothShading;
        if (src.material != null) { copy.material = new com.threedjava.rendering.Material(src.material.albedo); copy.material.metallic = src.material.metallic; copy.material.roughness = src.material.roughness; }
        return add(copy);
    }

    public void remove(SceneObject obj) {
        if (obj != null) {
            obj.selected = false;
            // detach children first, preserving world transform
            for (SceneObject c : new ArrayList<>(obj.children)) c.setParent(null, true);
            // detach from parent (keep local transform)
            obj.setParent(null);
        }
        objects.remove(obj);
        if (active == obj) {
            active = objects.isEmpty() ? null : objects.get(0);
            if (active != null) active.selected = true;
        }
    }

    public void setActive(SceneObject obj) { this.active = obj; }

    public void clear() {
        for (SceneObject o : objects) { o.parent = null; o.children.clear(); o.selected = false; }
        objects.clear();
        active = null;
    }

    /** World bounds of all visible objects. */
    public Bounds worldBounds() {
        Bounds b = Bounds.empty();
        for (SceneObject o : objects) if (o.visible) b.include(o.worldBounds());
        return b;
    }

    /** Frame the camera on all objects. */
    public void frameAll() { camera.frame(worldBounds()); }

    public List<SceneObject> selectedObjects() {
        List<SceneObject> sel = new ArrayList<>();
        for (SceneObject o : objects) if (o.selected) sel.add(o);
        return sel;
    }

    public Cursor3D cursor() { return cursor; }
    public Pivot pivot() { return pivot; }
    public void setPivot(Pivot pivot) { this.pivot = pivot; }
    public boolean proportionalEdit() { return proportionalEdit; }
    public void setProportionalEdit(boolean v) { this.proportionalEdit = v; }
    public double proportionalRadius() { return proportionalRadius; }
    public void setProportionalRadius(double r) { this.proportionalRadius = Math.max(0.001, r); }
    public boolean autoKey() { return autoKey; }
    public void setAutoKey(boolean v) { this.autoKey = v; }
    public void clearSelection() { for (SceneObject o : objects) o.selected = false; }
    public void selectAll() { for (SceneObject o : objects) o.selected = true; }
    public void invertSelection() { for (SceneObject o : objects) o.selected = !o.selected; }
}
