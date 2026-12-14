package com.threedjava.io;

import com.threedjava.math.Vec3;
import com.threedjava.mesh.Mesh;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * glTF 2.0 export (`.gltf` JSON + `.bin`). Triangulated; exports UVs when present.
 * Supports single-mesh export and scene export (multiple objects with transforms/material base color).
 */
public final class GltfExporter {

    private GltfExporter() { }

    public static void export(Mesh mesh, Path out, String name) throws IOException {
        com.threedjava.scene.Scene tmp = new com.threedjava.scene.Scene();
        com.threedjava.scene.SceneObject o = new com.threedjava.scene.SceneObject(1, name == null ? "Mesh" : name, mesh);
        tmp.add(o);
        exportScene(tmp, out, name);
    }

    public static void exportScene(com.threedjava.scene.Scene scene, Path out, String name) throws IOException {
        exportScene(scene, out, name, null);
    }

    public static void exportScene(com.threedjava.scene.Scene scene, Path out, String name, com.threedjava.animation.Animation animation) throws IOException {
        List<byte[]> chunks = new ArrayList<>();
        List<String> bufferViews = new ArrayList<>();
        List<String> accessors = new ArrayList<>();
        List<String> meshesJson = new ArrayList<>();
        List<String> nodesJson = new ArrayList<>();
        List<String> materialsJson = new ArrayList<>();
        List<String> texturesJson = new ArrayList<>();
        List<String> imagesJson = new ArrayList<>();
        java.util.Map<String,Integer> imageIndex = new java.util.HashMap<>();
        List<Integer> rootNodes = new ArrayList<>();
        java.util.Map<String,Integer> nodeIndexByName = new java.util.HashMap<>();
        List<com.threedjava.scene.SceneObject> nodeObjects = new ArrayList<>();
        String baseName = out.getFileName().toString().replaceAll("\\.gltf$", "");
        int byteOffset = 0;
        int objIndex = 0;
        for (com.threedjava.scene.SceneObject obj : scene.objects()) {
            if (obj == null || obj.mesh == null) continue;
            Mesh mesh = obj.mesh;
            mesh.rebuild();
            List<Float> positions = new ArrayList<>();
            List<Float> normals = new ArrayList<>();
            List<Float> uvs = new ArrayList<>();
            List<Integer> indices = new ArrayList<>();
            float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
            float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
            boolean hasUv = false;
            for (com.threedjava.mesh.Vertex v : mesh.vertices()) {
                float x = (float) v.position.x, y = (float) v.position.y, z = (float) v.position.z;
                positions.add(x); positions.add(y); positions.add(z);
                com.threedjava.math.Vec3 n = v.normal == null ? new com.threedjava.math.Vec3(0,0,1) : v.normal;
                normals.add((float) n.x); normals.add((float) n.y); normals.add((float) n.z);
                minX = Math.min(minX, x); minY = Math.min(minY, y); minZ = Math.min(minZ, z);
                maxX = Math.max(maxX, x); maxY = Math.max(maxY, y); maxZ = Math.max(maxZ, z);
                if (v.hasUv()) hasUv = true;
                uvs.add((float) (v.hasUv() ? v.u : 0.0));
                uvs.add((float) (v.hasUv() ? v.v : 0.0));
            }
            int vcount = mesh.vertexCount();
            for (int[] tri : mesh.triangulated()) { indices.add(tri[0]); indices.add(tri[1]); indices.add(tri[2]); }
            if (vcount == 0) { minX = minY = minZ = 0; maxX = maxY = maxZ = 0; }

            int posLen = positions.size() * 4, nrmLen = normals.size() * 4, uvLen = uvs.size() * 4, idxLen = indices.size() * 4;
            byte[] posBin = floatsToBytes(positions);
            byte[] nrmBin = floatsToBytes(normals);
            byte[] uvBin = floatsToBytes(uvs);
            byte[] idxBin = intsToBytes(indices);
            chunks.add(posBin); chunks.add(nrmBin); chunks.add(uvBin); chunks.add(idxBin);

            int posBv = bufferViews.size();
            bufferViews.add("{\"buffer\":0,\"byteOffset\":" + byteOffset + ",\"byteLength\":" + posLen + ",\"target\":34962}");
            byteOffset += posLen;
            int nrmBv = bufferViews.size();
            bufferViews.add("{\"buffer\":0,\"byteOffset\":" + byteOffset + ",\"byteLength\":" + nrmLen + ",\"target\":34962}");
            byteOffset += nrmLen;
            int uvBv = bufferViews.size();
            bufferViews.add("{\"buffer\":0,\"byteOffset\":" + byteOffset + ",\"byteLength\":" + uvLen + ",\"target\":34962}");
            byteOffset += uvLen;
            int idxBv = bufferViews.size();
            bufferViews.add("{\"buffer\":0,\"byteOffset\":" + byteOffset + ",\"byteLength\":" + idxLen + ",\"target\":34963}");
            byteOffset += idxLen;

            int posAcc = accessors.size();
            accessors.add(String.format(java.util.Locale.US, "{\"bufferView\":%d,\"componentType\":5126,\"count\":%d,\"type\":\"VEC3\",\"min\":[%f,%f,%f],\"max\":[%f,%f,%f]}", posBv, vcount, minX, minY, minZ, maxX, maxY, maxZ));
            int nrmAcc = accessors.size();
            accessors.add(String.format(java.util.Locale.US, "{\"bufferView\":%d,\"componentType\":5126,\"count\":%d,\"type\":\"VEC3\"}", nrmBv, vcount));
            int uvAcc = accessors.size();
            accessors.add(String.format(java.util.Locale.US, "{\"bufferView\":%d,\"componentType\":5126,\"count\":%d,\"type\":\"VEC2\"}", uvBv, vcount));
            int idxAcc = accessors.size();
            accessors.add(String.format(java.util.Locale.US, "{\"bufferView\":%d,\"componentType\":5125,\"count\":%d,\"type\":\"SCALAR\"}", idxBv, indices.size()));

            int matIndex = materialsJson.size();
            com.threedjava.math.Vec3 al = obj.material == null ? new com.threedjava.math.Vec3(0.8,0.8,0.8) : obj.material.albedo;
            double mr = al.x, mg = al.y, mb = al.z;
            String baseColorTexture = "";
            if (obj.material != null && obj.material.texture != null) {
                try {
                    String imgName = sanitize(baseName) + "_" + sanitize(obj.name) + "_tex.png";
                    Integer idx = imageIndex.get(imgName);
                    if (idx == null) {
                        Path imgPath = out.resolveSibling(imgName);
                        javax.imageio.ImageIO.write(obj.material.texture, "png", imgPath.toFile());
                        idx = imagesJson.size();
                        imagesJson.add("{\"uri\":" + jsonStr(imgName) + ",\"mimeType\":\"image/png\"}");
                        texturesJson.add("{\"source\":" + idx + "}");
                        imageIndex.put(imgName, idx);
                    }
                    baseColorTexture = ",\"baseColorTexture\":{\"index\":" + idx + "}";
                } catch (Exception ignored) {}
            }
            materialsJson.add(String.format(java.util.Locale.US, "{\"name\":%s,\"pbrMetallicRoughness\":{\"baseColorFactor\":[%f,%f,%f,1.0],\"metallicFactor\":%f,\"roughnessFactor\":%f%s}}",
                    jsonStr(obj.name + "_mat"), mr, mg, mb, obj.material==null?0.0:obj.material.metallic, obj.material==null?0.7:obj.material.roughness, baseColorTexture));

            String attrs = hasUv
                    ? "\"POSITION\":" + posAcc + ",\"NORMAL\":" + nrmAcc + ",\"TEXCOORD_0\":" + uvAcc
                    : "\"POSITION\":" + posAcc + ",\"NORMAL\":" + nrmAcc;
            meshesJson.add("{\"name\":" + jsonStr(obj.name) + ",\"primitives\":[{\"attributes\":{" + attrs + "},\"indices\":" + idxAcc + ",\"material\":" + matIndex + ",\"mode\":4}]}");

            double[] tr = new double[]{obj.transform.position.x, obj.transform.position.y, obj.transform.position.z};
            double[] sc = new double[]{obj.transform.scale.x, obj.transform.scale.y, obj.transform.scale.z};
            double[] rot = eulerToQuat(obj.transform.rotation.x, obj.transform.rotation.y, obj.transform.rotation.z);
            nodesJson.add(String.format(java.util.Locale.US, "{\"name\":%s,\"mesh\":%d,\"translation\":[%f,%f,%f],\"rotation\":[%f,%f,%f,%f],\"scale\":[%f,%f,%f]}",
                    jsonStr(obj.name), objIndex, tr[0],tr[1],tr[2], rot[0],rot[1],rot[2],rot[3], sc[0],sc[1],sc[2]));
            nodeIndexByName.putIfAbsent(obj.name, objIndex);
            nodeObjects.add(obj);
            objIndex++;
        }
        // Build hierarchy (S35 groundwork): children/root nodes based on SceneObject parent links.
        java.util.Map<com.threedjava.scene.SceneObject,Integer> nodeIndexByObj = new java.util.IdentityHashMap<>();
        for (int i = 0; i < nodeObjects.size(); i++) nodeIndexByObj.put(nodeObjects.get(i), i);
        java.util.List<java.util.List<Integer>> kids = new java.util.ArrayList<>();
        for (int i = 0; i < nodesJson.size(); i++) kids.add(new java.util.ArrayList<>());
        for (int i = 0; i < nodeObjects.size(); i++) {
            com.threedjava.scene.SceneObject p = nodeObjects.get(i).parent;
            Integer pi = (p == null) ? null : nodeIndexByObj.get(p);
            if (pi != null) kids.get(pi).add(i); else rootNodes.add(i);
        }
        for (int i = 0; i < nodesJson.size(); i++) {
            java.util.List<Integer> ch = kids.get(i);
            if (ch.isEmpty()) continue;
            StringBuilder arr = new StringBuilder("[");
            for (int j = 0; j < ch.size(); j++) { if (j>0) arr.append(','); arr.append(ch.get(j)); }
            arr.append(']');
            String nj = nodesJson.get(i);
            if (nj.endsWith("}")) nj = nj.substring(0, nj.length()-1) + ",\"children\":" + arr + "}";
            nodesJson.set(i, nj);
        }
        if (objIndex == 0) {
            // empty scene
            export(new Mesh(), out, name == null ? "Empty" : name);
            return;
        }

        List<String> animationsJson = new ArrayList<>();
        if (animation != null && animation.tracks() != null && !animation.tracks().isEmpty()) {
            List<String> samplers = new ArrayList<>();
            List<String> channels = new ArrayList<>();
            double fps = animation.fps <= 0 ? 24.0 : animation.fps;
            for (java.util.Map.Entry<String, java.util.List<com.threedjava.animation.Keyframe>> en : animation.tracks().entrySet()) {
                Integer nodeIndex = nodeIndexByName.get(en.getKey());
                java.util.List<com.threedjava.animation.Keyframe> keys = en.getValue();
                if (nodeIndex == null || keys == null || keys.isEmpty()) continue;
                keys = new java.util.ArrayList<>(keys);
                keys.sort(java.util.Comparator.comparingInt(k -> k.frame));

                List<Float> times = new ArrayList<>();
                List<Float> trans = new ArrayList<>();
                List<Float> rots = new ArrayList<>();
                List<Float> scales = new ArrayList<>();
                float minT = Float.MAX_VALUE, maxT = -Float.MAX_VALUE;
                for (com.threedjava.animation.Keyframe k : keys) {
                    float t = (float) (k.frame / fps);
                    minT = Math.min(minT, t); maxT = Math.max(maxT, t);
                    times.add(t);
                    com.threedjava.scene.Transform tf = k.transform == null ? new com.threedjava.scene.Transform() : k.transform;
                    trans.add((float) tf.position.x); trans.add((float) tf.position.y); trans.add((float) tf.position.z);
                    double[] q = eulerToQuat(tf.rotation.x, tf.rotation.y, tf.rotation.z);
                    rots.add((float) q[0]); rots.add((float) q[1]); rots.add((float) q[2]); rots.add((float) q[3]);
                    scales.add((float) tf.scale.x); scales.add((float) tf.scale.y); scales.add((float) tf.scale.z);
                }
                if (times.isEmpty()) continue;
                if (minT == Float.MAX_VALUE) { minT = 0; maxT = 0; }

                int timeBv = bufferViews.size();
                byte[] timeBin = floatsToBytes(times);
                chunks.add(timeBin);
                bufferViews.add("{\"buffer\":0,\"byteOffset\":" + byteOffset + ",\"byteLength\":" + timeBin.length + "}");
                byteOffset += timeBin.length;
                int timeAcc = accessors.size();
                accessors.add(String.format(java.util.Locale.US, "{\"bufferView\":%d,\"componentType\":5126,\"count\":%d,\"type\":\"SCALAR\",\"min\":[%f],\"max\":[%f]}", timeBv, times.size(), minT, maxT));

                int transBv = bufferViews.size();
                byte[] transBin = floatsToBytes(trans);
                chunks.add(transBin);
                bufferViews.add("{\"buffer\":0,\"byteOffset\":" + byteOffset + ",\"byteLength\":" + transBin.length + "}");
                byteOffset += transBin.length;
                int transAcc = accessors.size();
                accessors.add(String.format(java.util.Locale.US, "{\"bufferView\":%d,\"componentType\":5126,\"count\":%d,\"type\":\"VEC3\"}", transBv, times.size()));

                int rotBv = bufferViews.size();
                byte[] rotBin = floatsToBytes(rots);
                chunks.add(rotBin);
                bufferViews.add("{\"buffer\":0,\"byteOffset\":" + byteOffset + ",\"byteLength\":" + rotBin.length + "}");
                byteOffset += rotBin.length;
                int rotAcc = accessors.size();
                accessors.add(String.format(java.util.Locale.US, "{\"bufferView\":%d,\"componentType\":5126,\"count\":%d,\"type\":\"VEC4\"}", rotBv, times.size()));

                int sclBv = bufferViews.size();
                byte[] sclBin = floatsToBytes(scales);
                chunks.add(sclBin);
                bufferViews.add("{\"buffer\":0,\"byteOffset\":" + byteOffset + ",\"byteLength\":" + sclBin.length + "}");
                byteOffset += sclBin.length;
                int sclAcc = accessors.size();
                accessors.add(String.format(java.util.Locale.US, "{\"bufferView\":%d,\"componentType\":5126,\"count\":%d,\"type\":\"VEC3\"}", sclBv, times.size()));

                int s0 = samplers.size();
                samplers.add("{\"input\":" + timeAcc + ",\"output\":" + transAcc + ",\"interpolation\":\"LINEAR\"}");
                channels.add("{\"sampler\":" + s0 + ",\"target\":{\"node\":" + nodeIndex + ",\"path\":\"translation\"}}");
                int s1 = samplers.size();
                samplers.add("{\"input\":" + timeAcc + ",\"output\":" + rotAcc + ",\"interpolation\":\"LINEAR\"}");
                channels.add("{\"sampler\":" + s1 + ",\"target\":{\"node\":" + nodeIndex + ",\"path\":\"rotation\"}}");
                int s2 = samplers.size();
                samplers.add("{\"input\":" + timeAcc + ",\"output\":" + sclAcc + ",\"interpolation\":\"LINEAR\"}");
                channels.add("{\"sampler\":" + s2 + ",\"target\":{\"node\":" + nodeIndex + ",\"path\":\"scale\"}}");
            }
            if (!channels.isEmpty()) {
                animationsJson.add("{\"name\":\"Animation\",\"samplers\":[" + String.join(",", samplers) + "],\"channels\":[" + String.join(",", channels) + "]}");
            }
        }

        int total = 0; for (byte[] b : chunks) total += b.length;
        byte[] bin = new byte[total]; int off = 0;
        for (byte[] b : chunks) { System.arraycopy(b, 0, bin, off, b.length); off += b.length; }
        String base = baseName;
        Path binPath = out.resolveSibling(base + ".bin");
        Files.write(binPath, bin);

        StringBuilder json = new StringBuilder();
        json.append("{\n  \"asset\": {\"version\": \"2.0\", \"generator\": \"three_d_java\"},\n");
        json.append("  \"scene\": 0,\n");
        json.append("  \"scenes\": [{\"nodes\": ").append(toIntArray(rootNodes)).append("}],\n");
        json.append("  \"nodes\": [").append(String.join(",\n    ", nodesJson)).append("],\n");
        json.append("  \"meshes\": [").append(String.join(",\n    ", meshesJson)).append("],\n");
        json.append("  \"materials\": [").append(String.join(",\n    ", materialsJson)).append("],\n");
        if (!texturesJson.isEmpty()) json.append("  \"textures\": [").append(String.join(",\n    ", texturesJson)).append("],\n");
        if (!imagesJson.isEmpty()) json.append("  \"images\": [").append(String.join(",\n    ", imagesJson)).append("],\n");
        json.append("  \"buffers\": [{\"uri\": ").append(jsonStr(base + ".bin")).append(", \"byteLength\": ").append(total).append("}],\n");
        json.append("  \"bufferViews\": [\n    ").append(String.join(",\n    ", bufferViews)).append("\n  ],\n");
        json.append("  \"accessors\": [\n    ").append(String.join(",\n    ", accessors)).append("\n  ]");
        if (!animationsJson.isEmpty()) {
            json.append(",\n  \"animations\": [\n    ").append(String.join(",\n    ", animationsJson)).append("\n  ]\n");
        } else {
            json.append("\n");
        }
        json.append("}\n");
        Files.writeString(out, json.toString(), StandardCharsets.UTF_8);
    }

