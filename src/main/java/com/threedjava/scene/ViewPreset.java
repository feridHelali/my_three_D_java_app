package com.threedjava.scene;

/** Camera view presets (Blender numeric pad). */
public enum ViewPreset {
    FRONT, BACK, LEFT, RIGHT, TOP, BOTTOM, FRONT_RIGHT_TOP_USER;

    public String label() {
        return switch (this) {
            case FRONT -> "Front"; case BACK -> "Back"; case LEFT -> "Left"; case RIGHT -> "Right";
            case TOP -> "Top"; case BOTTOM -> "Bottom"; case FRONT_RIGHT_TOP_USER -> "User";
        };
    }
}
