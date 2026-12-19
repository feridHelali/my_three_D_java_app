package com.threedjava.app;

import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

/** S39.1b: extracted outliner wiring (no behavior change). */
final class OutlinerController {
    private final MainFrame frame;

    OutlinerController(MainFrame frame) { this.frame = frame; }

    void install() {
        installContextMenu();
        installDragDrop();
    }

    void refresh() {
        java.util.Set<SceneObject> selected = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (SceneObject o : frame.scene.objects()) if (o.selected) selected.add(o);
        SceneObject active = frame.scene.active();
        frame.outlinerRoot.setUserObject("Scene (" + frame.scene.objects().size() + " objects, " + selected.size() + " selected)");

        frame.outlinerRoot.removeAllChildren();
        java.util.Set<SceneObject> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (SceneObject o : frame.scene.objects()) {
            if (o.parent != null && frame.scene.objects().contains(o.parent)) continue;
            addObjectNode(frame.outlinerRoot, o, seen);
        }
        for (SceneObject o : frame.scene.objects()) {
            if (!seen.contains(o)) addObjectNode(frame.outlinerRoot, o, seen);
        }
        frame.outlinerTreeModel.reload();
        for (int i = 0; i < frame.outliner.getRowCount(); i++) frame.outliner.expandRow(i);

        // restore selection without clearing scene selection
        javax.swing.tree.TreePath lead = null;
        java.util.List<javax.swing.tree.TreePath> paths = new java.util.ArrayList<>();
        for (int i = 0; i < frame.outliner.getRowCount(); i++) {
            javax.swing.tree.TreePath p = frame.outliner.getPathForRow(i);
            if (p == null) continue;
            Object u = ((javax.swing.tree.DefaultMutableTreeNode)p.getLastPathComponent()).getUserObject();
            if (u instanceof SceneObject o && selected.contains(o)) {
                paths.add(p);
                if (o == active) lead = p;
            }
        }
        if (!paths.isEmpty()) {
            frame.outliner.setSelectionPaths(paths.toArray(new javax.swing.tree.TreePath[0]));
            if (lead != null) frame.outliner.setLeadSelectionPath(lead);
        }
    }

    private void addObjectNode(javax.swing.tree.DefaultMutableTreeNode parentNode, SceneObject o, java.util.Set<SceneObject> seen) {
        if (o == null || !seen.add(o)) return;
        javax.swing.tree.DefaultMutableTreeNode objNode = new javax.swing.tree.DefaultMutableTreeNode(o);
        objNode.add(new javax.swing.tree.DefaultMutableTreeNode("Vertices: " + o.mesh.vertexCount()));
        objNode.add(new javax.swing.tree.DefaultMutableTreeNode("Edges: " + o.mesh.edgeCount()));
        objNode.add(new javax.swing.tree.DefaultMutableTreeNode("Faces: " + o.mesh.faceCount()));
        int keys = frame.timelinePanel.animation.tracks().get(o.name) == null ? 0 : frame.timelinePanel.animation.tracks().get(o.name).size();
        if (keys > 0) objNode.add(new javax.swing.tree.DefaultMutableTreeNode("Keyframes: " + keys));
        for (SceneObject child : o.children) {
            if (frame.scene.objects().contains(child)) addObjectNode(objNode, child, seen);
        }
        parentNode.add(objNode);
    }

