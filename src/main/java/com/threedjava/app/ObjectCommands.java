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
    void joinSelected() {
        java.util.List<SceneObject> sel = frame.scene.selectedObjects();
        if (sel.size() < 2) return;
        SceneObject target = frame.scene.active() != null && sel.contains(frame.scene.active()) ? frame.scene.active() : sel.get(0);
        // bake transforms into meshes then merge
        com.threedjava.mesh.Mesh merged = new com.threedjava.mesh.Mesh();
        java.util.List<SceneObject> others = new java.util.ArrayList<>();
        for (SceneObject o : sel) {
            com.threedjava.mesh.Mesh copy = o.mesh.copy();
            com.threedjava.mesh.MeshOps.applyTransform(copy, o.modelMatrix());
            com.threedjava.mesh.MeshOps.merge(merged, copy);
            if (o != target) others.add(o);
        }
        // simple non-undoable compound (apply via command)
        final com.threedjava.mesh.Mesh before = target.mesh.copy();
        final com.threedjava.math.Vec3 posBefore = target.transform.position;
        final com.threedjava.math.Vec3 rotBefore = target.transform.rotation;
        final com.threedjava.math.Vec3 sclBefore = target.transform.scale;
        final com.threedjava.mesh.Mesh after = merged.copy();
        frame.commandStack.execute(new com.threedjava.edit.Command() {
            private boolean first = true;
            @Override public void execute() {
                if (first) { first = false;
                    target.mesh = after.copy();
                    target.transform.position = new com.threedjava.math.Vec3(0,0,0);
                    target.transform.rotation = new com.threedjava.math.Vec3(0,0,0);
                    target.transform.scale = new com.threedjava.math.Vec3(1,1,1);
                    for (SceneObject o : others) frame.scene.remove(o);
                    return;
                }
                target.mesh = after.copy();
                target.transform.position = new com.threedjava.math.Vec3(0,0,0);
                target.transform.rotation = new com.threedjava.math.Vec3(0,0,0);
                target.transform.scale = new com.threedjava.math.Vec3(1,1,1);
                for (SceneObject o : others) if (frame.scene.objects().contains(o)) frame.scene.remove(o);
                frame.refreshOutliner(); frame.viewportPanel.repaint();
            }
            @Override public void undo() {
                target.mesh = before.copy();
                target.transform.position = posBefore; target.transform.rotation = rotBefore; target.transform.scale = sclBefore;
                for (SceneObject o : others) if (!frame.scene.objects().contains(o)) frame.scene.add(o);
                frame.refreshOutliner(); frame.viewportPanel.repaint();
            }
            @Override public String name() { return "Join"; }
        });
        frame.refreshOutliner(); frame.viewportPanel.repaint();
    }

    void separateLooseParts() {
        SceneObject obj = frame.scene.active();
        if (obj == null) return;
        final com.threedjava.mesh.Mesh before = obj.mesh.copy();
        java.util.List<com.threedjava.mesh.Mesh> parts = com.threedjava.mesh.MeshOps.separateLooseParts(obj.mesh.copy());
        if (parts.size() <= 1) return;
        final java.util.List<com.threedjava.mesh.Mesh> finalParts = parts;
        final java.util.List<SceneObject> added = new java.util.ArrayList<>();
        frame.commandStack.execute(new com.threedjava.edit.Command() {
            @Override public void execute() {
                obj.mesh = finalParts.get(0).copy(); obj.mesh.rebuild();
                if (added.isEmpty()) {
                    for (int i=1;i<finalParts.size();i++) added.add(frame.scene.addMesh(obj.name + "_part" + i, finalParts.get(i).copy()));
                } else {
                    for (SceneObject o : added) if (!frame.scene.objects().contains(o)) frame.scene.add(o);
                }
                frame.refreshOutliner(); frame.viewportPanel.repaint();
            }
            @Override public void undo() {
                for (SceneObject o : added) frame.scene.remove(o);
                obj.mesh = before.copy(); obj.mesh.rebuild();
                frame.refreshOutliner(); frame.viewportPanel.repaint();
            }
            @Override public String name() { return "Separate Loose Parts"; }
        });
    }

    void separateSelected() {
        SceneObject obj = frame.scene.active();
        if (obj == null) return;
        final com.threedjava.mesh.Mesh before = obj.mesh.copy();
        com.threedjava.mesh.Mesh probe = obj.mesh.copy();
        com.threedjava.mesh.Mesh part = com.threedjava.mesh.MeshOps.separateSelectedFaces(probe);
        if (part.faceCount() == 0) return;
        final com.threedjava.mesh.Mesh afterSrc = probe.copy();
        final com.threedjava.mesh.Mesh afterPart = part.copy();
        final SceneObject[] added = new SceneObject[1];
        frame.commandStack.execute(new com.threedjava.edit.Command() {
            @Override public void execute() {
                obj.mesh = afterSrc.copy(); obj.mesh.rebuild();
                if (added[0] == null) added[0] = frame.scene.addMesh(obj.name + "_part", afterPart.copy());
                else { added[0].mesh = afterPart.copy(); if (!frame.scene.objects().contains(added[0])) frame.scene.add(added[0]); }
                frame.refreshOutliner(); frame.viewportPanel.repaint();
            }
            @Override public void undo() {
                if (added[0] != null) frame.scene.remove(added[0]);
                obj.mesh = before.copy(); obj.mesh.rebuild();
                frame.refreshOutliner(); frame.viewportPanel.repaint();
            }
            @Override public String name() { return "Separate"; }
        });
    }

    void deleteSelected() {
        SceneObject obj = frame.scene.active();
        if (obj == null) return;
        if (frame.scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            boolean hasSel = false;
            for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) if (v.selected) { hasSel = true; break; }
            if (!hasSel) for (com.threedjava.mesh.Face f : obj.mesh.faces()) if (f.selected) { hasSel = true; break; }
            if (!hasSel) for (com.threedjava.mesh.Edge e : obj.mesh.edges()) if (e.selected) { hasSel = true; break; }
            if (hasSel) {
                com.threedjava.scene.ElementMode em = frame.scene.elementMode();
                if (em == com.threedjava.scene.ElementMode.VERTEX) {
                    frame.applyMeshOp("Delete Vertices", com.threedjava.mesh.MeshOps::deleteSelectedVertices);
                } else if (em == com.threedjava.scene.ElementMode.FACE) {
                    frame.applyMeshOp("Delete Faces", com.threedjava.mesh.MeshOps::deleteSelectedFaces);
                } else {
                    // EDGE mode: remove faces touching selected edges
                    frame.applyMeshOp("Delete Edges", m -> {
                        java.util.Set<Long> edgeKeys = new java.util.HashSet<>();
                        for (com.threedjava.mesh.Edge ed : m.edges()) if (ed.selected) edgeKeys.add(((long)Math.min(ed.a,ed.b)<<32) | (long)Math.max(ed.a,ed.b));
                        boolean anyEdge = !edgeKeys.isEmpty();
                        if (!anyEdge) { com.threedjava.mesh.MeshOps.deleteSelectedFaces(m); return; }
                        java.util.List<int[]> keep = new java.util.ArrayList<>();
                        for (com.threedjava.mesh.Face f : m.faces()) {
                            boolean drop=false; int[] v=f.verts; int n=v.length;
                            for (int i=0;i<n;i++){ int a=v[i],b=v[(i+1)%n]; long k=((long)Math.min(a,b)<<32)|(long)Math.max(a,b); if(edgeKeys.contains(k)){drop=true;break;} }
                            if(!drop) keep.add(v.clone());
                        }
                        m.clearFaces(); for(int[] fv:keep) m.addFace(fv); m.rebuild();
                    });
                }
                return;
            }
        }
        java.util.List<SceneObject> targets = frame.scene.selectedObjects();
        if (targets.isEmpty() && obj != null) targets = java.util.List.of(obj);
        if (targets.isEmpty()) return;
        if (targets.size() == 1) {
            frame.viewportPanel.execute(new com.threedjava.edit.RemoveObjectCommand(frame.scene, targets.get(0)));
            return;
        }
        final java.util.List<SceneObject> toDelete = new java.util.ArrayList<>(targets);
        frame.viewportPanel.execute(new com.threedjava.edit.Command() {
            public String name(){ return "Delete Objects"; }
            public void execute(){ for (SceneObject o : toDelete) frame.scene.remove(o); frame.refreshOutliner(); }
            public void undo(){ for (SceneObject o : toDelete) if (!frame.scene.objects().contains(o)) frame.scene.add(o); frame.refreshOutliner(); }
        });
    }

    void addPrimitive(com.threedjava.mesh.PrimitiveType type) {
        String name = type.label() + "_" + (frame.scene.objects().size() + 1);
        frame.viewportPanel.execute(new com.threedjava.edit.AddPrimitiveCommand(frame.scene, type, name));
        frame.viewportPanel.frameSelected();
        frame.viewportPanel.repaint();
    }

    void showQuickAddMenu() {
        javax.swing.JPopupMenu m = new javax.swing.JPopupMenu("Add");
        for (com.threedjava.mesh.PrimitiveType t : com.threedjava.mesh.PrimitiveType.values()) {
            javax.swing.JMenuItem mi = new javax.swing.JMenuItem(t.label());
            mi.addActionListener(e -> frame.addPrimitive(t));
            m.add(mi);
        }
        m.show(frame.viewportPanel, frame.viewportPanel.getWidth()/2, frame.viewportPanel.getHeight()/2);
    }

    void addModifierToActive(java.util.function.Supplier<com.threedjava.mesh.Modifier> sup, String name) {
        SceneObject o = frame.scene.active(); if (o == null) return;
        final com.threedjava.mesh.Modifier mod = sup.get();
        frame.commandStack.execute(new com.threedjava.edit.Command() {
            public String name(){ return "Add " + name; }
            public void execute(){ o.modifiers.add(mod); frame.viewportPanel.repaint(); frame.refreshOutliner(); frame.refreshProps(); }
            public void undo(){ o.modifiers.remove(mod); frame.viewportPanel.repaint(); frame.refreshOutliner(); frame.refreshProps(); }
        });
    }

    void manageModifiers() {
        SceneObject o = frame.scene.active();
        if (o == null) return;
        if (o.modifiers.isEmpty()) { javax.swing.JOptionPane.showMessageDialog(frame, "No modifiers on " + o.name); return; }
        String[] names = new String[o.modifiers.size()];
        for (int i=0;i<o.modifiers.size();i++) names[i] = (i+1) + ". " + o.modifiers.get(i).name() + (o.modifiers.get(i).enabled()?"":" (off)");
        String sel = (String) javax.swing.JOptionPane.showInputDialog(frame, "Select modifier to toggle/remove:", "Modifiers",
                javax.swing.JOptionPane.PLAIN_MESSAGE, null, names, names[0]);
        if (sel == null) return;
        int idx = 0; try { idx = Integer.parseInt(sel.substring(0, sel.indexOf('.'))) - 1; } catch (Exception ignored) {}
        if (idx < 0 || idx >= o.modifiers.size()) return;
        String[] actions = {"Toggle Enable", "Edit Params", "Remove", "Move Up", "Move Down", "Cancel"};
        int a = javax.swing.JOptionPane.showOptionDialog(frame, "Action for " + o.modifiers.get(idx).name(), "Modifier",
                javax.swing.JOptionPane.DEFAULT_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE, null, actions, actions[0]);
        if (a == 1) {
            final byte[] before = frame.snapshotState();
            frame.editModifierParams(o.modifiers.get(idx));
            final byte[] after = frame.snapshotState();
            if (!java.util.Arrays.equals(before, after)) {
                frame.restoreState(before);
                frame.commandStack.execute(new com.threedjava.edit.Command() {
                    public void execute(){ frame.restoreState(after); }
                    public void undo(){ frame.restoreState(before); }
                    public String name(){ return "Edit Modifier"; }
                });
            }
            frame.viewportPanel.repaint(); frame.refreshOutliner(); frame.refreshProps(); return;
        }
        final byte[] before = frame.snapshotState();
        boolean changed = false;
        if (a == 0) { try { java.lang.reflect.Field f = o.modifiers.get(idx).getClass().getField("enabled"); f.setBoolean(o.modifiers.get(idx), !f.getBoolean(o.modifiers.get(idx))); changed = true; } catch (Exception ignored) {} }
        else if (a == 2) { o.modifiers.remove(idx); changed = true; }
        else if (a == 3 && idx > 0) { o.modifiers.add(idx-1, o.modifiers.remove(idx)); changed = true; }
        else if (a == 4 && idx < o.modifiers.size()-1) { o.modifiers.add(idx+1, o.modifiers.remove(idx)); changed = true; }
        if (changed) {
            final byte[] after = frame.snapshotState();
            frame.restoreState(before);
            frame.commandStack.execute(new com.threedjava.edit.Command() {
                public void execute(){ frame.restoreState(after); }
                public void undo(){ frame.restoreState(before); }
                public String name(){ return "Edit Modifier"; }
            });
        }
        frame.viewportPanel.repaint(); frame.refreshOutliner(); frame.refreshProps();
    }
    void applyTransformActive(boolean loc, boolean rot, boolean scl) {
        SceneObject o = frame.scene.active();
        if (o == null) return;
        final com.threedjava.math.Vec3 oldPos = o.transform.position;
        final com.threedjava.math.Vec3 oldRot = o.transform.rotation;
        final com.threedjava.math.Vec3 oldScale = o.transform.scale;
        final com.threedjava.mesh.Mesh before = o.mesh.copy();
        com.threedjava.edit.Command cmd = new com.threedjava.edit.Command() {
            public String name(){ return "Apply Transform"; }
            public void execute() {
                com.threedjava.math.Mat4 m = new com.threedjava.scene.Transform(
                        loc ? oldPos : com.threedjava.math.Vec3.ZERO,
                        rot ? oldRot : com.threedjava.math.Vec3.ZERO,
                        scl ? oldScale : new com.threedjava.math.Vec3(1,1,1)).toMatrix();
                for (int i=0;i<o.mesh.vertexCount();i++) {
                    com.threedjava.math.Vec3 p = m.transformPoint(o.mesh.vertex(i).position);
                    o.mesh.vertex(i).position = p;
                }
                o.mesh.rebuild();
                if (loc) o.transform.position = com.threedjava.math.Vec3.ZERO;
                if (rot) o.transform.rotation = com.threedjava.math.Vec3.ZERO;
                if (scl) o.transform.scale = new com.threedjava.math.Vec3(1,1,1);
                frame.refreshOutliner(); frame.viewportPanel.repaint();
            }
            public void undo() {
                o.mesh = before.copy();
                o.transform.position = oldPos; o.transform.rotation = oldRot; o.transform.scale = oldScale;
                o.mesh.rebuild(); frame.refreshOutliner(); frame.viewportPanel.repaint();
            }
        };
        frame.executeCommandWithAutoKey(cmd, o);
    }

    void booleanOp(com.threedjava.mesh.MeshOps.BooleanOp op) {
        SceneObject a = frame.scene.active();
        SceneObject b = null;
        for (SceneObject o : frame.scene.selectedObjects()) if (o != a) { b = o; break; }
        if (a == null || b == null) { javax.swing.JOptionPane.showMessageDialog(frame, "Select active object (A) and one other object (B)."); return; }
        final SceneObject aa=a, bb=b;
        final com.threedjava.mesh.Mesh before = a.mesh.copy();
        final com.threedjava.scene.Transform beforeT = a.transform.copy();
        frame.commandStack.execute(new com.threedjava.edit.Command() {
            public String name(){ return "Boolean " + op; }
            public void execute() {
                try {
                    com.threedjava.mesh.Mesh ma = aa.mesh.copy(); com.threedjava.mesh.MeshOps.applyTransform(ma, aa.modelMatrix());
                    com.threedjava.mesh.Mesh mb = bb.mesh.copy(); com.threedjava.mesh.MeshOps.applyTransform(mb, bb.modelMatrix());
                    com.threedjava.mesh.Mesh out = com.threedjava.mesh.MeshOps.booleanOp(ma, mb, op);
                    if (out == null || out.faceCount() == 0) {
                        javax.swing.JOptionPane.showMessageDialog(frame, "Boolean produced empty result (MVP limitation). Mesh unchanged.");
                        aa.mesh = before.copy(); aa.transform.copyFrom(beforeT); aa.mesh.rebuild();
                        frame.refreshOutliner(); frame.viewportPanel.repaint();
                        return;
                    }
                    aa.mesh = out;
                    aa.transform.position = new com.threedjava.math.Vec3(0,0,0);
                    aa.transform.rotation = new com.threedjava.math.Vec3(0,0,0);
                    aa.transform.scale = new com.threedjava.math.Vec3(1,1,1);
                    aa.mesh.rebuild();
                    frame.refreshOutliner(); frame.viewportPanel.repaint();
                } catch (Exception ex) {
                    javax.swing.JOptionPane.showMessageDialog(frame, "Boolean failed: " + ex.getMessage());
                    aa.mesh = before.copy(); aa.transform.copyFrom(beforeT); aa.mesh.rebuild();
                    frame.refreshOutliner(); frame.viewportPanel.repaint();
                }
            }
            public void undo() { aa.mesh = before.copy(); aa.transform.copyFrom(beforeT); aa.mesh.rebuild(); frame.refreshOutliner(); frame.viewportPanel.repaint(); }
        });
    }
}
