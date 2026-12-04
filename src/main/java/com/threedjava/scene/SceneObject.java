package com.threedjava.scene;

import com.threedjava.math.Bounds;
import com.threedjava.math.Mat4;
import com.threedjava.mesh.Mesh;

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

    public SceneObject(int id, String name, Mesh mesh) {
        this.id = id;
        this.name = name;
        this.mesh = mesh;
    }

    /** Local->world matrix. */
    public Mat4 modelMatrix() { return transform.toMatrix(); }

    /** World-space bounds (approximate: transforms the 8 AABB corners). */
    public Bounds worldBounds() {
        Bounds local = mesh.bounds();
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

    @Override public String toString() { return name + " (#" + id + ")"; }
}
