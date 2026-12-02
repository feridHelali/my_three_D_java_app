package com.threedjava.mesh;

import com.threedjava.math.Vec3;

/** A mesh vertex. {@code id} equals its index in {@link Mesh#vertices()} within a rebuild. */
public final class Vertex {

    public final int id;
    public Vec3 position;
    public Vec3 normal = Vec3.ZERO;
    public boolean selected;

    public Vertex(int id, Vec3 position) {
        this.id = id;
        this.position = position;
    }

    public Vertex copy() {
        Vertex v = new Vertex(id, position);
        v.normal = normal;
        v.selected = selected;
        return v;
    }

    @Override public String toString() { return "Vertex[" + id + " @ " + position + "]"; }
}
