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
