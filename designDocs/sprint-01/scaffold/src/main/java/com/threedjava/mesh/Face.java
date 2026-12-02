package com.threedjava.mesh;

import com.threedjava.math.Vec3;

/** An ordered, CCW n-gon face referencing vertex ids. {@code id} equals index within a rebuild. */
public final class Face {

    public int id;
    public int[] verts;   // ordered vertex ids, CCW front
    public Vec3 normal = Vec3.ZERO;
    public Vec3 center = Vec3.ZERO;
    public boolean selected;

    public Face(int id, int[] verts) {
        this.id = id;
        this.verts = verts.clone();
    }

    public int size() { return verts.length; }

    public Face copy() {
        Face f = new Face(id, verts);
        f.normal = normal; f.center = center; f.selected = selected;
        return f;
    }

    @Override public String toString() { return "Face[" + id + " " + java.util.Arrays.toString(verts) + "]"; }
}
