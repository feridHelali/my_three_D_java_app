package com.threedjava.math;

/** Immutable 4D vector; used for homogeneous clip-space coordinates. */
public final class Vec4 {

    public final double x;
    public final double y;
    public final double z;
    public final double w;

    public Vec4(double x, double y, double z, double w) { this.x = x; this.y = y; this.z = z; this.w = w; }

    public Vec4(Vec3 v, double w) { this(v.x, v.y, v.z, w); }

    public Vec3 xyz() { return new Vec3(x, y, z); }

    /** Perspective divide; returns {@code xyz / w}. If {@code w == 0}, returns {@code xyz}. */
    public Vec3 perspectiveDivide() { return w == 0.0 ? xyz() : new Vec3(x / w, y / w, z / w); }

    @Override public String toString() { return "(" + x + ", " + y + ", " + z + ", " + w + ")"; }
}
