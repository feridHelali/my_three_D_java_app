package com.threedjava;

import com.threedjava.math.Vec3;
import com.threedjava.mesh.Mesh;
import com.threedjava.mesh.PrimitiveFactory;
import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;
import com.threedjava.edit.CommandStack;

/** S43.3c: extracted Sprint 28 control/render/edit-selection self-tests. */
final class SelfTestSprint28 {
    private SelfTestSprint28() {}

    static void testSprint28ControlRenderingEditSelection() {
        SelfTest.check(com.threedjava.render.RenderMode.WIREFRAME.label().equals("Wireframe"), "render mode wireframe");
        SelfTest.check(com.threedjava.render.RenderMode.SOLID.label().equals("Solid"), "render mode solid");
        SelfTest.check(com.threedjava.render.RenderMode.EDIT.label().equals("Edit"), "render mode edit");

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
            SelfTest.check(true, "render mode " + m + " no throw");
        }
        scene.setEditMode(com.threedjava.scene.EditMode.EDIT);
        scene.setElementMode(com.threedjava.scene.ElementMode.VERTEX);
        obj.mesh.vertex(0).selected = true;
        r.renderMode = com.threedjava.render.RenderMode.EDIT;
        java.awt.Graphics2D g2 = img.createGraphics();
        try { r.render(scene, vp, g2); } finally { g2.dispose(); }
        SelfTest.check(obj.mesh.vertex(0).selected, "selected vertex stays selected");

