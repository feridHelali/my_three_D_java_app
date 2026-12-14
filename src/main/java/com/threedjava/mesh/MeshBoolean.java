package com.threedjava.mesh;

/** S39.3b: extracted boolean kernel entry point (no behavior change). */
public final class MeshBoolean {
    private MeshBoolean() {}

    /** Naive boolean MVP (centroid classification, closed meshes). Not a full CSG kernel. */
    public static Mesh booleanOp(Mesh a, Mesh b, MeshOps.BooleanOp op) {
        if (a == null || b == null || op == null) throw new IllegalArgumentException("boolean args");
        final Mesh[] taRef = { a.copy() };
        final Mesh[] tbRef = { b.copy() };
        taRef[0].rebuild(); tbRef[0].rebuild();
        if (taRef[0].faceCount() == 0) return op == MeshOps.BooleanOp.UNION ? tbRef[0] : taRef[0].copy();
        if (tbRef[0].faceCount() == 0) return taRef[0].copy();
        MeshOps.triangulate(taRef[0]); MeshOps.triangulate(tbRef[0]);
        MeshOps.mergeVerticesByDistance(taRef[0], 1e-8);
        MeshOps.mergeVerticesByDistance(tbRef[0], 1e-8);
        MeshOps.cleanDegenerate(taRef[0]); MeshOps.cleanDegenerate(tbRef[0]);
        // disjoint fast path
        com.threedjava.math.Bounds ba = taRef[0].bounds();
        com.threedjava.math.Bounds bb = tbRef[0].bounds();
        boolean overlaps = ba.max().x >= bb.min().x - 1e-9 && ba.min().x <= bb.max().x + 1e-9
                && ba.max().y >= bb.min().y - 1e-9 && ba.min().y <= bb.max().y + 1e-9
                && ba.max().z >= bb.min().z - 1e-9 && ba.min().z <= bb.max().z + 1e-9;
        if (!overlaps) {
            if (op == MeshOps.BooleanOp.UNION) {
                Mesh merged = taRef[0].copy();
                int base = merged.vertexCount();
                for (int i = 0; i < tbRef[0].vertexCount(); i++) { com.threedjava.mesh.Vertex v = tbRef[0].vertex(i); merged.addVertex(v.position.x, v.position.y, v.position.z); com.threedjava.mesh.Vertex nv = merged.vertex(merged.vertexCount()-1); nv.u=v.u; nv.v=v.v; nv.normal=v.normal; }
                for (Face f : tbRef[0].faces()) { int[] ids = new int[f.verts.length]; for (int i=0;i<f.verts.length;i++) ids[i]=base+f.verts[i]; merged.addFace(ids); }
                merged.rebuild(); return merged;
            } else if (op == MeshOps.BooleanOp.DIFFERENCE) {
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
                MeshOps.splitIntersectingPairs(taRef[0], tbRef[0], maxFaces);
                MeshOps.splitIntersectingPairs(tbRef[0], taRef[0], maxFaces);
                // light plane-split pass to catch remaining straddlers
                MeshOps.splitMeshByPlanes(taRef[0], tbRef[0], maxFaces);
                MeshOps.splitMeshByPlanes(tbRef[0], taRef[0], maxFaces);
                MeshOps.triangulate(taRef[0]); MeshOps.triangulate(tbRef[0]);
            } catch (Exception ex) {
                // safe-fail: fall back to unsplit copies
                taRef[0] = taBackup;
                tbRef[0] = tbBackup;
            }
        }
        Mesh out = new Mesh();
        java.util.function.BiConsumer<Mesh,Boolean> appendA = (src, invert) -> {
            for (Face f : src.faces()) {
                if (MeshOps.faceArea(src, f) < 1e-10) continue;
                com.threedjava.math.Vec3 c = MeshOps.faceCenter(src, f);
                MeshOps.PointClass cls = MeshOps.classifyPoint(c, tbRef[0]);
                boolean keep = switch (op) {
                    case UNION -> (cls == MeshOps.PointClass.OUTSIDE || cls == MeshOps.PointClass.ON_SURFACE);
                    case DIFFERENCE -> (cls == MeshOps.PointClass.OUTSIDE);
                    case INTERSECT -> (cls == MeshOps.PointClass.INSIDE || cls == MeshOps.PointClass.ON_SURFACE);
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
                if (MeshOps.faceArea(src, f) < 1e-10) continue;
                com.threedjava.math.Vec3 c = MeshOps.faceCenter(src, f);
                MeshOps.PointClass cls = MeshOps.classifyPoint(c, taRef[0]);
                boolean keep = switch (op) {
                    case UNION -> (cls == MeshOps.PointClass.OUTSIDE); // drop ON_SURFACE to avoid coplanar duplicates
                    case DIFFERENCE -> (cls == MeshOps.PointClass.INSIDE);
                    case INTERSECT -> (cls == MeshOps.PointClass.INSIDE);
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
        appendB.accept(tbRef[0], op == MeshOps.BooleanOp.DIFFERENCE);
        MeshOps.weldByDistance(out, 1e-8);
        MeshOps.cleanDegenerate(out);
        MeshOps.deleteLooseVertices(out);
        out.rebuild();
        return out;
    }
}
