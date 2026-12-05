package com.threedjava.mesh;

public final class DisplaceModifier implements Modifier {
    public double strength = 0.2;
    public double frequency = 2.0;
    public boolean enabled = true;
    public DisplaceModifier() {}
    public DisplaceModifier(double strength, double frequency) { this.strength = strength; this.frequency = frequency; }
    @Override public String name() { return "Displace(" + strength + ")"; }
    @Override public boolean enabled() { return enabled; }
    @Override public void apply(Mesh mesh) {
        mesh.rebuild();
        for (Vertex v : mesh.vertices()) {
            double wave = Math.sin(v.position.x * frequency) * Math.cos(v.position.y * frequency) * Math.sin(v.position.z * frequency);
            v.position = v.position.add(v.normal.mul(strength * wave));
        }
        mesh.rebuild();
    }
}
