package com.threedjava;

import com.threedjava.math.Vec3;
import com.threedjava.mesh.PrimitiveType;
import com.threedjava.render.Picker;
import com.threedjava.render.ScreenPoint;
import com.threedjava.render.Viewport;
import com.threedjava.scene.Camera;
import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

/** S41.3a: extracted scene/projection/picking self-tests. */
final class SelfTestScene {
    private SelfTestScene() {}

    static void testProjection() {
        Camera cam = new Camera();
        cam.target = Vec3.ZERO;
        cam.distance = 5;
        cam.yaw = 0; cam.pitch = 0; // eye at (+X)
        Viewport vp = new Viewport(200, 200, cam);
        // project the target (origin): should land at screen center
        ScreenPoint center = vp.projectToScreen(Vec3.ZERO, vp.viewProjection());
        SelfTest.check(!center.behindCamera(), "origin not behind camera");
        SelfTest.check(SelfTest.approx(center.x, 100, 1.0) && SelfTest.approx(center.y, 100, 1.0),
                "origin projects to center (got " + center.x + "," + center.y + ")");
    }

    static void testSolidOverlayDefault() {
        com.threedjava.render.RenderStyle st = new com.threedjava.render.RenderStyle();
        SelfTest.check(st.solidWireOverlay == com.threedjava.render.RenderStyle.SolidWireOverlay.OFF, "solid wire overlay default OFF");
    }

    static void testPicking() {
        Scene scene = new Scene();
        scene.addPrimitive(PrimitiveType.CUBE, "Cube");
        scene.frameAll();
        Viewport vp = new Viewport(400, 400, scene.camera());
        // pick at center of screen -> should hit the cube
        SceneObject hit = Picker.pickObject(scene, vp, 200, 200);
        SelfTest.check(hit != null, "pick center hits cube");
        // empty scene -> nothing picked
        Scene empty = new Scene();
        SelfTest.check(Picker.pickObject(empty, vp, 200, 200) == null, "pick empty scene returns null");
    }


}
