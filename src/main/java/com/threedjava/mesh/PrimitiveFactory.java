package com.threedjava.mesh;

import com.threedjava.math.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Blender-style primitive generators. **Z-up**, centered at origin, CCW front faces, no degenerate
 * faces, deterministic. Unit = 1.0.
 */
public final class PrimitiveFactory {

    private PrimitiveFactory() { }

    // ---------------------------------------------------------------- Cube / Box

    /** Cube of edge {@code size}, centered at origin. 8 verts / 6 quads / 12 edges. */
    public static Mesh cube(double size) { return box(size, size, size); }

    /** Box centered at origin. */
    public static Mesh box(double w, double h, double d) {
        double hx = w * 0.5, hy = h * 0.5, hz = d * 0.5;
        Mesh m = new Mesh();
        // 8 corners
        m.addVertex(-hx, -hy, -hz); // 0
        m.addVertex( hx, -hy, -hz); // 1
        m.addVertex( hx,  hy, -hz); // 2
        m.addVertex(-hx,  hy, -hz); // 3
        m.addVertex(-hx, -hy,  hz); // 4
        m.addVertex( hx, -hy,  hz); // 5
        m.addVertex( hx,  hy,  hz); // 6
        m.addVertex(-hx,  hy,  hz); // 7
        // 6 CCW faces (front = outward)
        m.addFace(0, 3, 2, 1); // bottom  -Z
        m.addFace(4, 5, 6, 7); // top     +Z
        m.addFace(0, 1, 5, 4); // front   -Y
        m.addFace(2, 3, 7, 6); // back    +Y
        m.addFace(1, 2, 6, 5); // right   +X
        m.addFace(0, 4, 7, 3); // left    -X
        m.rebuild();
        return m;
    }

    // ---------------------------------------------------------------- Plane / Grid

    /** Single quad plane on XY, centered, size 2 default; optional subdivisions. */
    public static Mesh plane(double size, int subX, int subY) {
        return grid(size, size, subX, subY);
    }

    /** Grid on XY (Z=0), centered; {@code subX}/{@code subY} cells. */
    public static Mesh grid(double sizeX, double sizeY, int subX, int subY) {
        subX = Math.max(1, subX);
        subY = Math.max(1, subY);
        Mesh m = new Mesh();
        int cols = subX + 1, rows = subY + 1;
        for (int j = 0; j < rows; j++) {
            double v = (double) j / subY;
            double y = -sizeY * 0.5 + v * sizeY;
            for (int i = 0; i < cols; i++) {
                double u = (double) i / subX;
                double x = -sizeX * 0.5 + u * sizeX;
                m.addVertex(x, y, 0.0);
            }
        }
        for (int j = 0; j < subY; j++) {
            for (int i = 0; i < subX; i++) {
                int a = j * cols + i;
                int b = j * cols + i + 1;
                int c = (j + 1) * cols + i + 1;
                int d = (j + 1) * cols + i;
                m.addFace(a, b, c, d); // CCW, +Z front
            }
        }
        m.rebuild();
        return m;
    }

    // ---------------------------------------------------------------- Circle

    /** Circle on XY; {@code fill} adds a center fan; boundary loop otherwise. */
    public static Mesh circle(double radius, int segments, boolean fill) {
        segments = Math.max(3, segments);
        Mesh m = new Mesh();
        for (int i = 0; i < segments; i++) {
            double theta = 2.0 * Math.PI * i / segments;
            m.addVertex(radius * Math.cos(theta), radius * Math.sin(theta), 0.0);
        }
        if (fill) {
            int center = m.addVertex(0.0, 0.0, 0.0);
            for (int i = 0; i < segments; i++) m.addFace(i, (i + 1) % segments, center);
        } else {
            int[] loop = new int[segments];
            for (int i = 0; i < segments; i++) loop[i] = i;
            m.addFace(loop);
        }
        m.rebuild();
        return m;
    }

    // ---------------------------------------------------------------- UV Sphere

