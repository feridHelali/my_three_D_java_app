package com.threedjava;

import com.threedjava.math.Vec3;

/** S39.3e: extracted geometry (half-edge/CSG) self-tests. */
final class SelfTestGeometry {
    private SelfTestGeometry() {}

    static void testHalfEdge() {
        com.threedjava.mesh.Mesh cube = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        com.threedjava.mesh.HalfEdgeMesh hem = com.threedjava.mesh.HalfEdgeMesh.from(cube);
        // cube: 6 quads -> 24 half-edges
        SelfTest.check(hem.halfEdgeCount() == 24, "half-edge cube 24 (got " + hem.halfEdgeCount() + ")");
        // every half-edge has twin on closed manifold
        boolean allTwinned = true; for (com.threedjava.mesh.HalfEdge he : hem.halfEdges) if (he.twin == null) { allTwinned = false; break; }
        SelfTest.check(allTwinned, "closed cube half-edges all have twins");
        // next/prev consistency
        boolean ok = true; for (com.threedjava.mesh.HalfEdge he : hem.halfEdges) if (he.next == null || he.prev == null || he.next.prev != he) { ok=false; break; }
        SelfTest.check(ok, "half-edge next/prev consistent");
    }

    static void testCSG() {
        com.threedjava.mesh.Mesh a = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        com.threedjava.mesh.Mesh b = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        b.translate(new Vec3(5,0,0)); // disjoint

        // union combines
        com.threedjava.mesh.Mesh u = com.threedjava.mesh.CSG.union(a, b);
        SelfTest.check(u.vertexCount() >= a.vertexCount(), "csg union");
        // disjoint subtract returns A
        com.threedjava.mesh.Mesh s = com.threedjava.mesh.CSG.subtract(a, b);
        SelfTest.check(s.faceCount() == a.faceCount(), "csg subtract disjoint returns A");
        // disjoint intersect empty
        com.threedjava.mesh.Mesh i = com.threedjava.mesh.CSG.intersect(a, b);
        SelfTest.check(i.faceCount() == 0, "csg intersect disjoint empty");
        // boundsIntersect
        SelfTest.check(com.threedjava.mesh.CSG.boundsIntersect(a.bounds(), a.bounds()), "bounds intersect self");
    }


}
