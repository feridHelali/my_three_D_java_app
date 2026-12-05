package com.threedjava.mesh;

import com.threedjava.math.Vec3;

public final class ArrayModifier implements Modifier {
    public int count = 3;
    public Vec3 offset = new Vec3(2, 0, 0);
    public boolean enabled = true;
    public ArrayModifier() {}
    public ArrayModifier(int count, Vec3 offset) { this.count = Math.max(1, count); this.offset = offset; }
    @Override public String name() { return "Array(" + count + ")"; }
    @Override public boolean enabled() { return enabled; }
    @Override public void apply(Mesh mesh) { MeshOps.array(mesh, count, offset); }
}
