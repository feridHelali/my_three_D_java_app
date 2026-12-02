package com.threedjava.math;

/** Immutable 3D vector. Right-handed, **Z-up** world space. */
public final class Vec3 {

    public static final Vec3 ZERO = new Vec3(0.0, 0.0, 0.0);
    public static final Vec3 ONE = new Vec3(1.0, 1.0, 1.0);
    public static final Vec3 UNIT_X = new Vec3(1.0, 0.0, 0.0);
    public static final Vec3 UNIT_Y = new Vec3(0.0, 1.0, 0.0);
    public static final Vec3 UNIT_Z = new Vec3(0.0, 0.0, 1.0); // up axis

    public final double x;
    public final double y;
    public final double z;

    public Vec3(double x, double y, double z) { this.x = x; this.y = y; this.z = z; }

    public static Vec3 of(double x, double y, double z) { return new Vec3(x, y, z); }

    public Vec3 add(Vec3 o) { return new Vec3(x + o.x, y + o.y, z + o.z); }
    public Vec3 add(double s) { return new Vec3(x + s, y + s, z + s); }
    public Vec3 sub(Vec3 o) { return new Vec3(x - o.x, y - o.y, z - o.z); }
    public Vec3 sub(double s) { return new Vec3(x - s, y - s, z - s); }
    public Vec3 mul(double s) { return new Vec3(x * s, y * s, z * s); }
    public Vec3 mul(Vec3 o) { return new Vec3(x * o.x, y * o.y, z * o.z); }
    public Vec3 div(double s) { return new Vec3(x / s, y / s, z / s); }
    public Vec3 neg() { return new Vec3(-x, -y, -z); }

    public double dot(Vec3 o) { return x * o.x + y * o.y + z * o.z; }

    public Vec3 cross(Vec3 o) {
        return new Vec3(
                y * o.z - z * o.y,
                z * o.x - x * o.z,
                x * o.y - y * o.x);
    }

    public double lengthSquared() { return x * x + y * y + z * z; }
    public double length() { return Math.sqrt(lengthSquared()); }
    public double distance(Vec3 o) { return sub(o).length(); }
    public double distanceSquared(Vec3 o) { return sub(o).lengthSquared(); }

    public Vec3 normalized() {
        double len = length();
        return len == 0.0 ? this : div(len);
    }

    public Vec3 lerp(Vec3 o, double t) {
        return new Vec3(x + (o.x - x) * t, y + (o.y - y) * t, z + (o.z - z) * t);
    }

    public Vec3 min(Vec3 o) { return new Vec3(Math.min(x, o.x), Math.min(y, o.y), Math.min(z, o.z)); }
    public Vec3 max(Vec3 o) { return new Vec3(Math.max(x, o.x), Math.max(y, o.y), Math.max(z, o.z)); }

    public Vec3 clamp(double min, double max) {
        return new Vec3(MathUtil.clamp(x, min, max), MathUtil.clamp(y, min, max), MathUtil.clamp(z, min, max));
    }

    /** Rodrigues' rotation around {@code axis} (need not be unit) by {@code angleRad}. */
    public Vec3 rotate(Vec3 axis, double angleRad) {
        Vec3 k = axis.normalized();
        double c = Math.cos(angleRad);
        double s = Math.sin(angleRad);
        return this.mul(c)
                .add(k.cross(this).mul(s))
                .add(k.mul(k.dot(this) * (1.0 - c)));
    }

    public Vec3 transform(Mat4 m) { return m.transformPoint(this); }

    public boolean isFinite() {
        return MathUtil.isFinite(x) && MathUtil.isFinite(y) && MathUtil.isFinite(z);
    }

    /** Component-wise approximate equality within {@code eps}. */
    public boolean approx(Vec3 o, double eps) {
        return Math.abs(x - o.x) <= eps && Math.abs(y - o.y) <= eps && Math.abs(z - o.z) <= eps;
    }

    public double[] toArray() { return new double[]{x, y, z}; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Vec3 v)) return false;
        return Double.compare(x, v.x) == 0 && Double.compare(y, v.y) == 0 && Double.compare(z, v.z) == 0;
    }

    @Override public int hashCode() {
        int h = Double.hashCode(x);
        h = 31 * h + Double.hashCode(y);
        h = 31 * h + Double.hashCode(z);
        return h;
    }

    @Override public String toString() { return "(" + x + ", " + y + ", " + z + ")"; }
}
