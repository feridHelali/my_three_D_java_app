package com.threedjava;

import com.threedjava.animation.Animation;
import com.threedjava.animation.Keyframe;
import com.threedjava.math.Vec3;
import com.threedjava.mesh.Mesh;
import com.threedjava.mesh.PrimitiveFactory;
import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;
import com.threedjava.scene.Transform;

/** S39.3e: extracted animation/MCP/atoms self-tests. */
final class SelfTestAnimation {
    private SelfTestAnimation() {}

    static void testAnimation() {
        SelfTest.check(com.threedjava.animation.Animation.DEFAULT_FRAME_COUNT == 1200, "animation default 1200 frames");
        com.threedjava.animation.Animation anim = new com.threedjava.animation.Animation();
        SelfTest.check(anim.frameCount == 1200, "animation frameCount 1200");
        // keyframe + sample
        com.threedjava.scene.Transform t0 = new com.threedjava.scene.Transform();
        com.threedjava.scene.Transform t1 = new com.threedjava.scene.Transform(new Vec3(10,0,0), Vec3.ZERO, Vec3.ONE);
        anim.insertKeyframe(0, t0); anim.insertKeyframe(100, t1);
        SelfTest.check(anim.keyframes().size() == 2, "2 keyframes");
        com.threedjava.scene.Transform mid = anim.sample(50);
        SelfTest.check(SelfTest.approx(mid.position.x, 5.0, 1e-9), "animation linear sample mid=5 (got " + mid.position.x + ")");
        SelfTest.check(SelfTest.approx(anim.sample(0).position.x, 0.0) && SelfTest.approx(anim.sample(100).position.x, 10.0), "animation clamp ends");
        SelfTest.check(SelfTest.approx(anim.sample(9999).position.x, 10.0), "animation clamp beyond last");

        // auto-key undo as one step (composite transform + keyframe)
        com.threedjava.scene.SceneObject ao = new com.threedjava.scene.SceneObject(0, "Cube", com.threedjava.mesh.PrimitiveFactory.cube(2.0));
        com.threedjava.animation.Animation a2 = new com.threedjava.animation.Animation();
        a2.setCurrentFrame(10);
        com.threedjava.scene.Transform beforeT = ao.transform.copy();
        com.threedjava.scene.Transform afterT = ao.transform.copy();
        afterT.position = new com.threedjava.math.Vec3(3, 0, 0);
        com.threedjava.edit.Command tc = new com.threedjava.edit.TransformCommand(ao, beforeT, afterT, "Move");
        com.threedjava.edit.Command kc = com.threedjava.edit.InsertKeyframeCommand.capture(a2, ao.name, a2.currentFrame, afterT);
        com.threedjava.edit.CommandStack cs = new com.threedjava.edit.CommandStack();
        cs.execute(new com.threedjava.edit.CompositeCommand("Move", java.util.List.of(tc, kc)));
        SelfTest.check(SelfTest.approx(ao.transform.position.x, 3.0, 1e-9), "autokey composite applies transform");
        SelfTest.check(a2.hasTrack("Cube") && a2.tracks().get("Cube").size() == 1, "autokey composite inserts keyframe");
        SelfTest.check(a2.tracks().get("Cube").get(0).frame == 10, "autokey keyframe frame");
        cs.undo();
        SelfTest.check(SelfTest.approx(ao.transform.position.x, 0.0, 1e-9), "autokey composite undo restores transform");
        SelfTest.check(!a2.hasTrack("Cube") || a2.tracks().get("Cube").isEmpty(), "autokey composite undo removes keyframe");
        cs.redo();
        SelfTest.check(SelfTest.approx(ao.transform.position.x, 3.0, 1e-9), "autokey composite redo reapplies transform");
        SelfTest.check(a2.hasTrack("Cube") && a2.tracks().get("Cube").size() == 1, "autokey composite redo restores keyframe");

        // marker commands undo/redo
        com.threedjava.animation.Animation aM = new com.threedjava.animation.Animation();
        com.threedjava.edit.CommandStack ms = new com.threedjava.edit.CommandStack();
        ms.execute(new com.threedjava.edit.AddMarkerCommand(aM, 10, "A"));
        SelfTest.check(aM.markers().size() == 1 && "A".equals(aM.markers().get(0).name), "add marker command");
        ms.execute(new com.threedjava.edit.AddMarkerCommand(aM, 10, "B")); // replace
        SelfTest.check(aM.markers().size() == 1 && "B".equals(aM.markers().get(0).name), "add marker replaces same frame");
        ms.undo();
        SelfTest.check(aM.markers().size() == 1 && "A".equals(aM.markers().get(0).name), "undo marker replace restores previous");
        ms.execute(new com.threedjava.edit.RemoveMarkerCommand(aM, 10));
        SelfTest.check(aM.markers().isEmpty(), "remove marker command");
        ms.undo();
        SelfTest.check(aM.markers().size() == 1 && "A".equals(aM.markers().get(0).name), "undo remove marker restores");
        ms.execute(new com.threedjava.edit.ClearMarkersCommand(aM));
        SelfTest.check(aM.markers().isEmpty(), "clear markers command");
        ms.undo();
        SelfTest.check(aM.markers().size() == 1, "undo clear markers restores");
        ms.execute(new com.threedjava.edit.RenameMarkerCommand(aM, 10, "Z"));
        SelfTest.check("Z".equals(aM.markers().get(0).name), "rename marker command");
        ms.undo();
        SelfTest.check("A".equals(aM.markers().get(0).name), "undo rename marker restores");

        // replacing existing keyframe restores old value on undo
        com.threedjava.animation.Animation a3 = new com.threedjava.animation.Animation();
        a3.insertKeyframe("Cube", 5, beforeT);
        com.threedjava.edit.Command kc2 = com.threedjava.edit.InsertKeyframeCommand.capture(a3, "Cube", 5, afterT);
        kc2.execute();
        SelfTest.check(SelfTest.approx(a3.tracks().get("Cube").get(0).transform.position.x, 3.0, 1e-9), "keyframe replace updates value");
        kc2.undo();
        SelfTest.check(SelfTest.approx(a3.tracks().get("Cube").get(0).transform.position.x, 0.0, 1e-9), "keyframe replace undo restores old value");

        // delete keyframe undo restores it
        com.threedjava.animation.Animation a4 = new com.threedjava.animation.Animation();
        com.threedjava.scene.Transform dt = new com.threedjava.scene.Transform(new com.threedjava.math.Vec3(7,0,0), com.threedjava.math.Vec3.ZERO, com.threedjava.math.Vec3.ONE);
        a4.insertKeyframe("Cube", 3, dt);
        com.threedjava.edit.Command del = new com.threedjava.edit.DeleteKeyframeCommand(a4, "Cube", 3);
        del.execute();
        SelfTest.check(!a4.hasTrack("Cube") || a4.tracks().get("Cube").isEmpty(), "delete keyframe removes key");
        del.undo();
        SelfTest.check(a4.hasTrack("Cube") && a4.tracks().get("Cube").size() == 1, "delete keyframe undo restores key");
        SelfTest.check(SelfTest.approx(a4.tracks().get("Cube").get(0).transform.position.x, 7.0, 1e-9), "delete keyframe undo restores value");
    }

