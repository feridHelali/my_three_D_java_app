package com.threedjava.io;

import com.threedjava.json.Json;
import com.threedjava.mesh.Mesh;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal glTF 2.0 (.gltf JSON) importer (MVP): reads first mesh primitive POSITION + indices.
 * Supports embedded data: URIs (base64) and external .bin buffers. No skins/animations/material textures.
 */
public final class GltfImporter {

    private GltfImporter() { }

    public static final class ImportResult {
        public final com.threedjava.scene.Scene scene;
        public final com.threedjava.animation.Animation animation;
        public ImportResult(com.threedjava.scene.Scene scene, com.threedjava.animation.Animation animation) {
            this.scene = scene;
            this.animation = animation;
        }
    }

    public static ImportResult importSceneWithAnimation(Path path, String baseName) throws IOException {
        if (path.toString().toLowerCase().endsWith(".glb")) {
            return importGlbSceneWithAnimation(path, baseName);
        }
        String text = Files.readString(path, StandardCharsets.UTF_8);
        Json.Obj obj = (Json.Obj) Json.parse(text);
        return importFromObjToScene(obj, path.getParent(), new byte[0], baseName);
    }

    public static com.threedjava.scene.Scene importScene(Path path, String baseName) throws IOException {
        return importSceneWithAnimation(path, baseName).scene;
    }

    public static Mesh importMesh(Path path) throws IOException {
        com.threedjava.scene.Scene s = importScene(path, "ImportedGLTF");
        Mesh out = new Mesh();
        for (com.threedjava.scene.SceneObject o : s.objects()) {
            int base = out.vertexCount();
            for (int i = 0; i < o.mesh.vertexCount(); i++) {
                com.threedjava.mesh.Vertex v = o.mesh.vertex(i);
                out.addVertex(v.position.x, v.position.y, v.position.z);
                com.threedjava.mesh.Vertex nv = out.vertex(out.vertexCount() - 1);
                nv.u = v.u; nv.v = v.v; nv.normal = v.normal;
            }
            for (com.threedjava.mesh.Face f : o.mesh.faces()) {
                int[] n = new int[f.verts.length];
                for (int i = 0; i < n.length; i++) n[i] = base + f.verts[i];
                out.addFace(n);
            }
        }
        out.rebuild();
        return out;
    }

    private static byte[] readBuffer(Path base, String uri) throws IOException {
        if (uri == null) return new byte[0];
        if (uri.startsWith("data:")) {
            int comma = uri.indexOf(',');
            String b64 = comma >= 0 ? uri.substring(comma + 1) : "";
            return Base64.getDecoder().decode(b64);
        }
        Path p = base == null ? Path.of(uri) : base.resolve(uri);
        return Files.readAllBytes(p);
    }

    private static float[] readFloatAccessor(Json.Arr accessors, Json.Arr bufferViews, List<byte[]> buffers, int accIndex) throws IOException {
        Json.Obj acc = asObj(accessors.items().get(accIndex));
        int count = (int) ((Json.Num) acc.get("count")).value();
        int bvIndex = (int) ((Json.Num) acc.get("bufferView")).value();
        int accOffset = acc.get("byteOffset") != null ? (int) ((Json.Num) acc.get("byteOffset")).value() : 0;
        String type = acc.getString("type", "VEC3");
        int compCount = type.equals("VEC3") ? 3 : type.equals("VEC2") ? 2 : type.equals("SCALAR") ? 1 : 3;
        Json.Obj bv = asObj(bufferViews.items().get(bvIndex));
        int bufIndex = (int) ((Json.Num) bv.get("buffer")).value();
        int bvOffset = bv.get("byteOffset") != null ? (int) ((Json.Num) bv.get("byteOffset")).value() : 0;
        int stride = bv.get("byteStride") != null ? (int) ((Json.Num) bv.get("byteStride")).value() : compCount * 4;
        byte[] data = buffers.get(bufIndex);
        ByteBuffer bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        float[] out = new float[count * compCount];
        for (int i = 0; i < count; i++) {
            int base = bvOffset + accOffset + i * stride;
            for (int c = 0; c < compCount; c++) out[i * compCount + c] = bb.getFloat(base + c * 4);
        }
        return out;
    }

