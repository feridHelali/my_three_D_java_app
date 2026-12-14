package com.threedjava.app;

import com.threedjava.io.ObjExporter;
import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

import javax.swing.*;
import java.io.File;

/** S39.1c: extracted import/export/scene IO actions (no behavior change). */
final class ImportExportController {
    private final MainFrame frame;
    ImportExportController(MainFrame frame) { this.frame = frame; }

    void applyLoadedScene(Scene loaded) {
        frame.scene.clear();
        for (SceneObject o : loaded.objects()) frame.scene.add(o);
        frame.scene.camera().target = loaded.camera().target;
        frame.scene.camera().distance = loaded.camera().distance;
        frame.scene.camera().yaw = loaded.camera().yaw;
        frame.scene.camera().pitch = loaded.camera().pitch;
        frame.scene.camera().orthographic = loaded.camera().orthographic;
        frame.scene.camera().orthoScale = loaded.camera().orthoScale;
        frame.scene.setProportionalEdit(loaded.proportionalEdit());
        frame.scene.setProportionalRadius(loaded.proportionalRadius());
        frame.scene.setAutoKey(loaded.autoKey());
        frame.solarBodies.clear();
        if (frame.atoms != null) frame.atoms.clear();
        SceneObject sel = null;
        for (SceneObject o : frame.scene.objects()) if (o.selected) { sel = o; break; }
        if (sel != null) frame.scene.setActive(sel);
        else if (!frame.scene.objects().isEmpty()) { frame.scene.setActive(frame.scene.objects().get(0)); frame.scene.objects().get(0).selected = true; }
        frame.refreshOutliner(); frame.timelinePanel.syncUi(); frame.timelinePanel.onFrame.run(); frame.viewportPanel.repaint();
    }

