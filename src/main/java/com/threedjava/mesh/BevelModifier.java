package com.threedjava.mesh;

public final class BevelModifier implements Modifier {
    public double amount = 0.1;
    public double height = 0.0;
    public boolean enabled = true;
    public BevelModifier() {}
    public BevelModifier(double amount, double height) { this.amount = amount; this.height = height; }
    @Override public String name() { return "Bevel(" + amount + ")"; }
    @Override public boolean enabled() { return enabled; }
    @Override public void apply(Mesh mesh) {
        for (com.threedjava.mesh.Face f : mesh.faces()) f.selected = true;
        MeshOps.bevelSelectedFaces(mesh, amount, height);
    }
}
