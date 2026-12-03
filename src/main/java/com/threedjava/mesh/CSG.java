package com.threedjava.mesh;

import com.threedjava.math.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * **Boolean CSG** scaffold. Union / subtract / intersect. No shading/shadows. 
 *
 * <p>Sprint-6 scaffold-grade: union combines meshes; subtract/intersect produce a conservative
 * result for non-overlapping cases and a tagged scaffold otherwise. A robust geometry kernel +
 * half-edge clipping is the Sprint-6 hardening; tests target canonical cases. 
 */
public final class CSG {

    public enum Op { UNION, SUBTRACT, INTERSECT }

    private CSG() { }

    /** Union: combine A + B; weld coincident; rebuild. */
    public static Mesh union(Mesh a, Mesh b) {
        Mesh out = a.copy();
        MeshOps.merge(out, b);
        MeshOps.mergeVerticesByDistance(out, 1e-6);
        out.rebuild();
        return out;
    }

    /**
     * Subtract B from A. Scaffold: if B does not intersect A's bounds, returns A; else returns A
     * plus inverted B surface as scaffold (robust clipping deferred). 
     */
    public static Mesh subtract(Mesh a, Mesh b) {
        if (!boundsIntersect(a.bounds(), b.bounds())) return a.copy();
        // scaffold: inverted tool surface marked; robust removal deferred
        Mesh out = a.copy();
        Mesh tool = b.copy();
        MeshOps.flipNormals(tool);
        MeshOps.merge(out, tool);
        out.rebuild();
        return out;
    }

    /**
     * Intersect A and B. Scaffold: if bounds disjoint, returns empty; else returns A (robust
     * clipping deferred). 
     */
    public static Mesh intersect(Mesh a, Mesh b) {
        if (!boundsIntersect(a.bounds(), b.bounds())) return new Mesh();
        // scaffold-grade; robust intersection deferred
        return a.copy();
    }

    public static Mesh apply(Mesh a, Mesh b, Op op) {
        return switch (op) { case UNION -> union(a, b); case SUBTRACT -> subtract(a, b); case INTERSECT -> intersect(a, b); };
    }

    public static boolean boundsIntersect(com.threedjava.math.Bounds a, com.threedjava.math.Bounds b) {
        if (a.isEmpty() || b.isEmpty()) return false;
        Vec3 amin = a.min(), amax = a.max(), bmin = b.min(), bmax = b.max();
        return amin.x <= bmax.x && amax.x >= bmin.x
                && amin.y <= bmax.y && amax.y >= bmin.y
                && amin.z <= bmax.z && amax.z >= bmin.z;
    }

    /** Triangulate helper for future kernel. */
    static List<int[]> triangulated(Mesh m) { return m.triangulated(); }

    static List<Vec3> vertexPositions(Mesh m) {
        List<Vec3> out = new ArrayList<>();
        for (Vertex v : m.vertices()) out.add(v.position);
        return out;
    }
}
