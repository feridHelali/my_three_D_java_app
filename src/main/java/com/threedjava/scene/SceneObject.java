package com.threedjava.scene;

import com.threedjava.math.Bounds;
import com.threedjava.math.Mat4;
import com.threedjava.mesh.Mesh;
import com.threedjava.mesh.Modifier;

import java.util.ArrayList;
import java.util.List;

/** A scene object: name + mesh + transform + flags. */
public final class SceneObject {

    public final int id;
    public String name;
    public Mesh mesh;
    public final Transform transform = new Transform();
    public boolean visible = true;
    public boolean selected;
    public com.threedjava.rendering.Material material = new com.threedjava.rendering.Material();
    public boolean smoothShading = true;
    public boolean showWire = false; // per-object wire overlay in Solid mode
    public final List<Modifier> modifiers = new ArrayList<>();
    public SceneObject parent;
    public final List<SceneObject> children = new ArrayList<>();

    public SceneObject(int id, String name, Mesh mesh) {
        this.id = id;
        this.name = name;
        this.mesh = mesh;
    }

    /** Local->world matrix (respects parent hierarchy). */
    public Mat4 modelMatrix() {
        Mat4 local = transform.toMatrix();
        return (parent == null) ? local : parent.modelMatrix().multiply(local);
    }

    /** Set parent (maintains children lists). Null clears parent. Does not preserve world position. */
    public void setParent(SceneObject newParent) { setParent(newParent, false); }

    /** Set parent. If keepWorld is true, attempts to preserve world transform by decomposing matrices. */
    public void setParent(SceneObject newParent, boolean keepWorld) {
        if (newParent == this) return;
        // prevent cycles
        SceneObject p = newParent;
        while (p != null) { if (p == this) return; p = p.parent; }
        Mat4 world = keepWorld ? modelMatrix() : null;
        if (this.parent != null) this.parent.children.remove(this);
        this.parent = newParent;
        if (newParent != null && !newParent.children.contains(this)) newParent.children.add(this);
        if (keepWorld && world != null) {
            Mat4 local = (newParent == null) ? world : newParent.modelMatrix().inverse().multiply(world);
            Transform t = Transform.fromMatrix(local);
            if (t != null) this.transform.copyFrom(t);
        }
    }

    /** Mesh after non-destructive modifiers (for rendering). */
    public Mesh evaluatedMesh() {
        if (modifiers.isEmpty()) return mesh;
        Mesh m = mesh.copy();
        for (Modifier mod : modifiers) if (mod != null && mod.enabled()) mod.apply(m);
        m.recomputeNormals();
        return m;
    }

    /** World-space bounds (approximate: transforms the 8 AABB corners). */
    public Bounds worldBounds() {
        Bounds local = evaluatedMesh().bounds();
        if (local.isEmpty()) return Bounds.empty();
        Mat4 m = modelMatrix();
        Bounds world = Bounds.empty();
        com.threedjava.math.Vec3 min = local.min(), max = local.max();
        double[] xs = {min.x, max.x};
        double[] ys = {min.y, max.y};
        double[] zs = {min.z, max.z};
        for (double x : xs) for (double y : ys) for (double z : zs) {
            world.include(m.transformPoint(new com.threedjava.math.Vec3(x, y, z)));
        }
        return world;
    }

    @Override public String toString() {
        String mods = modifiers.isEmpty() ? "" : " [" + modifiers.size() + "M]";
        String empty = (mesh != null && mesh.vertexCount() == 0 && mesh.faceCount() == 0) ? " [Empty]" : "";
        return (visible ? "" : "[H] ") + name + empty + mods + " (#" + id + ")";
    }
}
