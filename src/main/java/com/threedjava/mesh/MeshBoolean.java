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
                splitIntersectingPairs(taRef[0], tbRef[0], maxFaces);
                splitIntersectingPairs(tbRef[0], taRef[0], maxFaces);
                // light plane-split pass to catch remaining straddlers
                splitMeshByPlanes(taRef[0], tbRef[0], maxFaces);
                splitMeshByPlanes(tbRef[0], taRef[0], maxFaces);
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
        return pointInTri(pp, a, b, c);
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

    static boolean pointInTri(com.threedjava.math.Vec3 p, com.threedjava.math.Vec3 a, com.threedjava.math.Vec3 b, com.threedjava.math.Vec3 c) {
        com.threedjava.math.Vec3 v0=c.sub(a), v1=b.sub(a), v2=p.sub(a);
        double dot00=v0.dot(v0), dot01=v0.dot(v1), dot02=v0.dot(v2), dot11=v1.dot(v1), dot12=v1.dot(v2);
        double denom = dot00*dot11 - dot01*dot01;
        if (Math.abs(denom) < 1e-12) return false;
        double inv = 1.0/denom;
        double u = (dot11*dot02 - dot01*dot12)*inv;
        double v = (dot00*dot12 - dot01*dot02)*inv;
        return u >= -1e-6 && v >= -1e-6 && (u+v) <= 1+1e-6;
    }

    static com.threedjava.math.Vec3 segPlaneIntersect(com.threedjava.math.Vec3 a, com.threedjava.math.Vec3 b, com.threedjava.math.Vec3 p0, com.threedjava.math.Vec3 n) {
        double da = n.dot(a.sub(p0));
        double db = n.dot(b.sub(p0));
        if ((da > 1e-8 && db > 1e-8) || (da < -1e-8 && db < -1e-8)) return null;
        double denom = da - db;
        if (Math.abs(denom) < 1e-12) return null;
        double t = da / denom;
        if (t < -1e-6 || t > 1+1e-6) return null;
        return a.add(b.sub(a).mul(t));
    }

    static void splitTriByPoints(Mesh mesh, int[] tri, java.util.List<com.threedjava.math.Vec3> points, java.util.List<int[]> out, int maxFaces) {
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


    static void splitIntersectingPairs(Mesh mesh, Mesh cutter, int maxFaces) {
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
        MeshOps.mergeVerticesByDistance(mesh, 1e-6);
        MeshOps.cleanDegenerate(mesh);
        mesh.rebuild();
    }

    static void splitMeshByPlanes(Mesh mesh, Mesh cutter, int maxFaces) {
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
        MeshOps.mergeVerticesByDistance(mesh, 1e-6);
        MeshOps.cleanDegenerate(mesh);
        mesh.rebuild();
    }

}
