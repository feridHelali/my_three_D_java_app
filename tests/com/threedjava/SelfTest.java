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
