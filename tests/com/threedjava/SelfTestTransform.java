package com.threedjava;

import com.threedjava.math.Vec3;
import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;
import com.threedjava.edit.CommandStack;

/** S42.3: extracted transform session self-tests. */
final class SelfTestTransform {
    private SelfTestTransform() {}

    static void testTransformSession() {
        // GRAB
        com.threedjava.scene.SceneObject obj = new com.threedjava.scene.SceneObject(
                0, "cube", com.threedjava.mesh.PrimitiveFactory.cube(2.0));
        CommandStack stack = new CommandStack();
        com.threedjava.edit.TransformSession grab = new com.threedjava.edit.TransformSession(
                obj, com.threedjava.edit.TransformSession.Mode.GRAB, null, false);
        Vec3 beforePos = obj.transform.position;
        grab.drag(10, 0, 0.01, Vec3.UNIT_X, Vec3.UNIT_Y);   // drag +x
        SelfTest.check(obj.transform.position.distance(beforePos) > 0.0, "grab moves object live");
        com.threedjava.edit.Command committed = grab.commit(stack);
        SelfTest.check(committed != null, "grab commit returns command when changed");
        SelfTest.check(stack.canUndo(), "grab commits one undoable command");
        stack.undo();
        SelfTest.check(obj.transform.position.approx(beforePos, 1e-9), "grab undo restores position");

        // no-op commit
        com.threedjava.edit.TransformSession noop = new com.threedjava.edit.TransformSession(
                obj, com.threedjava.edit.TransformSession.Mode.GRAB, null, false);
        com.threedjava.edit.Command noopCommitted = noop.commit(stack);
        SelfTest.check(noopCommitted == null, "noop transform commit returns null");
        SelfTest.check(!stack.canUndo(), "noop transform does not push undo");

        // axis constraint X
        com.threedjava.edit.TransformSession ax = new com.threedjava.edit.TransformSession(
                obj, com.threedjava.edit.TransformSession.Mode.GRAB, com.threedjava.mesh.Axis.X, false);
        Vec3 p0 = obj.transform.position;
        ax.drag(10, 10, 0.01, Vec3.UNIT_X, Vec3.UNIT_Y);
        SelfTest.check(SelfTest.approx(obj.transform.position.y, p0.y, 1e-9) && SelfTest.approx(obj.transform.position.z, p0.z, 1e-9), "grab X constraint only moves X");
        ax.cancel();
        SelfTest.check(obj.transform.position.approx(p0, 1e-9), "cancel restores");

        // ROTATE
        com.threedjava.edit.TransformSession rot = new com.threedjava.edit.TransformSession(
                obj, com.threedjava.edit.TransformSession.Mode.ROTATE, com.threedjava.mesh.Axis.Z, false);
        Vec3 r0 = obj.transform.rotation;
        rot.drag(10, 0, 0.01, Vec3.UNIT_X, Vec3.UNIT_Y);
        SelfTest.check(obj.transform.rotation.distance(r0) > 0.0, "rotate moves euler live");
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
        SelfTest.check(after20.distance(a0) > after10.distance(a0), "grab accumulates total drag (fluid)");
        acc.cancel();

        // SCALE
        com.threedjava.edit.TransformSession sc = new com.threedjava.edit.TransformSession(
                obj, com.threedjava.edit.TransformSession.Mode.SCALE, null, false);
        Vec3 s0 = obj.transform.scale;
        sc.drag(10, 0, 0.01, Vec3.UNIT_X, Vec3.UNIT_Y);
        SelfTest.check(obj.transform.scale.distance(s0) > 0.0, "scale changes scale live");
        sc.commit(stack);

        // NUMERIC PREVIEW (object mode)
        com.threedjava.scene.SceneObject obj2 = new com.threedjava.scene.SceneObject(
                1, "cube2", com.threedjava.mesh.PrimitiveFactory.cube(2.0));
        com.threedjava.edit.TransformSession gNum = new com.threedjava.edit.TransformSession(
                obj2, com.threedjava.edit.TransformSession.Mode.GRAB, com.threedjava.mesh.Axis.X, false);
        gNum.previewNumeric(2.5);
        SelfTest.check(SelfTest.approx(obj2.transform.position.x, 2.5, 1e-9), "numeric grab preview sets X");
        gNum.previewNumeric(1.0);
        SelfTest.check(SelfTest.approx(obj2.transform.position.x, 1.0, 1e-9), "numeric grab preview replaces previous value");
        gNum.cancel();
        SelfTest.check(SelfTest.approx(obj2.transform.position.x, 0.0, 1e-9), "numeric grab cancel restores");

        com.threedjava.edit.TransformSession sNum = new com.threedjava.edit.TransformSession(
                obj2, com.threedjava.edit.TransformSession.Mode.SCALE, null, false);
        sNum.previewNumeric(2.0);
        SelfTest.check(SelfTest.approx(obj2.transform.scale.x, 2.0, 1e-9) && SelfTest.approx(obj2.transform.scale.y, 2.0, 1e-9), "numeric scale preview uniform");
        sNum.cancel();
        SelfTest.check(SelfTest.approx(obj2.transform.scale.x, 1.0, 1e-9), "numeric scale cancel restores");

        com.threedjava.edit.TransformSession rNum = new com.threedjava.edit.TransformSession(
                obj2, com.threedjava.edit.TransformSession.Mode.ROTATE, com.threedjava.mesh.Axis.Z, false);
        rNum.previewNumeric(Math.PI / 2);
        SelfTest.check(SelfTest.approx(obj2.transform.rotation.z, Math.PI / 2, 1e-9), "numeric rotate preview sets axis");
        rNum.cancel();
        SelfTest.check(SelfTest.approx(obj2.transform.rotation.z, 0.0, 1e-9), "numeric rotate cancel restores");

        // NUMERIC PREVIEW RESET (empty/invalid buffer behavior uses resetPreview)
        com.threedjava.edit.TransformSession gReset = new com.threedjava.edit.TransformSession(
                obj2, com.threedjava.edit.TransformSession.Mode.GRAB, com.threedjava.mesh.Axis.X, false);
        gReset.previewNumeric(3.0);
        SelfTest.check(SelfTest.approx(obj2.transform.position.x, 3.0, 1e-9), "numeric preview moves before reset");
        gReset.resetPreview();
        SelfTest.check(SelfTest.approx(obj2.transform.position.x, 0.0, 1e-9), "resetPreview restores original transform");

        // PLANE CONSTRAINT (grab excludes axis)
        com.threedjava.edit.TransformSession gPlane = new com.threedjava.edit.TransformSession(
                obj2, com.threedjava.edit.TransformSession.Mode.GRAB, null, false);
        gPlane.setPlaneConstraint(com.threedjava.mesh.Axis.X); // exclude X => move on YZ
        Vec3 pPlane0 = obj2.transform.position;
        gPlane.drag(10, 10, 0.01, Vec3.UNIT_X, Vec3.UNIT_Y);
        SelfTest.check(SelfTest.approx(obj2.transform.position.x, pPlane0.x, 1e-9), "plane constraint excludes X");
        SelfTest.check(obj2.transform.position.distance(pPlane0) > 0.0, "plane constraint still moves on plane");
        gPlane.previewNumeric(5.0); // ambiguous on plane constraint -> no-op/reset
        SelfTest.check(obj2.transform.position.approx(pPlane0, 1e-9), "plane constraint numeric preview is no-op");
        gPlane.cancel();
        SelfTest.check(obj2.transform.position.approx(pPlane0, 1e-9), "plane constraint cancel restores");

        // SCALE plane constraint (exclude axis)
        com.threedjava.edit.TransformSession sPlane = new com.threedjava.edit.TransformSession(
                obj2, com.threedjava.edit.TransformSession.Mode.SCALE, null, false);
        sPlane.setPlaneConstraint(com.threedjava.mesh.Axis.X); // exclude X => scale YZ
        sPlane.previewNumeric(2.0);
        SelfTest.check(SelfTest.approx(obj2.transform.scale.x, 1.0, 1e-9), "scale plane constraint keeps X");
        SelfTest.check(SelfTest.approx(obj2.transform.scale.y, 2.0, 1e-9) && SelfTest.approx(obj2.transform.scale.z, 2.0, 1e-9), "scale plane constraint scales YZ");
        sPlane.cancel();
    }


}
