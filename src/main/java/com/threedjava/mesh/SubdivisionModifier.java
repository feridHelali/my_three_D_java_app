package com.threedjava.mesh;

public final class SubdivisionModifier implements Modifier {
    public int levels = 1;
    public boolean catmullClark = false;
    public boolean enabled = true;
    public SubdivisionModifier() {}
    public SubdivisionModifier(int levels) { this.levels = Math.max(1, levels); }
    @Override public String name() { return (catmullClark ? "Subsurf(" : "Subdiv(") + levels + ")"; }
    @Override public boolean enabled() { return enabled; }
    @Override public void apply(Mesh mesh) {
        for (int i = 0; i < levels; i++) {
            if (catmullClark) MeshOps.catmullClark(mesh);
            else MeshOps.subdivideLinear(mesh);
        }
    }
}
