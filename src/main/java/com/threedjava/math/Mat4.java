package com.threedjava.math;

import java.util.Arrays;

/**
 * Immutable 4x4 matrix, **column-major** storage ({@code m[col*4 + row]}).
 * Right-handed; perspective/orthographic produce OpenGL-style clip space (z in [-1,1], camera
 * looks down -Z in view space).
 */
public final class Mat4 {

    /** Column-major 16 elements. */
    public final double[] m;

    public Mat4(double[] columnMajor16) {
        if (columnMajor16.length != 16) throw new IllegalArgumentException("need 16 elements");
        this.m = columnMajor16.clone();
    }

    public static Mat4 identity() {
        double[] a = new double[16];
        a[0] = a[5] = a[10] = a[15] = 1.0;
        return new Mat4(a);
    }

    public static Mat4 translation(Vec3 t) {
        Mat4 r = identity();
        double[] a = r.m.clone();
        a[12] = t.x; a[13] = t.y; a[14] = t.z;
        return new Mat4(a);
    }

    public static Mat4 scaling(Vec3 s) {
        double[] a = new double[16];
        a[0] = s.x; a[5] = s.y; a[10] = s.z; a[15] = 1.0;
        return new Mat4(a);
    }

    /** Rotation around {@code axis} (normalized internally) by {@code angleRad}. */
    public static Mat4 rotation(Vec3 axis, double angleRad) {
        Vec3 k = axis.normalized();
        double kx = k.x, ky = k.y, kz = k.z;
        double c = Math.cos(angleRad);
        double s = Math.sin(angleRad);
        double t = 1.0 - c;

        // Row-major components, then stored column-major.
        double r00 = c + kx * kx * t;
        double r01 = kx * ky * t - kz * s;
        double r02 = kx * kz * t + ky * s;
        double r10 = kx * ky * t + kz * s;
        double r11 = c + ky * ky * t;
        double r12 = ky * kz * t - kx * s;
        double r20 = kx * kz * t - ky * s;
        double r21 = ky * kz * t + kx * s;
        double r22 = c + kz * kz * t;

        double[] a = new double[16];
        a[0] = r00; a[4] = r01; a[8] = r02;
        a[1] = r10; a[5] = r11; a[9] = r12;
        a[2] = r20; a[6] = r21; a[10] = r22;
        a[15] = 1.0;
        return new Mat4(a);
    }

    /** Perspective projection. {@code fovYRad}, aspect=w/h, 0<near<far. */
    public static Mat4 perspective(double fovYRad, double aspect, double near, double far) {
        double f = 1.0 / Math.tan(fovYRad * 0.5);
        double[] a = new double[16];
        a[0] = f / aspect;
        a[5] = f;
        a[10] = (far + near) / (near - far);
        a[11] = -1.0;
        a[14] = (2.0 * far * near) / (near - far);
        return new Mat4(a);
    }

    /** Orthographic projection box. */
    public static Mat4 orthographic(double left, double right, double bottom, double top, double near, double far) {
        double[] a = new double[16];
        a[0] = 2.0 / (right - left);
        a[5] = 2.0 / (top - bottom);
        a[10] = -2.0 / (far - near);
        a[12] = -(right + left) / (right - left);
        a[13] = -(top + bottom) / (top - bottom);
        a[14] = -(far + near) / (far - near);
        a[15] = 1.0;
        return new Mat4(a);
    }

    /** View matrix looking from {@code eye} at {@code target}; {@code up} not parallel to view dir. */
    public static Mat4 lookAt(Vec3 eye, Vec3 target, Vec3 up) {
        Vec3 f = target.sub(eye).normalized();          // forward (into screen)
        Vec3 r = f.cross(up).normalized();              // right
        Vec3 u = r.cross(f);                            // true up

        double[] a = new double[16];
        a[0] = r.x;  a[4] = r.y;  a[8] = r.z;   a[12] = -r.dot(eye);
        a[1] = u.x;  a[5] = u.y;  a[9] = u.z;   a[13] = -u.dot(eye);
        a[2] = -f.x; a[6] = -f.y; a[10] = -f.z; a[14] = f.dot(eye);
        a[15] = 1.0;
        return new Mat4(a);
    }

    /** Matrix product {@code this · other}. */
    public Mat4 multiply(Mat4 other) {
        double[] r = new double[16];
        for (int col = 0; col < 4; col++) {
            for (int row = 0; row < 4; row++) {
                double sum = 0.0;
                for (int k = 0; k < 4; k++) {
                    sum += this.m[k * 4 + row] * other.m[col * 4 + k];
                }
                r[col * 4 + row] = sum;
            }
        }
        return new Mat4(r);
    }

    /** Transform a homogeneous vector. */
    public Vec4 transform(Vec4 v) {
        double rx = m[0] * v.x + m[4] * v.y + m[8] * v.z + m[12] * v.w;
        double ry = m[1] * v.x + m[5] * v.y + m[9] * v.z + m[13] * v.w;
        double rz = m[2] * v.x + m[6] * v.y + m[10] * v.z + m[14] * v.w;
        double rw = m[3] * v.x + m[7] * v.y + m[11] * v.z + m[15] * v.w;
        return new Vec4(rx, ry, rz, rw);
    }

