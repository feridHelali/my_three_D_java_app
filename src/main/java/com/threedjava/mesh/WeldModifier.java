package com.threedjava.mesh;

public final class WeldModifier implements Modifier {
    public double epsilon = 0.0001;
    public boolean enabled = true;
    public WeldModifier() {}
    public WeldModifier(double epsilon) { this.epsilon = epsilon; }
    @Override public String name() { return "Weld(" + epsilon + ")"; }
    @Override public boolean enabled() { return enabled; }
    @Override public void apply(Mesh mesh) { MeshOps.weldByDistance(mesh, epsilon); }
}
