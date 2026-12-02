package com.threedjava.math;

/** Immutable 2D vector (screen-space coordinates, UVs, etc.). */
public final class Vec2 {

    public static final Vec2 ZERO = new Vec2(0.0, 0.0);

    public final double x;
    public final double y;

    public Vec2(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public Vec2 add(Vec2 o) { return new Vec2(x + o.x, y + o.y); }
    public Vec2 sub(Vec2 o) { return new Vec2(x - o.x, y - o.y); }
    public Vec2 mul(double s) { return new Vec2(x * s, y * s); }
    public Vec2 div(double s) { return new Vec2(x / s, y / s); }
    public Vec2 neg() { return new Vec2(-x, -y); }

    public double dot(Vec2 o) { return x * o.x + y * o.y; }
    public double length() { return Math.hypot(x, y); }
    public double distance(Vec2 o) { return sub(o).length(); }
    public Vec2 normalized() { double l = length(); return l == 0.0 ? this : div(l); }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Vec2 v)) return false;
        return Double.compare(x, v.x) == 0 && Double.compare(y, v.y) == 0;
    }

    @Override public int hashCode() { return 31 * Double.hashCode(x) + Double.hashCode(y); }
    @Override public String toString() { return "(" + x + ", " + y + ")"; }
}
