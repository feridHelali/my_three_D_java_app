package com.threedjava;

import com.threedjava.math.Mat4;
import com.threedjava.math.Vec3;
import com.threedjava.edit.CommandStack;
import com.threedjava.mesh.Mesh;
import com.threedjava.mesh.PrimitiveFactory;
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


    static void testCopy() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        Mesh c = cube.copy();
        SelfTest.check(c.vertexCount() == cube.vertexCount(), "copy verts");
        SelfTest.check(c.faceCount() == cube.faceCount(), "copy faces");
        SelfTest.check(c.edgeCount() == cube.edgeCount(), "copy edges");
        // mutate copy; original unaffected
        c.translate(new Vec3(100, 0, 0));
        SelfTest.check(SelfTest.approx(cube.bounds().center().x, 0), "copy independent");
    }

    static void testContextualMouseButton() {
        com.threedjava.input.ContextualMouseButton policy = new com.threedjava.input.ContextualMouseButton();

        // rotate tool active + selection => OBJECT (or ELEMENT in edit mode)
        com.threedjava.input.MouseContext rotateObj = new com.threedjava.input.MouseContext(
                true, true, false, false, false, true, false, com.threedjava.input.MouseButton.LEFT);
        SelfTest.check(policy.rotationTarget(rotateObj) == com.threedjava.input.RotationTarget.OBJECT,
                "ctx rotate tool + selection => OBJECT");
        SelfTest.check(policy.startsRotation(com.threedjava.input.MouseButton.LEFT, rotateObj),
                "ctx startsRotation LEFT when rotate tool active");

        com.threedjava.input.MouseContext rotateElem = new com.threedjava.input.MouseContext(
                true, true, false, false, true, true, false, com.threedjava.input.MouseButton.LEFT);
        SelfTest.check(policy.rotationTarget(rotateElem) == com.threedjava.input.RotationTarget.ELEMENT,
                "ctx edit mode => ELEMENT");

        // gizmo hover => object/element rotation
        com.threedjava.input.MouseContext gizmo = new com.threedjava.input.MouseContext(
                true, false, true, false, false, false, false, com.threedjava.input.MouseButton.LEFT);
        SelfTest.check(policy.rotationTarget(gizmo) == com.threedjava.input.RotationTarget.OBJECT, "ctx over gizmo => OBJECT");
        SelfTest.check(policy.rotationButton(gizmo) == com.threedjava.input.MouseButton.LEFT, "ctx gizmo => LEFT");

        // empty space, no selection => VIEW
        com.threedjava.input.MouseContext empty = new com.threedjava.input.MouseContext(
                false, false, false, true, false, false, false, com.threedjava.input.MouseButton.MIDDLE);
        SelfTest.check(policy.rotationTarget(empty) == com.threedjava.input.RotationTarget.VIEW, "ctx empty => VIEW");
        SelfTest.check(!policy.startsRotation(com.threedjava.input.MouseButton.MIDDLE, empty),
                "ctx VIEW target => not object rotation");

        // default view-orbit button is MIDDLE
        SelfTest.check(policy.viewOrbitButton() == com.threedjava.input.MouseButton.MIDDLE, "view orbit default MIDDLE");

        // configurable forced rotation button
        policy.setRotationButton(com.threedjava.input.MouseButton.RIGHT);
        SelfTest.check(policy.rotationButton(rotateObj) == com.threedjava.input.MouseButton.RIGHT, "forced rotation button");
        policy.setRotationButton(null);

        // rotationTargetFor injects active button
        SelfTest.check(policy.rotationTargetFor(com.threedjava.input.MouseButton.MIDDLE, rotateObj) != null, "rotationTargetFor no crash");

        // builder
        com.threedjava.input.MouseContext built = com.threedjava.input.MouseContext.builder()
                .hasSelection(true).overSelectedObject(true).rotateToolActive(true).build();
        SelfTest.check(policy.rotationTarget(built) == com.threedjava.input.RotationTarget.OBJECT, "builder context");

        // MouseButton.fromSwing
        SelfTest.check(com.threedjava.input.MouseButton.fromSwing(1) == com.threedjava.input.MouseButton.LEFT, "fromSwing LEFT");
        SelfTest.check(com.threedjava.input.MouseButton.fromSwing(2) == com.threedjava.input.MouseButton.MIDDLE, "fromSwing MIDDLE");
        SelfTest.check(com.threedjava.input.MouseButton.fromSwing(3) == com.threedjava.input.MouseButton.RIGHT, "fromSwing RIGHT");
        SelfTest.check(com.threedjava.input.MouseButton.fromSwing(0) == com.threedjava.input.MouseButton.NONE, "fromSwing NONE");
    }

    static void testRotationController() {
        com.threedjava.edit.RotationController rc = new com.threedjava.edit.RotationController();

        // snapping
        SelfTest.check(SelfTest.approx(rc.snapAngleRad(Math.toRadians(20), 15, true), Math.toRadians(15), 1e-9), "snap 20->15");
        SelfTest.check(SelfTest.approx(rc.snapAngleRad(Math.toRadians(7), 15, true), 0.0, 1e-9), "snap 7->0");
        SelfTest.check(SelfTest.approx(rc.snapAngleRad(Math.toRadians(20), 15, false), Math.toRadians(20), 1e-9), "snap off");
        SelfTest.check(SelfTest.approx(rc.snapAngleRad(Math.toRadians(23), 15, true), Math.toRadians(15), 1e-9)
                || SelfTest.approx(rc.snapAngleRad(Math.toRadians(23), 15, true), Math.toRadians(30), 1e-9), "snap 23 -> 15/30");

        // euler snap
        Vec3 snapped = rc.snapEuler(new Vec3(Math.toRadians(16), Math.toRadians(44), Math.toRadians(46)), 15, true);
        SelfTest.check(SelfTest.approx(snapped.x, Math.toRadians(15), 1e-9), "snapEuler x");
        SelfTest.check(SelfTest.approx(snapped.y, Math.toRadians(45), 1e-9), "snapEuler y");
        SelfTest.check(SelfTest.approx(snapped.z, Math.toRadians(45), 1e-9), "snapEuler z");

        // axis
        SelfTest.check(rc.eulerDeltaForAxis(com.threedjava.mesh.Axis.X, 1.0).approx(new Vec3(1, 0, 0), 1e-9), "delta X");
        SelfTest.check(rc.eulerDeltaForAxis(com.threedjava.mesh.Axis.Y, 1.0).approx(new Vec3(0, 1, 0), 1e-9), "delta Y");
        SelfTest.check(rc.eulerDeltaForAxis(com.threedjava.mesh.Axis.Z, 1.0).approx(new Vec3(0, 0, 1), 1e-9), "delta Z");
        SelfTest.check(rc.axisVector(com.threedjava.mesh.Axis.Z).approx(Vec3.UNIT_Z, 1e-9), "axisVector Z");

        // rotatedTransform
        com.threedjava.scene.Transform before = new com.threedjava.scene.Transform();
        com.threedjava.scene.Transform after = rc.rotatedTransform(before, new Vec3(0, 0, Math.PI / 2));
        SelfTest.check(SelfTest.approx(after.rotation.z, Math.PI / 2, 1e-9), "rotatedTransform adds euler");
        SelfTest.check(SelfTest.approx(before.rotation.z, 0.0, 1e-9), "rotatedTransform does not mutate before");

        // rotateObjectAroundAxis + undo via TransformCommand + CommandStack
        com.threedjava.scene.SceneObject obj = new com.threedjava.scene.SceneObject(
                0, "cube", com.threedjava.mesh.PrimitiveFactory.cube(2.0));
        CommandStack stack = new CommandStack();
        rc.rotateObjectAroundAxis(obj, com.threedjava.mesh.Axis.Z, Math.PI / 2, false, stack);
        SelfTest.check(SelfTest.approx(obj.transform.rotation.z, Math.PI / 2, 1e-9), "rotateObjectAroundAxis applies");
        SelfTest.check(stack.canUndo(), "rotation command recorded");
        stack.undo();
        SelfTest.check(SelfTest.approx(obj.transform.rotation.z, 0.0, 1e-9), "undo restores rotation");
        stack.redo();
        SelfTest.check(SelfTest.approx(obj.transform.rotation.z, Math.PI / 2, 1e-9), "redo reapplies rotation");
    }

    static void testTransformSession() { SelfTestTransform.testTransformSession(); }

}
