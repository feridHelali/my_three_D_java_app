package com.threedjava.mesh;

public final class MirrorModifier implements Modifier {
    public Axis axis = Axis.X;
    public boolean mergeSeam = true;
    public boolean enabled = true;
    public MirrorModifier() {}
    public MirrorModifier(Axis axis) { this.axis = axis; }
    @Override public String name() { return "Mirror(" + axis + ")"; }
    @Override public boolean enabled() { return enabled; }
    @Override public void apply(Mesh mesh) { MeshOps.mirror(mesh, axis, mergeSeam); }
}
