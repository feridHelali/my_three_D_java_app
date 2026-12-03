package com.threedjava.mesh;

/**
 * A directed half-edge. `next`/`prev` walk the face; `twin` is opposite; `origin` vertex id;
 * `face` face id or -1 (boundary). Read-only view built by {@link HalfEdgeMesh#from(Mesh)}; the
 * source-of-truth remains {@link Mesh#rebuild()}.
 */
public final class HalfEdge {

    public int id;
    public int origin;      // vertex id this half-edge starts at
    public HalfEdge next;   // next in face
    public HalfEdge prev;   // previous in face
    public HalfEdge twin;   // opposite half-edge or null (boundary)
    public int face = -1;   // face id or -1

    public int target() { return next == null ? -1 : next.origin; }

    public boolean isBoundary() { return twin == null; }

    @Override public String toString() {
        return "HE[" + id + " " + origin + "->" + target() + " f=" + face + (twin == null ? " boundary" : "") + "]";
    }
}
