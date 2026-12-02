package com.threedjava.scene;

/**
 * Element-selection mode for edit mode. **Vertex**, **Edge**, or **Face** ("hole" = open
 * boundary; see `MeshOps.fillHole` scaffold / `Edge.isBoundary`). Commands apply to selected
 * elements. 
 */
public enum ElementMode {

    /** Select mesh vertices. */
    VERTEX,
    /** Select mesh edges. */
    EDGE,
    /** Select faces (a face loop can bound a hole; hole-filling is a separate op). */
    FACE;

    public String label() {
        return switch (this) { case VERTEX -> "Vertex"; case EDGE -> "Edge"; case FACE -> "Face"; };
    }
}
