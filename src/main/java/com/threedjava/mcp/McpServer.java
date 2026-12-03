package com.threedjava.mcp;

import com.threedjava.json.Json;
import com.threedjava.mesh.Mesh;
import com.threedjava.mesh.MeshOps;
import com.threedjava.mesh.PrimitiveFactory;
import com.threedjava.mesh.PrimitiveType;
import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * **MCP server** (Model Context Protocol) scaffold. JSON-RPC 2.0 over **stdio**. Exposes
 * `three_d_java` mesh operations to **any agent** (incl. you). Pure JDK 17; no external MCP lib.
 */
public final class McpServer {

    public static final String PROTOCOL_VERSION = "2024-11-05";
    public static final String NAME = "three_d_java";
    public static final String VERSION = "0.1.0";

    private final Scene scene = new Scene();

    public static void main(String[] args) { new McpServer().serve(); }

    public void serve() {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(System.out, true, StandardCharsets.UTF_8)) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.isBlank()) continue;
                String response;
                try { response = handle(line); }
                catch (Exception e) { response = error(null, -32603, "internal error: " + e.getMessage()); }
                if (response != null) out.println(response);
            }
        } catch (Exception e) { /* stdio closed */ }
    }

    /** Handle one JSON-RPC request; returns response JSON or null for notifications. */
    public String handle(String requestJson) {
        Json req = Json.parse(requestJson);
        if (!(req instanceof Json.Obj o)) return error(null, -32600, "invalid request");
        Json id = o.get("id");
        String method = o.getString("method", "");
        Json params = o.get("params");
        boolean notification = id == null;

        switch (method) {
            case "initialize" -> { return notification ? null : result(id, initializeResult()); }
            case "notifications/initialized", "initialized" -> { return null; }
            case "ping" -> { return notification ? null : result(id, new Json.Obj(Map.of())); }
            case "tools/list" -> { return notification ? null : result(id, toolsList()); }
            case "tools/call" -> { return notification ? null : result(id, callTool(params)); }
            case "submit_feedback" -> { return notification ? null : result(id, textContent("feedback received")); }
            default -> { return notification ? null : error(id, -32601, "method not found: " + method); }
        }
    }

    private Json.Obj initializeResult() {
        Map<String, Json> caps = new LinkedHashMap<>();
        caps.put("tools", new Json.Obj(Map.of()));
        Map<String, Json> serverInfo = Map.of("name", new Json.Str(NAME), "version", new Json.Str(VERSION));
        Map<String, Json> m = new LinkedHashMap<>();
        m.put("protocolVersion", new Json.Str(PROTOCOL_VERSION));
        m.put("capabilities", new Json.Obj(caps));
        m.put("serverInfo", new Json.Obj(serverInfo));
        return new Json.Obj(m);
    }

    private Json.Obj toolsList() {
        List<Json> tools = new ArrayList<>();
        tools.add(tool("add_primitive", "Add a Blender-style primitive", schema(Map.of(
                "type", prop("string", "PrimitiveType"), "name", prop("string", "object name")))));
        tools.add(tool("list_objects", "List scene objects", schema(Map.of())));
        tools.add(tool("mesh_info", "Mesh counts", schema(Map.of("object", prop("string", "name")))));
        tools.add(tool("extrude_face", "Extrude face", schema(Map.of("object", prop("string", ""), "face", prop("integer", ""), "distance", prop("number", "")))));
        tools.add(tool("subdivide", "Linear subdivide", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("catmull_clark", "Catmull-Clark", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("triangulate", "Triangulate", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("flip_normals", "Flip normals", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("mirror", "Mirror", schema(Map.of("object", prop("string", ""), "axis", prop("string", "X/Y/Z")))));
        tools.add(tool("array", "Array", schema(Map.of("object", prop("string", ""), "count", prop("integer", ""), "dx", prop("number", ""), "dy", prop("number", ""), "dz", prop("number", "")))));
        tools.add(tool("export_obj", "Export OBJ path", schema(Map.of("object", prop("string", ""), "path", prop("string", "")))));
        tools.add(tool("scene_save", "Save native scene", schema(Map.of("path", prop("string", "")))));
        tools.add(tool("scene_load", "Load native scene", schema(Map.of("path", prop("string", "")))));
        tools.add(tool("select", "Select object", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("add_two_atoms", "Two atoms, 12 electrons each", schema(Map.of())));
        tools.add(tool("submit_feedback", "Report issue", schema(Map.of("summary", prop("string", ""), "details", prop("string", "")))));
        return new Json.Obj(Map.of("tools", new Json.Arr(tools)));
    }

    private Json.Obj callTool(Json params) {
        if (!(params instanceof Json.Obj p)) return toolError("invalid params");
        String name = p.getString("name", "");
        Json args = p.get("arguments");
        Json.Obj a = args instanceof Json.Obj ao ? ao : new Json.Obj(Map.of());
        try {
            return switch (name) {
                case "add_primitive" -> { SceneObject o = scene.addPrimitive(PrimitiveType.valueOf(a.getString("type", "CUBE")), a.getString("name", "object")); yield textContent("added " + o.name); }
                case "list_objects" -> { StringBuilder sb = new StringBuilder(); for (SceneObject o : scene.objects()) sb.append(o.name).append(' '); yield textContent(sb.toString().trim()); }
                case "mesh_info" -> { SceneObject o = find(a.getString("object", "")); yield o == null ? toolError("object not found") : textContent("verts=" + o.mesh.vertexCount() + " faces=" + o.mesh.faceCount() + " edges=" + o.mesh.edgeCount()); }
                case "extrude_face" -> { SceneObject o = find(a.getString("object", "")); if (o != null) { MeshOps.extrudeFace(o.mesh, (int) a.getNumber("face", 0), a.getNumber("distance", 0.25)); } yield textContent("ok"); }
                case "subdivide" -> { SceneObject o = find(a.getString("object", "")); if (o != null) MeshOps.subdivideLinear(o.mesh); yield textContent("ok"); }
                case "catmull_clark" -> { SceneObject o = find(a.getString("object", "")); if (o != null) MeshOps.catmullClark(o.mesh); yield textContent("ok"); }
                case "triangulate" -> { SceneObject o = find(a.getString("object", "")); if (o != null) MeshOps.triangulate(o.mesh); yield textContent("ok"); }
                case "flip_normals" -> { SceneObject o = find(a.getString("object", "")); if (o != null) MeshOps.flipNormals(o.mesh); yield textContent("ok"); }
                case "mirror" -> { SceneObject o = find(a.getString("object", "")); if (o != null) MeshOps.mirror(o.mesh, com.threedjava.mesh.Axis.valueOf(a.getString("axis", "X")), true); yield textContent("ok"); }
                case "array" -> { SceneObject o = find(a.getString("object", "")); if (o != null) MeshOps.array(o.mesh, (int) a.getNumber("count", 3), new com.threedjava.math.Vec3(a.getNumber("dx", 2), a.getNumber("dy", 0), a.getNumber("dz", 0))); yield textContent("ok"); }
                case "export_obj" -> { SceneObject o = find(a.getString("object", "")); if (o != null) { com.threedjava.io.ObjExporter.export(o.mesh, java.nio.file.Path.of(a.getString("path", "mesh.obj")), o.name); } yield textContent("ok"); }
                case "scene_save" -> { com.threedjava.io.SceneIO.save(scene, java.nio.file.Path.of(a.getString("path", "scene.tdj"))); yield textContent("ok"); }
                case "scene_load" -> { Scene loaded = com.threedjava.io.SceneIO.load(java.nio.file.Path.of(a.getString("path", "scene.tdj"))); scene.clear(); for (SceneObject o : loaded.objects()) scene.add(o); yield textContent("ok"); }
                case "select" -> { scene.clearSelection(); SceneObject o = find(a.getString("object", "")); if (o != null) { o.selected = true; scene.setActive(o); } yield textContent("ok"); }
                case "add_two_atoms" -> { com.threedjava.animation.Atom.twoAtoms(scene); yield textContent("added two atoms + animated electrons (12 each)"); }
                case "submit_feedback" -> textContent("feedback received");
                default -> toolError("unknown tool: " + name);
            };
        } catch (Exception e) { return toolError(e.getMessage()); }
    }

    private SceneObject find(String name) {
        if (name.isEmpty() && !scene.objects().isEmpty()) return scene.objects().get(0);
        for (SceneObject o : scene.objects()) if (o.name.equals(name)) return o;
        return null;
    }

    // ---------------------------------------------------------------- json helpers

    private static Json.Obj tool(String name, String desc, Json.Obj inputSchema) {
        Map<String, Json> m = new LinkedHashMap<>();
        m.put("name", new Json.Str(name)); m.put("description", new Json.Str(desc)); m.put("inputSchema", inputSchema);
        return new Json.Obj(m);
    }

    private static Json.Obj schema(Map<String, Json> props) { return new Json.Obj(Map.of("type", new Json.Str("object"), "properties", new Json.Obj(props))); }
    private static Json.Obj prop(String type, String desc) { return new Json.Obj(Map.of("type", new Json.Str(type), "description", new Json.Str(desc))); }

    public static Json.Obj textContent(String text) {
        List<Json> content = new ArrayList<>();
        content.add(new Json.Obj(Map.of("type", new Json.Str("text"), "text", new Json.Str(text))));
        return new Json.Obj(Map.of("content", new Json.Arr(content)));
    }

    private static Json.Obj toolError(String message) {
        Map<String, Json> m = new LinkedHashMap<>(); m.put("content", new Json.Arr(List.of(new Json.Obj(Map.of("type", new Json.Str("text"), "text", new Json.Str(message)))))); m.put("isError", new Json.Bool(true));
        return new Json.Obj(m);
    }

    private static String result(Json id, Json value) {
        Map<String, Json> m = new LinkedHashMap<>(); m.put("jsonrpc", new Json.Str("2.0")); m.put("id", id == null ? new Json.Null() : id); m.put("result", value);
        return Json.write(new Json.Obj(m));
    }

    private static String error(Json id, int code, String message) {
        Map<String, Json> err = Map.of("code", new Json.Num(code), "message", new Json.Str(message));
        Map<String, Json> m = new LinkedHashMap<>(); m.put("jsonrpc", new Json.Str("2.0")); m.put("id", id == null ? new Json.Null() : id); m.put("error", new Json.Obj(err));
        return Json.write(new Json.Obj(m));
    }

    public Scene scene() { return scene; }
}
