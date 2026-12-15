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

    static int passed = 0;
    static int failed = 0;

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

    private static void testKnifePlane() { SelfTestIoRender.testKnifePlane(); }
    private static void testSceneIoMaterial() { SelfTestIoRender.testSceneIoMaterial(); }
    private static void testRenderFrame() { SelfTestIoRender.testRenderFrame(); }
    private static void testIoImportExport() { SelfTestIoRender.testIoImportExport(); }

    // ---------------------------------------------------------------- tests

    private static void testMath() { SelfTestBasics.testMath(); }
    private static void testCube() { SelfTestBasics.testCube(); }
    private static void testPlane() { SelfTestBasics.testPlane(); }
    private static void testPrimitives() { SelfTestBasics.testPrimitives(); }
    private static void testExtrude() { SelfTestBasics.testExtrude(); }
    private static void testInset() { SelfTestBasics.testInset(); }
    private static void testSubdivide() { SelfTestBasics.testSubdivide(); }
    private static void testTriangulate() { SelfTestBasics.testTriangulate(); }
    private static void testFlip() { SelfTestBasics.testFlip(); }
    private static void testMirror() { SelfTestBasics.testMirror(); }
    private static void testArray() { SelfTestBasics.testArray(); }
    private static void testWeld() { SelfTestBasics.testWeld(); }
    private static void testMerge() { SelfTestBasics.testMerge(); }
    private static void testBoundsAndTransform() { SelfTestBasics.testBoundsAndTransform(); }
    private static void testUndoRedo() { SelfTestBasics.testUndoRedo(); }

    private static void testProjection() { SelfTestScene.testProjection(); }
    private static void testSolidOverlayDefault() { SelfTestScene.testSolidOverlayDefault(); }
    private static void testPicking() { SelfTestScene.testPicking(); }

    private static void testCopy() { SelfTestScene.testCopy(); }
    private static void testContextualMouseButton() { SelfTestScene.testContextualMouseButton(); }
    private static void testRotationController() { SelfTestScene.testRotationController(); }

    private static void testTransformSession() { SelfTestTransform.testTransformSession(); }

    private static void testGizmoAndElements() { SelfTestScene.testGizmoAndElements(); }
    private static void testSprint5Enhancements() { SelfTestScene.testSprint5Enhancements(); }

    private static void testHalfEdge() { SelfTestGeometry.testHalfEdge(); }
    private static void testCSG() { SelfTestGeometry.testCSG(); }

    private static void testAnimation() { SelfTestAnimation.testAnimation(); }
    private static void testMcpAnimationUndo() { SelfTestAnimation.testMcpAnimationUndo(); }
    private static void testToolbarIcons() { SelfTestAnimation.testToolbarIcons(); }
    private static void testTwoAtoms() { SelfTestAnimation.testTwoAtoms(); }
    private static void testSprint28ControlRenderingEditSelection() { SelfTestSprint28.testSprint28ControlRenderingEditSelection(); }

    private static void testMeshOpsRobustness() { SelfTestGeometry.testMeshOpsRobustness(); }

    static void checkNoDegenerate(Mesh m, String label) {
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

    static boolean approx(double a, double b) { return approx(a, b, 1e-9); }
    static boolean approx(double a, double b, double eps) { return Math.abs(a - b) <= eps; }

    static int findFaceWithNormal(com.threedjava.mesh.Mesh m, com.threedjava.math.Vec3 normal) {
        for (com.threedjava.mesh.Face f : m.faces()) if (f.normal.approx(normal, 1e-6)) return f.id;
        return 0;
    }

    static void check(boolean cond, String msg) {
        if (cond) { passed++; }
        else { failed++; System.out.println("  FAIL: " + msg); }
    }
}
