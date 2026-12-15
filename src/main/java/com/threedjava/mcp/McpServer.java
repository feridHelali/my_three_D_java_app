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

    private final Scene scene;
    private final com.threedjava.animation.Animation animation;
    private String renderMode = "WIREFRAME";
    private com.threedjava.render.RenderStyle renderStyle = new com.threedjava.render.RenderStyle();
    private java.util.List<com.threedjava.demo.SolarSystemDemo.Body> solarBodies = new java.util.ArrayList<>();
    private Runnable onChange = () -> {};
    private Runnable onUndo = () -> {};
    private Runnable onRedo = () -> {};
    private java.util.function.Consumer<java.util.List<com.threedjava.demo.SolarSystemDemo.Body>> onSolarBodies = l -> {};
    private com.threedjava.edit.CommandStack commandStack;
    private java.util.function.Consumer<Runnable> uiExec;
    private java.util.function.Supplier<java.util.List<String[]>> actionList = java.util.List::of;
    private java.util.function.Function<String, Boolean> actionRun = id -> false;
    private java.util.function.Supplier<String[]> lastActionInfo = () -> new String[]{"","",""};
    private java.util.function.Supplier<java.util.List<String>> operatorLogInfo = java.util.List::of;
    public void setActionBridge(java.util.function.Supplier<java.util.List<String[]>> list, java.util.function.Function<String, Boolean> run) {
        this.actionList = list == null ? java.util.List::of : list;
        this.actionRun = run == null ? id -> false : run;
    }
    public void setLastActionInfo(java.util.function.Supplier<String[]> lastActionInfo) {
        this.lastActionInfo = lastActionInfo == null ? () -> new String[]{"","",""} : lastActionInfo;
    }
    public void setOperatorLogInfo(java.util.function.Supplier<java.util.List<String>> operatorLogInfo) {
        this.operatorLogInfo = operatorLogInfo == null ? java.util.List::of : operatorLogInfo;
    }

    public McpServer() {
        this(new Scene(), new com.threedjava.animation.Animation());
    }
    public McpServer(Scene scene, com.threedjava.animation.Animation animation) {
        this.scene = scene;
        this.animation = animation;
    }
    public void setOnChange(Runnable onChange) { this.onChange = onChange == null ? () -> {} : onChange; }
    public void setUndoRedo(Runnable undo, Runnable redo) { this.onUndo = undo == null ? () -> {} : undo; this.onRedo = redo == null ? () -> {} : redo; }
    public void setOnSolarBodies(java.util.function.Consumer<java.util.List<com.threedjava.demo.SolarSystemDemo.Body>> c) { this.onSolarBodies = c == null ? l -> {} : c; }
    /** Enable undoable live-session mutations by routing commands through the UI thread. */
    public void setCommandStack(com.threedjava.edit.CommandStack stack, java.util.function.Consumer<Runnable> uiExec) {
        this.commandStack = stack;
        this.uiExec = uiExec;
    }

    private void runUi(Runnable r) {
        if (r == null) return;
        if (uiExec != null) { uiExec.accept(r); return; }
        r.run();
    }

    /**
     * Apply a frame and render it on the UI thread. WireframeRenderer rebuilds
     * mesh topology while drawing, so an offscreen render on the MCP thread must
     * never overlap the viewport repaint (or two rebuilds corrupt the edge list).
     */
    private java.awt.image.BufferedImage renderFrameOnEdt(com.threedjava.render.WireframeRenderer r, int w, int h, int frame) {
        final java.awt.image.BufferedImage[] out = new java.awt.image.BufferedImage[1];
        runUi(() -> {
            animation.setCurrentFrame(frame);
            if (!solarBodies.isEmpty()) com.threedjava.demo.SolarSystemDemo.applyFrame(solarBodies, frame, animation.frameCount);
            animation.applyCurrentToScene(scene);
            SceneObject act = scene.active();
            if (act != null && !animation.hasTrack(act.name) && !animation.keyframes().isEmpty()) animation.applyCurrentTo(act);
            out[0] = com.threedjava.render.FrameRenderer.render(scene, r, w, h);
        });
        return out[0];
    }

    private void execCommand(com.threedjava.edit.Command cmd) {
        if (cmd == null) return;
        runUi(() -> {
            if (commandStack != null) commandStack.execute(cmd);
            else cmd.execute();
        });
    }

    private void execTransformWithAutoKey(SceneObject o, com.threedjava.scene.Transform before, com.threedjava.scene.Transform after, String name) {
        if (o == null) return;
        runUi(() -> {
            com.threedjava.edit.TransformCommand tcmd = new com.threedjava.edit.TransformCommand(o, before, after, name);
            if (scene.autoKey()) {
                com.threedjava.edit.InsertKeyframeCommand kcmd = com.threedjava.edit.InsertKeyframeCommand.capture(animation, o.name, animation.currentFrame, after);
                if (commandStack != null) commandStack.execute(new com.threedjava.edit.CompositeCommand(name, java.util.List.of(tcmd, kcmd)));
                else { tcmd.execute(); kcmd.execute(); }
            } else {
                if (commandStack != null) commandStack.execute(tcmd);
                else tcmd.execute();
            }
        });
    }

    private void execCommandWithAutoKey(com.threedjava.edit.Command cmd, SceneObject o) {
        if (cmd == null) return;
        runUi(() -> {
            if (scene.autoKey() && o != null) {
                com.threedjava.edit.InsertKeyframeCommand kcmd = com.threedjava.edit.InsertKeyframeCommand.captureFromObject(animation, o, animation.currentFrame);
                if (commandStack != null) commandStack.execute(new com.threedjava.edit.CompositeCommand(cmd.name(), java.util.List.of(cmd, kcmd)));
                else { cmd.execute(); kcmd.execute(); }
            } else {
                if (commandStack != null) commandStack.execute(cmd);
                else cmd.execute();
            }
        });
    }

    private byte[] snapshotState() {
        try {
            java.nio.file.Path p = java.nio.file.Files.createTempFile("tdj-snap-", ".tdj");
            com.threedjava.io.SceneIO.save(scene, animation, p);
            byte[] b = java.nio.file.Files.readAllBytes(p);
            java.nio.file.Files.deleteIfExists(p);
            return b;
        } catch (Exception e) { return new byte[0]; }
    }

    private void restoreState(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return;
        try {
            java.nio.file.Path p = java.nio.file.Files.createTempFile("tdj-snap-", ".tdj");
            java.nio.file.Files.write(p, bytes);
            Scene loaded = com.threedjava.io.SceneIO.load(p, animation);
            java.nio.file.Files.deleteIfExists(p);
            applyLoadedScene(loaded);
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    private void applyLoadedScene(Scene loaded) {
        scene.clear();
        for (SceneObject o : loaded.objects()) scene.add(o);
        scene.camera().target = loaded.camera().target;
        scene.camera().distance = loaded.camera().distance;
        scene.camera().yaw = loaded.camera().yaw;
        scene.camera().pitch = loaded.camera().pitch;
        scene.camera().orthographic = loaded.camera().orthographic;
        scene.camera().orthoScale = loaded.camera().orthoScale;
        scene.setProportionalEdit(loaded.proportionalEdit());
        scene.setProportionalRadius(loaded.proportionalRadius());
        scene.setAutoKey(loaded.autoKey());
        solarBodies.clear(); onSolarBodies.accept(solarBodies);
    }

    private void execStateCommand(String name, Runnable applyAfter) {
        final byte[] before = snapshotState();
        runUi(() -> {
            if (commandStack != null) {
                // apply after once to capture state
                applyAfter.run();
                final byte[] after = snapshotState();
                // replace current undo entry with snapshot command by using a wrapper
                // easier: execute a command that toggles between before/after
                // but we already applied after; so push a no-op-like command? not possible.
                // Instead: restore before, then execute command that applies after.
                restoreState(before);
                commandStack.execute(new com.threedjava.edit.Command() {
                    public void execute(){ restoreState(after); }
                    public void undo(){ restoreState(before); }
                    public String name(){ return name; }
                });
            } else {
                applyAfter.run();
            }
        });
    }

    public void setRenderStyle(com.threedjava.render.RenderStyle style) { if (style != null) this.renderStyle = style; }
    public com.threedjava.render.RenderStyle getRenderStyle() { return renderStyle; }

    private com.threedjava.render.RenderStyle renderStyleForRender() {
        com.threedjava.render.RenderStyle rs = renderStyle;
        // keep live style but ensure mode matches MCP renderMode
        return rs;
    }
    public java.util.List<com.threedjava.demo.SolarSystemDemo.Body> solarBodies() { return solarBodies; }

    public static void main(String[] args) throws Exception {
        McpServer server = new McpServer();
        int port = -1;
        for (int i=0;i<args.length;i++) { if ("--tcp".equals(args[i]) && i+1<args.length) port = Integer.parseInt(args[++i]); }
        if (port > 0) server.serveTcp(port); else server.serve();
    }

    public void serve() {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(System.out, true, StandardCharsets.UTF_8)) {
            serveLoop(in, out);
        } catch (Exception e) { /* stdio closed */ }
    }

    public void serveTcp(int port) throws Exception {
        try (java.net.ServerSocket ss = new java.net.ServerSocket(port)) {
            System.err.println("three_d_java MCP TCP server listening on port " + port);
            while (true) {
                java.net.Socket s = ss.accept();
                Thread t = new Thread(() -> {
                    try (java.net.Socket sock = s;
                         BufferedReader in = new BufferedReader(new InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8));
                         PrintWriter out = new PrintWriter(sock.getOutputStream(), true, StandardCharsets.UTF_8)) {
                        serveLoop(in, out);
                    } catch (Exception ignored) { }
                }, "mcp-client");
                t.setDaemon(true);
                t.start();
            }
        }
    }

    private void serveLoop(BufferedReader in, PrintWriter out) throws Exception {
        String line;
        while ((line = in.readLine()) != null) {
            if (line.isBlank()) continue;
            String response;
            try { response = handle(line); }
            catch (Exception e) { response = error(null, -32603, "internal error: " + e.getMessage()); }
            if (response != null) out.println(response);
        }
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
        tools.add(tool("scene_info", "Scene summary (objects, edit/element mode, animation)", schema(Map.of())));
        tools.add(tool("mesh_info", "Mesh counts", schema(Map.of("object", prop("string", "name")))));
        tools.add(tool("object_info", "Object details (transform/material/modifiers/mesh counts)", schema(Map.of("object", prop("string","name (optional, defaults to active)")))));
        tools.add(tool("extrude_face", "Extrude face", schema(Map.of("object", prop("string", ""), "face", prop("integer", ""), "distance", prop("number", "")))));
        tools.add(tool("subdivide", "Linear subdivide (or selected faces)", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("catmull_clark", "Catmull-Clark", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("triangulate", "Triangulate", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("recalculate_normals", "Recalculate normals", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("flip_normals", "Flip normals", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("mirror", "Mirror", schema(Map.of("object", prop("string", ""), "axis", prop("string", "X/Y/Z")))));
        tools.add(tool("array", "Array", schema(Map.of("object", prop("string", ""), "count", prop("integer", ""), "dx", prop("number", ""), "dy", prop("number", ""), "dz", prop("number", "")))));
        tools.add(tool("loop_cut", "Loop cut from seed edge id", schema(Map.of("object", prop("string", ""), "edge", prop("integer", "edge id"), "t", prop("number", "slide 0..1")))));
        tools.add(tool("knife_plane", "Knife cut mesh by axis-aligned plane", schema(Map.of("object", prop("string", ""), "axis", prop("string", "X/Y/Z"), "offset", prop("number", "plane offset")))));
        tools.add(tool("merge_selected_vertices", "Merge selected vertices at center", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("bridge_selected_faces", "Bridge two selected faces (same vertex count)", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("merge_by_distance", "Merge vertices by distance", schema(Map.of("object", prop("string", ""), "distance", prop("number", "")))));
        tools.add(tool("delete_loose", "Delete loose vertices (no edges/faces)", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("poke_faces", "Poke selected faces (fan triangulation)", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("select_linked", "Select linked geometry from selected elements", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("select_boundary", "Select boundary/open edges and their verts", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("select_non_manifold", "Select non-manifold edges/verts", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("select_sharp_edges", "Select edges sharper than angle threshold", schema(Map.of("object", prop("string",""), "angle", prop("number","degrees, default 30")))));
        tools.add(tool("select_edge_loop", "Select edge loop from selected edge", schema(Map.of("object", prop("string","")))));
        tools.add(tool("select_random", "Randomly select elements", schema(Map.of("object", prop("string",""), "ratio", prop("number","0..1 default 0.5"), "seed", prop("integer","optional seed")))));
        tools.add(tool("smooth_vertices", "Smooth selected/all vertices", schema(Map.of("object", prop("string", ""), "factor", prop("number", "0..1 default 0.5"), "iterations", prop("integer", "default 1")))));
        tools.add(tool("shrink_fatten", "Move selected vertices along normals (negative=shrink)", schema(Map.of("object", prop("string", ""), "amount", prop("number", "default 0.1")))));
        tools.add(tool("decimate", "Simple decimate (collapse shortest edges)", schema(Map.of("object", prop("string", ""), "ratio", prop("number", "0.1..1 default 0.5")))));
        tools.add(tool("edge_slide", "Slide selected edge/vertex (MVP)", schema(Map.of("object", prop("string",""), "factor", prop("number","-1..1 default 0.1")))));
        tools.add(tool("uv_project", "Project UVs (planar XY or box)", schema(Map.of("object", prop("string",""), "mode", prop("string","xy|box"), "scale", prop("number","default 1.0")))));
        tools.add(tool("fill_hole", "Fill a boundary hole (uses selected boundary edge or first boundary edge)", schema(Map.of("object", prop("string",""), "edge", prop("integer","optional seed edge id")))));
        tools.add(tool("make_face", "Make face from selected vertices (>=3)", schema(Map.of("object", prop("string","")))));
        tools.add(tool("boolean_op", "Boolean (MVP, naive) on active/target object with tool object", schema(Map.of("target", prop("string","target object name"), "tool", prop("string","tool object name"), "op", prop("string","union|difference|intersect")))));
        tools.add(tool("delete_selected_elements", "Delete selected vertices/faces", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("select", "Select object by name", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("set_edit_mode", "Set edit mode OBJECT/EDIT", schema(Map.of("mode", prop("string", "OBJECT|EDIT")))));
        tools.add(tool("set_element_mode", "Set element mode VERTEX/EDGE/FACE", schema(Map.of("mode", prop("string", "VERTEX|EDGE|FACE")))));
        tools.add(tool("select_element", "Select one element by index (clears others)", schema(Map.of("object", prop("string", ""), "type", prop("string", "vertex|edge|face"), "index", prop("integer", "")))));
        tools.add(tool("duplicate_object", "Duplicate object", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("delete_object", "Delete object by name", schema(Map.of("object", prop("string", "")))));
        tools.add(tool("rename_object", "Rename object", schema(Map.of("object", prop("string", "current name"), "name", prop("string","new name")))));
        tools.add(tool("join_selected", "Join selected objects into active object (bakes transforms)", schema(Map.of())));
        tools.add(tool("separate_selected", "Separate selected faces of active/object into new object", schema(Map.of("object", prop("string","optional object name")))));
        tools.add(tool("separate_loose_parts", "Separate object into loose connected parts", schema(Map.of("object", prop("string","optional object name")))));
        tools.add(tool("set_render_mode", "Set render mode WIREFRAME/SOLID/EDIT", schema(Map.of("mode", prop("string", "WIREFRAME|SOLID|EDIT")))));
        tools.add(tool("get_view_settings", "Get viewport/render overlay settings", schema(Map.of())));
        tools.add(tool("set_view_overlay", "Set viewport overlay settings (solid wire overlay/grid/axes/shadows/backfaceCulling/origins/cursor/normals/faceOrientation)", schema(Map.of("solidWireOverlay", prop("string","OFF|LIGHT|DARK|SELECTED_ONLY"), "grid", prop("boolean",""), "axes", prop("boolean",""), "shadows", prop("boolean",""), "backfaceCulling", prop("boolean",""), "showOrigins", prop("boolean",""), "show3dCursor", prop("boolean",""), "showNormals", prop("boolean",""), "faceOrientation", prop("boolean","")))));
        tools.add(tool("transform_object", "Set object transform", schema(Map.of("object", prop("string", ""), "px", prop("number",""), "py", prop("number",""), "pz", prop("number",""), "rx", prop("number",""), "ry", prop("number",""), "rz", prop("number",""), "sx", prop("number",""), "sy", prop("number",""), "sz", prop("number","")))));
        tools.add(tool("add_keyframe", "Insert keyframe for object at frame", schema(Map.of("object", prop("string", ""), "frame", prop("integer", "")))));
        tools.add(tool("set_frame", "Set current animation frame", schema(Map.of("frame", prop("integer", "")))));
        tools.add(tool("export_obj", "Export OBJ path", schema(Map.of("object", prop("string", ""), "path", prop("string", "")))));
        tools.add(tool("import_obj", "Import OBJ as mesh object", schema(Map.of("path", prop("string", ""), "name", prop("string", "")))));
        tools.add(tool("export_stl", "Export active/object mesh as STL", schema(Map.of("object", prop("string", ""), "path", prop("string", "")))));
        tools.add(tool("import_stl", "Import ASCII STL as mesh object", schema(Map.of("path", prop("string", ""), "name", prop("string", "")))));
        tools.add(tool("import_gltf", "Import glTF 2.0 (.gltf/.glb) as mesh object (MVP)", schema(Map.of("path", prop("string", ""), "name", prop("string", "")))));
        tools.add(tool("scene_save", "Save native scene", schema(Map.of("path", prop("string", "")))));
        tools.add(tool("scene_load", "Load native scene", schema(Map.of("path", prop("string", "")))));
        tools.add(tool("animation_save", "Save animation tracks/keyframes to JSON file", schema(Map.of("path", prop("string","")))));
        tools.add(tool("animation_load", "Load animation tracks/keyframes from JSON file", schema(Map.of("path", prop("string","")))));
        tools.add(tool("set_animation", "Set animation properties (frameCount/fps/currentFrame)", schema(Map.of("frameCount", prop("integer",""), "fps", prop("integer",""), "currentFrame", prop("integer","")))));
        tools.add(tool("add_two_atoms", "Two atoms, 12 electrons each", schema(Map.of())));
        tools.add(tool("new_scene", "Clear the scene and animation (new project)", schema(Map.of())));
        tools.add(tool("set_material", "Set object material (base color/metallic/roughness)", schema(Map.of("object", prop("string",""), "r", prop("number",""), "g", prop("number",""), "b", prop("number",""), "metallic", prop("number",""), "roughness", prop("number","")))));
        tools.add(tool("set_texture", "Set object texture from image file path (png/jpg)", schema(Map.of("object", prop("string",""), "path", prop("string","image path")))));
        tools.add(tool("add_modifier", "Add modifier to object (mirror/subdiv/array/bevel/triangulate/solidify/smooth/weld/displace/decimate)", schema(Map.of("object", prop("string",""), "type", prop("string","mirror|subdiv|array|bevel|triangulate"), "axis", prop("string","X/Y/Z"), "levels", prop("integer",""), "count", prop("integer","")))));
        tools.add(tool("apply_modifiers", "Apply object modifiers to mesh (destructive)", schema(Map.of("object", prop("string","")))));
        tools.add(tool("apply_transform", "Bake object transform into mesh", schema(Map.of("object", prop("string",""), "location", prop("boolean","default true"), "rotation", prop("boolean","default true"), "scale", prop("boolean","default true")))));
        tools.add(tool("clear_modifiers", "Clear all modifiers from object", schema(Map.of("object", prop("string","")))));
        tools.add(tool("list_modifiers", "List object modifiers", schema(Map.of("object", prop("string","")))));
        tools.add(tool("origin_to_geometry", "Move object origin to mesh bounds center (keeps world position)", schema(Map.of("object", prop("string","")))));
        tools.add(tool("origin_to_cursor", "Move object origin to scene cursor (keeps world position)", schema(Map.of("object", prop("string","")))));
        tools.add(tool("bake_solar_system", "Bake solar system demo motion into per-object keyframes", schema(Map.of("step", prop("integer","frame step (default auto)")))));
        tools.add(tool("render_png", "Render a frame to PNG file (defaults to current frame)", schema(Map.of("path", prop("string", "output png path"), "width", prop("integer",""), "height", prop("integer",""), "frame", prop("integer","default current frame; applied atomically with the render")))));
        tools.add(tool("viewport_screenshot", "Render a viewport frame to PNG (alias of render_png; defaults to /tmp/opencode/viewport.png)", schema(Map.of("path", prop("string", "output png path"), "width", prop("integer",""), "height", prop("integer",""), "frame", prop("integer","default current frame; applied atomically with the render")))));
        tools.add(tool("render_png_sequence", "Render scene frames to PNG sequence folder", schema(Map.of("path", prop("string", "output dir"), "start", prop("integer",""), "end", prop("integer",""), "width", prop("integer",""), "height", prop("integer","")))));
        tools.add(tool("render_mp4", "Render scene to MP4 via ffmpeg (fallback: PNGs)", schema(Map.of("path", prop("string", "output mp4"), "start", prop("integer",""), "end", prop("integer",""), "width", prop("integer",""), "height", prop("integer","")))));
        tools.add(tool("set_camera", "Set camera (distance/yaw/pitch/target)", schema(Map.of("distance", prop("number",""), "yaw", prop("number",""), "pitch", prop("number",""), "tx", prop("number",""), "ty", prop("number",""), "tz", prop("number","")))));
        tools.add(tool("set_view_preset", "Set camera view preset FRONT/BACK/RIGHT/LEFT/TOP/BOTTOM/FRONT_RIGHT_TOP_USER and projection", schema(Map.of("preset", prop("string",""), "orthographic", prop("boolean","")))));
        tools.add(tool("set_transform_orientation", "Set transform orientation GLOBAL/LOCAL/VIEW/NORMAL", schema(Map.of("orientation", prop("string","GLOBAL|LOCAL|VIEW|NORMAL")))));
        tools.add(tool("set_transform_pivot", "Set transform pivot MEDIAN_POINT/ACTIVE_ELEMENT/INDIVIDUAL_ORIGINS/CURSOR/OBJECT_ORIGIN", schema(Map.of("pivot", prop("string","MEDIAN_POINT|ACTIVE_ELEMENT|INDIVIDUAL_ORIGINS|CURSOR|OBJECT_ORIGIN")))));
        tools.add(tool("set_proportional_edit", "Enable/disable proportional edit and optional radius", schema(Map.of("enabled", prop("boolean",""), "radius", prop("number","optional radius")))));
        tools.add(tool("get_proportional_edit", "Get proportional edit settings", schema(Map.of())));
        tools.add(tool("set_auto_key", "Enable/disable auto-key (insert keyframe on object transform commit)", schema(Map.of("enabled", prop("boolean","")))));
        tools.add(tool("get_auto_key", "Get auto-key setting", schema(Map.of())));
        tools.add(tool("frame_all", "Frame camera to all visible objects", schema(Map.of())));
        tools.add(tool("frame_selected", "Frame camera to selected object bounds", schema(Map.of("object", prop("string","optional object name; defaults to active/selected")))));
        tools.add(tool("focus_object", "Select object and frame camera on it", schema(Map.of("object", prop("string","")))));
        tools.add(tool("set_cursor", "Set 3D cursor position", schema(Map.of("x", prop("number",""), "y", prop("number",""), "z", prop("number","")))));
        tools.add(tool("cursor_to_selected", "Move 3D cursor to active/selected element center", schema(Map.of("object", prop("string","optional")))));
        tools.add(tool("selection_to_cursor", "Move selection (object or selected vertices) to 3D cursor", schema(Map.of("object", prop("string","optional")))));
        tools.add(tool("snap_to_grid", "Snap selected object(s) or selected vertices to grid", schema(Map.of("object", prop("string","optional"), "grid", prop("number","grid size default 1.0")))));
        tools.add(tool("set_object_visible", "Show/hide object and per-object wire overlay", schema(Map.of("object", prop("string","name"), "visible", prop("boolean",""), "showWire", prop("boolean","")))));
        tools.add(tool("set_object_display", "Set object display flags (visible/showWire)", schema(Map.of("object", prop("string","name"), "visible", prop("boolean",""), "showWire", prop("boolean","")))));
        tools.add(tool("unhide_all", "Make all objects visible", schema(Map.of())));
        tools.add(tool("set_shading", "Set object shading smooth/flat", schema(Map.of("object", prop("string",""), "smooth", prop("boolean","true=smooth, false=flat")))));
        tools.add(tool("list_capabilities", "List MCP/server capabilities and supported features", schema(Map.of())));
        tools.add(tool("add_solar_system", "Create a solar system demo (sun/planets/moon), materials/textures, orbit animation keyframes", schema(Map.of("frames", prop("integer", "animation frames (default 1200)"), "includeOrbits", prop("boolean", "add orbit line objects")))));
        tools.add(tool("undo", "Undo last command in the live app session", schema(Map.of())));
        tools.add(tool("redo", "Redo last undone command in the live app session", schema(Map.of())));
        tools.add(tool("submit_feedback", "Report issue", schema(Map.of("summary", prop("string", ""), "details", prop("string", "")))));
        tools.add(tool("list_actions", "List available UI/operator action IDs and labels", schema(Map.of())));
        tools.add(tool("run_action", "Run a UI/operator action by stable ID", schema(Map.of("id", prop("string","action id")))));
        tools.add(tool("last_action", "Get last action name/id/params (GUI bridge)", schema(Map.of())));
        tools.add(tool("operator_log", "Get recent operator log entries (GUI bridge)", schema(Map.of("limit", prop("integer","max entries (default 20)")))));
        return new Json.Obj(Map.of("tools", new Json.Arr(tools)));
    }

    private Json.Obj callTool(Json params) {
        if (!(params instanceof Json.Obj p)) return toolError("invalid params");
        String name = p.getString("name", "");
        Json args = p.get("arguments");
        Json.Obj a = args instanceof Json.Obj ao ? ao : new Json.Obj(Map.of());
        try {
            Json.Obj res = switch (name) {
                case "add_primitive" -> {
                    final PrimitiveType type = PrimitiveType.valueOf(a.getString("type", "CUBE"));
                    final String objName = a.getString("name", "object");
                    com.threedjava.edit.AddPrimitiveCommand cmd = new com.threedjava.edit.AddPrimitiveCommand(scene, type, objName);
                    execCommand(cmd);
                    SceneObject o = cmd.created();
                    onChange.run();
                    yield textContent("added " + (o == null ? objName : o.name));
                }
                case "list_objects" -> { StringBuilder sb = new StringBuilder(); for (SceneObject o : scene.objects()) sb.append(o.name).append(" (").append(o.mesh.vertexCount()).append("v/").append(o.mesh.faceCount()).append("f, vis=").append(o.visible).append(", sel=").append(o.selected).append(", mods=").append(o.modifiers.size()).append(")\n"); yield textContent(sb.toString().trim()); }
                case "scene_info" -> {
                    SceneObject active = scene.active();
                    String an = active == null ? "" : active.name;
                    yield textContent("objects=" + scene.objects().size()
                        + " active=" + an
                        + " editMode=" + scene.editMode()
                        + " elementMode=" + scene.elementMode()
                        + " renderMode=" + renderMode
                        + " frame=" + animation.currentFrame + "/" + animation.frameCount
                        + " fps=" + animation.fps
                        + " cameraDist=" + scene.camera().distance
                        + " cameraOrtho=" + scene.camera().orthographic
                        + " proportionalEdit=" + scene.proportionalEdit()
                        + " proportionalRadius=" + scene.proportionalRadius()
                        + " autoKey=" + scene.autoKey());
                }
                case "selection_info" -> {
                    SceneObject o = a.getString("object","").isEmpty() ? scene.active() : find(a.getString("object",""));
                    StringBuilder sb = new StringBuilder();
                    sb.append("active=").append(scene.active() == null ? "(none)" : scene.active().name).append("\n");
                    sb.append("editMode=").append(scene.editMode()).append(" elementMode=").append(scene.elementMode()).append("\n");
                    sb.append("selectedObjects=");
                    boolean first=true; for (SceneObject so : scene.selectedObjects()) { if(!first) sb.append(","); sb.append(so.name); first=false; }
                    sb.append("\n");
                    if (o != null) {
                        int sv=0,se=0,sf=0; for (var v:o.mesh.vertices()) if(v.selected) sv++; for (var e:o.mesh.edges()) if(e.selected) se++; for (var f:o.mesh.faces()) if(f.selected) sf++;
                        sb.append("object=").append(o.name).append(" selectedVerts=").append(sv).append(" selectedEdges=").append(se).append(" selectedFaces=").append(sf);
                    }
                    yield textContent(sb.toString());
                }
                case "mesh_info" -> {
                    SceneObject o = find(a.getString("object", ""));
                    if (o == null) yield toolError("object not found");
                    int sv=0,se=0,sf=0;
                    for (var v:o.mesh.vertices()) if(v.selected) sv++;
                    for (var e:o.mesh.edges()) if(e.selected) se++;
                    for (var f:o.mesh.faces()) if(f.selected) sf++;
                    com.threedjava.math.Bounds b = o.mesh.bounds();
                    yield textContent("verts=" + o.mesh.vertexCount() + " faces=" + o.mesh.faceCount() + " edges=" + o.mesh.edgeCount()
                        + " selected(v/e/f)=" + sv + "/" + se + "/" + sf
                        + " boundsMin=" + b.min().x + "," + b.min().y + "," + b.min().z
                        + " boundsMax=" + b.max().x + "," + b.max().y + "," + b.max().z);
                }
                case "object_info" -> { SceneObject o = a.getString("object","").isEmpty() ? scene.active() : find(a.getString("object","")); if(o==null) yield toolError("object not found"); StringBuilder sb=new StringBuilder(); sb.append("name=").append(o.name).append("\nvisible=").append(o.visible).append("\nselected=").append(o.selected).append("\nsmooth=").append(o.smoothShading).append("\nshowWire=").append(o.showWire); sb.append("\npos=").append(o.transform.position.x).append(",").append(o.transform.position.y).append(",").append(o.transform.position.z); sb.append("\nrot=").append(o.transform.rotation.x).append(",").append(o.transform.rotation.y).append(",").append(o.transform.rotation.z); sb.append("\nscale=").append(o.transform.scale.x).append(",").append(o.transform.scale.y).append(",").append(o.transform.scale.z); sb.append("\nalbedo=").append(o.material.albedo.x).append(",").append(o.material.albedo.y).append(",").append(o.material.albedo.z); sb.append("\nmetallic=").append(o.material.metallic).append("\nroughness=").append(o.material.roughness); sb.append("\ntexture=").append(o.material.texturePath==null?"":o.material.texturePath); sb.append("\nmesh=").append(o.mesh.vertexCount()).append("v/").append(o.mesh.edgeCount()).append("e/").append(o.mesh.faceCount()).append("f"); sb.append("\nmodifiers=").append(o.modifiers.size()); for(var m:o.modifiers) sb.append("\n - ").append(m.name()); yield textContent(sb.toString()); }
                case "extrude_face" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); final int face=(int)a.getNumber("face",0); final double dist=a.getNumber("distance",0.25); execCommand(new com.threedjava.edit.MeshEditCommand(o, "Extrude Face", m -> MeshOps.extrudeFace(m, face, dist))); onChange.run(); yield textContent("ok"); }
                case "subdivide" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); execCommand(new com.threedjava.edit.MeshEditCommand(o, "Subdivide", MeshOps::subdivideSelectedFaces)); onChange.run(); yield textContent("ok"); }
                case "catmull_clark" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); execCommand(new com.threedjava.edit.MeshEditCommand(o, "Catmull-Clark", MeshOps::catmullClark)); onChange.run(); yield textContent("ok"); }
                case "triangulate" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); execCommand(new com.threedjava.edit.MeshEditCommand(o, "Triangulate", MeshOps::triangulate)); onChange.run(); yield textContent("ok"); }
                case "recalculate_normals" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); execCommand(new com.threedjava.edit.MeshEditCommand(o, "Recalculate Normals", MeshOps::recalculateNormals)); onChange.run(); yield textContent("ok"); }
                case "flip_normals" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); execCommand(new com.threedjava.edit.MeshEditCommand(o, "Flip Normals", MeshOps::flipNormals)); onChange.run(); yield textContent("ok"); }
                case "mirror" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); final com.threedjava.mesh.Axis axis = com.threedjava.mesh.Axis.valueOf(a.getString("axis", "X")); execCommand(new com.threedjava.edit.MeshEditCommand(o, "Mirror", m -> MeshOps.mirror(m, axis, true))); onChange.run(); yield textContent("ok"); }
                case "array" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); final int count=(int)a.getNumber("count",3); final com.threedjava.math.Vec3 off=new com.threedjava.math.Vec3(a.getNumber("dx",2),a.getNumber("dy",0),a.getNumber("dz",0)); execCommand(new com.threedjava.edit.MeshEditCommand(o, "Array", m -> MeshOps.array(m, count, off))); onChange.run(); yield textContent("ok"); }
                case "loop_cut" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); final int edge=(int)a.getNumber("edge",0); final double t=a.getNumber("t",0.5); final int[] cuts={0}; execCommand(new com.threedjava.edit.MeshEditCommand(o, "Loop Cut", m -> cuts[0]=MeshOps.loopCut(m, edge, t))); onChange.run(); yield textContent("loop cut edges=" + cuts[0]); }
                case "knife_plane" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); final String axis=a.getString("axis","X"); final com.threedjava.math.Vec3 n = "Y".equalsIgnoreCase(axis)?new com.threedjava.math.Vec3(0,1,0):"Z".equalsIgnoreCase(axis)?new com.threedjava.math.Vec3(0,0,1):new com.threedjava.math.Vec3(1,0,0); final double off=a.getNumber("offset",0); final int[] cuts={0}; execCommand(new com.threedjava.edit.MeshEditCommand(o, "Knife Plane", m -> cuts[0]=MeshOps.knifePlane(m, n.mul(off), n))); onChange.run(); yield textContent("knife cuts="+cuts[0]); }
                case "merge_selected_vertices" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); execCommand(new com.threedjava.edit.MeshEditCommand(o, "Merge Selected Vertices", MeshOps::mergeSelectedVertices)); onChange.run(); yield textContent("ok"); }
                case "bridge_selected_faces" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); final int[] n={0}; execCommand(new com.threedjava.edit.MeshEditCommand(o, "Bridge Faces", m -> n[0]=MeshOps.bridgeSelectedFaces(m))); onChange.run(); yield textContent("bridged sides="+n[0]); }
                case "merge_by_distance" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); final double d=a.getNumber("distance", 1e-4); execCommand(new com.threedjava.edit.MeshEditCommand(o, "Merge by Distance", m -> MeshOps.mergeVerticesByDistance(m, d))); onChange.run(); yield textContent("ok"); }
                case "delete_loose" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); execCommand(new com.threedjava.edit.MeshEditCommand(o, "Delete Loose", MeshOps::deleteLooseVertices)); onChange.run(); yield textContent("ok"); }
                case "poke_faces" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); execCommand(new com.threedjava.edit.MeshEditCommand(o, "Poke Faces", MeshOps::pokeSelectedFaces)); onChange.run(); yield textContent("ok"); }
                case "select_linked" -> { SceneObject o = find(a.getString("object", "")); if (o != null) { MeshOps.selectLinked(o.mesh); yield textContent("ok"); } yield toolError("object not found"); }
                case "select_boundary" -> { SceneObject o = find(a.getString("object", "")); if (o != null) { MeshOps.selectBoundary(o.mesh); yield textContent("ok"); } yield toolError("object not found"); }
                case "select_non_manifold" -> { SceneObject o = find(a.getString("object", "")); if (o != null) { MeshOps.selectNonManifold(o.mesh); yield textContent("ok"); } yield toolError("object not found"); }
                case "select_sharp_edges" -> { SceneObject o = find(a.getString("object", "")); if (o != null) { MeshOps.selectSharpEdges(o.mesh, a.getNumber("angle", 30.0)); yield textContent("ok"); } yield toolError("object not found"); }
                case "select_edge_loop" -> { SceneObject o = find(a.getString("object", "")); if (o != null) { MeshOps.selectEdgeLoop(o.mesh); yield textContent("ok"); } yield toolError("object not found"); }
                case "select_random" -> { SceneObject o = find(a.getString("object", "")); if (o != null) { long seed = (long)a.getNumber("seed", System.currentTimeMillis()); MeshOps.selectRandom(o.mesh, a.getNumber("ratio", 0.5), seed); yield textContent("ok"); } yield toolError("object not found"); }
                case "smooth_vertices" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); final int it=(int)a.getNumber("iterations",1); final double fa=a.getNumber("factor",0.5); execCommand(new com.threedjava.edit.MeshEditCommand(o, "Smooth Vertices", m -> MeshOps.smoothVertices(m, it, fa))); onChange.run(); yield textContent("ok"); }
                case "shrink_fatten" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); final double am=a.getNumber("amount",0.1); execCommand(new com.threedjava.edit.MeshEditCommand(o, "Shrink/Fatten", m -> MeshOps.shrinkFatten(m, am))); onChange.run(); yield textContent("ok"); }
                case "decimate" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); final double ratio=a.getNumber("ratio",0.5); execCommand(new com.threedjava.edit.MeshEditCommand(o, "Decimate", m -> MeshOps.decimate(m, ratio))); onChange.run(); yield textContent("ok"); }
                case "edge_slide" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); final double fa=a.getNumber("factor",0.1); execCommand(new com.threedjava.edit.MeshEditCommand(o, "Edge Slide", m -> MeshOps.edgeSlideSelected(m, fa))); onChange.run(); yield textContent("ok"); }
                case "uv_project" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); final String mode=a.getString("mode","xy").toLowerCase(); final double sc=a.getNumber("scale",1.0); execCommand(new com.threedjava.edit.MeshEditCommand(o, "UV Project", m -> { if("box".equals(mode)) MeshOps.uvProjectBox(m, sc); else MeshOps.uvProjectPlanarXY(m, sc); })); onChange.run(); yield textContent("ok"); }
                case "fill_hole" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); int seed = (int)a.getNumber("edge", -1); if (seed < 0) { for (com.threedjava.mesh.Edge e : o.mesh.edges()) if (e.selected && e.isBoundary()) { seed = e.id; break; } if (seed < 0) for (com.threedjava.mesh.Edge e : o.mesh.edges()) if (e.isBoundary()) { seed = e.id; break; } } if (seed < 0) yield toolError("no boundary edge found"); final int sseed=seed; final boolean[] ok={false}; execCommand(new com.threedjava.edit.MeshEditCommand(o, "Fill Hole", m -> ok[0]=MeshOps.fillHole(m, sseed))); onChange.run(); yield textContent(ok[0] ? "ok" : "no hole filled"); }
                case "make_face" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); final boolean[] ok={false}; execCommand(new com.threedjava.edit.MeshEditCommand(o, "Make Face", m -> ok[0]=MeshOps.makeFaceFromSelected(m))); onChange.run(); yield textContent(ok[0] ? "ok" : "need >=3 selected vertices"); }
                case "boolean_op" -> {
                    SceneObject target=find(a.getString("target","")); SceneObject tool=find(a.getString("tool","")); if(target==null||tool==null) yield toolError("target/tool not found");
                    String op=a.getString("op","union").toLowerCase();
                    com.threedjava.mesh.MeshOps.BooleanOp bop = switch(op){ case "difference","subtract" -> com.threedjava.mesh.MeshOps.BooleanOp.DIFFERENCE; case "intersect","intersection" -> com.threedjava.mesh.MeshOps.BooleanOp.INTERSECT; default -> com.threedjava.mesh.MeshOps.BooleanOp.UNION; };
                    com.threedjava.mesh.Mesh ma=target.mesh.copy(); MeshOps.applyTransform(ma,target.modelMatrix());
                    com.threedjava.mesh.Mesh mb=tool.mesh.copy(); MeshOps.applyTransform(mb,tool.modelMatrix());
                    final com.threedjava.mesh.Mesh out = com.threedjava.mesh.MeshOps.booleanOp(ma, mb, bop);
                    final com.threedjava.mesh.Mesh beforeMesh = target.mesh.copy();
                    final com.threedjava.scene.Transform beforeT = target.transform.copy();
                    final int[] faceCount = {out.faceCount()};
                    execCommand(new com.threedjava.edit.Command() {
                        public void execute(){ target.mesh = out.copy(); target.transform.position=new com.threedjava.math.Vec3(0,0,0); target.transform.rotation=new com.threedjava.math.Vec3(0,0,0); target.transform.scale=new com.threedjava.math.Vec3(1,1,1); target.mesh.rebuild(); faceCount[0]=target.mesh.faceCount(); }
                        public void undo(){ target.mesh = beforeMesh.copy(); target.transform.copyFrom(beforeT); target.mesh.rebuild(); }
                        public String name(){ return "Boolean"; }
                    });
                    onChange.run(); yield textContent("ok faces=" + faceCount[0]);
                }
                case "delete_selected_elements" -> { SceneObject o = find(a.getString("object", "")); if (o == null) yield toolError("object not found"); execCommand(new com.threedjava.edit.MeshEditCommand(o, "Delete Selected", m -> { MeshOps.deleteSelectedFaces(m); MeshOps.deleteSelectedVertices(m); })); onChange.run(); yield textContent("ok"); }
                case "select" -> { scene.clearSelection(); SceneObject o = find(a.getString("object", "")); if (o != null) { o.selected = true; scene.setActive(o); } yield textContent("ok"); }
                case "select_all" -> { if (scene.editMode()==com.threedjava.scene.EditMode.EDIT) { SceneObject o=scene.active(); if(o!=null){ for(var v:o.mesh.vertices()) v.selected=true; for(var e:o.mesh.edges()) e.selected=true; for(var f:o.mesh.faces()) f.selected=true; } } else { for(SceneObject o: scene.objects()) o.selected=true; } yield textContent("ok"); }
                case "clear_selection" -> { for(SceneObject o: scene.objects()){ o.selected=false; for(var v:o.mesh.vertices()) v.selected=false; for(var e:o.mesh.edges()) e.selected=false; for(var f:o.mesh.faces()) f.selected=false; } yield textContent("ok"); }
                case "invert_selection" -> { if (scene.editMode()==com.threedjava.scene.EditMode.EDIT) { SceneObject o=scene.active(); if(o!=null){ var em=scene.elementMode(); if(em==com.threedjava.scene.ElementMode.VERTEX){ for(var v:o.mesh.vertices()) v.selected=!v.selected; } else if(em==com.threedjava.scene.ElementMode.EDGE){ for(var e:o.mesh.edges()) e.selected=!e.selected; } else { for(var f:o.mesh.faces()) f.selected=!f.selected; } } } else { for(SceneObject o: scene.objects()) o.selected=!o.selected; } yield textContent("ok"); }
                case "set_edit_mode" -> { scene.setEditMode("EDIT".equalsIgnoreCase(a.getString("mode","OBJECT")) ? com.threedjava.scene.EditMode.EDIT : com.threedjava.scene.EditMode.OBJECT); yield textContent("ok " + scene.editMode()); }
                case "set_element_mode" -> { scene.setElementMode(com.threedjava.scene.ElementMode.valueOf(a.getString("mode","VERTEX").toUpperCase())); yield textContent("ok " + scene.elementMode()); }
                case "select_element" -> { SceneObject o = find(a.getString("object","")); if (o==null) yield toolError("object not found"); for (com.threedjava.mesh.Vertex v:o.mesh.vertices()) v.selected=false; for (com.threedjava.mesh.Edge e:o.mesh.edges()) e.selected=false; for (com.threedjava.mesh.Face f:o.mesh.faces()) f.selected=false; String t=a.getString("type","vertex"); int idx=(int)a.getNumber("index",0); if ("vertex".equals(t) && idx < o.mesh.vertexCount()) o.mesh.vertex(idx).selected=true; else if ("edge".equals(t)) { for (com.threedjava.mesh.Edge e:o.mesh.edges()) if (e.id==idx) e.selected=true; } else if ("face".equals(t) && idx < o.mesh.faceCount()) o.mesh.face(idx).selected=true; yield textContent("ok"); }
                case "duplicate_object" -> {
                    SceneObject o = find(a.getString("object","")); if (o==null) yield toolError("object not found");
                    com.threedjava.edit.DuplicateObjectCommand cmd = new com.threedjava.edit.DuplicateObjectCommand(scene, o);
                    execCommand(cmd);
                    SceneObject c = cmd.created();
                    onChange.run();
                    yield c==null?toolError("duplicate failed"):textContent("duplicated " + c.name);
                }
                case "delete_object" -> {
                    SceneObject o = find(a.getString("object","")); if (o==null) yield toolError("object not found");
                    execCommand(new com.threedjava.edit.RemoveObjectCommand(scene, o));
                    onChange.run();
                    yield textContent("ok");
                }
                case "rename_object" -> {
                    SceneObject o = find(a.getString("object","")); if (o==null) yield toolError("object not found");
                    String nn=a.getString("name","").trim(); if(nn.isEmpty()) yield toolError("name required");
                    final String oldName = o.name; final String newName = nn;
                    execCommand(new com.threedjava.edit.Command() {
                        public void execute(){ o.name = newName; }
                        public void undo(){ o.name = oldName; }
                        public String name(){ return "Rename " + oldName; }
                    });
                    onChange.run();
                    yield textContent("ok " + o.name);
                }
                case "join_selected" -> {
                    java.util.List<SceneObject> sel = scene.selectedObjects();
                    if (sel.size() < 2) yield toolError("select at least 2 objects");
                    SceneObject target = scene.active() != null && sel.contains(scene.active()) ? scene.active() : sel.get(0);
                    final SceneObject tgt = target;
                    final java.util.List<SceneObject> removed = new java.util.ArrayList<>();
                    for (SceneObject so : sel) if (so != tgt) removed.add(so);
                    final com.threedjava.mesh.Mesh beforeMesh = tgt.mesh.copy();
                    final com.threedjava.scene.Transform beforeT = tgt.transform.copy();
                    com.threedjava.mesh.Mesh merged = new com.threedjava.mesh.Mesh();
                    for (SceneObject so : sel) { com.threedjava.mesh.Mesh copy = so.mesh.copy(); MeshOps.applyTransform(copy, so.modelMatrix()); MeshOps.merge(merged, copy); }
                    merged.rebuild();
                    final com.threedjava.mesh.Mesh afterMesh = merged;
                    execCommand(new com.threedjava.edit.Command() {
                        public void execute() {
                            tgt.mesh = afterMesh.copy(); tgt.mesh.rebuild();
                            tgt.transform.position = new com.threedjava.math.Vec3(0,0,0); tgt.transform.rotation = new com.threedjava.math.Vec3(0,0,0); tgt.transform.scale = new com.threedjava.math.Vec3(1,1,1);
                            for (SceneObject so : removed) scene.remove(so);
                            scene.clearSelection(); tgt.selected=true; scene.setActive(tgt);
                        }
                        public void undo() {
                            tgt.mesh = beforeMesh.copy(); tgt.mesh.rebuild();
                            tgt.transform.copyFrom(beforeT);
                            for (SceneObject so : removed) scene.add(so);
                            scene.clearSelection(); tgt.selected=true; scene.setActive(tgt);
                        }
                        public String name(){ return "Join Objects"; }
                    });
                    onChange.run();
                    yield textContent("ok " + target.name);
                }
                case "separate_selected" -> {
                    SceneObject o = a.getString("object","").isEmpty() ? scene.active() : find(a.getString("object",""));
                    if (o==null) yield toolError("object not found");
                    final com.threedjava.mesh.Mesh before = o.mesh.copy();
                    final com.threedjava.mesh.Mesh[] partHolder = new com.threedjava.mesh.Mesh[1];
                    final SceneObject[] added = new SceneObject[1];
                    // probe
                    com.threedjava.mesh.Mesh probe = o.mesh.copy();
                    partHolder[0] = MeshOps.separateSelectedFaces(probe);
                    if (partHolder[0].faceCount() == 0) yield toolError("no selected faces to separate");
                    final com.threedjava.mesh.Mesh afterOrig = probe;
                    final com.threedjava.mesh.Mesh part = partHolder[0];
                    execCommand(new com.threedjava.edit.Command() {
                        public void execute() {
                            o.mesh = afterOrig.copy(); o.mesh.rebuild();
                            if (added[0] == null) added[0] = scene.addMesh(o.name + "_part", part.copy());
                            else { added[0].mesh = part.copy(); scene.add(added[0]); }
                        }
                        public void undo() {
                            if (added[0] != null) scene.remove(added[0]);
                            o.mesh = before.copy(); o.mesh.rebuild();
                        }
                        public String name(){ return "Separate Selected"; }
                    });
                    onChange.run();
                    yield textContent("ok " + (added[0] == null ? (o.name + "_part") : added[0].name));
                }
                case "separate_loose_parts" -> {
                    SceneObject o = a.getString("object","").isEmpty() ? scene.active() : find(a.getString("object",""));
                    if (o==null) yield toolError("object not found");
                    final com.threedjava.mesh.Mesh before = o.mesh.copy();
                    java.util.List<com.threedjava.mesh.Mesh> parts = MeshOps.separateLooseParts(o.mesh.copy());
                    if (parts.size() <= 1) { o.mesh = before; yield textContent("ok parts=1"); }
                    final java.util.List<com.threedjava.mesh.Mesh> finalParts = parts;
                    final java.util.List<SceneObject> created = new java.util.ArrayList<>();
                    execCommand(new com.threedjava.edit.Command() {
                        public void execute() {
                            o.mesh = finalParts.get(0).copy(); o.mesh.rebuild();
                            if (created.isEmpty()) {
                                for(int i=1;i<finalParts.size();i++) created.add(scene.addMesh(o.name+"_part"+i, finalParts.get(i).copy()));
                            } else {
                                for (SceneObject c : created) { scene.add(c); }
                            }
                        }
                        public void undo() {
                            for (SceneObject c : created) scene.remove(c);
                            o.mesh = before.copy(); o.mesh.rebuild();
                        }
                        public String name(){ return "Separate Loose Parts"; }
                    });
                    onChange.run();
                    yield textContent("ok parts=" + finalParts.size() + " created=" + created.size());
                }
                case "set_render_mode" -> { renderMode = a.getString("mode","WIREFRAME").toUpperCase(); yield textContent("ok " + renderMode); }
                case "get_view_settings" -> textContent("renderMode=" + renderMode + " solidWireOverlay=" + renderStyle.solidWireOverlay + " grid=" + renderStyle.grid + " axes=" + renderStyle.axes + " shadows=" + renderStyle.shadows + " backfaceCulling=" + renderStyle.backfaceCulling + " showOrigins=" + renderStyle.showOrigins + " show3dCursor=" + renderStyle.show3dCursor + " showNormals=" + renderStyle.showNormals + " faceOrientation=" + renderStyle.faceOrientation);
                case "set_view_overlay" -> {
                    String sw = a.getString("solidWireOverlay", "");
                    if (!sw.isEmpty()) { try { renderStyle.solidWireOverlay = com.threedjava.render.RenderStyle.SolidWireOverlay.valueOf(sw.toUpperCase()); } catch (Exception ignored) {} }
                    if (a.get("grid") instanceof Json.Bool b) renderStyle.grid = b.value();
                    if (a.get("axes") instanceof Json.Bool b) renderStyle.axes = b.value();
                    if (a.get("shadows") instanceof Json.Bool b) renderStyle.shadows = b.value();
                    if (a.get("backfaceCulling") instanceof Json.Bool b) renderStyle.backfaceCulling = b.value();
                    if (a.get("showOrigins") instanceof Json.Bool b) renderStyle.showOrigins = b.value();
                    if (a.get("show3dCursor") instanceof Json.Bool b) renderStyle.show3dCursor = b.value();
                    if (a.get("showNormals") instanceof Json.Bool b) renderStyle.showNormals = b.value();
                    if (a.get("faceOrientation") instanceof Json.Bool b) renderStyle.faceOrientation = b.value();
                    onChange.run();
                    yield textContent("ok solidWireOverlay=" + renderStyle.solidWireOverlay + " showOrigins=" + renderStyle.showOrigins + " show3dCursor=" + renderStyle.show3dCursor + " showNormals=" + renderStyle.showNormals + " faceOrientation=" + renderStyle.faceOrientation);
                }
                case "set_proportional_edit" -> {
                    if (a.get("enabled") instanceof Json.Bool b) scene.setProportionalEdit(b.value());
                    if (a.get("radius") instanceof Json.Num n) scene.setProportionalRadius(n.value());
                    onChange.run();
                    yield textContent("ok proportionalEdit=" + scene.proportionalEdit() + " proportionalRadius=" + scene.proportionalRadius());
                }
                case "get_proportional_edit" -> textContent("proportionalEdit=" + scene.proportionalEdit() + " proportionalRadius=" + scene.proportionalRadius());
                case "set_auto_key" -> {
                    if (a.get("enabled") instanceof Json.Bool b) scene.setAutoKey(b.value());
                    onChange.run();
                    yield textContent("ok autoKey=" + scene.autoKey());
                }
                case "get_auto_key" -> textContent("autoKey=" + scene.autoKey());
                case "transform_object" -> {
                    SceneObject o = find(a.getString("object","")); if (o==null) yield toolError("object not found");
                    final com.threedjava.scene.Transform before = o.transform.copy();
                    final com.threedjava.scene.Transform after = o.transform.copy();
                    boolean changed = false;
                    if (a.get("px")!=null||a.get("py")!=null||a.get("pz")!=null) { after.position = new com.threedjava.math.Vec3(a.getNumber("px",after.position.x),a.getNumber("py",after.position.y),a.getNumber("pz",after.position.z)); changed = true; }
                    if (a.get("rx")!=null||a.get("ry")!=null||a.get("rz")!=null) { after.rotation = new com.threedjava.math.Vec3(a.getNumber("rx",after.rotation.x),a.getNumber("ry",after.rotation.y),a.getNumber("rz",after.rotation.z)); changed = true; }
                    if (a.get("sx")!=null||a.get("sy")!=null||a.get("sz")!=null) { after.scale = new com.threedjava.math.Vec3(a.getNumber("sx",after.scale.x),a.getNumber("sy",after.scale.y),a.getNumber("sz",after.scale.z)); changed = true; }
                    if (changed) {
                        execTransformWithAutoKey(o, before, after, "Transform " + o.name);
                    }
                    onChange.run();
                    yield textContent("ok");
                }
                case "set_transform_orientation" -> { scene.setOrientation(com.threedjava.scene.TransformOrientation.valueOf(a.getString("orientation","GLOBAL").toUpperCase())); onChange.run(); yield textContent("ok " + scene.orientation()); }
                case "set_transform_pivot" -> { scene.setPivot(com.threedjava.scene.Pivot.valueOf(a.getString("pivot","OBJECT_ORIGIN").toUpperCase())); onChange.run(); yield textContent("ok " + scene.pivot()); }
                case "frame_all" -> { scene.frameAll(); onChange.run(); yield textContent("ok"); }
                case "frame_selected" -> {
                    SceneObject o = a.getString("object","").isEmpty() ? scene.active() : find(a.getString("object",""));
                    if (o==null) yield toolError("object not found");
                    scene.clearSelection(); o.selected=true; scene.setActive(o);
                    scene.camera().frame(o.worldBounds());
                    onChange.run();
                    yield textContent("ok " + o.name);
                }
                case "focus_object" -> {
                    SceneObject o = find(a.getString("object","")); if (o==null) yield toolError("object not found");
                    scene.clearSelection(); o.selected=true; scene.setActive(o);
                    scene.camera().frame(o.worldBounds());
                    onChange.run();
                    yield textContent("ok " + o.name);
                }
                case "set_cursor" -> { scene.cursor().position = new com.threedjava.math.Vec3(a.getNumber("x", scene.cursor().position.x), a.getNumber("y", scene.cursor().position.y), a.getNumber("z", scene.cursor().position.z)); onChange.run(); yield textContent("ok"); }
                case "cursor_to_selected" -> {
                    SceneObject o = a.getString("object","").isEmpty() ? scene.active() : find(a.getString("object",""));
                    if (o==null) yield toolError("object not found");
                    com.threedjava.math.Vec3 center = o.mesh.bounds().center(); int n=0; double x=0,y=0,z=0;
                    boolean any=false; for (com.threedjava.mesh.Vertex v:o.mesh.vertices()) if(v.selected){ any=true; x+=v.position.x; y+=v.position.y; z+=v.position.z; n++; }
                    if (any && n>0) center = new com.threedjava.math.Vec3(x/n,y/n,z/n);
                    scene.cursor().cursorToSelection(o.modelMatrix().transformPoint(center)); onChange.run(); yield textContent("ok");
                }
                case "selection_to_cursor" -> {
                    SceneObject o = a.getString("object","").isEmpty() ? scene.active() : find(a.getString("object",""));
                    if (o==null) yield toolError("object not found");
                    if (scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
                        runUi(() -> {
                            com.threedjava.math.Vec3 local = o.modelMatrix().inverse().transformPoint(scene.cursor().position);
                            boolean any=false; for (com.threedjava.mesh.Vertex v: o.mesh.vertices()) if (v.selected) { any=true; break; }
                            for (com.threedjava.mesh.Vertex v: o.mesh.vertices()) if (!any || v.selected) v.position = local;
                            o.mesh.rebuild();
                        });
                    } else {
                        final com.threedjava.scene.Transform before = o.transform.copy();
                        final com.threedjava.scene.Transform after = o.transform.copy();
                        after.position = scene.cursor().position;
                        execTransformWithAutoKey(o, before, after, "Selection to Cursor");
                    }
                    onChange.run(); yield textContent("ok");
                }
                case "snap_to_grid" -> {
                    double g = a.getNumber("grid", 1.0);
                    SceneObject o = a.getString("object","").isEmpty() ? null : find(a.getString("object",""));
                    java.util.List<SceneObject> targets = new java.util.ArrayList<>();
                    if (o != null) targets.add(o); else targets.addAll(scene.selectedObjects());
                    if (targets.isEmpty() && scene.active()!=null) targets.add(scene.active());
                    if (scene.editMode() == com.threedjava.scene.EditMode.EDIT && scene.active()!=null) {
                        SceneObject ao = scene.active();
                        runUi(() -> {
                            boolean any=false; for (com.threedjava.mesh.Vertex v: ao.mesh.vertices()) if (v.selected) { any=true; break; }
                            for (com.threedjava.mesh.Vertex v: ao.mesh.vertices()) { if (any && !v.selected) continue; com.threedjava.math.Vec3 vp=v.position; v.position = new com.threedjava.math.Vec3(Math.round(vp.x/g)*g, Math.round(vp.y/g)*g, Math.round(vp.z/g)*g); }
                            ao.mesh.rebuild();
                        });
                    } else {
                        runUi(() -> {
                            java.util.List<com.threedjava.edit.Command> all = new java.util.ArrayList<>();
                            for (SceneObject so : targets) {
                                com.threedjava.math.Vec3 sp=so.transform.position;
                                com.threedjava.scene.Transform before = so.transform.copy();
                                com.threedjava.scene.Transform after = so.transform.copy();
                                after.position = new com.threedjava.math.Vec3(Math.round(sp.x/g)*g, Math.round(sp.y/g)*g, Math.round(sp.z/g)*g);
                                all.add(new com.threedjava.edit.TransformCommand(so, before, after, "Snap to Grid"));
                                if (scene.autoKey()) all.add(com.threedjava.edit.InsertKeyframeCommand.capture(animation, so.name, animation.currentFrame, after));
                            }
                            if (!all.isEmpty()) {
                                com.threedjava.edit.Command cmd = all.size() == 1 ? all.get(0) : new com.threedjava.edit.CompositeCommand("Snap to Grid", all);
                                if (commandStack != null) commandStack.execute(cmd); else cmd.execute();
                            }
                        });
                    }
                    onChange.run(); yield textContent("ok");
                }
                case "add_keyframe" -> { SceneObject o = find(a.getString("object","")); if (o==null) yield toolError("object not found"); int f = (int)a.getNumber("frame", animation.currentFrame); execCommand(com.threedjava.edit.InsertKeyframeCommand.capture(animation, o.name, f, o.transform)); onChange.run(); yield textContent("ok"); }
                case "delete_keyframe" -> { SceneObject o = find(a.getString("object","")); if (o==null) yield toolError("object not found"); int f = (int)a.getNumber("frame", animation.currentFrame); execCommand(new com.threedjava.edit.DeleteKeyframeCommand(animation, o.name, f)); onChange.run(); yield textContent("ok"); }
                case "clear_markers" -> { execCommand(new com.threedjava.edit.ClearMarkersCommand(animation)); onChange.run(); yield textContent("ok"); }
                case "set_frame" -> { final int setF=(int)a.getNumber("frame",0); runUi(() -> { animation.setCurrentFrame(setF); if (!solarBodies.isEmpty()) com.threedjava.demo.SolarSystemDemo.applyFrame(solarBodies, animation.currentFrame, animation.frameCount); animation.applyCurrentToScene(scene); SceneObject act=scene.active(); if(act!=null && !animation.hasTrack(act.name) && !animation.keyframes().isEmpty()) animation.applyCurrentTo(act); }); yield textContent("frame=" + animation.currentFrame); }
                case "set_animation_interpolation" -> { animation.interpolation = com.threedjava.animation.Interpolation.valueOf(a.getString("mode","LINEAR").toUpperCase()); yield textContent("ok " + animation.interpolation); }
                case "add_marker" -> { execCommand(new com.threedjava.edit.AddMarkerCommand(animation, (int)a.getNumber("frame", animation.currentFrame), a.getString("name","Marker"))); onChange.run(); yield textContent("ok"); }
                case "remove_marker" -> { execCommand(new com.threedjava.edit.RemoveMarkerCommand(animation, (int)a.getNumber("frame", animation.currentFrame))); onChange.run(); yield textContent("ok"); }
                case "list_markers" -> { StringBuilder sb=new StringBuilder(); for (com.threedjava.animation.Animation.Marker m : animation.markers()) { if(sb.length()>0) sb.append("\n"); sb.append(m.frame).append(": ").append(m.name); } yield textContent(sb.toString()); }
                case "animation_info" -> {
                    StringBuilder sb=new StringBuilder();
                    sb.append("frame=").append(animation.currentFrame).append("/").append(animation.frameCount);
                    sb.append(" fps=").append(animation.fps);
                    sb.append(" interpolation=").append(animation.interpolation);
                    sb.append("\ntracks=").append(animation.tracks().size());
                    for (var en : animation.tracks().entrySet()) sb.append("\n - ").append(en.getKey()).append(" keys=").append(en.getValue().size());
                    sb.append("\nmarkers=").append(animation.markers().size());
                    for (var m : animation.markers()) sb.append("\n - ").append(m.frame).append(": ").append(m.name);
                    yield textContent(sb.toString());
                }
                case "export_obj" -> { SceneObject o = find(a.getString("object", "")); if (o != null) { com.threedjava.io.ObjExporter.export(o.mesh, java.nio.file.Path.of(a.getString("path", "mesh.obj")), o.name); } yield textContent("ok"); }
                case "import_obj" -> {
                    java.nio.file.Path objPath = java.nio.file.Path.of(a.getString("path", ""));
                    com.threedjava.mesh.Mesh m = com.threedjava.io.ObjImporter.importMesh(objPath);
                    String base = objPath.getFileName().toString().replaceFirst("\\.[^.]+$", "");
                    com.threedjava.io.MtlImporter.MaterialData md = com.threedjava.io.MtlImporter.readFirst(objPath.resolveSibling(base + ".mtl"));
                    final String importName = a.getString("name", "ImportedOBJ");
                    final String[] importedName = {importName};
                    execStateCommand("Import OBJ", () -> {
                        SceneObject o = scene.addMesh(importName, m.copy());
                        o.material.albedo = md.kd;
                        importedName[0] = o.name;
                    });
                    onChange.run();
                    yield textContent("imported " + importedName[0]);
                }
                case "export_stl" -> { SceneObject o = find(a.getString("object", "")); if (o == null) o = scene.active(); if (o != null) { com.threedjava.io.StlExporter.export(o.mesh, java.nio.file.Path.of(a.getString("path", "mesh.stl")), o.name); } yield textContent("ok"); }
                case "export_gltf" -> { SceneObject o = find(a.getString("object", "")); if (o == null) o = scene.active(); if (o != null) { com.threedjava.io.GltfExporter.export(o.mesh, java.nio.file.Path.of(a.getString("path", "mesh.gltf")), o.name); } yield textContent("ok"); }
                case "export_glb" -> { SceneObject o = find(a.getString("object", "")); if (o == null) o = scene.active(); if (o != null) { com.threedjava.io.GltfExporter.exportGlb(o.mesh, java.nio.file.Path.of(a.getString("path", "mesh.glb")), o.name); } yield textContent("ok"); }
                case "export_gltf_scene" -> { com.threedjava.io.GltfExporter.exportScene(scene, java.nio.file.Path.of(a.getString("path", "scene.gltf")), a.getString("name", "scene")); yield textContent("ok"); }
                case "export_glb_scene" -> { com.threedjava.io.GltfExporter.exportSceneGlb(scene, java.nio.file.Path.of(a.getString("path", "scene.glb")), a.getString("name", "scene")); yield textContent("ok"); }
                case "import_stl" -> {
                    com.threedjava.mesh.Mesh m = com.threedjava.io.StlImporter.importAscii(java.nio.file.Path.of(a.getString("path", "")));
                    final String importName2 = a.getString("name", "ImportedSTL");
                    final String[] importedName = {importName2};
                    execStateCommand("Import STL", () -> { SceneObject o = scene.addMesh(importName2, m.copy()); importedName[0] = o.name; });
                    onChange.run();
                    yield textContent("imported " + importedName[0]);
                }
                case "import_gltf" -> {
                    com.threedjava.scene.Scene s2 = com.threedjava.io.GltfImporter.importScene(java.nio.file.Path.of(a.getString("path", "")), a.getString("name", "ImportedGLTF"));
                    final String[] importedName = {"(none)"};
                    execStateCommand("Import GLTF", () -> { SceneObject last=null; for (SceneObject o: s2.objects()) { SceneObject c = scene.addMesh(o.name, o.mesh.copy()); c.transform.copyFrom(o.transform); c.material = o.material; c.visible=o.visible; c.smoothShading=o.smoothShading; last=c; } importedName[0] = (last==null?"(none)":last.name); });
                    onChange.run();
                    yield textContent("imported " + importedName[0]);
                }
                case "scene_save" -> { com.threedjava.io.SceneIO.save(scene, animation, java.nio.file.Path.of(a.getString("path", "scene.tdj"))); yield textContent("ok"); }
                case "scene_load" -> {
                    final java.nio.file.Path scenePath = java.nio.file.Path.of(a.getString("path", "scene.tdj"));
                    execStateCommand("Load Scene", () -> {
                        try {
                            Scene loaded = com.threedjava.io.SceneIO.load(scenePath, animation);
                            applyLoadedScene(loaded);
                        } catch (Exception e) { throw new RuntimeException(e); }
                    });
                    onChange.run();
                    yield textContent("ok");
                }
                case "animation_save" -> {
                    java.nio.file.Path animPath = java.nio.file.Path.of(a.getString("path", "anim.json"));
                    java.util.Map<String, Json> root = new java.util.LinkedHashMap<>();
                    root.put("frameCount", new Json.Num(animation.frameCount));
                    root.put("fps", new Json.Num(animation.fps));
                    root.put("currentFrame", new Json.Num(animation.currentFrame));
                    root.put("interpolation", new Json.Str(animation.interpolation == null ? "LINEAR" : animation.interpolation.name()));
                    java.util.List<Json> markers = new java.util.ArrayList<>();
                    for (com.threedjava.animation.Animation.Marker mk : animation.markers()) {
                        java.util.Map<String, Json> mj = new java.util.LinkedHashMap<>();
                        mj.put("frame", new Json.Num(mk.frame));
                        mj.put("name", new Json.Str(mk.name));
                        markers.add(new Json.Obj(mj));
                    }
                    root.put("markers", new Json.Arr(markers));
                    java.util.List<Json> tracks = new java.util.ArrayList<>();
                    for (java.util.Map.Entry<String, java.util.List<com.threedjava.animation.Keyframe>> en : animation.tracks().entrySet()) {
                        java.util.Map<String, Json> t = new java.util.LinkedHashMap<>();
                        t.put("name", new Json.Str(en.getKey()));
                        java.util.List<Json> keys = new java.util.ArrayList<>();
                        for (com.threedjava.animation.Keyframe k : en.getValue()) {
                            java.util.Map<String, Json> kj = new java.util.LinkedHashMap<>();
                            kj.put("frame", new Json.Num(k.frame));
                            kj.put("px", new Json.Num(k.transform.position.x)); kj.put("py", new Json.Num(k.transform.position.y)); kj.put("pz", new Json.Num(k.transform.position.z));
                            kj.put("rx", new Json.Num(k.transform.rotation.x)); kj.put("ry", new Json.Num(k.transform.rotation.y)); kj.put("rz", new Json.Num(k.transform.rotation.z));
                            kj.put("sx", new Json.Num(k.transform.scale.x)); kj.put("sy", new Json.Num(k.transform.scale.y)); kj.put("sz", new Json.Num(k.transform.scale.z));
                            keys.add(new Json.Obj(kj));
                        }
                        t.put("keys", new Json.Arr(keys));
                        tracks.add(new Json.Obj(t));
                    }
                    root.put("tracks", new Json.Arr(tracks));
                    if (animPath.getParent()!=null) java.nio.file.Files.createDirectories(animPath.getParent());
                    java.nio.file.Files.writeString(animPath, Json.write(new Json.Obj(root)));
                    yield textContent("saved animation " + animPath.toAbsolutePath());
                }
                case "set_animation" -> {
                    final Json.Obj aa = a;
                    execStateCommand("Set Animation", () -> {
                        if (aa.get("frameCount") instanceof Json.Num n) animation.frameCount = Math.max(1, (int)n.value());
                        if (aa.get("fps") instanceof Json.Num n) animation.fps = Math.max(1, (int)n.value());
                        if (aa.get("currentFrame") instanceof Json.Num n) animation.setCurrentFrame((int)n.value());
                    });
                    onChange.run();
                    yield textContent("ok frameCount="+animation.frameCount+" fps="+animation.fps+" frame="+animation.currentFrame);
                }
                case "animation_load" -> {
                    java.nio.file.Path animPath2 = java.nio.file.Path.of(a.getString("path", "anim.json"));
                    execStateCommand("Load Animation", () -> {
                        try {
                            Json root = Json.parse(java.nio.file.Files.readString(animPath2));
                            if (!(root instanceof Json.Obj ro)) throw new RuntimeException("invalid animation json");
                            animation.frameCount = (int) ro.getNumber("frameCount", 1200);
                            animation.fps = (int) ro.getNumber("fps", 24);
                            animation.setCurrentFrame((int) ro.getNumber("currentFrame", 0));
                            try { animation.interpolation = com.threedjava.animation.Interpolation.valueOf(ro.getString("interpolation", "LINEAR").toUpperCase()); } catch (Exception ignored) {}
                            animation.tracks().clear();
                            animation.keyframes().clear();
                            animation.markers().clear();
                            Json markersJ = ro.get("markers");
                            if (markersJ instanceof Json.Arr marr) {
                                for (Json mj : marr.items()) {
                                    if (mj instanceof Json.Obj mo) animation.addMarker((int) mo.getNumber("frame", 0), mo.getString("name", "Marker"));
                                }
                            }
                            Json tracksJ = ro.get("tracks");
                            if (tracksJ instanceof Json.Arr arr) {
                                for (Json tj : arr.items()) {
                                    if (!(tj instanceof Json.Obj to)) continue;
                                    String tname = to.getString("name", "");
                                    Json keys = to.get("keys");
                                    if (keys instanceof Json.Arr ka) {
                                        for (Json kj : ka.items()) {
                                            if (!(kj instanceof Json.Obj ko)) continue;
                                            com.threedjava.scene.Transform tr = new com.threedjava.scene.Transform();
                                            tr.position = new com.threedjava.math.Vec3(ko.getNumber("px",0), ko.getNumber("py",0), ko.getNumber("pz",0));
                                            tr.rotation = new com.threedjava.math.Vec3(ko.getNumber("rx",0), ko.getNumber("ry",0), ko.getNumber("rz",0));
                                            tr.scale = new com.threedjava.math.Vec3(ko.getNumber("sx",1), ko.getNumber("sy",1), ko.getNumber("sz",1));
                                            animation.insertKeyframe(tname, (int)ko.getNumber("frame",0), tr);
                                        }
                                    }
                                }
                            }
                        } catch (RuntimeException re) { throw re; }
                        catch (Exception e) { throw new RuntimeException(e); }
                    });
                    onChange.run();
                    yield textContent("loaded animation " + animPath2.toAbsolutePath());
                }
                case "add_two_atoms" -> { execStateCommand("Add Two Atoms", () -> com.threedjava.animation.Atom.twoAtoms(scene)); onChange.run(); yield textContent("added two atoms + animated electrons (12 each)"); }
                case "new_scene" -> {
                    execStateCommand("New Scene", () -> {
                        scene.clear(); animation.clear(); solarBodies.clear(); onSolarBodies.accept(solarBodies);
                    });
                    onChange.run(); yield textContent("new scene");
                }
                case "set_material" -> {
                    SceneObject o = find(a.getString("object","")); if (o==null) yield toolError("object not found");
                    final com.threedjava.math.Vec3 oldAlbedo = o.material.albedo;
                    final double oldMet = o.material.metallic, oldRough = o.material.roughness;
                    com.threedjava.math.Vec3 albedo = oldAlbedo;
                    if (a.get("r") instanceof Json.Num n) albedo = new com.threedjava.math.Vec3(n.value(), albedo.y, albedo.z);
                    if (a.get("g") instanceof Json.Num n) albedo = new com.threedjava.math.Vec3(albedo.x, n.value(), albedo.z);
                    if (a.get("b") instanceof Json.Num n) albedo = new com.threedjava.math.Vec3(albedo.x, albedo.y, n.value());
                    final com.threedjava.math.Vec3 newAlbedo = albedo;
                    final double newMet = (a.get("metallic") instanceof Json.Num n) ? n.value() : oldMet;
                    final double newRough = (a.get("roughness") instanceof Json.Num n) ? n.value() : oldRough;
                    execCommand(new com.threedjava.edit.Command() {
                        public void execute(){ o.material.albedo = newAlbedo; o.material.metallic = newMet; o.material.roughness = newRough; }
                        public void undo(){ o.material.albedo = oldAlbedo; o.material.metallic = oldMet; o.material.roughness = oldRough; }
                        public String name(){ return "Set Material"; }
                    });
                    onChange.run(); yield textContent("ok");
                }
                case "set_texture" -> {
                    SceneObject o = find(a.getString("object","")); if (o==null) yield toolError("object not found");
                    String tp=a.getString("path",""); java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(new java.io.File(tp)); if (img==null) yield toolError("could not read image: "+tp);
                    final java.awt.image.BufferedImage oldTex = o.material.texture; final String oldPath = o.material.texturePath;
                    final java.awt.image.BufferedImage newTex = img; final String newPath = tp;
                    execCommand(new com.threedjava.edit.Command() {
                        public void execute(){ o.material.texture = newTex; o.material.texturePath = newPath; }
                        public void undo(){ o.material.texture = oldTex; o.material.texturePath = oldPath; }
                        public String name(){ return "Set Texture"; }
                    });
                    onChange.run(); yield textContent("ok");
                }
                case "add_modifier" -> {
                    SceneObject o = find(a.getString("object","")); if (o==null) yield toolError("object not found");
                    String type=a.getString("type","mirror");
                    final com.threedjava.mesh.Modifier mod = switch(type) {
                        case "mirror" -> new com.threedjava.mesh.MirrorModifier(com.threedjava.mesh.Axis.valueOf(a.getString("axis","X").toUpperCase()));
                        case "subdiv" -> { com.threedjava.mesh.SubdivisionModifier sm=new com.threedjava.mesh.SubdivisionModifier((int)a.getNumber("levels",1)); sm.catmullClark = "catmull".equalsIgnoreCase(a.getString("mode","")); yield sm; }
                        case "array" -> new com.threedjava.mesh.ArrayModifier((int)a.getNumber("count",3), new com.threedjava.math.Vec3(a.getNumber("dx",2),a.getNumber("dy",0),a.getNumber("dz",0)));
                        case "bevel" -> new com.threedjava.mesh.BevelModifier(a.getNumber("amount",0.1), a.getNumber("height",0.0));
                        case "triangulate" -> new com.threedjava.mesh.TriangulateModifier();
                        case "solidify" -> new com.threedjava.mesh.SolidifyModifier(a.getNumber("thickness",0.1));
                        case "smooth" -> new com.threedjava.mesh.SmoothModifier((int)a.getNumber("iterations",1), a.getNumber("factor",0.5));
                        case "weld" -> new com.threedjava.mesh.WeldModifier(a.getNumber("epsilon",0.0001));
                        case "displace" -> new com.threedjava.mesh.DisplaceModifier(a.getNumber("strength",0.2), a.getNumber("frequency",2.0));
                        case "decimate" -> new com.threedjava.mesh.DecimateModifier(a.getNumber("ratio",0.5));
                        default -> null;
                    };
                    if (mod == null) yield toolError("unknown modifier type");
                    execCommand(new com.threedjava.edit.Command() {
                        public void execute(){ o.modifiers.add(mod); }
                        public void undo(){ o.modifiers.remove(mod); }
                        public String name(){ return "Add Modifier"; }
                    });
                    onChange.run(); yield textContent("ok");
                }
                case "apply_modifiers" -> {
                    SceneObject o=find(a.getString("object","")); if(o==null) yield toolError("object not found");
                    final com.threedjava.mesh.Mesh beforeMesh = o.mesh.copy();
                    final java.util.List<com.threedjava.mesh.Modifier> beforeMods = new java.util.ArrayList<>(o.modifiers);
                    final com.threedjava.mesh.Mesh afterMesh = o.evaluatedMesh();
                    execCommand(new com.threedjava.edit.Command() {
                        public void execute(){ o.mesh = afterMesh.copy(); o.modifiers.clear(); o.mesh.rebuild(); }
                        public void undo(){ o.mesh = beforeMesh.copy(); o.modifiers.clear(); o.modifiers.addAll(beforeMods); o.mesh.rebuild(); }
                        public String name(){ return "Apply Modifiers"; }
                    });
                    onChange.run(); yield textContent("ok");
                }
                case "apply_transform" -> {
                    SceneObject o=find(a.getString("object","")); if(o==null) yield toolError("object not found");
                    final boolean loc = !(a.get("location") instanceof Json.Bool b1) || b1.value();
                    final boolean rot = !(a.get("rotation") instanceof Json.Bool b2) || b2.value();
                    final boolean scl = !(a.get("scale") instanceof Json.Bool b3) || b3.value();
                    final com.threedjava.mesh.Mesh beforeMesh = o.mesh.copy();
                    final com.threedjava.math.Vec3 oldPos = o.transform.position;
                    final com.threedjava.math.Vec3 oldRot = o.transform.rotation;
                    final com.threedjava.math.Vec3 oldScale = o.transform.scale;
                    com.threedjava.edit.Command cmd = new com.threedjava.edit.Command() {
                        public String name(){ return "Apply Transform"; }
                        public void execute() {
                            com.threedjava.math.Mat4 m = new com.threedjava.scene.Transform(
                                    loc ? oldPos : com.threedjava.math.Vec3.ZERO,
                                    rot ? oldRot : com.threedjava.math.Vec3.ZERO,
                                    scl ? oldScale : new com.threedjava.math.Vec3(1,1,1)).toMatrix();
                            for (int i=0;i<o.mesh.vertexCount();i++) o.mesh.vertex(i).position = m.transformPoint(o.mesh.vertex(i).position);
                            o.mesh.rebuild();
                            if (loc) o.transform.position = com.threedjava.math.Vec3.ZERO;
                            if (rot) o.transform.rotation = com.threedjava.math.Vec3.ZERO;
                            if (scl) o.transform.scale = new com.threedjava.math.Vec3(1,1,1);
                        }
                        public void undo() {
                            o.mesh = beforeMesh.copy();
                            o.transform.position = oldPos; o.transform.rotation = oldRot; o.transform.scale = oldScale;
                            o.mesh.rebuild();
                        }
                    };
                    execCommandWithAutoKey(cmd, o);
                    onChange.run(); yield textContent("ok");
                }
                case "clear_modifiers" -> {
                    SceneObject o=find(a.getString("object","")); if(o==null) yield toolError("object not found");
                    final java.util.List<com.threedjava.mesh.Modifier> beforeMods = new java.util.ArrayList<>(o.modifiers);
                    execCommand(new com.threedjava.edit.Command() {
                        public void execute(){ o.modifiers.clear(); }
                        public void undo(){ o.modifiers.clear(); o.modifiers.addAll(beforeMods); }
                        public String name(){ return "Clear Modifiers"; }
                    });
                    onChange.run(); yield textContent("ok");
                }
                case "list_modifiers" -> { SceneObject o=find(a.getString("object","")); if(o==null) yield toolError("object not found"); StringBuilder sb=new StringBuilder(); for(int i=0;i<o.modifiers.size();i++){ if(i>0) sb.append("\n"); sb.append(i).append(": ").append(o.modifiers.get(i).name()); } yield textContent(sb.toString()); }
                case "origin_to_geometry" -> {
                    SceneObject o=find(a.getString("object","")); if(o==null) yield toolError("object not found");
                    final com.threedjava.mesh.Mesh beforeMesh = o.mesh.copy();
                    final com.threedjava.math.Vec3 oldPos = o.transform.position;
                    final com.threedjava.math.Vec3 c = o.mesh.bounds().center();
                    com.threedjava.edit.Command cmd = new com.threedjava.edit.Command() {
                        public String name(){ return "Origin to Geometry"; }
                        public void execute(){ com.threedjava.mesh.MeshOps.originToGeometry(o.mesh); o.transform.position = oldPos.add(new com.threedjava.scene.Transform(com.threedjava.math.Vec3.ZERO, o.transform.rotation, o.transform.scale).toMatrix().transformPoint(c)); o.mesh.rebuild(); }
                        public void undo(){ o.mesh = beforeMesh.copy(); o.transform.position = oldPos; o.mesh.rebuild(); }
                    };
                    execCommandWithAutoKey(cmd, o); onChange.run(); yield textContent("ok");
                }
                case "origin_to_cursor" -> {
                    SceneObject o=find(a.getString("object","")); if(o==null) yield toolError("object not found");
                    final com.threedjava.mesh.Mesh beforeMesh = o.mesh.copy();
                    final com.threedjava.math.Vec3 oldPos = o.transform.position;
                    final com.threedjava.math.Vec3 local = o.modelMatrix().inverse().transformPoint(scene.cursor().position);
                    com.threedjava.edit.Command cmd = new com.threedjava.edit.Command() {
                        public String name(){ return "Origin to Cursor"; }
                        public void execute(){ com.threedjava.mesh.MeshOps.originToPoint(o.mesh, local); o.transform.position = oldPos.add(new com.threedjava.scene.Transform(com.threedjava.math.Vec3.ZERO, o.transform.rotation, o.transform.scale).toMatrix().transformPoint(local)); o.mesh.rebuild(); }
                        public void undo(){ o.mesh = beforeMesh.copy(); o.transform.position = oldPos; o.mesh.rebuild(); }
                    };
                    execCommandWithAutoKey(cmd, o); onChange.run(); yield textContent("ok");
                }
                case "bake_solar_system" -> {
                    if (solarBodies.isEmpty()) yield toolError("no solar system demo loaded");
                    final int step = (int)a.getNumber("step", Math.max(1, animation.frameCount/120));
                    execStateCommand("Bake Solar System", () -> {
                        for (int f=0; f<=animation.frameCount; f+=step) { com.threedjava.demo.SolarSystemDemo.applyFrame(solarBodies, f, animation.frameCount); for (com.threedjava.demo.SolarSystemDemo.Body b: solarBodies) if (b.object!=null) animation.insertKeyframe(b.object.name, f, b.object.transform); }
                        com.threedjava.demo.SolarSystemDemo.applyFrame(solarBodies, animation.currentFrame, animation.frameCount);
                    });
                    onChange.run(); yield textContent("baked solar system step="+step);
                }
                case "undo" -> { onUndo.run(); onChange.run(); yield textContent("ok undo"); }
                case "redo" -> { onRedo.run(); onChange.run(); yield textContent("ok redo"); }
                case "list_capabilities" -> textContent(String.join("\n",
                        "three_d_java MCP capabilities:",
                        "- primitives: add_primitive, add_two_atoms, add_solar_system",
                        "- scene: new_scene, list_objects, scene_info, selection_info, object_info, select, duplicate_object, delete_object, transform_object, set_transform_orientation, set_transform_pivot, set_proportional_edit/get_proportional_edit, set_auto_key/get_auto_key, set_material, set_texture, add_modifier, apply_modifiers, clear_modifiers, list_modifiers, apply_transform, set_object_visible, set_object_display, set_shading, set_camera, set_view_preset",
                        "- mesh: mesh_info, extrude_face, subdivide, catmull_clark, triangulate, flip_normals, recalculate_normals, merge_by_distance, merge_selected_vertices, delete_selected_elements, loop_cut, knife_plane, bridge_selected_faces, delete_loose, poke_faces, select_linked, select_boundary, select_non_manifold, select_sharp_edges, select_edge_loop, select_random, smooth_vertices, shrink_fatten, decimate, edge_slide, uv_project, fill_hole, make_face",
                        "- edit/selection: set_edit_mode, set_element_mode, select_element",
                        "- render/anim: set_render_mode, get_view_settings, set_view_overlay, set_frame, add_keyframe, bake_solar_system, animation_save, animation_load, set_animation, render_png, viewport_screenshot, render_png_sequence, render_mp4",
                        "- io: import_obj, import_stl, import_gltf(.gltf/.glb), export_obj, export_stl, export_gltf, export_glb, export_gltf_scene, export_glb_scene, scene_save, scene_load, animation_save, animation_load",
                        "- control: run app with --mcp-tcp <port> to control live UI session; stdio mode also supported; undo/redo available in live session",
                        "- notes: solar system demo creates sun/planets/moon + orbit lines + textures + animation; bake_solar_system converts to keyframes"));
                case "set_camera" -> {
                    if (a.get("distance") instanceof Json.Num n) scene.camera().distance = n.value();
                    if (a.get("yaw") instanceof Json.Num n) scene.camera().yaw = n.value();
                    if (a.get("pitch") instanceof Json.Num n) scene.camera().pitch = n.value();
                    double tx = scene.camera().target.x, ty = scene.camera().target.y, tz = scene.camera().target.z;
                    if (a.get("tx") instanceof Json.Num n) tx = n.value();
                    if (a.get("ty") instanceof Json.Num n) ty = n.value();
                    if (a.get("tz") instanceof Json.Num n) tz = n.value();
                    scene.camera().target = new com.threedjava.math.Vec3(tx,ty,tz);
                    yield textContent("ok");
                }
                case "set_view_preset" -> {
                    String preset = a.getString("preset", "FRONT_RIGHT_TOP_USER").toUpperCase();
                    scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.valueOf(preset));
                    if (a.get("orthographic") instanceof Json.Bool b) scene.camera().orthographic = b.value();
                    onChange.run();
                    yield textContent("ok " + preset);
                }
                case "set_object_visible", "set_object_display" -> {
                    SceneObject o = find(a.getString("object",""));
                    if (o==null) yield toolError("object not found");
                    final Boolean vis = (a.get("visible") instanceof Json.Bool b) ? b.value() : null;
                    final Boolean wire = (a.get("showWire") instanceof Json.Bool b) ? b.value() : null;
                    final boolean oldVis = o.visible, oldWire = o.showWire;
                    execCommand(new com.threedjava.edit.Command() {
                        public void execute(){ if (vis!=null) o.visible = vis; if (wire!=null) o.showWire = wire; }
                        public void undo(){ o.visible = oldVis; o.showWire = oldWire; }
                        public String name(){ return "Set Object Display"; }
                    });
                    onChange.run();
                    yield textContent("ok");
                }
                case "unhide_all" -> {
                    final java.util.List<SceneObject> objs = new java.util.ArrayList<>(scene.objects());
                    final java.util.List<Boolean> old = new java.util.ArrayList<>();
                    for (SceneObject o : objs) old.add(o.visible);
                    execCommand(new com.threedjava.edit.Command() {
                        public void execute(){ for (SceneObject o : objs) o.visible = true; }
                        public void undo(){ for (int i=0;i<objs.size();i++) objs.get(i).visible = old.get(i); }
                        public String name(){ return "Unhide All"; }
                    });
                    onChange.run();
                    yield textContent("ok");
                }
                case "set_shading" -> {
                    SceneObject o = find(a.getString("object",""));
                    if (o==null) yield toolError("object not found");
                    final boolean smooth = !(a.get("smooth") instanceof Json.Bool b) || b.value();
                    final boolean oldSmooth = o.smoothShading;
                    execCommand(new com.threedjava.edit.Command() {
                        public void execute(){ o.smoothShading = smooth; }
                        public void undo(){ o.smoothShading = oldSmooth; }
                        public String name(){ return "Set Shading"; }
                    });
                    onChange.run();
                    yield textContent("ok smooth=" + smooth);
                }
                case "add_solar_system" -> {
                    final int frames = (int) a.getNumber("frames", 1200);
                    boolean orbits = true;
                    if (a.get("includeOrbits") instanceof Json.Bool bb) orbits = bb.value();
                    final boolean forbits = orbits;
                    final int[] bodyCount = {0};
                    execStateCommand("Add Solar System", () -> {
                        solarBodies = com.threedjava.demo.SolarSystemDemo.create(scene, frames, forbits);
                        animation.frameCount = frames;
                        animation.fps = 24;
                        animation.setCurrentFrame(0);
                        com.threedjava.demo.SolarSystemDemo.applyFrame(solarBodies, 0, frames);
                        scene.camera().target = new com.threedjava.math.Vec3(0,0,0);
                        scene.camera().distance = 40;
                        scene.camera().yaw = 35;
                        scene.camera().pitch = 55;
                        onSolarBodies.accept(solarBodies);
                        bodyCount[0] = solarBodies.size();
                    });
                    onChange.run();
                    yield textContent("created solar system: " + bodyCount[0] + " bodies, frames=" + frames + ", orbits=" + forbits + ". Use set_frame/render_png_sequence to animate.");
                }
                case "viewport_screenshot", "render_png" -> {
                    String def = "viewport_screenshot".equals(name) ? "/tmp/opencode/viewport.png" : "/tmp/opencode/frame.png";
                    java.nio.file.Path outP = java.nio.file.Path.of(a.getString("path", def));
                    int w=evenDim((int)a.getNumber("width",320)), h=evenDim((int)a.getNumber("height",240));
                    com.threedjava.render.WireframeRenderer r = new com.threedjava.render.WireframeRenderer();
                    r.style.solidWireOverlay = renderStyle.solidWireOverlay;
                    r.style.shadows = renderStyle.shadows;
                    r.style.backfaceCulling = renderStyle.backfaceCulling;
                    r.style.grid = renderStyle.grid;
                    r.style.axes = renderStyle.axes;
                    r.style.showOrigins = renderStyle.showOrigins;
                    r.style.show3dCursor = renderStyle.show3dCursor;
                    r.style.showNormals = renderStyle.showNormals;
                    r.style.faceOrientation = renderStyle.faceOrientation;
                    if ("SOLID".equals(renderMode)) { r.renderMode = com.threedjava.render.RenderMode.SOLID; r.style.flatFill=true; }
                    else if ("EDIT".equals(renderMode)) { r.renderMode = com.threedjava.render.RenderMode.EDIT; }
                    int shotFrame = a.get("frame") instanceof Json.Num fn ? (int) fn.value() : animation.currentFrame;
                    java.awt.image.BufferedImage img = renderFrameOnEdt(r, w, h, shotFrame);
                    if (outP.getParent()!=null) java.nio.file.Files.createDirectories(outP.getParent());
                    javax.imageio.ImageIO.write(img, "png", outP.toFile());
                    yield textContent("rendered png " + outP.toAbsolutePath());
                }
                case "render_png_sequence" -> {
                    java.nio.file.Path dir = java.nio.file.Path.of(a.getString("path", "/tmp/opencode/frames"));
                    int start=(int)a.getNumber("start",0), end=(int)a.getNumber("end", Math.min(animation.frameCount, start+30));
                    int w=evenDim((int)a.getNumber("width",320)), h=evenDim((int)a.getNumber("height",240));
                    com.threedjava.render.WireframeRenderer r = new com.threedjava.render.WireframeRenderer();
                    r.style.solidWireOverlay = renderStyle.solidWireOverlay;
                    r.style.shadows = renderStyle.shadows;
                    r.style.backfaceCulling = renderStyle.backfaceCulling;
                    r.style.grid = renderStyle.grid;
                    r.style.axes = renderStyle.axes;
                    r.style.showOrigins = renderStyle.showOrigins;
                    r.style.show3dCursor = renderStyle.show3dCursor;
                    r.style.showNormals = renderStyle.showNormals;
                    r.style.faceOrientation = renderStyle.faceOrientation;
                    if ("SOLID".equals(renderMode)) { r.renderMode = com.threedjava.render.RenderMode.SOLID; r.style.flatFill=true; }
                    else if ("EDIT".equals(renderMode)) { r.renderMode = com.threedjava.render.RenderMode.EDIT; }
                    java.nio.file.Files.createDirectories(dir);
                    for (int f=start; f<=end; f++) { java.awt.image.BufferedImage img = renderFrameOnEdt(r, w, h, f); javax.imageio.ImageIO.write(img, "png", dir.resolve(String.format("frame_%05d.png", f)).toFile()); }
                    yield textContent("rendered " + dir + " frames " + start + ".." + end);
                }
                case "render_mp4" -> {
                    java.nio.file.Path outMp4 = java.nio.file.Path.of(a.getString("path", "/tmp/opencode/render.mp4"));
                    int start=(int)a.getNumber("start",0), end=(int)a.getNumber("end", Math.min(animation.frameCount, start+30));
                    int w=evenDim((int)a.getNumber("width",320)), h=evenDim((int)a.getNumber("height",240));
                    java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("tdj_mcp_render");
                    com.threedjava.render.WireframeRenderer r = new com.threedjava.render.WireframeRenderer();
                    r.style.solidWireOverlay = renderStyle.solidWireOverlay;
                    r.style.shadows = renderStyle.shadows;
                    r.style.backfaceCulling = renderStyle.backfaceCulling;
                    r.style.grid = renderStyle.grid;
                    r.style.axes = renderStyle.axes;
                    r.style.showOrigins = renderStyle.showOrigins;
                    r.style.show3dCursor = renderStyle.show3dCursor;
                    r.style.showNormals = renderStyle.showNormals;
                    r.style.faceOrientation = renderStyle.faceOrientation;
                    if ("SOLID".equals(renderMode)) { r.renderMode = com.threedjava.render.RenderMode.SOLID; r.style.flatFill=true; }
                    else if ("EDIT".equals(renderMode)) { r.renderMode = com.threedjava.render.RenderMode.EDIT; }
                    for (int f=start; f<=end; f++) { java.awt.image.BufferedImage img = renderFrameOnEdt(r, w, h, f); javax.imageio.ImageIO.write(img, "png", dir.resolve(String.format("frame_%05d.png", f)).toFile()); }
                    if (com.threedjava.render.VideoExporter.ffmpegAvailable()) {
                        com.threedjava.render.VideoExporter.exportMp4(dir, "frame_%05d.png", Math.max(1, animation.fps), outMp4);
                        yield textContent("rendered mp4 " + outMp4);
                    } else {
                        yield textContent("ffmpeg not found; frames at " + dir);
                    }
                }
                case "submit_feedback" -> textContent("feedback received");
                case "list_actions" -> {
                    java.util.List<Json> arr = new ArrayList<>();
                    for (String[] it : actionList.get()) {
                        if (it == null || it.length < 2) continue;
                        Map<String, Json> m = new LinkedHashMap<>();
                        m.put("id", new Json.Str(it[0]));
                        m.put("label", new Json.Str(it[1]));
                        arr.add(new Json.Obj(m));
                    }
                    yield textContent(Json.write(new Json.Arr(arr)));
                }
                case "run_action" -> {
                    String aid = a.getString("id", "").trim();
                    if (aid.isEmpty()) yield toolError("id required");
                    final boolean[] ok = {false};
                    runUi(() -> ok[0] = Boolean.TRUE.equals(actionRun.apply(aid)));
                    yield ok[0] ? textContent("ok") : toolError("unknown action id: " + aid);
                }
                case "last_action" -> {
                    String[] info = lastActionInfo.get();
                    Map<String, Json> m = new LinkedHashMap<>();
                    m.put("name", new Json.Str(info.length > 0 && info[0] != null ? info[0] : ""));
                    m.put("id", new Json.Str(info.length > 1 && info[1] != null ? info[1] : ""));
                    m.put("params", new Json.Str(info.length > 2 && info[2] != null ? info[2] : ""));
                    yield textContent(Json.write(new Json.Obj(m)));
                }
                case "operator_log" -> {
                    int limit = (int) a.getNumber("limit", 20);
                    if (limit < 0) limit = 0;
                    java.util.List<Json> arr = new ArrayList<>();
                    int i = 0;
                    for (String e : operatorLogInfo.get()) {
                        if (i++ >= limit) break;
                        arr.add(new Json.Str(e == null ? "" : e));
                    }
                    yield textContent(Json.write(new Json.Arr(arr)));
                }
                default -> toolError("unknown tool: " + name);
            };
            if (isMutatingTool(name)) onChange.run();
            return res;
        } catch (Exception e) { return toolError(e.getMessage()); }
    }

    private static boolean isMutatingTool(String name) {
        return switch (name) {
            case "add_primitive","extrude_face","subdivide","catmull_clark","triangulate","recalculate_normals","flip_normals","mirror","array",
                 "loop_cut","knife_plane","merge_selected_vertices","bridge_selected_faces","merge_by_distance","delete_selected_elements","delete_loose","poke_faces","select_linked","select_boundary","select_non_manifold","select_sharp_edges","select_edge_loop","select_random","smooth_vertices","shrink_fatten","decimate","edge_slide","uv_project","fill_hole","make_face",
                 "select","select_all","clear_selection","invert_selection","set_edit_mode","set_element_mode","select_element","duplicate_object","delete_object","rename_object","join_selected","separate_selected","separate_loose_parts","set_render_mode",
                 "transform_object","add_keyframe","delete_keyframe","set_frame","set_animation_interpolation","add_marker","remove_marker","clear_markers","import_obj","import_stl","import_gltf","scene_save","scene_load","animation_save","animation_load",
                 "add_two_atoms","new_scene","set_material","set_texture","add_modifier","apply_modifiers","apply_transform","origin_to_geometry","origin_to_cursor","bake_solar_system","add_solar_system","set_camera","set_object_visible","set_object_display","set_shading",
                 "set_transform_orientation","set_transform_pivot","set_proportional_edit","set_auto_key","frame_all","frame_selected","focus_object","set_cursor","cursor_to_selected","selection_to_cursor","snap_to_grid","set_view_overlay","set_view_preset","undo","redo" -> true;
            default -> false;
        };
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

    private static int evenDim(int v) { int n = Math.max(2, v); return (n % 2 == 0) ? n : n + 1; }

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
