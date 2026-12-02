package com.threedjava.scene;

/**
 * Transform orientation for move/rotate/scale (Blender-style). Determines the **basis** axes used
 * when transforming. **World vs local** is separate. No shading/shadows.
 */
public enum TransformOrientation {

    /** World axes. */
    GLOBAL,
    /** Object-local axes. */
    LOCAL,
    /** Face/edge normal basis (element mode). */
    NORMAL,
    /** Camera view basis. */
    VIEW,
    /** 3D-cursor basis. */
    CURSOR;

    public String label() {
        return switch (this) {
            case GLOBAL -> "Global";
            case LOCAL -> "Local";
            case NORMAL -> "Normal";
            case VIEW -> "View";
            case CURSOR -> "Cursor";
        };
    }
}
