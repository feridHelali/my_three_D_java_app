package com.threedjava.io;

import com.threedjava.mesh.Mesh;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal Wavefront OBJ import scaffold: reads {@code v}, {@code f} (ignores {@code vn}/{@code vt},
 * negative indices handled, {@code v/vt/vn} split), fan-triangulates n-gons, rebuilds.
 */
public final class ObjImporter {

    private ObjImporter() { }

    public static Mesh importMesh(Path in) throws IOException {
        List<double[]> verts = new ArrayList<>();
        List<int[]> faces = new ArrayList<>();

        try (BufferedReader r = Files.newBufferedReader(in, StandardCharsets.UTF_8)) {
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] tok = line.split("\\s+");
                if (tok.length == 0) continue;
                switch (tok[0]) {
                    case "v" -> {
                        if (tok.length >= 4) {
                            verts.add(new double[]{parse(tok[1]), parse(tok[2]), parse(tok[3])});
                        }
                    }
                    case "f" -> {
                        List<Integer> poly = new ArrayList<>();
                        for (int i = 1; i < tok.length; i++) {
                            int idx = parseIndex(tok[i], verts.size());
                            if (idx >= 0) poly.add(idx);
                        }
                        // fan triangulate n-gon
                        for (int i = 1; i + 1 < poly.size(); i++) {
                            faces.add(new int[]{poly.get(0), poly.get(i), poly.get(i + 1)});
                        }
                    }
                    default -> { /* ignore vn/vt/o/g/s/usemtl/mtllib ... */ }
                }
            }
        }

        Mesh mesh = new Mesh();
        for (double[] v : verts) mesh.addVertex(v[0], v[1], v[2]);
        for (int[] f : faces) {
            if (f[0] != f[1] && f[1] != f[2] && f[0] != f[2]) mesh.addFace(f);
        }
        mesh.rebuild();
        return mesh;
    }

    private static double parse(String s) { return Double.parseDouble(s); }

    /** OBJ index: 1-based positive; negative = relative from end; 'a/b/c' -> vertex part. */
    private static int parseIndex(String token, int vertCount) {
        int slash = token.indexOf('/');
        String vpart = slash >= 0 ? token.substring(0, slash) : token;
        if (vpart.isEmpty()) return -1;
        int i = Integer.parseInt(vpart);
        if (i > 0) return i - 1;            // 1-based -> 0-based
        if (i < 0) return vertCount + i;    // relative
        return -1;
    }
}
