package com.threedjava.io;

import com.threedjava.math.Vec3;
import com.threedjava.mesh.Mesh;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** ASCII STL export (triangulated). No shading. */
public final class StlExporter {

    private StlExporter() { }

    public static void export(Mesh mesh, Path out, String name) throws IOException {
        mesh.rebuild();
        try (BufferedWriter w = Files.newBufferedWriter(out, StandardCharsets.UTF_8)) {
            w.write("solid " + safe(name) + "\n");
            for (int[] tri : mesh.triangulated()) {
                Vec3 a = mesh.vertex(tri[0]).position, b = mesh.vertex(tri[1]).position, c = mesh.vertex(tri[2]).position;
                Vec3 n = b.sub(a).cross(c.sub(a)).normalized();
                w.write(" facet normal " + n.x + " " + n.y + " " + n.z + "\n");
                w.write("  outer loop\n");
                w.write("   vertex " + a.x + " " + a.y + " " + a.z + "\n");
                w.write("   vertex " + b.x + " " + b.y + " " + b.z + "\n");
                w.write("   vertex " + c.x + " " + c.y + " " + c.z + "\n");
                w.write("  endloop\n");
                w.write(" endfacet\n");
            }
            w.write("endsolid " + safe(name) + "\n");
        }
    }

    private static String safe(String s) { return s == null ? "mesh" : s.replaceAll("\\s+", "_"); }
}
