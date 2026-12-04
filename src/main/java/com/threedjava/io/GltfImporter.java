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

    public static Mesh importMesh(Path path) throws IOException {
        String name = path.getFileName().toString().toLowerCase();
        if (name.endsWith(".glb")) return importGlb(path);
        String text = Files.readString(path, StandardCharsets.UTF_8);
        Json root = Json.parse(text);
        if (!(root instanceof Json.Obj obj)) throw new IOException("Invalid glTF JSON");
        Json.Arr buffers = arr(obj.get("buffers"));
        Json.Arr bufferViews = arr(obj.get("bufferViews"));
        Json.Arr accessors = arr(obj.get("accessors"));
        Json.Arr meshes = arr(obj.get("meshes"));
        if (meshes.items().isEmpty()) throw new IOException("No meshes in glTF");

        List<byte[]> bufferData = new ArrayList<>();
        for (Json b : buffers.items()) {
            Json.Obj bo = asObj(b);
            String uri = bo == null ? null : bo.getString("uri", null);
            bufferData.add(readBuffer(path.getParent(), uri));
        }

        // first mesh, first primitive
        Json.Obj meshObj = asObj(meshes.items().get(0));
        Json.Arr prims = meshObj == null ? new Json.Arr(List.of()) : arr(meshObj.get("primitives"));
        if (prims.items().isEmpty()) throw new IOException("No primitives in glTF mesh");
        Json.Obj prim = asObj(prims.items().get(0));
        Json.Obj attrs = prim == null ? null : asObj(prim.get("attributes"));
        if (attrs == null) throw new IOException("No primitive attributes");

        int posAcc = (int) ((Json.Num) attrs.get("POSITION")).value();
        float[] positions = readFloatAccessor(accessors, bufferViews, bufferData, posAcc);
        int[] indices = null;
        if (prim.get("indices") != null) {
            int indAcc = (int) ((Json.Num) prim.get("indices")).value();
            indices = readIntAccessor(accessors, bufferViews, bufferData, indAcc);
        }

        Mesh out = new Mesh();
        for (int i = 0; i + 2 < positions.length; i += 3) out.addVertex(positions[i], positions[i + 1], positions[i + 2]);
        if (indices != null) {
            for (int i = 0; i + 2 < indices.length; i += 3) {
                int a = indices[i], b = indices[i + 1], c = indices[i + 2];
                if (a >= 0 && b >= 0 && c >= 0 && a < out.vertexCount() && b < out.vertexCount() && c < out.vertexCount()
                        && a != b && b != c && a != c) out.addFace(a, b, c);
            }
        } else {
            for (int i = 0; i + 2 < out.vertexCount(); i += 3) out.addFace(i, i + 1, i + 2);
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
        return importFromObj(obj, path.getParent(), bin);
    }

    private static Mesh importFromObj(Json.Obj obj, Path base, byte[] embeddedBin) throws IOException {
        Json.Arr buffers = arr(obj.get("buffers"));
        Json.Arr bufferViews = arr(obj.get("bufferViews"));
        Json.Arr accessors = arr(obj.get("accessors"));
        Json.Arr meshes = arr(obj.get("meshes"));
        if (meshes.items().isEmpty()) throw new IOException("No meshes in glTF");

        List<byte[]> bufferData = new ArrayList<>();
        for (int i = 0; i < buffers.items().size(); i++) {
            Json.Obj bo = asObj(buffers.items().get(i));
            String uri = bo == null ? null : bo.getString("uri", null);
            if (uri == null && i == 0 && embeddedBin.length > 0) bufferData.add(embeddedBin);
            else bufferData.add(readBuffer(base, uri));
        }
        if (bufferData.isEmpty() && embeddedBin.length > 0) bufferData.add(embeddedBin);

        Json.Obj meshObj = asObj(meshes.items().get(0));
        Json.Arr prims = meshObj == null ? new Json.Arr(List.of()) : arr(meshObj.get("primitives"));
        if (prims.items().isEmpty()) throw new IOException("No primitives in glTF mesh");
        Json.Obj prim = asObj(prims.items().get(0));
        Json.Obj attrs = prim == null ? null : asObj(prim.get("attributes"));
        if (attrs == null) throw new IOException("No primitive attributes");

        int posAcc = (int) ((Json.Num) attrs.get("POSITION")).value();
        float[] positions = readFloatAccessor(accessors, bufferViews, bufferData, posAcc);
        int[] indices = null;
        if (prim.get("indices") != null) {
            int indAcc = (int) ((Json.Num) prim.get("indices")).value();
            indices = readIntAccessor(accessors, bufferViews, bufferData, indAcc);
        }

        Mesh out = new Mesh();
        for (int i = 0; i + 2 < positions.length; i += 3) out.addVertex(positions[i], positions[i + 1], positions[i + 2]);
        if (indices != null) {
            for (int i = 0; i + 2 < indices.length; i += 3) {
                int a = indices[i], b = indices[i + 1], c = indices[i + 2];
                if (a >= 0 && b >= 0 && c >= 0 && a < out.vertexCount() && b < out.vertexCount() && c < out.vertexCount()
                        && a != b && b != c && a != c) out.addFace(a, b, c);
            }
        } else {
            for (int i = 0; i + 2 < out.vertexCount(); i += 3) out.addFace(i, i + 1, i + 2);
        }
        out.rebuild();
        return out;
    }

    private static Json.Arr arr(Json v) { return v instanceof Json.Arr a ? a : new Json.Arr(List.of()); }
    private static Json.Obj asObj(Json v) { return v instanceof Json.Obj o ? o : null; }
}