    static void testMcpAnimationUndo() {
        try { testMcpAnimationUndoImpl(); } catch (Exception e) { SelfTest.failed++; System.out.println("  FAIL: mcp animation undo threw " + e); }
    }

    static void testMcpAnimationUndoImpl() throws Exception {
        com.threedjava.scene.Scene scene = new com.threedjava.scene.Scene();
        scene.addPrimitive(com.threedjava.mesh.PrimitiveType.CUBE, "Cube");
        com.threedjava.animation.Animation anim = new com.threedjava.animation.Animation();
        com.threedjava.edit.CommandStack stack = new com.threedjava.edit.CommandStack();
        com.threedjava.mcp.McpServer mcp = new com.threedjava.mcp.McpServer(scene, anim);
        mcp.setCommandStack(stack, r -> r.run()); // direct executor for test

        String add = mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":{\"name\":\"add_keyframe\",\"arguments\":{\"object\":\"Cube\",\"frame\":5}}}");
        SelfTest.check(add != null && add.contains("\"ok\""), "mcp add_keyframe returns ok");
        SelfTest.check(anim.hasTrack("Cube") && anim.tracks().get("Cube").size() == 1, "mcp add_keyframe inserted key");
        SelfTest.check(stack.canUndo(), "mcp add_keyframe is undoable");
        stack.undo();
        SelfTest.check(!anim.hasTrack("Cube") || anim.tracks().get("Cube").isEmpty(), "mcp add_keyframe undo removes key");

