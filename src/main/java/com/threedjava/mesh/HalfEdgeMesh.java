package com.threedjava.mesh;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Half-edge topology built from a {@link Mesh}. Read-only scaffold; `Mesh.rebuild()` remains
 * source-of-truth. No shading.
 */
public final class HalfEdgeMesh {

    public final List<HalfEdge> halfEdges = new ArrayList<>();

    public static HalfEdgeMesh from(Mesh mesh) {
        mesh.rebuild();
        HalfEdgeMesh out = new HalfEdgeMesh();
        Map<Long, HalfEdge> byDirected = new HashMap<>();
        int id = 0;
        for (Face f : mesh.faces()) {
            int n = f.verts.length;
            HalfEdge first = null, prev = null;
            for (int i = 0; i < n; i++) {
                int a = f.verts[i], b = f.verts[(i + 1) % n];
                HalfEdge he = new HalfEdge();
                he.id = id++;
                he.origin = a;
                he.face = f.id;
                out.halfEdges.add(he);
                byDirected.put(directedKey(a, b), he);
                if (first == null) first = he;
                if (prev != null) prev.next = he;
                he.prev = prev;
                prev = he;
            }
            if (first != null && prev != null) { prev.next = first; first.prev = prev; }
        }
        // link twins
        for (HalfEdge he : out.halfEdges) {
            HalfEdge twin = byDirected.get(directedKey(he.target(), he.origin));
            he.twin = twin;
        }
        return out;
    }

    private static long directedKey(int a, int b) { return ((long) a << 32) | (b & 0xffffffffL); }

    public int halfEdgeCount() { return halfEdges.size(); }
}