    /** UV sphere, **Z-up** poles. segments>=3, rings>=2. */
    public static Mesh uvSphere(double radius, int segments, int rings) {
        segments = Math.max(3, segments);
        rings = Math.max(2, rings);
        Mesh m = new Mesh();
        // rings+1 latitude rings, segments longitude; ring 0 = +Z pole, ring 'rings' = -Z pole
        int[][] idx = new int[rings + 1][segments];
        for (int i = 0; i <= rings; i++) {
            double phi = Math.PI * i / rings; // 0..PI
            double z = radius * Math.cos(phi);
            double r = radius * Math.sin(phi);
            for (int j = 0; j < segments; j++) {
                double theta = 2.0 * Math.PI * j / segments;
                idx[i][j] = m.addVertex(r * Math.cos(theta), r * Math.sin(theta), z);
            }
        }
        for (int i = 0; i < rings; i++) {
            for (int j = 0; j < segments; j++) {
                int jn = (j + 1) % segments;
                int a = idx[i][j], b = idx[i][jn], c = idx[i + 1][jn], d = idx[i + 1][j];
                if (i == 0) {
                    m.addFace(a, c, d);            // top cap triangle (a is +Z pole)
                } else if (i == rings - 1) {
                    m.addFace(a, b, d);            // bottom cap triangle (d is -Z pole)
                } else {
                    m.addFace(a, b, c, d);         // quad
                }
            }
        }
        m.rebuild();
        return m;
    }

    // ---------------------------------------------------------------- Ico Sphere

    /** Icosphere: icosahedron + {@code subdivisions} midpoint splits, projected to {@code radius}. */
    public static Mesh icoSphere(double radius, int subdivisions) {
        subdivisions = Math.max(0, subdivisions);
        // base icosahedron
        double t = (1.0 + Math.sqrt(5.0)) * 0.5;
        List<Vec3> verts = new ArrayList<>();
        verts.add(new Vec3(-1,  t,  0)); verts.add(new Vec3( 1,  t,  0));
        verts.add(new Vec3(-1, -t,  0)); verts.add(new Vec3( 1, -t,  0));
        verts.add(new Vec3( 0, -1,  t)); verts.add(new Vec3( 0,  1,  t));
        verts.add(new Vec3( 0, -1, -t)); verts.add(new Vec3( 0,  1, -t));
        verts.add(new Vec3( t,  0, -1)); verts.add(new Vec3( t,  0,  1));
        verts.add(new Vec3(-t,  0, -1)); verts.add(new Vec3(-t,  0,  1));
        int[][] tris = {
                {0,11,5},{0,5,1},{0,1,7},{0,7,10},{0,10,11},
                {1,5,9},{5,11,4},{11,10,2},{10,7,6},{7,1,8},
                {3,9,4},{3,4,2},{3,2,6},{3,6,8},{3,8,9},
                {4,9,5},{2,4,11},{6,2,10},{8,6,7},{9,8,1}
        };

        // normalize base to radius
        for (int i = 0; i < verts.size(); i++) verts.set(i, verts.get(i).normalized().mul(radius));

        for (int s = 0; s < subdivisions; s++) {
            Map<Long, Integer> midCache = new HashMap<>();
            int[][] newTris = new int[tris.length * 4][3];
            int out = 0;
            for (int[] tri : tris) {
                int a = tri[0], b = tri[1], c = tri[2];
                int ab = midpoint(verts, midCache, a, b, radius);
                int bc = midpoint(verts, midCache, b, c, radius);
                int ca = midpoint(verts, midCache, c, a, radius);
                newTris[out++] = new int[]{a, ab, ca};
                newTris[out++] = new int[]{b, bc, ab};
                newTris[out++] = new int[]{c, ca, bc};
                newTris[out++] = new int[]{ab, bc, ca};
            }
            tris = newTris;
        }

        Mesh m = new Mesh();
        for (Vec3 v : verts) m.addVertex(v);
        for (int[] tri : tris) m.addFace(tri[0], tri[1], tri[2]);
        m.rebuild();
        return m;
    }

    private static int midpoint(List<Vec3> verts, Map<Long, Integer> cache, int a, int b, double radius) {
        long key = Mesh.edgeKey(a, b);
        Integer cached = cache.get(key);
        if (cached != null) return cached;
        Vec3 mid = verts.get(a).add(verts.get(b)).mul(0.5).normalized().mul(radius);
        int id = verts.size();
        verts.add(mid);
        cache.put(key, id);
        return id;
    }

    // ---------------------------------------------------------------- Cylinder