        stack.execute(com.threedjava.edit.InsertKeyframeCommand.capture(anim, "Cube", 7, scene.active().transform)); // setup
        int undoBefore = stack.undoSize();
        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\",\"params\":{\"name\":\"delete_keyframe\",\"arguments\":{\"object\":\"Cube\",\"frame\":7}}}");
        SelfTest.check(!anim.hasTrack("Cube") || anim.tracks().get("Cube").isEmpty(), "mcp delete_keyframe removes key");
        SelfTest.check(stack.undoSize() == undoBefore + 1, "mcp delete_keyframe pushed undo command");
        stack.undo();
        SelfTest.check(anim.hasTrack("Cube") && anim.tracks().get("Cube").size() == 1, "mcp delete_keyframe undo restores key");

        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"tools/call\",\"params\":{\"name\":\"add_marker\",\"arguments\":{\"frame\":10,\"name\":\"Hit\"}}}");
        SelfTest.check(anim.markers().size() == 1 && "Hit".equals(anim.markers().get(0).name), "mcp add_marker adds marker");
        stack.undo();
        SelfTest.check(anim.markers().isEmpty(), "mcp add_marker undo removes marker");

        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":4,\"method\":\"tools/call\",\"params\":{\"name\":\"add_marker\",\"arguments\":{\"frame\":10,\"name\":\"Hit\"}}}");
        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":5,\"method\":\"tools/call\",\"params\":{\"name\":\"remove_marker\",\"arguments\":{\"frame\":10}}}");
        SelfTest.check(anim.markers().isEmpty(), "mcp remove_marker removes marker");
        stack.undo();
        SelfTest.check(anim.markers().size() == 1, "mcp remove_marker undo restores marker");

        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":6,\"method\":\"tools/call\",\"params\":{\"name\":\"clear_markers\",\"arguments\":{}}}");
        SelfTest.check(anim.markers().isEmpty(), "mcp clear_markers clears");
        stack.undo();
        SelfTest.check(anim.markers().size() == 1, "mcp clear_markers undo restores");

        // transform_object undo + autokey
        scene.setAutoKey(true);
        anim.setCurrentFrame(12);
        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":7,\"method\":\"tools/call\",\"params\":{\"name\":\"transform_object\",\"arguments\":{\"object\":\"Cube\",\"px\":5,\"py\":0,\"pz\":0}}}");
        SelfTest.check(SelfTest.approx(scene.active().transform.position.x, 5.0, 1e-9), "mcp transform_object moves object");
        SelfTest.check(anim.hasTrack("Cube") && anim.tracks().get("Cube").stream().anyMatch(k -> k.frame == 12), "mcp transform_object autokeys");
        stack.undo();
        SelfTest.check(SelfTest.approx(scene.active().transform.position.x, 0.0, 1e-9), "mcp transform_object undo restores position");
        SelfTest.check(!anim.hasTrack("Cube") || anim.tracks().get("Cube").stream().noneMatch(k -> k.frame == 12), "mcp transform_object undo removes autokey");

        // duplicate/delete/rename undoable
        scene.setAutoKey(false);
        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":8,\"method\":\"tools/call\",\"params\":{\"name\":\"duplicate_object\",\"arguments\":{\"object\":\"Cube\"}}}");
        SelfTest.check(scene.objects().size() == 2, "mcp duplicate_object creates object");
        stack.undo();
        SelfTest.check(scene.objects().size() == 1, "mcp duplicate_object undo removes copy");

        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":9,\"method\":\"tools/call\",\"params\":{\"name\":\"rename_object\",\"arguments\":{\"object\":\"Cube\",\"name\":\"Box\"}}}");
        SelfTest.check("Box".equals(scene.active().name) || scene.objects().stream().anyMatch(o -> "Box".equals(o.name)), "mcp rename_object renames");
        stack.undo();
        SelfTest.check(scene.objects().stream().anyMatch(o -> "Cube".equals(o.name)), "mcp rename_object undo restores name");

        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":10,\"method\":\"tools/call\",\"params\":{\"name\":\"delete_object\",\"arguments\":{\"object\":\"Cube\"}}}");
        SelfTest.check(scene.objects().isEmpty(), "mcp delete_object removes");
        stack.undo();
        SelfTest.check(scene.objects().size() == 1 && "Cube".equals(scene.objects().get(0).name), "mcp delete_object undo restores");

        // new_scene / scene_load undoable via snapshot command
        java.nio.file.Path tmp = java.nio.file.Files.createTempFile("tdj-test-", ".tdj");
        com.threedjava.io.SceneIO.save(scene, anim, tmp);
        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":11,\"method\":\"tools/call\",\"params\":{\"name\":\"new_scene\",\"arguments\":{}}}");
        SelfTest.check(scene.objects().isEmpty(), "mcp new_scene clears scene");
        stack.undo();
        SelfTest.check(scene.objects().size() == 1, "mcp new_scene undo restores scene");

        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":12,\"method\":\"tools/call\",\"params\":{\"name\":\"scene_load\",\"arguments\":{\"path\":\"" + tmp.toString().replace("\\", "\\\\") + "\"}}}");
        SelfTest.check(scene.objects().size() == 1, "mcp scene_load loads scene");
        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":13,\"method\":\"tools/call\",\"params\":{\"name\":\"new_scene\",\"arguments\":{}}}");
        SelfTest.check(scene.objects().isEmpty(), "mcp new_scene after load clears");
        stack.undo();
        SelfTest.check(scene.objects().size() == 1, "mcp scene_load/new_scene undo restores");
        java.nio.file.Files.deleteIfExists(tmp);
    }

    static void testToolbarIcons() {
        java.awt.image.BufferedImage img = com.threedjava.app.ToolbarIcons.render("move");
        SelfTest.check(img.getWidth() == com.threedjava.app.ToolbarIcons.SIZE, "icon width");
        SelfTest.check(img.getHeight() == com.threedjava.app.ToolbarIcons.SIZE, "icon height");
        // non-blank: has background + dark foreground pixels
        boolean hasBg = false, hasFg = false;
        for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) {
            int rgb = img.getRGB(x, y) & 0xFFFFFF;
            if (rgb == 0xF0F0F0) hasBg = true;
            if (rgb == 0x202020) hasFg = true;
        }
        SelfTest.check(hasBg && hasFg, "icon rendered non-blank");
        SelfTest.check(com.threedjava.app.ToolbarIcons.forCommand("select") != null, "forCommand returns icon");
    }

    static void testTwoAtoms() {
        com.threedjava.scene.Scene scene = new com.threedjava.scene.Scene();
        java.util.List<com.threedjava.animation.Atom> atoms = com.threedjava.animation.Atom.twoAtoms(scene);
        SelfTest.check(atoms.size() == 2, "two atoms");
        SelfTest.check(com.threedjava.animation.Atom.ELECTRON_COUNT == 12, "12 electrons each");
        SelfTest.check(com.threedjava.animation.Atom.DEFAULT_FRAMES == 1200, "atom 1200 frames");
        for (com.threedjava.animation.Atom a : atoms) SelfTest.check(a.electrons.size() == 12, "atom has 12 electrons");
        // electrons navigate around nucleus
        com.threedjava.animation.Atom a = atoms.get(0);
        Vec3 c = a.center; double r = a.orbitRadius;
        Vec3 e0 = a.orbitPosition(0, 0, c, r); Vec3 e0mid = a.orbitPosition(0, 600, c, r);
        SelfTest.check(SelfTest.approx(e0.distance(c), r, 1e-6) || e0.distance(c) < r * 2, "electron orbit radius-ish");
        SelfTest.check(e0.distance(e0mid) > 0.01, "electron navigates (moves over frames)");
        // applyFrame moves electrons
        Vec3 before = a.electrons.get(0).transform.position; a.applyFrame(100); Vec3 after = a.electrons.get(0).transform.position;
        SelfTest.check(before.distance(after) > 0.001, "applyFrame moves electrons");
        SelfTest.check(a.buildAnimations().size() == 12, "12 animations");
    }


}
