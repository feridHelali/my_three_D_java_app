package com.threedjava.io;

import com.threedjava.mesh.Mesh;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** STL import (ASCII). Triangles are loaded as faces; vertices are merged by distance. */
public final class StlImporter {

    private StlImporter() { }

    public static Mesh importAscii(Path path) throws IOException {
        Mesh mesh = new Mesh();
        try (BufferedReader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line;
            double[] tri = new double[9];
            int n = 0;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (!line.startsWith("vertex")) continue;
                String[] parts = line.split("\\s+");
                if (parts.length < 4) continue;
                tri[n++] = Double.parseDouble(parts[1]);
                tri[n++] = Double.parseDouble(parts[2]);
                tri[n++] = Double.parseDouble(parts[3]);
                if (n == 9) {
                    int v0 = addOrFind(mesh, tri[0], tri[1], tri[2]);
                    int v1 = addOrFind(mesh, tri[3], tri[4], tri[5]);
                    int v2 = addOrFind(mesh, tri[6], tri[7], tri[8]);
                    if (v0 != v1 && v1 != v2 && v0 != v2) mesh.addFace(v0, v1, v2);
                    n = 0;
                }
            }
        }
        mesh.rebuild();
        return mesh;
    }

    private static int addOrFind(Mesh mesh, double x, double y, double z) {
        // simple linear scan; ok for MVP
        for (int i = 0; i < mesh.vertexCount(); i++) {
            com.threedjava.math.Vec3 p = mesh.vertex(i).position;
            if (Math.abs(p.x-x) < 1e-6 && Math.abs(p.y-y) < 1e-6 && Math.abs(p.z-z) < 1e-6) return i;
        }
        return mesh.addVertex(x, y, z);
    }
}