        for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) v.selected = false;
        for (com.threedjava.mesh.Edge e : obj.mesh.edges()) e.selected = false;
        for (com.threedjava.mesh.Face f : obj.mesh.faces()) f.selected = false;
        obj.mesh.vertex(3).selected = true;
        int selCount = 0;
        for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) if (v.selected) selCount++;
        SelfTest.check(selCount == 1, "one vertex selected");

        scene.frameAll(); vp.resize(400,300);
        com.threedjava.math.Mat4 vpMat = vp.viewProjection();
        com.threedjava.render.ScreenPoint sp = vp.projectToScreen(obj.mesh.vertex(0).position, vpMat, obj.modelMatrix());
        int vi = com.threedjava.render.ElementPicker.pickVertex(obj, vp, (int)sp.x, (int)sp.y, 10.0);
        SelfTest.check(vi == 0, "pick vertex 0");
        obj.mesh.rebuild();
        com.threedjava.mesh.Edge e0 = obj.mesh.edges().get(0);
        com.threedjava.math.Vec3 mid = obj.mesh.vertex(e0.a).position.add(obj.mesh.vertex(e0.b).position).mul(0.5);
        com.threedjava.render.ScreenPoint spE = vp.projectToScreen(mid, vpMat, obj.modelMatrix());
        int ei = com.threedjava.render.ElementPicker.pickEdge(obj, vp, (int)spE.x, (int)spE.y, 12.0);
        SelfTest.check(ei >= 0, "pick edge returns id");

        com.threedjava.mesh.Face f0 = obj.mesh.faces().get(0);
        com.threedjava.math.Vec3 fc = com.threedjava.math.Vec3.ZERO;
        for (int idx : f0.verts) fc = fc.add(obj.mesh.vertex(idx).position);
        fc = fc.mul(1.0 / f0.verts.length);
        com.threedjava.render.ScreenPoint spF = vp.projectToScreen(fc, vpMat, obj.modelMatrix());
        int fi = com.threedjava.render.ElementPicker.pickFace(obj, vp, (int)spF.x, (int)spF.y);
        SelfTest.check(fi >= 0, "pick face returns id");

        // Apply transform / origin to geometry
        com.threedjava.mesh.Mesh at = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        com.threedjava.math.Mat4 tr = com.threedjava.math.Mat4.translation(new com.threedjava.math.Vec3(5,0,0));
        com.threedjava.mesh.MeshOps.applyTransform(at, tr);
        SelfTest.check(Math.abs(at.bounds().center().x - 5.0) < 1e-6, "apply transform moves mesh");
        com.threedjava.mesh.MeshOps.originToGeometry(at);
        SelfTest.check(at.bounds().center().length() < 1e-6, "origin to geometry centers mesh");

        // Separate selected faces
        com.threedjava.mesh.Mesh sep = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        sep.rebuild(); sep.face(0).selected = true;
        int sepBefore = sep.faceCount();
        com.threedjava.mesh.Mesh part = com.threedjava.mesh.MeshOps.separateSelectedFaces(sep);
        SelfTest.check(part.faceCount() == 1, "separate selected face creates new mesh");
        SelfTest.check(sep.faceCount() == sepBefore - 1, "separate removes face from source");
        SelfTest.checkNoDegenerate(sep, "separate source");
        SelfTest.checkNoDegenerate(part, "separate part");

        // Bevel face (basic)
        com.threedjava.mesh.Mesh bv = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        bv.rebuild();
        int bvFaces = bv.faceCount();
        bv.face(0).selected = true;
        com.threedjava.mesh.MeshOps.bevelSelectedFaces(bv, 0.1, 0.05);
        SelfTest.check(bv.faceCount() > bvFaces, "bevel selected face increases faces");
        SelfTest.checkNoDegenerate(bv, "bevel selected face");

        // Subdivide selected faces
        com.threedjava.mesh.Mesh sf = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        sf.rebuild();
        int sfBefore = sf.faceCount();
        sf.face(0).selected = true;
        com.threedjava.mesh.MeshOps.subdivideSelectedFaces(sf);
        SelfTest.check(sf.faceCount() > sfBefore, "subdivide selected face increases faces");
        SelfTest.checkNoDegenerate(sf, "subdivide selected faces");

        // Merge selected vertices
        com.threedjava.mesh.Mesh mv = com.threedjava.mesh.PrimitiveFactory.plane(2.0,1,1);
        mv.rebuild();
        int mvBefore = mv.vertexCount();
        mv.vertex(0).selected = true; mv.vertex(1).selected = true;
        com.threedjava.mesh.MeshOps.mergeSelectedVertices(mv);
        SelfTest.check(mv.vertexCount() == mvBefore - 1, "merge selected vertices reduces count");
        SelfTest.checkNoDegenerate(mv, "merge selected vertices");

        // Loop cut (basic quad ring)
        com.threedjava.mesh.Mesh lc = com.threedjava.mesh.PrimitiveFactory.plane(2.0, 2, 2);
        lc.rebuild();
        int lcFaces = lc.faceCount();
        int lcVerts = lc.vertexCount();
        // pick a boundary-ish edge id from first face
        int seed = lc.edges().get(0).id;
        int cuts = com.threedjava.mesh.MeshOps.loopCut(lc, seed);
        SelfTest.check(cuts > 0, "loop cut returns cuts");
        SelfTest.check(lc.vertexCount() > lcVerts, "loop cut adds vertices");
        SelfTest.check(lc.faceCount() >= lcFaces, "loop cut keeps/splits faces");
        SelfTest.checkNoDegenerate(lc, "loop cut");

        // Duplicate object
        com.threedjava.scene.Scene dupScene = new com.threedjava.scene.Scene();
        com.threedjava.scene.SceneObject dsrc = dupScene.addPrimitive(com.threedjava.mesh.PrimitiveType.CUBE, "Cube");
        int dobj = dupScene.objects().size();
        com.threedjava.edit.CommandStack dcs = new com.threedjava.edit.CommandStack();
        dcs.execute(new com.threedjava.edit.DuplicateObjectCommand(dupScene, dsrc));
        SelfTest.check(dupScene.objects().size() == dobj + 1, "duplicate adds object");
        SelfTest.check(dupScene.active() != null && dupScene.active() != dsrc, "duplicate selects copy");
        dcs.undo();
        SelfTest.check(dupScene.objects().size() == dobj, "duplicate undo removes copy");

        // Delete selected elements
        com.threedjava.mesh.Mesh dm = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        dm.face(0).selected = true;
        int dfb = dm.faceCount();
        com.threedjava.mesh.MeshOps.deleteSelectedFaces(dm);
        SelfTest.check(dm.faceCount() == dfb - 1, "delete selected face");
        com.threedjava.mesh.Mesh dm2 = com.threedjava.mesh.PrimitiveFactory.cube(2.0);
        dm2.vertex(0).selected = true;
        int dvb = dm2.vertexCount();
        com.threedjava.mesh.MeshOps.deleteSelectedVertices(dm2);
        SelfTest.check(dm2.vertexCount() < dvb, "delete selected vertex removes vertex");
        SelfTest.check(dm2.faceCount() < 6, "delete selected vertex removes adjacent faces");

        // Element transform: G moves selected vertex
        com.threedjava.scene.SceneObject obj2 = scene.addPrimitive(com.threedjava.mesh.PrimitiveType.CUBE, "Cube2");
        scene.setActive(obj2);
        for (com.threedjava.mesh.Vertex v : obj2.mesh.vertices()) v.selected = false;
        obj2.mesh.vertex(0).selected = true;
        com.threedjava.math.Vec3 v0before = obj2.mesh.vertex(0).position;
        com.threedjava.edit.TransformSession ts = new com.threedjava.edit.TransformSession(obj2, com.threedjava.edit.TransformSession.Mode.GRAB, null, false);
        SelfTest.check(ts.elementMode(), "transform session detects element mode");
        ts.drag(20, 0, 0.01, com.threedjava.math.Vec3.UNIT_X, com.threedjava.math.Vec3.UNIT_Y);
        SelfTest.check(obj2.mesh.vertex(0).position.distance(v0before) > 1e-6, "element grab moves selected vertex");
        com.threedjava.edit.CommandStack cs2 = new com.threedjava.edit.CommandStack();
        ts.commit(cs2);
        SelfTest.check(cs2.canUndo(), "element grab commits undo");
        cs2.undo();
        SelfTest.check(obj2.mesh.vertex(0).position.distance(v0before) < 1e-6, "element grab undo restores");

        // Element numeric preview (grab X) + reset/cancel
        for (com.threedjava.mesh.Vertex v : obj2.mesh.vertices()) v.selected = false;
        obj2.mesh.vertex(0).selected = true;
        com.threedjava.math.Vec3 ev0 = obj2.mesh.vertex(0).position;
        com.threedjava.edit.TransformSession tsNum = new com.threedjava.edit.TransformSession(obj2, com.threedjava.edit.TransformSession.Mode.GRAB, com.threedjava.mesh.Axis.X, false);
        tsNum.previewNumeric(1.5);
        SelfTest.check(SelfTest.approx(obj2.mesh.vertex(0).position.x, ev0.x + 1.5, 1e-9), "element numeric preview moves selected vertex");
        tsNum.resetPreview();
        SelfTest.check(obj2.mesh.vertex(0).position.distance(ev0) < 1e-9, "element numeric resetPreview restores");
        tsNum.previewNumeric(0.5);
        tsNum.cancel();
        SelfTest.check(obj2.mesh.vertex(0).position.distance(ev0) < 1e-9, "element numeric cancel restores");
    }

}
