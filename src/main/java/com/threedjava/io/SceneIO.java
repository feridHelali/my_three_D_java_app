package com.threedjava.io;

import com.threedjava.animation.Animation;
import com.threedjava.animation.Keyframe;
import com.threedjava.math.Vec3;
import com.threedjava.mesh.Face;
import com.threedjava.mesh.Mesh;
import com.threedjava.mesh.Vertex;
import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;
import com.threedjava.scene.Transform;

import java.util.List;
import java.util.Map;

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
    public static final int VERSION = 3;

    private SceneIO() { }

    public static void save(Scene scene, Path out) throws IOException { save(scene, null, out); }

    public static void save(Scene scene, Animation anim, Path out) throws IOException {
        try (BufferedWriter w = Files.newBufferedWriter(out, StandardCharsets.UTF_8)) {
            w.write("scene_settings " + (scene.proportionalEdit() ? 1 : 0) + " " + scene.proportionalRadius() + " " + (scene.autoKey() ? 1 : 0) + "\n");
            w.write(FORMAT + " " + VERSION + "\n");
            w.write("camera " + scene.camera().target.x + " " + scene.camera().target.y + " " + scene.camera().target.z
                    + " " + scene.camera().distance + " " + scene.camera().yaw + " " + scene.camera().pitch
                    + " " + (scene.camera().orthographic ? 1 : 0) + " " + scene.camera().orthoScale + "\n");
            java.util.Map<SceneObject,Integer> objIndex = new java.util.IdentityHashMap<>();
            for (int i = 0; i < scene.objects().size(); i++) objIndex.put(scene.objects().get(i), i);
            for (SceneObject o : scene.objects()) {
                w.write("object " + safe(o.name) + " " + o.transform.position.x + " " + o.transform.position.y + " " + o.transform.position.z
                        + " " + o.transform.rotation.x + " " + o.transform.rotation.y + " " + o.transform.rotation.z
                        + " " + o.transform.scale.x + " " + o.transform.scale.y + " " + o.transform.scale.z + "\n");
                w.write("shading " + (o.smoothShading ? "smooth" : "flat") + "\n");
                w.write("visible " + (o.visible ? "1" : "0") + "\n");
                w.write("showWire " + (o.showWire ? "1" : "0") + "\n");
                int parentIdx = (o.parent == null) ? -1 : objIndex.getOrDefault(o.parent, -1);
                w.write("parent " + parentIdx + "\n");
                for (com.threedjava.mesh.Modifier mod : o.modifiers) {
                    if (mod instanceof com.threedjava.mesh.MirrorModifier mm) w.write("modifier mirror " + mm.axis + " " + mm.mergeSeam + " " + mm.enabled + "\n");
                    else if (mod instanceof com.threedjava.mesh.SubdivisionModifier sm) w.write("modifier subdiv " + sm.levels + " " + sm.enabled + " " + sm.catmullClark + "\n");
                    else if (mod instanceof com.threedjava.mesh.ArrayModifier am) w.write("modifier array " + am.count + " " + am.offset.x + " " + am.offset.y + " " + am.offset.z + " " + am.enabled + "\n");
                    else if (mod instanceof com.threedjava.mesh.BevelModifier bm) w.write("modifier bevel " + bm.amount + " " + bm.height + " " + bm.enabled + "\n");
                    else if (mod instanceof com.threedjava.mesh.TriangulateModifier tm) w.write("modifier triangulate " + tm.enabled + "\n");
                    else if (mod instanceof com.threedjava.mesh.SolidifyModifier sm2) w.write("modifier solidify " + sm2.thickness + " " + sm2.enabled + "\n");
                    else if (mod instanceof com.threedjava.mesh.SmoothModifier smo) w.write("modifier smooth " + smo.iterations + " " + smo.factor + " " + smo.enabled + "\n");
                    else if (mod instanceof com.threedjava.mesh.WeldModifier wm) w.write("modifier weld " + wm.epsilon + " " + wm.enabled + "\n");
                    else if (mod instanceof com.threedjava.mesh.DisplaceModifier dm) w.write("modifier displace " + dm.strength + " " + dm.frequency + " " + dm.enabled + "\n");
                    else if (mod instanceof com.threedjava.mesh.DecimateModifier dec) w.write("modifier decimate " + dec.ratio + " " + dec.enabled + "\n");
                }
                if (o.material != null && o.material.albedo != null) {
                    String tex = o.material.texturePath == null ? "-" : o.material.texturePath.replace("\\", "/").replace(" ", "%20");
                    w.write("material " + o.material.albedo.x + " " + o.material.albedo.y + " " + o.material.albedo.z + " " + tex + " " + o.material.metallic + " " + o.material.roughness + "\n");
                }
                // Serialization only needs positions/UVs and face vertex ids, so do
                // not rebuild topology here: Mesh.edges() rebuilds lazily from the
                // render thread, and two concurrent rebuilds corrupt the edge list.
                Mesh m = o.mesh;
                w.write("mesh " + m.vertexCount() + " " + m.faceCount() + "\n");
                for (Vertex v : m.vertices()) {
                    if (v.hasUv()) w.write("v " + v.position.x + " " + v.position.y + " " + v.position.z + " " + v.u + " " + v.v + "\n");
                    else w.write("v " + v.position.x + " " + v.position.y + " " + v.position.z + "\n");
                }
                for (Face f : m.faces()) {
                    StringBuilder sb = new StringBuilder("f");
                    for (int vid : f.verts) sb.append(' ').append(vid);
                    w.write(sb + "\n");
                }
                w.write("end\n");
            }
            if (anim != null) {
                w.write("anim " + anim.frameCount + " " + anim.fps + " " + anim.currentFrame + " " + anim.interpolation.name() + "\n");
                for (com.threedjava.animation.Animation.Marker mk : anim.markers()) {
                    w.write("marker " + mk.frame + " " + safe(mk.name) + "\n");
                }
                for (Map.Entry<String, List<Keyframe>> en : anim.tracks().entrySet()) {
                    w.write("track " + safe(en.getKey()) + "\n");
                    for (Keyframe k : en.getValue()) {
                        Transform tr = k.transform;
                        w.write("key " + k.frame
                                + " " + tr.position.x + " " + tr.position.y + " " + tr.position.z
                                + " " + tr.rotation.x + " " + tr.rotation.y + " " + tr.rotation.z
                                + " " + tr.scale.x + " " + tr.scale.y + " " + tr.scale.z + "\n");
                    }
                    w.write("endtrack\n");
                }
                w.write("endanim\n");
            }
        }
    }

    public static Scene load(Path in) throws IOException { return load(in, null); }

    public static Scene load(Path in, Animation anim) throws IOException {
        Scene scene = new Scene();
        String[] lines = Files.readString(in, StandardCharsets.UTF_8).split("\n");
        SceneObject current = null; Mesh currentMesh = null;
        String currentTrack = null;
        boolean inAnim = false;
        java.util.Map<SceneObject,Integer> pendingParent = new java.util.HashMap<>();
        if (anim != null) {
            anim.keyframes().clear(); anim.tracks().clear(); anim.markers().clear();
            anim.setCurrentFrame(0);
            anim.frameCount = Animation.DEFAULT_FRAME_COUNT;
            anim.fps = Animation.DEFAULT_FPS;
            anim.interpolation = com.threedjava.animation.Interpolation.LINEAR;
        }
        for (String raw : lines) {
            String line = raw.trim(); if (line.isEmpty()) continue;
            String[] t = line.split("\\s+");
            switch (t[0]) {
                case FORMAT -> { }
                case "camera" -> {
                    if (t.length >= 7) {
                        scene.camera().target = new Vec3(parse(t[1]), parse(t[2]), parse(t[3]));
                        scene.camera().distance = parse(t[4]); scene.camera().yaw = parse(t[5]); scene.camera().pitch = parse(t[6]);
                        if (t.length >= 9) { scene.camera().orthographic = "1".equals(t[7]) || "true".equalsIgnoreCase(t[7]); scene.camera().orthoScale = parse(t[8]); }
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
                case "visible" -> { if (current != null && t.length >= 2) current.visible = !"0".equals(t[1]); }
                case "showWire" -> { if (current != null && t.length >= 2) current.showWire = "1".equals(t[1]) || "true".equalsIgnoreCase(t[1]); }
                case "parent" -> { if (current != null && t.length >= 2) { try { pendingParent.put(current, Integer.parseInt(t[1])); } catch (Exception ignored) {} } }
                case "modifier" -> {
                    if (current != null && t.length >= 2) {
                        String kind = t[1];
                        try {
                            if ("mirror".equals(kind) && t.length >= 5) {
                                com.threedjava.mesh.MirrorModifier m = new com.threedjava.mesh.MirrorModifier(com.threedjava.mesh.Axis.valueOf(t[2]));
                                m.mergeSeam = Boolean.parseBoolean(t[3]); m.enabled = Boolean.parseBoolean(t[4]); current.modifiers.add(m);
                            } else if ("subdiv".equals(kind) && t.length >= 4) {
                                com.threedjava.mesh.SubdivisionModifier m = new com.threedjava.mesh.SubdivisionModifier(Integer.parseInt(t[2]));
                                m.enabled = Boolean.parseBoolean(t[3]);
                                if (t.length >= 5) m.catmullClark = Boolean.parseBoolean(t[4]);
                                current.modifiers.add(m);
                            } else if ("array".equals(kind) && t.length >= 7) {
                                com.threedjava.mesh.ArrayModifier m = new com.threedjava.mesh.ArrayModifier(Integer.parseInt(t[2]), new com.threedjava.math.Vec3(parse(t[3]), parse(t[4]), parse(t[5])));
                                m.enabled = Boolean.parseBoolean(t[6]); current.modifiers.add(m);
                            } else if ("bevel".equals(kind) && t.length >= 5) {
                                com.threedjava.mesh.BevelModifier m = new com.threedjava.mesh.BevelModifier(parse(t[2]), parse(t[3]));
                                m.enabled = Boolean.parseBoolean(t[4]); current.modifiers.add(m);
                            } else if ("triangulate".equals(kind) && t.length >= 3) {
                                com.threedjava.mesh.TriangulateModifier m = new com.threedjava.mesh.TriangulateModifier();
                                m.enabled = Boolean.parseBoolean(t[2]); current.modifiers.add(m);
                            } else if ("solidify".equals(kind) && t.length >= 4) {
                                com.threedjava.mesh.SolidifyModifier m = new com.threedjava.mesh.SolidifyModifier(parse(t[2]));
                                m.enabled = Boolean.parseBoolean(t[3]); current.modifiers.add(m);
                            } else if ("smooth".equals(kind) && t.length >= 5) {
                                com.threedjava.mesh.SmoothModifier m = new com.threedjava.mesh.SmoothModifier(Integer.parseInt(t[2]), parse(t[3]));
                                m.enabled = Boolean.parseBoolean(t[4]); current.modifiers.add(m);
                            } else if ("weld".equals(kind) && t.length >= 4) {
                                com.threedjava.mesh.WeldModifier m = new com.threedjava.mesh.WeldModifier(parse(t[2]));
                                m.enabled = Boolean.parseBoolean(t[3]); current.modifiers.add(m);
                            } else if ("displace".equals(kind) && t.length >= 5) {
                                com.threedjava.mesh.DisplaceModifier m = new com.threedjava.mesh.DisplaceModifier(parse(t[2]), parse(t[3]));
                                m.enabled = Boolean.parseBoolean(t[4]); current.modifiers.add(m);
                            } else if ("decimate".equals(kind) && t.length >= 4) {
                                com.threedjava.mesh.DecimateModifier m = new com.threedjava.mesh.DecimateModifier(parse(t[2]));
                                m.enabled = Boolean.parseBoolean(t[3]); current.modifiers.add(m);
                            }
                        } catch (Exception ignored) {}
                    }
                }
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
                        if (t.length >= 7) { current.material.metallic = parse(t[5]); current.material.roughness = parse(t[6]); }
                    }
                }
                case "mesh" -> { }
                case "v" -> {
                    if (currentMesh != null && t.length >= 4) {
                        int vi = currentMesh.addVertex(parse(t[1]), parse(t[2]), parse(t[3]));
                        if (t.length >= 6) { Vertex vv = currentMesh.vertex(vi); vv.u = parse(t[4]); vv.v = parse(t[5]); }
                    }
                }
                case "f" -> {
                    if (currentMesh != null && t.length >= 4) {
                        int[] fv = new int[t.length - 1]; for (int i = 1; i < t.length; i++) fv[i - 1] = Integer.parseInt(t[i]);
                        currentMesh.addFace(fv);
                    }
                }
                case "end" -> { if (currentMesh != null) currentMesh.rebuild(); currentMesh = null; current = null; }
                case "scene_settings" -> {
                    if (t.length >= 2) scene.setProportionalEdit("1".equals(t[1]) || "true".equalsIgnoreCase(t[1]));
                    if (t.length >= 3) try { scene.setProportionalRadius(parse(t[2])); } catch (Exception ignored) {}
                    if (t.length >= 4) scene.setAutoKey("1".equals(t[3]) || "true".equalsIgnoreCase(t[3]));
                }
                case "anim" -> {
                    inAnim = true;
                    if (anim != null && t.length >= 4) {
                        anim.frameCount = Integer.parseInt(t[1]);
                        anim.fps = Integer.parseInt(t[2]);
                        anim.setCurrentFrame(Integer.parseInt(t[3]));
                        if (t.length >= 5) {
                            try { anim.interpolation = com.threedjava.animation.Interpolation.valueOf(t[4]); } catch (Exception ignored) {}
                        }
                    }
                }
                case "marker" -> {
                    if (anim != null && t.length >= 3) {
                        anim.addMarker(Integer.parseInt(t[1]), t[2].replace('_', ' '));
                    }
                }
                case "track" -> { currentTrack = t.length > 1 ? t[1].replace('_', ' ') : "track"; }
                case "key" -> {
                    if (anim != null && currentTrack != null && t.length >= 11) {
                        Transform tr = new Transform();
                        tr.position = new Vec3(parse(t[2]), parse(t[3]), parse(t[4]));
                        tr.rotation = new Vec3(parse(t[5]), parse(t[6]), parse(t[7]));
                        tr.scale = new Vec3(parse(t[8]), parse(t[9]), parse(t[10]));
                        anim.insertKeyframe(currentTrack, Integer.parseInt(t[1]), tr);
                    }
                }
                case "endtrack" -> { currentTrack = null; }
                case "endanim" -> { inAnim = false; }
                default -> { }
            }
        }
        for (java.util.Map.Entry<SceneObject,Integer> en : pendingParent.entrySet()) {
            int pi = en.getValue();
            if (pi >= 0 && pi < scene.objects().size()) en.getKey().setParent(scene.objects().get(pi));
        }
        return scene;
    }

    private static double parse(String s) { return Double.parseDouble(s); }
    private static String safe(String s) { return s == null ? "object" : s.replaceAll("\\s+", "_"); }
}
