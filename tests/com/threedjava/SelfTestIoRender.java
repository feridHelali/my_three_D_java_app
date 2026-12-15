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


}