    /** Cylinder along Z, centered; radius, height, segments; optional caps. */
    public static Mesh cylinder(double radius, double height, int segments, boolean caps) {
        segments = Math.max(3, segments);
        double hz = height * 0.5;
        Mesh m = new Mesh();
        int[] bottom = new int[segments];
        int[] top = new int[segments];
        for (int j = 0; j < segments; j++) {
            double theta = 2.0 * Math.PI * j / segments;
            double x = radius * Math.cos(theta), y = radius * Math.sin(theta);
            bottom[j] = m.addVertex(x, y, -hz);
            top[j] = m.addVertex(x, y, +hz);
        }
        for (int j = 0; j < segments; j++) {
            int jn = (j + 1) % segments;
            m.addFace(bottom[j], bottom[jn], top[jn], top[j]); // side quad
        }
        if (caps) {
            int bc = m.addVertex(0.0, 0.0, -hz);
            int tc = m.addVertex(0.0, 0.0, +hz);
            for (int j = 0; j < segments; j++) {
                int jn = (j + 1) % segments;
                m.addFace(bc, bottom[jn], bottom[j]);   // bottom cap (-Z outward)
                m.addFace(tc, top[j], top[jn]);         // top cap (+Z outward)
            }
        }
        m.rebuild();
        return m;
    }

    // ---------------------------------------------------------------- Cone

    /** Cone along Z, centered at z=0 (base -h/2, apex +h/2); optional base cap. */
    public static Mesh cone(double radius, double height, int segments, boolean cap) {
        segments = Math.max(3, segments);
        double hz = height * 0.5;
        Mesh m = new Mesh();
        int[] base = new int[segments];
        for (int j = 0; j < segments; j++) {
            double theta = 2.0 * Math.PI * j / segments;
            base[j] = m.addVertex(radius * Math.cos(theta), radius * Math.sin(theta), -hz);
        }
        int apex = m.addVertex(0.0, 0.0, +hz);
        for (int j = 0; j < segments; j++) {
            int jn = (j + 1) % segments;
            m.addFace(base[j], base[jn], apex); // side triangle
        }
        if (cap) {
            int bc = m.addVertex(0.0, 0.0, -hz);
            for (int j = 0; j < segments; j++) {
                int jn = (j + 1) % segments;
                m.addFace(bc, base[jn], base[j]); // base cap (-Z outward)
            }
        }
        m.rebuild();
        return m;
    }

    // ---------------------------------------------------------------- Torus

    /** Torus on XY (Z-up); major radius to tube center; minor tube radius; segments. */
    public static Mesh torus(double majorRadius, double minorRadius, int majorSegments, int minorSegments) {
        majorSegments = Math.max(3, majorSegments);
        minorSegments = Math.max(3, minorSegments);
        Mesh m = new Mesh();
        int[][] idx = new int[majorSegments][minorSegments];
        for (int i = 0; i < majorSegments; i++) {
            double u = 2.0 * Math.PI * i / majorSegments;
            double cu = Math.cos(u), su = Math.sin(u);
            for (int j = 0; j < minorSegments; j++) {
                double v = 2.0 * Math.PI * j / minorSegments;
                double cv = Math.cos(v), sv = Math.sin(v);
                double x = (majorRadius + minorRadius * cv) * cu;
                double y = (majorRadius + minorRadius * cv) * su;
                double z = minorRadius * sv;
                idx[i][j] = m.addVertex(x, y, z);
            }
        }
        for (int i = 0; i < majorSegments; i++) {
            int in = (i + 1) % majorSegments;
            for (int j = 0; j < minorSegments; j++) {
                int jn = (j + 1) % minorSegments;
                m.addFace(idx[i][j], idx[in][j], idx[in][jn], idx[i][jn]);
            }
        }
        m.rebuild();
        return m;
    }

    // ---------------------------------------------------------------- dispatch

    /** Create a primitive with Blender defaults. */
    public static Mesh create(PrimitiveType type) {
        return switch (type) {
            case CUBE -> cube(2.0);
            case BOX -> box(2.0, 2.0, 2.0);
            case PLANE -> plane(2.0, 1, 1);
            case CIRCLE -> circle(1.0, 32, true);
            case UV_SPHERE -> uvSphere(1.0, 32, 16);
            case ICO_SPHERE -> icoSphere(1.0, 2);
            case CYLINDER -> cylinder(1.0, 2.0, 32, true);
            case CONE -> cone(1.0, 2.0, 32, true);
            case TORUS -> torus(1.0, 0.25, 48, 12);
            case GRID -> grid(2.0, 2.0, 10, 10);
        };
    }
}
