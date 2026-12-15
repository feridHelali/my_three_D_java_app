package com.threedjava.app;

import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/** S39.1: extracted hierarchy/selection actions (no behavior change). */
final class HierarchyActions {
    private HierarchyActions() {}

    static void selectHierarchy(Scene scene, Runnable refresh) {
        List<SceneObject> roots = new ArrayList<>(scene.selectedObjects());
        if (roots.isEmpty() && scene.active() != null) roots.add(scene.active());
        Set<SceneObject> out = Collections.newSetFromMap(new IdentityHashMap<>());
        ArrayDeque<SceneObject> q = new ArrayDeque<>(roots);
        while (!q.isEmpty()) {
            SceneObject o = q.poll();
            if (o == null || !out.add(o)) continue;
            for (SceneObject c : o.children) q.add(c);
        }
        if (out.isEmpty()) return;
        scene.clearSelection();
        SceneObject last = null;
        for (SceneObject o : scene.objects()) if (out.contains(o)) { o.selected = true; last = o; }
        if (last != null) scene.setActive(last);
        refresh.run();
    }

    static void selectChildrenOnly(Scene scene, Runnable refresh) {
        List<SceneObject> roots = new ArrayList<>(scene.selectedObjects());
        if (roots.isEmpty() && scene.active() != null) roots.add(scene.active());
        Set<SceneObject> out = Collections.newSetFromMap(new IdentityHashMap<>());
        ArrayDeque<SceneObject> q = new ArrayDeque<>();
        for (SceneObject r : roots) for (SceneObject c : r.children) q.add(c);
        while (!q.isEmpty()) {
            SceneObject o = q.poll();
            if (o == null || !out.add(o)) continue;
            for (SceneObject c : o.children) q.add(c);
        }
        if (out.isEmpty()) return;
        scene.clearSelection();
        SceneObject last = null;
        for (SceneObject o : scene.objects()) if (out.contains(o)) { o.selected = true; last = o; }
        if (last != null) scene.setActive(last);
        refresh.run();
    }
    static void selectAllContext(com.threedjava.scene.Scene scene) {
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            SceneObject obj = scene.active(); if (obj == null) return;
            boolean v = scene.elementMode() == com.threedjava.scene.ElementMode.VERTEX;
            boolean e = scene.elementMode() == com.threedjava.scene.ElementMode.EDGE;
            boolean f = scene.elementMode() == com.threedjava.scene.ElementMode.FACE;
            for (com.threedjava.mesh.Vertex x : obj.mesh.vertices()) x.selected = v;
            for (com.threedjava.mesh.Edge x : obj.mesh.edges()) x.selected = e;
            for (com.threedjava.mesh.Face x : obj.mesh.faces()) x.selected = f;
        } else scene.selectAll();
    }

    static void clearSelectionContext(com.threedjava.scene.Scene scene) {
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            SceneObject obj = scene.active(); if (obj == null) return;
            for (com.threedjava.mesh.Vertex x : obj.mesh.vertices()) x.selected = false;
            for (com.threedjava.mesh.Edge x : obj.mesh.edges()) x.selected = false;
            for (com.threedjava.mesh.Face x : obj.mesh.faces()) x.selected = false;
        } else scene.clearSelection();
    }

    static void invertSelectionContext(com.threedjava.scene.Scene scene) {
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            SceneObject obj = scene.active(); if (obj == null) return;
            if (scene.elementMode() == com.threedjava.scene.ElementMode.VERTEX) for (com.threedjava.mesh.Vertex x : obj.mesh.vertices()) x.selected = !x.selected;
            else if (scene.elementMode() == com.threedjava.scene.ElementMode.EDGE) for (com.threedjava.mesh.Edge x : obj.mesh.edges()) x.selected = !x.selected;
            else for (com.threedjava.mesh.Face x : obj.mesh.faces()) x.selected = !x.selected;
        } else scene.invertSelection();
    }
}
