package com.threedjava.app;

import com.threedjava.scene.SceneObject;

/** S45.3a: extracted properties-panel refresh/apply logic (no behavior change). */
final class PropertiesController {
    private final MainFrame frame;
    PropertiesController(MainFrame frame) { this.frame = frame; }

    void refreshProps() {
        SceneObject o = frame.scene.active();
        if (o == null) { frame.propName.setText("Name: -"); frame.propParent.setText("Parent: -"); frame.propTransform.setText("Transform: -"); frame.propPX.setText(""); frame.propPY.setText(""); frame.propPZ.setText(""); frame.propRX.setText(""); frame.propRY.setText(""); frame.propRZ.setText(""); frame.propSX.setText(""); frame.propSY.setText(""); frame.propSZ.setText(""); frame.propVerts.setText("Verts: -"); frame.propMat.setText("Material: -"); frame.propTex.setText("Texture: -"); frame.propShade.setText("Shading: -"); frame.propMods.setText("Modifiers: -"); frame.refreshModifierList.run(); return; }
        frame.propName.setText("Name: " + o.name + "  (#" + o.id + ")");
        frame.propParent.setText("Parent: " + (o.parent == null ? "(none)" : o.parent.name) + "  |  Children: " + o.children.size());
        frame.propTransform.setText(String.format(java.util.Locale.ROOT,
                "Loc: %.2f %.2f %.2f  Rot: %.2f %.2f %.2f  Scl: %.2f %.2f %.2f",
                o.transform.position.x, o.transform.position.y, o.transform.position.z,
                o.transform.rotation.x, o.transform.rotation.y, o.transform.rotation.z,
                o.transform.scale.x, o.transform.scale.y, o.transform.scale.z));
        java.util.function.DoubleFunction<String> fmt = v -> String.format(java.util.Locale.ROOT, "%.4f", v);
        if (!frame.propPX.isFocusOwner()) frame.propPX.setText(fmt.apply(o.transform.position.x));
        if (!frame.propPY.isFocusOwner()) frame.propPY.setText(fmt.apply(o.transform.position.y));
        if (!frame.propPZ.isFocusOwner()) frame.propPZ.setText(fmt.apply(o.transform.position.z));
        if (!frame.propRX.isFocusOwner()) frame.propRX.setText(fmt.apply(o.transform.rotation.x));
        if (!frame.propRY.isFocusOwner()) frame.propRY.setText(fmt.apply(o.transform.rotation.y));
        if (!frame.propRZ.isFocusOwner()) frame.propRZ.setText(fmt.apply(o.transform.rotation.z));
        if (!frame.propSX.isFocusOwner()) frame.propSX.setText(fmt.apply(o.transform.scale.x));
        if (!frame.propSY.isFocusOwner()) frame.propSY.setText(fmt.apply(o.transform.scale.y));
        if (!frame.propSZ.isFocusOwner()) frame.propSZ.setText(fmt.apply(o.transform.scale.z));
        String empty = (o.mesh.vertexCount() == 0 && o.mesh.faceCount() == 0) ? " (Empty)" : "";
        frame.propVerts.setText("V:" + o.mesh.vertexCount() + " E:" + o.mesh.edgeCount() + " F:" + o.mesh.faceCount() + empty);
        com.threedjava.math.Vec3 a = o.material.albedo;
        frame.propMat.setText(String.format("Material RGB: %.2f %.2f %.2f  M:%.2f R:%.2f", a.x, a.y, a.z, o.material.metallic, o.material.roughness));
        frame.propTex.setText("Texture: " + (o.material.texturePath == null ? "(none)" : o.material.texturePath));
        frame.propShade.setText("Shading: " + (o.smoothShading ? "Smooth" : "Flat") + "  Visible: " + o.visible + "  Wire: " + o.showWire);
        StringBuilder mods = new StringBuilder("Modifiers: ");
        if (o.modifiers.isEmpty()) mods.append("(none)");
        else for (int i=0;i<o.modifiers.size();i++) { if(i>0) mods.append(", "); mods.append(o.modifiers.get(i).name()); }
        int keyCount = 0;
        java.util.List<com.threedjava.animation.Keyframe> track = frame.timelinePanel.animation.tracks().get(o.name);
        if (track != null) keyCount = track.size();
        frame.propMods.setText(mods.toString() + "  |  Keys: " + keyCount);
        frame.refreshModifierList.run();
    }

