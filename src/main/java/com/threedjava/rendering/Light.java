package com.threedjava.rendering;

import com.threedjava.math.Vec3;

/** A light. Sprint 11. No shadows requirement; shadows separate. */
public final class Light {

    public enum Type { AMBIENT, DIRECTIONAL, POINT, SPOT }

    public Type type = Type.POINT;
    public Vec3 color = Vec3.ONE;       // rgb 0..1
    public double intensity = 1.0;
    public Vec3 position = Vec3.ZERO;   // point/spot
    public Vec3 direction = new Vec3(0, 0, -1); // directional/spot
    public double range = 100.0;        // point/spot
    public double spotAngleRad = Math.toRadians(45); // spot
    public boolean castShadows = false;

    public Light(Type type) { this.type = type; }

    public static Light ambient(Vec3 color, double intensity) { Light l = new Light(Type.AMBIENT); l.color = color; l.intensity = intensity; return l; }
    public static Light directional(Vec3 dir, Vec3 color, double intensity) { Light l = new Light(Type.DIRECTIONAL); l.direction = dir.normalized(); l.color = color; l.intensity = intensity; return l; }
    public static Light point(Vec3 pos, Vec3 color, double intensity) { Light l = new Light(Type.POINT); l.position = pos; l.color = color; l.intensity = intensity; return l; }
}
