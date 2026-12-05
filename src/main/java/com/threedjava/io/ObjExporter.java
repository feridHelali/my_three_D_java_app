package com.threedjava.io;

import com.threedjava.math.Mat4;
import com.threedjava.math.Vec3;
import com.threedjava.mesh.Face;
import com.threedjava.mesh.Mesh;
import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Wavefront OBJ export. 1-indexed; world transform applied; `o`/`g` names. */
public final class ObjExporter {

    private ObjExporter() { }

    public static void export(Mesh mesh, Path out, String name) throws IOException {
        mesh.rebuild();
        try (BufferedWriter w = Files.newBufferedWriter(out, StandardCharsets.UTF_8)) {
            w.write("# three_d_java OBJ export\n");
            w.write("o " + safe(name) + "\n");
            writeMesh(w, mesh, Mat4.identity(), 0);
        }
    }

    public static void export(Scene scene, Path out) throws IOException {
        String mtlName = out.getFileName().toString().replaceFirst("\\.obj$", "") + ".mtl";
        Path mtlPath = out.resolveSibling(mtlName);
        try (BufferedWriter w = Files.newBufferedWriter(out, StandardCharsets.UTF_8);
             BufferedWriter mw = Files.newBufferedWriter(mtlPath, StandardCharsets.UTF_8)) {
            w.write("# three_d_java OBJ export\n");
            w.write("mtllib " + mtlName + "\n");
            mw.write("# three_d_java MTL export\n");
            int base = 0;
            for (SceneObject obj : scene.objects()) {
                if (!obj.visible) continue;
                Mesh mesh = obj.mesh;
                mesh.rebuild();
                String mat = safe(obj.name) + "_mat";
                mw.write("newmtl " + mat + "\n");
                com.threedjava.math.Vec3 a = obj.material != null && obj.material.albedo != null ? obj.material.albedo : new com.threedjava.math.Vec3(0.8,0.8,0.8);
                mw.write("Kd " + fmt(a.x) + " " + fmt(a.y) + " " + fmt(a.z) + "\n");
                if (obj.material != null && obj.material.texturePath != null) mw.write("map_Kd " + obj.material.texturePath + "\n");
                w.write("o " + safe(obj.name) + "\n");
                w.write("g " + safe(obj.name) + "\n");
                w.write("usemtl " + mat + "\n");
                base += writeMesh(w, mesh, obj.modelMatrix(), base);
            }
        }
    }

    /** Writes verts + faces; returns number of vertices written. {@code indexBase} = verts before. */
    private static int writeMesh(BufferedWriter w, Mesh mesh, Mat4 model, int indexBase) throws IOException {
        int count = mesh.vertexCount();
        for (int i = 0; i < count; i++) {
            Vec3 p = model.transformPoint(mesh.vertex(i).position);
            w.write("v " + fmt(p.x) + " " + fmt(p.y) + " " + fmt(p.z) + "\n");
        }
        // Always write vt per vertex to keep indices aligned across objects.
        for (int i = 0; i < count; i++) {
            com.threedjava.mesh.Vertex vtx = mesh.vertex(i);
            double u = vtx.hasUv() ? vtx.u : 0.0;
            double vv = vtx.hasUv() ? vtx.v : 0.0;
            w.write("vt " + fmt(u) + " " + fmt(vv) + "\n");
        }
        for (Face f : mesh.faces()) {
            StringBuilder sb = new StringBuilder("f");
            for (int vid : f.verts) {
                int idx = indexBase + vid + 1;
                sb.append(' ').append(idx).append('/').append(idx);
            }
            w.write(sb + "\n");
        }
        return count;
    }

    private static String fmt(double d) {
        if (d == Math.rint(d) && !Double.isInfinite(d)) return Long.toString((long) d);
        return Double.toString(d);
    }

    private static String safe(String s) { return s == null ? "mesh" : s.replaceAll("\\s+", "_"); }
}