    void applyTransformFromProps() {
        SceneObject o = frame.scene.active(); if (o == null) return;
        try {
            final com.threedjava.scene.Transform before = o.transform.copy();
            final com.threedjava.scene.Transform after = o.transform.copy();
            after.position = new com.threedjava.math.Vec3(Double.parseDouble(frame.propPX.getText()), Double.parseDouble(frame.propPY.getText()), Double.parseDouble(frame.propPZ.getText()));
            after.rotation = new com.threedjava.math.Vec3(Double.parseDouble(frame.propRX.getText()), Double.parseDouble(frame.propRY.getText()), Double.parseDouble(frame.propRZ.getText()));
            after.scale = new com.threedjava.math.Vec3(Double.parseDouble(frame.propSX.getText()), Double.parseDouble(frame.propSY.getText()), Double.parseDouble(frame.propSZ.getText()));
            frame.executeTransformCommand(o, before, after, "Set Transform");
        } catch (Exception ex) {
            javax.swing.JOptionPane.showMessageDialog(frame, "Invalid transform values: " + ex.getMessage());
        }
    }

    void setTransformDialog() {
        SceneObject o = frame.scene.active(); if (o == null) return;
        java.util.function.DoubleFunction<String> fmt = v -> String.format(java.util.Locale.ROOT, "%.4f", v);
        javax.swing.JTextField px = new javax.swing.JTextField(fmt.apply(o.transform.position.x));
        javax.swing.JTextField py = new javax.swing.JTextField(fmt.apply(o.transform.position.y));
        javax.swing.JTextField pz = new javax.swing.JTextField(fmt.apply(o.transform.position.z));
        javax.swing.JTextField rx = new javax.swing.JTextField(fmt.apply(o.transform.rotation.x));
        javax.swing.JTextField ry = new javax.swing.JTextField(fmt.apply(o.transform.rotation.y));
        javax.swing.JTextField rz = new javax.swing.JTextField(fmt.apply(o.transform.rotation.z));
        javax.swing.JTextField sx = new javax.swing.JTextField(fmt.apply(o.transform.scale.x));
        javax.swing.JTextField sy = new javax.swing.JTextField(fmt.apply(o.transform.scale.y));
        javax.swing.JTextField sz = new javax.swing.JTextField(fmt.apply(o.transform.scale.z));
        Object[] msg = {"Pos X",px,"Pos Y",py,"Pos Z",pz,"Rot X (rad)",rx,"Rot Y (rad)",ry,"Rot Z (rad)",rz,"Scale X",sx,"Scale Y",sy,"Scale Z",sz};
        if (javax.swing.JOptionPane.showConfirmDialog(frame, msg, "Set Transform", javax.swing.JOptionPane.OK_CANCEL_OPTION) != javax.swing.JOptionPane.OK_OPTION) return;
        try {
            final com.threedjava.scene.Transform before = o.transform.copy();
            final com.threedjava.scene.Transform after = o.transform.copy();
            after.position = new com.threedjava.math.Vec3(Double.parseDouble(px.getText()),Double.parseDouble(py.getText()),Double.parseDouble(pz.getText()));
            after.rotation = new com.threedjava.math.Vec3(Double.parseDouble(rx.getText()),Double.parseDouble(ry.getText()),Double.parseDouble(rz.getText()));
            after.scale = new com.threedjava.math.Vec3(Double.parseDouble(sx.getText()),Double.parseDouble(sy.getText()),Double.parseDouble(sz.getText()));
            frame.executeTransformCommand(o, before, after, "Set Transform");
        } catch (Exception ignored) {}
    }
}
