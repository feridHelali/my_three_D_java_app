package com.threedjava.mesh;

public final class TriangulateModifier implements Modifier {
    public boolean enabled = true;
    @Override public String name() { return "Triangulate"; }
    @Override public boolean enabled() { return enabled; }
    @Override public void apply(Mesh mesh) { MeshOps.triangulate(mesh); }
}