    private static int[] readIntAccessor(Json.Arr accessors, Json.Arr bufferViews, List<byte[]> buffers, int accIndex) throws IOException {
        Json.Obj acc = asObj(accessors.items().get(accIndex));
        int count = (int) ((Json.Num) acc.get("count")).value();
        int bvIndex = (int) ((Json.Num) acc.get("bufferView")).value();
        int accOffset = acc.get("byteOffset") != null ? (int) ((Json.Num) acc.get("byteOffset")).value() : 0;
        int compType = (int) ((Json.Num) acc.get("componentType")).value(); // 5121=ubyte,5123=ushort,5125=uint
        Json.Obj bv = asObj(bufferViews.items().get(bvIndex));
        int bufIndex = (int) ((Json.Num) bv.get("buffer")).value();
        int bvOffset = bv.get("byteOffset") != null ? (int) ((Json.Num) bv.get("byteOffset")).value() : 0;
        int compSize = compType == 5121 ? 1 : compType == 5123 ? 2 : 4;
        int stride = bv.get("byteStride") != null ? (int) ((Json.Num) bv.get("byteStride")).value() : compSize;
        byte[] data = buffers.get(bufIndex);
        ByteBuffer bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        int[] out = new int[count];
        for (int i = 0; i < count; i++) {
            int base = bvOffset + accOffset + i * stride;
            out[i] = switch (compType) {
                case 5121 -> bb.get(base) & 0xFF;
                case 5123 -> bb.getShort(base) & 0xFFFF;
                case 5125 -> bb.getInt(base);
                default -> bb.getInt(base);
            };
        }
        return out;
    }

    public static Mesh importGlb(Path path) throws IOException {
        return importMesh(path);
    }

