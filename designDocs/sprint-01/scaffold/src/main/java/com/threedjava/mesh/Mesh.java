package com.threedjava.mesh;

import com.threedjava.math.Bounds;
import com.threedjava.math.Mat4;
import com.threedjava.math.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared-vertex mesh: a list of {@link Vertex}, ordered CCW n-gon {@link Face}s, and a rebuilt
 * list of unique undirected {@link Edge}s. **Z-up**, CCW front winding.
 *
 * <p>Invariant: after any structural edit call {@link #rebuild()} (renumbers ids, rebuilds edges,
 * recomputes normals). {@link #edges()} auto-rebuilds if dirty.
 */
public final class Mesh {

    private final List<Vertex> vertices = new ArrayList<>();
    private final List<Face> faces = new ArrayList<>();
    private final List<Edge> edges = new ArrayList<>();
    private boolean topologyDirty = true;

    // ------------------------------------------------------------------ building

    public int addVertex(Vec3 p) {
        int id = vertices.size();
        vertices.add(new Vertex(id, p));
        topologyDirty = true;
        return id;
    }

    public int addVertex(double x, double y, double z) { return addVertex(new Vec3(x, y, z)); }

    /** Add a CCW n-gon face. Returns face index. */
    public int addFace(int... verts) {
        if (verts.length < 3) throw new IllegalArgumentException("face needs >= 3 vertices");
        int n = vertices.size();
        for (int v : verts) {
            if (v < 0 || v >= n) throw new IllegalArgumentException("vertex index out of range: " + v);
        }
        int id = faces.size();
        faces.add(new Face(id, verts));
        topologyDirty = true;
        return id;
    }

    public void removeFace(int index) {
        faces.remove(index);
        topologyDirty = true;
    }

    public void clearFaces() {
        faces.clear();
        topologyDirty = true;
    }

    public void clear() {
        vertices.clear();
        faces.clear();
        edges.clear();
        topologyDirty = true;
    }

    // ------------------------------------------------------------------ accessors

    public Vertex vertex(int index) { return vertices.get(index); }
    public Face face(int index) { return faces.get(index); }

    /** Live list (do not structurally mutate without {@link #rebuild()}). */
    public List<Vertex> vertices() { return vertices; }
    public List<Face> faces() { return faces; }

    public List<Edge> edges() {
        if (topologyDirty) rebuild();
        return edges;
    }

    public int vertexCount() { return vertices.size(); }
    public int faceCount() { return faces.size(); }
    public int edgeCount() { if (topologyDirty) rebuild(); return edges.size(); }
    public boolean isEmpty() { return vertices.isEmpty() || faces.isEmpty(); }

    // ------------------------------------------------------------------ rebuild

    /** Renumber ids, rebuild unique edges, recompute normals. */
    public void rebuild() {
        renumber();
        rebuildEdges();
        recomputeNormals();
        topologyDirty = false;
    }

    private void renumber() {
        for (int i = 0; i < vertices.size(); i++) {
            // Vertex.id is final; ids already match index because we never remove vertices in-place.
        }
        for (int i = 0; i < faces.size(); i++) faces.get(i).id = i;
    }

    private void rebuildEdges() {
        edges.clear();
        Map<Long, Integer> edgeMap = new HashMap<>();
        int nextEdgeId = 0;
        for (Face f : faces) {
            int n = f.verts.length;
            for (int i = 0; i < n; i++) {
                int a = f.verts[i];
                int b = f.verts[(i + 1) % n];
                long key = edgeKey(a, b);
                Integer eid = edgeMap.get(key);
                if (eid == null) {
                    Edge e = new Edge(nextEdgeId, Math.min(a, b), Math.max(a, b));
                    edges.add(e);
                    edgeMap.put(key, nextEdgeId);
                    eid = nextEdgeId;
                    nextEdgeId++;
                }
                Edge e = edges.get(eid);
                if (e.f0 < 0) e.f0 = f.id;
                else if (e.f1 < 0 && e.f0 != f.id) e.f1 = f.id;
            }
        }
    }

    /** Canonical undirected edge key. */
    public static long edgeKey(int a, int b) {
        int lo = Math.min(a, b);
        int hi = Math.max(a, b);
        return ((long) lo << 32) | (hi & 0xffffffffL);
    }

    /** Recompute face + vertex normals (Newell's method + accumulation). */
    public void recomputeNormals() {
        for (Vertex v : vertices) v.normal = Vec3.ZERO;
        for (Face f : faces) {
            Vec3 n = faceNormal(f);
            f.normal = n;
            f.center = faceCenter(f);
            for (int vid : f.verts) {
                if (vid >= 0 && vid < vertices.size()) {
                    Vertex v = vertices.get(vid);
                    v.normal = v.normal.add(n);
                }
            }
        }
        for (Vertex v : vertices) v.normal = v.normal.normalized();
    }

    private Vec3 faceNormal(Face f) {
        // Newell's method (robust for non-planar n-gons).
        double nx = 0, ny = 0, nz = 0;
        int n = f.verts.length;
        for (int i = 0; i < n; i++) {
            Vec3 cur = vertices.get(f.verts[i]).position;
            Vec3 next = vertices.get(f.verts[(i + 1) % n]).position;
            nx += (cur.y - next.y) * (cur.z + next.z);
            ny += (cur.z - next.z) * (cur.x + next.x);
            nz += (cur.x - next.x) * (cur.y + next.y);
        }
        Vec3 normal = new Vec3(nx, ny, nz);
        return normal.lengthSquared() == 0.0 ? Vec3.ZERO : normal.normalized();
    }

    private Vec3 faceCenter(Face f) {
        Vec3 c = Vec3.ZERO;
        for (int vid : f.verts) c = c.add(vertices.get(vid).position);
        return f.verts.length == 0 ? Vec3.ZERO : c.div(f.verts.length);
    }

    // ------------------------------------------------------------------ bounds & transform

    public Bounds bounds() {
        Bounds b = Bounds.empty();
        for (Vertex v : vertices) b.include(v.position);
        return b;
    }

    public void translate(Vec3 d) {
        for (Vertex v : vertices) v.position = v.position.add(d);
        recomputeNormals();
    }

    public void rotate(Vec3 axis, double angleRad, Vec3 pivot) {
        for (Vertex v : vertices) v.position = pivot.add(v.position.sub(pivot).rotate(axis, angleRad));
        recomputeNormals();
    }

    public void scale(Vec3 s, Vec3 pivot) {
        for (Vertex v : vertices) v.position = pivot.add(v.position.sub(pivot).mul(s));
        recomputeNormals();
    }

    public void transform(Mat4 m) {
        for (Vertex v : vertices) v.position = m.transformPoint(v.position);
        recomputeNormals();
    }

    // ------------------------------------------------------------------ copy

    public Mesh copy() {
        Mesh out = new Mesh();
        for (Vertex v : vertices) {
            int id = out.addVertex(v.position);
            out.vertices.get(id).selected = v.selected;
        }
        for (Face f : faces) out.addFace(f.verts.clone());
        out.rebuild();
        return out;
    }

    // ------------------------------------------------------------------ triangulation helper

    /** Triangulated index triples (fan) for rendering/picking; does not mutate. */
    public List<int[]> triangulated() {
        List<int[]> tris = new ArrayList<>();
        for (Face f : faces) {
            int[] v = f.verts;
            for (int i = 1; i + 1 < v.length; i++) tris.add(new int[]{v[0], v[i], v[i + 1]});
        }
        return tris;
    }
}
