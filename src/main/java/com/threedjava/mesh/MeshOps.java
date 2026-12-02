package com.threedjava.mesh;

import com.threedjava.math.Mat4;
import com.threedjava.math.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Mesh-enhancement operations. Mutate + {@link Mesh#rebuild()}. Scaffold-grade correctness;
 * robustness (self-intersection, non-manifold) is deferred. CCW winding preserved where possible.
 */
public final class MeshOps {

    private MeshOps() { }

    // ---------------------------------------------------------------- extrude

    /** Extrude a face outward along its normal by {@code distance}. */
    public static void extrudeFace(Mesh mesh, int faceIndex, double distance) {
        mesh.rebuild();
        Vec3 amount = mesh.face(faceIndex).normal.mul(distance);
        extrudeFace(mesh, faceIndex, amount);
    }

    /** Extrude a face by an explicit {@code amount} vector; adds a cap + side quads. */
    public static void extrudeFace(Mesh mesh, int faceIndex, Vec3 amount) {
        Face f = mesh.face(faceIndex);
        int[] orig = f.verts.clone();
        int n = orig.length;

        int[] inner = new int[n];
        for (int i = 0; i < n; i++) {
            inner[i] = mesh.addVertex(mesh.vertex(orig[i]).position.add(amount));
        }

        mesh.removeFace(faceIndex);
        mesh.addFace(inner.clone());                 // extruded cap (same winding)
        for (int i = 0; i < n; i++) {                // side quads
            int a = orig[i];
            int b = orig[(i + 1) % n];
            mesh.addFace(a, b, inner[(i + 1) % n], inner[i]);
        }
        mesh.rebuild();
    }

    // ---------------------------------------------------------------- inset

    /** Inset a face: smaller inner face + connecting ring. {@code amount} inward distance. */
    public static void insetFace(Mesh mesh, int faceIndex, double amount) {
        mesh.rebuild();
        Face f = mesh.face(faceIndex);
        int[] orig = f.verts.clone();
        int n = orig.length;
        Vec3 center = f.center;

        int[] inner = new int[n];
        for (int i = 0; i < n; i++) {
            Vec3 p = mesh.vertex(orig[i]).position;
            Vec3 dir = center.sub(p).normalized();
            inner[i] = mesh.addVertex(p.add(dir.mul(amount)));
        }

        mesh.removeFace(faceIndex);
        mesh.addFace(inner.clone());                 // inner cap
        for (int i = 0; i < n; i++) {
            int a = orig[i];
            int b = orig[(i + 1) % n];
            mesh.addFace(a, b, inner[(i + 1) % n], inner[i]);
        }
        mesh.rebuild();
    }

    // ---------------------------------------------------------------- subdivide

    /** Linear subdivision: each n-gon -> n quads via edge midpoints + face center. */
    public static void subdivideLinear(Mesh mesh) {
        mesh.rebuild();
        int origV = mesh.vertexCount();
        List<int[]> originals = new ArrayList<>();
        for (Face f : mesh.faces()) originals.add(f.verts.clone());

        // snapshot original positions (originals keep indices [0, origV))
        List<Vec3> origPos = new ArrayList<>();
        for (int i = 0; i < origV; i++) origPos.add(mesh.vertex(i).position);

        mesh.clearFaces();
        Map<Long, Integer> edgeMid = new HashMap<>();

        for (int[] fv : originals) {
            int n = fv.length;
            int[] mids = new int[n];
            for (int i = 0; i < n; i++) {
                int a = fv[i];
                int b = fv[(i + 1) % n];
                long key = Mesh.edgeKey(a, b);
                Integer mid = edgeMid.get(key);
                if (mid == null) {
                    Vec3 pa = origPos.get(a);
                    Vec3 pb = origPos.get(b);
                    mid = mesh.addVertex(pa.add(pb).mul(0.5));
                    edgeMid.put(key, mid);
                }
                mids[i] = mid;
            }
            Vec3 c = Vec3.ZERO;
            for (int vid : fv) c = c.add(origPos.get(vid));
            int center = mesh.addVertex(c.div(n));

            for (int i = 0; i < n; i++) {
                int prevMid = mids[(i - 1 + n) % n];
                int curMid = mids[i];
                mesh.addFace(fv[i], curMid, center, prevMid);
            }
        }
        mesh.rebuild();
    }

    // ---------------------------------------------------------------- triangulate

    /** Convert all n-gons to triangles (fan). */
    public static void triangulate(Mesh mesh) {
        List<int[]> originals = new ArrayList<>();
        for (Face f : mesh.faces()) originals.add(f.verts.clone());
        mesh.clearFaces();
        for (int[] fv : originals) {
            int n = fv.length;
            if (n < 3) continue;
            if (n == 3) { mesh.addFace(fv[0], fv[1], fv[2]); continue; }
            for (int i = 1; i + 1 < n; i++) mesh.addFace(fv[0], fv[i], fv[i + 1]);
        }
        mesh.rebuild();
    }

    // ---------------------------------------------------------------- normals

    /** Reverse winding of every face. */
    public static void flipNormals(Mesh mesh) {
        for (Face f : mesh.faces()) reverse(f.verts);
        mesh.rebuild();
    }

    public static void recalculateNormals(Mesh mesh) { mesh.recomputeNormals(); }

    private static void reverse(int[] a) {
        for (int i = 0, j = a.length - 1; i < j; i++, j--) {
            int tmp = a[i]; a[i] = a[j]; a[j] = tmp;
        }
    }

    // ---------------------------------------------------------------- mirror

    /** Mirror across {@code axis}; duplicate reversed; optional weld seam. */
    public static void mirror(Mesh mesh, Axis axis, boolean weldSeam) {
        mesh.rebuild();
        int origV = mesh.vertexCount();
        List<Vec3> origPos = new ArrayList<>();
        for (int i = 0; i < origV; i++) origPos.add(mesh.vertex(i).position);
        List<int[]> origFaces = new ArrayList<>();
        for (Face f : mesh.faces()) origFaces.add(f.verts.clone());

        for (Vec3 p : origPos) mesh.addVertex(mirrorVec(p, axis));
        for (int[] fv : origFaces) {
            int[] mapped = new int[fv.length];
            for (int k = 0; k < fv.length; k++) mapped[k] = fv[k] + origV;
            reverse(mapped);                 // mirror flips orientation
            mesh.addFace(mapped);
        }
        mesh.rebuild();
        if (weldSeam) mergeVerticesByDistance(mesh, 1e-6);
    }

    private static Vec3 mirrorVec(Vec3 p, Axis axis) {
        return switch (axis) {
            case X -> new Vec3(-p.x, p.y, p.z);
            case Y -> new Vec3(p.x, -p.y, p.z);
            case Z -> new Vec3(p.x, p.y, -p.z);
        };
    }

    // ---------------------------------------------------------------- array

    /** N copies total (original + {@code count-1} duplicates) translated by {@code offset*k}. */
    public static void array(Mesh mesh, int count, Vec3 offset) {
        if (count < 1) return;
        mesh.rebuild();
        int origV = mesh.vertexCount();
        List<Vec3> origPos = new ArrayList<>();
        for (int i = 0; i < origV; i++) origPos.add(mesh.vertex(i).position);
        List<int[]> origFaces = new ArrayList<>();
        for (Face f : mesh.faces()) origFaces.add(f.verts.clone());

        for (int k = 1; k < count; k++) {
            Vec3 shift = offset.mul(k);
            for (Vec3 p : origPos) mesh.addVertex(p.add(shift));
            for (int[] fv : origFaces) {
                int[] mapped = new int[fv.length];
                for (int i = 0; i < fv.length; i++) mapped[i] = fv[i] + origV * k;
                mesh.addFace(mapped);
            }
        }
        mesh.rebuild();
    }

    /** N copies total; each copy transformed by {@code step^k}. */
    public static void arrayTransform(Mesh mesh, int count, Mat4 step) {
        if (count < 1) return;
        mesh.rebuild();
        int origV = mesh.vertexCount();
        List<Vec3> origPos = new ArrayList<>();
        for (int i = 0; i < origV; i++) origPos.add(mesh.vertex(i).position);
        List<int[]> origFaces = new ArrayList<>();
        for (Face f : mesh.faces()) origFaces.add(f.verts.clone());

        Mat4 accumulated = Mat4.identity();
        for (int k = 1; k < count; k++) {
            accumulated = accumulated.multiply(step);
            int base = origV * k;
            // first add verts, then faces referencing base offset
            for (Vec3 p : origPos) mesh.addVertex(accumulated.transformPoint(p));
            for (int[] fv : origFaces) {
                int[] mapped = new int[fv.length];
                for (int i = 0; i < fv.length; i++) mapped[i] = fv[i] + base;
                mesh.addFace(mapped);
            }
        }
        mesh.rebuild();
    }

    // ---------------------------------------------------------------- weld / merge

    /** Weld vertices within {@code epsilon}; remap faces; drop degenerate; returns removed count. */
    public static int mergeVerticesByDistance(Mesh mesh, double epsilon) {
        int n = mesh.vertexCount();
        if (n == 0) return 0;

        List<Vec3> positions = new ArrayList<>();
        for (int i = 0; i < n; i++) positions.add(mesh.vertex(i).position);

        int[] remap = new int[n];
        List<Vec3> kept = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Vec3 p = positions.get(i);
            int match = -1;
            for (int j = 0; j < kept.size(); j++) {
                if (kept.get(j).distance(p) <= epsilon) { match = j; break; }
            }
            if (match < 0) { remap[i] = kept.size(); kept.add(p); }
            else remap[i] = match;
        }
        int removed = n - kept.size();

        List<int[]> faces = new ArrayList<>();
        for (Face f : mesh.faces()) faces.add(f.verts.clone());

        mesh.clear();
        for (Vec3 p : kept) mesh.addVertex(p);
        for (int[] fv : faces) {
            int[] mapped = new int[fv.length];
            for (int k = 0; k < fv.length; k++) mapped[k] = remap[fv[k]];
            int[] cleaned = cleanFace(mapped);
            if (cleaned.length >= 3) mesh.addFace(cleaned);
        }
        mesh.rebuild();
        return removed;
    }

    /** Remove consecutive duplicate indices and a closing duplicate. */
    private static int[] cleanFace(int[] in) {
        if (in.length == 0) return in;
        int[] tmp = new int[in.length];
        int m = 0;
        for (int v : in) {
            if (m == 0 || tmp[m - 1] != v) tmp[m++] = v;
        }
        if (m > 1 && tmp[0] == tmp[m - 1]) m--;
        int[] out = new int[m];
        System.arraycopy(tmp, 0, out, 0, m);
        return out;
    }

    /**
     * Orient faces **consistently** (BFS across shared edges; shared edge should have opposite
     * direction in adjacent faces). Rebuilds. Boundary-only components unaffected.
     */
    public static void orientFacesConsistent(Mesh mesh) {
        mesh.rebuild();
        int nf = mesh.faceCount();
        if (nf == 0) return;
        boolean[] visited = new boolean[nf];
        java.util.ArrayDeque<Integer> queue = new java.util.ArrayDeque<>();
        for (int seed = 0; seed < nf; seed++) {
            if (visited[seed]) continue;
            visited[seed] = true;
            queue.add(seed);
            while (!queue.isEmpty()) {
                int fid = queue.poll();
                Face f = mesh.face(fid);
                int n = f.verts.length;
                for (int i = 0; i < n; i++) {
                    int a = f.verts[i], b = f.verts[(i + 1) % n];
                    // find adjacent face sharing edge (a,b)
                    com.threedjava.mesh.Edge edge = findEdge(mesh, a, b);
                    if (edge == null) continue;
                    int other = (edge.f0 == fid) ? edge.f1 : edge.f0;
                    if (other < 0 || other == fid) continue;
                    if (visited[other]) continue;
                    // consistent iff other has edge (b,a) opposite direction
                    Face g = mesh.face(other);
                    if (!hasEdgeDirected(g, b, a)) {
                        // shared edge not opposite -> flip other
                        reverse(g.verts);
                    }
                    visited[other] = true;
                    queue.add(other);
                }
            }
        }
        mesh.rebuild();
    }

    private static com.threedjava.mesh.Edge findEdge(Mesh mesh, int a, int b) {
        long key = Mesh.edgeKey(a, b);
        for (com.threedjava.mesh.Edge e : mesh.edges()) if (Mesh.edgeKey(e.a, e.b) == key) return e;
        return null;
    }

    private static boolean hasEdgeDirected(Face f, int a, int b) {
        int n = f.verts.length;
        for (int i = 0; i < n; i++) if (f.verts[i] == a && f.verts[(i + 1) % n] == b) return true;
        return false;
    }

    /** Flip selected faces only; rebuild. */
    public static void flipSelectedFaces(Mesh mesh) {
        for (Face f : mesh.faces()) if (f.selected) reverse(f.verts);
        mesh.rebuild();
    }

    /** Extrude each selected face; rebuild. */
    public static void extrudeSelectedFaces(Mesh mesh, double distance) {
        java.util.List<Integer> ids = new java.util.ArrayList<>();
        for (Face f : mesh.faces()) if (f.selected) ids.add(f.id);
        // apply on copies reverse order to keep indices safe is complex; scaffold: re-select by center match
        for (int id : ids) { if (id >= 0 && id < mesh.faceCount()) extrudeFace(mesh, id, distance); }
    }

    /** Inset each selected face; rebuild. */
    public static void insetSelectedFaces(Mesh mesh, double amount) {
        java.util.List<Integer> ids = new java.util.ArrayList<>();
        for (Face f : mesh.faces()) if (f.selected) ids.add(f.id);
        for (int id : ids) { if (id >= 0 && id < mesh.faceCount()) insetFace(mesh, id, amount); }
    }

    /** Move selected vertices by {@code delta}; rebuild. */
    public static void moveSelectedVertices(Mesh mesh, com.threedjava.math.Vec3 delta) {
        for (com.threedjava.mesh.Vertex v : mesh.vertices()) if (v.selected) v.position = v.position.add(delta);
        mesh.recomputeNormals();
    }

    /**
     * Fill a hole: find boundary-edge loop and add a face. {@code seedEdgeId} any boundary edge in
     * the loop; scaffold. Returns true if filled.
     */
    public static boolean fillHole(Mesh mesh, int seedEdgeId) {
        mesh.rebuild();
        java.util.List<com.threedjava.mesh.Edge> edges = mesh.edges();
        if (seedEdgeId < 0 || seedEdgeId >= edges.size()) return false;
        com.threedjava.mesh.Edge seed = edges.get(seedEdgeId);
        if (!seed.isBoundary()) return false;
        // walk boundary loop
        java.util.LinkedHashSet<Integer> loop = new java.util.LinkedHashSet<>();
        java.util.Set<Long> used = new java.util.HashSet<>();
        int current = seed.a; int start = seed.a;
        com.threedjava.mesh.Edge curEdge = seed;
        int guard = 0;
        while (guard++ < mesh.edgeCount() + 1) {
            loop.add(current);
            used.add(Mesh.edgeKey(curEdge.a, curEdge.b));
            int next = curEdge.other(current);
            // find another boundary edge at 'next' not used
            com.threedjava.mesh.Edge nextEdge = null;
            for (com.threedjava.mesh.Edge e : mesh.edges()) {
                if (!e.isBoundary()) continue;
                if (Mesh.edgeKey(e.a, e.b) == Mesh.edgeKey(curEdge.a, curEdge.b)) continue;
                if (used.contains(Mesh.edgeKey(e.a, e.b))) continue;
                if (e.contains(next)) { nextEdge = e; break; }
            }
            current = next;
            if (current == start || nextEdge == null) break;
            curEdge = nextEdge;
        }
        if (loop.size() < 3) return false;
        int[] face = new int[loop.size()]; int i = 0;
        for (int v : loop) face[i++] = v;
        mesh.addFace(face);
        mesh.rebuild();
        return true;
    }

    /** Append {@code other} into {@code target} (indices offset); rebuild. */
    public static void merge(Mesh target, Mesh other) {
        int base = target.vertexCount();
        for (Vertex v : other.vertices()) target.addVertex(v.position);
        for (Face f : other.faces()) {
            int[] mapped = new int[f.verts.length];
            for (int i = 0; i < f.verts.length; i++) mapped[i] = f.verts[i] + base;
            target.addFace(mapped);
        }
        target.rebuild();
    }
}
