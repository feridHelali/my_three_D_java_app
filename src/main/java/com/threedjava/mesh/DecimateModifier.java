package com.threedjava.mesh;

public final class DecimateModifier implements Modifier {
    public double ratio = 0.5;
    public boolean enabled = true;
    public DecimateModifier() {}
    public DecimateModifier(double ratio) { this.ratio = ratio; }
    @Override public String name() { return "Decimate(" + ratio + ")"; }
    @Override public boolean enabled() { return enabled; }
    @Override public void apply(Mesh mesh) { MeshOps.decimate(mesh, ratio); }
}
