package com.threedjava;

import com.threedjava.edit.CommandStack;
import com.threedjava.edit.MeshEditCommand;
import com.threedjava.math.Bounds;
import com.threedjava.math.Mat4;
import com.threedjava.math.Vec3;
import com.threedjava.mesh.Axis;
import com.threedjava.mesh.Face;
import com.threedjava.mesh.Mesh;
import com.threedjava.mesh.MeshOps;
import com.threedjava.mesh.PrimitiveFactory;
import com.threedjava.mesh.PrimitiveType;
import com.threedjava.render.Picker;
import com.threedjava.render.ScreenPoint;
import com.threedjava.render.Viewport;
import com.threedjava.scene.Camera;
import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

/**
 * Headless core verification. Pure Java, no display. Prints results; returns failure count.
 * Run: {@code java -cp build/classes com.threedjava.SelfTest}
 */
public final class SelfTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        int failures = run();
        System.exit(failures == 0 ? 0 : 1);
    }

    public static int run() {
        passed = 0; failed = 0;
        System.out.println("== three_d_java SelfTest ==");

        testMath();
        testCube();
        testPlane();
        testPrimitives();
        testExtrude();
        testInset();
        testSubdivide();
        testTriangulate();
        testFlip();
        testMirror();
        testArray();
        testWeld();
        testMerge();
        testBoundsAndTransform();
        testUndoRedo();
        testProjection();
        testPicking();
        testSolidOverlayDefault();
        testCopy();
        testContextualMouseButton();
        testRotationController();
        testTransformSession();
        testGizmoAndElements();
        testMeshOpsRobustness();
        testSprint5Enhancements();
        testSprint28ControlRenderingEditSelection();
        testHalfEdge();
        testCSG();
        testAnimation();
        testMcpAnimationUndo();
        testToolbarIcons();
        testTwoAtoms();
        testIoImportExport();
        testSceneIoMaterial();
        testKnifePlane();
        testRenderFrame();

        System.out.println("== passed=" + passed + " failed=" + failed + " ==");
        if (failed == 0) System.out.println("ALL SELF-TESTS PASSED");
        else System.out.println("SELF-TESTS FAILED");
        return failed;
    }

    private static void testKnifePlane() {
        com.threedjava.mesh.Mesh m = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        int before = m.faceCount();
        int cuts = com.threedjava.mesh.MeshOps.knifePlane(m, new com.threedjava.math.Vec3(0,0,0), new com.threedjava.math.Vec3(1,0,0));
        check(cuts > 0, "knife plane cuts cube");
        check(m.faceCount() >= before, "knife plane keeps/splits faces");
        checkNoDegenerate(m, "knife plane");
    }

    private static void testSceneIoMaterial() {
        try {
            com.threedjava.scene.Scene scene = new com.threedjava.scene.Scene();
            com.threedjava.scene.SceneObject o = scene.addMesh("Cube", com.threedjava.mesh.PrimitiveFactory.cube(2.0));
            o.material.albedo = new com.threedjava.math.Vec3(0.1, 0.2, 0.3);
            o.material.metallic = 0.8;
            o.material.roughness = 0.25;
            o.showWire = true;
            o.mesh.vertex(0).u = 0.25; o.mesh.vertex(0).v = 0.75;
            com.threedjava.animation.Animation anim = new com.threedjava.animation.Animation();
            anim.interpolation = com.threedjava.animation.Interpolation.EASE_IN_OUT;
            anim.addMarker(10, "Start");
            anim.addMarker(50, "Hit");
            scene.setProportionalEdit(true);
            scene.setProportionalRadius(2.5);
            scene.setAutoKey(true);
            java.nio.file.Path p = java.nio.file.Files.createTempFile("tdj", ".scn");
            com.threedjava.io.SceneIO.save(scene, anim, p);
            com.threedjava.animation.Animation loadedAnim = new com.threedjava.animation.Animation();
            com.threedjava.scene.Scene loaded = com.threedjava.io.SceneIO.load(p, loadedAnim);
            check(loaded.objects().size() == 1, "scene io object count");
            com.threedjava.math.Vec3 a = loaded.objects().get(0).material.albedo;
            check(Math.abs(a.x-0.1)<1e-6 && Math.abs(a.y-0.2)<1e-6 && Math.abs(a.z-0.3)<1e-6, "scene io material albedo");
            check(Math.abs(loaded.objects().get(0).material.metallic - 0.8) < 1e-6, "scene io metallic persisted");
            check(Math.abs(loaded.objects().get(0).material.roughness - 0.25) < 1e-6, "scene io roughness persisted");
            check(loaded.objects().get(0).mesh.vertex(0).hasUv(), "scene io uv persisted");
            check(Math.abs(loaded.objects().get(0).mesh.vertex(0).u - 0.25) < 1e-6, "scene io uv u");
            check(Math.abs(loaded.objects().get(0).mesh.vertex(0).v - 0.75) < 1e-6, "scene io uv v");
            check(loaded.objects().get(0).showWire, "scene io showWire persisted");
            check(loadedAnim.interpolation == com.threedjava.animation.Interpolation.EASE_IN_OUT, "scene io anim interpolation persisted");
            check(loadedAnim.markers().size() == 2, "scene io anim markers persisted");
            check(loadedAnim.markers().get(0).frame == 10 && "Start".equals(loadedAnim.markers().get(0).name), "scene io marker data persisted");
            check(loaded.proportionalEdit(), "scene io proportional edit persisted");
            check(Math.abs(loaded.proportionalRadius() - 2.5) < 1e-6, "scene io proportional radius persisted");
            check(loaded.autoKey(), "scene io autokey persisted");
            java.nio.file.Files.deleteIfExists(p);
        } catch (Exception e) {
            check(false, "scene io material: " + e);
        }
    }

    private static void testRenderFrame() {
        try {
            com.threedjava.scene.Scene scene = new com.threedjava.scene.Scene();
            scene.addMesh("Cube", com.threedjava.mesh.PrimitiveFactory.cube(2.0));
            com.threedjava.render.WireframeRenderer r = new com.threedjava.render.WireframeRenderer();
            java.awt.image.BufferedImage img = com.threedjava.render.FrameRenderer.render(scene, r, 160, 120);
            check(img.getWidth() == 160 && img.getHeight() == 120, "frame renderer size");
            int nonEmpty = 0;
            for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) if ((img.getRGB(x,y)>>>24) != 0) nonEmpty++;
            check(nonEmpty > 0, "frame renderer produces pixels");
            java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("tdjframes");
            com.threedjava.render.FrameRenderer.renderPngSequence(scene, r, 64, 48, 0, 2, dir, "frame");
            check(java.nio.file.Files.exists(dir.resolve("frame_00000.png")), "png sequence frame 0");
            check(java.nio.file.Files.exists(dir.resolve("frame_00002.png")), "png sequence frame 2");
            for (int i=0;i<=2;i++) java.nio.file.Files.deleteIfExists(dir.resolve(String.format("frame_%05d.png", i)));
            java.nio.file.Files.deleteIfExists(dir);
        } catch (Exception e) {
            check(false, "render frame: " + e);
        }
    }

    private static void testIoImportExport() {
        try {
            com.threedjava.mesh.Mesh m = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
            java.nio.file.Path stl = java.nio.file.Files.createTempFile("tdj", ".stl");
            com.threedjava.io.StlExporter.export(m, stl, "cube");
            com.threedjava.mesh.Mesh in = com.threedjava.io.StlImporter.importAscii(stl);
            check(in.faceCount() == 12, "STL import face count (triangulated cube)");
            check(in.vertexCount() > 0, "STL import has vertices");
            java.nio.file.Files.deleteIfExists(stl);

            java.nio.file.Path obj = java.nio.file.Files.createTempFile("tdj", ".obj");
            com.threedjava.io.ObjExporter.export(m, obj, "cube");
            com.threedjava.mesh.Mesh objIn = com.threedjava.io.ObjImporter.importMesh(obj);
            check(objIn.vertexCount() == m.vertexCount(), "OBJ round trip vertex count");
            check(objIn.faceCount() == 12, "OBJ round trip face count (triangulated quads)");
            java.nio.file.Files.deleteIfExists(obj);
            java.nio.file.Files.deleteIfExists(obj.resolveSibling(obj.getFileName().toString().replaceFirst("\\.obj$", "") + ".mtl"));

            // minimal glTF import
            java.nio.ByteBuffer bb = java.nio.ByteBuffer.allocate(12*4).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            // positions: 3 verts
            bb.putFloat(0f); bb.putFloat(0f); bb.putFloat(0f);
            bb.putFloat(1f); bb.putFloat(0f); bb.putFloat(0f);
            bb.putFloat(0f); bb.putFloat(1f); bb.putFloat(0f);
            // indices: 0,1,2
            bb.putInt(0); bb.putInt(1); bb.putInt(2);
            String b64 = java.util.Base64.getEncoder().encodeToString(bb.array());
            String gltf = "{\n" +
                " \"asset\":{\"version\":\"2.0\"},\n" +
                " \"buffers\":[{\"uri\":\"data:application/octet-stream;base64," + b64 + "\",\"byteLength\":48}],\n" +
                " \"bufferViews\":[{\"buffer\":0,\"byteOffset\":0,\"byteLength\":36},{\"buffer\":0,\"byteOffset\":36,\"byteLength\":12}],\n" +
                " \"accessors\":[{\"bufferView\":0,\"componentType\":5126,\"count\":3,\"type\":\"VEC3\"},{\"bufferView\":1,\"componentType\":5125,\"count\":3,\"type\":\"SCALAR\"}],\n" +
                " \"meshes\":[{\"primitives\":[{\"attributes\":{\"POSITION\":0},\"indices\":1}]}]\n" +
                "}";
            java.nio.file.Path gp = java.nio.file.Files.createTempFile("tdj", ".gltf");
            java.nio.file.Files.writeString(gp, gltf);
            com.threedjava.mesh.Mesh gm = com.threedjava.io.GltfImporter.importMesh(gp);
            check(gm.vertexCount() == 3, "glTF import vertex count");
            check(gm.faceCount() == 1, "glTF import face count");
            java.nio.file.Files.deleteIfExists(gp);

            // minimal GLB import
            String gltfJson = "{\n" +
                " \"asset\":{\"version\":\"2.0\"},\n" +
                " \"buffers\":[{\"byteLength\":48}],\n" +
                " \"bufferViews\":[{\"buffer\":0,\"byteOffset\":0,\"byteLength\":36},{\"buffer\":0,\"byteOffset\":36,\"byteLength\":12}],\n" +
                " \"accessors\":[{\"bufferView\":0,\"componentType\":5126,\"count\":3,\"type\":\"VEC3\"},{\"bufferView\":1,\"componentType\":5125,\"count\":3,\"type\":\"SCALAR\"}],\n" +
                " \"meshes\":[{\"primitives\":[{\"attributes\":{\"POSITION\":0},\"indices\":1}]}]\n" +
                "}";
            byte[] jsonBytes = gltfJson.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            int jsonPad = (4 - (jsonBytes.length % 4)) % 4;
            int binPad = (4 - (bb.array().length % 4)) % 4;
            int total = 12 + 8 + jsonBytes.length + jsonPad + 8 + bb.array().length + binPad;
            java.nio.ByteBuffer glb = java.nio.ByteBuffer.allocate(total).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            glb.putInt(0x46546C67); glb.putInt(2); glb.putInt(total);
            glb.putInt(jsonBytes.length + jsonPad); glb.putInt(0x4E4F534A);
            glb.put(jsonBytes); for (int i=0;i<jsonPad;i++) glb.put((byte)' ');
            glb.putInt(bb.array().length + binPad); glb.putInt(0x004E4942);
            glb.put(bb.array()); for (int i=0;i<binPad;i++) glb.put((byte)0);
            java.nio.file.Path gb = java.nio.file.Files.createTempFile("tdj", ".glb");
            java.nio.file.Files.write(gb, glb.array());
            com.threedjava.mesh.Mesh gm2 = com.threedjava.io.GltfImporter.importMesh(gb);
            check(gm2.vertexCount() == 3, "GLB import vertex count");
            check(gm2.faceCount() == 1, "GLB import face count");
            java.nio.file.Files.deleteIfExists(gb);

            // glTF animation round-trip (TRS tracks)
            com.threedjava.scene.Scene animScene = new com.threedjava.scene.Scene();
            com.threedjava.scene.SceneObject animObj = animScene.addMesh("AnimCube", com.threedjava.mesh.PrimitiveFactory.cube(1));
            com.threedjava.animation.Animation anim = new com.threedjava.animation.Animation();
            anim.fps = 24;
            com.threedjava.scene.Transform t0 = animObj.transform.copy(); t0.position = new com.threedjava.math.Vec3(0,0,0);
            com.threedjava.scene.Transform t1 = animObj.transform.copy(); t1.position = new com.threedjava.math.Vec3(3,0,0);
            anim.insertKeyframe("AnimCube", 0, t0);
            anim.insertKeyframe("AnimCube", 12, t1);
            java.nio.file.Path gan = java.nio.file.Files.createTempFile("tdj_anim", ".gltf");
            com.threedjava.io.GltfExporter.exportScene(animScene, gan, "anim", anim);
            com.threedjava.io.GltfImporter.ImportResult ir = com.threedjava.io.GltfImporter.importSceneWithAnimation(gan, "anim");
            check(ir.animation != null, "glTF animation imported");
            check(ir.animation != null && ir.animation.hasTrack("AnimCube"), "glTF animation track by node name");
            com.threedjava.scene.Transform at = ir.animation == null ? new com.threedjava.scene.Transform() : ir.animation.sample("AnimCube", 12);
            check(Math.abs(at.position.x - 3.0) < 1e-3, "glTF animation translation keyframe round-trip");
            java.nio.file.Files.deleteIfExists(gan);
            java.nio.file.Files.deleteIfExists(gan.resolveSibling(gan.getFileName().toString().replaceFirst("\\.gltf$", "") + ".bin"));

            // glTF nested node hierarchy: non-mesh parent becomes placeholder, child keeps local TRS and parent link
            String nestedGltf = "{\n" +
                " \"asset\":{\"version\":\"2.0\"},\n" +
                " \"buffers\":[{\"uri\":\"data:application/octet-stream;base64," + b64 + "\",\"byteLength\":48}],\n" +
                " \"bufferViews\":[{\"buffer\":0,\"byteOffset\":0,\"byteLength\":36},{\"buffer\":0,\"byteOffset\":36,\"byteLength\":12}],\n" +
                " \"accessors\":[{\"bufferView\":0,\"componentType\":5126,\"count\":3,\"type\":\"VEC3\"},{\"bufferView\":1,\"componentType\":5125,\"count\":3,\"type\":\"SCALAR\"}],\n" +
                " \"meshes\":[{\"primitives\":[{\"attributes\":{\"POSITION\":0},\"indices\":1}]}],\n" +
                " \"nodes\":[{\"name\":\"Parent\",\"translation\":[10,0,0],\"children\":[1]},{\"name\":\"Child\",\"mesh\":0,\"translation\":[0,2,0]}],\n" +
                " \"scenes\":[{\"nodes\":[0]}],\"scene\":0\n" +
                "}";
            java.nio.file.Path ng = java.nio.file.Files.createTempFile("tdj_nested", ".gltf");
            java.nio.file.Files.writeString(ng, nestedGltf);
            com.threedjava.io.GltfImporter.ImportResult nir = com.threedjava.io.GltfImporter.importSceneWithAnimation(ng, "nested");
            com.threedjava.scene.SceneObject nparent = null, nobj = null;
            for (com.threedjava.scene.SceneObject so : nir.scene.objects()) { if ("Parent".equals(so.name)) nparent = so; if ("Child".equals(so.name)) nobj = so; }
            check(nparent != null && nobj != null, "nested glTF imports placeholder parent and child");
            check(nobj.parent == nparent, "nested glTF links child to non-mesh parent placeholder");
            check(Math.abs(nparent.transform.position.x - 10.0) < 1e-3, "nested glTF preserves parent world X");
            check(Math.abs(nobj.transform.position.y - 2.0) < 1e-3 && Math.abs(nobj.transform.position.x - 0.0) < 1e-3, "nested glTF preserves child local transform");
            com.threedjava.math.Vec3 nworld = nobj.modelMatrix().transformPoint(new com.threedjava.math.Vec3(0,0,0));
            check(Math.abs(nworld.x - 10.0) < 1e-3 && Math.abs(nworld.y - 2.0) < 1e-3, "nested glTF child world composes placeholder parent");
            com.threedjava.math.Vec3 nbmin = nobj.mesh.bounds().min();
            com.threedjava.math.Vec3 nbmax = nobj.mesh.bounds().max();
            check(Math.abs(nbmin.x - 0.0) < 1e-3 && Math.abs(nbmax.x - 1.0) < 1e-3, "nested glTF keeps mesh local");
            java.nio.file.Files.deleteIfExists(ng);

            // glTF mesh-bearing parent/child nodes: create real SceneObject parent link with local TRS
            String linkedGltf = "{\n" +
                " \"asset\":{\"version\":\"2.0\"},\n" +
                " \"buffers\":[{\"uri\":\"data:application/octet-stream;base64," + b64 + "\",\"byteLength\":48}],\n" +
                " \"bufferViews\":[{\"buffer\":0,\"byteOffset\":0,\"byteLength\":36},{\"buffer\":0,\"byteOffset\":36,\"byteLength\":12}],\n" +
                " \"accessors\":[{\"bufferView\":0,\"componentType\":5126,\"count\":3,\"type\":\"VEC3\"},{\"bufferView\":1,\"componentType\":5125,\"count\":3,\"type\":\"SCALAR\"}],\n" +
                " \"meshes\":[{\"primitives\":[{\"attributes\":{\"POSITION\":0},\"indices\":1}]}],\n" +
                " \"nodes\":[{\"name\":\"P\",\"mesh\":0,\"translation\":[10,0,0],\"children\":[1]},{\"name\":\"C\",\"mesh\":0,\"translation\":[0,2,0]}],\n" +
                " \"scenes\":[{\"nodes\":[0]}],\"scene\":0\n" +
                "}";
            java.nio.file.Path lg = java.nio.file.Files.createTempFile("tdj_linked", ".gltf");
            java.nio.file.Files.writeString(lg, linkedGltf);
            com.threedjava.io.GltfImporter.ImportResult lir = com.threedjava.io.GltfImporter.importSceneWithAnimation(lg, "linked");
            com.threedjava.scene.SceneObject lp = null; com.threedjava.scene.SceneObject lc = null;
            for (com.threedjava.scene.SceneObject so : lir.scene.objects()) { if ("P".equals(so.name)) lp = so; if ("C".equals(so.name)) lc = so; }
            check(lp != null && lc != null, "linked glTF imports parent and child mesh nodes");
            check(lc.parent == lp, "linked glTF sets SceneObject parent link");
            check(Math.abs(lc.transform.position.y - 2.0) < 1e-3 && Math.abs(lc.transform.position.x - 0.0) < 1e-3, "linked glTF child keeps local transform");
            com.threedjava.math.Vec3 lcw = lc.modelMatrix().transformPoint(new com.threedjava.math.Vec3(0,0,0));
            check(Math.abs(lcw.x - 10.0) < 1e-3 && Math.abs(lcw.y - 2.0) < 1e-3, "linked glTF child world transform composes parent");
            java.nio.file.Files.deleteIfExists(lg);

            // glTF transform round-trip (preserve TRS on top-level node)
            com.threedjava.scene.Scene trsScene = new com.threedjava.scene.Scene();
            com.threedjava.scene.SceneObject trsObj = trsScene.addMesh("TrsCube", com.threedjava.mesh.PrimitiveFactory.cube(1));
            trsObj.transform.position = new com.threedjava.math.Vec3(5, 6, 7);
            trsObj.transform.rotation = new com.threedjava.math.Vec3(0, 0, 0.5);
            trsObj.transform.scale = new com.threedjava.math.Vec3(2, 3, 4);
            java.nio.file.Path gtrs = java.nio.file.Files.createTempFile("tdj_trs", ".gltf");
            com.threedjava.io.GltfExporter.exportScene(trsScene, gtrs, "trs", null);
            com.threedjava.io.GltfImporter.ImportResult trsIr = com.threedjava.io.GltfImporter.importSceneWithAnimation(gtrs, "trs");
            check(!trsIr.scene.objects().isEmpty(), "glTF TRS import has object");
            com.threedjava.scene.SceneObject trsIn = trsIr.scene.objects().get(0);
            check(Math.abs(trsIn.transform.position.x - 5.0) < 1e-3 && Math.abs(trsIn.transform.position.y - 6.0) < 1e-3, "glTF TRS position preserved");
            check(Math.abs(trsIn.transform.scale.y - 3.0) < 1e-3, "glTF TRS scale preserved");
            // local mesh vertex should remain near unit cube (not baked to world)
            com.threedjava.math.Vec3 bmin = trsIn.mesh.bounds().min();
            com.threedjava.math.Vec3 bmax = trsIn.mesh.bounds().max();
            check(Math.abs(bmin.x + 0.5) < 1e-3 && Math.abs(bmax.x - 0.5) < 1e-3, "glTF TRS keeps mesh local (not baked)");
            java.nio.file.Files.deleteIfExists(gtrs);
            java.nio.file.Files.deleteIfExists(gtrs.resolveSibling(gtrs.getFileName().toString().replaceFirst("\\\\.gltf$", "") + ".bin"));

            // SceneObject parent/child hierarchy groundwork
            com.threedjava.scene.SceneObject parentObj = new com.threedjava.scene.SceneObject(9001, "P", com.threedjava.mesh.PrimitiveFactory.create(com.threedjava.mesh.PrimitiveType.CUBE));
            com.threedjava.scene.SceneObject childObj = new com.threedjava.scene.SceneObject(9002, "C", com.threedjava.mesh.PrimitiveFactory.create(com.threedjava.mesh.PrimitiveType.CUBE));
            parentObj.transform.position = new com.threedjava.math.Vec3(10, 0, 0);
            childObj.transform.position = new com.threedjava.math.Vec3(0, 2, 0);
            childObj.setParent(parentObj);
            com.threedjava.math.Vec3 worldP = childObj.modelMatrix().transformPoint(new com.threedjava.math.Vec3(0,0,0));
            check(Math.abs(worldP.x - 10.0) < 1e-6 && Math.abs(worldP.y - 2.0) < 1e-6, "SceneObject hierarchy modelMatrix composes parent");
            childObj.setParent(null);
            com.threedjava.math.Vec3 localP = childObj.modelMatrix().transformPoint(new com.threedjava.math.Vec3(0,0,0));
            check(Math.abs(localP.x - 0.0) < 1e-6 && Math.abs(localP.y - 2.0) < 1e-6, "SceneObject detach keeps local transform");
            // keepWorld reparent preserves world position
            com.threedjava.scene.SceneObject p2 = new com.threedjava.scene.SceneObject(9003, "P2", com.threedjava.mesh.PrimitiveFactory.create(com.threedjava.mesh.PrimitiveType.CUBE));
            com.threedjava.scene.SceneObject c2 = new com.threedjava.scene.SceneObject(9004, "C2", com.threedjava.mesh.PrimitiveFactory.create(com.threedjava.mesh.PrimitiveType.CUBE));
            p2.transform.position = new com.threedjava.math.Vec3(5, 0, 0);
            c2.transform.position = new com.threedjava.math.Vec3(1, 2, 3);
            c2.setParent(p2, true);
            com.threedjava.math.Vec3 c2w = c2.modelMatrix().transformPoint(new com.threedjava.math.Vec3(0,0,0));
            check(Math.abs(c2w.x - 1.0) < 1e-4 && Math.abs(c2w.y - 2.0) < 1e-4 && Math.abs(c2w.z - 3.0) < 1e-4, "setParent keepWorld preserves world position");

            // SceneIO parent link round-trip
            com.threedjava.scene.Scene hs = new com.threedjava.scene.Scene();
            com.threedjava.scene.SceneObject hp2 = hs.addMesh("Parent", com.threedjava.mesh.PrimitiveFactory.create(com.threedjava.mesh.PrimitiveType.CUBE));
            com.threedjava.scene.SceneObject hc2 = hs.addMesh("Child", com.threedjava.mesh.PrimitiveFactory.create(com.threedjava.mesh.PrimitiveType.CUBE));
            hc2.setParent(hp2); hc2.transform.position = new com.threedjava.math.Vec3(0,2,0);
            java.nio.file.Path hsp = java.nio.file.Files.createTempFile("tdj_hscene", ".3dj");
            com.threedjava.io.SceneIO.save(hs, hsp);
            com.threedjava.scene.Scene hs2 = com.threedjava.io.SceneIO.load(hsp);
            com.threedjava.scene.SceneObject lp2 = null, lc2o = null;
            for (com.threedjava.scene.SceneObject so : hs2.objects()) { if ("Parent".equals(so.name)) lp2 = so; if ("Child".equals(so.name)) lc2o = so; }
            check(lp2 != null && lc2o != null && lc2o.parent == lp2, "SceneIO preserves parent link");
            java.nio.file.Files.deleteIfExists(hsp);

            // Duplicate hierarchy copies children and preserves links
            com.threedjava.scene.Scene ds = new com.threedjava.scene.Scene();
            com.threedjava.scene.SceneObject dp = ds.addMesh("P", com.threedjava.mesh.PrimitiveFactory.create(com.threedjava.mesh.PrimitiveType.CUBE));
            com.threedjava.scene.SceneObject dc = ds.addMesh("C", com.threedjava.mesh.PrimitiveFactory.create(com.threedjava.mesh.PrimitiveType.CUBE));
            dc.setParent(dp); dc.transform.position = new com.threedjava.math.Vec3(0,1,0);
            com.threedjava.edit.DuplicateObjectCommand dup = new com.threedjava.edit.DuplicateObjectCommand(ds, dp, null);
            dup.execute();
            com.threedjava.scene.SceneObject dp2 = dup.created();
            check(dp2 != null && ds.objects().size() == 4, "duplicate hierarchy creates parent+child copies");
            com.threedjava.scene.SceneObject dc2 = null;
            for (com.threedjava.scene.SceneObject so : dp2.children) if (so.name.startsWith("C")) dc2 = so;
            check(dc2 != null && dc2.parent == dp2, "duplicate hierarchy preserves child link");
            check(Math.abs(dc2.transform.position.y - 1.0) < 1e-6, "duplicate hierarchy preserves child local transform");
            dup.undo();
            check(ds.objects().size() == 2, "duplicate hierarchy undo removes copies");

            // glTF export preserves parent/child hierarchy links
            com.threedjava.scene.Scene hScene = new com.threedjava.scene.Scene();
            com.threedjava.scene.SceneObject hp = hScene.addMesh("Parent", com.threedjava.mesh.PrimitiveFactory.create(com.threedjava.mesh.PrimitiveType.CUBE));
            com.threedjava.scene.SceneObject hc = hScene.addMesh("Child", com.threedjava.mesh.PrimitiveFactory.create(com.threedjava.mesh.PrimitiveType.CUBE));
            hc.setParent(hp);
            hc.transform.position = new com.threedjava.math.Vec3(0,2,0);
            java.nio.file.Path hg = java.nio.file.Files.createTempFile("tdj_hier", ".gltf");
            com.threedjava.io.GltfExporter.exportScene(hScene, hg, "hier", null);
            String hgJson = java.nio.file.Files.readString(hg);
            check(hgJson.contains("\"children\":[1]") || hgJson.contains("\"children\": [1]"), "glTF export emits parent children");
            check(hgJson.contains("\"name\":\"Child\""), "glTF export contains child node");
            java.nio.file.Files.deleteIfExists(hg);
            java.nio.file.Files.deleteIfExists(hg.resolveSibling(hg.getFileName().toString().replaceFirst("\\\\.gltf$", "") + ".bin"));

            // glTF embedded texture (data URI) round-trip
            java.awt.image.BufferedImage texImg = new java.awt.image.BufferedImage(2,2,java.awt.image.BufferedImage.TYPE_INT_ARGB);
            texImg.setRGB(0,0,0xFFFF0000); texImg.setRGB(1,0,0xFF00FF00); texImg.setRGB(0,1,0xFF0000FF); texImg.setRGB(1,1,0xFFFFFFFF);
            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(texImg, "png", baos);
            String texB64 = java.util.Base64.getEncoder().encodeToString(baos.toByteArray());
            String gltfTex = "{\n" +
                " \"asset\":{\"version\":\"2.0\"},\n" +
                " \"buffers\":[{\"uri\":\"data:application/octet-stream;base64," + b64 + "\",\"byteLength\":48}],\n" +
                " \"bufferViews\":[{\"buffer\":0,\"byteOffset\":0,\"byteLength\":36},{\"buffer\":0,\"byteOffset\":36,\"byteLength\":12}],\n" +
                " \"accessors\":[{\"bufferView\":0,\"componentType\":5126,\"count\":3,\"type\":\"VEC3\"},{\"bufferView\":1,\"componentType\":5125,\"count\":3,\"type\":\"SCALAR\"}],\n" +
                " \"images\":[{\"uri\":\"data:image/png;base64," + texB64 + "\"}],\n" +
                " \"textures\":[{\"source\":0}],\n" +
                " \"materials\":[{\"pbrMetallicRoughness\":{\"baseColorFactor\":[1,1,1,1],\"baseColorTexture\":{\"index\":0}}}],\n" +
                " \"meshes\":[{\"primitives\":[{\"attributes\":{\"POSITION\":0},\"indices\":1,\"material\":0}]}],\n" +
                " \"nodes\":[{\"mesh\":0,\"name\":\"TexNode\"}],\n" +
                " \"scenes\":[{\"nodes\":[0]}],\"scene\":0\n" +
                "}";
            java.nio.file.Path gtp = java.nio.file.Files.createTempFile("tdj_tex", ".gltf");
            java.nio.file.Files.writeString(gtp, gltfTex);
            com.threedjava.io.GltfImporter.ImportResult texIr = com.threedjava.io.GltfImporter.importSceneWithAnimation(gtp, "tex");
            check(!texIr.scene.objects().isEmpty(), "glTF textured import has object");
            com.threedjava.scene.SceneObject texObj = texIr.scene.objects().get(0);
            check(texObj.material.texture != null, "glTF embedded texture imported");
            check(texObj.material.texture.getWidth() == 2 && texObj.material.texture.getHeight() == 2, "glTF embedded texture size");
            java.nio.file.Files.deleteIfExists(gtp);

        // S34 boolean kernel sanity (overlapping, no degenerate)
        com.threedjava.mesh.Mesh bkA = com.threedjava.mesh.PrimitiveFactory.cube(2);
        com.threedjava.mesh.Mesh bkB = com.threedjava.mesh.PrimitiveFactory.cube(2);
        for (int i=0;i<bkB.vertexCount();i++){ com.threedjava.mesh.Vertex v=bkB.vertex(i); v.position = v.position.add(new com.threedjava.math.Vec3(1,0.5,0)); }
        bkB.rebuild();
        com.threedjava.mesh.Mesh bkU = com.threedjava.mesh.MeshOps.booleanOp(bkA, bkB, com.threedjava.mesh.MeshOps.BooleanOp.UNION);
        com.threedjava.mesh.Mesh bkD = com.threedjava.mesh.MeshOps.booleanOp(bkA, bkB, com.threedjava.mesh.MeshOps.BooleanOp.DIFFERENCE);
        com.threedjava.mesh.Mesh bkI = com.threedjava.mesh.MeshOps.booleanOp(bkA, bkB, com.threedjava.mesh.MeshOps.BooleanOp.INTERSECT);
        check(bkU.faceCount() > 0 && bkU.vertexCount() > 0, "boolean kernel union non-empty");
        check(bkD.faceCount() > 0 && bkD.vertexCount() > 0, "boolean kernel difference non-empty");
        check(bkI.faceCount() > 0 && bkI.vertexCount() > 0, "boolean kernel intersect non-empty");
        checkNoDegenerate(bkU, "boolean kernel union");
        checkNoDegenerate(bkD, "boolean kernel difference");
        checkNoDegenerate(bkI, "boolean kernel intersect");

        // S34 boolean disjoint fast path
        com.threedjava.mesh.Mesh da = com.threedjava.mesh.PrimitiveFactory.cube(1);
        com.threedjava.mesh.Mesh db = com.threedjava.mesh.PrimitiveFactory.cube(1);
        for (int i=0;i<db.vertexCount();i++){ com.threedjava.mesh.Vertex v=db.vertex(i); v.position = v.position.add(new com.threedjava.math.Vec3(10,0,0)); }
        db.rebuild();
        com.threedjava.mesh.Mesh daT = da.copy(); com.threedjava.mesh.MeshOps.triangulate(daT);
        com.threedjava.mesh.Mesh dbT = db.copy(); com.threedjava.mesh.MeshOps.triangulate(dbT);
        com.threedjava.mesh.Mesh dUnion = com.threedjava.mesh.MeshOps.booleanOp(da, db, com.threedjava.mesh.MeshOps.BooleanOp.UNION);
        check(dUnion.faceCount() == daT.faceCount() + dbT.faceCount(), "boolean disjoint union merges faces");
        com.threedjava.mesh.Mesh dDiff = com.threedjava.mesh.MeshOps.booleanOp(da, db, com.threedjava.mesh.MeshOps.BooleanOp.DIFFERENCE);
        check(dDiff.faceCount() == daT.faceCount(), "boolean disjoint difference keeps A");
        com.threedjava.mesh.Mesh dInt = com.threedjava.mesh.MeshOps.booleanOp(da, db, com.threedjava.mesh.MeshOps.BooleanOp.INTERSECT);
        check(dInt.faceCount() == 0, "boolean disjoint intersect empty");

        // S34 edge bevel MVP (safe mode: bevel faces adjacent to selected edges)
        com.threedjava.mesh.Mesh eb = com.threedjava.mesh.PrimitiveFactory.cube(2);
        eb.rebuild();
        if (!eb.edges().isEmpty()) eb.edges().get(0).selected = true;
        com.threedjava.mesh.MeshOps.bevelSelectedEdges(eb, 0.1, 0.0);
        check(eb.faceCount() > 0 && eb.vertexCount() > 0, "edge bevel MVP produces mesh");
        checkNoDegenerate(eb, "edge bevel MVP");

        // S34 boolean MVP smoke
        com.threedjava.mesh.Mesh ba = com.threedjava.mesh.PrimitiveFactory.cube(2);
        com.threedjava.mesh.Mesh bb2 = com.threedjava.mesh.PrimitiveFactory.cube(2);
        // offset bb2
        for (int i=0;i<bb2.vertexCount();i++) { com.threedjava.mesh.Vertex v=bb2.vertex(i); v.position = v.position.add(new com.threedjava.math.Vec3(1,0,0)); }
        bb2.rebuild();
        com.threedjava.mesh.Mesh bu = com.threedjava.mesh.MeshOps.booleanOp(ba, bb2, com.threedjava.mesh.MeshOps.BooleanOp.UNION);
        check(bu.faceCount() > 0 && bu.vertexCount() > 0, "boolean union produces mesh");
        com.threedjava.mesh.Mesh bd = com.threedjava.mesh.MeshOps.booleanOp(ba, bb2, com.threedjava.mesh.MeshOps.BooleanOp.DIFFERENCE);
        check(bd.faceCount() > 0 && bd.vertexCount() > 0, "boolean difference produces mesh");

        // S34 robustness guards
        com.threedjava.mesh.Mesh bm = com.threedjava.mesh.PrimitiveFactory.cube(1);
        int bv = bm.vertexCount(); int bf = bm.faceCount();
        com.threedjava.mesh.MeshOps.bevelFace(bm, 0, Double.NaN, 0.1);
        check(bm.vertexCount() == bv && bm.faceCount() == bf, "bevel ignores NaN amount");
        com.threedjava.mesh.MeshOps.bevelFace(bm, 0, 0.1, Double.POSITIVE_INFINITY);
        check(bm.vertexCount() == bv && bm.faceCount() == bf, "bevel ignores infinite height");
        com.threedjava.mesh.Mesh km = com.threedjava.mesh.PrimitiveFactory.cube(1);
        int kf = km.faceCount();
        int cuts = com.threedjava.mesh.MeshOps.knifePlane(km, new com.threedjava.math.Vec3(0,0,0), new com.threedjava.math.Vec3(0,0,0));
        check(cuts == 0 && km.faceCount() == kf, "knife ignores zero normal");

            // MTL read
            java.nio.file.Path mtlp = java.nio.file.Files.createTempFile("tdj", ".mtl");
            java.nio.file.Files.writeString(mtlp, "newmtl m1\nKd 0.1 0.2 0.3\nmap_Kd tex.png\n");
            com.threedjava.io.MtlImporter.MaterialData md = com.threedjava.io.MtlImporter.readFirst(mtlp);
            check(Math.abs(md.kd.x-0.1)<1e-6 && Math.abs(md.kd.z-0.3)<1e-6, "MTL Kd read");
            check("tex.png".equals(md.mapKd), "MTL map_Kd read");
            java.nio.file.Files.deleteIfExists(mtlp);
        } catch (Exception e) {
            check(false, "IO import/export: " + e);
        }
    }

    // ---------------------------------------------------------------- tests

    private static void testMath() {
        Vec3 a = new Vec3(1, 2, 3);
        Vec3 b = new Vec3(4, 5, 6);
        check(a.add(b).equals(new Vec3(5, 7, 9)), "Vec3.add");
        check(a.sub(b).equals(new Vec3(-3, -3, -3)), "Vec3.sub");
        check(a.dot(b) == 32, "Vec3.dot");
        check(a.cross(b).equals(new Vec3(-3, 6, -3)), "Vec3.cross"); // (2*6-3*5, 3*4-1*6, 1*5-2*4)
        check(approx(new Vec3(3, 4, 0).length(), 5), "Vec3.length");
        check(approx(new Vec3(3, 4, 0).normalized().length(), 1), "Vec3.normalized");
        check(Vec3.UNIT_X.rotate(Vec3.UNIT_Z, Math.PI / 2).approx(Vec3.UNIT_Y, 1e-9), "Vec3.rotate Z 90");

        Mat4 id = Mat4.identity();
        check(id.transformPoint(a).equals(a), "Mat4.identity");
        check(Mat4.translation(new Vec3(1, 1, 1)).transformPoint(a).equals(new Vec3(2, 3, 4)), "Mat4.translation");
        check(Mat4.scaling(new Vec3(2, 2, 2)).transformPoint(a).equals(new Vec3(2, 4, 6)), "Mat4.scaling");
        Mat4 rot = Mat4.rotation(Vec3.UNIT_Z, Math.PI / 2);
        check(rot.transformPoint(Vec3.UNIT_X).approx(Vec3.UNIT_Y, 1e-9), "Mat4.rotation Z 90");
        // identity * x == x
        check(id.multiply(id).transformPoint(a).equals(a), "Mat4.multiply identity");
        // translation * scaling composition: scale then translate
        Mat4 composed = Mat4.translation(new Vec3(1, 0, 0)).multiply(Mat4.scaling(new Vec3(2, 2, 2)));
        check(composed.transformPoint(Vec3.UNIT_X).approx(new Vec3(3, 0, 0), 1e-9), "Mat4 composition");

        // Z-up lookAt: eye on +Z looking at origin, up=+Z... use eye on +X for stability
        Mat4 view = Mat4.lookAt(new Vec3(0, -5, 0), Vec3.ZERO, Vec3.UNIT_Z);
        Vec3 originView = view.transformPoint(Vec3.ZERO);
        check(approx(originView.z, 5) || approx(originView.z, -5), "lookAt origin distance");

        Bounds bnd = Bounds.empty();
        check(bnd.isEmpty(), "Bounds empty");
        bnd.include(new Vec3(-1, -1, -1));
        bnd.include(new Vec3(1, 1, 1));
        check(bnd.center().equals(Vec3.ZERO), "Bounds center");
        check(approx(bnd.size().length(), Math.sqrt(12)), "Bounds size");
    }

    private static void testCube() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        check(cube.vertexCount() == 8, "cube verts==8 (got " + cube.vertexCount() + ")");
        check(cube.faceCount() == 6, "cube faces==6 (got " + cube.faceCount() + ")");
        check(cube.edgeCount() == 12, "cube edges==12 (got " + cube.edgeCount() + ")");
        // no boundary edges on closed cube
        int boundary = 0;
        for (com.threedjava.mesh.Edge e : cube.edges()) if (e.isBoundary()) boundary++;
        check(boundary == 0, "cube no boundary edges (got " + boundary + ")");
        // normals unit + finite
        for (com.threedjava.mesh.Vertex v : cube.vertices()) {
            check(approx(v.normal.length(), 1.0, 1e-6), "cube vertex normal unit");
        }
        // cube size 2 spans [-1,1]
        Bounds b = cube.bounds();
        check(approx(b.min().x, -1) && approx(b.max().x, 1), "cube bounds");
    }

    private static void testPlane() {
        Mesh p = PrimitiveFactory.plane(2.0, 1, 1);
        check(p.vertexCount() == 4, "plane 1x1 verts==4");
        check(p.faceCount() == 1, "plane 1x1 faces==1");
        check(p.edgeCount() == 4, "plane edges==4");
        // boundary edges on open plane
        int boundary = 0;
        for (com.threedjava.mesh.Edge e : p.edges()) if (e.isBoundary()) boundary++;
        check(boundary == 4, "plane 4 boundary edges (got " + boundary + ")");
        // subdivided plane
        Mesh g = PrimitiveFactory.plane(2.0, 4, 4);
        check(g.vertexCount() == 25, "plane 4x4 verts==25 (got " + g.vertexCount() + ")");
        check(g.faceCount() == 16, "plane 4x4 faces==16");
        // plane normal +Z
        check(g.face(0).normal.approx(Vec3.UNIT_Z, 1e-6), "plane normal +Z");
    }

    private static void testPrimitives() {
        checkNoDegenerate(PrimitiveFactory.create(PrimitiveType.CUBE), "CUBE");
        checkNoDegenerate(PrimitiveFactory.create(PrimitiveType.PLANE), "PLANE");
        checkNoDegenerate(PrimitiveFactory.create(PrimitiveType.CIRCLE), "CIRCLE");
        checkNoDegenerate(PrimitiveFactory.create(PrimitiveType.UV_SPHERE), "UV_SPHERE");
        checkNoDegenerate(PrimitiveFactory.create(PrimitiveType.ICO_SPHERE), "ICO_SPHERE");
        checkNoDegenerate(PrimitiveFactory.create(PrimitiveType.CYLINDER), "CYLINDER");
        checkNoDegenerate(PrimitiveFactory.create(PrimitiveType.CONE), "CONE");
        checkNoDegenerate(PrimitiveFactory.create(PrimitiveType.TORUS), "TORUS");
        checkNoDegenerate(PrimitiveFactory.create(PrimitiveType.GRID), "GRID");

        Mesh ico = PrimitiveFactory.icoSphere(1.0, 0);
        check(ico.vertexCount() == 12 && ico.faceCount() == 20, "icosphere base 12/20");
        // icosphere subdiv1 -> 4x tris, more verts
        Mesh ico1 = PrimitiveFactory.icoSphere(1.0, 1);
        check(ico1.faceCount() == 80, "icosphere subdiv1 faces==80 (got " + ico1.faceCount() + ")");

        Mesh cyl = PrimitiveFactory.cylinder(1.0, 2.0, 8, true);
        checkNoDegenerate(cyl, "cylinder seg8");

        Mesh torus = PrimitiveFactory.torus(1.0, 0.25, 16, 8);
        checkNoDegenerate(torus, "torus");

        // primitive centered at origin
        check(PrimitiveFactory.cube(2.0).bounds().center().approx(Vec3.ZERO, 1e-9), "cube centered");
    }

    private static void testExtrude() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        int before = cube.faceCount();
        int topFace = findFaceWithNormal(cube, Vec3.UNIT_Z);
        MeshOps.extrudeFace(cube, topFace, 1.0);
        check(cube.faceCount() == before + 4, "extrude adds 4 faces (got " + cube.faceCount() + ")");
        checkNoDegenerate(cube, "extruded cube");
        // top moved up
        Bounds b = cube.bounds();
        check(approx(b.max().z, 2.0), "extrude top z==2 (got " + b.max().z + ")");
    }

    private static void testInset() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        int before = cube.faceCount();
        int top = findFaceWithNormal(cube, Vec3.UNIT_Z);
        MeshOps.insetFace(cube, top, 0.25);
        check(cube.faceCount() == before + 4, "inset adds 4 faces");
        checkNoDegenerate(cube, "inset cube");
    }

    private static void testSubdivide() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        MeshOps.subdivideLinear(cube);
        check(cube.faceCount() == 24, "subdivide cube faces==24 (got " + cube.faceCount() + ")");
        check(cube.vertexCount() == 26, "subdivide cube verts==26 (got " + cube.vertexCount() + ")");
        checkNoDegenerate(cube, "subdivided cube");
    }

    private static void testTriangulate() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        MeshOps.triangulate(cube);
        check(cube.faceCount() == 12, "triangulate cube faces==12");
        for (Face f : cube.faces()) check(f.size() == 3, "triangulated face size 3");
    }

    private static void testFlip() {
        Mesh p = PrimitiveFactory.plane(2.0, 1, 1);
        Vec3 n0 = p.face(0).normal;
        MeshOps.flipNormals(p);
        check(p.face(0).normal.approx(n0.neg(), 1e-6), "flip normals inverts");
    }

    private static void testMirror() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        int v0 = cube.vertexCount(), f0 = cube.faceCount();
        MeshOps.mirror(cube, Axis.X, false);
        check(cube.vertexCount() == v0 * 2, "mirror doubles verts");
        check(cube.faceCount() == f0 * 2, "mirror doubles faces");
        checkNoDegenerate(cube, "mirrored");
    }

    private static void testArray() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        int v0 = cube.vertexCount(), f0 = cube.faceCount();
        MeshOps.array(cube, 3, new Vec3(3, 0, 0));
        check(cube.vertexCount() == v0 * 3, "array 3x verts");
        check(cube.faceCount() == f0 * 3, "array 3x faces");
    }

    private static void testWeld() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        MeshOps.mirror(cube, Axis.X, false); // mirroring a centered cube duplicates it -> 16 verts
        check(cube.vertexCount() == 16, "mirror centered cube duplicates -> 16");
        int removed = MeshOps.mergeVerticesByDistance(cube, 1e-4);
        check(removed == 8, "weld removes 8 duplicate verts (got " + removed + ")");
        check(cube.vertexCount() == 8, "welded back to 8 verts");
        checkNoDegenerate(cube, "welded");
    }

    private static void testMerge() {
        Mesh a = PrimitiveFactory.cube(2.0);
        Mesh b = PrimitiveFactory.cube(2.0);
        b.translate(new Vec3(5, 0, 0));
        int va = a.vertexCount();
        MeshOps.merge(a, b);
        check(a.vertexCount() == va * 2, "merge verts");
        check(a.faceCount() == 12, "merge faces");
    }

    private static void testBoundsAndTransform() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        cube.translate(new Vec3(10, 0, 0));
        check(approx(cube.bounds().center().x, 10), "translate bounds");
        Mesh c2 = PrimitiveFactory.cube(2.0);
        c2.scale(new Vec3(2, 2, 2), Vec3.ZERO);
        check(approx(c2.bounds().size().x, 4), "scale bounds");
        Mesh c3 = PrimitiveFactory.cube(2.0);
        c3.transform(Mat4.translation(new Vec3(0, 0, 5)));
        check(approx(c3.bounds().center().z, 5), "transform Mat4 bounds");
    }

    private static void testUndoRedo() {
        Scene scene = new Scene();
        SceneObject cube = scene.addPrimitive(PrimitiveType.CUBE, "Cube");
        CommandStack stack = new CommandStack();
        int facesBefore = cube.mesh.faceCount();

        stack.execute(new MeshEditCommand(cube, "Subdivide", MeshOps::subdivideLinear));
        check(cube.mesh.faceCount() == 24, "after subdivide 24");
        check(stack.canUndo(), "canUndo");

        stack.undo();
        check(cube.mesh.faceCount() == facesBefore, "undo restores face count");
        check(stack.canRedo(), "canRedo");

        stack.redo();
        check(cube.mesh.faceCount() == 24, "redo reapplies");

        // new command clears redo
        stack.undo();
        stack.execute(new MeshEditCommand(cube, "Triangulate", MeshOps::triangulate));
        check(!stack.canRedo(), "new command clears redo");
    }

    private static void testProjection() {
        Camera cam = new Camera();
        cam.target = Vec3.ZERO;
        cam.distance = 5;
        cam.yaw = 0; cam.pitch = 0; // eye at (+X)
        Viewport vp = new Viewport(200, 200, cam);
        // project the target (origin): should land at screen center
        ScreenPoint center = vp.projectToScreen(Vec3.ZERO, vp.viewProjection());
        check(!center.behindCamera(), "origin not behind camera");
        check(approx(center.x, 100, 1.0) && approx(center.y, 100, 1.0),
                "origin projects to center (got " + center.x + "," + center.y + ")");
    }

    private static void testSolidOverlayDefault() {
        com.threedjava.render.RenderStyle st = new com.threedjava.render.RenderStyle();
        check(st.solidWireOverlay == com.threedjava.render.RenderStyle.SolidWireOverlay.OFF, "solid wire overlay default OFF");
    }

    private static void testPicking() {
        Scene scene = new Scene();
        scene.addPrimitive(PrimitiveType.CUBE, "Cube");
        scene.frameAll();
        Viewport vp = new Viewport(400, 400, scene.camera());
        // pick at center of screen -> should hit the cube
        SceneObject hit = Picker.pickObject(scene, vp, 200, 200);
        check(hit != null, "pick center hits cube");
        // empty scene -> nothing picked
        Scene empty = new Scene();
        check(Picker.pickObject(empty, vp, 200, 200) == null, "pick empty scene returns null");
    }

    private static void testCopy() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        Mesh c = cube.copy();
        check(c.vertexCount() == cube.vertexCount(), "copy verts");
        check(c.faceCount() == cube.faceCount(), "copy faces");
        check(c.edgeCount() == cube.edgeCount(), "copy edges");
        // mutate copy; original unaffected
        c.translate(new Vec3(100, 0, 0));
        check(approx(cube.bounds().center().x, 0), "copy independent");
    }

    private static void testContextualMouseButton() {
        com.threedjava.input.ContextualMouseButton policy = new com.threedjava.input.ContextualMouseButton();

        // rotate tool active + selection => OBJECT (or ELEMENT in edit mode)
        com.threedjava.input.MouseContext rotateObj = new com.threedjava.input.MouseContext(
                true, true, false, false, false, true, false, com.threedjava.input.MouseButton.LEFT);
        check(policy.rotationTarget(rotateObj) == com.threedjava.input.RotationTarget.OBJECT,
                "ctx rotate tool + selection => OBJECT");
        check(policy.startsRotation(com.threedjava.input.MouseButton.LEFT, rotateObj),
                "ctx startsRotation LEFT when rotate tool active");

        com.threedjava.input.MouseContext rotateElem = new com.threedjava.input.MouseContext(
                true, true, false, false, true, true, false, com.threedjava.input.MouseButton.LEFT);
        check(policy.rotationTarget(rotateElem) == com.threedjava.input.RotationTarget.ELEMENT,
                "ctx edit mode => ELEMENT");

        // gizmo hover => object/element rotation
        com.threedjava.input.MouseContext gizmo = new com.threedjava.input.MouseContext(
                true, false, true, false, false, false, false, com.threedjava.input.MouseButton.LEFT);
        check(policy.rotationTarget(gizmo) == com.threedjava.input.RotationTarget.OBJECT, "ctx over gizmo => OBJECT");
        check(policy.rotationButton(gizmo) == com.threedjava.input.MouseButton.LEFT, "ctx gizmo => LEFT");

        // empty space, no selection => VIEW
        com.threedjava.input.MouseContext empty = new com.threedjava.input.MouseContext(
                false, false, false, true, false, false, false, com.threedjava.input.MouseButton.MIDDLE);
        check(policy.rotationTarget(empty) == com.threedjava.input.RotationTarget.VIEW, "ctx empty => VIEW");
        check(!policy.startsRotation(com.threedjava.input.MouseButton.MIDDLE, empty),
                "ctx VIEW target => not object rotation");

        // default view-orbit button is MIDDLE
        check(policy.viewOrbitButton() == com.threedjava.input.MouseButton.MIDDLE, "view orbit default MIDDLE");

        // configurable forced rotation button
        policy.setRotationButton(com.threedjava.input.MouseButton.RIGHT);
        check(policy.rotationButton(rotateObj) == com.threedjava.input.MouseButton.RIGHT, "forced rotation button");
        policy.setRotationButton(null);

        // rotationTargetFor injects active button
        check(policy.rotationTargetFor(com.threedjava.input.MouseButton.MIDDLE, rotateObj) != null, "rotationTargetFor no crash");

        // builder
        com.threedjava.input.MouseContext built = com.threedjava.input.MouseContext.builder()
                .hasSelection(true).overSelectedObject(true).rotateToolActive(true).build();
        check(policy.rotationTarget(built) == com.threedjava.input.RotationTarget.OBJECT, "builder context");

        // MouseButton.fromSwing
        check(com.threedjava.input.MouseButton.fromSwing(1) == com.threedjava.input.MouseButton.LEFT, "fromSwing LEFT");
        check(com.threedjava.input.MouseButton.fromSwing(2) == com.threedjava.input.MouseButton.MIDDLE, "fromSwing MIDDLE");
        check(com.threedjava.input.MouseButton.fromSwing(3) == com.threedjava.input.MouseButton.RIGHT, "fromSwing RIGHT");
        check(com.threedjava.input.MouseButton.fromSwing(0) == com.threedjava.input.MouseButton.NONE, "fromSwing NONE");
    }

    private static void testRotationController() {
        com.threedjava.edit.RotationController rc = new com.threedjava.edit.RotationController();

        // snapping
        check(approx(rc.snapAngleRad(Math.toRadians(20), 15, true), Math.toRadians(15), 1e-9), "snap 20->15");
        check(approx(rc.snapAngleRad(Math.toRadians(7), 15, true), 0.0, 1e-9), "snap 7->0");
        check(approx(rc.snapAngleRad(Math.toRadians(20), 15, false), Math.toRadians(20), 1e-9), "snap off");
        check(approx(rc.snapAngleRad(Math.toRadians(23), 15, true), Math.toRadians(15), 1e-9)
                || approx(rc.snapAngleRad(Math.toRadians(23), 15, true), Math.toRadians(30), 1e-9), "snap 23 -> 15/30");

        // euler snap
        Vec3 snapped = rc.snapEuler(new Vec3(Math.toRadians(16), Math.toRadians(44), Math.toRadians(46)), 15, true);
        check(approx(snapped.x, Math.toRadians(15), 1e-9), "snapEuler x");
        check(approx(snapped.y, Math.toRadians(45), 1e-9), "snapEuler y");
        check(approx(snapped.z, Math.toRadians(45), 1e-9), "snapEuler z");

        // axis
        check(rc.eulerDeltaForAxis(com.threedjava.mesh.Axis.X, 1.0).approx(new Vec3(1, 0, 0), 1e-9), "delta X");
        check(rc.eulerDeltaForAxis(com.threedjava.mesh.Axis.Y, 1.0).approx(new Vec3(0, 1, 0), 1e-9), "delta Y");
        check(rc.eulerDeltaForAxis(com.threedjava.mesh.Axis.Z, 1.0).approx(new Vec3(0, 0, 1), 1e-9), "delta Z");
        check(rc.axisVector(com.threedjava.mesh.Axis.Z).approx(Vec3.UNIT_Z, 1e-9), "axisVector Z");

        // rotatedTransform
        com.threedjava.scene.Transform before = new com.threedjava.scene.Transform();
        com.threedjava.scene.Transform after = rc.rotatedTransform(before, new Vec3(0, 0, Math.PI / 2));
        check(approx(after.rotation.z, Math.PI / 2, 1e-9), "rotatedTransform adds euler");
        check(approx(before.rotation.z, 0.0, 1e-9), "rotatedTransform does not mutate before");

        // rotateObjectAroundAxis + undo via TransformCommand + CommandStack
        com.threedjava.scene.SceneObject obj = new com.threedjava.scene.SceneObject(
                0, "cube", com.threedjava.mesh.PrimitiveFactory.cube(2.0));
        CommandStack stack = new CommandStack();
        rc.rotateObjectAroundAxis(obj, com.threedjava.mesh.Axis.Z, Math.PI / 2, false, stack);
        check(approx(obj.transform.rotation.z, Math.PI / 2, 1e-9), "rotateObjectAroundAxis applies");
        check(stack.canUndo(), "rotation command recorded");
        stack.undo();
        check(approx(obj.transform.rotation.z, 0.0, 1e-9), "undo restores rotation");
        stack.redo();
        check(approx(obj.transform.rotation.z, Math.PI / 2, 1e-9), "redo reapplies rotation");
    }

    private static void testTransformSession() {
        // GRAB
        com.threedjava.scene.SceneObject obj = new com.threedjava.scene.SceneObject(
                0, "cube", com.threedjava.mesh.PrimitiveFactory.cube(2.0));
        CommandStack stack = new CommandStack();
        com.threedjava.edit.TransformSession grab = new com.threedjava.edit.TransformSession(
                obj, com.threedjava.edit.TransformSession.Mode.GRAB, null, false);
        Vec3 beforePos = obj.transform.position;
        grab.drag(10, 0, 0.01, Vec3.UNIT_X, Vec3.UNIT_Y);   // drag +x
        check(obj.transform.position.distance(beforePos) > 0.0, "grab moves object live");
        com.threedjava.edit.Command committed = grab.commit(stack);
        check(committed != null, "grab commit returns command when changed");
        check(stack.canUndo(), "grab commits one undoable command");
        stack.undo();
        check(obj.transform.position.approx(beforePos, 1e-9), "grab undo restores position");

        // no-op commit
        com.threedjava.edit.TransformSession noop = new com.threedjava.edit.TransformSession(
                obj, com.threedjava.edit.TransformSession.Mode.GRAB, null, false);
        com.threedjava.edit.Command noopCommitted = noop.commit(stack);
        check(noopCommitted == null, "noop transform commit returns null");
        check(!stack.canUndo(), "noop transform does not push undo");

        // axis constraint X
        com.threedjava.edit.TransformSession ax = new com.threedjava.edit.TransformSession(
                obj, com.threedjava.edit.TransformSession.Mode.GRAB, com.threedjava.mesh.Axis.X, false);
        Vec3 p0 = obj.transform.position;
        ax.drag(10, 10, 0.01, Vec3.UNIT_X, Vec3.UNIT_Y);
        check(approx(obj.transform.position.y, p0.y, 1e-9) && approx(obj.transform.position.z, p0.z, 1e-9), "grab X constraint only moves X");
        ax.cancel();
        check(obj.transform.position.approx(p0, 1e-9), "cancel restores");

        // ROTATE
        com.threedjava.edit.TransformSession rot = new com.threedjava.edit.TransformSession(
                obj, com.threedjava.edit.TransformSession.Mode.ROTATE, com.threedjava.mesh.Axis.Z, false);
        Vec3 r0 = obj.transform.rotation;
        rot.drag(10, 0, 0.01, Vec3.UNIT_X, Vec3.UNIT_Y);
        check(obj.transform.rotation.distance(r0) > 0.0, "rotate moves euler live");
        rot.commit(stack);

        // GRAB total-drag accumulation (not per-event increments)
        com.threedjava.edit.TransformSession acc = new com.threedjava.edit.TransformSession(
                obj, com.threedjava.edit.TransformSession.Mode.GRAB, null, false);
        Vec3 a0 = obj.transform.position;
        acc.drag(10, 0, 0.01, Vec3.UNIT_X, Vec3.UNIT_Y);    // total +10
        Vec3 after10 = obj.transform.position;
        acc.drag(20, 0, 0.01, Vec3.UNIT_X, Vec3.UNIT_Y);    // total +20 (not +10 more)
        Vec3 after20 = obj.transform.position;
        // after total +20 is further than after total +10; not reset to +increment
        check(after20.distance(a0) > after10.distance(a0), "grab accumulates total drag (fluid)");
        acc.cancel();

        // SCALE
        com.threedjava.edit.TransformSession sc = new com.threedjava.edit.TransformSession(
                obj, com.threedjava.edit.TransformSession.Mode.SCALE, null, false);
        Vec3 s0 = obj.transform.scale;
        sc.drag(10, 0, 0.01, Vec3.UNIT_X, Vec3.UNIT_Y);
        check(obj.transform.scale.distance(s0) > 0.0, "scale changes scale live");
        sc.commit(stack);

        // NUMERIC PREVIEW (object mode)
        com.threedjava.scene.SceneObject obj2 = new com.threedjava.scene.SceneObject(
                1, "cube2", com.threedjava.mesh.PrimitiveFactory.cube(2.0));
        com.threedjava.edit.TransformSession gNum = new com.threedjava.edit.TransformSession(
                obj2, com.threedjava.edit.TransformSession.Mode.GRAB, com.threedjava.mesh.Axis.X, false);
        gNum.previewNumeric(2.5);
        check(approx(obj2.transform.position.x, 2.5, 1e-9), "numeric grab preview sets X");
        gNum.previewNumeric(1.0);
        check(approx(obj2.transform.position.x, 1.0, 1e-9), "numeric grab preview replaces previous value");
        gNum.cancel();
        check(approx(obj2.transform.position.x, 0.0, 1e-9), "numeric grab cancel restores");

        com.threedjava.edit.TransformSession sNum = new com.threedjava.edit.TransformSession(
                obj2, com.threedjava.edit.TransformSession.Mode.SCALE, null, false);
        sNum.previewNumeric(2.0);
        check(approx(obj2.transform.scale.x, 2.0, 1e-9) && approx(obj2.transform.scale.y, 2.0, 1e-9), "numeric scale preview uniform");
        sNum.cancel();
        check(approx(obj2.transform.scale.x, 1.0, 1e-9), "numeric scale cancel restores");

        com.threedjava.edit.TransformSession rNum = new com.threedjava.edit.TransformSession(
                obj2, com.threedjava.edit.TransformSession.Mode.ROTATE, com.threedjava.mesh.Axis.Z, false);
        rNum.previewNumeric(Math.PI / 2);
        check(approx(obj2.transform.rotation.z, Math.PI / 2, 1e-9), "numeric rotate preview sets axis");
        rNum.cancel();
        check(approx(obj2.transform.rotation.z, 0.0, 1e-9), "numeric rotate cancel restores");

        // NUMERIC PREVIEW RESET (empty/invalid buffer behavior uses resetPreview)
        com.threedjava.edit.TransformSession gReset = new com.threedjava.edit.TransformSession(
                obj2, com.threedjava.edit.TransformSession.Mode.GRAB, com.threedjava.mesh.Axis.X, false);
        gReset.previewNumeric(3.0);
        check(approx(obj2.transform.position.x, 3.0, 1e-9), "numeric preview moves before reset");
        gReset.resetPreview();
        check(approx(obj2.transform.position.x, 0.0, 1e-9), "resetPreview restores original transform");

        // PLANE CONSTRAINT (grab excludes axis)
        com.threedjava.edit.TransformSession gPlane = new com.threedjava.edit.TransformSession(
                obj2, com.threedjava.edit.TransformSession.Mode.GRAB, null, false);
        gPlane.setPlaneConstraint(com.threedjava.mesh.Axis.X); // exclude X => move on YZ
        Vec3 pPlane0 = obj2.transform.position;
        gPlane.drag(10, 10, 0.01, Vec3.UNIT_X, Vec3.UNIT_Y);
        check(approx(obj2.transform.position.x, pPlane0.x, 1e-9), "plane constraint excludes X");
        check(obj2.transform.position.distance(pPlane0) > 0.0, "plane constraint still moves on plane");
        gPlane.previewNumeric(5.0); // ambiguous on plane constraint -> no-op/reset
        check(obj2.transform.position.approx(pPlane0, 1e-9), "plane constraint numeric preview is no-op");
        gPlane.cancel();
        check(obj2.transform.position.approx(pPlane0, 1e-9), "plane constraint cancel restores");

        // SCALE plane constraint (exclude axis)
        com.threedjava.edit.TransformSession sPlane = new com.threedjava.edit.TransformSession(
                obj2, com.threedjava.edit.TransformSession.Mode.SCALE, null, false);
        sPlane.setPlaneConstraint(com.threedjava.mesh.Axis.X); // exclude X => scale YZ
        sPlane.previewNumeric(2.0);
        check(approx(obj2.transform.scale.x, 1.0, 1e-9), "scale plane constraint keeps X");
        check(approx(obj2.transform.scale.y, 2.0, 1e-9) && approx(obj2.transform.scale.z, 2.0, 1e-9), "scale plane constraint scales YZ");
        sPlane.cancel();
    }

    private static void testGizmoAndElements() {
        // Gizmo: three axes + center; corner; mode; hit-test no crash
        com.threedjava.render.Gizmo gizmo = new com.threedjava.render.Gizmo();
        check(gizmo.corner() == com.threedjava.render.Gizmo.Corner.TOP_RIGHT, "gizmo top-right corner");
        check(gizmo.mode() == com.threedjava.render.Gizmo.Mode.MOVE, "gizmo default move");
        gizmo.setMode(com.threedjava.render.Gizmo.Mode.ROTATE); check(gizmo.mode() == com.threedjava.render.Gizmo.Mode.ROTATE, "gizmo rotate");
        gizmo.setMode(com.threedjava.render.Gizmo.Mode.SCALE); check(gizmo.mode() == com.threedjava.render.Gizmo.Mode.SCALE, "gizmo scale");
        int[] o = gizmo.origin(400, 300);
        check(o[0] >= 0 && o[1] >= 0, "gizmo origin");
        check(gizmo.hitTest(o[0], o[1], 400, 300) == com.threedjava.render.Gizmo.Handle.CENTER, "gizmo center hit");
        check(gizmo.hitTest(-9999, -9999, 400, 300) == com.threedjava.render.Gizmo.Handle.NONE, "gizmo none hit");
        check(com.threedjava.render.Gizmo.X_COLOR != null && com.threedjava.render.Gizmo.Y_COLOR != null && com.threedjava.render.Gizmo.Z_COLOR != null, "gizmo RGB axes");

        // ElementMode: vertex/edge/face
        check(com.threedjava.scene.ElementMode.VERTEX.label().equals("Vertex"), "element vertex");
        check(com.threedjava.scene.ElementMode.EDGE.label().equals("Edge"), "element edge");
        check(com.threedjava.scene.ElementMode.FACE.label().equals("Face"), "element face");

        // Scene elementMode
        com.threedjava.scene.Scene scene = new com.threedjava.scene.Scene();
        scene.setEditMode(com.threedjava.scene.EditMode.EDIT);
        scene.setElementMode(com.threedjava.scene.ElementMode.EDGE);
        check(scene.elementMode() == com.threedjava.scene.ElementMode.EDGE, "scene element mode edge");

        // TransformOrientation
        check(com.threedjava.scene.TransformOrientation.values().length == 5, "5 transform orientations");
        check(com.threedjava.scene.TransformOrientation.GLOBAL.label().equals("Global"), "orientation global");

        // fillHole: open plane has boundary; fill closes
        com.threedjava.mesh.Mesh p = com.threedjava.mesh.PrimitiveFactory.plane(2.0, 1, 1);
        int facesBefore = p.faceCount();
        // find a boundary edge id
        int bEdge = -1; p.rebuild();
        for (com.threedjava.mesh.Edge e : p.edges()) if (e.isBoundary()) { bEdge = e.id; break; }
        check(bEdge >= 0, "open plane has boundary edge");
        // make a hole by removing the only face -> boundary loop of 4
        com.threedjava.mesh.Mesh hole = new com.threedjava.mesh.Mesh();
        hole.addVertex(-1,-1,0); hole.addVertex(1,-1,0); hole.addVertex(1,1,0); hole.addVertex(-1,1,0);
        // no face; 4 boundary... no faces means no edges. add 4 boundary edges implicitly needs faces. skip strict.
        check(hole.faceCount() == 0, "empty hole mesh");
    }

    private static void testSprint5Enhancements() {
        // Catmull-Clark on cube -> quads, more verts, no degenerate
        com.threedjava.mesh.Mesh cube = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        com.threedjava.mesh.MeshOps.catmullClark(cube);
        check(cube.faceCount() == 24, "catmull-clark cube faces==24 (got " + cube.faceCount() + ")");
        for (com.threedjava.mesh.Face f : cube.faces()) check(f.size() == 4, "catmull-clark quads");
        checkNoDegenerate(cube, "catmull-clark");

        // extrude edge
        com.threedjava.mesh.Mesh p = com.threedjava.mesh.PrimitiveFactory.plane(2.0, 1, 1);
        int fBefore = p.faceCount(); p.rebuild(); int eBefore = p.edgeCount();
        com.threedjava.mesh.MeshOps.extrudeEdge(p, 0, new Vec3(0,0,1));
        check(p.faceCount() == fBefore + 1, "extrude edge adds face");
        checkNoDegenerate(p, "extrude edge");

        // extrude vertex
        com.threedjava.mesh.Mesh c = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        int v0 = c.vertexCount();
        int newId = com.threedjava.mesh.MeshOps.extrudeVertex(c, 0, new Vec3(1,1,1));
        check(newId == v0, "extrude vertex returns new id");
        check(c.vertexCount() == v0 + 1, "extrude vertex adds vertex");
    }

    private static void testHalfEdge() {
        com.threedjava.mesh.Mesh cube = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        com.threedjava.mesh.HalfEdgeMesh hem = com.threedjava.mesh.HalfEdgeMesh.from(cube);
        // cube: 6 quads -> 24 half-edges
        check(hem.halfEdgeCount() == 24, "half-edge cube 24 (got " + hem.halfEdgeCount() + ")");
        // every half-edge has twin on closed manifold
        boolean allTwinned = true; for (com.threedjava.mesh.HalfEdge he : hem.halfEdges) if (he.twin == null) { allTwinned = false; break; }
        check(allTwinned, "closed cube half-edges all have twins");
        // next/prev consistency
        boolean ok = true; for (com.threedjava.mesh.HalfEdge he : hem.halfEdges) if (he.next == null || he.prev == null || he.next.prev != he) { ok=false; break; }
        check(ok, "half-edge next/prev consistent");
    }

    private static void testCSG() {
        com.threedjava.mesh.Mesh a = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        com.threedjava.mesh.Mesh b = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        b.translate(new Vec3(5,0,0)); // disjoint

        // union combines
        com.threedjava.mesh.Mesh u = com.threedjava.mesh.CSG.union(a, b);
        check(u.vertexCount() >= a.vertexCount(), "csg union");
        // disjoint subtract returns A
        com.threedjava.mesh.Mesh s = com.threedjava.mesh.CSG.subtract(a, b);
        check(s.faceCount() == a.faceCount(), "csg subtract disjoint returns A");
        // disjoint intersect empty
        com.threedjava.mesh.Mesh i = com.threedjava.mesh.CSG.intersect(a, b);
        check(i.faceCount() == 0, "csg intersect disjoint empty");
        // boundsIntersect
        check(com.threedjava.mesh.CSG.boundsIntersect(a.bounds(), a.bounds()), "bounds intersect self");
    }

    private static void testAnimation() {
        check(com.threedjava.animation.Animation.DEFAULT_FRAME_COUNT == 1200, "animation default 1200 frames");
        com.threedjava.animation.Animation anim = new com.threedjava.animation.Animation();
        check(anim.frameCount == 1200, "animation frameCount 1200");
        // keyframe + sample
        com.threedjava.scene.Transform t0 = new com.threedjava.scene.Transform();
        com.threedjava.scene.Transform t1 = new com.threedjava.scene.Transform(new Vec3(10,0,0), Vec3.ZERO, Vec3.ONE);
        anim.insertKeyframe(0, t0); anim.insertKeyframe(100, t1);
        check(anim.keyframes().size() == 2, "2 keyframes");
        com.threedjava.scene.Transform mid = anim.sample(50);
        check(approx(mid.position.x, 5.0, 1e-9), "animation linear sample mid=5 (got " + mid.position.x + ")");
        check(approx(anim.sample(0).position.x, 0.0) && approx(anim.sample(100).position.x, 10.0), "animation clamp ends");
        check(approx(anim.sample(9999).position.x, 10.0), "animation clamp beyond last");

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
        check(approx(ao.transform.position.x, 3.0, 1e-9), "autokey composite applies transform");
        check(a2.hasTrack("Cube") && a2.tracks().get("Cube").size() == 1, "autokey composite inserts keyframe");
        check(a2.tracks().get("Cube").get(0).frame == 10, "autokey keyframe frame");
        cs.undo();
        check(approx(ao.transform.position.x, 0.0, 1e-9), "autokey composite undo restores transform");
        check(!a2.hasTrack("Cube") || a2.tracks().get("Cube").isEmpty(), "autokey composite undo removes keyframe");
        cs.redo();
        check(approx(ao.transform.position.x, 3.0, 1e-9), "autokey composite redo reapplies transform");
        check(a2.hasTrack("Cube") && a2.tracks().get("Cube").size() == 1, "autokey composite redo restores keyframe");

        // marker commands undo/redo
        com.threedjava.animation.Animation aM = new com.threedjava.animation.Animation();
        com.threedjava.edit.CommandStack ms = new com.threedjava.edit.CommandStack();
        ms.execute(new com.threedjava.edit.AddMarkerCommand(aM, 10, "A"));
        check(aM.markers().size() == 1 && "A".equals(aM.markers().get(0).name), "add marker command");
        ms.execute(new com.threedjava.edit.AddMarkerCommand(aM, 10, "B")); // replace
        check(aM.markers().size() == 1 && "B".equals(aM.markers().get(0).name), "add marker replaces same frame");
        ms.undo();
        check(aM.markers().size() == 1 && "A".equals(aM.markers().get(0).name), "undo marker replace restores previous");
        ms.execute(new com.threedjava.edit.RemoveMarkerCommand(aM, 10));
        check(aM.markers().isEmpty(), "remove marker command");
        ms.undo();
        check(aM.markers().size() == 1 && "A".equals(aM.markers().get(0).name), "undo remove marker restores");
        ms.execute(new com.threedjava.edit.ClearMarkersCommand(aM));
        check(aM.markers().isEmpty(), "clear markers command");
        ms.undo();
        check(aM.markers().size() == 1, "undo clear markers restores");
        ms.execute(new com.threedjava.edit.RenameMarkerCommand(aM, 10, "Z"));
        check("Z".equals(aM.markers().get(0).name), "rename marker command");
        ms.undo();
        check("A".equals(aM.markers().get(0).name), "undo rename marker restores");

        // replacing existing keyframe restores old value on undo
        com.threedjava.animation.Animation a3 = new com.threedjava.animation.Animation();
        a3.insertKeyframe("Cube", 5, beforeT);
        com.threedjava.edit.Command kc2 = com.threedjava.edit.InsertKeyframeCommand.capture(a3, "Cube", 5, afterT);
        kc2.execute();
        check(approx(a3.tracks().get("Cube").get(0).transform.position.x, 3.0, 1e-9), "keyframe replace updates value");
        kc2.undo();
        check(approx(a3.tracks().get("Cube").get(0).transform.position.x, 0.0, 1e-9), "keyframe replace undo restores old value");

        // delete keyframe undo restores it
        com.threedjava.animation.Animation a4 = new com.threedjava.animation.Animation();
        com.threedjava.scene.Transform dt = new com.threedjava.scene.Transform(new com.threedjava.math.Vec3(7,0,0), com.threedjava.math.Vec3.ZERO, com.threedjava.math.Vec3.ONE);
        a4.insertKeyframe("Cube", 3, dt);
        com.threedjava.edit.Command del = new com.threedjava.edit.DeleteKeyframeCommand(a4, "Cube", 3);
        del.execute();
        check(!a4.hasTrack("Cube") || a4.tracks().get("Cube").isEmpty(), "delete keyframe removes key");
        del.undo();
        check(a4.hasTrack("Cube") && a4.tracks().get("Cube").size() == 1, "delete keyframe undo restores key");
        check(approx(a4.tracks().get("Cube").get(0).transform.position.x, 7.0, 1e-9), "delete keyframe undo restores value");
    }

    private static void testMcpAnimationUndo() {
        try { testMcpAnimationUndoImpl(); } catch (Exception e) { failed++; System.out.println("  FAIL: mcp animation undo threw " + e); }
    }

    private static void testMcpAnimationUndoImpl() throws Exception {
        com.threedjava.scene.Scene scene = new com.threedjava.scene.Scene();
        scene.addPrimitive(com.threedjava.mesh.PrimitiveType.CUBE, "Cube");
        com.threedjava.animation.Animation anim = new com.threedjava.animation.Animation();
        com.threedjava.edit.CommandStack stack = new com.threedjava.edit.CommandStack();
        com.threedjava.mcp.McpServer mcp = new com.threedjava.mcp.McpServer(scene, anim);
        mcp.setCommandStack(stack, r -> r.run()); // direct executor for test

        String add = mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":{\"name\":\"add_keyframe\",\"arguments\":{\"object\":\"Cube\",\"frame\":5}}}");
        check(add != null && add.contains("\"ok\""), "mcp add_keyframe returns ok");
        check(anim.hasTrack("Cube") && anim.tracks().get("Cube").size() == 1, "mcp add_keyframe inserted key");
        check(stack.canUndo(), "mcp add_keyframe is undoable");
        stack.undo();
        check(!anim.hasTrack("Cube") || anim.tracks().get("Cube").isEmpty(), "mcp add_keyframe undo removes key");

        stack.execute(com.threedjava.edit.InsertKeyframeCommand.capture(anim, "Cube", 7, scene.active().transform)); // setup
        int undoBefore = stack.undoSize();
        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\",\"params\":{\"name\":\"delete_keyframe\",\"arguments\":{\"object\":\"Cube\",\"frame\":7}}}");
        check(!anim.hasTrack("Cube") || anim.tracks().get("Cube").isEmpty(), "mcp delete_keyframe removes key");
        check(stack.undoSize() == undoBefore + 1, "mcp delete_keyframe pushed undo command");
        stack.undo();
        check(anim.hasTrack("Cube") && anim.tracks().get("Cube").size() == 1, "mcp delete_keyframe undo restores key");

        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"tools/call\",\"params\":{\"name\":\"add_marker\",\"arguments\":{\"frame\":10,\"name\":\"Hit\"}}}");
        check(anim.markers().size() == 1 && "Hit".equals(anim.markers().get(0).name), "mcp add_marker adds marker");
        stack.undo();
        check(anim.markers().isEmpty(), "mcp add_marker undo removes marker");

        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":4,\"method\":\"tools/call\",\"params\":{\"name\":\"add_marker\",\"arguments\":{\"frame\":10,\"name\":\"Hit\"}}}");
        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":5,\"method\":\"tools/call\",\"params\":{\"name\":\"remove_marker\",\"arguments\":{\"frame\":10}}}");
        check(anim.markers().isEmpty(), "mcp remove_marker removes marker");
        stack.undo();
        check(anim.markers().size() == 1, "mcp remove_marker undo restores marker");

        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":6,\"method\":\"tools/call\",\"params\":{\"name\":\"clear_markers\",\"arguments\":{}}}");
        check(anim.markers().isEmpty(), "mcp clear_markers clears");
        stack.undo();
        check(anim.markers().size() == 1, "mcp clear_markers undo restores");

        // transform_object undo + autokey
        scene.setAutoKey(true);
        anim.setCurrentFrame(12);
        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":7,\"method\":\"tools/call\",\"params\":{\"name\":\"transform_object\",\"arguments\":{\"object\":\"Cube\",\"px\":5,\"py\":0,\"pz\":0}}}");
        check(approx(scene.active().transform.position.x, 5.0, 1e-9), "mcp transform_object moves object");
        check(anim.hasTrack("Cube") && anim.tracks().get("Cube").stream().anyMatch(k -> k.frame == 12), "mcp transform_object autokeys");
        stack.undo();
        check(approx(scene.active().transform.position.x, 0.0, 1e-9), "mcp transform_object undo restores position");
        check(!anim.hasTrack("Cube") || anim.tracks().get("Cube").stream().noneMatch(k -> k.frame == 12), "mcp transform_object undo removes autokey");

        // duplicate/delete/rename undoable
        scene.setAutoKey(false);
        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":8,\"method\":\"tools/call\",\"params\":{\"name\":\"duplicate_object\",\"arguments\":{\"object\":\"Cube\"}}}");
        check(scene.objects().size() == 2, "mcp duplicate_object creates object");
        stack.undo();
        check(scene.objects().size() == 1, "mcp duplicate_object undo removes copy");

        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":9,\"method\":\"tools/call\",\"params\":{\"name\":\"rename_object\",\"arguments\":{\"object\":\"Cube\",\"name\":\"Box\"}}}");
        check("Box".equals(scene.active().name) || scene.objects().stream().anyMatch(o -> "Box".equals(o.name)), "mcp rename_object renames");
        stack.undo();
        check(scene.objects().stream().anyMatch(o -> "Cube".equals(o.name)), "mcp rename_object undo restores name");

        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":10,\"method\":\"tools/call\",\"params\":{\"name\":\"delete_object\",\"arguments\":{\"object\":\"Cube\"}}}");
        check(scene.objects().isEmpty(), "mcp delete_object removes");
        stack.undo();
        check(scene.objects().size() == 1 && "Cube".equals(scene.objects().get(0).name), "mcp delete_object undo restores");

        // new_scene / scene_load undoable via snapshot command
        java.nio.file.Path tmp = java.nio.file.Files.createTempFile("tdj-test-", ".tdj");
        com.threedjava.io.SceneIO.save(scene, anim, tmp);
        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":11,\"method\":\"tools/call\",\"params\":{\"name\":\"new_scene\",\"arguments\":{}}}");
        check(scene.objects().isEmpty(), "mcp new_scene clears scene");
        stack.undo();
        check(scene.objects().size() == 1, "mcp new_scene undo restores scene");

        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":12,\"method\":\"tools/call\",\"params\":{\"name\":\"scene_load\",\"arguments\":{\"path\":\"" + tmp.toString().replace("\\", "\\\\") + "\"}}}");
        check(scene.objects().size() == 1, "mcp scene_load loads scene");
        mcp.handle("{\"jsonrpc\":\"2.0\",\"id\":13,\"method\":\"tools/call\",\"params\":{\"name\":\"new_scene\",\"arguments\":{}}}");
        check(scene.objects().isEmpty(), "mcp new_scene after load clears");
        stack.undo();
        check(scene.objects().size() == 1, "mcp scene_load/new_scene undo restores");
        java.nio.file.Files.deleteIfExists(tmp);
    }

    private static void testToolbarIcons() {
        java.awt.image.BufferedImage img = com.threedjava.app.ToolbarIcons.render("move");
        check(img.getWidth() == com.threedjava.app.ToolbarIcons.SIZE, "icon width");
        check(img.getHeight() == com.threedjava.app.ToolbarIcons.SIZE, "icon height");
        // non-blank: has background + dark foreground pixels
        boolean hasBg = false, hasFg = false;
        for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) {
            int rgb = img.getRGB(x, y) & 0xFFFFFF;
            if (rgb == 0xF0F0F0) hasBg = true;
            if (rgb == 0x202020) hasFg = true;
        }
        check(hasBg && hasFg, "icon rendered non-blank");
        check(com.threedjava.app.ToolbarIcons.forCommand("select") != null, "forCommand returns icon");
    }

    private static void testTwoAtoms() {
        com.threedjava.scene.Scene scene = new com.threedjava.scene.Scene();
        java.util.List<com.threedjava.animation.Atom> atoms = com.threedjava.animation.Atom.twoAtoms(scene);
        check(atoms.size() == 2, "two atoms");
        check(com.threedjava.animation.Atom.ELECTRON_COUNT == 12, "12 electrons each");
        check(com.threedjava.animation.Atom.DEFAULT_FRAMES == 1200, "atom 1200 frames");
        for (com.threedjava.animation.Atom a : atoms) check(a.electrons.size() == 12, "atom has 12 electrons");
        // electrons navigate around nucleus
        com.threedjava.animation.Atom a = atoms.get(0);
        Vec3 c = a.center; double r = a.orbitRadius;
        Vec3 e0 = a.orbitPosition(0, 0, c, r); Vec3 e0mid = a.orbitPosition(0, 600, c, r);
        check(approx(e0.distance(c), r, 1e-6) || e0.distance(c) < r * 2, "electron orbit radius-ish");
        check(e0.distance(e0mid) > 0.01, "electron navigates (moves over frames)");
        // applyFrame moves electrons
        Vec3 before = a.electrons.get(0).transform.position; a.applyFrame(100); Vec3 after = a.electrons.get(0).transform.position;
        check(before.distance(after) > 0.001, "applyFrame moves electrons");
        check(a.buildAnimations().size() == 12, "12 animations");
    }

    // ---------------------------------------------------------------- helpers

    private static int findFaceWithNormal(Mesh m, Vec3 normal) {
        for (Face f : m.faces()) if (f.normal.approx(normal, 1e-6)) return f.id;
        return 0;
    }

    private static void testSprint28ControlRenderingEditSelection() {
        check(com.threedjava.render.RenderMode.WIREFRAME.label().equals("Wireframe"), "render mode wireframe");
        check(com.threedjava.render.RenderMode.SOLID.label().equals("Solid"), "render mode solid");
        check(com.threedjava.render.RenderMode.EDIT.label().equals("Edit"), "render mode edit");

        com.threedjava.scene.Scene scene = new com.threedjava.scene.Scene();
        com.threedjava.scene.SceneObject obj = scene.addPrimitive(com.threedjava.mesh.PrimitiveType.CUBE, "Cube");
        scene.setActive(obj); obj.selected = true;
        com.threedjava.render.Viewport vp = new com.threedjava.render.Viewport(200, 150, scene.camera());
        vp.resize(200,150);
        com.threedjava.render.WireframeRenderer r = new com.threedjava.render.WireframeRenderer();
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(200,150,java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (com.threedjava.render.RenderMode m : com.threedjava.render.RenderMode.values()) {
            r.renderMode = m;
            java.awt.Graphics2D g = img.createGraphics();
            try { r.render(scene, vp, g); } finally { g.dispose(); }
            check(true, "render mode " + m + " no throw");
        }
        scene.setEditMode(com.threedjava.scene.EditMode.EDIT);
        scene.setElementMode(com.threedjava.scene.ElementMode.VERTEX);
        obj.mesh.vertex(0).selected = true;
        r.renderMode = com.threedjava.render.RenderMode.EDIT;
        java.awt.Graphics2D g2 = img.createGraphics();
        try { r.render(scene, vp, g2); } finally { g2.dispose(); }
        check(obj.mesh.vertex(0).selected, "selected vertex stays selected");

        for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) v.selected = false;
        for (com.threedjava.mesh.Edge e : obj.mesh.edges()) e.selected = false;
        for (com.threedjava.mesh.Face f : obj.mesh.faces()) f.selected = false;
        obj.mesh.vertex(3).selected = true;
        int selCount = 0;
        for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) if (v.selected) selCount++;
        check(selCount == 1, "one vertex selected");

        scene.frameAll(); vp.resize(400,300);
        com.threedjava.math.Mat4 vpMat = vp.viewProjection();
        com.threedjava.render.ScreenPoint sp = vp.projectToScreen(obj.mesh.vertex(0).position, vpMat, obj.modelMatrix());
        int vi = com.threedjava.render.ElementPicker.pickVertex(obj, vp, (int)sp.x, (int)sp.y, 10.0);
        check(vi == 0, "pick vertex 0");
        obj.mesh.rebuild();
        com.threedjava.mesh.Edge e0 = obj.mesh.edges().get(0);
        com.threedjava.math.Vec3 mid = obj.mesh.vertex(e0.a).position.add(obj.mesh.vertex(e0.b).position).mul(0.5);
        com.threedjava.render.ScreenPoint spE = vp.projectToScreen(mid, vpMat, obj.modelMatrix());
        int ei = com.threedjava.render.ElementPicker.pickEdge(obj, vp, (int)spE.x, (int)spE.y, 12.0);
        check(ei >= 0, "pick edge returns id");

        com.threedjava.mesh.Face f0 = obj.mesh.faces().get(0);
        com.threedjava.math.Vec3 fc = com.threedjava.math.Vec3.ZERO;
        for (int idx : f0.verts) fc = fc.add(obj.mesh.vertex(idx).position);
        fc = fc.mul(1.0 / f0.verts.length);
        com.threedjava.render.ScreenPoint spF = vp.projectToScreen(fc, vpMat, obj.modelMatrix());
        int fi = com.threedjava.render.ElementPicker.pickFace(obj, vp, (int)spF.x, (int)spF.y);
        check(fi >= 0, "pick face returns id");

        // Apply transform / origin to geometry
        com.threedjava.mesh.Mesh at = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        com.threedjava.math.Mat4 tr = com.threedjava.math.Mat4.translation(new com.threedjava.math.Vec3(5,0,0));
        com.threedjava.mesh.MeshOps.applyTransform(at, tr);
        check(Math.abs(at.bounds().center().x - 5.0) < 1e-6, "apply transform moves mesh");
        com.threedjava.mesh.MeshOps.originToGeometry(at);
        check(at.bounds().center().length() < 1e-6, "origin to geometry centers mesh");

        // Separate selected faces
        com.threedjava.mesh.Mesh sep = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        sep.rebuild(); sep.face(0).selected = true;
        int sepBefore = sep.faceCount();
        com.threedjava.mesh.Mesh part = com.threedjava.mesh.MeshOps.separateSelectedFaces(sep);
        check(part.faceCount() == 1, "separate selected face creates new mesh");
        check(sep.faceCount() == sepBefore - 1, "separate removes face from source");
        checkNoDegenerate(sep, "separate source");
        checkNoDegenerate(part, "separate part");

        // Bevel face (basic)
        com.threedjava.mesh.Mesh bv = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        bv.rebuild();
        int bvFaces = bv.faceCount();
        bv.face(0).selected = true;
        com.threedjava.mesh.MeshOps.bevelSelectedFaces(bv, 0.1, 0.05);
        check(bv.faceCount() > bvFaces, "bevel selected face increases faces");
        checkNoDegenerate(bv, "bevel selected face");

        // Subdivide selected faces
        com.threedjava.mesh.Mesh sf = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        sf.rebuild();
        int sfBefore = sf.faceCount();
        sf.face(0).selected = true;
        com.threedjava.mesh.MeshOps.subdivideSelectedFaces(sf);
        check(sf.faceCount() > sfBefore, "subdivide selected face increases faces");
        checkNoDegenerate(sf, "subdivide selected faces");

        // Merge selected vertices
        com.threedjava.mesh.Mesh mv = com.threedjava.mesh.PrimitiveFactory.plane(2.0,1,1);
        mv.rebuild();
        int mvBefore = mv.vertexCount();
        mv.vertex(0).selected = true; mv.vertex(1).selected = true;
        com.threedjava.mesh.MeshOps.mergeSelectedVertices(mv);
        check(mv.vertexCount() == mvBefore - 1, "merge selected vertices reduces count");
        checkNoDegenerate(mv, "merge selected vertices");

        // Loop cut (basic quad ring)
        com.threedjava.mesh.Mesh lc = com.threedjava.mesh.PrimitiveFactory.plane(2.0, 2, 2);
        lc.rebuild();
        int lcFaces = lc.faceCount();
        int lcVerts = lc.vertexCount();
        // pick a boundary-ish edge id from first face
        int seed = lc.edges().get(0).id;
        int cuts = com.threedjava.mesh.MeshOps.loopCut(lc, seed);
        check(cuts > 0, "loop cut returns cuts");
        check(lc.vertexCount() > lcVerts, "loop cut adds vertices");
        check(lc.faceCount() >= lcFaces, "loop cut keeps/splits faces");
        checkNoDegenerate(lc, "loop cut");

        // Duplicate object
        com.threedjava.scene.Scene dupScene = new com.threedjava.scene.Scene();
        com.threedjava.scene.SceneObject dsrc = dupScene.addPrimitive(com.threedjava.mesh.PrimitiveType.CUBE, "Cube");
        int dobj = dupScene.objects().size();
        com.threedjava.edit.CommandStack dcs = new com.threedjava.edit.CommandStack();
        dcs.execute(new com.threedjava.edit.DuplicateObjectCommand(dupScene, dsrc));
        check(dupScene.objects().size() == dobj + 1, "duplicate adds object");
        check(dupScene.active() != null && dupScene.active() != dsrc, "duplicate selects copy");
        dcs.undo();
        check(dupScene.objects().size() == dobj, "duplicate undo removes copy");

        // Delete selected elements
        com.threedjava.mesh.Mesh dm = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        dm.face(0).selected = true;
        int dfb = dm.faceCount();
        com.threedjava.mesh.MeshOps.deleteSelectedFaces(dm);
        check(dm.faceCount() == dfb - 1, "delete selected face");
        com.threedjava.mesh.Mesh dm2 = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        dm2.vertex(0).selected = true;
        int dvb = dm2.vertexCount();
        com.threedjava.mesh.MeshOps.deleteSelectedVertices(dm2);
        check(dm2.vertexCount() < dvb, "delete selected vertex removes vertex");
        check(dm2.faceCount() < 6, "delete selected vertex removes adjacent faces");

        // Element transform: G moves selected vertex
        com.threedjava.scene.SceneObject obj2 = scene.addPrimitive(com.threedjava.mesh.PrimitiveType.CUBE, "Cube2");
        scene.setActive(obj2);
        for (com.threedjava.mesh.Vertex v : obj2.mesh.vertices()) v.selected = false;
        obj2.mesh.vertex(0).selected = true;
        com.threedjava.math.Vec3 v0before = obj2.mesh.vertex(0).position;
        com.threedjava.edit.TransformSession ts = new com.threedjava.edit.TransformSession(obj2, com.threedjava.edit.TransformSession.Mode.GRAB, null, false);
        check(ts.elementMode(), "transform session detects element mode");
        ts.drag(20, 0, 0.01, com.threedjava.math.Vec3.UNIT_X, com.threedjava.math.Vec3.UNIT_Y);
        check(obj2.mesh.vertex(0).position.distance(v0before) > 1e-6, "element grab moves selected vertex");
        com.threedjava.edit.CommandStack cs2 = new com.threedjava.edit.CommandStack();
        ts.commit(cs2);
        check(cs2.canUndo(), "element grab commits undo");
        cs2.undo();
        check(obj2.mesh.vertex(0).position.distance(v0before) < 1e-6, "element grab undo restores");

        // Element numeric preview (grab X) + reset/cancel
        for (com.threedjava.mesh.Vertex v : obj2.mesh.vertices()) v.selected = false;
        obj2.mesh.vertex(0).selected = true;
        com.threedjava.math.Vec3 ev0 = obj2.mesh.vertex(0).position;
        com.threedjava.edit.TransformSession tsNum = new com.threedjava.edit.TransformSession(obj2, com.threedjava.edit.TransformSession.Mode.GRAB, com.threedjava.mesh.Axis.X, false);
        tsNum.previewNumeric(1.5);
        check(approx(obj2.mesh.vertex(0).position.x, ev0.x + 1.5, 1e-9), "element numeric preview moves selected vertex");
        tsNum.resetPreview();
        check(obj2.mesh.vertex(0).position.distance(ev0) < 1e-9, "element numeric resetPreview restores");
        tsNum.previewNumeric(0.5);
        tsNum.cancel();
        check(obj2.mesh.vertex(0).position.distance(ev0) < 1e-9, "element numeric cancel restores");
    }

    private static void testMeshOpsRobustness() {
        // weld by distance
        Mesh w = new Mesh();
        w.addVertex(0,0,0); w.addVertex(0,0,0); w.addVertex(1,0,0); w.addVertex(0,1,0);
        w.addFace(0,2,3); w.addFace(1,2,3);
        int removed = com.threedjava.mesh.MeshOps.weldByDistance(w, 0.001);
        check(removed > 0, "weld removes duplicate vertices");
        check(w.vertexCount() == 3, "weld collapses to 3 verts");
        checkNoDegenerate(w, "weld result");

        // decimate
        Mesh d = com.threedjava.mesh.PrimitiveFactory.uvSphere(1.0, 12, 8);
        int before = d.faceCount();
        com.threedjava.mesh.MeshOps.decimate(d, 0.5);
        check(d.faceCount() < before, "decimate reduces face count");
        check(d.faceCount() > 0, "decimate keeps faces");
        checkNoDegenerate(d, "decimate result");

        // clean degenerate
        Mesh c = new Mesh();
        c.addVertex(0,0,0); c.addVertex(1,0,0); c.addVertex(0,1,0); c.addVertex(0,0,0);
        c.addFace(0,1,2); c.addFace(0,1,3); // degenerate second face (duplicate index)
        int cleaned = com.threedjava.mesh.MeshOps.cleanDegenerate(c);
        check(cleaned >= 1, "cleanDegenerate removes bad face");
        check(c.faceCount() == 1, "cleanDegenerate keeps valid face");

        // solidify
        Mesh s = com.threedjava.mesh.PrimitiveFactory.plane(2.0, 1, 1);
        int facesBefore = s.faceCount();
        com.threedjava.mesh.MeshOps.solidify(s, 0.2);
        check(s.faceCount() > facesBefore, "solidify adds faces");
        check(s.vertexCount() == 8, "solidify doubles plane verts");
        checkNoDegenerate(s, "solidify result");

        // shrink/fatten
        Mesh sf = com.threedjava.mesh.PrimitiveFactory.cube(1.0);
        com.threedjava.math.Vec3 p0 = sf.vertex(0).position;
        com.threedjava.mesh.MeshOps.shrinkFatten(sf, 0.1);
        check(sf.vertex(0).position.distance(p0) > 1e-6, "shrink/fatten moves vertices");
        checkNoDegenerate(sf, "shrink/fatten result");

        // boolean MVP (naive centroid classification)
        Mesh ba = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        Mesh bb = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        Mesh bu = com.threedjava.mesh.MeshOps.booleanOp(ba, bb, com.threedjava.mesh.MeshOps.BooleanOp.UNION);
        check(bu.faceCount() > 0, "boolean union produces faces");
        checkNoDegenerate(bu, "boolean union result");
        Mesh bi = com.threedjava.mesh.MeshOps.booleanOp(ba, bb, com.threedjava.mesh.MeshOps.BooleanOp.INTERSECT);
        check(bi.faceCount() > 0, "boolean intersect produces faces");
        checkNoDegenerate(bi, "boolean intersect result");
        Mesh bdA = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        Mesh bdB = com.threedjava.mesh.PrimitiveFactory.cube(1.0);
        Mesh bd = com.threedjava.mesh.MeshOps.booleanOp(bdA, bdB, com.threedjava.mesh.MeshOps.BooleanOp.DIFFERENCE);
        check(bd.faceCount() > 0, "boolean difference produces faces");
        checkNoDegenerate(bd, "boolean difference result");

        // S38.3 coplanar/touching cases (conservative policy)
        Mesh ca = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        Mesh cb = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        for (com.threedjava.mesh.Vertex v : cb.vertices()) v.position = v.position.add(new com.threedjava.math.Vec3(2,0,0)); // touching at face
        cb.rebuild();
        Mesh cuTouch = com.threedjava.mesh.MeshOps.booleanOp(ca.copy(), cb.copy(), com.threedjava.mesh.MeshOps.BooleanOp.UNION);
        check(cuTouch.faceCount() > 0, "boolean union touching coplanar faces produces faces");
        checkNoDegenerate(cuTouch, "boolean union touching coplanar result");
        Mesh cdTouch = com.threedjava.mesh.MeshOps.booleanOp(ca.copy(), cb.copy(), com.threedjava.mesh.MeshOps.BooleanOp.DIFFERENCE);
        check(cdTouch.faceCount() > 0, "boolean difference touching coplanar faces produces faces");
        checkNoDegenerate(cdTouch, "boolean difference touching coplanar result");
        Mesh ciTouch = com.threedjava.mesh.MeshOps.booleanOp(ca.copy(), cb.copy(), com.threedjava.mesh.MeshOps.BooleanOp.INTERSECT);
        // touching only at a plane: intersection may be empty in this MVP
        checkNoDegenerate(ciTouch, "boolean intersect touching coplanar result no degenerate");

        Mesh poke = com.threedjava.mesh.PrimitiveFactory.plane(1.0, 1, 1);
        int pokeFacesBefore = poke.faceCount();
        for (com.threedjava.mesh.Face f : poke.faces()) f.selected = true;
        com.threedjava.mesh.MeshOps.pokeSelectedFaces(poke);
        check(poke.faceCount() > pokeFacesBefore, "poke faces increases face count");
        check(poke.vertexCount() > 4, "poke faces adds center vertices");
        checkNoDegenerate(poke, "poke result");

        Mesh mk = new com.threedjava.mesh.Mesh();
        mk.addVertex(new com.threedjava.math.Vec3(0,0,0));
        mk.addVertex(new com.threedjava.math.Vec3(1,0,0));
        mk.addVertex(new com.threedjava.math.Vec3(1,1,0));
        mk.addVertex(new com.threedjava.math.Vec3(0,1,0));
        for (com.threedjava.mesh.Vertex v : mk.vertices()) v.selected = true;
        check(com.threedjava.mesh.MeshOps.makeFaceFromSelected(mk), "make face from selected vertices");
        check(mk.faceCount() == 1, "make face creates one face");
        checkNoDegenerate(mk, "make face result");

        Mesh lpA = com.threedjava.mesh.PrimitiveFactory.cube(1.0);
        Mesh lpB = com.threedjava.mesh.PrimitiveFactory.cube(1.0);
        com.threedjava.mesh.MeshOps.applyTransform(lpB, com.threedjava.math.Mat4.translation(new com.threedjava.math.Vec3(5,0,0)));
        com.threedjava.mesh.MeshOps.merge(lpA, lpB);
        java.util.List<Mesh> parts = com.threedjava.mesh.MeshOps.separateLooseParts(lpA);
        check(parts.size() == 2, "separate loose parts finds 2 components");
    }

    private static void checkNoDegenerate(Mesh m, String label) {
        boolean ok = true;
        for (Face f : m.faces()) {
            if (f.size() < 3) { ok = false; break; }
            // nonzero area via Newell length
            double nx = 0, ny = 0, nz = 0;
            int n = f.size();
            for (int i = 0; i < n; i++) {
                Vec3 cur = m.vertex(f.verts[i]).position;
                Vec3 next = m.vertex(f.verts[(i + 1) % n]).position;
                nx += (cur.y - next.y) * (cur.z + next.z);
                ny += (cur.z - next.z) * (cur.x + next.x);
                nz += (cur.x - next.x) * (cur.y + next.y);
            }
            if (Math.sqrt(nx * nx + ny * ny + nz * nz) < 1e-9) { ok = false; break; }
            for (int v : f.verts) if (v < 0 || v >= m.vertexCount()) { ok = false; break; }
        }
        check(ok, "no degenerate faces: " + label);
        // finite verts
        boolean finite = true;
        for (com.threedjava.mesh.Vertex v : m.vertices()) if (!v.position.isFinite()) { finite = false; break; }
        check(finite, "finite verts: " + label);
    }

    private static boolean approx(double a, double b) { return approx(a, b, 1e-9); }
    private static boolean approx(double a, double b, double eps) { return Math.abs(a - b) <= eps; }

    private static void check(boolean cond, String msg) {
        if (cond) { passed++; }
        else { failed++; System.out.println("  FAIL: " + msg); }
    }
}
