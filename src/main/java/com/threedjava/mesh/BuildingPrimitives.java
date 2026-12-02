package com.threedjava.mesh;

import com.threedjava.math.Vec3;

/**
 * Building-oriented modelling helpers (proposed Sprint 3). Generate meshes; **no shading/shadows**;
 * not full architectural CAD. Z-up; meshes centered sensibly; CCW. 
 */
public final class BuildingPrimitives {

    private BuildingPrimitives() { }

    /** Wall: length X, height Z, thickness Y; centered. */
    public static Mesh wall(double length, double height, double thickness) {
        return PrimitiveFactory.box(length, thickness, height);
    }

    /** Floor slab on XY, thickness Z. */
    public static Mesh floor(double sizeX, double sizeY, double thickness) {
        Mesh m = PrimitiveFactory.box(sizeX, sizeY, thickness);
        m.translate(new Vec3(0, 0, thickness * 0.5)); // sit on Z=0
        m.rebuild();
        return m;
    }

    /** Flat roof slab. */
    public static Mesh roof(double sizeX, double sizeY, double thickness) {
        return floor(sizeX, sizeY, thickness);
    }

    /** Gabled roof scaffold: two slanted slabs + optional end caps approximated as merge. */
    public static Mesh gableRoof(double sizeX, double sizeY, double height, double thickness) {
        // two sloped halves as boxes rotated; scaffold-grade
        Mesh left = PrimitiveFactory.box(sizeX, sizeY * 0.5, thickness);
        left.transform(com.threedjava.math.Mat4.translation(new Vec3(0, sizeY * 0.25, height * 0.5))
                .multiply(com.threedjava.math.Mat4.rotation(Vec3.UNIT_X, Math.atan2(height, sizeY * 0.5))));
        Mesh right = PrimitiveFactory.box(sizeX, sizeY * 0.5, thickness);
        right.transform(com.threedjava.math.Mat4.translation(new Vec3(0, -sizeY * 0.25, height * 0.5))
                .multiply(com.threedjava.math.Mat4.rotation(Vec3.UNIT_X, -Math.atan2(height, sizeY * 0.5))));
        MeshOps.merge(left, right);
        left.rebuild();
        return left;
    }

    /** Column/pillar along Z. */
    public static Mesh column(double radius, double height, int segments) {
        return PrimitiveFactory.cylinder(radius, height, segments, true);
    }

    /** Straight stairs: {@code steps} boxes, rise/run per step, width; Z-up. */
    public static Mesh stairs(int steps, double rise, double run, double width) {
        steps = Math.max(1, steps);
        Mesh m = new Mesh();
        for (int i = 0; i < steps; i++) {
            Mesh step = PrimitiveFactory.box(run, width, rise);
            step.transform(com.threedjava.math.Mat4.translation(
                    new Vec3(run * i + run * 0.5, 0, rise * i + rise * 0.5)));
            MeshOps.merge(m, step);
        }
        m.rebuild();
        return m;
    }

    /** Room: 4 walls + floor; optional ceiling; inner empty. scaffold. */
    public static Mesh room(double sizeX, double sizeY, double height, double thickness, boolean ceiling) {
        Mesh m = new Mesh();
        double hx = sizeX * 0.5, hy = sizeY * 0.5;
        // walls
        addBox(m, new Vec3(0, hy + thickness * 0.5, height * 0.5), new Vec3(sizeX + 2 * thickness, thickness, height));
        addBox(m, new Vec3(0, -hy - thickness * 0.5, height * 0.5), new Vec3(sizeX + 2 * thickness, thickness, height));
        addBox(m, new Vec3(hx + thickness * 0.5, 0, height * 0.5), new Vec3(thickness, sizeY, height));
        addBox(m, new Vec3(-hx - thickness * 0.5, 0, height * 0.5), new Vec3(thickness, sizeY, height));
        // floor
        addBox(m, new Vec3(0, 0, -thickness * 0.5), new Vec3(sizeX + 2 * thickness, sizeY + 2 * thickness, thickness));
        if (ceiling) addBox(m, new Vec3(0, 0, height + thickness * 0.5), new Vec3(sizeX, sizeY, thickness));
        m.rebuild();
        return m;
    }

    private static void addBox(Mesh target, Vec3 center, Vec3 size) {
        Mesh b = PrimitiveFactory.box(size.x, size.y, size.z);
        b.transform(com.threedjava.math.Mat4.translation(center));
        MeshOps.merge(target, b);
    }

    /** Door opening scaffold: returns a box "cutter" to subtract later (no boolean in Sprint 3). */
    public static Mesh doorOpening(double width, double height, double depth) {
        return PrimitiveFactory.box(width, depth, height);
    }

    /** Window opening scaffold: returns a box "cutter". */
    public static Mesh windowOpening(double width, double height, double depth) {
        return PrimitiveFactory.box(width, depth, height);
    }
}
