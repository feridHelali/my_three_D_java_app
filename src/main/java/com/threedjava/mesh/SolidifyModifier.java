package com.threedjava.mesh;

public final class SolidifyModifier implements Modifier {
    public double thickness = 0.1;
    public boolean enabled = true;
    public SolidifyModifier() {}
    public SolidifyModifier(double thickness) { this.thickness = thickness; }
    @Override public String name() { return "Solidify(" + thickness + ")"; }
    @Override public boolean enabled() { return enabled; }
    @Override public void apply(Mesh mesh) { MeshOps.solidify(mesh, thickness); }
}
