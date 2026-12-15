package com.threedjava.app;

import com.threedjava.scene.SceneObject;

import javax.swing.*;
import java.util.ArrayList;
import java.util.List;

/** S39.1d: extracted object scene commands (no behavior change). */
final class ObjectCommands {
    private final MainFrame frame;
    ObjectCommands(MainFrame frame) { this.frame = frame; }

    void hideSelected() {
        List<SceneObject> targets = new ArrayList<>(frame.scene.selectedObjects());
        if (targets.isEmpty()) return;
        frame.commandStack.execute(new com.threedjava.edit.Command() {
            public String name(){ return "Hide"; }
            public void execute(){ for (SceneObject o: targets) o.visible=false; frame.refreshOutliner(); frame.viewportPanel.repaint(); }
            public void undo(){ for (SceneObject o: targets) o.visible=true; frame.refreshOutliner(); frame.viewportPanel.repaint(); }
        });
    }

    void hideUnselected() {
        List<SceneObject> targets = new ArrayList<>();
        for (SceneObject o : frame.scene.objects()) if (!o.selected) targets.add(o);
        if (targets.isEmpty()) return;
        frame.commandStack.execute(new com.threedjava.edit.Command() {
            public String name(){ return "Hide Unselected"; }
            public void execute(){ for (SceneObject o: targets) o.visible=false; frame.refreshOutliner(); frame.viewportPanel.repaint(); }
            public void undo(){ for (SceneObject o: targets) o.visible=true; frame.refreshOutliner(); frame.viewportPanel.repaint(); }
        });
    }

    void unhideAll() {
        List<SceneObject> targets = new ArrayList<>();
        for (SceneObject o : frame.scene.objects()) if (!o.visible) targets.add(o);
        if (targets.isEmpty()) return;
        frame.commandStack.execute(new com.threedjava.edit.Command() {
            public String name(){ return "Unhide All"; }
            public void execute(){ for (SceneObject o: targets) o.visible=true; frame.refreshOutliner(); frame.viewportPanel.repaint(); }
            public void undo(){ for (SceneObject o: targets) o.visible=false; frame.refreshOutliner(); frame.viewportPanel.repaint(); }
        });
    }

    void renameSelected() {
        SceneObject o = frame.scene.active();
        if (o == null) return;
        String name = JOptionPane.showInputDialog(frame, "Rename object:", o.name);
        if (name == null) return;
        final String newName = name.trim();
        if (newName.isEmpty() || newName.equals(o.name)) return;
        final String oldName = o.name;
        frame.commandStack.execute(new com.threedjava.edit.Command() {
            public String name(){ return "Rename"; }
            public void execute(){ renameObject(o, oldName, newName); }
            public void undo(){ renameObject(o, newName, oldName); }
        });
    }

    void renameObject(SceneObject o, String from, String to) {
        if (frame.timelinePanel.animation.tracks().containsKey(from)) {
            java.util.List<com.threedjava.animation.Keyframe> ks = frame.timelinePanel.animation.tracks().remove(from);
            frame.timelinePanel.animation.tracks().put(to, ks);
        }
        o.name = to;
        frame.refreshOutliner(); frame.viewportPanel.repaint();
    }

    void duplicateSelected() {
        SceneObject obj = frame.scene.active();
        if (obj == null) return;
        frame.viewportPanel.execute(new com.threedjava.edit.DuplicateObjectCommand(frame.scene, obj, frame.timelinePanel.animation));
        // Blender-like: immediately enter Grab so user can place the duplicate
        frame.viewportPanel.activateTransformTool(com.threedjava.edit.TransformSession.Mode.GRAB);
        frame.refreshOutliner();
        frame.viewportPanel.requestFocusInWindow();
    }
}