    private static ImportResult importGlbSceneWithAnimation(Path path, String baseName) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        ByteBuffer bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        int magic = bb.getInt();
        if (magic != 0x46546C67) throw new IOException("Not a GLB file");
        bb.getInt(); // version
        bb.getInt(); // length
        Json.Obj obj = null;
        byte[] bin = new byte[0];
        while (bb.remaining() >= 8) {
            int chunkLen = bb.getInt();
            int chunkType = bb.getInt();
            if (chunkLen < 0 || chunkLen > bb.remaining()) break;
            byte[] chunk = new byte[chunkLen];
            bb.get(chunk);
            if (chunkType == 0x4E4F534A) { // JSON
                obj = (Json.Obj) Json.parse(new String(chunk, StandardCharsets.UTF_8).trim());
            } else if (chunkType == 0x004E4942) { // BIN
                bin = chunk;
            }
        }
        if (obj == null) throw new IOException("GLB missing JSON chunk");
        return importFromObjToScene(obj, path.getParent(), bin, baseName);
    }

    private static com.threedjava.scene.Scene importGlbScene(Path path, String baseName) throws IOException {
        return importGlbSceneWithAnimation(path, baseName).scene;
    }

    private static Mesh importFromObj(Json.Obj obj, Path base, byte[] embeddedBin) throws IOException {
        com.threedjava.scene.Scene s = importFromObjToScene(obj, base, embeddedBin, "ImportedGLTF").scene;
        Mesh out = new Mesh();
        for (com.threedjava.scene.SceneObject o : s.objects()) {
            int b = out.vertexCount();
            for (int i = 0; i < o.mesh.vertexCount(); i++) {
                com.threedjava.mesh.Vertex v = o.mesh.vertex(i);
                out.addVertex(v.position.x, v.position.y, v.position.z);
                com.threedjava.mesh.Vertex nv = out.vertex(out.vertexCount() - 1);
                nv.u = v.u; nv.v = v.v; nv.normal = v.normal;
            }
            for (com.threedjava.mesh.Face f : o.mesh.faces()) {
                int[] n = new int[f.verts.length];
                for (int i = 0; i < n.length; i++) n[i] = b + f.verts[i];
                out.addFace(n);
            }
        }
        out.rebuild();
        return out;
    }

    private static ImportResult importFromObjToScene(Json.Obj obj, Path base, byte[] embeddedBin, String baseName) throws IOException {
        Json.Arr buffers = arr(obj.get("buffers"));
        Json.Arr bufferViews = arr(obj.get("bufferViews"));
        Json.Arr accessors = arr(obj.get("accessors"));
        Json.Arr meshes = arr(obj.get("meshes"));
        Json.Arr nodes = arr(obj.get("nodes"));
        Json.Arr scenesArr = arr(obj.get("scenes"));
        Json.Arr materials = arr(obj.get("materials"));
        Json.Arr textures = arr(obj.get("textures"));
        Json.Arr images = arr(obj.get("images"));
        if (meshes.items().isEmpty()) throw new IOException("No meshes in glTF");

        List<byte[]> bufferData = new ArrayList<>();
        for (int i = 0; i < buffers.items().size(); i++) {
            Json.Obj bo = asObj(buffers.items().get(i));
            String uri = bo == null ? null : bo.getString("uri", null);
            if (uri == null && i == 0 && embeddedBin.length > 0) bufferData.add(embeddedBin);
            else bufferData.add(readBuffer(base, uri));
        }
        if (bufferData.isEmpty() && embeddedBin.length > 0) bufferData.add(embeddedBin);

        com.threedjava.scene.Scene scene = new com.threedjava.scene.Scene();
        java.util.concurrent.atomic.AtomicInteger nextId = new java.util.concurrent.atomic.AtomicInteger(1);
        if (!nodes.items().isEmpty()) {
            int sceneIndex = obj.get("scene") instanceof Json.Num n ? (int) n.value() : 0;
            Json.Obj sceneObj = sceneIndex >= 0 && sceneIndex < scenesArr.items().size() ? asObj(scenesArr.items().get(sceneIndex)) : null;
            Json.Arr roots = sceneObj == null ? null : arr(sceneObj.get("nodes"));
            if (roots != null && !roots.items().isEmpty()) {
                for (Json rn : roots.items()) if (rn instanceof Json.Num nn) walkNodeScene((int) nn.value(), nodes, meshes, materials, textures, images, accessors, bufferViews, bufferData, identity4(), scene, baseName, nextId, base, null, identity4());
            } else {
                for (int ni = 0; ni < nodes.items().size(); ni++) walkNodeScene(ni, nodes, meshes, materials, textures, images, accessors, bufferViews, bufferData, identity4(), scene, baseName, nextId, base, null, identity4());
            }
        }
        if (scene.objects().isEmpty()) { // fallback
            for (int mi = 0; mi < meshes.items().size(); mi++) {
                Mesh out = new Mesh();
                appendMesh(asObj(meshes.items().get(mi)), accessors, bufferViews, bufferData, identity4(), out);
                if (out.vertexCount() > 0) {
                    out.rebuild();
                    com.threedjava.scene.SceneObject so = new com.threedjava.scene.SceneObject(nextId.getAndIncrement(), baseName == null ? "ImportedGLTF" : baseName + "_" + mi, out);
                    applyFirstMaterial(so, asObj(meshes.items().get(mi)), materials, textures, images, base, bufferData, bufferViews);
                    scene.add(so);
                }
            }
        }
        com.threedjava.animation.Animation anim = parseAnimations(obj, nodes, accessors, bufferViews, bufferData);
        return new ImportResult(scene, anim);
    }

    private static void walkNode(int nodeIndex, Json.Arr nodes, Json.Arr meshes, Json.Arr accessors, Json.Arr bufferViews, List<byte[]> bufferData, double[] parent, Mesh out) throws IOException {
        if (nodeIndex < 0 || nodeIndex >= nodes.items().size()) return;
        Json.Obj node = asObj(nodes.items().get(nodeIndex));
        if (node == null) return;
        double[] local = nodeMatrix(node);
        double[] world = mul4(parent, local);
        if (node.get("mesh") instanceof Json.Num mn) {
            int mi = (int) mn.value();
            if (mi >= 0 && mi < meshes.items().size()) appendMesh(asObj(meshes.items().get(mi)), accessors, bufferViews, bufferData, world, out);
        }
        Json.Arr children = arr(node.get("children"));
        for (Json c : children.items()) if (c instanceof Json.Num cn) walkNode((int) cn.value(), nodes, meshes, accessors, bufferViews, bufferData, world, out);
    }

    private static boolean nodeHasMeshDescendant(int nodeIndex, Json.Arr nodes) {
        if (nodeIndex < 0 || nodeIndex >= nodes.items().size()) return false;
        Json.Obj node = asObj(nodes.items().get(nodeIndex));
        if (node == null) return false;
        if (node.get("mesh") instanceof Json.Num) return true;
        Json.Arr children = arr(node.get("children"));
        for (Json c : children.items()) if (c instanceof Json.Num cn && nodeHasMeshDescendant((int) cn.value(), nodes)) return true;
        return false;
    }

    private static void walkNodeScene(int nodeIndex, Json.Arr nodes, Json.Arr meshes, Json.Arr materials, Json.Arr textures, Json.Arr images, Json.Arr accessors, Json.Arr bufferViews, List<byte[]> bufferData, double[] parent, com.threedjava.scene.Scene scene, String baseName, java.util.concurrent.atomic.AtomicInteger nextId, Path base, com.threedjava.scene.SceneObject parentObject, double[] parentObjectWorld) throws IOException {
        if (nodeIndex < 0 || nodeIndex >= nodes.items().size()) return;
        Json.Obj node = asObj(nodes.items().get(nodeIndex));
        if (node == null) return;
        double[] local = nodeMatrix(node);
        double[] world = mul4(parent, local);
        com.threedjava.scene.SceneObject created = null;
        if (node.get("mesh") instanceof Json.Num mn) {
            int mi = (int) mn.value();
            if (mi >= 0 && mi < meshes.items().size()) {
                Mesh out = new Mesh();
                Json.Obj meshObj = asObj(meshes.items().get(mi));
                double[] meshMatrix = identity4();
                com.threedjava.scene.Transform localTransform = new com.threedjava.scene.Transform();
                boolean decomposed = false;
                if (parentObject == null) {
                    // No mesh-bearing ancestor: preserve flattened world TRS (legacy safe behavior).
                    decomposed = decomposeTRS(world, localTransform);
                    meshMatrix = decomposed ? identity4() : world;
                } else {
                    // Mesh-bearing ancestor exists: keep hierarchy link and use local transform relative to it.
                    double[] rel = mul4(new com.threedjava.math.Mat4(parentObjectWorld).inverse().m, world);
                    decomposed = decomposeTRS(rel, localTransform);
                    meshMatrix = decomposed ? identity4() : rel;
                }
                appendMesh(meshObj, accessors, bufferViews, bufferData, meshMatrix, out);
                if (out.vertexCount() > 0) {
                    out.rebuild();
                    String nname = node.getString("name", null);
                    String mname = meshObj == null ? null : meshObj.getString("name", null);
                    String name = nname != null ? nname : (mname != null ? mname : (baseName == null ? "ImportedGLTF" : baseName));
                    com.threedjava.scene.SceneObject so = new com.threedjava.scene.SceneObject(nextId.getAndIncrement(), name, out);
                    if (decomposed) so.transform.copyFrom(localTransform);
                    if (parentObject != null) so.setParent(parentObject);
                    applyFirstMaterial(so, meshObj, materials, textures, images, base, bufferData, bufferViews);
                    scene.add(so);
                    created = so;
                }
            }
        } else if (nodeHasMeshDescendant(nodeIndex, nodes)) {
            // Placeholder empty object for non-mesh parent node so hierarchy/animation targets can be represented.
            com.threedjava.scene.Transform localTransform = new com.threedjava.scene.Transform();
            boolean decomposed;
            if (parentObject == null) {
                decomposed = decomposeTRS(world, localTransform);
            } else {
                double[] rel = mul4(new com.threedjava.math.Mat4(parentObjectWorld).inverse().m, world);
                decomposed = decomposeTRS(rel, localTransform);
            }
            if (!decomposed) {
                // fallback to node-local TRS only
                localTransform = new com.threedjava.scene.Transform();
                applyTrsToTransform(localTransform, node);
            }
            String nname = node.getString("name", null);
            String name = nname != null ? nname : (baseName == null ? "Empty" : baseName + "_Empty");
            com.threedjava.scene.SceneObject so = new com.threedjava.scene.SceneObject(nextId.getAndIncrement(), name, new Mesh());
            so.transform.copyFrom(localTransform);
            if (parentObject != null) so.setParent(parentObject);
            scene.add(so);
            created = so;
        }
        Json.Arr children = arr(node.get("children"));
        com.threedjava.scene.SceneObject nextParentObject = (created != null) ? created : parentObject;
        double[] nextParentObjectWorld = (created != null) ? world : parentObjectWorld;
        for (Json c : children.items()) if (c instanceof Json.Num cn) walkNodeScene((int) cn.value(), nodes, meshes, materials, textures, images, accessors, bufferViews, bufferData, world, scene, baseName, nextId, base, nextParentObject, nextParentObjectWorld);
    }

    private static void applyFirstMaterial(com.threedjava.scene.SceneObject so, Json.Obj meshObj, Json.Arr materials, Json.Arr textures, Json.Arr images, Path base, List<byte[]> bufferData, Json.Arr bufferViews) {
        if (meshObj == null || materials == null || materials.items().isEmpty()) return;
        Json.Arr prims = arr(meshObj.get("primitives"));
        if (prims.items().isEmpty()) return;
        Json.Obj prim = asObj(prims.items().get(0));
        if (prim == null || !(prim.get("material") instanceof Json.Num mn)) return;
        int mi = (int) mn.value();
        if (mi < 0 || mi >= materials.items().size()) return;
        Json.Obj mat = asObj(materials.items().get(mi));
        Json.Obj pbr = mat == null ? null : asObj(mat.get("pbrMetallicRoughness"));
        Json.Arr bc = pbr == null ? null : arr(pbr.get("baseColorFactor"));
        if (bc != null && bc.items().size() >= 3) {
            so.material.albedo = new com.threedjava.math.Vec3(((Json.Num)bc.items().get(0)).value(), ((Json.Num)bc.items().get(1)).value(), ((Json.Num)bc.items().get(2)).value());
        }
        if (pbr != null && pbr.get("metallicFactor") instanceof Json.Num mf) so.material.metallic = mf.value();
        if (pbr != null && pbr.get("roughnessFactor") instanceof Json.Num rf) so.material.roughness = rf.value();
        // baseColorTexture
        try {
            Json.Obj bct = pbr == null ? null : asObj(pbr.get("baseColorTexture"));
            if (bct != null && bct.get("index") instanceof Json.Num ti) {
                int texIndex = (int) ti.value();
                if (texIndex >= 0 && texIndex < textures.items().size()) {
                    Json.Obj tex = asObj(textures.items().get(texIndex));
                    if (tex != null && tex.get("source") instanceof Json.Num si) {
                        int imgIndex = (int) si.value();
                        if (imgIndex >= 0 && imgIndex < images.items().size()) {
                            loadImageIntoMaterial(so, asObj(images.items().get(imgIndex)), base, bufferData, bufferViews);
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private static void loadImageIntoMaterial(com.threedjava.scene.SceneObject so, Json.Obj img, Path base, List<byte[]> bufferData, Json.Arr bufferViews) {
        if (img == null) return;
        try {
            byte[] bytes = null;
            String uri = img.getString("uri", null);
            if (uri != null) {
                if (uri.startsWith("data:")) {
                    int comma = uri.indexOf(',');
                    String b64 = comma >= 0 ? uri.substring(comma + 1) : "";
                    bytes = Base64.getDecoder().decode(b64);
                } else {
                    Path p = base == null ? Path.of(uri) : base.resolve(uri);
                    bytes = Files.readAllBytes(p);
                    so.material.texturePath = p.toString();
                }
            } else if (img.get("bufferView") instanceof Json.Num bvNum) {
                int bvIndex = (int) bvNum.value();
                if (bvIndex >= 0 && bvIndex < bufferViews.items().size()) {
                    Json.Obj bv = asObj(bufferViews.items().get(bvIndex));
                    int bufIndex = bv != null && bv.get("buffer") instanceof Json.Num n ? (int) n.value() : 0;
                    int bvOffset = bv != null && bv.get("byteOffset") instanceof Json.Num n ? (int) n.value() : 0;
                    int bvLen = bv != null && bv.get("byteLength") instanceof Json.Num n ? (int) n.value() : -1;
                    if (bufIndex >= 0 && bufIndex < bufferData.size()) {
                        byte[] src = bufferData.get(bufIndex);
                        if (bvLen < 0) bvLen = Math.max(0, src.length - bvOffset);
                        int len = Math.max(0, Math.min(bvLen, src.length - bvOffset));
                        if (len > 0 && bvOffset >= 0 && bvOffset < src.length) {
                            bytes = new byte[len];
                            System.arraycopy(src, bvOffset, bytes, 0, bytes.length);
                        }
                    }
                }
            }
            if (bytes != null && bytes.length > 0) {
                java.awt.image.BufferedImage bi = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes));
                if (bi != null) { so.material.texture = bi; if (so.material.texturePath == null) so.material.texturePath = "(embedded glTF)"; }
            }
        } catch (Exception ignored) {}
    }

    private static com.threedjava.animation.Animation parseAnimations(Json.Obj root, Json.Arr nodes, Json.Arr accessors, Json.Arr bufferViews, List<byte[]> bufferData) throws IOException {
        Json.Arr animations = arr(root.get("animations"));
        if (animations.items().isEmpty()) return null;
        // MVP: import first animation
        Json.Obj animObj = asObj(animations.items().get(0));
        if (animObj == null) return null;
        com.threedjava.animation.Animation anim = new com.threedjava.animation.Animation();
        anim.fps = 24;
        Json.Arr samplers = arr(animObj.get("samplers"));
        Json.Arr channels = arr(animObj.get("channels"));
        for (Json ch : channels.items()) {
            Json.Obj chObj = asObj(ch); if (chObj == null) continue;
            Json.Obj target = asObj(chObj.get("target")); if (target == null) continue;
            if (!(target.get("node") instanceof Json.Num nn)) continue;
            int nodeIndex = (int) nn.value();
            String path = target.getString("path", "");
            int samplerIndex = chObj.get("sampler") instanceof Json.Num sn ? (int) sn.value() : -1;
            if (samplerIndex < 0 || samplerIndex >= samplers.items().size()) continue;
            Json.Obj sampler = asObj(samplers.items().get(samplerIndex)); if (sampler == null) continue;
            if (!(sampler.get("input") instanceof Json.Num inN) || !(sampler.get("output") instanceof Json.Num outN)) continue;
            float[] times = readFloatAccessor(accessors, bufferViews, bufferData, (int) inN.value());
            float[] values = readFloatAccessor(accessors, bufferViews, bufferData, (int) outN.value());
            String nodeName = null;
            if (nodeIndex >= 0 && nodeIndex < nodes.items().size()) {
                Json.Obj node = asObj(nodes.items().get(nodeIndex));
                if (node != null) nodeName = node.getString("name", null);
            }
            if (nodeName == null) nodeName = "Node_" + nodeIndex;
            // Build keyframes per time sample; merge with existing track keyframes for same frame.
            java.util.List<com.threedjava.animation.Keyframe> track = anim.tracks().computeIfAbsent(nodeName, k -> new java.util.ArrayList<>());
            for (int i = 0; i < times.length; i++) {
                int frame = Math.round(times[i] * anim.fps);
                com.threedjava.animation.Keyframe kf = null;
                for (com.threedjava.animation.Keyframe existing : track) { if (existing.frame == frame) { kf = existing; break; } }
                if (kf == null) {
                    com.threedjava.scene.Transform t = new com.threedjava.scene.Transform();
                    // seed from node TRS if present
                    Json.Obj node = (nodeIndex >= 0 && nodeIndex < nodes.items().size()) ? asObj(nodes.items().get(nodeIndex)) : null;
                    if (node != null) seedTransformFromNode(node, t);
                    kf = new com.threedjava.animation.Keyframe(frame, t);
                    track.add(kf);
                }
                applyChannelToTransform(kf.transform, path, values, i);
            }
            track.sort(java.util.Comparator.comparingInt(k -> k.frame));
        }
        if (anim.tracks().isEmpty()) return null;
        // set frameCount to cover animation
        int maxFrame = 0;
        for (java.util.List<com.threedjava.animation.Keyframe> t : anim.tracks().values())
            for (com.threedjava.animation.Keyframe k : t) maxFrame = Math.max(maxFrame, k.frame);
        anim.frameCount = Math.max(anim.frameCount, maxFrame + 1);
        // keep legacy keyframes in sync with first track
        java.util.List<com.threedjava.animation.Keyframe> first = anim.tracks().values().iterator().next();
        for (com.threedjava.animation.Keyframe k : first) anim.insertKeyframe(k.frame, k.transform);
        return anim;
    }

    private static void seedTransformFromNode(Json.Obj node, com.threedjava.scene.Transform t) {
        Json.Arr tr = arr(node.get("translation"));
        if (tr.items().size() >= 3) t.position = new com.threedjava.math.Vec3(((Json.Num)tr.items().get(0)).value(), ((Json.Num)tr.items().get(1)).value(), ((Json.Num)tr.items().get(2)).value());
        Json.Arr sc = arr(node.get("scale"));
        if (sc.items().size() >= 3) t.scale = new com.threedjava.math.Vec3(((Json.Num)sc.items().get(0)).value(), ((Json.Num)sc.items().get(1)).value(), ((Json.Num)sc.items().get(2)).value());
        Json.Arr rot = arr(node.get("rotation"));
        if (rot.items().size() >= 4) {
            double[] e = quatToEuler(((Json.Num)rot.items().get(0)).value(), ((Json.Num)rot.items().get(1)).value(), ((Json.Num)rot.items().get(2)).value(), ((Json.Num)rot.items().get(3)).value());
            t.rotation = new com.threedjava.math.Vec3(e[0], e[1], e[2]);
        }
    }

    private static void applyChannelToTransform(com.threedjava.scene.Transform t, String path, float[] values, int sampleIndex) {
        switch (path) {
            case "translation" -> {
                int i = sampleIndex * 3;
                if (i + 2 < values.length) t.position = new com.threedjava.math.Vec3(values[i], values[i+1], values[i+2]);
            }
            case "scale" -> {
                int i = sampleIndex * 3;
                if (i + 2 < values.length) t.scale = new com.threedjava.math.Vec3(values[i], values[i+1], values[i+2]);
            }
            case "rotation" -> {
                int i = sampleIndex * 4;
                if (i + 3 < values.length) {
                    double[] e = quatToEuler(values[i], values[i+1], values[i+2], values[i+3]);
                    t.rotation = new com.threedjava.math.Vec3(e[0], e[1], e[2]);
                }
            }
            default -> { }
        }
    }

    // Quaternion (x,y,z,w) to Euler degrees XYZ
    private static double[] quatToEuler(double x, double y, double z, double w) {
        // XYZ order
        double sinrCosp = 2 * (w * x + y * z);
        double cosrCosp = 1 - 2 * (x * x + y * y);
        double rx = Math.atan2(sinrCosp, cosrCosp);
        double sinp = 2 * (w * y - z * x);
        double ry;
        if (Math.abs(sinp) >= 1) ry = Math.copySign(Math.PI / 2, sinp);
        else ry = Math.asin(sinp);
        double sinyCosp = 2 * (w * z + x * y);
        double cosyCosp = 1 - 2 * (y * y + z * z);
        double rz = Math.atan2(sinyCosp, cosyCosp);
        return new double[]{Math.toDegrees(rx), Math.toDegrees(ry), Math.toDegrees(rz)};
    }

    private static void appendMesh(Json.Obj meshObj, Json.Arr accessors, Json.Arr bufferViews, List<byte[]> bufferData, double[] matrix, Mesh out) throws IOException {
        if (meshObj == null) return;
        Json.Arr prims = arr(meshObj.get("primitives"));
        for (Json p : prims.items()) {
            Json.Obj prim = asObj(p);
            if (prim == null) continue;
            Json.Obj attrs = asObj(prim.get("attributes"));
            if (attrs == null || attrs.get("POSITION") == null) continue;
            int posAcc = (int) ((Json.Num) attrs.get("POSITION")).value();
            float[] positions = readFloatAccessor(accessors, bufferViews, bufferData, posAcc);
            float[] normals = null;
            if (attrs.get("NORMAL") != null) {
                int nrmAcc = (int) ((Json.Num) attrs.get("NORMAL")).value();
                normals = readFloatAccessor(accessors, bufferViews, bufferData, nrmAcc);
            }
            float[] uvs = null;
            if (attrs.get("TEXCOORD_0") != null) {
                int uvAcc = (int) ((Json.Num) attrs.get("TEXCOORD_0")).value();
                uvs = readFloatAccessor(accessors, bufferViews, bufferData, uvAcc);
            }
            int[] indices = null;
            if (prim.get("indices") != null) {
                int indAcc = (int) ((Json.Num) prim.get("indices")).value();
                indices = readIntAccessor(accessors, bufferViews, bufferData, indAcc);
            }
            int base = out.vertexCount();
            for (int i = 0; i + 2 < positions.length; i += 3) {
                double[] v = transformPoint(matrix, positions[i], positions[i + 1], positions[i + 2]);
                out.addVertex(v[0], v[1], v[2]);
                int vi = i / 3;
                com.threedjava.mesh.Vertex vx = out.vertex(out.vertexCount() - 1);
                if (normals != null && i + 2 < normals.length) {
                    double[] nn = transformDirection(matrix, normals[i], normals[i + 1], normals[i + 2]);
                    com.threedjava.math.Vec3 n = new com.threedjava.math.Vec3(nn[0], nn[1], nn[2]);
                    if (n.length() > 1e-9) vx.normal = n.normalized();
                }
                if (uvs != null && vi * 2 + 1 < uvs.length) {
                    vx.u = uvs[vi * 2]; vx.v = uvs[vi * 2 + 1];
                }
            }
            if (indices != null) {
                for (int i = 0; i + 2 < indices.length; i += 3) {
                    int a = base + indices[i], b = base + indices[i + 1], c = base + indices[i + 2];
                    if (a >= base && b >= base && c >= base && a < out.vertexCount() && b < out.vertexCount() && c < out.vertexCount()
                            && a != b && b != c && a != c) out.addFace(a, b, c);
                }
            } else {
                for (int i = base; i + 2 < out.vertexCount(); i += 3) out.addFace(i, i + 1, i + 2);
            }
        }
    }

    private static double[] identity4() { return new double[]{1,0,0,0, 0,1,0,0, 0,0,1,0, 0,0,0,1}; }

    private static boolean isIdentity(double[] m) {
        if (m == null) return true;
        double[] id = identity4();
        for (int i = 0; i < 16; i++) if (Math.abs(m[i] - id[i]) > 1e-9) return false;
        return true;
    }

    private static void applyTrsToTransform(com.threedjava.scene.Transform t, Json.Obj node) {
        Json.Arr tr = arr(node.get("translation"));
        if (tr.items().size() >= 3) t.position = new com.threedjava.math.Vec3(((Json.Num)tr.items().get(0)).value(), ((Json.Num)tr.items().get(1)).value(), ((Json.Num)tr.items().get(2)).value());
        Json.Arr sc = arr(node.get("scale"));
        if (sc.items().size() >= 3) t.scale = new com.threedjava.math.Vec3(((Json.Num)sc.items().get(0)).value(), ((Json.Num)sc.items().get(1)).value(), ((Json.Num)sc.items().get(2)).value());
        Json.Arr rot = arr(node.get("rotation"));
        if (rot.items().size() >= 4) {
            double[] e = quatToEuler(((Json.Num)rot.items().get(0)).value(), ((Json.Num)rot.items().get(1)).value(), ((Json.Num)rot.items().get(2)).value(), ((Json.Num)rot.items().get(3)).value());
            t.rotation = new com.threedjava.math.Vec3(e[0], e[1], e[2]);
        }
    }

    private static boolean decomposeTRS(double[] m, com.threedjava.scene.Transform out) {
        if (m == null || out == null) return false;
        // translation
        out.position = new com.threedjava.math.Vec3(m[12], m[13], m[14]);
        // scale = lengths of basis vectors (columns)
        double sx = Math.sqrt(m[0]*m[0] + m[1]*m[1] + m[2]*m[2]);
        double sy = Math.sqrt(m[4]*m[4] + m[5]*m[5] + m[6]*m[6]);
        double sz = Math.sqrt(m[8]*m[8] + m[9]*m[9] + m[10]*m[10]);
        if (sx < 1e-12 || sy < 1e-12 || sz < 1e-12) return false;
        // handle negative determinant (uniformly flip one axis)
        double det = m[0]*(m[5]*m[10]-m[6]*m[9]) - m[4]*(m[1]*m[10]-m[2]*m[9]) + m[8]*(m[1]*m[6]-m[2]*m[5]);
        if (det < 0) { sx = -sx; }
        double r00=m[0]/sx, r01=m[4]/sy, r02=m[8]/sz;
        double r10=m[1]/sx, r11=m[5]/sy, r12=m[9]/sz;
        double r20=m[2]/sx, r21=m[6]/sy, r22=m[10]/sz;
        // reject obvious shear/non-orthogonal matrices (fallback to bake)
        double c01 = r00*r01 + r10*r11 + r20*r21;
        double c02 = r00*r02 + r10*r12 + r20*r22;
        double c12 = r01*r02 + r11*r12 + r21*r22;
        if (Math.abs(c01) > 1e-3 || Math.abs(c02) > 1e-3 || Math.abs(c12) > 1e-3) return false;
        // rotation matrix to quaternion
        double trace = r00 + r11 + r22;
        double qx,qy,qz,qw;
        if (trace > 0) {
            double t = Math.sqrt(trace + 1.0) * 2;
            qw = 0.25 * t;
            qx = (r21 - r12) / t;
            qy = (r02 - r20) / t;
            qz = (r10 - r01) / t;
        } else if (r00 > r11 && r00 > r22) {
            double t = Math.sqrt(1.0 + r00 - r11 - r22) * 2;
            qw = (r21 - r12) / t;
            qx = 0.25 * t;
            qy = (r01 + r10) / t;
            qz = (r02 + r20) / t;
        } else if (r11 > r22) {
            double t = Math.sqrt(1.0 + r11 - r00 - r22) * 2;
            qw = (r02 - r20) / t;
            qx = (r01 + r10) / t;
            qy = 0.25 * t;
            qz = (r12 + r21) / t;
        } else {
            double t = Math.sqrt(1.0 + r22 - r00 - r11) * 2;
            qw = (r10 - r01) / t;
            qx = (r02 + r20) / t;
            qy = (r12 + r21) / t;
            qz = 0.25 * t;
        }
        double[] e = quatToEuler(qx,qy,qz,qw);
        out.rotation = new com.threedjava.math.Vec3(e[0], e[1], e[2]);
        out.scale = new com.threedjava.math.Vec3(sx, sy, sz);
        return !(Double.isNaN(out.position.x) || Double.isNaN(out.rotation.x) || Double.isNaN(out.scale.x));
    }

    private static double[] nodeMatrix(Json.Obj node) {
        if (node.get("matrix") instanceof Json.Arr m && m.items().size() == 16) {
            double[] out = new double[16];
            for (int i = 0; i < 16; i++) out[i] = ((Json.Num) m.items().get(i)).value();
            return out; // glTF column-major
        }
        double[] t = {0,0,0}; double[] s = {1,1,1}; double[] r = {0,0,0,1}; // quat x,y,z,w
        if (node.get("translation") instanceof Json.Arr a && a.items().size()==3) for(int i=0;i<3;i++) t[i]=((Json.Num)a.items().get(i)).value();
        if (node.get("scale") instanceof Json.Arr a && a.items().size()==3) for(int i=0;i<3;i++) s[i]=((Json.Num)a.items().get(i)).value();
        if (node.get("rotation") instanceof Json.Arr a && a.items().size()==4) for(int i=0;i<4;i++) r[i]=((Json.Num)a.items().get(i)).value();
        return trsToMatrix(t,r,s);
    }

    private static double[] trsToMatrix(double[] t, double[] q, double[] s) {
        double x=q[0], y=q[1], z=q[2], w=q[3];
        double x2=x+x, y2=y+y, z2=z+z;
        double xx=x*x2, xy=x*y2, xz=x*z2, yy=y*y2, yz=y*z2, zz=z*z2, wx=w*x2, wy=w*y2, wz=w*z2;
        double[] m = identity4();
        m[0] = (1-(yy+zz))*s[0]; m[4] = (xy-wz)*s[1];     m[8]  = (xz+wy)*s[2]; m[12]=t[0];
        m[1] = (xy+wz)*s[0];     m[5] = (1-(xx+zz))*s[1]; m[9]  = (yz-wx)*s[2]; m[13]=t[1];
        m[2] = (xz-wy)*s[0];     m[6] = (yz+wx)*s[1];     m[10] = (1-(xx+yy))*s[2]; m[14]=t[2];
        return m;
    }

    private static double[] mul4(double[] a, double[] b) {
        double[] o = new double[16];
        for (int c=0;c<4;c++) for (int r=0;r<4;r++) for (int k=0;k<4;k++) o[c*4+r] += a[k*4+r]*b[c*4+k];
        return o;
    }

    private static double[] transformPoint(double[] m, double x, double y, double z) {
        double px = m[0]*x + m[4]*y + m[8]*z + m[12];
        double py = m[1]*x + m[5]*y + m[9]*z + m[13];
        double pz = m[2]*x + m[6]*y + m[10]*z + m[14];
        double pw = m[3]*x + m[7]*y + m[11]*z + m[15];
        if (Math.abs(pw) > 1e-12 && Math.abs(pw-1.0) > 1e-12) { px/=pw; py/=pw; pz/=pw; }
        return new double[]{px,py,pz};
    }

    private static double[] transformDirection(double[] m, double x, double y, double z) {
        // MVP: use upper 3x3 (good for rotation/uniform scale; ignores inverse-transpose for non-uniform scale)
        double nx = m[0]*x + m[4]*y + m[8]*z;
        double ny = m[1]*x + m[5]*y + m[9]*z;
        double nz = m[2]*x + m[6]*y + m[10]*z;
        return new double[]{nx, ny, nz};
    }

    private static Json.Arr arr(Json v) { return v instanceof Json.Arr a ? a : new Json.Arr(List.of()); }
    private static Json.Obj asObj(Json v) { return v instanceof Json.Obj o ? o : null; }
}
