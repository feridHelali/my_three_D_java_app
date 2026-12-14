package com.threedjava.scene;

import com.threedjava.math.Mat4;
import com.threedjava.math.Vec3;

/**
 * Object transform. Rotation = **XYZ euler, radians**. Local matrix = **T · Rx · Ry · Rz · S**.
 */
public final class Transform {

    public Vec3 position = Vec3.ZERO;
    public Vec3 rotation = Vec3.ZERO; // radians, XYZ euler
    public Vec3 scale = Vec3.ONE;

    public Transform() { }

    public Transform(Vec3 position, Vec3 rotation, Vec3 scale) {
        this.position = position;
        this.rotation = rotation;
        this.scale = scale;
    }

    public Mat4 toMatrix() {
        Mat4 t = Mat4.translation(position);
        Mat4 rx = Mat4.rotation(Vec3.UNIT_X, rotation.x);
        Mat4 ry = Mat4.rotation(Vec3.UNIT_Y, rotation.y);
        Mat4 rz = Mat4.rotation(Vec3.UNIT_Z, rotation.z);
        Mat4 r = rx.multiply(ry).multiply(rz);
        Mat4 s = Mat4.scaling(scale);
        return t.multiply(r).multiply(s);
    }

    public Transform copy() { return new Transform(position, rotation, scale); }

    public void copyFrom(Transform o) {
        this.position = o.position;
        this.rotation = o.rotation;
        this.scale = o.scale;
    }

    /**
     * Decompose a TRS-like matrix into this transform (degrees XYZ euler).
     * Returns null if matrix is not safely decomposable (shear/zero scale/NaN).
     */
    public static Transform fromMatrix(Mat4 mat) {
        if (mat == null || mat.m == null) return null;
        double[] m = mat.m;
        Transform out = new Transform();
        out.position = new Vec3(m[12], m[13], m[14]);
        double sx = Math.sqrt(m[0]*m[0] + m[1]*m[1] + m[2]*m[2]);
        double sy = Math.sqrt(m[4]*m[4] + m[5]*m[5] + m[6]*m[6]);
        double sz = Math.sqrt(m[8]*m[8] + m[9]*m[9] + m[10]*m[10]);
        if (sx < 1e-12 || sy < 1e-12 || sz < 1e-12) return null;
        double det = m[0]*(m[5]*m[10]-m[6]*m[9]) - m[4]*(m[1]*m[10]-m[2]*m[9]) + m[8]*(m[1]*m[6]-m[2]*m[5]);
        if (det < 0) { sx = -sx; }
        double r00=m[0]/sx, r01=m[4]/sy, r02=m[8]/sz;
        double r10=m[1]/sx, r11=m[5]/sy, r12=m[9]/sz;
        double r20=m[2]/sx, r21=m[6]/sy, r22=m[10]/sz;
        double c01 = r00*r01 + r10*r11 + r20*r21;
        double c02 = r00*r02 + r10*r12 + r20*r22;
        double c12 = r01*r02 + r11*r12 + r21*r22;
        if (Math.abs(c01) > 1e-3 || Math.abs(c02) > 1e-3 || Math.abs(c12) > 1e-3) return null;
        double trace = r00 + r11 + r22;
        double qx,qy,qz,qw;
        if (trace > 0) { double t = Math.sqrt(trace + 1.0) * 2; qw = 0.25*t; qx=(r21-r12)/t; qy=(r02-r20)/t; qz=(r10-r01)/t; }
        else if (r00 > r11 && r00 > r22) { double t = Math.sqrt(1.0 + r00 - r11 - r22) * 2; qw=(r21-r12)/t; qx=0.25*t; qy=(r01+r10)/t; qz=(r02+r20)/t; }
        else if (r11 > r22) { double t = Math.sqrt(1.0 + r11 - r00 - r22) * 2; qw=(r02-r20)/t; qx=(r01+r10)/t; qy=0.25*t; qz=(r12+r21)/t; }
        else { double t = Math.sqrt(1.0 + r22 - r00 - r11) * 2; qw=(r10-r01)/t; qx=(r02+r20)/t; qy=(r12+r21)/t; qz=0.25*t; }
        // quat to euler XYZ degrees
        double sinrCosp = 2 * (qw * qx + qy * qz);
        double cosrCosp = 1 - 2 * (qx * qx + qy * qy);
        double rx = Math.atan2(sinrCosp, cosrCosp);
        double sinp = 2 * (qw * qy - qz * qx);
        double ry = Math.abs(sinp) >= 1 ? Math.copySign(Math.PI / 2, sinp) : Math.asin(sinp);
        double sinyCosp = 2 * (qw * qz + qx * qy);
        double cosyCosp = 1 - 2 * (qy * qy + qz * qz);
        double rz = Math.atan2(sinyCosp, cosyCosp);
        out.rotation = new Vec3(Math.toDegrees(rx), Math.toDegrees(ry), Math.toDegrees(rz));
        out.scale = new Vec3(sx, sy, sz);
        if (Double.isNaN(out.position.x) || Double.isNaN(out.rotation.x) || Double.isNaN(out.scale.x)) return null;
        return out;
    }

    @Override public String toString() {
        return "Transform[pos=" + position + ", rot=" + rotation + ", scale=" + scale + "]";
    }
}