    void openScene() {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        try {
            final java.nio.file.Path path = chooser.getSelectedFile().toPath();
            frame.executeStateCommand("Open Scene", () -> {
                try {
                    Scene loaded = com.threedjava.io.SceneIO.load(path, frame.timelinePanel.animation);
                    applyLoadedScene(loaded);
                } catch (Exception e) { throw new RuntimeException(e); }
            });
            frame.updateStatusBar();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(frame, "Open failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    void saveScene() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("scene.tdj"));
        if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        try {
            com.threedjava.io.SceneIO.save(frame.scene, frame.timelinePanel.animation, chooser.getSelectedFile().toPath());
            JOptionPane.showMessageDialog(frame, "Saved:\n" + chooser.getSelectedFile());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(frame, "Save failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    void importObj() {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        try {
            java.nio.file.Path p = chooser.getSelectedFile().toPath();
            com.threedjava.mesh.Mesh mesh = com.threedjava.io.ObjImporter.importMesh(p);
            String name = chooser.getSelectedFile().getName().replaceFirst("\\.[^.]+$", "");
            final String objName = name.isEmpty() ? "ImportedOBJ" : name;
            java.nio.file.Path mtl = p.resolveSibling(name + ".mtl");
            com.threedjava.io.MtlImporter.MaterialData md = com.threedjava.io.MtlImporter.readFirst(mtl);
            java.awt.image.BufferedImage tex = null; String texPath = null;
            if (md.mapKd != null) {
                java.nio.file.Path tp = java.nio.file.Path.of(md.mapKd);
                if (!tp.isAbsolute()) tp = p.getParent() == null ? tp : p.getParent().resolve(md.mapKd);
                if (java.nio.file.Files.exists(tp)) { texPath = tp.toString(); tex = javax.imageio.ImageIO.read(tp.toFile()); }
            }
            final java.awt.image.BufferedImage ftex = tex; final String ftexPath = texPath;
            frame.executeStateCommand("Import OBJ", () -> {
                SceneObject o = frame.scene.addMesh(objName, mesh.copy());
                o.material.albedo = md.kd;
                if (ftex != null) { o.material.texturePath = ftexPath; o.material.texture = ftex; }
            });
            SceneObject last = frame.scene.objects().isEmpty() ? null : frame.scene.objects().get(frame.scene.objects().size()-1);
            if (last != null) { frame.scene.clearSelection(); last.selected = true; frame.scene.setActive(last); }
            frame.scene.frameAll();
            frame.refreshOutliner(); frame.viewportPanel.repaint();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(frame, "Import failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    void importStl() {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        try {
            com.threedjava.mesh.Mesh mesh = com.threedjava.io.StlImporter.importAscii(chooser.getSelectedFile().toPath());
            String name = chooser.getSelectedFile().getName().replaceFirst("\\.[^.]+$", "");
            final String stlName = name.isEmpty() ? "ImportedSTL" : name;
            frame.executeStateCommand("Import STL", () -> frame.scene.addMesh(stlName, mesh.copy()));
            SceneObject last = frame.scene.objects().isEmpty() ? null : frame.scene.objects().get(frame.scene.objects().size()-1);
            if (last != null) { frame.scene.clearSelection(); last.selected = true; frame.scene.setActive(last); }
            frame.scene.frameAll();
            frame.refreshOutliner(); frame.viewportPanel.repaint();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(frame, "Import failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    void importGltf() {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        try {
            String name = chooser.getSelectedFile().getName().replaceFirst("\\.[^.]+$", "");
            com.threedjava.io.GltfImporter.ImportResult imported = com.threedjava.io.GltfImporter.importSceneWithAnimation(
                    chooser.getSelectedFile().toPath(), name.isEmpty() ? "ImportedGLTF" : name);
            frame.executeStateCommand("Import glTF", () -> {
                for (SceneObject o : imported.scene.objects()) {
                    SceneObject c = frame.scene.addMesh(o.name, o.mesh.copy());
                    c.transform.copyFrom(o.transform);
                    c.material = o.material; c.visible=o.visible; c.smoothShading=o.smoothShading;
                    c.setParent(null);
                }
                // reapply parent links by name mapping (importer already set parents in imported scene)
                java.util.Map<String, SceneObject> byName = new java.util.HashMap<>();
                for (SceneObject o : frame.scene.objects()) byName.put(o.name, o);
                for (SceneObject o : imported.scene.objects()) {
                    if (o.parent == null) continue;
                    SceneObject child = byName.get(o.name);
                    SceneObject parent = byName.get(o.parent.name);
                    if (child != null && parent != null && child != parent) child.setParent(parent, false);
                }
                if (imported.animation != null) {
                    for (java.util.Map.Entry<String, java.util.List<com.threedjava.animation.Keyframe>> en : imported.animation.tracks().entrySet()) {
                        for (com.threedjava.animation.Keyframe k : en.getValue()) {
                            frame.timelinePanel.animation.insertKeyframe(en.getKey(), k.frame, k.transform);
                        }
                    }
                    frame.timelinePanel.animation.frameCount = Math.max(frame.timelinePanel.animation.frameCount, imported.animation.frameCount);
                    frame.timelinePanel.animation.fps = imported.animation.fps > 0 ? imported.animation.fps : frame.timelinePanel.animation.fps;
                    frame.timelinePanel.animation.currentFrame = 0;
                    frame.timelinePanel.syncUi();
                    frame.timelinePanel.onFrame.run();
                }
            });
            SceneObject last = frame.scene.objects().isEmpty() ? null : frame.scene.objects().get(frame.scene.objects().size()-1);
            if (last != null) { frame.scene.clearSelection(); last.selected = true; frame.scene.setActive(last); }
            frame.scene.frameAll();
            frame.refreshOutliner(); frame.viewportPanel.repaint();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(frame, "Import failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    void exportObj() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("mesh.obj"));
        if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        try {
            ObjExporter.export(frame.scene, chooser.getSelectedFile().toPath());
            JOptionPane.showMessageDialog(frame, "Exported OBJ:\n" + chooser.getSelectedFile());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(frame, "Export failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    void exportGltf() {
        SceneObject o = frame.scene.active();
        if (o == null) { JOptionPane.showMessageDialog(frame, "No active object"); return; }
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(o.name + ".gltf"));
        if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        try {
            com.threedjava.io.GltfExporter.export(o.mesh, chooser.getSelectedFile().toPath(), o.name);
            JOptionPane.showMessageDialog(frame, "Exported glTF:\n" + chooser.getSelectedFile());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(frame, "Export failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    void exportGltfScene() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("scene.gltf"));
        if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        try {
            java.nio.file.Path out = chooser.getSelectedFile().toPath();
            if (!out.toString().toLowerCase().endsWith(".gltf")) out = out.resolveSibling(out.getFileName().toString() + ".gltf");
            com.threedjava.io.GltfExporter.exportScene(frame.scene, out, "scene", frame.timelinePanel.animation);
            int tracks = frame.timelinePanel.animation == null ? 0 : frame.timelinePanel.animation.tracks().size();
            JOptionPane.showMessageDialog(frame, "Exported glTF scene (" + tracks + " animation track(s)):\n" + out);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(frame, "Export failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    void exportGlbScene() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("scene.glb"));
        if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        try {
            java.nio.file.Path out = chooser.getSelectedFile().toPath();
            if (!out.toString().toLowerCase().endsWith(".glb")) out = out.resolveSibling(out.getFileName().toString() + ".glb");
            com.threedjava.io.GltfExporter.exportSceneGlb(frame.scene, out, "scene", frame.timelinePanel.animation);
            int tracks = frame.timelinePanel.animation == null ? 0 : frame.timelinePanel.animation.tracks().size();
            JOptionPane.showMessageDialog(frame, "Exported GLB scene (" + tracks + " animation track(s)):\n" + out);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(frame, "Export failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    void exportStl() {
        SceneObject o = frame.scene.active();
        if (o == null) { JOptionPane.showMessageDialog(frame, "No active object"); return; }
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(o.name + ".stl"));
        if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        try {
            com.threedjava.io.StlExporter.export(o.mesh, chooser.getSelectedFile().toPath(), o.name);
            JOptionPane.showMessageDialog(frame, "Exported STL:\n" + chooser.getSelectedFile());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(frame, "Export failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
