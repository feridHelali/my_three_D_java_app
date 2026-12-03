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
 * glTF 2.0 **scaffold** export (`.gltf` JSON + `.bin`). Triangulated; no shading/materials
 * (no shading/shadows in this app; glTF material omitted). 
 */
public final class GltfExporter {

    private GltfExporter() { }

    public static void export(Mesh mesh, Path out, String name) throws IOException {
        mesh.rebuild();
        // build binary buffer: positions + indices
        List<Float> positions = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        for (com.threedjava.mesh.Vertex v : mesh.vertices()) {
            float x = (float) v.position.x, y = (float) v.position.y, z = (float) v.position.z;
            positions.add(x); positions.add(y); positions.add(z);
            minX = Math.min(minX, x); minY = Math.min(minY, y); minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x); maxY = Math.max(maxY, y); maxZ = Math.max(maxZ, z);
        }
        int vcount = mesh.vertexCount();
        for (int[] tri : mesh.triangulated()) { indices.add(tri[0]); indices.add(tri[1]); indices.add(tri[2]); }
        if (vcount == 0) { minX = minY = minZ = 0; maxX = maxY = maxZ = 0; }

        byte[] bin = new byte[positions.size() * 4 + indices.size() * 4];
        int off = 0;
        for (float f : positions) { int b = Float.floatToIntBits(f); bin[off++]=(byte)b; bin[off++]=(byte)(b>>>8); bin[off++]=(byte)(b>>>16); bin[off++]=(byte)(b>>>24); }
        for (int idx : indices) { bin[off++]=(byte)idx; bin[off++]=(byte)(idx>>>8); bin[off++]=(byte)(idx>>>16); bin[off++]=(byte)(idx>>>24); }

        String base = out.getFileName().toString().replaceAll("\\.gltf$", "");
        Path binPath = out.resolveSibling(base + ".bin");
        Files.write(binPath, bin);

        int posLen = positions.size() * 4, idxLen = indices.size() * 4;
        String json = """
                {
                  "asset": {"version": "2.0", "generator": "three_d_java"},
                  "scene": 0,
                  "scenes": [{"nodes": [0]}],
                  "nodes": [{"name": "%s", "mesh": 0}],
                  "meshes": [{"name": "%s", "primitives": [{"attributes": {"POSITION": 0}, "indices": 1, "mode": 4}]}],
                  "buffers": [{"uri": "%s.bin", "byteLength": %d}],
                  "bufferViews": [
                    {"buffer": 0, "byteOffset": 0, "byteLength": %d, "target": 34962},
                    {"buffer": 0, "byteOffset": %d, "byteLength": %d, "target": 34963}
                  ],
                  "accessors": [
                    {"bufferView": 0, "componentType": 5126, "count": %d, "type": "VEC3", "min": [%f,%f,%f], "max": [%f,%f,%f]},
                    {"bufferView": 1, "componentType": 5125, "count": %d, "type": "SCALAR"}
                  ]
                }
                """.formatted(safe(name), safe(name), base, posLen + idxLen, posLen, posLen, idxLen,
                        vcount, minX, minY, minZ, maxX, maxY, maxZ, indices.size());
        Files.writeString(out, json, StandardCharsets.UTF_8);
    }

    private static String safe(String s) { return s == null ? "mesh" : s.replaceAll("[\"\\\\]", ""); }
}