    /** Transform a point (w=1) and apply perspective divide. */
    public Vec3 transformPoint(Vec3 v) {
        return transform(new Vec4(v.x, v.y, v.z, 1.0)).perspectiveDivide();
    }

    /** Transform a direction (w=0); ignores translation. */
    public Vec3 transformVector(Vec3 v) {
        return transform(new Vec4(v.x, v.y, v.z, 0.0)).xyz();
    }

    public Mat4 transpose() {
        double[] a = new double[16];
        for (int col = 0; col < 4; col++)
            for (int row = 0; row < 4; row++)
                a[row * 4 + col] = m[col * 4 + row];
        return new Mat4(a);
    }

    /** General 4x4 inverse. Returns identity if singular. */
    public Mat4 inverse() {
        double[] inv = new double[16];
        double[] a = m;
        inv[0] = a[5]*a[10]*a[15] - a[5]*a[11]*a[14] - a[9]*a[6]*a[15] + a[9]*a[7]*a[14] + a[13]*a[6]*a[11] - a[13]*a[7]*a[10];
        inv[4] = -a[4]*a[10]*a[15] + a[4]*a[11]*a[14] + a[8]*a[6]*a[15] - a[8]*a[7]*a[14] - a[12]*a[6]*a[11] + a[12]*a[7]*a[10];
        inv[8] = a[4]*a[9]*a[15] - a[4]*a[11]*a[13] - a[8]*a[5]*a[15] + a[8]*a[7]*a[13] + a[12]*a[5]*a[11] - a[12]*a[7]*a[9];
        inv[12] = -a[4]*a[9]*a[14] + a[4]*a[10]*a[13] + a[8]*a[5]*a[14] - a[8]*a[6]*a[13] - a[12]*a[5]*a[10] + a[12]*a[6]*a[9];
        inv[1] = -a[1]*a[10]*a[15] + a[1]*a[11]*a[14] + a[9]*a[2]*a[15] - a[9]*a[3]*a[14] - a[13]*a[2]*a[11] + a[13]*a[3]*a[10];
        inv[5] = a[0]*a[10]*a[15] - a[0]*a[11]*a[14] - a[8]*a[2]*a[15] + a[8]*a[3]*a[14] + a[12]*a[2]*a[11] - a[12]*a[3]*a[10];
        inv[9] = -a[0]*a[9]*a[15] + a[0]*a[11]*a[13] + a[8]*a[1]*a[15] - a[8]*a[3]*a[13] - a[12]*a[1]*a[11] + a[12]*a[3]*a[9];
        inv[13] = a[0]*a[9]*a[14] - a[0]*a[10]*a[13] - a[8]*a[1]*a[14] + a[8]*a[2]*a[13] + a[12]*a[1]*a[10] - a[12]*a[2]*a[9];
        inv[2] = a[1]*a[6]*a[15] - a[1]*a[7]*a[14] - a[5]*a[2]*a[15] + a[5]*a[3]*a[14] + a[13]*a[2]*a[7] - a[13]*a[3]*a[6];
        inv[6] = -a[0]*a[6]*a[15] + a[0]*a[7]*a[14] + a[4]*a[2]*a[15] - a[4]*a[3]*a[14] - a[12]*a[2]*a[7] + a[12]*a[3]*a[6];
        inv[10] = a[0]*a[5]*a[15] - a[0]*a[7]*a[13] - a[4]*a[1]*a[15] + a[4]*a[3]*a[13] + a[12]*a[1]*a[7] - a[12]*a[3]*a[5];
        inv[14] = -a[0]*a[5]*a[14] + a[0]*a[6]*a[13] + a[4]*a[1]*a[14] - a[4]*a[2]*a[13] - a[12]*a[1]*a[6] + a[12]*a[2]*a[5];
        inv[3] = -a[1]*a[6]*a[11] + a[1]*a[7]*a[10] + a[5]*a[2]*a[11] - a[5]*a[3]*a[10] - a[9]*a[2]*a[7] + a[9]*a[3]*a[6];
        inv[7] = a[0]*a[6]*a[11] - a[0]*a[7]*a[10] - a[4]*a[2]*a[11] + a[4]*a[3]*a[10] + a[8]*a[2]*a[7] - a[8]*a[3]*a[6];
        inv[11] = -a[0]*a[5]*a[11] + a[0]*a[7]*a[9] + a[4]*a[1]*a[11] - a[4]*a[3]*a[9] - a[8]*a[1]*a[7] + a[8]*a[3]*a[5];
        inv[15] = a[0]*a[5]*a[10] - a[0]*a[6]*a[9] - a[4]*a[1]*a[10] + a[4]*a[2]*a[9] + a[8]*a[1]*a[6] - a[8]*a[2]*a[5];
        double det = a[0]*inv[0] + a[1]*inv[4] + a[2]*inv[8] + a[3]*inv[12];
        if (Math.abs(det) < 1e-18) return identity();
        double invDet = 1.0 / det;
        for (int i = 0; i < 16; i++) inv[i] *= invDet;
        return new Mat4(inv);
    }

    public double[] toArray() { return m.clone(); }

    @Override public String toString() { return "Mat4" + Arrays.toString(m); }
}
