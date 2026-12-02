package com.threedjava.math;

/** Small numeric helpers. */
public final class MathUtil {

    public static final double EPSILON = 1e-9;
    public static final double PI = Math.PI;
    public static final double TWO_PI = Math.PI * 2.0;
    public static final double HALF_PI = Math.PI * 0.5;

    private MathUtil() { }

    public static double clamp(double v, double min, double max) { return Math.max(min, Math.min(max, v)); }
    public static int clamp(int v, int min, int max) { return Math.max(min, Math.min(max, v)); }
    public static double clamp01(double v) { return clamp(v, 0.0, 1.0); }
    public static double lerp(double a, double b, double t) { return a + (b - a) * t; }
    public static boolean isFinite(double v) { return !Double.isNaN(v) && !Double.isInfinite(v); }
    public static double toRadians(double deg) { return Math.toRadians(deg); }
    public static double toDegrees(double rad) { return Math.toDegrees(rad); }
    public static boolean approxEquals(double a, double b) { return approxEquals(a, b, EPSILON); }
    public static boolean approxEquals(double a, double b, double eps) { return Math.abs(a - b) <= eps; }

    /** Floor modulo for positive modulus (wraps indices). */
    public static int wrap(int index, int modulus) { return Math.floorMod(index, modulus); }
}
