package com.threedjava.mesh;

/** An undirected edge between two vertex ids, with up to two incident faces. Rebuilt each rebuild. */
public final class Edge {

    public int id;
    public int a;        // vertex id (min)
    public int b;        // vertex id (max)
    public int f0 = -1;  // incident face id or -1
    public int f1 = -1;  // second incident face id or -1
    public boolean selected;

    public Edge(int id, int a, int b) {
        this.id = id;
        this.a = a;
        this.b = b;
    }

    /** Boundary edge: only one incident face. */
    public boolean isBoundary() { return f1 < 0; }

    /** True if this edge has no incident faces (loose). */
    public boolean isLoose() { return f0 < 0; }

    public boolean contains(int vertexId) { return a == vertexId || b == vertexId; }
    public int other(int vertexId) { return a == vertexId ? b : a; }

    public Edge copy() {
        Edge e = new Edge(id, a, b);
        e.f0 = f0; e.f1 = f1; e.selected = selected;
        return e;
    }

    @Override public String toString() { return "Edge[" + id + " " + a + "-" + b + " f=" + f0 + "," + f1 + "]"; }
}