    private static String toIntArray(List<Integer> ints) {
        StringBuilder sb = new StringBuilder("[");
        for (int i=0;i<ints.size();i++){ if(i>0) sb.append(','); sb.append(ints.get(i)); }
        return sb.append(']').toString();
    }
    private static byte[] floatsToBytes(List<Float> values) {
        byte[] out = new byte[values.size() * 4]; int off = 0;
        for (float f : values) { int b = Float.floatToIntBits(f); out[off++]=(byte)b; out[off++]=(byte)(b>>>8); out[off++]=(byte)(b>>>16); out[off++]=(byte)(b>>>24); }
        return out;
    }
    private static byte[] intsToBytes(List<Integer> values) {
        byte[] out = new byte[values.size() * 4]; int off = 0;
        for (int idx : values) { out[off++]=(byte)idx; out[off++]=(byte)(idx>>>8); out[off++]=(byte)(idx>>>16); out[off++]=(byte)(idx>>>24); }
        return out;
    }
    // Euler degrees XYZ to quaternion x,y,z,w
    private static double[] eulerToQuat(double rx, double ry, double rz) {
        double cx=Math.cos(Math.toRadians(rx)*0.5), sx=Math.sin(Math.toRadians(rx)*0.5);
        double cy=Math.cos(Math.toRadians(ry)*0.5), sy=Math.sin(Math.toRadians(ry)*0.5);
        double cz=Math.cos(Math.toRadians(rz)*0.5), sz=Math.sin(Math.toRadians(rz)*0.5);
        // XYZ order
        double qw = cx*cy*cz - sx*sy*sz;
        double qx = sx*cy*cz + cx*sy*sz;
        double qy = cx*sy*cz - sx*cy*sz;
        double qz = cx*cy*sz + sx*sy*cz;
        return new double[]{qx,qy,qz,qw};
    }

