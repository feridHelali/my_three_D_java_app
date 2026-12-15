package com.threedjava;

import com.threedjava.math.Mat4;
import com.threedjava.math.Vec3;
import com.threedjava.math.Bounds;
import com.threedjava.mesh.Axis;
import com.threedjava.mesh.Face;
import com.threedjava.mesh.Mesh;
import com.threedjava.mesh.MeshOps;
import com.threedjava.mesh.PrimitiveFactory;
import com.threedjava.mesh.PrimitiveType;
import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;
import com.threedjava.edit.CommandStack;
import com.threedjava.edit.MeshEditCommand;

/** S43.3a: extracted basic math/primitive/mesh/undo self-tests. */
final class SelfTestBasics {
    private SelfTestBasics() {}

    static void testMath() {
        Vec3 a = new Vec3(1, 2, 3);
        Vec3 b = new Vec3(4, 5, 6);
        SelfTest.check(a.add(b).equals(new Vec3(5, 7, 9)), "Vec3.add");
        SelfTest.check(a.sub(b).equals(new Vec3(-3, -3, -3)), "Vec3.sub");
        SelfTest.check(a.dot(b) == 32, "Vec3.dot");
        SelfTest.check(a.cross(b).equals(new Vec3(-3, 6, -3)), "Vec3.cross"); // (2*6-3*5, 3*4-1*6, 1*5-2*4)
        SelfTest.check(SelfTest.approx(new Vec3(3, 4, 0).length(), 5), "Vec3.length");
        SelfTest.check(SelfTest.approx(new Vec3(3, 4, 0).normalized().length(), 1), "Vec3.normalized");
        SelfTest.check(Vec3.UNIT_X.rotate(Vec3.UNIT_Z, Math.PI / 2).approx(Vec3.UNIT_Y, 1e-9), "Vec3.rotate Z 90");

        Mat4 id = Mat4.identity();
        SelfTest.check(id.transformPoint(a).equals(a), "Mat4.identity");
        SelfTest.check(Mat4.translation(new Vec3(1, 1, 1)).transformPoint(a).equals(new Vec3(2, 3, 4)), "Mat4.translation");
        SelfTest.check(Mat4.scaling(new Vec3(2, 2, 2)).transformPoint(a).equals(new Vec3(2, 4, 6)), "Mat4.scaling");
        Mat4 rot = Mat4.rotation(Vec3.UNIT_Z, Math.PI / 2);
        SelfTest.check(rot.transformPoint(Vec3.UNIT_X).approx(Vec3.UNIT_Y, 1e-9), "Mat4.rotation Z 90");
        // identity * x == x
        SelfTest.check(id.multiply(id).transformPoint(a).equals(a), "Mat4.multiply identity");
        // translation * scaling composition: scale then translate
        Mat4 composed = Mat4.translation(new Vec3(1, 0, 0)).multiply(Mat4.scaling(new Vec3(2, 2, 2)));
        SelfTest.check(composed.transformPoint(Vec3.UNIT_X).approx(new Vec3(3, 0, 0), 1e-9), "Mat4 composition");

        // Z-up lookAt: eye on +Z looking at origin, up=+Z... use eye on +X for stability
        Mat4 view = Mat4.lookAt(new Vec3(0, -5, 0), Vec3.ZERO, Vec3.UNIT_Z);
        Vec3 originView = view.transformPoint(Vec3.ZERO);
        SelfTest.check(SelfTest.approx(originView.z, 5) || SelfTest.approx(originView.z, -5), "lookAt origin distance");

        Bounds bnd = Bounds.empty();
        SelfTest.check(bnd.isEmpty(), "Bounds empty");
        bnd.include(new Vec3(-1, -1, -1));
        bnd.include(new Vec3(1, 1, 1));
        SelfTest.check(bnd.center().equals(Vec3.ZERO), "Bounds center");
        SelfTest.check(SelfTest.approx(bnd.size().length(), Math.sqrt(12)), "Bounds size");
    }

