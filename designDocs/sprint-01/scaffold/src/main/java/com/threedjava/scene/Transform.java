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

    @Override public String toString() {
        return "Transform[pos=" + position + ", rot=" + rotation + ", scale=" + scale + "]";
    }
}
