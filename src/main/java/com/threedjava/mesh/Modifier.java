package com.threedjava.mesh;

/** Non-destructive mesh modifier (MVP). */
public interface Modifier {
    String name();
    void apply(Mesh mesh);
    boolean enabled();
}
