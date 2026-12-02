package com.threedjava.mesh;

/** Blender-style primitive kinds. */
public enum PrimitiveType {
    CUBE,
    BOX,
    PLANE,
    CIRCLE,
    UV_SPHERE,
    ICO_SPHERE,
    CYLINDER,
    CONE,
    TORUS,
    GRID;

    /** Human-readable label (Blender naming). */
    public String label() {
        return switch (this) {
            case CUBE -> "Cube";
            case BOX -> "Box";
            case PLANE -> "Plane";
            case CIRCLE -> "Circle";
            case UV_SPHERE -> "UV Sphere";
            case ICO_SPHERE -> "Ico Sphere";
            case CYLINDER -> "Cylinder";
            case CONE -> "Cone";
            case TORUS -> "Torus";
            case GRID -> "Grid";
        };
    }
}