    private void installDragDrop() {
        frame.outliner.setDragEnabled(true);
        frame.outliner.setDropMode(javax.swing.DropMode.ON_OR_INSERT);
        final SceneObject[] dragged = new SceneObject[1];
        frame.outliner.setTransferHandler(new javax.swing.TransferHandler() {
            @Override public int getSourceActions(javax.swing.JComponent c) { return MOVE; }
            @Override protected java.awt.datatransfer.Transferable createTransferable(javax.swing.JComponent c) {
                javax.swing.tree.TreePath p = frame.outliner.getSelectionPath();
                if (p == null) return null;
                Object u = ((javax.swing.tree.DefaultMutableTreeNode)p.getLastPathComponent()).getUserObject();
                if (!(u instanceof SceneObject so)) return null;
                dragged[0] = so;
                return new java.awt.datatransfer.StringSelection(String.valueOf(so.id));
            }
            @Override public boolean canImport(javax.swing.TransferHandler.TransferSupport support) {
                return support.isDrop() && dragged[0] != null;
            }
            @Override public boolean importData(javax.swing.TransferHandler.TransferSupport support) {
                if (!canImport(support)) return false;
                SceneObject src = dragged[0]; if (src == null) return false;
                javax.swing.JTree.DropLocation dl = (javax.swing.JTree.DropLocation) support.getDropLocation();
                javax.swing.tree.TreePath destPath = dl.getPath();
                SceneObject newParent = null;
                if (destPath != null) {
                    Object u = ((javax.swing.tree.DefaultMutableTreeNode)destPath.getLastPathComponent()).getUserObject();
                    if (u instanceof SceneObject so) newParent = so;
                }
                if (newParent == src) return false;
                SceneObject p = newParent; while (p != null) { if (p == src) return false; p = p.parent; }
                final SceneObject targetParent = newParent;
                final SceneObject beforeParent = src.parent;
                final com.threedjava.scene.Transform beforeT = src.transform.copy();
                frame.commandStack.execute(new com.threedjava.edit.Command() {
                    public String name(){ return "Reparent"; }
                    public void execute(){ src.setParent(targetParent, true); frame.refreshOutliner(); frame.viewportPanel.repaint(); frame.refreshProps(); }
                    public void undo(){ src.setParent(beforeParent, false); src.transform.copyFrom(beforeT); frame.refreshOutliner(); frame.viewportPanel.repaint(); frame.refreshProps(); }
                });
                dragged[0] = null;
                return true;
            }
        });
    }

