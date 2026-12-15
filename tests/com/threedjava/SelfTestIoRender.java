package com.threedjava;

import com.threedjava.math.Vec3;
import com.threedjava.mesh.Face;
import com.threedjava.mesh.Mesh;

/** S39.3e: extracted IO/render self-tests. */
final class SelfTestIoRender {
    private SelfTestIoRender() {}

    static void testKnifePlane() {
        com.threedjava.mesh.Mesh m = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        int before = m.faceCount();
        int cuts = com.threedjava.mesh.MeshOps.knifePlane(m, new com.threedjava.math.Vec3(0,0,0), new com.threedjava.math.Vec3(1,0,0));
        SelfTest.check(cuts > 0, "knife plane cuts cube");
        SelfTest.check(m.faceCount() >= before, "knife plane keeps/splits faces");
        SelfTest.checkNoDegenerate(m, "knife plane");
    }

    static void testSceneIoMaterial() {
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
            SelfTest.check(loaded.objects().size() == 1, "scene io object count");
            com.threedjava.math.Vec3 a = loaded.objects().get(0).material.albedo;
            SelfTest.check(Math.abs(a.x-0.1)<1e-6 && Math.abs(a.y-0.2)<1e-6 && Math.abs(a.z-0.3)<1e-6, "scene io material albedo");
            SelfTest.check(Math.abs(loaded.objects().get(0).material.metallic - 0.8) < 1e-6, "scene io metallic persisted");
            SelfTest.check(Math.abs(loaded.objects().get(0).material.roughness - 0.25) < 1e-6, "scene io roughness persisted");
            SelfTest.check(loaded.objects().get(0).mesh.vertex(0).hasUv(), "scene io uv persisted");
            SelfTest.check(Math.abs(loaded.objects().get(0).mesh.vertex(0).u - 0.25) < 1e-6, "scene io uv u");
            SelfTest.check(Math.abs(loaded.objects().get(0).mesh.vertex(0).v - 0.75) < 1e-6, "scene io uv v");
            SelfTest.check(loaded.objects().get(0).showWire, "scene io showWire persisted");
            SelfTest.check(loadedAnim.interpolation == com.threedjava.animation.Interpolation.EASE_IN_OUT, "scene io anim interpolation persisted");
            SelfTest.check(loadedAnim.markers().size() == 2, "scene io anim markers persisted");
            SelfTest.check(loadedAnim.markers().get(0).frame == 10 && "Start".equals(loadedAnim.markers().get(0).name), "scene io marker data persisted");
            SelfTest.check(loaded.proportionalEdit(), "scene io proportional edit persisted");
            SelfTest.check(Math.abs(loaded.proportionalRadius() - 2.5) < 1e-6, "scene io proportional radius persisted");
            SelfTest.check(loaded.autoKey(), "scene io autokey persisted");
            java.nio.file.Files.deleteIfExists(p);
        } catch (Exception e) {
            SelfTest.check(false, "scene io material: " + e);
        }
    }

    static void testRenderFrame() {
        try {
            com.threedjava.scene.Scene scene = new com.threedjava.scene.Scene();
            scene.addMesh("Cube", com.threedjava.mesh.PrimitiveFactory.cube(2.0));
            com.threedjava.render.WireframeRenderer r = new com.threedjava.render.WireframeRenderer();
            java.awt.image.BufferedImage img = com.threedjava.render.FrameRenderer.render(scene, r, 160, 120);
            SelfTest.check(img.getWidth() == 160 && img.getHeight() == 120, "frame renderer size");
            int nonEmpty = 0;
            for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) if ((img.getRGB(x,y)>>>24) != 0) nonEmpty++;
            SelfTest.check(nonEmpty > 0, "frame renderer produces pixels");
            java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("tdjframes");
            com.threedjava.render.FrameRenderer.renderPngSequence(scene, r, 64, 48, 0, 2, dir, "frame");
            SelfTest.check(java.nio.file.Files.exists(dir.resolve("frame_00000.png")), "png sequence frame 0");
            SelfTest.check(java.nio.file.Files.exists(dir.resolve("frame_00002.png")), "png sequence frame 2");
            for (int i=0;i<=2;i++) java.nio.file.Files.deleteIfExists(dir.resolve(String.format("frame_%05d.png", i)));
            java.nio.file.Files.deleteIfExists(dir);
        } catch (Exception e) {
            SelfTest.check(false, "render frame: " + e);
        }
    }


    static void testIoImportExport() {
        try {
            com.threedjava.mesh.Mesh m = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
            java.nio.file.Path stl = java.nio.file.Files.createTempFile("tdj", ".stl");
            com.threedjava.io.StlExporter.export(m, stl, "cube");
            com.threedjava.mesh.Mesh in = com.threedjava.io.StlImporter.importAscii(stl);
            SelfTest.check(in.faceCount() == 12, "STL import face count (triangulated cube)");
            SelfTest.check(in.vertexCount() > 0, "STL import has vertices");
            java.nio.file.Files.deleteIfExists(stl);

            java.nio.file.Path obj = java.nio.file.Files.createTempFile("tdj", ".obj");
            com.threedjava.io.ObjExporter.export(m, obj, "cube");
            com.threedjava.mesh.Mesh objIn = com.threedjava.io.ObjImporter.importMesh(obj);
            SelfTest.check(objIn.vertexCount() == m.vertexCount(), "OBJ round trip vertex count");
            SelfTest.check(objIn.faceCount() == 12, "OBJ round trip face count (triangulated quads)");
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
            SelfTest.check(gm.vertexCount() == 3, "glTF import vertex count");
            SelfTest.check(gm.faceCount() == 1, "glTF import face count");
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
            SelfTest.check(gm2.vertexCount() == 3, "GLB import vertex count");
            SelfTest.check(gm2.faceCount() == 1, "GLB import face count");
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
            SelfTest.check(ir.animation != null, "glTF animation imported");
            SelfTest.check(ir.animation != null && ir.animation.hasTrack("AnimCube"), "glTF animation track by node name");
            com.threedjava.scene.Transform at = ir.animation == null ? new com.threedjava.scene.Transform() : ir.animation.sample("AnimCube", 12);
            SelfTest.check(Math.abs(at.position.x - 3.0) < 1e-3, "glTF animation translation keyframe round-trip");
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
            SelfTest.check(nparent != null && nobj != null, "nested glTF imports placeholder parent and child");
            SelfTest.check(nobj.parent == nparent, "nested glTF links child to non-mesh parent placeholder");
            SelfTest.check(Math.abs(nparent.transform.position.x - 10.0) < 1e-3, "nested glTF preserves parent world X");
            SelfTest.check(Math.abs(nobj.transform.position.y - 2.0) < 1e-3 && Math.abs(nobj.transform.position.x - 0.0) < 1e-3, "nested glTF preserves child local transform");
            com.threedjava.math.Vec3 nworld = nobj.modelMatrix().transformPoint(new com.threedjava.math.Vec3(0,0,0));
            SelfTest.check(Math.abs(nworld.x - 10.0) < 1e-3 && Math.abs(nworld.y - 2.0) < 1e-3, "nested glTF child world composes placeholder parent");
            com.threedjava.math.Vec3 nbmin = nobj.mesh.bounds().min();
            com.threedjava.math.Vec3 nbmax = nobj.mesh.bounds().max();
            SelfTest.check(Math.abs(nbmin.x - 0.0) < 1e-3 && Math.abs(nbmax.x - 1.0) < 1e-3, "nested glTF keeps mesh local");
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
            SelfTest.check(lp != null && lc != null, "linked glTF imports parent and child mesh nodes");
            SelfTest.check(lc.parent == lp, "linked glTF sets SceneObject parent link");
            SelfTest.check(Math.abs(lc.transform.position.y - 2.0) < 1e-3 && Math.abs(lc.transform.position.x - 0.0) < 1e-3, "linked glTF child keeps local transform");
            com.threedjava.math.Vec3 lcw = lc.modelMatrix().transformPoint(new com.threedjava.math.Vec3(0,0,0));
            SelfTest.check(Math.abs(lcw.x - 10.0) < 1e-3 && Math.abs(lcw.y - 2.0) < 1e-3, "linked glTF child world transform composes parent");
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
            SelfTest.check(!trsIr.scene.objects().isEmpty(), "glTF TRS import has object");
            com.threedjava.scene.SceneObject trsIn = trsIr.scene.objects().get(0);
            SelfTest.check(Math.abs(trsIn.transform.position.x - 5.0) < 1e-3 && Math.abs(trsIn.transform.position.y - 6.0) < 1e-3, "glTF TRS position preserved");
            SelfTest.check(Math.abs(trsIn.transform.scale.y - 3.0) < 1e-3, "glTF TRS scale preserved");
            // local mesh vertex should remain near unit cube (not baked to world)
            com.threedjava.math.Vec3 bmin = trsIn.mesh.bounds().min();
            com.threedjava.math.Vec3 bmax = trsIn.mesh.bounds().max();
            SelfTest.check(Math.abs(bmin.x + 0.5) < 1e-3 && Math.abs(bmax.x - 0.5) < 1e-3, "glTF TRS keeps mesh local (not baked)");
            java.nio.file.Files.deleteIfExists(gtrs);
            java.nio.file.Files.deleteIfExists(gtrs.resolveSibling(gtrs.getFileName().toString().replaceFirst("\\\\.gltf$", "") + ".bin"));

            // SceneObject parent/child hierarchy groundwork
            com.threedjava.scene.SceneObject parentObj = new com.threedjava.scene.SceneObject(9001, "P", com.threedjava.mesh.PrimitiveFactory.create(com.threedjava.mesh.PrimitiveType.CUBE));
            com.threedjava.scene.SceneObject childObj = new com.threedjava.scene.SceneObject(9002, "C", com.threedjava.mesh.PrimitiveFactory.create(com.threedjava.mesh.PrimitiveType.CUBE));
            parentObj.transform.position = new com.threedjava.math.Vec3(10, 0, 0);
            childObj.transform.position = new com.threedjava.math.Vec3(0, 2, 0);
            childObj.setParent(parentObj);
            com.threedjava.math.Vec3 worldP = childObj.modelMatrix().transformPoint(new com.threedjava.math.Vec3(0,0,0));
            SelfTest.check(Math.abs(worldP.x - 10.0) < 1e-6 && Math.abs(worldP.y - 2.0) < 1e-6, "SceneObject hierarchy modelMatrix composes parent");
            childObj.setParent(null);
            com.threedjava.math.Vec3 localP = childObj.modelMatrix().transformPoint(new com.threedjava.math.Vec3(0,0,0));
            SelfTest.check(Math.abs(localP.x - 0.0) < 1e-6 && Math.abs(localP.y - 2.0) < 1e-6, "SceneObject detach keeps local transform");
            // keepWorld reparent preserves world position
            com.threedjava.scene.SceneObject p2 = new com.threedjava.scene.SceneObject(9003, "P2", com.threedjava.mesh.PrimitiveFactory.create(com.threedjava.mesh.PrimitiveType.CUBE));
            com.threedjava.scene.SceneObject c2 = new com.threedjava.scene.SceneObject(9004, "C2", com.threedjava.mesh.PrimitiveFactory.create(com.threedjava.mesh.PrimitiveType.CUBE));
            p2.transform.position = new com.threedjava.math.Vec3(5, 0, 0);
            c2.transform.position = new com.threedjava.math.Vec3(1, 2, 3);
            c2.setParent(p2, true);
            com.threedjava.math.Vec3 c2w = c2.modelMatrix().transformPoint(new com.threedjava.math.Vec3(0,0,0));
            SelfTest.check(Math.abs(c2w.x - 1.0) < 1e-4 && Math.abs(c2w.y - 2.0) < 1e-4 && Math.abs(c2w.z - 3.0) < 1e-4, "setParent keepWorld preserves world position");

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
            SelfTest.check(lp2 != null && lc2o != null && lc2o.parent == lp2, "SceneIO preserves parent link");
            java.nio.file.Files.deleteIfExists(hsp);

            // Duplicate hierarchy copies children and preserves links
            com.threedjava.scene.Scene ds = new com.threedjava.scene.Scene();
            com.threedjava.scene.SceneObject dp = ds.addMesh("P", com.threedjava.mesh.PrimitiveFactory.create(com.threedjava.mesh.PrimitiveType.CUBE));
            com.threedjava.scene.SceneObject dc = ds.addMesh("C", com.threedjava.mesh.PrimitiveFactory.create(com.threedjava.mesh.PrimitiveType.CUBE));
            dc.setParent(dp); dc.transform.position = new com.threedjava.math.Vec3(0,1,0);
            com.threedjava.edit.DuplicateObjectCommand dup = new com.threedjava.edit.DuplicateObjectCommand(ds, dp, null);
            dup.execute();
            com.threedjava.scene.SceneObject dp2 = dup.created();
            SelfTest.check(dp2 != null && ds.objects().size() == 4, "duplicate hierarchy creates parent+child copies");
            com.threedjava.scene.SceneObject dc2 = null;
            for (com.threedjava.scene.SceneObject so : dp2.children) if (so.name.startsWith("C")) dc2 = so;
            SelfTest.check(dc2 != null && dc2.parent == dp2, "duplicate hierarchy preserves child link");
            SelfTest.check(Math.abs(dc2.transform.position.y - 1.0) < 1e-6, "duplicate hierarchy preserves child local transform");
            dup.undo();
            SelfTest.check(ds.objects().size() == 2, "duplicate hierarchy undo removes copies");

            // glTF export preserves parent/child hierarchy links
            com.threedjava.scene.Scene hScene = new com.threedjava.scene.Scene();
            com.threedjava.scene.SceneObject hp = hScene.addMesh("Parent", com.threedjava.mesh.PrimitiveFactory.create(com.threedjava.mesh.PrimitiveType.CUBE));
            com.threedjava.scene.SceneObject hc = hScene.addMesh("Child", com.threedjava.mesh.PrimitiveFactory.create(com.threedjava.mesh.PrimitiveType.CUBE));
            hc.setParent(hp);
            hc.transform.position = new com.threedjava.math.Vec3(0,2,0);
            java.nio.file.Path hg = java.nio.file.Files.createTempFile("tdj_hier", ".gltf");
            com.threedjava.io.GltfExporter.exportScene(hScene, hg, "hier", null);
            String hgJson = java.nio.file.Files.readString(hg);
            SelfTest.check(hgJson.contains("\"children\":[1]") || hgJson.contains("\"children\": [1]"), "glTF export emits parent children");
            SelfTest.check(hgJson.contains("\"name\":\"Child\""), "glTF export contains child node");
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
            SelfTest.check(!texIr.scene.objects().isEmpty(), "glTF textured import has object");
            com.threedjava.scene.SceneObject texObj = texIr.scene.objects().get(0);
            SelfTest.check(texObj.material.texture != null, "glTF embedded texture imported");
            SelfTest.check(texObj.material.texture.getWidth() == 2 && texObj.material.texture.getHeight() == 2, "glTF embedded texture size");
            java.nio.file.Files.deleteIfExists(gtp);

        // S34 boolean kernel sanity (overlapping, no degenerate)
        com.threedjava.mesh.Mesh bkA = com.threedjava.mesh.PrimitiveFactory.cube(2);
        com.threedjava.mesh.Mesh bkB = com.threedjava.mesh.PrimitiveFactory.cube(2);
        for (int i=0;i<bkB.vertexCount();i++){ com.threedjava.mesh.Vertex v=bkB.vertex(i); v.position = v.position.add(new com.threedjava.math.Vec3(1,0.5,0)); }
        bkB.rebuild();
        com.threedjava.mesh.Mesh bkU = com.threedjava.mesh.MeshOps.booleanOp(bkA, bkB, com.threedjava.mesh.MeshOps.BooleanOp.UNION);
        com.threedjava.mesh.Mesh bkD = com.threedjava.mesh.MeshOps.booleanOp(bkA, bkB, com.threedjava.mesh.MeshOps.BooleanOp.DIFFERENCE);
        com.threedjava.mesh.Mesh bkI = com.threedjava.mesh.MeshOps.booleanOp(bkA, bkB, com.threedjava.mesh.MeshOps.BooleanOp.INTERSECT);
        SelfTest.check(bkU.faceCount() > 0 && bkU.vertexCount() > 0, "boolean kernel union non-empty");
        SelfTest.check(bkD.faceCount() > 0 && bkD.vertexCount() > 0, "boolean kernel difference non-empty");
        SelfTest.check(bkI.faceCount() > 0 && bkI.vertexCount() > 0, "boolean kernel intersect non-empty");
        SelfTest.checkNoDegenerate(bkU, "boolean kernel union");
        SelfTest.checkNoDegenerate(bkD, "boolean kernel difference");
        SelfTest.checkNoDegenerate(bkI, "boolean kernel intersect");

        // S34 boolean disjoint fast path
        com.threedjava.mesh.Mesh da = com.threedjava.mesh.PrimitiveFactory.cube(1);
        com.threedjava.mesh.Mesh db = com.threedjava.mesh.PrimitiveFactory.cube(1);
        for (int i=0;i<db.vertexCount();i++){ com.threedjava.mesh.Vertex v=db.vertex(i); v.position = v.position.add(new com.threedjava.math.Vec3(10,0,0)); }
        db.rebuild();
        com.threedjava.mesh.Mesh daT = da.copy(); com.threedjava.mesh.MeshOps.triangulate(daT);
        com.threedjava.mesh.Mesh dbT = db.copy(); com.threedjava.mesh.MeshOps.triangulate(dbT);
        com.threedjava.mesh.Mesh dUnion = com.threedjava.mesh.MeshOps.booleanOp(da, db, com.threedjava.mesh.MeshOps.BooleanOp.UNION);
        SelfTest.check(dUnion.faceCount() == daT.faceCount() + dbT.faceCount(), "boolean disjoint union merges faces");
        com.threedjava.mesh.Mesh dDiff = com.threedjava.mesh.MeshOps.booleanOp(da, db, com.threedjava.mesh.MeshOps.BooleanOp.DIFFERENCE);
        SelfTest.check(dDiff.faceCount() == daT.faceCount(), "boolean disjoint difference keeps A");
        com.threedjava.mesh.Mesh dInt = com.threedjava.mesh.MeshOps.booleanOp(da, db, com.threedjava.mesh.MeshOps.BooleanOp.INTERSECT);
        SelfTest.check(dInt.faceCount() == 0, "boolean disjoint intersect empty");

        // S34 edge bevel MVP (safe mode: bevel faces adjacent to selected edges)
        com.threedjava.mesh.Mesh eb = com.threedjava.mesh.PrimitiveFactory.cube(2);
        eb.rebuild();
        if (!eb.edges().isEmpty()) eb.edges().get(0).selected = true;
        com.threedjava.mesh.MeshOps.bevelSelectedEdges(eb, 0.1, 0.0);
        SelfTest.check(eb.faceCount() > 0 && eb.vertexCount() > 0, "edge bevel MVP produces mesh");
        SelfTest.checkNoDegenerate(eb, "edge bevel MVP");

        // S34 boolean MVP smoke
        com.threedjava.mesh.Mesh ba = com.threedjava.mesh.PrimitiveFactory.cube(2);
        com.threedjava.mesh.Mesh bb2 = com.threedjava.mesh.PrimitiveFactory.cube(2);
        // offset bb2
        for (int i=0;i<bb2.vertexCount();i++) { com.threedjava.mesh.Vertex v=bb2.vertex(i); v.position = v.position.add(new com.threedjava.math.Vec3(1,0,0)); }
        bb2.rebuild();
        com.threedjava.mesh.Mesh bu = com.threedjava.mesh.MeshOps.booleanOp(ba, bb2, com.threedjava.mesh.MeshOps.BooleanOp.UNION);
        SelfTest.check(bu.faceCount() > 0 && bu.vertexCount() > 0, "boolean union produces mesh");
        com.threedjava.mesh.Mesh bd = com.threedjava.mesh.MeshOps.booleanOp(ba, bb2, com.threedjava.mesh.MeshOps.BooleanOp.DIFFERENCE);
        SelfTest.check(bd.faceCount() > 0 && bd.vertexCount() > 0, "boolean difference produces mesh");

        // S34 robustness guards
        com.threedjava.mesh.Mesh bm = com.threedjava.mesh.PrimitiveFactory.cube(1);
        int bv = bm.vertexCount(); int bf = bm.faceCount();
        com.threedjava.mesh.MeshOps.bevelFace(bm, 0, Double.NaN, 0.1);
        SelfTest.check(bm.vertexCount() == bv && bm.faceCount() == bf, "bevel ignores NaN amount");
        com.threedjava.mesh.MeshOps.bevelFace(bm, 0, 0.1, Double.POSITIVE_INFINITY);
        SelfTest.check(bm.vertexCount() == bv && bm.faceCount() == bf, "bevel ignores infinite height");
        com.threedjava.mesh.Mesh km = com.threedjava.mesh.PrimitiveFactory.cube(1);
        int kf = km.faceCount();
        int cuts = com.threedjava.mesh.MeshOps.knifePlane(km, new com.threedjava.math.Vec3(0,0,0), new com.threedjava.math.Vec3(0,0,0));
        SelfTest.check(cuts == 0 && km.faceCount() == kf, "knife ignores zero normal");

            // MTL read
            java.nio.file.Path mtlp = java.nio.file.Files.createTempFile("tdj", ".mtl");
            java.nio.file.Files.writeString(mtlp, "newmtl m1\nKd 0.1 0.2 0.3\nmap_Kd tex.png\n");
            com.threedjava.io.MtlImporter.MaterialData md = com.threedjava.io.MtlImporter.readFirst(mtlp);
            SelfTest.check(Math.abs(md.kd.x-0.1)<1e-6 && Math.abs(md.kd.z-0.3)<1e-6, "MTL Kd read");
            SelfTest.check("tex.png".equals(md.mapKd), "MTL map_Kd read");
            java.nio.file.Files.deleteIfExists(mtlp);
        } catch (Exception e) {
            SelfTest.check(false, "IO import/export: " + e);
        }
    }

}
