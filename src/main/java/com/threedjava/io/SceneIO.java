package com.threedjava.io;

import com.threedjava.math.Vec3;
import com.threedjava.mesh.Face;
import com.threedjava.mesh.Mesh;
import com.threedjava.mesh.Vertex;
import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Native scene persistence. Simple line-based text format (no external JSON). No shading. 
 */
public final class SceneIO {

    public static final String FORMAT = "three_d_java-scene";
    public static final int VERSION = 1;

    private SceneIO() { }

    public static void save(Scene scene, Path out) throws IOException {
        try (BufferedWriter w = Files.newBufferedWriter(out, StandardCharsets.UTF_8)) {
            w.write(FORMAT + " " + VERSION + "\n");
            w.write("camera " + scene.camera().target.x + " " + scene.camera().target.y + " " + scene.camera().target.z
                    + " " + scene.camera().distance + " " + scene.camera().yaw + " " + scene.camera().pitch + "\n");
            for (SceneObject o : scene.objects()) {
                w.write("object " + safe(o.name) + " " + o.transform.position.x + " " + o.transform.position.y + " " + o.transform.position.z
                        + " " + o.transform.rotation.x + " " + o.transform.rotation.y + " " + o.transform.rotation.z
                        + " " + o.transform.scale.x + " " + o.transform.scale.y + " " + o.transform.scale.z + "\n");
                w.write("shading " + (o.smoothShading ? "smooth" : "flat") + "\n");
                if (o.material != null && o.material.albedo != null) {
                    String tex = o.material.texturePath == null ? "-" : o.material.texturePath.replace("\\", "/").replace(" ", "%20");
                    w.write("material " + o.material.albedo.x + " " + o.material.albedo.y + " " + o.material.albedo.z + " " + tex + "\n");
                }
                Mesh m = o.mesh; m.rebuild();
                w.write("mesh " + m.vertexCount() + " " + m.faceCount() + "\n");
                for (Vertex v : m.vertices()) w.write("v " + v.position.x + " " + v.position.y + " " + v.position.z + "\n");
                for (Face f : m.faces()) {
                    StringBuilder sb = new StringBuilder("f");
                    for (int vid : f.verts) sb.append(' ').append(vid);
                    w.write(sb + "\n");
                }
                w.write("end\n");
            }
        }
    }

    public static Scene load(Path in) throws IOException {
        Scene scene = new Scene();
        String[] lines = Files.readString(in, StandardCharsets.UTF_8).split("\n");
        SceneObject current = null; Mesh currentMesh = null;
        for (String raw : lines) {
            String line = raw.trim(); if (line.isEmpty()) continue;
            String[] t = line.split("\\s+");
            switch (t[0]) {
                case FORMAT -> { }
                case "camera" -> {
                    if (t.length >= 7) {
                        scene.camera().target = new Vec3(parse(t[1]), parse(t[2]), parse(t[3]));
                        scene.camera().distance = parse(t[4]); scene.camera().yaw = parse(t[5]); scene.camera().pitch = parse(t[6]);
                    }
                }
                case "object" -> {
                    currentMesh = new Mesh();
                    current = new SceneObject(scene.objects().size(), t.length > 1 ? t[1].replace('_', ' ') : "object", currentMesh);
                    if (t.length >= 11) {
                        current.transform.position = new Vec3(parse(t[2]), parse(t[3]), parse(t[4]));
                        current.transform.rotation = new Vec3(parse(t[5]), parse(t[6]), parse(t[7]));
                        current.transform.scale = new Vec3(parse(t[8]), parse(t[9]), parse(t[10]));
                    }
                    scene.add(current);
                }
                case "shading" -> { if (current != null && t.length >= 2) current.smoothShading = "smooth".equalsIgnoreCase(t[1]); }
                case "material" -> {
                    if (current != null && t.length >= 4) {
                        current.material.albedo = new Vec3(parse(t[1]), parse(t[2]), parse(t[3]));
                        if (t.length >= 5 && !"-".equals(t[4])) {
                            current.material.texturePath = t[4].replace("%20", " ");
                            try {
                                java.nio.file.Path tp = java.nio.file.Path.of(current.material.texturePath);
                                if (java.nio.file.Files.exists(tp)) current.material.texture = javax.imageio.ImageIO.read(tp.toFile());
                            } catch (Exception ignored) { }
                        }
                    }
                }
                case "mesh" -> { }
                case "v" -> { if (currentMesh != null && t.length >= 4) currentMesh.addVertex(parse(t[1]), parse(t[2]), parse(t[3])); }
                case "f" -> {
                    if (currentMesh != null && t.length >= 4) {
                        int[] fv = new int[t.length - 1]; for (int i = 1; i < t.length; i++) fv[i - 1] = Integer.parseInt(t[i]);
                        currentMesh.addFace(fv);
                    }
                }
                case "end" -> { if (currentMesh != null) currentMesh.rebuild(); currentMesh = null; current = null; }
                default -> { }
            }
        }
        return scene;
    }

    private static double parse(String s) { return Double.parseDouble(s); }
    private static String safe(String s) { return s == null ? "object" : s.replaceAll("\\s+", "_"); }
}