    static void testCube() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        SelfTest.check(cube.vertexCount() == 8, "cube verts==8 (got " + cube.vertexCount() + ")");
        SelfTest.check(cube.faceCount() == 6, "cube faces==6 (got " + cube.faceCount() + ")");
        SelfTest.check(cube.edgeCount() == 12, "cube edges==12 (got " + cube.edgeCount() + ")");
        // no boundary edges on closed cube
        int boundary = 0;
        for (com.threedjava.mesh.Edge e : cube.edges()) if (e.isBoundary()) boundary++;
        SelfTest.check(boundary == 0, "cube no boundary edges (got " + boundary + ")");
        // normals unit + finite
        for (com.threedjava.mesh.Vertex v : cube.vertices()) {
            SelfTest.check(SelfTest.approx(v.normal.length(), 1.0, 1e-6), "cube vertex normal unit");
        }
        // cube size 2 spans [-1,1]
        Bounds b = cube.bounds();
        SelfTest.check(SelfTest.approx(b.min().x, -1) && SelfTest.approx(b.max().x, 1), "cube bounds");
    }

    static void testPlane() {
        Mesh p = PrimitiveFactory.plane(2.0, 1, 1);
        SelfTest.check(p.vertexCount() == 4, "plane 1x1 verts==4");
        SelfTest.check(p.faceCount() == 1, "plane 1x1 faces==1");
        SelfTest.check(p.edgeCount() == 4, "plane edges==4");
        // boundary edges on open plane
        int boundary = 0;
        for (com.threedjava.mesh.Edge e : p.edges()) if (e.isBoundary()) boundary++;
        SelfTest.check(boundary == 4, "plane 4 boundary edges (got " + boundary + ")");
        // subdivided plane
        Mesh g = PrimitiveFactory.plane(2.0, 4, 4);
        SelfTest.check(g.vertexCount() == 25, "plane 4x4 verts==25 (got " + g.vertexCount() + ")");
        SelfTest.check(g.faceCount() == 16, "plane 4x4 faces==16");
        // plane normal +Z
        SelfTest.check(g.face(0).normal.approx(Vec3.UNIT_Z, 1e-6), "plane normal +Z");
    }

    static void testPrimitives() {
        SelfTest.checkNoDegenerate(PrimitiveFactory.create(PrimitiveType.CUBE), "CUBE");
        SelfTest.checkNoDegenerate(PrimitiveFactory.create(PrimitiveType.PLANE), "PLANE");
        SelfTest.checkNoDegenerate(PrimitiveFactory.create(PrimitiveType.CIRCLE), "CIRCLE");
        SelfTest.checkNoDegenerate(PrimitiveFactory.create(PrimitiveType.UV_SPHERE), "UV_SPHERE");
        SelfTest.checkNoDegenerate(PrimitiveFactory.create(PrimitiveType.ICO_SPHERE), "ICO_SPHERE");
        SelfTest.checkNoDegenerate(PrimitiveFactory.create(PrimitiveType.CYLINDER), "CYLINDER");
        SelfTest.checkNoDegenerate(PrimitiveFactory.create(PrimitiveType.CONE), "CONE");
        SelfTest.checkNoDegenerate(PrimitiveFactory.create(PrimitiveType.TORUS), "TORUS");
        SelfTest.checkNoDegenerate(PrimitiveFactory.create(PrimitiveType.GRID), "GRID");

        Mesh ico = PrimitiveFactory.icoSphere(1.0, 0);
        SelfTest.check(ico.vertexCount() == 12 && ico.faceCount() == 20, "icosphere base 12/20");
        // icosphere subdiv1 -> 4x tris, more verts
        Mesh ico1 = PrimitiveFactory.icoSphere(1.0, 1);
        SelfTest.check(ico1.faceCount() == 80, "icosphere subdiv1 faces==80 (got " + ico1.faceCount() + ")");

        Mesh cyl = PrimitiveFactory.cylinder(1.0, 2.0, 8, true);
        SelfTest.checkNoDegenerate(cyl, "cylinder seg8");

        Mesh torus = PrimitiveFactory.torus(1.0, 0.25, 16, 8);
        SelfTest.checkNoDegenerate(torus, "torus");

        // primitive centered at origin
        SelfTest.check(PrimitiveFactory.cube(2.0).bounds().center().approx(Vec3.ZERO, 1e-9), "cube centered");
    }

    static void testExtrude() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        int before = cube.faceCount();
        int topFace = SelfTest.findFaceWithNormal(cube, Vec3.UNIT_Z);
        MeshOps.extrudeFace(cube, topFace, 1.0);
        SelfTest.check(cube.faceCount() == before + 4, "extrude adds 4 faces (got " + cube.faceCount() + ")");
        SelfTest.checkNoDegenerate(cube, "extruded cube");
        // top moved up
        Bounds b = cube.bounds();
        SelfTest.check(SelfTest.approx(b.max().z, 2.0), "extrude top z==2 (got " + b.max().z + ")");
    }

    static void testInset() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        int before = cube.faceCount();
        int top = SelfTest.findFaceWithNormal(cube, Vec3.UNIT_Z);
        MeshOps.insetFace(cube, top, 0.25);
        SelfTest.check(cube.faceCount() == before + 4, "inset adds 4 faces");
        SelfTest.checkNoDegenerate(cube, "inset cube");
    }

    static void testSubdivide() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        MeshOps.subdivideLinear(cube);
        SelfTest.check(cube.faceCount() == 24, "subdivide cube faces==24 (got " + cube.faceCount() + ")");
        SelfTest.check(cube.vertexCount() == 26, "subdivide cube verts==26 (got " + cube.vertexCount() + ")");
        SelfTest.checkNoDegenerate(cube, "subdivided cube");
    }

    static void testTriangulate() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        MeshOps.triangulate(cube);
        SelfTest.check(cube.faceCount() == 12, "triangulate cube faces==12");
        for (Face f : cube.faces()) SelfTest.check(f.size() == 3, "triangulated face size 3");
    }

    static void testFlip() {
        Mesh p = PrimitiveFactory.plane(2.0, 1, 1);
        Vec3 n0 = p.face(0).normal;
        MeshOps.flipNormals(p);
        SelfTest.check(p.face(0).normal.approx(n0.neg(), 1e-6), "flip normals inverts");
    }

    static void testMirror() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        int v0 = cube.vertexCount(), f0 = cube.faceCount();
        MeshOps.mirror(cube, Axis.X, false);
        SelfTest.check(cube.vertexCount() == v0 * 2, "mirror doubles verts");
        SelfTest.check(cube.faceCount() == f0 * 2, "mirror doubles faces");
        SelfTest.checkNoDegenerate(cube, "mirrored");
    }

    static void testArray() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        int v0 = cube.vertexCount(), f0 = cube.faceCount();
        MeshOps.array(cube, 3, new Vec3(3, 0, 0));
        SelfTest.check(cube.vertexCount() == v0 * 3, "array 3x verts");
        SelfTest.check(cube.faceCount() == f0 * 3, "array 3x faces");
    }

    static void testWeld() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        MeshOps.mirror(cube, Axis.X, false); // mirroring a centered cube duplicates it -> 16 verts
        SelfTest.check(cube.vertexCount() == 16, "mirror centered cube duplicates -> 16");
        int removed = MeshOps.mergeVerticesByDistance(cube, 1e-4);
        SelfTest.check(removed == 8, "weld removes 8 duplicate verts (got " + removed + ")");
        SelfTest.check(cube.vertexCount() == 8, "welded back to 8 verts");
        SelfTest.checkNoDegenerate(cube, "welded");
    }

    static void testMerge() {
        Mesh a = PrimitiveFactory.cube(2.0);
        Mesh b = PrimitiveFactory.cube(2.0);
        b.translate(new Vec3(5, 0, 0));
        int va = a.vertexCount();
        MeshOps.merge(a, b);
        SelfTest.check(a.vertexCount() == va * 2, "merge verts");
        SelfTest.check(a.faceCount() == 12, "merge faces");
    }

    static void testBoundsAndTransform() {
        Mesh cube = PrimitiveFactory.cube(2.0);
        cube.translate(new Vec3(10, 0, 0));
        SelfTest.check(SelfTest.approx(cube.bounds().center().x, 10), "translate bounds");
        Mesh c2 = PrimitiveFactory.cube(2.0);
        c2.scale(new Vec3(2, 2, 2), Vec3.ZERO);
        SelfTest.check(SelfTest.approx(c2.bounds().size().x, 4), "scale bounds");
        Mesh c3 = PrimitiveFactory.cube(2.0);
        c3.transform(Mat4.translation(new Vec3(0, 0, 5)));
        SelfTest.check(SelfTest.approx(c3.bounds().center().z, 5), "transform Mat4 bounds");
    }

    static void testUndoRedo() {
        Scene scene = new Scene();
        SceneObject cube = scene.addPrimitive(PrimitiveType.CUBE, "Cube");
        CommandStack stack = new CommandStack();
        int facesBefore = cube.mesh.faceCount();

        stack.execute(new MeshEditCommand(cube, "Subdivide", MeshOps::subdivideLinear));
        SelfTest.check(cube.mesh.faceCount() == 24, "after subdivide 24");
        SelfTest.check(stack.canUndo(), "canUndo");

        stack.undo();
        SelfTest.check(cube.mesh.faceCount() == facesBefore, "undo restores face count");
        SelfTest.check(stack.canRedo(), "canRedo");

        stack.redo();
        SelfTest.check(cube.mesh.faceCount() == 24, "redo reapplies");

        // new command clears redo
        stack.undo();
        stack.execute(new MeshEditCommand(cube, "Triangulate", MeshOps::triangulate));
        SelfTest.check(!stack.canRedo(), "new command clears redo");
    }

}
