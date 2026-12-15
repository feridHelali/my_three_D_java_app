package com.threedjava.app;

import com.threedjava.mesh.MeshOps;
import com.threedjava.mesh.PrimitiveType;
import com.threedjava.scene.SceneObject;

import javax.swing.*;
import java.util.ArrayList;
import java.util.List;

/** S40.1b: central action registry provider for reuse. */
final class AppActions {
    private AppActions() {}

    static java.util.List<AppAction> build(MainFrame frame) {
        java.util.List<AppAction> actions = new java.util.ArrayList<>();
        actions.add(new AppAction("add.cube", "Add: Cube", () -> frame.addPrimitive(PrimitiveType.CUBE)));
        actions.add(new AppAction("add.uv.sphere", "Add: UV Sphere", () -> frame.addPrimitive(PrimitiveType.UV_SPHERE)));
        actions.add(new AppAction("add.cylinder", "Add: Cylinder", () -> frame.addPrimitive(PrimitiveType.CYLINDER)));
        actions.add(new AppAction("add.plane", "Add: Plane", () -> frame.addPrimitive(PrimitiveType.PLANE)));
        actions.add(new AppAction("object.duplicate", "Object: Duplicate", frame::duplicateSelected));
        actions.add(new AppAction("object.delete", "Object: Delete", frame::deleteSelected));
        actions.add(new AppAction("object.join.selected", "Object: Join Selected", frame::joinSelected));
        actions.add(new AppAction("object.shade.smooth", "Object: Shade Smooth", () -> { SceneObject o=frame.scene.active(); if(o==null) return; final boolean old=o.smoothShading; frame.commandStack.execute(new com.threedjava.edit.Command(){ public void execute(){ o.smoothShading=true; frame.viewportPanel.repaint(); frame.refreshOutliner(); } public void undo(){ o.smoothShading=old; frame.viewportPanel.repaint(); frame.refreshOutliner(); } public String name(){ return "Shade Smooth"; } }); }));
        actions.add(new AppAction("object.shade.flat", "Object: Shade Flat", () -> { SceneObject o=frame.scene.active(); if(o==null) return; final boolean old=o.smoothShading; frame.commandStack.execute(new com.threedjava.edit.Command(){ public void execute(){ o.smoothShading=false; frame.viewportPanel.repaint(); frame.refreshOutliner(); } public void undo(){ o.smoothShading=old; frame.viewportPanel.repaint(); frame.refreshOutliner(); } public String name(){ return "Shade Flat"; } }); }));
        actions.add(new AppAction("mesh.subdivide", "Mesh: Subdivide", () -> frame.applyMeshOp("Subdivide", MeshOps::subdivideSelectedFaces)));
        actions.add(new AppAction("mesh.triangulate", "Mesh: Triangulate", () -> frame.applyMeshOp("Triangulate", MeshOps::triangulate)));
        actions.add(new AppAction("mesh.recalculate.normals", "Mesh: Recalculate Normals", () -> frame.applyMeshOp("Recalculate Normals", MeshOps::recalculateNormals)));
        actions.add(new AppAction("mesh.flip.normals", "Mesh: Flip Normals", () -> frame.applyMeshOp("Flip Normals", MeshOps::flipNormals)));
        actions.add(new AppAction("mesh.merge.by.distance", "Mesh: Merge by Distance", () -> frame.applyMeshOp("Merge by Distance", m -> MeshOps.mergeVerticesByDistance(m, 1e-4))));
        actions.add(new AppAction("mesh.separate.loose.parts", "Mesh: Separate Loose Parts", frame::separateLooseParts));
        actions.add(new AppAction("mesh.boolean.union.mvp", "Mesh: Boolean Union (MVP)", () -> frame.booleanOp(com.threedjava.mesh.MeshOps.BooleanOp.UNION)));
        actions.add(new AppAction("mesh.boolean.difference.mvp", "Mesh: Boolean Difference (MVP)", () -> frame.booleanOp(com.threedjava.mesh.MeshOps.BooleanOp.DIFFERENCE)));
        actions.add(new AppAction("view.frame.all", "View: Frame All", () -> frame.viewportPanel.frameAll()));
        actions.add(new AppAction("view.frame.selected", "View: Frame Selected", () -> frame.viewportPanel.frameSelected()));
        actions.add(new AppAction("view.wireframe", "View: Wireframe", () -> { frame.viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.WIREFRAME; frame.viewportPanel.renderer().style.flatFill=false; frame.viewportPanel.repaint(); frame.updateStatusBar(); }));
        actions.add(new AppAction("view.solid", "View: Solid", () -> { frame.viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.SOLID; frame.viewportPanel.renderer().style.flatFill=true; frame.viewportPanel.repaint(); frame.updateStatusBar(); }));
        actions.add(new AppAction("view.solid.wire.overlay.off", "View: Solid Wire Overlay Off", () -> { frame.viewportPanel.renderer().style.solidWireOverlay = com.threedjava.render.RenderStyle.SolidWireOverlay.OFF; frame.viewportPanel.repaint(); frame.updateStatusBar(); }));
        actions.add(new AppAction("view.solid.wire.overlay.light", "View: Solid Wire Overlay Light", () -> { frame.viewportPanel.renderer().style.solidWireOverlay = com.threedjava.render.RenderStyle.SolidWireOverlay.LIGHT; frame.viewportPanel.repaint(); frame.updateStatusBar(); }));
        actions.add(new AppAction("view.toggle.origins", "View: Toggle Origins", () -> { frame.viewportPanel.renderer().style.showOrigins = !frame.viewportPanel.renderer().style.showOrigins; frame.viewportPanel.repaint(); }));
        actions.add(new AppAction("view.toggle.face.orientation", "View: Toggle Face Orientation", () -> { frame.viewportPanel.renderer().style.faceOrientation = !frame.viewportPanel.renderer().style.faceOrientation; frame.viewportPanel.repaint(); }));
        actions.add(new AppAction("view.toggle.normals", "View: Toggle Normals", () -> { frame.viewportPanel.renderer().style.showNormals = !frame.viewportPanel.renderer().style.showNormals; frame.viewportPanel.repaint(); }));
        actions.add(new AppAction("transform.orientation.global", "Transform: Orientation Global", () -> { frame.scene.setOrientation(com.threedjava.scene.TransformOrientation.GLOBAL); frame.updateStatusBar(); }));
        actions.add(new AppAction("transform.orientation.local", "Transform: Orientation Local", () -> { frame.scene.setOrientation(com.threedjava.scene.TransformOrientation.LOCAL); frame.updateStatusBar(); }));
        actions.add(new AppAction("transform.pivot.cursor", "Transform: Pivot Cursor", () -> { frame.scene.setPivot(com.threedjava.scene.Pivot.CURSOR); frame.updateStatusBar(); }));
        actions.add(new AppAction("transform.pivot.selection.center", "Transform: Pivot Selection Center", () -> { frame.scene.setPivot(com.threedjava.scene.Pivot.SELECTION_CENTER); frame.updateStatusBar(); }));
        actions.add(new AppAction("transform.toggle.proportional.edit", "Transform: Toggle Proportional Edit", () -> { frame.scene.setProportionalEdit(!frame.scene.proportionalEdit()); frame.updateStatusBar(); frame.viewportPanel.repaint(); }));
        actions.add(new AppAction("transform.proportional.radius", "Transform: Proportional Radius...", () -> { String v = JOptionPane.showInputDialog(frame, "Proportional radius:", String.valueOf(frame.scene.proportionalRadius())); if(v!=null){ try{ frame.scene.setProportionalRadius(Double.parseDouble(v.trim())); frame.updateStatusBar(); } catch(Exception ignored){} } }));
        actions.add(new AppAction("animation.add.marker", "Animation: Add Marker", () -> { String n = JOptionPane.showInputDialog(frame, "Marker name:", "Marker"); if(n!=null){ frame.timelinePanel.animation.addMarker(frame.timelinePanel.animation.currentFrame, n.trim().isEmpty()?"Marker":n.trim()); frame.timelinePanel.syncUi(); } }));
        actions.add(new AppAction("animation.interpolation.linear", "Animation: Interpolation Linear", () -> { frame.timelinePanel.animation.interpolation = com.threedjava.animation.Interpolation.LINEAR; frame.timelinePanel.syncUi(); }));
        actions.add(new AppAction("animation.interpolation.ease.in.out", "Animation: Interpolation Ease In Out", () -> { frame.timelinePanel.animation.interpolation = com.threedjava.animation.Interpolation.EASE_IN_OUT; frame.timelinePanel.syncUi(); }));
        actions.add(new AppAction("render.current.frame.png", "Render: Current Frame PNG", frame::renderCurrentFramePng));
        actions.add(new AppAction("render.png.sequence", "Render: PNG Sequence", frame::renderPngSequence));
        actions.add(new AppAction("render.mp4", "Render: MP4", frame::renderMp4));
        actions.add(new AppAction("file.save.scene", "File: Save Scene", frame::saveScene));
        actions.add(new AppAction("file.open.scene", "File: Open Scene", frame::openScene));
        actions.add(new AppAction("edit.undo", "Edit: Undo", () -> { frame.commandStack.undo(); frame.refreshOutliner(); frame.viewportPanel.repaint(); frame.refreshProps(); frame.updateStatusBar(); }));
        actions.add(new AppAction("edit.redo", "Edit: Redo", () -> { frame.commandStack.redo(); frame.refreshOutliner(); frame.viewportPanel.repaint(); frame.refreshProps(); frame.updateStatusBar(); }));
        actions.add(new AppAction("edit.repeat.last", "Edit: Repeat Last Action", frame::repeatLastAction));
        actions.add(new AppAction("edit.adjust.last", "Edit: Adjust Last Action...", frame::adjustLastAction));
        actions.add(new AppAction("help.list.action.ids", "Help: List Action IDs", frame::showActionIdsDialog));
        actions.add(new AppAction("help.run.action.by.id", "Help: Run Action by ID...", frame::promptRunActionById));
        actions.add(new AppAction("object.hide.selected", "Object: Hide Selected", frame::hideSelected));
        actions.add(new AppAction("object.hide.unselected", "Object: Hide Unselected", frame::hideUnselected));
        actions.add(new AppAction("object.unhide.all", "Object: Unhide All", frame::unhideAll));
        actions.add(new AppAction("select.all", "Select: All", () -> { frame.selectAllContext(); frame.viewportPanel.repaint(); frame.refreshOutliner(); }));
        actions.add(new AppAction("select.invert", "Select: Invert", () -> { frame.invertSelectionContext(); frame.viewportPanel.repaint(); frame.refreshOutliner(); }));
        actions.add(new AppAction("select.clear", "Select: Clear", () -> { frame.clearSelectionContext(); frame.viewportPanel.repaint(); frame.refreshOutliner(); }));
        actions.add(new AppAction("view.toggle.snap", "View: Toggle Snap", () -> { frame.viewportPanel.toggleSnap(); frame.updateStatusBar(); }));
        actions.add(new AppAction("view.set.snap.grid", "View: Set Snap Grid...", () -> { String v = JOptionPane.showInputDialog(frame, "Snap grid:", String.valueOf(frame.viewportPanel.snapGrid())); if(v!=null){ try{ frame.viewportPanel.setSnapGrid(Double.parseDouble(v.trim())); frame.updateStatusBar(); } catch(Exception ignored){} } }));
        actions.add(new AppAction("frame.scene.frame.all", "Scene: Frame All", () -> { frame.viewportPanel.frameAll(); }));
        return actions;
    }


}
