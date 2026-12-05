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
        List<double[]> uvs = new ArrayList<>();
        List<int[]> faces = new ArrayList<>();
        List<int[]> faceUvIdx = new ArrayList<>();

        try (BufferedReader r = Files.newBufferedReader(in, StandardCharsets.UTF_8)) {
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] tok = line.split("\\s+");
                if (tok.length == 0) continue;
                switch (tok[0]) {
                    case "v" -> {
                        if (tok.length >= 4) verts.add(new double[]{parse(tok[1]), parse(tok[2]), parse(tok[3])});
                    }
                    case "vt" -> {
                        if (tok.length >= 3) uvs.add(new double[]{parse(tok[1]), parse(tok[2])});
                    }
                    case "f" -> {
                        List<Integer> poly = new ArrayList<>();
                        List<Integer> polyUv = new ArrayList<>();
                        for (int i = 1; i < tok.length; i++) {
                            int[] vi = parseIndexPair(tok[i], verts.size(), uvs.size());
                            if (vi[0] >= 0) { poly.add(vi[0]); polyUv.add(vi[1]); }
                        }
                        // fan triangulate n-gon
                        for (int i = 1; i + 1 < poly.size(); i++) {
                            faces.add(new int[]{poly.get(0), poly.get(i), poly.get(i + 1)});
                            faceUvIdx.add(new int[]{polyUv.get(0), polyUv.get(i), polyUv.get(i + 1)});
                        }
                    }
                    default -> { /* ignore vn/o/g/s/usemtl/mtllib ... */ }
                }
            }
        }

        Mesh mesh = new Mesh();
        for (double[] v : verts) mesh.addVertex(v[0], v[1], v[2]);
        for (int i = 0; i < faces.size(); i++) {
            int[] f = faces.get(i);
            if (f[0] != f[1] && f[1] != f[2] && f[0] != f[2]) {
                mesh.addFace(f);
                int[] uv = faceUvIdx.get(i);
                for (int k = 0; k < 3; k++) {
                    int uvIdx = uv[k];
                    if (uvIdx >= 0 && uvIdx < uvs.size() && f[k] >= 0 && f[k] < mesh.vertexCount()) {
                        mesh.vertex(f[k]).u = uvs.get(uvIdx)[0];
                        mesh.vertex(f[k]).v = uvs.get(uvIdx)[1];
                    }
                }
            }
        }
        mesh.rebuild();
        return mesh;
    }

    private static double parse(String s) { return Double.parseDouble(s); }

    /** OBJ index: 1-based positive; negative = relative from end; 'a/b/c' -> vertex part. */
    private static int parseIndex(String token, int vertCount) {
        return parseIndexPair(token, vertCount, 0)[0];
    }

    private static int[] parseIndexPair(String token, int vertCount, int uvCount) {
        String[] parts = token.split("/", -1);
        int vi = parseOne(parts.length > 0 ? parts[0] : "", vertCount);
        int vti = (parts.length > 1 && !parts[1].isEmpty()) ? parseOne(parts[1], uvCount) : -1;
        return new int[]{vi, vti};
    }

    private static int parseOne(String s, int count) {
        if (s.isEmpty()) return -1;
        int i = Integer.parseInt(s);
        if (i > 0) return i - 1;
        if (i < 0) return count + i;
        return -1;
    }
}
