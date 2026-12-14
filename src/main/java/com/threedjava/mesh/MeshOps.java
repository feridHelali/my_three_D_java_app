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

    /**
     * Catmull-Clark smooth subdivision (scaffold-grade). n-gon -> quads; smooths original vertices.
     * Keeps boundary-ish behavior simplified; rebuilds. 
     */
    public static void catmullClark(Mesh mesh) {
        mesh.rebuild();
        int origV = mesh.vertexCount();
        java.util.List<Vec3> origPos = new java.util.ArrayList<>();
        for (int i = 0; i < origV; i++) origPos.add(mesh.vertex(i).position);
        java.util.List<int[]> originals = new java.util.ArrayList<>();
        for (Face f : mesh.faces()) originals.add(f.verts.clone());
        int origF = originals.size();

        // face points
        java.util.List<Vec3> facePt = new java.util.ArrayList<>();
        for (int[] fv : originals) {
            Vec3 c = Vec3.ZERO; for (int v : fv) c = c.add(origPos.get(v)); facePt.add(c.div(fv.length));
        }

        // edge info: key -> [v0,v1, faceA, faceB, midIndex?] ; collect adjacent faces
        java.util.Map<Long, int[]> edgeFaces = new java.util.HashMap<>(); // key -> [fA,fB]
        for (int fi = 0; fi < origF; fi++) {
            int[] fv = originals.get(fi); int n = fv.length;
            for (int i = 0; i < n; i++) {
                int a = fv[i], b = fv[(i + 1) % n]; long key = Mesh.edgeKey(a, b);
                int[] slot = edgeFaces.get(key);
                if (slot == null) { edgeFaces.put(key, new int[]{fi, -1}); }
                else if (slot[1] < 0) slot[1] = fi;
            }
        }

        // We will build a fresh mesh
        Mesh out = new Mesh();
        // new vertex layout: smoothed originals [0,origV), face points, edge points
        // compute smoothed original positions
        // incident face count + edge neighbors per original vertex
        java.util.List<java.util.List<Integer>> vFaces = new java.util.ArrayList<>();
        java.util.List<java.util.List<Integer>> vEdges = new java.util.ArrayList<>(); // neighbor vertex ids
        for (int i = 0; i < origV; i++) { vFaces.add(new java.util.ArrayList<>()); vEdges.add(new java.util.ArrayList<>()); }
        for (int fi = 0; fi < origF; fi++) {
            int[] fv = originals.get(fi);
            for (int v : fv) vFaces.get(v).add(fi);
        }
        for (long key : edgeFaces.keySet()) {
            int lo = (int) (key >>> 32); int hi = (int) (key & 0xffffffffL);
            vEdges.get(lo).add(hi); vEdges.get(hi).add(lo);
        }

        // smoothed original vertices -> append to out first
        for (int i = 0; i < origV; i++) {
            Vec3 p = origPos.get(i);
            java.util.List<Integer> faces = vFaces.get(i);
            java.util.List<Integer> edges = vEdges.get(i);
            int n = faces.size();
            if (n == 0 || edges.size() <= 1) { out.addVertex(p); continue; } // boundary/isolated scaffold
            // F = avg of incident face points
            Vec3 F = Vec3.ZERO; for (int fi : faces) F = F.add(facePt.get(fi)); F = F.div(n);
            // R = avg of incident edge midpoints
            Vec3 R = Vec3.ZERO; for (int nb : edges) R = R.add(origPos.get(nb).add(p).mul(0.5)); R = R.div(edges.size());
            // smoothed = (F + 2R + (n-3)P)/n
            Vec3 smoothed = F.add(R.mul(2.0)).add(p.mul(n - 3)).div(n);
            out.addVertex(smoothed);
        }

        // face points append
        java.util.Map<Integer, Integer> facePtIdx = new java.util.HashMap<>();
        for (int fi = 0; fi < origF; fi++) { facePtIdx.put(fi, out.addVertex(facePt.get(fi))); }

        // edge points append
        java.util.Map<Long, Integer> edgePtIdx = new java.util.HashMap<>();
        for (var entry : edgeFaces.entrySet()) {
            long key = entry.getKey(); int[] fs = entry.getValue();
            int lo = (int) (key >>> 32); int hi = (int) (key & 0xffffffffL);
            Vec3 mid = origPos.get(lo).add(origPos.get(hi)).mul(0.5);
            Vec3 ep;
            if (fs[1] < 0) ep = mid; // boundary
            else ep = origPos.get(lo).add(origPos.get(hi)).add(facePt.get(fs[0])).add(facePt.get(fs[1])).mul(0.25);
            edgePtIdx.put(key, out.addVertex(ep));
        }

        // quads: for each original vertex corner, face-point, edge-points
        for (int fi = 0; fi < origF; fi++) {
            int[] fv = originals.get(fi); int n = fv.length; int fp = facePtIdx.get(fi);
            for (int i = 0; i < n; i++) {
                int cur = fv[i];
                int prev = fv[(i - 1 + n) % n];
                int next = fv[(i + 1) % n];
                int ePrev = edgePtIdx.get(Mesh.edgeKey(prev, cur));
                int eCur = edgePtIdx.get(Mesh.edgeKey(cur, next));
                out.addFace(cur, eCur, fp, ePrev);
            }
        }

        out.rebuild();
        // replace contents of mesh
        mesh.clear();
        for (com.threedjava.mesh.Vertex v : out.vertices()) mesh.addVertex(v.position);
        for (Face f : out.faces()) mesh.addFace(f.verts.clone());
        mesh.rebuild();
    }

    /** Extrude an edge outward by {@code amount}; creates a quad. */
    public static void extrudeEdge(Mesh mesh, int edgeId, com.threedjava.math.Vec3 amount) {
        mesh.rebuild();
        java.util.List<com.threedjava.mesh.Edge> edges = mesh.edges();
        if (edgeId < 0 || edgeId >= edges.size()) return;
        com.threedjava.mesh.Edge e = edges.get(edgeId);
        int a = e.a, b = e.b;
        Vec3 pa = mesh.vertex(a).position, pb = mesh.vertex(b).position;
        int a2 = mesh.addVertex(pa.add(amount));
        int b2 = mesh.addVertex(pb.add(amount));
        mesh.addFace(a, b, b2, a2);
        mesh.rebuild();
    }

    /** Extrude a vertex by {@code amount}; scaffold: adds a new vertex + (no loose-edge in scaffold). */
    public static int extrudeVertex(Mesh mesh, int vertexId, com.threedjava.math.Vec3 amount) {
        mesh.rebuild();
        if (vertexId < 0 || vertexId >= mesh.vertexCount()) return -1;
        Vec3 p = mesh.vertex(vertexId).position;
        int id = mesh.addVertex(p.add(amount));
        mesh.rebuild();
        return id;
    }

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

    /** Move mesh so given world/local point becomes origin. */
    public static void originToPoint(Mesh mesh, com.threedjava.math.Vec3 point) {
        for (Vertex v : mesh.vertices()) v.position = v.position.sub(point);
        mesh.rebuild();
    }

    /** Assign simple planar UVs (XY projection). */
    public static void uvProjectPlanarXY(Mesh mesh, double scale) {
        double s = scale == 0 ? 1.0 : scale;
        for (Vertex v : mesh.vertices()) { v.u = v.position.x / s; v.v = v.position.y / s; }
    }
    /** Offset vertices along normals (shrink/fatten). */
    public static void shrinkFatten(Mesh mesh, double amount) {
        if (mesh == null) return;
        mesh.rebuild();
        boolean anySelected = false;
        for (Vertex v : mesh.vertices()) if (v.selected) { anySelected = true; break; }
        for (Vertex v : mesh.vertices()) {
            if (anySelected && !v.selected) continue;
            v.position = v.position.add(v.normal.mul(amount));
        }
        mesh.rebuild();
    }

    /** Laplacian smooth (selected vertices, or all if none selected). */
    public static void smoothVertices(Mesh mesh, int iterations, double factor) {
        if (mesh == null) return;
        mesh.rebuild();
        int iters = Math.max(1, iterations);
        factor = Math.max(0, Math.min(1, factor));
        for (int it = 0; it < iters; it++) {
            java.util.Map<Integer, java.util.List<com.threedjava.math.Vec3>> neigh = new java.util.HashMap<>();
            for (Edge e : mesh.edges()) {
                neigh.computeIfAbsent(e.a, k -> new java.util.ArrayList<>()).add(mesh.vertex(e.b).position);
                neigh.computeIfAbsent(e.b, k -> new java.util.ArrayList<>()).add(mesh.vertex(e.a).position);
            }
            boolean anySelected = false;
            for (Vertex v : mesh.vertices()) if (v.selected) { anySelected = true; break; }
            java.util.List<com.threedjava.math.Vec3> newPos = new java.util.ArrayList<>(mesh.vertexCount());
            for (Vertex v : mesh.vertices()) {
                java.util.List<com.threedjava.math.Vec3> ns = neigh.get(v.id);
                if ((anySelected && !v.selected) || ns == null || ns.isEmpty()) { newPos.add(v.position); continue; }
                double x=0,y=0,z=0; for (com.threedjava.math.Vec3 p : ns) { x+=p.x; y+=p.y; z+=p.z; }
                com.threedjava.math.Vec3 avg = new com.threedjava.math.Vec3(x/ns.size(), y/ns.size(), z/ns.size());
                newPos.add(v.position.mul(1-factor).add(avg.mul(factor)));
            }
            for (int i=0;i<mesh.vertexCount();i++) mesh.vertex(i).position = newPos.get(i);
        }
        mesh.rebuild();
    }

    /** Poke selected faces: add center vertex and create fan triangles. */
    public static void pokeSelectedFaces(Mesh mesh) {
        mesh.rebuild();
        java.util.List<Face> faces = new java.util.ArrayList<>(mesh.faces());
        java.util.List<Face> newFaces = new java.util.ArrayList<>();
        for (Face f : faces) {
            if (!f.selected || f.verts.length < 3) { newFaces.add(f); continue; }
            com.threedjava.math.Vec3 c = com.threedjava.math.Vec3.ZERO;
            com.threedjava.math.Vec3 n = com.threedjava.math.Vec3.ZERO;
            double u=0,vv=0; int count=0;
            for (int vid : f.verts) { Vertex vx=mesh.vertex(vid); c=c.add(vx.position); n=n.add(vx.normal); u+=vx.u; vv+=vx.v; count++; }
            c = c.mul(1.0/count); n = n.normalized();
            int ci = mesh.addVertex(c);
            Vertex cv = mesh.vertex(ci); cv.normal=n; cv.u=u/count; cv.v=vv/count;
            for (int i=0;i<f.verts.length;i++) {
                int a=f.verts[i], b=f.verts[(i+1)%f.verts.length];
                Face nf = new Face(f.id, new int[]{a,b,ci});
                nf.selected = true;
                newFaces.add(nf);
            }
        }
        mesh.faces().clear(); mesh.faces().addAll(newFaces);
        mesh.rebuild();
    }

    /** Decimate (QEM-lite MVP): collapse lowest-error edges until target ratio of faces remains. */
    public static void decimate(Mesh mesh, double ratio) {
        if (mesh == null) return;
        mesh.rebuild();
        ratio = Math.max(0.05, Math.min(1.0, ratio));
        int targetFaces = Math.max(4, (int)(mesh.faceCount() * ratio));
        int guard = mesh.faceCount() * 10 + 1000;
        while (mesh.faceCount() > targetFaces && guard-- > 0) {
            mesh.rebuild();
            if (mesh.edges().isEmpty()) break;
            double[][] quadrics = buildVertexQuadrics(mesh);
            Edge best = null; double bestCost = Double.MAX_VALUE;
            for (Edge e : mesh.edges()) {
                if (e.a < 0 || e.b < 0 || e.a >= mesh.vertexCount() || e.b >= mesh.vertexCount()) continue;
                com.threedjava.math.Vec3 pa = mesh.vertex(e.a).position;
                com.threedjava.math.Vec3 pb = mesh.vertex(e.b).position;
                com.threedjava.math.Vec3 mid = pa.add(pb).mul(0.5);
                double cost = quadricCost(quadrics, e.a, mid) + quadricCost(quadrics, e.b, mid);
                // small bias toward shorter edges for stability
                cost += pa.sub(pb).length() * 1e-6;
                if (Double.isNaN(cost) || Double.isInfinite(cost)) cost = Double.MAX_VALUE;
                if (cost < bestCost) { bestCost = cost; best = e; }
            }
            if (best == null) break;
            collapseEdge(mesh, best.a, best.b);
            cleanDegenerate(mesh);
            deleteLooseVertices(mesh);
        }
        cleanDegenerate(mesh);
        deleteLooseVertices(mesh);
        mesh.rebuild();
    }

    private static double[][] buildVertexQuadrics(Mesh mesh) {
        double[][] q = new double[Math.max(0, mesh.vertexCount())][10];
        for (Face f : mesh.faces()) {
            if (f.verts == null || f.verts.length < 3) continue;
            com.threedjava.math.Vec3 p0 = mesh.vertex(f.verts[0]).position;
            com.threedjava.math.Vec3 p1 = mesh.vertex(f.verts[1]).position;
            com.threedjava.math.Vec3 p2 = mesh.vertex(f.verts[2]).position;
            com.threedjava.math.Vec3 n = p1.sub(p0).cross(p2.sub(p0));
            double len = n.length();
            if (len < 1e-12) continue;
            n = n.mul(1.0 / len);
            double a = n.x, b = n.y, c = n.z, d = -n.dot(p0);
            double[] kp = new double[]{a*a, a*b, a*c, a*d, b*b, b*c, b*d, c*c, c*d, d*d};
            for (int vi : f.verts) {
                if (vi < 0 || vi >= q.length) continue;
                double[] qv = q[vi];
                for (int i = 0; i < 10; i++) qv[i] += kp[i];
            }
        }
        return q;
    }

    private static double quadricCost(double[][] quadrics, int vi, com.threedjava.math.Vec3 p) {
        if (quadrics == null || vi < 0 || vi >= quadrics.length) return 0;
        double[] q = quadrics[vi];
        double x = p.x, y = p.y, z = p.z;
        double v = q[0]*x*x + 2*q[1]*x*y + 2*q[2]*x*z + 2*q[3]*x
                + q[4]*y*y + 2*q[5]*y*z + 2*q[6]*y
                + q[7]*z*z + 2*q[8]*z
                + q[9];
        return Math.max(0, v);
    }

    private static void collapseEdge(Mesh mesh, int vKeep, int vRemove) {
        if (vKeep < 0 || vRemove < 0 || vKeep >= mesh.vertexCount() || vRemove >= mesh.vertexCount() || vKeep == vRemove) return;
        com.threedjava.math.Vec3 mid = mesh.vertex(vKeep).position.add(mesh.vertex(vRemove).position).mul(0.5);
        mesh.vertex(vKeep).position = mid;
        java.util.List<Face> newFaces = new java.util.ArrayList<>();
        for (Face f : mesh.faces()) {
            int[] nv = new int[f.verts.length];
            for (int i=0;i<f.verts.length;i++) nv[i] = (f.verts[i] == vRemove) ? vKeep : f.verts[i];
            // remove degenerate
            java.util.List<Integer> clean = new java.util.ArrayList<>();
            for (int i=0;i<nv.length;i++) {
                int cur = nv[i], next = nv[(i+1)%nv.length];
                if (cur != next) clean.add(cur);
            }
            // remove consecutive duplicates and overall duplicates causing <3
            java.util.LinkedHashSet<Integer> uniq = new java.util.LinkedHashSet<>();
            for (int id : clean) uniq.add(id);
            if (uniq.size() >= 3) {
                int[] arr = new int[clean.size()]; for (int i=0;i<clean.size();i++) arr[i]=clean.get(i);
                // ensure not all same / valid
                boolean ok = true;
                for (int i=0;i<arr.length;i++) for (int j=i+1;j<arr.length;j++) if (arr[i]==arr[j]) { ok=false; break; }
                if (ok) {
                    // skip near-zero-area collapsed faces
                    com.threedjava.math.Vec3 area = com.threedjava.math.Vec3.ZERO;
                    com.threedjava.math.Vec3 p0 = mesh.vertex(arr[0]).position;
                    for (int i=1;i<arr.length-1;i++) {
                        area = area.add(mesh.vertex(arr[i]).position.sub(p0).cross(mesh.vertex(arr[i+1]).position.sub(p0)));
                    }
                    if (area.length() > 1e-10) newFaces.add(new Face(f.id, arr));
                }
            }
        }
        mesh.faces().clear(); mesh.faces().addAll(newFaces);
        mesh.rebuild();
    }

    private static boolean pointInTri(com.threedjava.math.Vec3 p, com.threedjava.math.Vec3 a, com.threedjava.math.Vec3 b, com.threedjava.math.Vec3 c) {
        com.threedjava.math.Vec3 v0=c.sub(a), v1=b.sub(a), v2=p.sub(a);
        double dot00=v0.dot(v0), dot01=v0.dot(v1), dot02=v0.dot(v2), dot11=v1.dot(v1), dot12=v1.dot(v2);
        double denom = dot00*dot11 - dot01*dot01;
        if (Math.abs(denom) < 1e-12) return false;
        double inv = 1.0/denom;
        double u = (dot11*dot02 - dot01*dot12)*inv;
        double v = (dot00*dot12 - dot01*dot02)*inv;
        return u >= -1e-6 && v >= -1e-6 && (u+v) <= 1+1e-6;
    }

    private static com.threedjava.math.Vec3 segPlaneIntersect(com.threedjava.math.Vec3 a, com.threedjava.math.Vec3 b, com.threedjava.math.Vec3 p0, com.threedjava.math.Vec3 n) {
        double da = n.dot(a.sub(p0));
        double db = n.dot(b.sub(p0));
        if ((da > 1e-8 && db > 1e-8) || (da < -1e-8 && db < -1e-8)) return null;
        double denom = da - db;
        if (Math.abs(denom) < 1e-12) return null;
        double t = da / denom;
        if (t < -1e-6 || t > 1+1e-6) return null;
        return a.add(b.sub(a).mul(t));
    }

    private static void splitTriByPoints(Mesh mesh, int[] tri, java.util.List<com.threedjava.math.Vec3> points, java.util.List<int[]> out, int maxFaces) {
        if (tri == null || tri.length < 3) return;
        if (points == null || points.isEmpty() || out.size() > maxFaces) { out.add(tri.clone()); return; }
        // start with current polygon and split by line through each pair/point using plane cuts
        java.util.List<int[]> polys = new java.util.ArrayList<>();
        polys.add(tri.clone());
        // insert points by splitting edges where point lies
        for (com.threedjava.math.Vec3 p : points) {
            java.util.List<int[]> next = new java.util.ArrayList<>();
            boolean inserted = false;
            for (int[] poly : polys) {
                if (inserted) { next.add(poly); continue; }
                boolean did = false;
                // if point already a vertex, skip
                for (int vi : poly) if (mesh.vertex(vi).position.sub(p).length() <= 1e-6) { did = true; inserted = true; break; }
                if (did) { next.add(poly); continue; }
                // try insert on an edge
                for (int i=0;i<poly.length;i++) {
                    int ai=poly[i], bi=poly[(i+1)%poly.length];
                    com.threedjava.math.Vec3 pa=mesh.vertex(ai).position, pb=mesh.vertex(bi).position;
                    com.threedjava.math.Vec3 ab=pb.sub(pa);
                    double ab2=ab.dot(ab);
                    if (ab2 < 1e-12) continue;
                    double t = p.sub(pa).dot(ab) / ab2;
                    if (t < 1e-5 || t > 1-1e-5) continue;
                    com.threedjava.math.Vec3 proj = pa.add(ab.mul(t));
                    if (proj.sub(p).length() > 1e-5) continue;
                    int pi = mesh.addVertex(p.x,p.y,p.z);
                    int[] n1 = new int[i+2];
                    for(int k=0;k<=i;k++) n1[k]=poly[k]; n1[i+1]=pi;
                    int rem = poly.length - (i+1);
                    int[] n2 = new int[rem+1]; n2[0]=pi; for(int k=0;k<rem;k++) n2[k+1]=poly[i+1+k];
                    if (n1.length>=3) next.add(n1);
                    if (n2.length>=3) next.add(n2);
                    inserted=true; did=true; break;
                }
                if (!did) next.add(poly);
            }
            polys = next;
        }
        // if two points inserted, ensure an edge splits polygon along them
        if (points.size() >= 2) {
            com.threedjava.math.Vec3 pA = points.get(0), pB = points.get(1);
            java.util.List<int[]> next2 = new java.util.ArrayList<>();
            for (int[] poly : polys) {
                int ia=-1, ib=-1;
                for (int i=0;i<poly.length;i++) {
                    com.threedjava.math.Vec3 pv = mesh.vertex(poly[i]).position;
                    if (ia<0 && pv.sub(pA).length()<=1e-5) ia=i;
                    if (ib<0 && pv.sub(pB).length()<=1e-5) ib=i;
                }
                if (ia>=0 && ib>=0 && ia!=ib && Math.abs(ia-ib)!=1 && !(ia==0&&ib==poly.length-1) && !(ib==0&&ia==poly.length-1)) {
                    // split polygon along chord ia-ib
                    java.util.ArrayList<Integer> aList=new java.util.ArrayList<>(), bList=new java.util.ArrayList<>();
                    int i=ia; while(true){ aList.add(poly[i]); if(i==ib) break; i=(i+1)%poly.length; }
                    i=ib; while(true){ bList.add(poly[i]); if(i==ia) break; i=(i+1)%poly.length; }
                    if (aList.size()>=3) next2.add(aList.stream().mapToInt(Integer::intValue).toArray());
                    if (bList.size()>=3) next2.add(bList.stream().mapToInt(Integer::intValue).toArray());
                } else {
                    next2.add(poly);
                }
            }
            polys = next2;
        }
        // triangulate resulting polys
        for (int[] poly : polys) {
            if (poly==null || poly.length<3) continue;
            if (poly.length==3) { out.add(poly); continue; }
            for (int i=1;i<poly.length-1;i++) {
                out.add(new int[]{poly[0], poly[i], poly[i+1]});
                if (out.size()>maxFaces) return;
            }
        }
    }

    private static void splitIntersectingPairs(Mesh mesh, Mesh cutter, int maxFaces) {
        if (mesh == null || cutter == null) return;
        mesh.rebuild(); cutter.rebuild();
        java.util.ArrayList<int[]> cutterTris = new java.util.ArrayList<>();
        java.util.ArrayList<com.threedjava.math.Vec3[]> cutterPlanes = new java.util.ArrayList<>();
        java.util.ArrayList<double[]> cutterBounds = new java.util.ArrayList<>();
        for (Face cf : cutter.faces()) {
            if (cf.verts == null || cf.verts.length < 3) continue;
            for (int i=1;i<cf.verts.length-1;i++) {
                int[] tri = new int[]{cf.verts[0], cf.verts[i], cf.verts[i+1]};
                com.threedjava.math.Vec3 a=cutter.vertex(tri[0]).position, b=cutter.vertex(tri[1]).position, c=cutter.vertex(tri[2]).position;
                com.threedjava.math.Vec3 n=b.sub(a).cross(c.sub(a));
                double len=n.length(); if (len < 1e-12) continue; n=n.mul(1.0/len);
                double minX=Math.min(a.x,Math.min(b.x,c.x)), minY=Math.min(a.y,Math.min(b.y,c.y)), minZ=Math.min(a.z,Math.min(b.z,c.z));
                double maxX=Math.max(a.x,Math.max(b.x,c.x)), maxY=Math.max(a.y,Math.max(b.y,c.y)), maxZ=Math.max(a.z,Math.max(b.z,c.z));
                double eps=1e-6;
                cutterTris.add(tri);
                cutterPlanes.add(new com.threedjava.math.Vec3[]{a,n,a,b,c});
                cutterBounds.add(new double[]{minX-eps,minY-eps,minZ-eps,maxX+eps,maxY+eps,maxZ+eps});
            }
        }
        java.util.ArrayList<int[]> outFaces = new java.util.ArrayList<>();
        for (Face f : mesh.faces()) {
            if (outFaces.size() > maxFaces) { outFaces.add(f.verts.clone()); continue; }
            int[] tri = f.verts.clone();
            if (tri.length != 3) { outFaces.add(tri); continue; }
            com.threedjava.math.Vec3 ta=mesh.vertex(tri[0]).position, tb=mesh.vertex(tri[1]).position, tc=mesh.vertex(tri[2]).position;
            double fminX=Math.min(ta.x,Math.min(tb.x,tc.x)), fminY=Math.min(ta.y,Math.min(tb.y,tc.y)), fminZ=Math.min(ta.z,Math.min(tb.z,tc.z));
            double fmaxX=Math.max(ta.x,Math.max(tb.x,tc.x)), fmaxY=Math.max(ta.y,Math.max(tb.y,tc.y)), fmaxZ=Math.max(ta.z,Math.max(tb.z,tc.z));
            java.util.ArrayList<com.threedjava.math.Vec3> pts = new java.util.ArrayList<>();
            for (int ci=0; ci<cutterTris.size() && pts.size() < 4; ci++) {
                double[] bb = cutterBounds.get(ci);
                if (fmaxX < bb[0] || fminX > bb[3] || fmaxY < bb[1] || fminY > bb[4] || fmaxZ < bb[2] || fminZ > bb[5]) continue;
                com.threedjava.math.Vec3[] cp = cutterPlanes.get(ci);
                com.threedjava.math.Vec3 p0=cp[0], n=cp[1], ca=cp[2], cb=cp[3], cc=cp[4];
                // target straddles cutter plane?
                double d0=n.dot(ta.sub(p0)), d1=n.dot(tb.sub(p0)), d2=n.dot(tc.sub(p0));
                boolean hasPos=(d0>1e-6||d1>1e-6||d2>1e-6), hasNeg=(d0<-1e-6||d1<-1e-6||d2<-1e-6);
                if (!(hasPos && hasNeg)) continue;
                // cutter straddles target plane?
                com.threedjava.math.Vec3 tn = tb.sub(ta).cross(tc.sub(ta));
                double tlen=tn.length(); if (tlen < 1e-12) continue; tn = tn.mul(1.0/tlen);
                double da=tn.dot(ca.sub(ta)), dbb=tn.dot(cb.sub(ta)), dc=tn.dot(cc.sub(ta));
                boolean cPos=(da>1e-6||dbb>1e-6||dc>1e-6), cNeg=(da<-1e-6||dbb<-1e-6||dc<-1e-6);
                if (!(cPos && cNeg)) continue;
                // collect intersection points: target edges vs cutter tri, cutter edges vs target tri
                com.threedjava.math.Vec3[] tv = {ta,tb,tc};
                com.threedjava.math.Vec3[] cv = {ca,cb,cc};
                for (int e=0;e<3;e++) {
                    com.threedjava.math.Vec3 ip = segPlaneIntersect(tv[e], tv[(e+1)%3], p0, n);
                    if (ip != null && pointInTri(ip, ca,cb,cc)) pts.add(ip);
                }
                for (int e=0;e<3;e++) {
                    com.threedjava.math.Vec3 ip = segPlaneIntersect(cv[e], cv[(e+1)%3], ta, tn);
                    if (ip != null && pointInTri(ip, ta,tb,tc)) pts.add(ip);
                }
            }
            // dedupe points
            java.util.ArrayList<com.threedjava.math.Vec3> uniq = new java.util.ArrayList<>();
            for (com.threedjava.math.Vec3 p : pts) {
                boolean dup=false; for (com.threedjava.math.Vec3 q:uniq) if (p.sub(q).length()<=1e-5) { dup=true; break; }
                if (!dup) uniq.add(p);
            }
            if (uniq.size() >= 2) {
                if (uniq.size() > 2) uniq = new java.util.ArrayList<>(uniq.subList(0,2));
                splitTriByPoints(mesh, tri, uniq, outFaces, maxFaces);
            } else if (uniq.size() == 1) {
                splitTriByPoints(mesh, tri, uniq, outFaces, maxFaces);
            } else {
                outFaces.add(tri);
            }
        }
        mesh.clearFaces();
        for (int[] f : outFaces) {
            if (f==null || f.length<3) continue;
            boolean bad=false; for(int i=0;i<f.length;i++) for(int j=i+1;j<f.length;j++) if(f[i]==f[j]) { bad=true; break; }
            if (!bad) { try { mesh.addFace(f); } catch (Exception ignored) {} }
        }
        mergeVerticesByDistance(mesh, 1e-6);
        cleanDegenerate(mesh);
        mesh.rebuild();
    }

    private static void splitMeshByPlanes(Mesh mesh, Mesh cutter, int maxFaces) {
        if (mesh == null || cutter == null) return;
        mesh.rebuild(); cutter.rebuild();
        // collect cutter triangles (plane + bounds + vertex positions for straddle test)
        java.util.ArrayList<com.threedjava.math.Vec3[]> planes = new java.util.ArrayList<>(); // [p0,n,a,b,c]
        java.util.ArrayList<double[]> planeBounds = new java.util.ArrayList<>();
        for (Face cf : cutter.faces()) {
            if (cf.verts == null || cf.verts.length < 3) continue;
            // triangulate fan for cutter face
            for (int i = 1; i < cf.verts.length - 1; i++) {
                com.threedjava.math.Vec3 a = cutter.vertex(cf.verts[0]).position;
                com.threedjava.math.Vec3 b = cutter.vertex(cf.verts[i]).position;
                com.threedjava.math.Vec3 c = cutter.vertex(cf.verts[i + 1]).position;
                com.threedjava.math.Vec3 n = b.sub(a).cross(c.sub(a));
                double len = n.length();
                if (len < 1e-12) continue;
                n = n.mul(1.0 / len);
                planes.add(new com.threedjava.math.Vec3[]{a, n, a, b, c});
                double minX=Math.min(a.x, Math.min(b.x, c.x)), minY=Math.min(a.y, Math.min(b.y, c.y)), minZ=Math.min(a.z, Math.min(b.z, c.z));
                double maxX=Math.max(a.x, Math.max(b.x, c.x)), maxY=Math.max(a.y, Math.max(b.y, c.y)), maxZ=Math.max(a.z, Math.max(b.z, c.z));
                double eps = 1e-6;
                planeBounds.add(new double[]{minX-eps,minY-eps,minZ-eps,maxX+eps,maxY+eps,maxZ+eps});
            }
        }
        java.util.List<int[]> faces = new java.util.ArrayList<>();
        for (Face f : mesh.faces()) faces.add(f.verts.clone());
        for (int pi = 0; pi < planes.size(); pi++) {
            if (faces.size() > maxFaces) break;
            java.util.List<int[]> next = new java.util.ArrayList<>(faces.size() + 4);
            com.threedjava.math.Vec3[] plane = planes.get(pi);
            double[] bb = planeBounds.get(pi);
            com.threedjava.math.Vec3 p0 = plane[0];
            com.threedjava.math.Vec3 n = plane[1];
            com.threedjava.math.Vec3 ca = plane[2], cb = plane[3], cc = plane[4];
            for (int[] v : faces) {
                if (v == null || v.length < 3) continue;
                // AABB overlap check (skip cutter tris far away)
                double fminX=Double.POSITIVE_INFINITY,fminY=Double.POSITIVE_INFINITY,fminZ=Double.POSITIVE_INFINITY;
                double fmaxX=Double.NEGATIVE_INFINITY,fmaxY=Double.NEGATIVE_INFINITY,fmaxZ=Double.NEGATIVE_INFINITY;
                for (int vi : v) { com.threedjava.math.Vec3 p=mesh.vertex(vi).position; if(p.x<fminX)fminX=p.x; if(p.y<fminY)fminY=p.y; if(p.z<fminZ)fminZ=p.z; if(p.x>fmaxX)fmaxX=p.x; if(p.y>fmaxY)fmaxY=p.y; if(p.z>fmaxZ)fmaxZ=p.z; }
                if (fmaxX < bb[0] || fminX > bb[3] || fmaxY < bb[1] || fminY > bb[4] || fmaxZ < bb[2] || fminZ > bb[5]) { next.add(v); continue; }

                // split test: target face must straddle cutter plane
                double[] d = new double[v.length];
                boolean hasPos=false, hasNeg=false;
                for (int i=0;i<v.length;i++) { d[i] = n.dot(mesh.vertex(v[i]).position.sub(p0)); if (d[i]>1e-6) hasPos=true; if (d[i]<-1e-6) hasNeg=true; }
                if (!(hasPos && hasNeg)) { next.add(v); continue; }

                // conservative tri-tri filter: cutter triangle must also straddle target face plane
                com.threedjava.math.Vec3 ta = mesh.vertex(v[0]).position;
                com.threedjava.math.Vec3 tbp = mesh.vertex(v[Math.min(1, v.length-1)]).position;
                com.threedjava.math.Vec3 tcp = mesh.vertex(v[Math.min(2, v.length-1)]).position;
                com.threedjava.math.Vec3 tn = tbp.sub(ta).cross(tcp.sub(ta));
                if (tn.length() < 1e-12) { next.add(v); continue; }
                tn = tn.normalized();
                double da = tn.dot(ca.sub(ta)), dbb = tn.dot(cb.sub(ta)), dc = tn.dot(cc.sub(ta));
                boolean cPos = (da > 1e-6) || (dbb > 1e-6) || (dc > 1e-6);
                boolean cNeg = (da < -1e-6) || (dbb < -1e-6) || (dc < -1e-6);
                if (!(cPos && cNeg)) { next.add(v); continue; }

                java.util.ArrayList<Integer> outPos = new java.util.ArrayList<>();
                java.util.ArrayList<Integer> outNeg = new java.util.ArrayList<>();
                for (int i=0;i<v.length;i++) {
                    int ai = v[i], bi = v[(i+1)%v.length];
                    double dai=d[i], dbi=d[(i+1)%v.length];
                    boolean aPos = dai >= -1e-6, aNeg = dai <= 1e-6;
                    if (aPos) outPos.add(ai);
                    if (aNeg) outNeg.add(ai);
                    if ((dai > 1e-6 && dbi < -1e-6) || (dai < -1e-6 && dbi > 1e-6)) {
                        double t = dai / (dai - dbi);
                        com.threedjava.math.Vec3 pa = mesh.vertex(ai).position;
                        com.threedjava.math.Vec3 pb = mesh.vertex(bi).position;
                        com.threedjava.math.Vec3 ip = pa.add(pb.sub(pa).mul(t));
                        int newVi = mesh.addVertex(ip.x, ip.y, ip.z);
                        outPos.add(newVi);
                        outNeg.add(newVi);
                    }
                }
                if (outPos.size() >= 3) next.add(outPos.stream().mapToInt(Integer::intValue).toArray());
                if (outNeg.size() >= 3) next.add(outNeg.stream().mapToInt(Integer::intValue).toArray());
                if (outPos.size() < 3 && outNeg.size() < 3) next.add(v);
            }
            faces = next;
        }
        mesh.clearFaces();
        for (int[] f : faces) {
            if (f == null || f.length < 3) continue;
            boolean bad=false; for(int i=0;i<f.length;i++) for(int j=i+1;j<f.length;j++) if(f[i]==f[j]) { bad=true; break; }
            if (!bad) {
                try { mesh.addFace(f); } catch (Exception ignored) {}
            }
        }
        mergeVerticesByDistance(mesh, 1e-6);
        cleanDegenerate(mesh);
        mesh.rebuild();
    }

    public enum BooleanOp { UNION, DIFFERENCE, INTERSECT }

    /** Naive boolean MVP (centroid classification, closed meshes). Not a full CSG kernel. */
    public static Mesh booleanOp(Mesh a, Mesh b, BooleanOp op) {
        if (a == null || b == null || op == null) throw new IllegalArgumentException("boolean args");
        final Mesh[] taRef = { a.copy() };
        final Mesh[] tbRef = { b.copy() };
        taRef[0].rebuild(); tbRef[0].rebuild();
        if (taRef[0].faceCount() == 0) return op == BooleanOp.UNION ? tbRef[0] : taRef[0].copy();
        if (tbRef[0].faceCount() == 0) return taRef[0].copy();
        triangulate(taRef[0]); triangulate(tbRef[0]);
        mergeVerticesByDistance(taRef[0], 1e-8);
        mergeVerticesByDistance(tbRef[0], 1e-8);
        cleanDegenerate(taRef[0]); cleanDegenerate(tbRef[0]);
        // disjoint fast path
        com.threedjava.math.Bounds ba = taRef[0].bounds();
        com.threedjava.math.Bounds bb = tbRef[0].bounds();
        boolean overlaps = ba.max().x >= bb.min().x - 1e-9 && ba.min().x <= bb.max().x + 1e-9
                && ba.max().y >= bb.min().y - 1e-9 && ba.min().y <= bb.max().y + 1e-9
                && ba.max().z >= bb.min().z - 1e-9 && ba.min().z <= bb.max().z + 1e-9;
        if (!overlaps) {
            if (op == BooleanOp.UNION) {
                Mesh merged = taRef[0].copy();
                int base = merged.vertexCount();
                for (int i = 0; i < tbRef[0].vertexCount(); i++) { com.threedjava.mesh.Vertex v = tbRef[0].vertex(i); merged.addVertex(v.position.x, v.position.y, v.position.z); com.threedjava.mesh.Vertex nv = merged.vertex(merged.vertexCount()-1); nv.u=v.u; nv.v=v.v; nv.normal=v.normal; }
                for (Face f : tbRef[0].faces()) { int[] ids = new int[f.verts.length]; for (int i=0;i<f.verts.length;i++) ids[i]=base+f.verts[i]; merged.addFace(ids); }
                merged.rebuild(); return merged;
            } else if (op == BooleanOp.DIFFERENCE) {
                return taRef[0].copy();
            } else {
                return new Mesh(); // INTERSECT
            }
        }
        // MVP face-split pass: intersection-segment split (conservative) + plane-split fallback
        int maxFaces = 4000;
        if (taRef[0].faceCount() * tbRef[0].faceCount() <= 20000) {
            Mesh taBackup = taRef[0].copy();
            Mesh tbBackup = tbRef[0].copy();
            try {
                splitIntersectingPairs(taRef[0], tbRef[0], maxFaces);
                splitIntersectingPairs(tbRef[0], taRef[0], maxFaces);
                // light plane-split pass to catch remaining straddlers
                splitMeshByPlanes(taRef[0], tbRef[0], maxFaces);
                splitMeshByPlanes(tbRef[0], taRef[0], maxFaces);
                triangulate(taRef[0]); triangulate(tbRef[0]);
            } catch (Exception ex) {
                // safe-fail: fall back to unsplit copies
                taRef[0] = taBackup;
                tbRef[0] = tbBackup;
            }
        }
        Mesh out = new Mesh();
        java.util.function.BiConsumer<Mesh,Boolean> appendA = (src, invert) -> {
            for (Face f : src.faces()) {
                if (faceArea(src, f) < 1e-10) continue;
                com.threedjava.math.Vec3 c = faceCenter(src, f);
                PointClass cls = classifyPoint(c, tbRef[0]);
                boolean keep = switch (op) {
                    case UNION -> (cls == PointClass.OUTSIDE || cls == PointClass.ON_SURFACE);
                    case DIFFERENCE -> (cls == PointClass.OUTSIDE);
                    case INTERSECT -> (cls == PointClass.INSIDE || cls == PointClass.ON_SURFACE);
                };
                if (!keep) continue;
                int base = out.vertexCount();
                for (int vi : f.verts) {
                    Vertex v = src.vertex(vi);
                    out.addVertex(v.position.x, v.position.y, v.position.z);
                    Vertex nv = out.vertex(out.vertexCount()-1); nv.u=v.u; nv.v=v.v; nv.normal = invert ? v.normal.mul(-1) : v.normal;
                }
                if (invert) {
                    int[] rev = new int[f.verts.length]; for (int i=0;i<f.verts.length;i++) rev[i]=base + (f.verts.length-1-i);
                    out.addFace(rev);
                } else {
                    int[] ids = new int[f.verts.length]; for (int i=0;i<f.verts.length;i++) ids[i]=base+i; out.addFace(ids);
                }
            }
        };
        java.util.function.BiConsumer<Mesh,Boolean> appendB = (src, invert) -> {
            for (Face f : src.faces()) {
                if (faceArea(src, f) < 1e-10) continue;
                com.threedjava.math.Vec3 c = faceCenter(src, f);
                PointClass cls = classifyPoint(c, taRef[0]);
                boolean keep = switch (op) {
                    case UNION -> (cls == PointClass.OUTSIDE); // drop ON_SURFACE to avoid coplanar duplicates
                    case DIFFERENCE -> (cls == PointClass.INSIDE);
                    case INTERSECT -> (cls == PointClass.INSIDE);
                };
                if (!keep) continue;
                int base = out.vertexCount();
                for (int vi : f.verts) {
                    Vertex v = src.vertex(vi);
                    out.addVertex(v.position.x, v.position.y, v.position.z);
                    Vertex nv = out.vertex(out.vertexCount()-1); nv.u=v.u; nv.v=v.v; nv.normal = invert ? v.normal.mul(-1) : v.normal;
                }
                if (invert) {
                    int[] rev = new int[f.verts.length]; for (int i=0;i<f.verts.length;i++) rev[i]=base + (f.verts.length-1-i);
                    out.addFace(rev);
                } else {
                    int[] ids = new int[f.verts.length]; for (int i=0;i<f.verts.length;i++) ids[i]=base+i; out.addFace(ids);
                }
            }
        };
        appendA.accept(taRef[0], false);
        appendB.accept(tbRef[0], op == BooleanOp.DIFFERENCE);
        weldByDistance(out, 1e-8);
        cleanDegenerate(out);
        deleteLooseVertices(out);
        out.rebuild();
        return out;
    }

    private static com.threedjava.math.Vec3 faceCenter(Mesh m, Face f) {
        double x=0,y=0,z=0; for (int vi : f.verts) { com.threedjava.math.Vec3 p=m.vertex(vi).position; x+=p.x; y+=p.y; z+=p.z; }
        double n = Math.max(1, f.verts.length); return new com.threedjava.math.Vec3(x/n,y/n,z/n);
    }

    private static com.threedjava.math.Vec3 faceNormal(Mesh m, Face f) {
        if (f == null || f.verts == null || f.verts.length < 3) return new com.threedjava.math.Vec3(0,0,1);
        com.threedjava.math.Vec3 p0 = m.vertex(f.verts[0]).position;
        for (int i = 1; i < f.verts.length - 1; i++) {
            com.threedjava.math.Vec3 n = m.vertex(f.verts[i]).position.sub(p0).cross(m.vertex(f.verts[i + 1]).position.sub(p0));
            if (n.length() > 1e-12) return n.normalized();
        }
        return new com.threedjava.math.Vec3(0,0,1);
    }

    private static double faceArea(Mesh m, Face f) {
        if (f == null || f.verts == null || f.verts.length < 3) return 0;
        com.threedjava.math.Vec3 p0 = m.vertex(f.verts[0]).position;
        com.threedjava.math.Vec3 area = com.threedjava.math.Vec3.ZERO;
        for (int i = 1; i < f.verts.length - 1; i++) {
            area = area.add(m.vertex(f.verts[i]).position.sub(p0).cross(m.vertex(f.verts[i + 1]).position.sub(p0)));
        }
        return area.length() * 0.5;
    }

    private enum PointClass { INSIDE, OUTSIDE, ON_SURFACE }

    private static PointClass classifyPoint(com.threedjava.math.Vec3 p, Mesh mesh) {
        // ON_SURFACE if point lies on any triangle (coplanar/touching case)
        for (Face f : mesh.faces()) {
            if (f.verts.length < 3) continue;
            for (int i=1;i<f.verts.length-1;i++) {
                com.threedjava.math.Vec3 a=mesh.vertex(f.verts[0]).position;
                com.threedjava.math.Vec3 b=mesh.vertex(f.verts[i]).position;
                com.threedjava.math.Vec3 c=mesh.vertex(f.verts[i+1]).position;
                if (pointOnTriangle(p, a, b, c, 1e-6)) return PointClass.ON_SURFACE;
            }
        }
        return pointInsideMeshRay(p, mesh) ? PointClass.INSIDE : PointClass.OUTSIDE;
    }

    private static boolean pointOnTriangle(com.threedjava.math.Vec3 p, com.threedjava.math.Vec3 a, com.threedjava.math.Vec3 b, com.threedjava.math.Vec3 c, double eps) {
        com.threedjava.math.Vec3 n = b.sub(a).cross(c.sub(a));
        double nn = n.length();
        if (nn < 1e-12) return false;
        n = n.mul(1.0/nn);
        double dist = Math.abs(n.dot(p.sub(a)));
        if (dist > eps) return false;
        // project p onto plane and test barycentric
        com.threedjava.math.Vec3 pp = p.sub(n.mul(n.dot(p.sub(a))));
        return pointInTri(pp, a, b, c);
    }

    private static boolean pointInsideMesh(com.threedjava.math.Vec3 p, Mesh mesh) {
        return classifyPoint(p, mesh) == PointClass.INSIDE;
    }

    private static boolean pointInsideMeshRay(com.threedjava.math.Vec3 p, Mesh mesh) {
        // odd-even ray cast; use multiple oblique directions to reduce edge/vertex hit ambiguity.
        final com.threedjava.math.Vec3[] dirs = {
                new com.threedjava.math.Vec3(1.0, 0.123456789, 0.314159265).normalized(),
                new com.threedjava.math.Vec3(0.73, 1.0, 0.197531).normalized(),
                new com.threedjava.math.Vec3(0.41, 0.27, 1.0).normalized()
        };
        int insideVotes = 0;
        for (com.threedjava.math.Vec3 dir : dirs) {
            int hits = 0;
            boolean ambiguous = false;
            for (Face f : mesh.faces()) {
                if (f.verts.length < 3) continue;
                for (int i=1;i<f.verts.length-1;i++) {
                    com.threedjava.math.Vec3 a=mesh.vertex(f.verts[0]).position;
                    com.threedjava.math.Vec3 b=mesh.vertex(f.verts[i]).position;
                    com.threedjava.math.Vec3 c=mesh.vertex(f.verts[i+1]).position;
                    Double t = rayTriangle(p, dir, a,b,c);
                    if (t == null) continue;
                    if (t > 1e-8) {
                        if (isNearTriEdge(p.add(dir.mul(t)), a, b, c)) { ambiguous = true; break; }
                        hits++;
                    } else if (t > -1e-8) {
                        ambiguous = true; break;
                    }
                }
                if (ambiguous) break;
            }
            if (!ambiguous && (hits % 2) == 1) insideVotes++;
        }
        if (insideVotes >= 2) return true;
        if (insideVotes == 0) {
            int unambiguousOutside = 0;
            for (com.threedjava.math.Vec3 dir : dirs) {
                int hits = 0; boolean ambiguous = false;
                for (Face f : mesh.faces()) {
                    if (f.verts.length < 3) continue;
                    for (int i=1;i<f.verts.length-1;i++) {
                        com.threedjava.math.Vec3 a=mesh.vertex(f.verts[0]).position;
                        com.threedjava.math.Vec3 b=mesh.vertex(f.verts[i]).position;
                        com.threedjava.math.Vec3 c=mesh.vertex(f.verts[i+1]).position;
                        Double t = rayTriangle(p, dir, a,b,c);
                        if (t == null) continue;
                        if (t > 1e-8) { if (isNearTriEdge(p.add(dir.mul(t)), a,b,c)) { ambiguous=true; break; } hits++; }
                        else if (t > -1e-8) { ambiguous=true; break; }
                    }
                    if (ambiguous) break;
                }
                if (!ambiguous && (hits % 2) == 0) unambiguousOutside++;
            }
            if (unambiguousOutside >= 2) return false;
            com.threedjava.math.Vec3 dir = dirs[0];
            int hits = 0;
            for (Face f : mesh.faces()) {
                if (f.verts.length < 3) continue;
                for (int i=1;i<f.verts.length-1;i++) {
                    com.threedjava.math.Vec3 a=mesh.vertex(f.verts[0]).position;
                    com.threedjava.math.Vec3 b=mesh.vertex(f.verts[i]).position;
                    com.threedjava.math.Vec3 c=mesh.vertex(f.verts[i+1]).position;
                    Double t = rayTriangle(p, dir, a,b,c);
                    if (t != null && t > 1e-8) hits++;
                }
            }
            return (hits % 2) == 1;
        }
        return true;
    }

    private static boolean isNearTriEdge(com.threedjava.math.Vec3 p, com.threedjava.math.Vec3 a, com.threedjava.math.Vec3 b, com.threedjava.math.Vec3 c) {
        double eps = 1e-6;
        return distPointSeg(p,a,b) < eps || distPointSeg(p,b,c) < eps || distPointSeg(p,c,a) < eps;
    }

    private static double distPointSeg(com.threedjava.math.Vec3 p, com.threedjava.math.Vec3 a, com.threedjava.math.Vec3 b) {
        com.threedjava.math.Vec3 ab = b.sub(a);
        double ab2 = ab.dot(ab);
        if (ab2 < 1e-18) return p.sub(a).length();
        double t = Math.max(0, Math.min(1, p.sub(a).dot(ab) / ab2));
        return p.sub(a.add(ab.mul(t))).length();
    }

    private static Double rayTriangle(com.threedjava.math.Vec3 orig, com.threedjava.math.Vec3 dir, com.threedjava.math.Vec3 a, com.threedjava.math.Vec3 b, com.threedjava.math.Vec3 c) {
        com.threedjava.math.Vec3 e1=b.sub(a), e2=c.sub(a);
        com.threedjava.math.Vec3 h = dir.cross(e2);
        double det = e1.dot(h);
        if (Math.abs(det) < 1e-10) return null;
        double inv = 1.0/det;
        com.threedjava.math.Vec3 s = orig.sub(a);
        double u = inv * s.dot(h);
        if (u < -1e-8 || u > 1+1e-8) return null;
        com.threedjava.math.Vec3 q = s.cross(e1);
        double v = inv * dir.dot(q);
        if (v < -1e-8 || u+v > 1+1e-8) return null;
        double t = inv * e2.dot(q);
        return t;
    }

    /** Merge vertices closer than epsilon (remove doubles). */
    public static int weldByDistance(Mesh mesh, double epsilon) {
        if (mesh == null) return 0;
        mesh.rebuild();
        double eps2 = epsilon * epsilon;
        int n = mesh.vertexCount();
        int[] map = new int[n];
        for (int i=0;i<n;i++) map[i] = i;
        for (int i=0;i<n;i++) {
            if (map[i] != i) continue;
            com.threedjava.math.Vec3 pi = mesh.vertex(i).position;
            for (int j=i+1;j<n;j++) {
                if (map[j] != j) continue;
                com.threedjava.math.Vec3 d = mesh.vertex(j).position.sub(pi);
                if (d.x*d.x + d.y*d.y + d.z*d.z <= eps2) map[j] = i;
            }
        }
        // compact
        java.util.Map<Integer,Integer> remap = new java.util.HashMap<>();
        java.util.List<Vertex> kept = new java.util.ArrayList<>();
        for (int i=0;i<n;i++) {
            int root = map[i];
            if (!remap.containsKey(root)) { remap.put(root, kept.size()); kept.add(mesh.vertex(root).copy()); }
            remap.put(i, remap.get(root));
        }
        if (kept.size() == n) return 0;
        mesh.vertices().clear();
        for (Vertex src : kept) {
            mesh.addVertex(src.position.x, src.position.y, src.position.z);
            Vertex nv = mesh.vertex(mesh.vertexCount()-1);
            nv.normal = src.normal; nv.selected = src.selected; nv.u = src.u; nv.v = src.v;
        }
        java.util.List<Face> newFaces = new java.util.ArrayList<>();
        for (Face f : mesh.faces()) {
            int[] nv = new int[f.verts.length];
            for (int i=0;i<f.verts.length;i++) nv[i] = remap.getOrDefault(f.verts[i], f.verts[i]);
            // skip degenerate
            boolean bad = false;
            for (int i=0;i<nv.length;i++) for (int j=i+1;j<nv.length;j++) if (nv[i]==nv[j]) { bad=true; break; }
            if (!bad) newFaces.add(new Face(f.id, nv));
        }
        mesh.faces().clear(); mesh.faces().addAll(newFaces);
        mesh.rebuild();
        return n - kept.size();
    }

    /** Remove degenerate faces (too few unique verts, zero area, NaN coords). */
    public static int cleanDegenerate(Mesh mesh) {
        if (mesh == null) return 0;
        mesh.rebuild();
        int before = mesh.faceCount();
        java.util.List<Face> keep = new java.util.ArrayList<>();
        for (Face f : mesh.faces()) {
            if (f.verts.length < 3) continue;
            boolean bad = false;
            java.util.HashSet<Integer> seen = new java.util.HashSet<>();
            for (int vid : f.verts) {
                if (vid < 0 || vid >= mesh.vertexCount() || !seen.add(vid)) { bad = true; break; }
                com.threedjava.math.Vec3 p = mesh.vertex(vid).position;
                if (Double.isNaN(p.x) || Double.isNaN(p.y) || Double.isNaN(p.z) || Double.isInfinite(p.x) || Double.isInfinite(p.y) || Double.isInfinite(p.z)) { bad = true; break; }
            }
            if (bad) continue;
            // zero-area check (triangle fan)
            double area2 = 0.0;
            for (int i=1;i<f.verts.length-1;i++) {
                com.threedjava.math.Vec3 a=mesh.vertex(f.verts[0]).position;
                com.threedjava.math.Vec3 b=mesh.vertex(f.verts[i]).position;
                com.threedjava.math.Vec3 c=mesh.vertex(f.verts[i+1]).position;
                area2 += b.sub(a).cross(c.sub(a)).length();
            }
            if (area2 < 1e-12) continue;
            keep.add(f);
        }
        mesh.faces().clear(); mesh.faces().addAll(keep);
        mesh.rebuild();
        return before - mesh.faceCount();
    }

    /** Remove vertices not referenced by any face. */
    public static int deleteLooseVertices(Mesh mesh) {
        boolean[] used = new boolean[mesh.vertexCount()];
        for (Face f : mesh.faces()) for (int vid : f.verts) if (vid >= 0 && vid < used.length) used[vid] = true;
        java.util.Map<Integer,Integer> remap = new java.util.HashMap<>();
        java.util.List<Vertex> kept = new java.util.ArrayList<>();
        for (int i=0;i<mesh.vertexCount();i++) {
            if (used[i]) { remap.put(i, kept.size()); kept.add(mesh.vertex(i).copy()); }
        }
        int removed = mesh.vertexCount() - kept.size();
        if (removed == 0) return 0;
        mesh.vertices().clear();
        // re-add with new ids
        for (int i=0;i<kept.size();i++) {
            Vertex src = kept.get(i);
            mesh.addVertex(src.position.x, src.position.y, src.position.z);
            Vertex nv = mesh.vertex(mesh.vertexCount()-1);
            nv.normal = src.normal; nv.selected = src.selected; nv.u = src.u; nv.v = src.v;
        }
        java.util.List<Face> newFaces = new java.util.ArrayList<>();
        for (Face f : mesh.faces()) {
            int[] n = new int[f.verts.length]; boolean ok = true;
            for (int i=0;i<f.verts.length;i++) { Integer m = remap.get(f.verts[i]); if (m==null) { ok=false; break; } n[i]=m; }
            if (ok) newFaces.add(new Face(f.id, n));
        }
        mesh.faces().clear(); mesh.faces().addAll(newFaces);
        mesh.rebuild();
        return removed;
    }

    /** Assign simple box/cube UVs (dominant normal axis). */
    public static void uvProjectBox(Mesh mesh, double scale) {
        double s = scale == 0 ? 1.0 : scale;
        for (Vertex v : mesh.vertices()) {
            double ax = Math.abs(v.normal.x), ay = Math.abs(v.normal.y), az = Math.abs(v.normal.z);
            if (ax >= ay && ax >= az) { v.u = v.position.z / s; v.v = v.position.y / s; }
            else if (ay >= ax && ay >= az) { v.u = v.position.x / s; v.v = v.position.z / s; }
            else { v.u = v.position.x / s; v.v = v.position.y / s; }
        }
    }

    /** Create a face from selected vertices (3+). Order = selection order by vertex index (MVP). */
    public static boolean makeFaceFromSelected(Mesh mesh) {
        java.util.List<Integer> ids = new java.util.ArrayList<>();
        for (Vertex v : mesh.vertices()) if (v.selected) ids.add(v.id);
        if (ids.size() < 3) return false;
        int[] face = new int[ids.size()];
        for (int i = 0; i < ids.size(); i++) face[i] = ids.get(i);
        mesh.addFace(face);
        mesh.rebuild();
        return true;
    }

    /** Simple solidify: duplicate surface offset along normals and connect side faces. */
    public static void solidify(Mesh mesh, double thickness) {
        if (mesh == null || Double.isNaN(thickness) || Math.abs(thickness) < 1e-9) return;
        mesh.rebuild();
        int baseCount = mesh.vertexCount();
        java.util.List<Vertex> originals = new java.util.ArrayList<>(mesh.vertices());
        java.util.List<Face> oldFaces = new java.util.ArrayList<>(mesh.faces());
        java.util.List<int[]> boundaryEdges = new java.util.ArrayList<>();
        for (Edge e : mesh.edges()) if (e.f1 < 0) boundaryEdges.add(new int[]{e.a, e.b});
        // add inner vertices
        for (Vertex v : originals) {
            com.threedjava.math.Vec3 p = v.position.add(v.normal.mul(-thickness));
            mesh.addVertex(p.x, p.y, p.z);
            Vertex nv = mesh.vertex(mesh.vertexCount()-1);
            nv.u = v.u; nv.v = v.v; nv.normal = v.normal.mul(-1);
        }
        // inner faces (reversed)
        for (Face f : oldFaces) {
            int[] inner = new int[f.verts.length];
            for (int i=0;i<f.verts.length;i++) inner[i] = f.verts[f.verts.length-1-i] + baseCount;
            mesh.addFace(inner);
        }
        // side walls for boundary edges only (snapshot from before mutation)
        for (int[] e : boundaryEdges) {
            int a = e[0], b = e[1], b2 = b + baseCount, a2 = a + baseCount;
            mesh.addFace(a, b, b2, a2);
        }
        mesh.rebuild();
    }

    /** Slide selected vertices along their dominant connected edge (MVP edge/vertex slide). factor -1..1 */
    public static void edgeSlideSelected(Mesh mesh, double factor) {
        mesh.rebuild();
        java.util.Map<Integer, java.util.List<Integer>> adj = new java.util.HashMap<>();
        for (Edge e : mesh.edges()) {
            adj.computeIfAbsent(e.a, k -> new java.util.ArrayList<>()).add(e.b);
            adj.computeIfAbsent(e.b, k -> new java.util.ArrayList<>()).add(e.a);
        }
        for (Vertex v : mesh.vertices()) {
            if (!v.selected) continue;
            java.util.List<Integer> ns = adj.get(v.id);
            if (ns == null || ns.size() < 2) continue;
            // pick two opposite neighbors: farthest pair
            int bestA = ns.get(0), bestB = ns.get(1); double best = -1;
            for (int i=0;i<ns.size();i++) for (int j=i+1;j<ns.size();j++) {
                com.threedjava.math.Vec3 a=mesh.vertex(ns.get(i)).position, b=mesh.vertex(ns.get(j)).position;
                double d = a.sub(b).length(); d = d*d; if (d > best) { best=d; bestA=ns.get(i); bestB=ns.get(j); }
            }
            com.threedjava.math.Vec3 a = mesh.vertex(bestA).position;
            com.threedjava.math.Vec3 b = mesh.vertex(bestB).position;
            com.threedjava.math.Vec3 dir = b.sub(a);
            v.position = v.position.add(dir.mul(0.5 * factor));
        }
        mesh.rebuild();
    }

    /** Grow vertex/edge/face selection by one adjacency step. */
    public static void growSelection(Mesh mesh) {
        mesh.rebuild();
        java.util.Set<Integer> vsel = new java.util.HashSet<>();
        for (Vertex v : mesh.vertices()) if (v.selected) vsel.add(v.id);
        // grow via edges
        java.util.Set<Integer> add = new java.util.HashSet<>();
        for (Edge e : mesh.edges()) {
            if (vsel.contains(e.a)) add.add(e.b);
            if (vsel.contains(e.b)) add.add(e.a);
        }
        for (int id : add) mesh.vertex(id).selected = true;
        // edges/faces follow vertices
        for (Edge e : mesh.edges()) if (mesh.vertex(e.a).selected && mesh.vertex(e.b).selected) e.selected = true;
        for (Face f : mesh.faces()) { boolean all=true; for (int vid:f.verts) if(!mesh.vertex(vid).selected){all=false;break;} if(all) f.selected=true; }
    }

    /** Shrink selection by one adjacency step (deselect boundary of selection). */
    public static void shrinkSelection(Mesh mesh) {
        mesh.rebuild();
        java.util.Set<Integer> vsel = new java.util.HashSet<>();
        for (Vertex v : mesh.vertices()) if (v.selected) vsel.add(v.id);
        java.util.Set<Integer> boundary = new java.util.HashSet<>();
        for (Edge e : mesh.edges()) {
            boolean as = vsel.contains(e.a), bs = vsel.contains(e.b);
            if (as && !bs) boundary.add(e.a);
            if (bs && !as) boundary.add(e.b);
        }
        // if no boundary (all selected or none), clear all
        if (boundary.isEmpty()) {
            boolean any=false; for (Vertex v:mesh.vertices()) if(v.selected){any=true;break;}
            if (any) for (Vertex v:mesh.vertices()) v.selected=false;
        } else {
            for (int id : boundary) mesh.vertex(id).selected = false;
        }
        for (Edge e : mesh.edges()) e.selected = mesh.vertex(e.a).selected && mesh.vertex(e.b).selected;
        for (Face f : mesh.faces()) { boolean all=true; for (int vid:f.verts) if(!mesh.vertex(vid).selected){all=false;break;} f.selected = all; }
    }

    /** Select face loop from a seed face (quad strip). */
    public static int selectFaceLoop(Mesh mesh, int seedFaceId) {
        mesh.rebuild();
        Face seed = null;
        for (Face f : mesh.faces()) if (f.id == seedFaceId) { seed = f; break; }
        if (seed == null || seed.verts.length != 4) return 0;
        java.util.List<Face> loop = new java.util.ArrayList<>();
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        // try both directions across opposite edges
        int[] dirs = {0, 1};
        java.util.LinkedHashSet<Integer> ids = new java.util.LinkedHashSet<>();
        for (int dir : dirs) {
            Face cur = seed; int edgeInFace = dir; // edge index in face
            // walk one direction
            Face prev = null;
            while (cur != null && !seen.contains(cur.id)) {
                if (!ids.add(cur.id)) break;
                seen.add(cur.id); loop.add(cur);
                // pick opposite edge in quad: (edgeInFace + 2) % 4
                int ei = (edgeInFace + 2) % 4;
                int a = cur.verts[ei], b = cur.verts[(ei+1)%4];
                Edge e = null;
                for (Edge ed : mesh.edges()) if ((ed.a==Math.min(a,b) && ed.b==Math.max(a,b))) { e=ed; break; }
                if (e == null || e.f1 < 0) break;
                int nextFaceId = (e.f0 == cur.id) ? e.f1 : e.f0;
                Face next = null; for (Face f : mesh.faces()) if (f.id == nextFaceId) { next=f; break; }
                if (next == null || next.verts.length != 4 || seen.contains(next.id)) break;
                // find which edge in next corresponds to a-b
                int nextEdge = -1;
                for (int i=0;i<4;i++) { int na=next.verts[i], nb=next.verts[(i+1)%4]; if ((Math.min(na,nb)==Math.min(a,b) && Math.max(na,nb)==Math.max(a,b))) { nextEdge=i; break; } }
                if (nextEdge < 0) break;
                edgeInFace = nextEdge;
                prev = cur; cur = next;
            }
            // reset for second direction from seed
            if (dir == 0) { seen.clear(); seen.addAll(ids); /* keep ids */ }
        }
        int count = 0;
        for (Integer id : ids) { for (Face f : mesh.faces()) if (f.id == id) { f.selected = true; count++; break; } }
        // also select vertices
        for (Integer id : ids) for (Face f : mesh.faces()) if (f.id==id) for (int vi : f.verts) mesh.vertex(vi).selected = true;
        return count;
    }

    /** Select edge loop from a selected edge (quad loop). */
    public static int selectEdgeLoop(Mesh mesh) {
        mesh.rebuild();
        Edge seed = null;
        for (Edge e : mesh.edges()) if (e.selected) { seed = e; break; }
        if (seed == null) return 0;
        java.util.List<Edge> ring = new java.util.ArrayList<>();
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        walkRing(mesh, seed, true, ring, seen);
        boolean closed = ring.size() > 1 && sharesFace(mesh, ring.get(0), ring.get(ring.size()-1));
        if (!closed) {
            java.util.List<Edge> back = new java.util.ArrayList<>();
            java.util.Set<Integer> seen2 = new java.util.HashSet<>(seen);
            walkRing(mesh, seed, false, back, seen2);
            java.util.LinkedHashSet<Integer> ids = new java.util.LinkedHashSet<>();
            java.util.List<Edge> merged = new java.util.ArrayList<>();
            for (int i = back.size()-1; i >= 0; i--) { if (ids.add(back.get(i).id)) merged.add(back.get(i)); }
            for (Edge e : ring) { if (ids.add(e.id)) merged.add(e); }
            ring = merged;
        }
        for (Edge e : ring) e.selected = true;
        // also select vertices
        for (Edge e : ring) { mesh.vertex(e.a).selected = true; mesh.vertex(e.b).selected = true; }
        return ring.size();
    }

    /** Randomly select vertices by ratio (0..1). */
    public static void selectRandom(Mesh mesh, double ratio, long seed) {
        mesh.rebuild();
        java.util.Random r = new java.util.Random(seed);
        ratio = Math.max(0, Math.min(1, ratio));
        for (Vertex v : mesh.vertices()) v.selected = r.nextDouble() < ratio;
        for (Edge e : mesh.edges()) e.selected = mesh.vertex(e.a).selected && mesh.vertex(e.b).selected;
        for (Face f : mesh.faces()) { boolean all=true; for (int vid:f.verts) if(!mesh.vertex(vid).selected){all=false;break;} f.selected=all; }
    }

    /** Select boundary edges. */
    public static int selectBoundary(Mesh mesh) {
        mesh.rebuild();
        int count = 0;
        for (Edge e : mesh.edges()) if (e.isBoundary()) { e.selected = true; mesh.vertex(e.a).selected=true; mesh.vertex(e.b).selected=true; count++; }
        return count;
    }

    /** Select non-manifold edges (boundary or >2 faces) and loose vertices. */
    public static int selectNonManifold(Mesh mesh) {
        mesh.rebuild();
        int count = 0;
        for (Edge e : mesh.edges()) {
            int faces = 0; if (e.f0>=0) faces++; if (e.f1>=0) faces++;
            if (faces != 2) { e.selected = true; mesh.vertex(e.a).selected=true; mesh.vertex(e.b).selected=true; count++; }
        }
        // loose vertices
        boolean[] used = new boolean[mesh.vertexCount()];
        for (Face f : mesh.faces()) for (int vid : f.verts) if (vid>=0 && vid<used.length) used[vid]=true;
        for (int i=0;i<used.length;i++) if (!used[i]) { mesh.vertex(i).selected = true; count++; }
        return count;
    }

    /** Select edges with face angle above threshold (degrees). */
    public static int selectSharpEdges(Mesh mesh, double angleDeg) {
        mesh.rebuild();
        double cos = Math.cos(Math.toRadians(angleDeg));
        int count = 0;
        for (Edge e : mesh.edges()) {
            if (e.f0 >= 0 && e.f1 >= 0) {
                com.threedjava.math.Vec3 n1 = mesh.face(e.f0).normal;
                com.threedjava.math.Vec3 n2 = mesh.face(e.f1).normal;
                if (n1.dot(n2) < cos) { e.selected = true; count++; }
            } else if (e.f0 >= 0) { e.selected = true; count++; }
        }
        return count;
    }

    /** Select all vertices/faces connected to currently selected vertices (flood fill). */
    public static void selectLinked(Mesh mesh) {
        java.util.Set<Integer> selected = new java.util.HashSet<>();
        for (Vertex v : mesh.vertices()) if (v.selected) selected.add(v.id);
        if (selected.isEmpty()) {
            // seed from selected face
            for (Face f : mesh.faces()) if (f.selected) { for (int vid : f.verts) selected.add(vid); break; }
        }
        if (selected.isEmpty()) return;
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Face f : mesh.faces()) {
                boolean touches = false;
                for (int vid : f.verts) if (selected.contains(vid)) { touches = true; break; }
                if (touches) {
                    for (int vid : f.verts) if (selected.add(vid)) changed = true;
                }
            }
        }
        for (Vertex v : mesh.vertices()) if (selected.contains(v.id)) v.selected = true;
        for (Face f : mesh.faces()) {
            boolean all = true; for (int vid : f.verts) if (!selected.contains(vid)) { all = false; break; }
            if (all) f.selected = true;
        }
        for (Edge e : mesh.edges()) if (selected.contains(e.a) && selected.contains(e.b)) e.selected = true;
    }

    public static int deleteSelectedEdges(Mesh mesh) {
        java.util.List<Face> keep = new java.util.ArrayList<>();
        for (Face f : mesh.faces()) {
            boolean drop = false;
            int n = f.verts.length;
            for (int i = 0; i < n && !drop; i++) {
                int a = f.verts[i], b = f.verts[(i+1)%n];
                for (Edge e : mesh.edges()) if (e.selected && ((e.a==a&&e.b==b)||(e.a==b&&e.b==a))) { drop = true; break; }
            }
            if (!drop) keep.add(f);
        }
        int removed = mesh.faces().size() - keep.size();
        mesh.faces().clear();
        mesh.faces().addAll(keep);
        mesh.rebuild();
        return removed;
    }

    /** Delete selected faces. Returns number deleted. */
    public static int deleteSelectedFaces(Mesh mesh) {
        mesh.rebuild();
        int before = mesh.faceCount();
        java.util.List<int[]> keep = new java.util.ArrayList<>();
        for (Face f : mesh.faces()) if (!f.selected) keep.add(f.verts.clone());
        mesh.clearFaces();
        for (int[] fv : keep) mesh.addFace(fv);
        mesh.rebuild();
        return before - mesh.faceCount();
    }

    /** Delete selected vertices and any faces referencing them. Returns number of vertices removed. */
    public static int deleteSelectedVertices(Mesh mesh) {
        mesh.rebuild();
        int n = mesh.vertexCount();
        boolean[] remove = new boolean[n];
        int removed = 0;
        for (Vertex v : mesh.vertices()) { if (v.selected) { remove[v.id] = true; removed++; } }
        if (removed == 0) return 0;
        int[] remap = new int[n];
        java.util.List<Vec3> kept = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (remove[i]) { remap[i] = -1; continue; }
            remap[i] = kept.size();
            kept.add(mesh.vertex(i).position);
        }
        java.util.List<int[]> faces = new java.util.ArrayList<>();
        for (Face f : mesh.faces()) {
            boolean drop = false;
            int[] mapped = new int[f.verts.length];
            for (int i = 0; i < f.verts.length; i++) {
                int nv = remap[f.verts[i]];
                if (nv < 0) { drop = true; break; }
                mapped[i] = nv;
            }
            if (!drop) {
                int[] cleaned = cleanFace(mapped);
                if (cleaned.length >= 3) faces.add(cleaned);
            }
        }
        mesh.clear();
        for (Vec3 p : kept) mesh.addVertex(p);
        for (int[] fv : faces) mesh.addFace(fv);
        mesh.rebuild();
        return removed;
    }

    /** Basic loop cut: split quad ring across selected/seed edge. Returns number of cuts made. */
    public static int loopCut(Mesh mesh, int seedEdgeId) { return loopCut(mesh, seedEdgeId, 0.5); }
    public static int loopCut(Mesh mesh, int seedEdgeId, double slideT) {
        mesh.rebuild();
        Edge seed = null;
        for (Edge e : mesh.edges()) if (e.id == seedEdgeId) { seed = e; break; }
        if (seed == null) return 0;
        // collect ring edges (quads only)
        java.util.List<Edge> ring = new java.util.ArrayList<>();
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        // walk in both directions from seed
        walkRing(mesh, seed, true, ring, seen);
        // if not closed, also walk other direction
        boolean closed = ring.size() > 1 && sharesFace(mesh, ring.get(0), ring.get(ring.size()-1));
        if (!closed) {
            java.util.List<Edge> back = new java.util.ArrayList<>();
            java.util.Set<Integer> seen2 = new java.util.HashSet<>(seen);
            walkRing(mesh, seed, false, back, seen2);
            // merge: back reversed + ring (avoid dup seed)
            java.util.LinkedHashSet<Integer> ids = new java.util.LinkedHashSet<>();
            java.util.List<Edge> merged = new java.util.ArrayList<>();
            for (int i = back.size()-1; i >= 0; i--) { if (ids.add(back.get(i).id)) merged.add(back.get(i)); }
            for (Edge e : ring) { if (ids.add(e.id)) merged.add(e); }
            ring = merged;
        }
        if (ring.isEmpty()) return 0;

        // build midpoint for each ring edge
        java.util.Map<Long, Integer> midMap = new java.util.HashMap<>();
        for (Edge e : ring) {
            long k = Mesh.edgeKey(e.a, e.b);
            if (!midMap.containsKey(k)) {
                Vec3 pa = mesh.vertex(e.a).position; Vec3 pb = mesh.vertex(e.b).position;
                Vec3 p = pa.lerp(pb, Math.max(0.05, Math.min(0.95, slideT)));
                midMap.put(k, mesh.addVertex(p));
            }
        }

        // split quads that contain two ring edges
        java.util.List<int[]> newFaces = new java.util.ArrayList<>();
        java.util.List<Face> oldFaces = new java.util.ArrayList<>(mesh.faces());
        for (Face f : oldFaces) {
            int[] v = f.verts.clone();
            int n = v.length;
            if (n != 4) { newFaces.add(v); continue; }
            // find which edges of this face are in ring
            int e0 = -1, e1 = -1;
            for (int i = 0; i < n; i++) {
                long k = Mesh.edgeKey(v[i], v[(i+1)%n]);
                if (midMap.containsKey(k)) { if (e0 < 0) e0 = i; else e1 = i; }
            }
            if (e0 < 0 || e1 < 0 || e1 == e0) { newFaces.add(v); continue; }
            // ensure order e0 < e1
            if (e0 > e1) { int t=e0; e0=e1; e1=t; }
            int a = v[e0], b = v[(e0+1)%n], c = v[e1], d = v[(e1+1)%n];
            int m0 = midMap.get(Mesh.edgeKey(a,b));
            int m1 = midMap.get(Mesh.edgeKey(c,d));
            // split quad a,b, c,d into two quads: a,m0,m1,d and m0,b,c,m1 (preserve winding)
            // original order: v0=e0 -> a, v1=b, ..., v_e1=c, v_e1+1=d
            // reconstruct by walking
            // quad is (v0,v1,v2,v3) in order. e0 is edge v0-v1, e1 is edge v2-v3 for quads
            // build two quads
            newFaces.add(new int[]{v[e0], m0, m1, v[(e1+1)%n]});
            newFaces.add(new int[]{m0, v[(e0+1)%n], v[e1], m1});
        }
        mesh.clearFaces();
        for (int[] fv : newFaces) mesh.addFace(fv);
        mesh.rebuild();
        return ring.size();
    }

    private static void walkRing(Mesh mesh, Edge seed, boolean forward, java.util.List<Edge> ring, java.util.Set<Integer> seen) {
        Edge cur = seed;
        boolean first = true;
        int guard = 0;
        while (cur != null && guard++ < 10000) {
            if (!seen.add(cur.id)) break;
            ring.add(cur);
            int faceId = first ? (forward ? cur.f0 : cur.f1) : (forward ? cur.f0 : cur.f1);
            first = false;
            // pick the face to cross: choose the one not leading back
            int nextFace = -1;
            // try f0 then f1
            for (int fi : new int[]{cur.f0, cur.f1}) {
                if (fi < 0) continue;
                // does this face contain an opposite edge not seen?
                Edge opp = oppositeEdgeInQuad(mesh, fi, cur);
                if (opp != null && !seen.contains(opp.id)) { nextFace = fi; cur = opp; nextFace = -2; break; }
            }
            if (nextFace != -2) break; // no next
            // cur already advanced
        }
    }

    private static Edge oppositeEdgeInQuad(Mesh mesh, int faceId, Edge edge) {
        if (faceId < 0 || faceId >= mesh.faceCount()) return null;
        Face f = mesh.face(faceId);
        int n = f.verts.length;
        if (n != 4) return null;
        // find edge index in face
        int idx = -1;
        for (int i = 0; i < n; i++) {
            int a = f.verts[i], b = f.verts[(i+1)%n];
            if (Mesh.edgeKey(a,b) == Mesh.edgeKey(edge.a, edge.b)) { idx = i; break; }
        }
        if (idx < 0) return null;
        int oppIdx = (idx + 2) % 4;
        int oa = f.verts[oppIdx], ob = f.verts[(oppIdx+1)%4];
        long k = Mesh.edgeKey(oa, ob);
        for (Edge e : mesh.edges()) if (Mesh.edgeKey(e.a, e.b) == k) return e;
        return null;
    }

    private static boolean sharesFace(Mesh mesh, Edge a, Edge b) {
        if (a == null || b == null) return false;
        return (a.f0 >= 0 && (a.f0 == b.f0 || a.f0 == b.f1)) || (a.f1 >= 0 && (a.f1 == b.f0 || a.f1 == b.f1));
    }

    /** Merge selected vertices into their center. Returns number removed. */
    public static int mergeSelectedVertices(Mesh mesh) {
        mesh.rebuild();
        java.util.List<Integer> sel = new java.util.ArrayList<>();
        for (Vertex v : mesh.vertices()) if (v.selected) sel.add(v.id);
        if (sel.size() < 2) return 0;
        Vec3 center = Vec3.ZERO;
        for (int id : sel) center = center.add(mesh.vertex(id).position);
        center = center.mul(1.0 / sel.size());
        int keep = sel.get(0);
        int[] remap = new int[mesh.vertexCount()];
        for (int i = 0; i < remap.length; i++) remap[i] = i;
        for (int i = 1; i < sel.size(); i++) remap[sel.get(i)] = keep;
        java.util.List<Vec3> positions = new java.util.ArrayList<>();
        for (int i = 0; i < mesh.vertexCount(); i++) positions.add(mesh.vertex(i).position);
        positions.set(keep, center);
        java.util.List<int[]> faces = new java.util.ArrayList<>();
        for (Face f : mesh.faces()) faces.add(f.verts.clone());
        mesh.clear();
        for (Vec3 p : positions) mesh.addVertex(p);
        for (int[] fv : faces) {
            int[] mapped = new int[fv.length];
            for (int i = 0; i < fv.length; i++) mapped[i] = remap[fv[i]];
            int[] cleaned = cleanFace(mapped);
            if (cleaned.length >= 3) mesh.addFace(cleaned);
        }
        mergeVerticesByDistance(mesh, 0.0); // compact duplicates? no, 0 only exact; but we need to remove unreferenced
        // compact unreferenced vertices by rebuilding
        compact(mesh);
        return sel.size() - 1;
    }

    /** Remove unreferenced vertices and remap faces. */
    public static void compact(Mesh mesh) {
        mesh.rebuild();
        boolean[] used = new boolean[mesh.vertexCount()];
        for (Face f : mesh.faces()) for (int v : f.verts) if (v >= 0 && v < used.length) used[v] = true;
        int[] remap = new int[mesh.vertexCount()];
        java.util.List<Vec3> kept = new java.util.ArrayList<>();
        for (int i = 0; i < used.length; i++) {
            if (used[i]) { remap[i] = kept.size(); kept.add(mesh.vertex(i).position); }
            else remap[i] = -1;
        }
        java.util.List<int[]> faces = new java.util.ArrayList<>();
        for (Face f : mesh.faces()) {
            int[] mapped = new int[f.verts.length];
            boolean ok = true;
            for (int i = 0; i < f.verts.length; i++) { mapped[i] = remap[f.verts[i]]; if (mapped[i] < 0) { ok = false; break; } }
            if (ok) {
                int[] cleaned = cleanFace(mapped);
                if (cleaned.length >= 3) faces.add(cleaned);
            }
        }
        mesh.clear();
        for (Vec3 p : kept) mesh.addVertex(p);
        for (int[] fv : faces) mesh.addFace(fv);
        mesh.rebuild();
    }

    /** Subdivide selected faces (linear). If none selected, subdivide all. */
    public static void subdivideSelectedFaces(Mesh mesh) {
        mesh.rebuild();
        boolean any = false;
        for (Face f : mesh.faces()) if (f.selected) { any = true; break; }
        if (!any) { subdivideLinear(mesh); return; }
        java.util.List<int[]> keep = new java.util.ArrayList<>();
        java.util.List<int[]> toSub = new java.util.ArrayList<>();
        for (Face f : mesh.faces()) {
            if (f.selected) toSub.add(f.verts.clone());
            else keep.add(f.verts.clone());
        }
        // build new mesh: keep unselected + subdivided selected
        Mesh out = new Mesh();
        java.util.Map<Integer,Integer> remap = new java.util.HashMap<>();
        for (int[] fv : keep) for (int v : fv) remap.putIfAbsent(v, -1);
        for (int[] fv : toSub) for (int v : fv) remap.putIfAbsent(v, -1);
        // add all original vertices
        for (int i = 0; i < mesh.vertexCount(); i++) remap.put(i, out.addVertex(mesh.vertex(i).position));
        // keep unselected faces
        for (int[] fv : keep) {
            int[] m = new int[fv.length]; for (int i=0;i<fv.length;i++) m[i]=remap.get(fv[i]); out.addFace(m);
        }
        // subdivide selected faces
        java.util.Map<Long,Integer> edgeMid = new java.util.HashMap<>();
        for (int[] fv : toSub) {
            int n = fv.length;
            int[] mids = new int[n];
            for (int i = 0; i < n; i++) {
                int a = fv[i], b = fv[(i+1)%n];
                long key = Mesh.edgeKey(a,b);
                Integer mid = edgeMid.get(key);
                if (mid == null) {
                    Vec3 pa = mesh.vertex(a).position; Vec3 pb = mesh.vertex(b).position;
                    mid = out.addVertex(pa.add(pb).mul(0.5));
                    edgeMid.put(key, mid);
                }
                mids[i] = mid;
            }
            Vec3 c = Vec3.ZERO; for (int vid : fv) c = c.add(mesh.vertex(vid).position);
            int center = out.addVertex(c.div(n));
            for (int i = 0; i < n; i++) {
                int prevMid = mids[(i - 1 + n) % n];
                int curMid = mids[i];
                out.addFace(remap.get(fv[i]), curMid, center, prevMid);
            }
        }
        out.rebuild();
        mesh.clear();
        for (Vertex v : out.vertices()) mesh.addVertex(v.position);
        for (Face f : out.faces()) mesh.addFace(f.verts.clone());
        mesh.rebuild();
    }

    /** Basic bevel for selected faces: inset + offset along normal (chamfer). */
    /**
     * MVP edge bevel mode: bevels faces adjacent to selected edges.
     * (Full edge-strip bevel topology is follow-up; this keeps mesh safe and gives a useful result.)
     */
    public static void bevelSelectedEdges(Mesh mesh, double amount, double height) {
        if (mesh == null) return;
        mesh.rebuild();
        java.util.Set<Long> selectedEdges = new java.util.HashSet<>();
        for (Edge e : mesh.edges()) if (e.selected) selectedEdges.add(Mesh.edgeKey(e.a, e.b));
        if (selectedEdges.isEmpty()) { bevelSelectedFaces(mesh, amount, height); return; }
        boolean any = false;
        for (Face f : mesh.faces()) {
            boolean adj = false;
            for (int i = 0; i < f.verts.length && !adj; i++) {
                int a = f.verts[i], b = f.verts[(i + 1) % f.verts.length];
                if (selectedEdges.contains(Mesh.edgeKey(a, b))) adj = true;
            }
            f.selected = adj;
            any |= adj;
        }
        if (any) bevelSelectedFaces(mesh, amount, height);
    }

    public static void bevelSelectedFaces(Mesh mesh, double amount, double height) {
        if (mesh == null || Double.isNaN(amount) || Double.isNaN(height)) return;
        amount = Math.max(0.0, Math.min(0.49, amount));
        mesh.rebuild();
        java.util.List<Integer> ids = new java.util.ArrayList<>();
        for (Face f : mesh.faces()) if (f.selected) ids.add(f.id);
        // process in reverse to reduce index issues
        ids.sort((a,b)->Integer.compare(b,a));
        for (int id : ids) {
            if (id < 0 || id >= mesh.faceCount()) continue;
            bevelFace(mesh, id, amount, height);
            mesh.rebuild();
        }
        cleanDegenerate(mesh);
        deleteLooseVertices(mesh);
    }

    /** Basic bevel of one face: creates an inset cap offset by height along normal. */
    public static void bevelFace(Mesh mesh, int faceIndex, double amount, double height) {
        mesh.rebuild();
        if (faceIndex < 0 || faceIndex >= mesh.faceCount()) return;
        if (Double.isNaN(amount) || Double.isNaN(height) || Double.isInfinite(amount) || Double.isInfinite(height)) return;
        amount = Math.max(0.0, Math.min(0.49, amount));
        if (amount <= 1e-9 && Math.abs(height) <= 1e-9) return;
        Face f = mesh.face(faceIndex);
        int[] orig = f.verts.clone();
        int n = orig.length;
        if (n < 3) return;
        Vec3 center = f.center;
        Vec3 normal = f.normal == null ? new Vec3(0,0,1) : f.normal;
        if (normal.length() < 1e-9) normal = new Vec3(0,0,1);
        Vec3 offset = normal.mul(height);
        int[] inner = new int[n];
        for (int i = 0; i < n; i++) {
            Vec3 p = mesh.vertex(orig[i]).position;
            Vec3 dir = center.sub(p);
            double len = dir.length();
            Vec3 inset = len > 1e-9 ? p.add(dir.normalized().mul(Math.min(amount, len * 0.45))) : p;
            inner[i] = mesh.addVertex(inset.add(offset));
        }
        mesh.removeFace(faceIndex);
        mesh.addFace(inner.clone());
        for (int i = 0; i < n; i++) {
            int a = orig[i];
            int b = orig[(i + 1) % n];
            mesh.addFace(a, b, inner[(i + 1) % n], inner[i]);
        }
        mesh.rebuild();
    }

    /** Separate selected faces into a new mesh. Removes them from source. Returns new mesh (empty if none). */
    public static Mesh separateSelectedFaces(Mesh mesh) {
        mesh.rebuild();
        Mesh out = new Mesh();
        java.util.List<int[]> keep = new java.util.ArrayList<>();
        for (Face f : mesh.faces()) {
            if (f.selected) {
                int[] map = new int[f.verts.length];
                for (int i = 0; i < f.verts.length; i++) map[i] = out.addVertex(mesh.vertex(f.verts[i]).position);
                out.addFace(map);
            } else {
                keep.add(f.verts.clone());
            }
        }
        mesh.clearFaces();
        for (int[] fv : keep) mesh.addFace(fv);
        mesh.rebuild();
        out.rebuild();
        compact(mesh);
        return out;
    }


    /** Separate mesh into loose connected components (by shared vertices). */
    public static java.util.List<Mesh> separateLooseParts(Mesh mesh) {
        mesh.rebuild();
        int fn = mesh.faceCount();
        java.util.List<Mesh> out = new java.util.ArrayList<>();
        if (fn == 0) { out.add(mesh.copy()); return out; }
        java.util.Map<Integer, java.util.List<Integer>> vf = new java.util.HashMap<>();
        for (int fi=0; fi<fn; fi++) for (int vid : mesh.face(fi).verts) vf.computeIfAbsent(vid,k->new java.util.ArrayList<>()).add(fi);
        boolean[] seen = new boolean[fn];
        for (int i=0;i<fn;i++) {
            if (seen[i]) continue;
            java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
            q.add(i); seen[i]=true;
            java.util.List<Integer> faces = new java.util.ArrayList<>();
            while(!q.isEmpty()) {
                int cur=q.removeFirst(); faces.add(cur);
                for (int vid : mesh.face(cur).verts) {
                    java.util.List<Integer> adj = vf.get(vid);
                    if (adj==null) continue;
                    for (int ni : adj) if(!seen[ni]) { seen[ni]=true; q.addLast(ni); }
                }
            }
            Mesh m = new Mesh();
            java.util.Map<Integer,Integer> remap = new java.util.HashMap<>();
            for (int fi : faces) {
                Face f = mesh.face(fi);
                int[] nv = new int[f.verts.length];
                for (int k=0;k<f.verts.length;k++) {
                    int oldV = f.verts[k];
                    Integer neu = remap.get(oldV);
                    if (neu == null) { Vertex ov = mesh.vertex(oldV); int ni2 = m.addVertex(ov.position); Vertex nvx=m.vertex(ni2); nvx.normal=ov.normal; nvx.u=ov.u; nvx.v=ov.v; remap.put(oldV, ni2); neu = ni2; }
                    nv[k]=neu;
                }
                m.addFace(nv);
            }
            m.rebuild();
            out.add(m);
        }
        return out;
    }
    /** Bake a transform matrix into vertex positions. */
    public static void applyTransform(Mesh mesh, com.threedjava.math.Mat4 m) {
        for (Vertex v : mesh.vertices()) v.position = m.transformPoint(v.position);
        mesh.rebuild();
    }

    /** Move mesh so bounds center is at origin. */
    public static void originToGeometry(Mesh mesh) {
        mesh.rebuild();
        Vec3 c = mesh.bounds().center();
        if (c.length() < 1e-12) return;
        for (Vertex v : mesh.vertices()) v.position = v.position.sub(c);
        mesh.rebuild();
    }

    /** Knife cut (MVP): split faces by plane (point+normal). Keeps both sides. */
    public static int knifePlane(Mesh mesh, Vec3 planePoint, Vec3 planeNormal) { return knifePlane(mesh, planePoint, planeNormal, false); }

    public static int knifePlane(Mesh mesh, Vec3 planePoint, Vec3 planeNormal, boolean selectedOnly) {
        if (mesh == null || planePoint == null || planeNormal == null) return 0;
        if (planeNormal.length() < 1e-9 || Double.isNaN(planeNormal.x) || Double.isNaN(planeNormal.y) || Double.isNaN(planeNormal.z)) return 0;
        if (Double.isNaN(planePoint.x) || Double.isNaN(planePoint.y) || Double.isNaN(planePoint.z)) return 0;
        mesh.rebuild();
        Vec3 n = planeNormal.normalized();
        java.util.List<int[]> newFaces = new java.util.ArrayList<>();
        int cuts = 0;
        for (Face f : mesh.faces()) {
            int[] v = f.verts;
            if (selectedOnly && !f.selected) { newFaces.add(v.clone()); continue; }
            java.util.List<Integer> pos = new java.util.ArrayList<>();
            java.util.List<Integer> neg = new java.util.ArrayList<>();
            java.util.List<Integer> on = new java.util.ArrayList<>();
            double[] d = new double[v.length];
            for (int i = 0; i < v.length; i++) d[i] = n.dot(mesh.vertex(v[i]).position.sub(planePoint));
            boolean hasPos=false, hasNeg=false;
            for (double dv : d) { if (dv > 1e-6) hasPos=true; if (dv < -1e-6) hasNeg=true; }
            if (!(hasPos && hasNeg)) { newFaces.add(v.clone()); continue; }
            cuts++;
            java.util.List<Integer> outPos = new java.util.ArrayList<>();
            java.util.List<Integer> outNeg = new java.util.ArrayList<>();
            for (int i = 0; i < v.length; i++) {
                int a = v[i], b = v[(i+1)%v.length];
                double da = d[i], db = d[(i+1)%v.length];
                boolean aPos = da >= -1e-6, aNeg = da <= 1e-6;
                if (da >= -1e-6) outPos.add(a);
                if (da <= 1e-6) outNeg.add(a);
                if ((da > 1e-6 && db < -1e-6) || (da < -1e-6 && db > 1e-6)) {
                    double t = da / (da - db);
                    Vec3 pa = mesh.vertex(a).position;
                    Vec3 pb = mesh.vertex(b).position;
                    Vec3 inter = pa.lerp(pb, t);
                    int vi = mesh.addVertex(inter);
                    outPos.add(vi);
                    outNeg.add(vi);
                }
            }
            // dedupe consecutive
            outPos = dedupeSeq(outPos);
            outNeg = dedupeSeq(outNeg);
            if (outPos.size() >= 3) newFaces.add(outPos.stream().mapToInt(Integer::intValue).toArray());
            if (outNeg.size() >= 3) newFaces.add(outNeg.stream().mapToInt(Integer::intValue).toArray());
        }
        if (cuts > 0) {
            mesh.clearFaces();
            for (int[] f : newFaces) {
                if (f == null || f.length < 3) continue;
                boolean bad = false;
                for (int i=0;i<f.length;i++) for (int j=i+1;j<f.length;j++) if (f[i]==f[j]) { bad=true; break; }
                if (!bad) {
                    try { mesh.addFace(f); } catch (Exception ignored) {}
                }
            }
            mesh.rebuild();
            mergeVerticesByDistance(mesh, 1e-6);
            cleanDegenerate(mesh);
            deleteLooseVertices(mesh);
        }
        return cuts;
    }

    private static java.util.List<Integer> dedupeSeq(java.util.List<Integer> in) {
        java.util.List<Integer> out = new java.util.ArrayList<>();
        for (Integer v : in) {
            if (out.isEmpty() || !out.get(out.size()-1).equals(v)) out.add(v);
        }
        if (out.size() > 1 && out.get(0).equals(out.get(out.size()-1))) out.remove(out.size()-1);
        return out;
    }

    /** Bridge two selected faces (same vertex count) by creating side faces. Removes originals. */
    public static int bridgeSelectedFaces(Mesh mesh) {
        mesh.rebuild();
        java.util.List<Face> sel = new java.util.ArrayList<>();
        for (Face f : mesh.faces()) if (f.selected) sel.add(f);
        if (sel.size() != 2) return 0;
        Face a = sel.get(0), b = sel.get(1);
        if (a.verts.length != b.verts.length) return 0;
        int n = a.verts.length;
        // choose offset with minimum total distance
        int bestOff = 0; double best = Double.POSITIVE_INFINITY;
        for (int off = 0; off < n; off++) {
            double d=0; for (int i=0;i<n;i++) d += mesh.vertex(a.verts[i]).position.distance(mesh.vertex(b.verts[(i+off)%n]).position);
            if (d < best) { best=d; bestOff=off; }
        }
        // remove originals (higher index first)
        int ia = -1, ib=-1;
        for (int i=0;i<mesh.faceCount();i++){ if(mesh.face(i).id==a.id) ia=i; if(mesh.face(i).id==b.id) ib=i; }
        java.util.List<int[]> keep = new java.util.ArrayList<>();
        for (int i=0;i<mesh.faceCount();i++) if (i!=ia && i!=ib) keep.add(mesh.face(i).verts.clone());
        mesh.clearFaces();
        for (int[] fv : keep) mesh.addFace(fv);
        // side faces
        for (int i=0;i<n;i++) {
            int a0=a.verts[i], a1=a.verts[(i+1)%n];
            int b0=b.verts[(i+bestOff)%n], b1=b.verts[((i+1)+bestOff)%n];
            mesh.addFace(a0,a1,b1,b0);
        }
        mesh.rebuild();
        return n;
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
