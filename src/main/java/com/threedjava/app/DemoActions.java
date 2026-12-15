package com.threedjava.app;

import com.threedjava.scene.SceneObject;

/** S44.3b: extracted demo scene actions (no behavior change). */
final class DemoActions {
    private final MainFrame frame;
    DemoActions(MainFrame frame) { this.frame = frame; }

    void addTwoAtoms() {
        final byte[] before = frame.snapshotState();
        frame.commandStack.execute(new com.threedjava.edit.Command() {
            public void execute() {
                frame.scene.clear();
                frame.timelinePanel.animation.clear();
                frame.atoms = com.threedjava.animation.Atom.twoAtoms(frame.scene);   // 2 atoms; 12 electrons each
                frame.solarBodies = new java.util.ArrayList<>();
                for (SceneObject o : frame.scene.objects()) { o.visible = true; o.mesh.rebuild(); }
                frame.scene.clearSelection();
                if (!frame.scene.objects().isEmpty()) frame.scene.objects().get(0).selected = true;
                frame.scene.frameAll();
                frame.timelinePanel.onFrame = () -> {
                    int f = frame.timelinePanel.animation.currentFrame;
                    for (com.threedjava.animation.Atom a : frame.atoms) a.applyFrame(f);
                    if (!frame.solarBodies.isEmpty()) com.threedjava.demo.SolarSystemDemo.applyFrame(frame.solarBodies, f, frame.timelinePanel.animation.frameCount);
                    frame.viewportPanel.repaint();
                };
                frame.refreshOutliner(); frame.timelinePanel.syncUi(); frame.viewportPanel.repaint();
                frame.setTitle("three_d_java — two atoms + animated electrons (" + frame.scene.objects().size() + " objects)");
            }
            public void undo() {
                frame.restoreState(before);
                frame.atoms = new java.util.ArrayList<>();
                frame.solarBodies = new java.util.ArrayList<>();
                frame.timelinePanel.onFrame = () -> { int f = frame.timelinePanel.animation.currentFrame; if (!frame.solarBodies.isEmpty()) com.threedjava.demo.SolarSystemDemo.applyFrame(frame.solarBodies, f, frame.timelinePanel.animation.frameCount); for (com.threedjava.animation.Atom a : frame.atoms) a.applyFrame(f); frame.viewportPanel.repaint(); };
                frame.timelinePanel.syncUi(); frame.refreshOutliner(); frame.viewportPanel.repaint();
            }
            public String name(){ return "Add Two Atoms"; }
        });
    }

    void bakeSolarSystemKeyframes() {
        if (frame.solarBodies.isEmpty()) { javax.swing.JOptionPane.showMessageDialog(frame, "No solar system demo loaded."); return; }
        final int frames = frame.timelinePanel.animation.frameCount;
        final int step = Math.max(1, frames / 120); // reasonable density
        frame.executeStateCommand("Bake Solar System", () -> {
            for (int f = 0; f <= frames; f += step) {
                com.threedjava.demo.SolarSystemDemo.applyFrame(frame.solarBodies, f, frames);
                for (com.threedjava.demo.SolarSystemDemo.Body b : frame.solarBodies) {
                    if (b.object != null) frame.timelinePanel.animation.insertKeyframe(b.object.name, f, b.object.transform);
                }
            }
            com.threedjava.demo.SolarSystemDemo.applyFrame(frame.solarBodies, frame.timelinePanel.animation.currentFrame, frames);
        });
        frame.timelinePanel.syncUi();
        javax.swing.JOptionPane.showMessageDialog(frame, "Baked solar system to keyframes (step " + step + ").");
    }

    void toggleOrbitLines() {
        boolean anyVisible = false;
        for (SceneObject o : frame.scene.objects()) if (o.name.endsWith("_Orbit")) { anyVisible = anyVisible || o.visible; }
        boolean newVis = !anyVisible;
        for (SceneObject o : frame.scene.objects()) if (o.name.endsWith("_Orbit")) o.visible = newVis;
        frame.refreshOutliner();
    }

    void addSolarSystemDemo() {
        final byte[] before = frame.snapshotState();
        frame.commandStack.execute(new com.threedjava.edit.Command() {
            public void execute() {
                frame.scene.clear();
                frame.atoms = new java.util.ArrayList<>();
                frame.timelinePanel.animation.clear();
                int frames = Math.max(1, frame.timelinePanel.animation.frameCount);
                frame.solarBodies = com.threedjava.demo.SolarSystemDemo.create(frame.scene, frames, true);
                frame.scene.frameAll();
                frame.timelinePanel.onFrame = () -> {
                    int f = frame.timelinePanel.animation.currentFrame;
                    if (!frame.solarBodies.isEmpty()) com.threedjava.demo.SolarSystemDemo.applyFrame(frame.solarBodies, f, frame.timelinePanel.animation.frameCount);
                    for (com.threedjava.animation.Atom a : frame.atoms) a.applyFrame(f);
                    frame.viewportPanel.repaint();
                };
                frame.timelinePanel.animation.currentFrame = 0;
                com.threedjava.demo.SolarSystemDemo.applyFrame(frame.solarBodies, 0, frames);
                frame.viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.SOLID;
                frame.viewportPanel.renderer().style.flatFill = true;
                frame.scene.camera().target = new com.threedjava.math.Vec3(0,0,0);
                frame.scene.camera().distance = 40;
                frame.scene.camera().yaw = 35;
                frame.scene.camera().pitch = 55;
                frame.viewportPanel.renderer().lights.clear();
                frame.viewportPanel.renderer().lights.add(com.threedjava.rendering.Light.directional(new com.threedjava.math.Vec3(-0.3,-0.5,-0.8), new com.threedjava.math.Vec3(1.0,0.95,0.85), 1.1));
                frame.viewportPanel.renderer().lights.add(com.threedjava.rendering.Light.ambient(new com.threedjava.math.Vec3(1,1,1), 0.35));
                frame.refreshOutliner(); frame.timelinePanel.syncUi(); frame.viewportPanel.repaint();
                frame.setTitle("three_d_java — solar system demo (" + frame.scene.objects().size() + " objects)");
            }
            public void undo() {
                frame.restoreState(before);
                frame.atoms = new java.util.ArrayList<>();
                frame.solarBodies = new java.util.ArrayList<>();
                frame.timelinePanel.onFrame = () -> { int f = frame.timelinePanel.animation.currentFrame; if (!frame.solarBodies.isEmpty()) com.threedjava.demo.SolarSystemDemo.applyFrame(frame.solarBodies, f, frame.timelinePanel.animation.frameCount); for (com.threedjava.animation.Atom a : frame.atoms) a.applyFrame(f); frame.viewportPanel.repaint(); };
                frame.timelinePanel.syncUi(); frame.refreshOutliner(); frame.viewportPanel.repaint();
            }
            public String name(){ return "Add Solar System"; }
        });
    }
}
