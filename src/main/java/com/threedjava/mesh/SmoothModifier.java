package com.threedjava.mesh;

public final class SmoothModifier implements Modifier {
    public int iterations = 1;
    public double factor = 0.5;
    public boolean enabled = true;
    public SmoothModifier() {}
    public SmoothModifier(int iterations, double factor) { this.iterations = Math.max(1, iterations); this.factor = factor; }
    @Override public String name() { return "Smooth(" + iterations + "," + factor + ")"; }
    @Override public boolean enabled() { return enabled; }
    @Override public void apply(Mesh mesh) { MeshOps.smoothVertices(mesh, iterations, factor); }
}
