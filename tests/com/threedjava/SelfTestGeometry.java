package com.threedjava;

import com.threedjava.math.Vec3;
import com.threedjava.mesh.Face;
import com.threedjava.mesh.Mesh;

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


    static void testMeshOpsRobustness() {
        // weld by distance
        Mesh w = new Mesh();
        w.addVertex(0,0,0); w.addVertex(0,0,0); w.addVertex(1,0,0); w.addVertex(0,1,0);
        w.addFace(0,2,3); w.addFace(1,2,3);
        int removed = com.threedjava.mesh.MeshOps.weldByDistance(w, 0.001);
        SelfTest.check(removed > 0, "weld removes duplicate vertices");
        SelfTest.check(w.vertexCount() == 3, "weld collapses to 3 verts");
        SelfTest.checkNoDegenerate(w, "weld result");

        // decimate
        Mesh d = com.threedjava.mesh.PrimitiveFactory.uvSphere(1.0, 12, 8);
        int before = d.faceCount();
        com.threedjava.mesh.MeshOps.decimate(d, 0.5);
        SelfTest.check(d.faceCount() < before, "decimate reduces face count");
        SelfTest.check(d.faceCount() > 0, "decimate keeps faces");
        SelfTest.checkNoDegenerate(d, "decimate result");

        // clean degenerate
        Mesh c = new Mesh();
        c.addVertex(0,0,0); c.addVertex(1,0,0); c.addVertex(0,1,0); c.addVertex(0,0,0);
        c.addFace(0,1,2); c.addFace(0,1,3); // degenerate second face (duplicate index)
        int cleaned = com.threedjava.mesh.MeshOps.cleanDegenerate(c);
        SelfTest.check(cleaned >= 1, "cleanDegenerate removes bad face");
        SelfTest.check(c.faceCount() == 1, "cleanDegenerate keeps valid face");

        // solidify
        Mesh s = com.threedjava.mesh.PrimitiveFactory.plane(2.0, 1, 1);
        int facesBefore = s.faceCount();
        com.threedjava.mesh.MeshOps.solidify(s, 0.2);
        SelfTest.check(s.faceCount() > facesBefore, "solidify adds faces");
        SelfTest.check(s.vertexCount() == 8, "solidify doubles plane verts");
        SelfTest.checkNoDegenerate(s, "solidify result");

        // shrink/fatten
        Mesh sf = com.threedjava.mesh.PrimitiveFactory.cube(1.0);
        com.threedjava.math.Vec3 p0 = sf.vertex(0).position;
        com.threedjava.mesh.MeshOps.shrinkFatten(sf, 0.1);
        SelfTest.check(sf.vertex(0).position.distance(p0) > 1e-6, "shrink/fatten moves vertices");
        SelfTest.checkNoDegenerate(sf, "shrink/fatten result");

        // boolean MVP (naive centroid classification)
        Mesh ba = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        Mesh bb = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        Mesh bu = com.threedjava.mesh.MeshOps.booleanOp(ba, bb, com.threedjava.mesh.MeshOps.BooleanOp.UNION);
        SelfTest.check(bu.faceCount() > 0, "boolean union produces faces");
        SelfTest.checkNoDegenerate(bu, "boolean union result");
        Mesh bi = com.threedjava.mesh.MeshOps.booleanOp(ba, bb, com.threedjava.mesh.MeshOps.BooleanOp.INTERSECT);
        SelfTest.check(bi.faceCount() > 0, "boolean intersect produces faces");
        SelfTest.checkNoDegenerate(bi, "boolean intersect result");
        Mesh bdA = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        Mesh bdB = com.threedjava.mesh.PrimitiveFactory.cube(1.0);
        Mesh bd = com.threedjava.mesh.MeshOps.booleanOp(bdA, bdB, com.threedjava.mesh.MeshOps.BooleanOp.DIFFERENCE);
        SelfTest.check(bd.faceCount() > 0, "boolean difference produces faces");
        SelfTest.checkNoDegenerate(bd, "boolean difference result");

        // S38.3 coplanar/touching cases (conservative policy)
        Mesh ca = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        Mesh cb = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        for (com.threedjava.mesh.Vertex v : cb.vertices()) v.position = v.position.add(new com.threedjava.math.Vec3(2,0,0)); // touching at face
        cb.rebuild();
        Mesh cuTouch = com.threedjava.mesh.MeshOps.booleanOp(ca.copy(), cb.copy(), com.threedjava.mesh.MeshOps.BooleanOp.UNION);
        SelfTest.check(cuTouch.faceCount() > 0, "boolean union touching coplanar faces produces faces");
        SelfTest.checkNoDegenerate(cuTouch, "boolean union touching coplanar result");
        Mesh cdTouch = com.threedjava.mesh.MeshOps.booleanOp(ca.copy(), cb.copy(), com.threedjava.mesh.MeshOps.BooleanOp.DIFFERENCE);
        SelfTest.check(cdTouch.faceCount() > 0, "boolean difference touching coplanar faces produces faces");
        SelfTest.checkNoDegenerate(cdTouch, "boolean difference touching coplanar result");
        Mesh ciTouch = com.threedjava.mesh.MeshOps.booleanOp(ca.copy(), cb.copy(), com.threedjava.mesh.MeshOps.BooleanOp.INTERSECT);
        // touching only at a plane: intersection may be empty in this MVP
        SelfTest.checkNoDegenerate(ciTouch, "boolean intersect touching coplanar result no degenerate");

        Mesh poke = com.threedjava.mesh.PrimitiveFactory.plane(1.0, 1, 1);
        int pokeFacesBefore = poke.faceCount();
        for (com.threedjava.mesh.Face f : poke.faces()) f.selected = true;
        com.threedjava.mesh.MeshOps.pokeSelectedFaces(poke);
        SelfTest.check(poke.faceCount() > pokeFacesBefore, "poke faces increases face count");
        SelfTest.check(poke.vertexCount() > 4, "poke faces adds center vertices");
        SelfTest.checkNoDegenerate(poke, "poke result");

        Mesh mk = new com.threedjava.mesh.Mesh();
        mk.addVertex(new com.threedjava.math.Vec3(0,0,0));
        mk.addVertex(new com.threedjava.math.Vec3(1,0,0));
        mk.addVertex(new com.threedjava.math.Vec3(1,1,0));
        mk.addVertex(new com.threedjava.math.Vec3(0,1,0));
        for (com.threedjava.mesh.Vertex v : mk.vertices()) v.selected = true;
        SelfTest.check(com.threedjava.mesh.MeshOps.makeFaceFromSelected(mk), "make face from selected vertices");
        SelfTest.check(mk.faceCount() == 1, "make face creates one face");
        SelfTest.checkNoDegenerate(mk, "make face result");

        Mesh lpA = com.threedjava.mesh.PrimitiveFactory.cube(1.0);
        Mesh lpB = com.threedjava.mesh.PrimitiveFactory.cube(1.0);
        com.threedjava.mesh.MeshOps.applyTransform(lpB, com.threedjava.math.Mat4.translation(new com.threedjava.math.Vec3(5,0,0)));
        com.threedjava.mesh.MeshOps.merge(lpA, lpB);
        java.util.List<Mesh> parts = com.threedjava.mesh.MeshOps.separateLooseParts(lpA);
        SelfTest.check(parts.size() == 2, "separate loose parts finds 2 components");
    }

}