    private static String jsonStr(String s) {
        if (s == null) return "\"\"";
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
    public static void exportGlb(Mesh mesh, Path out, String name) throws IOException {
        com.threedjava.scene.Scene tmp = new com.threedjava.scene.Scene();
        tmp.add(new com.threedjava.scene.SceneObject(1, name == null ? "Mesh" : name, mesh));
        exportSceneGlb(tmp, out, name);
    }

    public static void exportSceneGlb(com.threedjava.scene.Scene scene, Path out, String name) throws IOException {
        exportSceneGlb(scene, out, name, null);
    }

    public static void exportSceneGlb(com.threedjava.scene.Scene scene, Path out, String name, com.threedjava.animation.Animation animation) throws IOException {
        Path tmpDir = Files.createTempDirectory("tdj-glb-");
        String base = out.getFileName().toString().replaceAll("\\.glb$", "");
        Path tmpGltf = tmpDir.resolve(base + ".gltf");
        try {
            exportScene(scene, tmpGltf, name, animation);
            String json = Files.readString(tmpGltf, StandardCharsets.UTF_8);
            // If textures were exported as external PNGs, embed as data URIs in JSON for GLB portability.
            json = embedExternalImagesAsDataUris(json, tmpDir);
            Path binPath = tmpDir.resolve(base + ".bin");
            byte[] bin = Files.exists(binPath) ? Files.readAllBytes(binPath) : new byte[0];
            byte[] jsonBytes = json.getBytes(StandardCharsets.UTF_8);
            int jsonPad = (4 - (jsonBytes.length % 4)) % 4;
            int binPad = (4 - (bin.length % 4)) % 4;
            int total = 12 + 8 + jsonBytes.length + jsonPad + 8 + bin.length + binPad;
            java.nio.ByteBuffer bb = java.nio.ByteBuffer.allocate(total).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            bb.putInt(0x46546C67);
            bb.putInt(2);
            bb.putInt(total);
            bb.putInt(jsonBytes.length + jsonPad);
            bb.putInt(0x4E4F534A);
            bb.put(jsonBytes);
            for (int i = 0; i < jsonPad; i++) bb.put((byte) 0x20);
            bb.putInt(bin.length + binPad);
            bb.putInt(0x004E4942);
            bb.put(bin);
            for (int i = 0; i < binPad; i++) bb.put((byte) 0);
            Files.write(out, bb.array());
        } finally {
            try (var s = Files.list(tmpDir)) { for (Path p : s.toList()) Files.deleteIfExists(p); } catch (Exception ignored) {}
            try { Files.deleteIfExists(tmpDir); } catch (Exception ignored) {}
        }
    }

    private static String embedExternalImagesAsDataUris(String json, Path dir) {
        // minimal replacement for "uri":"file.png" when file exists
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"uri\":\"([^\"]+\\.png)\"").matcher(json);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String fn = m.group(1);
            Path p = dir.resolve(fn);
            String rep = m.group(0);
            if (Files.exists(p)) {
                try {
                    byte[] bytes = Files.readAllBytes(p);
                    String b64 = java.util.Base64.getEncoder().encodeToString(bytes);
                    rep = "\"uri\":\"data:image/png;base64," + b64 + "\"";
                } catch (Exception ignored) {}
            }
            m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(rep));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String safe(String s) { return s == null ? "mesh" : s.replaceAll("[\"\\\\]", ""); }
    private static String sanitize(String s) { return s == null ? "tex" : s.replaceAll("[^a-zA-Z0-9._-]", "_"); }
}
