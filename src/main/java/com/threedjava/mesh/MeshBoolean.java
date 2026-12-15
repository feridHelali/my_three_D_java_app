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
                if (MeshOps.faceArea(src, f) < 1e-10) continue;
                com.threedjava.math.Vec3 c = MeshOps.faceCenter(src, f);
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
        appendB.accept(tbRef[0], op == MeshOps.BooleanOp.DIFFERENCE);
        MeshOps.weldByDistance(out, 1e-8);
        MeshOps.cleanDegenerate(out);
        MeshOps.deleteLooseVertices(out);
        out.rebuild();
        return out;
    }
    enum PointClass { INSIDE, OUTSIDE, ON_SURFACE }

    static PointClass classifyPoint(com.threedjava.math.Vec3 p, Mesh mesh) {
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

    static boolean pointOnTriangle(com.threedjava.math.Vec3 p, com.threedjava.math.Vec3 a, com.threedjava.math.Vec3 b, com.threedjava.math.Vec3 c, double eps) {
        com.threedjava.math.Vec3 n = b.sub(a).cross(c.sub(a));
        double nn = n.length();
        if (nn < 1e-12) return false;
        n = n.mul(1.0/nn);
        double dist = Math.abs(n.dot(p.sub(a)));
        if (dist > eps) return false;
        // project p onto plane and test barycentric
        com.threedjava.math.Vec3 pp = p.sub(n.mul(n.dot(p.sub(a))));
        return MeshOps.pointInTri(pp, a, b, c);
    }

    static boolean pointInsideMesh(com.threedjava.math.Vec3 p, Mesh mesh) {
        return classifyPoint(p, mesh) == PointClass.INSIDE;
    }

    static boolean pointInsideMeshRay(com.threedjava.math.Vec3 p, Mesh mesh) {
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

    static boolean isNearTriEdge(com.threedjava.math.Vec3 p, com.threedjava.math.Vec3 a, com.threedjava.math.Vec3 b, com.threedjava.math.Vec3 c) {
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

    static Double rayTriangle(com.threedjava.math.Vec3 orig, com.threedjava.math.Vec3 dir, com.threedjava.math.Vec3 a, com.threedjava.math.Vec3 b, com.threedjava.math.Vec3 c) {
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

}
