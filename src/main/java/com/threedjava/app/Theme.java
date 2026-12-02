package com.threedjava.app;

/** Application UI themes. No shading/shadows; this is app chrome + wireframe styling, not rendering. */
public enum Theme {

    /** Chosen default: macOS X-style "Aqua" chrome + readable viewport. */
    MACOS_X("macOS X (Aqua)"),
    /** Blender-style dark. */
    DARK("Dark"),
    /** Light. */
    LIGHT("Light");

    private final String label;

    Theme(String label) { this.label = label; }

    public String label() { return label; }

    /** Best default for this app. */
    public static Theme best() { return MACOS_X; }
}
