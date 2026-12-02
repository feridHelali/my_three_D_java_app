package com.threedjava.math;

/** Axis-aligned bounding box (AABB). */
public final class Bounds {

    private Vec3 min = new Vec3(Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY);
    private Vec3 max = new Vec3(Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY);

    public Bounds() { }

    public Bounds(Vec3 min, Vec3 max) { this.min = min; this.max = max; }

    public static Bounds empty() { return new Bounds(); }

    public void include(Vec3 p) {
        min = min.min(p);
        max = max.max(p);
    }

    public void include(Bounds b) {
        if (b == null || b.isEmpty()) return;
        include(b.min);
        include(b.max);
    }

    public boolean isEmpty() { return min.x > max.x || min.y > max.y || min.z > max.z; }

    public Vec3 min() { return min; }
    public Vec3 max() { return max; }

    public Vec3 center() { return isEmpty() ? Vec3.ZERO : min.add(max).mul(0.5); }

    public Vec3 size() { return isEmpty() ? Vec3.ZERO : max.sub(min); }

    /** Radius of a sphere enclosing the box from its center. */
    public double radius() { return isEmpty() ? 0.0 : size().length() * 0.5; }

    public boolean contains(Vec3 p) {
        return !isEmpty()
                && p.x >= min.x && p.x <= max.x
                && p.y >= min.y && p.y <= max.y
                && p.z >= min.z && p.z <= max.z;
    }

    /** Return a copy expanded by {@code margin} on every side. */
    public Bounds expanded(double margin) {
        if (isEmpty()) return new Bounds();
        return new Bounds(min.sub(margin), max.add(margin));
    }

    @Override public String toString() { return "Bounds[min=" + min + ", max=" + max + "]"; }
}