    private void installContextMenu() {
        javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
        final SceneObject[] target = new SceneObject[1];
        javax.swing.JMenuItem miRename = new javax.swing.JMenuItem("Rename...");
        javax.swing.JMenuItem miDuplicate = new javax.swing.JMenuItem("Duplicate");
        javax.swing.JMenuItem miDelete = new javax.swing.JMenuItem("Delete");
        javax.swing.JMenuItem miHide = new javax.swing.JMenuItem("Hide/Unhide");
        javax.swing.JMenuItem miFrame = new javax.swing.JMenuItem("Frame Selected");
        menu.add(miRename);
        menu.add(miDuplicate);
        menu.add(miDelete);
        menu.addSeparator();
        menu.add(miHide);
        menu.add(new javax.swing.JMenuItem(new javax.swing.AbstractAction("Hide Others") { public void actionPerformed(java.awt.event.ActionEvent e){ SceneObject o=target[0]; if(o==null) return; frame.scene.clearSelection(); o.selected=true; frame.scene.setActive(o); frame.hideUnselected(); }}));
        menu.add(new javax.swing.JMenuItem(new javax.swing.AbstractAction("Unhide All") { public void actionPerformed(java.awt.event.ActionEvent e){ frame.unhideAll(); }}));
        menu.addSeparator();
        javax.swing.JMenuItem miParentToThis = new javax.swing.JMenuItem("Make Parent Of Selection");
        javax.swing.JMenuItem miClearParent = new javax.swing.JMenuItem("Clear Parent (Keep Transform)");
        javax.swing.JMenuItem miSelectParent = new javax.swing.JMenuItem("Select Parent");
        menu.add(miParentToThis);
        menu.add(miClearParent);
        menu.add(miSelectParent);
        miSelectParent.addActionListener(e -> { SceneObject o=target[0]; if(o==null || o.parent==null) return; frame.scene.clearSelection(); o.parent.selected=true; frame.scene.setActive(o.parent); frame.refreshOutliner(); frame.viewportPanel.repaint(); frame.refreshProps(); frame.updateStatusBar(); });
        menu.addSeparator();
        menu.add(new javax.swing.JMenuItem(new javax.swing.AbstractAction("Select All") { public void actionPerformed(java.awt.event.ActionEvent e){ frame.selectAllContext(); }}));
        menu.add(new javax.swing.JMenuItem(new javax.swing.AbstractAction("Invert Selection") { public void actionPerformed(java.awt.event.ActionEvent e){ frame.invertSelectionContext(); }}));
        menu.add(new javax.swing.JMenuItem(new javax.swing.AbstractAction("Select Children") { public void actionPerformed(java.awt.event.ActionEvent e){ SceneObject o=target[0]; if(o==null) return; frame.scene.clearSelection(); o.selected=true; frame.scene.setActive(o); frame.selectChildrenOnly(); }}));
        menu.addSeparator();
        menu.add(miFrame);
        miParentToThis.addActionListener(e -> { SceneObject o=target[0]; if(o==null) return; frame.scene.setActive(o); frame.setParentToActive(true); frame.updateStatusBar(); });
        miClearParent.addActionListener(e -> { SceneObject o=target[0]; if(o==null) return; frame.scene.clearSelection(); o.selected=true; frame.scene.setActive(o); frame.clearParentSelected(true); frame.updateStatusBar(); });
        miRename.addActionListener(e -> { SceneObject o=target[0]; if(o==null) return; frame.scene.clearSelection(); o.selected=true; frame.scene.setActive(o); frame.renameSelected(); });
        miDuplicate.addActionListener(e -> { SceneObject o=target[0]; if(o==null) return; frame.scene.clearSelection(); o.selected=true; frame.scene.setActive(o); frame.duplicateSelected(); });
        miDelete.addActionListener(e -> { SceneObject o=target[0]; if(o==null) return; frame.scene.clearSelection(); o.selected=true; frame.scene.setActive(o); frame.deleteSelected(); });
        miHide.addActionListener(e -> { SceneObject o=target[0]; if(o==null) return; o.visible = !o.visible; frame.refreshOutliner(); frame.viewportPanel.repaint(); frame.refreshProps(); frame.updateStatusBar(); });
        miFrame.addActionListener(e -> { SceneObject o=target[0]; if(o==null) return; frame.scene.clearSelection(); o.selected=true; frame.scene.setActive(o); frame.viewportPanel.frameSelected(); frame.viewportPanel.repaint(); frame.refreshOutliner(); });

        javax.swing.InputMap oim = frame.outliner.getInputMap(javax.swing.JComponent.WHEN_FOCUSED);
        javax.swing.ActionMap oam = frame.outliner.getActionMap();
        oim.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_DELETE, 0), "delObj");
        oim.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F2, 0), "renObj");
        oim.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_D, java.awt.event.InputEvent.SHIFT_DOWN_MASK), "dupObj");
        oim.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_H, 0), "hideObj");
        oim.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_H, java.awt.event.InputEvent.ALT_DOWN_MASK), "unhideObj");
        oam.put("delObj", new javax.swing.AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ frame.deleteSelected(); }});
        oam.put("renObj", new javax.swing.AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ frame.renameSelected(); }});
        oam.put("dupObj", new javax.swing.AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ frame.duplicateSelected(); }});
        oam.put("hideObj", new javax.swing.AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ frame.hideSelected(); }});
        oam.put("unhideObj", new javax.swing.AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ frame.unhideAll(); }});
        frame.outliner.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mousePressed(java.awt.event.MouseEvent e) { maybe(e); }
            @Override public void mouseReleased(java.awt.event.MouseEvent e) { maybe(e); }
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.isPopupTrigger() || javax.swing.SwingUtilities.isRightMouseButton(e)) return;
                javax.swing.tree.TreePath p = frame.outliner.getPathForLocation(e.getX(), e.getY());
                if (p == null) return;
                java.awt.Rectangle bounds = frame.outliner.getPathBounds(p);
                if (bounds == null) return;
                Object node = ((javax.swing.tree.DefaultMutableTreeNode) p.getLastPathComponent()).getUserObject();
                if (!(node instanceof SceneObject o)) return;
                if (e.getX() <= bounds.x + 20) {
                    o.visible = !o.visible;
                    frame.refreshOutliner(); frame.viewportPanel.repaint(); frame.refreshProps();
                } else if (e.isAltDown()) {
                    o.showWire = !o.showWire;
                    frame.refreshOutliner(); frame.viewportPanel.repaint(); frame.refreshProps();
                }
            }
            private void maybe(java.awt.event.MouseEvent e) {
                if (!e.isPopupTrigger()) return;
                javax.swing.tree.TreePath p = frame.outliner.getPathForLocation(e.getX(), e.getY());
                if (p == null) return;
                frame.outliner.setSelectionPath(p);
                Object node = ((javax.swing.tree.DefaultMutableTreeNode) p.getLastPathComponent()).getUserObject();
                if (!(node instanceof SceneObject o)) return;
                target[0] = o;
                miHide.setText(o.visible ? "Hide" : "Unhide");
                menu.show(frame.outliner, e.getX(), e.getY());
            }
        });
    }
}
