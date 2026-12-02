package com.threedjava.math;

/** A ray: origin + direction (direction need not be unit, but {@link #normalized()} helps). */
public final class Ray {

    public final Vec3 origin;
    public final Vec3 direction;

    public Ray(Vec3 origin, Vec3 direction) { this.origin = origin; this.direction = direction; }

    public Vec3 at(double t) { return origin.add(direction.mul(t)); }

    public Ray normalized() { return new Ray(origin, direction.normalized()); }

    @Override public String toString() { return "Ray[origin=" + origin + ", dir=" + direction + "]"; }
}
