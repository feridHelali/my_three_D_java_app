package com.threedjava.app;

import com.threedjava.edit.AddPrimitiveCommand;
import com.threedjava.edit.CommandStack;
import com.threedjava.edit.MeshEditCommand;
import com.threedjava.edit.RemoveObjectCommand;
import com.threedjava.io.ObjExporter;
import com.threedjava.mesh.Axis;
import com.threedjava.mesh.MeshOps;
import com.threedjava.mesh.PrimitiveType;
import com.threedjava.scene.EditMode;
import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;

/**
 * Minimal Swing shell. Menus File/Edit/Add/Mesh/View, toolbar, outliner, viewport. No
 * shading/shadows. Actions go through {@link CommandStack}.
 */
@SuppressWarnings("serial")
public final class MainFrame extends JFrame {
    private static final long serialVersionUID = 1L;

    final Scene scene = new Scene();
    private final CommandStack commandStack = new CommandStack();
    private final ViewportPanel viewportPanel = new ViewportPanel(scene, commandStack);
    private final javax.swing.JLabel statusBar = new javax.swing.JLabel("Ready");
    private final ThemeManager themeManager = new ThemeManager();
    private final Keymap keymap = new Keymap();
    private javax.swing.JComboBox<com.threedjava.scene.TransformOrientation> orientationCombo;
    private javax.swing.JComboBox<com.threedjava.scene.Pivot> pivotCombo;
    private javax.swing.JComboBox<String> shadingCombo;
    private javax.swing.JCheckBox snapCheck;
    private javax.swing.JCheckBox propEditCheck;
    private javax.swing.JCheckBox autoKeyCheck;
    private boolean syncingUi;
    private TimelinePanel timelinePanel;
    private final javax.swing.tree.DefaultMutableTreeNode outlinerRoot = new javax.swing.tree.DefaultMutableTreeNode("Scene");
    private final javax.swing.tree.DefaultTreeModel outlinerTreeModel = new javax.swing.tree.DefaultTreeModel(outlinerRoot);
    private final javax.swing.JTree outliner = new javax.swing.JTree(outlinerTreeModel);
    private javax.swing.JComponent propsPanel;
    private javax.swing.JLabel propName = new javax.swing.JLabel("Name: -");
    private javax.swing.JLabel propVerts = new javax.swing.JLabel("Verts: -");
    private javax.swing.JLabel propMat = new javax.swing.JLabel("Material: -");
    private javax.swing.JLabel propTex = new javax.swing.JLabel("Texture: -");
    private javax.swing.JLabel propShade = new javax.swing.JLabel("Shading: -");
    private javax.swing.JLabel propMods = new javax.swing.JLabel("Modifiers: -");
    private javax.swing.JLabel propTransform = new javax.swing.JLabel("Transform: -");
    private final javax.swing.JTextField propPX = new javax.swing.JTextField(5);
    private final javax.swing.JTextField propPY = new javax.swing.JTextField(5);
    private final javax.swing.JTextField propPZ = new javax.swing.JTextField(5);
    private final javax.swing.JTextField propRX = new javax.swing.JTextField(5);
    private final javax.swing.JTextField propRY = new javax.swing.JTextField(5);
    private final javax.swing.JTextField propRZ = new javax.swing.JTextField(5);
    private final javax.swing.JTextField propSX = new javax.swing.JTextField(5);
    private final javax.swing.JTextField propSY = new javax.swing.JTextField(5);
    private final javax.swing.JTextField propSZ = new javax.swing.JTextField(5);
    private final javax.swing.DefaultListModel<String> modifierListModel = new javax.swing.DefaultListModel<>();
    private Runnable refreshModifierList = () -> {};

    public MainFrame() {
        super("three_d_java — mesh editor");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1100, 720);
        // fullscreen on launch
        setUndecorated(true);
        setExtendedState(JFrame.MAXIMIZED_BOTH);

        // just a cube on the scene
        scene.clear();
        scene.addPrimitive(PrimitiveType.CUBE, "Cube");
        scene.frameAll();

        // onChange wired after timelinePanel is created
        installContextMenus();

        outliner.setRootVisible(true);
        outliner.setShowsRootHandles(true);
        outliner.getSelectionModel().setSelectionMode(javax.swing.tree.TreeSelectionModel.DISCONTIGUOUS_TREE_SELECTION);
        outliner.addTreeSelectionListener(e -> {
            javax.swing.tree.TreePath[] paths = outliner.getSelectionPaths();
            if (paths == null || paths.length == 0) return;
            scene.clearSelection();
            SceneObject last = null;
            for (javax.swing.tree.TreePath p : paths) {
                Object comp = p.getLastPathComponent();
                if (!(comp instanceof javax.swing.tree.DefaultMutableTreeNode node)) continue;
                Object u = node.getUserObject();
                if (u instanceof SceneObject sel) { sel.selected = true; last = sel; }
            }
            if (last != null) {
                scene.setActive(last);
                if (timelinePanel != null) { timelinePanel.activeObjectName = last.name; timelinePanel.dopeSheet.repaint(); if (timelinePanel.graphEditor!=null) timelinePanel.graphEditor.repaint(); }
            }
            viewportPanel.repaint();
        });
        installOutlinerContextMenu();
        installOutlinerDragDrop();

        // outliner on the LEFT (Blender-like), properties on RIGHT
        javax.swing.JTabbedPane propsTabs = new javax.swing.JTabbedPane();
        propsTabs.addTab("Object", buildPropsPanel());
        propsTabs.addTab("Render", buildRenderPropsPanel());
        propsTabs.addTab("Modifiers", buildModifierPropsPanel());
        propsPanel = propsTabs;
        javax.swing.JPanel viewportWrap = new javax.swing.JPanel(new BorderLayout());
        viewportWrap.add(buildViewportHeader(), BorderLayout.NORTH);
        viewportWrap.add(viewportPanel, BorderLayout.CENTER);
        JSplitPane rightSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, viewportWrap, propsPanel);
        rightSplit.setDividerLocation(900);
        rightSplit.setResizeWeight(1.0);
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                new JScrollPane(outliner), rightSplit);
        split.setDividerLocation(220);
        split.setResizeWeight(0.0);
        outliner.setBorder(BorderFactory.createTitledBorder("Outliner"));
        outliner.setCellRenderer(new javax.swing.tree.DefaultTreeCellRenderer() {
            @Override public java.awt.Component getTreeCellRendererComponent(javax.swing.JTree tree, Object value, boolean sel, boolean expanded, boolean leaf, int row, boolean hasFocus) {
                super.getTreeCellRendererComponent(tree, value, sel, expanded, leaf, row, hasFocus);
                if (value instanceof javax.swing.tree.DefaultMutableTreeNode n) {
                    Object u = n.getUserObject();
                    if (u instanceof SceneObject o) {
                        String eye = o.visible ? "👁" : "🚫";
                        String wire = o.showWire ? " W" : "";
                        setText(eye + wire + " " + o.name);
                    }
                }
                return this;
            }
        });

        setJMenuBar(buildMenuBar());
        add(buildToolBar(), BorderLayout.NORTH);
        add(buildLeftToolBar(), BorderLayout.WEST);
        add(split, BorderLayout.CENTER);
        timelinePanel = new TimelinePanel();
        timelinePanel.onFrame = () -> {
            timelinePanel.animation.applyCurrentToScene(scene);
            SceneObject a = scene.active();
            if (a != null && !timelinePanel.animation.hasTrack(a.name) && !timelinePanel.animation.keyframes().isEmpty()) timelinePanel.animation.applyCurrentTo(a);
            viewportPanel.repaint();
        };
        timelinePanel.onInsertKeyframe = () -> {
            SceneObject a = scene.active();
            if (a == null) return;
            commandStack.execute(com.threedjava.edit.InsertKeyframeCommand.capture(
                    timelinePanel.animation, a.name, timelinePanel.animation.currentFrame, a.transform));
            refreshOutliner(); timelinePanel.syncUi();
        };
        timelinePanel.onDeleteKeyframe = () -> {
            SceneObject a = scene.active();
            com.threedjava.edit.Command cmd = new com.threedjava.edit.DeleteKeyframeCommand(
                    timelinePanel.animation, a == null ? null : a.name, timelinePanel.animation.currentFrame);
            commandStack.execute(cmd);
            refreshOutliner(); timelinePanel.syncUi();
        };
        timelinePanel.onAddMarker = (frame, name) -> { commandStack.execute(new com.threedjava.edit.AddMarkerCommand(timelinePanel.animation, frame, name)); timelinePanel.syncUi(); };
        timelinePanel.onDeleteMarker = frame -> { commandStack.execute(new com.threedjava.edit.RemoveMarkerCommand(timelinePanel.animation, frame)); timelinePanel.syncUi(); };
        timelinePanel.onClearMarkers = () -> { commandStack.execute(new com.threedjava.edit.ClearMarkersCommand(timelinePanel.animation)); timelinePanel.syncUi(); };
        timelinePanel.dopeSheet.onDeleteKey = (track, frame) -> { commandStack.execute(new com.threedjava.edit.DeleteKeyframeCommand(timelinePanel.animation, track, frame)); timelinePanel.syncUi(); };
        timelinePanel.dopeSheet.onDeleteMarker = frame -> { commandStack.execute(new com.threedjava.edit.RemoveMarkerCommand(timelinePanel.animation, frame)); timelinePanel.syncUi(); };
        timelinePanel.dopeSheet.onRenameMarker = (frame, name) -> { commandStack.execute(new com.threedjava.edit.RenameMarkerCommand(timelinePanel.animation, frame, name)); timelinePanel.syncUi(); };
        timelinePanel.dopeSheet.onCommand = cmd -> { commandStack.execute(cmd); timelinePanel.syncUi(); };
        statusBar.setBorder(BorderFactory.createEmptyBorder(4,8,4,8));
        javax.swing.JPanel south = new javax.swing.JPanel(new BorderLayout());
        south.add(timelinePanel, BorderLayout.CENTER);
        south.add(statusBar, BorderLayout.SOUTH);
        add(south, BorderLayout.SOUTH);

        applyTheme(Theme.MACOS_X); // default: macOS Aqua
        refreshOutliner();
        try { keymap.load(keymap.defaultFile()); } catch (Exception ignored) {}
        installViewportKeyBindings();
        viewportPanel.setOnChange(() -> { refreshOutliner(); timelinePanel.syncUi(); });
        viewportPanel.setAutoKeyContext(timelinePanel.animation, () -> timelinePanel.animation.currentFrame);
        viewportPanel.setOnAutoKey(o -> {
            timelinePanel.syncUi();
            updateStatusBar();
        });
        updateStatusBar();
    }

    private void installViewportKeyBindings() {
        javax.swing.JComponent c = viewportPanel;
        javax.swing.InputMap im = c.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        javax.swing.ActionMap am = c.getActionMap();
        bind(im, am, "viewFront", java.awt.event.KeyEvent.VK_NUMPAD1, 0, () -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.FRONT); scene.camera().orthographic=true; viewportPanel.repaint(); });
        bind(im, am, "viewBack", java.awt.event.KeyEvent.VK_NUMPAD1, java.awt.event.InputEvent.CTRL_DOWN_MASK, () -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.BACK); scene.camera().orthographic=true; viewportPanel.repaint(); });
        bind(im, am, "viewRight", java.awt.event.KeyEvent.VK_NUMPAD3, 0, () -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.RIGHT); scene.camera().orthographic=true; viewportPanel.repaint(); });
        bind(im, am, "viewLeft", java.awt.event.KeyEvent.VK_NUMPAD3, java.awt.event.InputEvent.CTRL_DOWN_MASK, () -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.LEFT); scene.camera().orthographic=true; viewportPanel.repaint(); });
        bind(im, am, "viewTop", java.awt.event.KeyEvent.VK_NUMPAD7, 0, () -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.TOP); scene.camera().orthographic=true; viewportPanel.repaint(); });
        bind(im, am, "viewBottom", java.awt.event.KeyEvent.VK_NUMPAD7, java.awt.event.InputEvent.CTRL_DOWN_MASK, () -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.BOTTOM); scene.camera().orthographic=true; viewportPanel.repaint(); });
        bind(im, am, "togglePersp", java.awt.event.KeyEvent.VK_NUMPAD5, 0, () -> { scene.camera().orthographic=!scene.camera().orthographic; viewportPanel.repaint(); });
        bind(im, am, "frameSelected", java.awt.event.KeyEvent.VK_NUMPAD0, 0, () -> viewportPanel.frameSelected());
        bindKeymap(im, am, "frame", "kmFrame", () -> viewportPanel.frameSelected());
        bind(im, am, "frameAll", java.awt.event.KeyEvent.VK_HOME, 0, () -> viewportPanel.frameAll());
        bind(im, am, "focusDot", java.awt.event.KeyEvent.VK_PERIOD, 0, () -> viewportPanel.frameSelected());
        bind(im, am, "renameObj", java.awt.event.KeyEvent.VK_F2, 0, () -> renameSelected());
        bind(im, am, "hideSel", java.awt.event.KeyEvent.VK_H, 0, () -> hideSelected());
        bind(im, am, "unhideAll", java.awt.event.KeyEvent.VK_H, java.awt.event.InputEvent.ALT_DOWN_MASK, () -> unhideAll());
        bind(im, am, "hideUnsel", java.awt.event.KeyEvent.VK_H, java.awt.event.InputEvent.SHIFT_DOWN_MASK, () -> hideUnselected());
        bind(im, am, "toggleProps", java.awt.event.KeyEvent.VK_N, 0, () -> { propsPanel.setVisible(!propsPanel.isVisible()); revalidate(); repaint(); });
        bindKeymap(im, am, "add", "kmAdd", () -> showQuickAddMenu());
        bind(im, am, "quickAdd", java.awt.event.KeyEvent.VK_A, java.awt.event.InputEvent.SHIFT_DOWN_MASK, () -> showQuickAddMenu());
        bind(im, am, "joinObjects", java.awt.event.KeyEvent.VK_J, java.awt.event.InputEvent.CTRL_DOWN_MASK, () -> joinSelectedObjects());
        bind(im, am, "helpHotkeys", java.awt.event.KeyEvent.VK_F1, 0, () -> showHotkeys());
        bind(im, am, "commandSearch", java.awt.event.KeyEvent.VK_F3, 0, () -> showCommandSearch());
        bindKeymap(im, am, "save", "kmSave", () -> saveScene());
        bindKeymap(im, am, "editMode", "kmEditMode", () -> { scene.setEditMode(scene.editMode() == com.threedjava.scene.EditMode.OBJECT ? com.threedjava.scene.EditMode.EDIT : com.threedjava.scene.EditMode.OBJECT); refreshOutliner(); viewportPanel.repaint(); });
        bindKeymap(im, am, "delete", "kmDelete", () -> deleteSelected());
        bindKeymap(im, am, "selectAll", "kmSelectAll", () -> { if (scene.editMode()==com.threedjava.scene.EditMode.EDIT) { SceneObject o=scene.active(); if(o!=null){ for(var v:o.mesh.vertices()) v.selected=true; for(var e:o.mesh.edges()) e.selected=true; for(var f:o.mesh.faces()) f.selected=true; } } else { for(SceneObject o: scene.objects()) o.selected=true; } viewportPanel.repaint(); refreshOutliner(); });
        bindKeymap(im, am, "undo", "kmUndo", () -> viewportPanel.undo());
        bindKeymap(im, am, "redo", "kmRedo", () -> viewportPanel.redo());
        bindKeymap(im, am, "redo2", "kmRedo2", () -> viewportPanel.redo());
        bind(im, am, "zoomIn", java.awt.event.KeyEvent.VK_ADD, 0, () -> { scene.camera().zoom(1.0/1.1); viewportPanel.repaint(); });
        bind(im, am, "zoomOut", java.awt.event.KeyEvent.VK_SUBTRACT, 0, () -> { scene.camera().zoom(1.1); viewportPanel.repaint(); });
        bind(im, am, "toggleProportionalEdit", java.awt.event.KeyEvent.VK_O, 0, () -> { scene.setProportionalEdit(!scene.proportionalEdit()); updateStatusBar(); viewportPanel.repaint(); });
        bind(im, am, "peRadiusDown", java.awt.event.KeyEvent.VK_OPEN_BRACKET, 0, () -> { scene.setProportionalRadius(scene.proportionalRadius() * 0.9); viewportPanel.setProportionalRadiusLive(scene.proportionalRadius()); updateStatusBar(); viewportPanel.repaint(); });
        bind(im, am, "peRadiusUp", java.awt.event.KeyEvent.VK_CLOSE_BRACKET, 0, () -> { scene.setProportionalRadius(scene.proportionalRadius() * 1.1); viewportPanel.setProportionalRadiusLive(scene.proportionalRadius()); updateStatusBar(); viewportPanel.repaint(); });
        bind(im, am, "toggleWireframe", java.awt.event.KeyEvent.VK_Z, java.awt.event.InputEvent.SHIFT_DOWN_MASK, () -> {
            if (viewportPanel.renderer().renderMode == com.threedjava.render.RenderMode.WIREFRAME) {
                viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.SOLID;
                viewportPanel.renderer().style.flatFill = true;
            } else {
                viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.WIREFRAME;
                viewportPanel.renderer().style.flatFill = false;
            }
            viewportPanel.repaint();
        });
        bind(im, am, "resetCursorFrame", java.awt.event.KeyEvent.VK_C, java.awt.event.InputEvent.SHIFT_DOWN_MASK, () -> {
            scene.cursor().cursorToOrigin();
            viewportPanel.frameAll();
        });
        bind(im, am, "snapSelection", java.awt.event.KeyEvent.VK_S, java.awt.event.InputEvent.CTRL_DOWN_MASK | java.awt.event.InputEvent.SHIFT_DOWN_MASK, () -> snapSelectionToGrid());
        bind(im, am, "clearLocation", java.awt.event.KeyEvent.VK_G, java.awt.event.InputEvent.ALT_DOWN_MASK, () -> clearTransform(true,false,false));
        bind(im, am, "clearRotation", java.awt.event.KeyEvent.VK_R, java.awt.event.InputEvent.ALT_DOWN_MASK, () -> clearTransform(false,true,false));
        bind(im, am, "clearScale", java.awt.event.KeyEvent.VK_S, java.awt.event.InputEvent.ALT_DOWN_MASK, () -> clearTransform(false,false,true));
    }

    private void installOutlinerDragDrop() {
        outliner.setDragEnabled(true);
        outliner.setDropMode(javax.swing.DropMode.ON_OR_INSERT);
        final SceneObject[] dragged = new SceneObject[1];
        outliner.setTransferHandler(new javax.swing.TransferHandler() {
            @Override public int getSourceActions(javax.swing.JComponent c) { return MOVE; }
            @Override protected java.awt.datatransfer.Transferable createTransferable(javax.swing.JComponent c) {
                javax.swing.tree.TreePath p = outliner.getSelectionPath();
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
                commandStack.execute(new com.threedjava.edit.Command() {
                    public String name(){ return "Reparent"; }
                    public void execute(){ src.setParent(targetParent, true); refreshOutliner(); viewportPanel.repaint(); refreshProps(); }
                    public void undo(){ src.setParent(beforeParent, false); src.transform.copyFrom(beforeT); refreshOutliner(); viewportPanel.repaint(); refreshProps(); }
                });
                dragged[0] = null;
                return true;
            }
        });
    }

    private void installOutlinerContextMenu() {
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
        menu.add(new javax.swing.JMenuItem(new javax.swing.AbstractAction("Hide Others") { public void actionPerformed(java.awt.event.ActionEvent e){ SceneObject o=target[0]; if(o==null) return; scene.clearSelection(); o.selected=true; scene.setActive(o); hideUnselected(); }}));
        menu.add(new javax.swing.JMenuItem(new javax.swing.AbstractAction("Unhide All") { public void actionPerformed(java.awt.event.ActionEvent e){ unhideAll(); }}));
        menu.addSeparator();
        javax.swing.JMenuItem miParentToThis = new javax.swing.JMenuItem("Make Parent Of Selection");
        javax.swing.JMenuItem miClearParent = new javax.swing.JMenuItem("Clear Parent (Keep Transform)");
        menu.add(miParentToThis);
        menu.add(miClearParent);
        menu.addSeparator();
        menu.add(new javax.swing.JMenuItem(new javax.swing.AbstractAction("Select All") { public void actionPerformed(java.awt.event.ActionEvent e){ selectAllContext(); }}));
        menu.add(new javax.swing.JMenuItem(new javax.swing.AbstractAction("Invert Selection") { public void actionPerformed(java.awt.event.ActionEvent e){ invertSelectionContext(); }}));
        menu.addSeparator();
        menu.add(miFrame);
        miParentToThis.addActionListener(e -> { SceneObject o=target[0]; if(o==null) return; scene.setActive(o); setParentToActive(true); });
        miClearParent.addActionListener(e -> { SceneObject o=target[0]; if(o==null) return; scene.clearSelection(); o.selected=true; scene.setActive(o); clearParentSelected(true); });
        miRename.addActionListener(e -> { SceneObject o=target[0]; if(o==null) return; scene.clearSelection(); o.selected=true; scene.setActive(o); renameSelected(); });
        miDuplicate.addActionListener(e -> { SceneObject o=target[0]; if(o==null) return; scene.clearSelection(); o.selected=true; scene.setActive(o); duplicateSelected(); });
        miDelete.addActionListener(e -> { SceneObject o=target[0]; if(o==null) return; scene.clearSelection(); o.selected=true; scene.setActive(o); deleteSelected(); });
        miHide.addActionListener(e -> { SceneObject o=target[0]; if(o==null) return; o.visible = !o.visible; refreshOutliner(); viewportPanel.repaint(); refreshProps(); });
        miFrame.addActionListener(e -> { SceneObject o=target[0]; if(o==null) return; scene.clearSelection(); o.selected=true; scene.setActive(o); viewportPanel.frameSelected(); viewportPanel.repaint(); refreshOutliner(); });

        javax.swing.InputMap oim = outliner.getInputMap(javax.swing.JComponent.WHEN_FOCUSED);
        javax.swing.ActionMap oam = outliner.getActionMap();
        oim.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_DELETE, 0), "delObj");
        oim.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F2, 0), "renObj");
        oim.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_D, java.awt.event.InputEvent.SHIFT_DOWN_MASK), "dupObj");
        oim.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_H, 0), "hideObj");
        oim.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_H, java.awt.event.InputEvent.ALT_DOWN_MASK), "unhideObj");
        oam.put("delObj", new javax.swing.AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ deleteSelected(); }});
        oam.put("renObj", new javax.swing.AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ renameSelected(); }});
        oam.put("dupObj", new javax.swing.AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ duplicateSelected(); }});
        oam.put("hideObj", new javax.swing.AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ hideSelected(); }});
        oam.put("unhideObj", new javax.swing.AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ unhideAll(); }});
        outliner.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mousePressed(java.awt.event.MouseEvent e) { maybe(e); }
            @Override public void mouseReleased(java.awt.event.MouseEvent e) { maybe(e); }
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.isPopupTrigger() || javax.swing.SwingUtilities.isRightMouseButton(e)) return;
                javax.swing.tree.TreePath p = outliner.getPathForLocation(e.getX(), e.getY());
                if (p == null) return;
                java.awt.Rectangle bounds = outliner.getPathBounds(p);
                if (bounds == null) return;
                Object node = ((javax.swing.tree.DefaultMutableTreeNode) p.getLastPathComponent()).getUserObject();
                if (!(node instanceof SceneObject o)) return;
                // click near left icon/label start toggles visibility; Alt-click toggles wire overlay
                if (e.getX() <= bounds.x + 20) {
                    o.visible = !o.visible;
                    refreshOutliner(); viewportPanel.repaint(); refreshProps();
                } else if (e.isAltDown()) {
                    o.showWire = !o.showWire;
                    refreshOutliner(); viewportPanel.repaint(); refreshProps();
                }
            }
            private void maybe(java.awt.event.MouseEvent e) {
                if (!e.isPopupTrigger()) return;
                javax.swing.tree.TreePath p = outliner.getPathForLocation(e.getX(), e.getY());
                if (p == null) return;
                outliner.setSelectionPath(p);
                Object node = ((javax.swing.tree.DefaultMutableTreeNode) p.getLastPathComponent()).getUserObject();
                if (!(node instanceof SceneObject o)) return;
                target[0] = o;
                miHide.setText(o.visible ? "Hide" : "Unhide");
                menu.show(outliner, e.getX(), e.getY());
            }
        });
    }

    private void bind(javax.swing.InputMap im, javax.swing.ActionMap am, String name, int key, int mod, Runnable r) {
        bind(im, am, name, javax.swing.KeyStroke.getKeyStroke(key, mod), r);
    }

    private void bind(javax.swing.InputMap im, javax.swing.ActionMap am, String name, javax.swing.KeyStroke ks, Runnable r) {
        if (ks != null) im.put(ks, name);
        am.put(name, new javax.swing.AbstractAction() { @Override public void actionPerformed(java.awt.event.ActionEvent e) { r.run(); } });
    }

    private void bindKeymap(javax.swing.InputMap im, javax.swing.ActionMap am, String keymapAction, String name, Runnable r) {
        javax.swing.KeyStroke ks = keymap.keyFor(keymapAction);
        bind(im, am, name, ks, r);
    }

    // ---------------------------------------------------------------- menus

    private JMenuBar buildMenuBar() {
        JMenuBar bar = new JMenuBar();

        JMenu file = new JMenu("File");
        file.add(item("New", KeyEvent.VK_N, InputEvent.CTRL_DOWN_MASK, e -> {
            executeStateCommand("New Scene", () -> {
                scene.clear();
                timelinePanel.animation.clear();
                timelinePanel.stop();
                solarBodies.clear();
                if (atoms != null) atoms.clear();
                scene.addPrimitive(com.threedjava.mesh.PrimitiveType.CUBE, "Cube");
                scene.frameAll();
            });
            refreshOutliner(); timelinePanel.syncUi(); refreshProps(); viewportPanel.repaint(); updateStatusBar();
        }));
        file.add(item("Open Scene...", KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK, e -> openScene()));
        file.add(item("Save Scene...", 0, 0, e -> saveScene()));
        file.addSeparator();
        JMenu fileImport = new JMenu("Import");
        fileImport.add(item("OBJ...", 0, 0, e -> importObj()));
        fileImport.add(item("STL...", 0, 0, e -> importStl()));
        fileImport.add(item("glTF (.gltf/.glb)...", 0, 0, e -> importGltf()));
        file.add(fileImport);
        JMenu fileExport = new JMenu("Export");
        fileExport.add(item("OBJ...", KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK, e -> exportObj()));
        fileExport.add(item("STL...", 0, 0, e -> exportStl()));
        fileExport.add(item("glTF (.gltf)...", 0, 0, e -> exportGltf()));
        fileExport.add(item("glTF Scene...", 0, 0, e -> exportGltfScene()));
        fileExport.add(item("GLB Scene...", 0, 0, e -> exportGlbScene()));
        file.add(fileExport);
        JMenu fileRender = new JMenu("Render");
        fileRender.add(item("PNG Sequence...", 0, 0, e -> renderPngSequence()));
        fileRender.add(item("MP4 (ffmpeg)...", 0, 0, e -> renderMp4()));
        fileRender.add(item("Current Frame (PNG)...", 0, 0, e -> renderCurrentFramePng()));
        file.add(fileRender);
        file.addSeparator();
        file.add(item("Exit", KeyEvent.VK_Q, InputEvent.CTRL_DOWN_MASK, e -> dispose()));
        bar.add(file);

        JMenu edit = new JMenu("Edit");
        edit.add(item("Undo", KeyEvent.VK_Z, InputEvent.CTRL_DOWN_MASK, e -> { viewportPanel.undo(); }));
        edit.add(item("Redo", KeyEvent.VK_Y, InputEvent.CTRL_DOWN_MASK, e -> { viewportPanel.redo(); }));
        edit.add(item("Redo (Ctrl+Shift+Z)", KeyEvent.VK_Z, InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK, e -> { viewportPanel.redo(); }));
        edit.addSeparator();
        edit.add(item("Duplicate", KeyEvent.VK_D, InputEvent.SHIFT_DOWN_MASK, e -> duplicateSelected()));
        edit.add(item("Delete", KeyEvent.VK_X, 0, e -> deleteSelected()));
        edit.add(item("Rename...", KeyEvent.VK_F2, 0, e -> renameSelected()));
        edit.addSeparator();
        edit.add(item("Select All", KeyEvent.VK_A, InputEvent.CTRL_DOWN_MASK, e -> { selectAllContext(); viewportPanel.repaint(); }));
        edit.add(item("Clear Selection", KeyEvent.VK_A, InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK, e -> { clearSelectionContext(); viewportPanel.repaint(); }));
        edit.add(item("Invert Selection", KeyEvent.VK_I, InputEvent.CTRL_DOWN_MASK, e -> { invertSelectionContext(); viewportPanel.repaint(); }));
        edit.add(item("Select More", KeyEvent.VK_EQUALS, InputEvent.CTRL_DOWN_MASK, e -> { SceneObject o=scene.active(); if(o!=null && scene.editMode()==com.threedjava.scene.EditMode.EDIT){ com.threedjava.mesh.MeshOps.growSelection(o.mesh); viewportPanel.repaint(); updateStatusBar(); } }));
        edit.add(item("Select Less", KeyEvent.VK_MINUS, InputEvent.CTRL_DOWN_MASK, e -> { SceneObject o=scene.active(); if(o!=null && scene.editMode()==com.threedjava.scene.EditMode.EDIT){ com.threedjava.mesh.MeshOps.shrinkSelection(o.mesh); viewportPanel.repaint(); updateStatusBar(); } }));
        edit.add(item("Select Linked", KeyEvent.VK_L, InputEvent.CTRL_DOWN_MASK, e -> { SceneObject o=scene.active(); if(o!=null && scene.editMode()==com.threedjava.scene.EditMode.EDIT){ viewportPanel.execute(new com.threedjava.edit.MeshEditCommand(o, "Select Linked", m -> com.threedjava.mesh.MeshOps.selectLinked(m))); } }));
        bar.add(edit);

        JMenu add = new JMenu("Add");
        JMenu addMesh = new JMenu("Mesh");
        for (PrimitiveType t : PrimitiveType.values()) {
            addMesh.add(item(t.label(), 0, 0, e -> addPrimitive(t)));
        }
        add.add(addMesh);
        JMenu addDemo = new JMenu("Demo");
        addDemo.add(item("Two Atoms (12 electrons each)", 0, 0, e -> addTwoAtoms()));
        addDemo.add(item("Solar System Demo", 0, 0, e -> addSolarSystemDemo()));
        addDemo.add(item("Bake Solar System to Keyframes", 0, 0, e -> bakeSolarSystemKeyframes()));
        add.add(addDemo);
        // Blender Shift+A
        add.setMnemonic(KeyEvent.VK_A);
        bar.add(add);

        JMenu objectMenu = new JMenu("Object");
        objectMenu.add(item("Set Transform...", 0, 0, e -> setTransformDialog()));
        JMenu objApply = new JMenu("Apply Transform");
        objApply.add(item("Apply All", 0, 0, e -> applyTransformActive(true,true,true)));
        objApply.add(item("Apply Location", 0, 0, e -> applyTransformActive(true,false,false)));
        objApply.add(item("Apply Rotation", 0, 0, e -> applyTransformActive(false,true,false)));
        objApply.add(item("Apply Scale", 0, 0, e -> applyTransformActive(false,false,true)));
        objectMenu.add(objApply);
        JMenu objOrigin = new JMenu("Origin");
        objOrigin.add(item("Origin to Geometry", 0, 0, e -> {
            SceneObject o = scene.active(); if (o == null) return;
            final com.threedjava.mesh.Mesh before = o.mesh.copy();
            final com.threedjava.math.Vec3 oldPos = o.transform.position;
            final com.threedjava.math.Vec3 c = o.mesh.bounds().center();
            com.threedjava.edit.Command cmd = new com.threedjava.edit.Command() {
                public String name(){ return "Origin to Geometry"; }
                public void execute(){ com.threedjava.mesh.MeshOps.originToGeometry(o.mesh); o.transform.position = oldPos.add(new com.threedjava.scene.Transform(com.threedjava.math.Vec3.ZERO, o.transform.rotation, o.transform.scale).toMatrix().transformPoint(c)); o.mesh.rebuild(); refreshOutliner(); viewportPanel.repaint(); refreshProps(); }
                public void undo(){ o.mesh = before.copy(); o.transform.position = oldPos; o.mesh.rebuild(); refreshOutliner(); viewportPanel.repaint(); refreshProps(); }
            };
            executeCommandWithAutoKey(cmd, o);
        }));
        objOrigin.add(item("Geometry to Origin", 0, 0, e -> {
            SceneObject o = scene.active(); if (o == null) return;
            final com.threedjava.mesh.Mesh before = o.mesh.copy();
            com.threedjava.edit.Command cmd = new com.threedjava.edit.Command() {
                public String name(){ return "Geometry to Origin"; }
                public void execute(){ com.threedjava.mesh.MeshOps.originToGeometry(o.mesh); o.mesh.rebuild(); refreshOutliner(); viewportPanel.repaint(); refreshProps(); }
                public void undo(){ o.mesh = before.copy(); o.mesh.rebuild(); refreshOutliner(); viewportPanel.repaint(); refreshProps(); }
            };
            executeCommandWithAutoKey(cmd, o);
        }));
        objOrigin.add(item("Origin to 3D Cursor", 0, 0, e -> {
            SceneObject o=scene.active(); if(o==null) return;
            final com.threedjava.mesh.Mesh before = o.mesh.copy();
            final com.threedjava.math.Vec3 oldPos = o.transform.position;
            final com.threedjava.math.Vec3 local = o.modelMatrix().inverse().transformPoint(scene.cursor().position);
            com.threedjava.edit.Command cmd = new com.threedjava.edit.Command() {
                public String name(){ return "Origin to Cursor"; }
                public void execute(){ com.threedjava.mesh.MeshOps.originToPoint(o.mesh, local); o.transform.position = oldPos.add(new com.threedjava.scene.Transform(com.threedjava.math.Vec3.ZERO, o.transform.rotation, o.transform.scale).toMatrix().transformPoint(local)); o.mesh.rebuild(); refreshOutliner(); viewportPanel.repaint(); refreshProps(); }
                public void undo(){ o.mesh = before.copy(); o.transform.position = oldPos; o.mesh.rebuild(); refreshOutliner(); viewportPanel.repaint(); refreshProps(); }
            };
            executeCommandWithAutoKey(cmd, o);
        }));
        objectMenu.add(objOrigin);
        JMenu objShade = new JMenu("Shading");
        objShade.add(item("Smooth", 0, 0, e -> { SceneObject o=scene.active(); if(o==null) return; final boolean old=o.smoothShading; commandStack.execute(new com.threedjava.edit.Command(){ public void execute(){ o.smoothShading=true; viewportPanel.repaint(); refreshProps(); } public void undo(){ o.smoothShading=old; viewportPanel.repaint(); refreshProps(); } public String name(){ return "Shade Smooth"; } }); }));
        objShade.add(item("Flat", 0, 0, e -> { SceneObject o=scene.active(); if(o==null) return; final boolean old=o.smoothShading; commandStack.execute(new com.threedjava.edit.Command(){ public void execute(){ o.smoothShading=false; viewportPanel.repaint(); refreshProps(); } public void undo(){ o.smoothShading=old; viewportPanel.repaint(); refreshProps(); } public String name(){ return "Shade Flat"; } }); }));
        objectMenu.add(objShade);
        JMenu objVis = new JMenu("Visibility");
        objVis.add(item("Hide Selected (H)", 0, 0, e -> hideSelected()));
        objVis.add(item("Unhide All (Alt+H)", 0, 0, e -> unhideAll()));
        objVis.add(item("Hide Unselected (Shift+H)", 0, 0, e -> hideUnselected()));
        objectMenu.add(objVis);
        JMenu objParent = new JMenu("Parent");
        objParent.add(item("Set Parent to Active (Keep Transform)", 0, 0, e -> setParentToActive(true)));
        objParent.add(item("Clear Parent (Keep Transform)", 0, 0, e -> clearParentSelected(true)));
        objectMenu.add(objParent);
        JMenu objSelect = new JMenu("Select");
        objSelect.add(item("Select Hierarchy", 0, 0, e -> selectHierarchy()));
        objSelect.add(item("Select Children", 0, 0, e -> selectChildrenOnly()));
        objectMenu.add(objSelect);
        objectMenu.addSeparator();
        objectMenu.add(item("Join Selected Objects", 0, 0, e -> joinSelected()));
        bar.add(objectMenu);

        JMenu mesh = new JMenu("Mesh");

        JMenu meshTools = new JMenu("Tools");
        meshTools.add(meshItem("Extrude Face", "Extrude Face", m -> MeshOps.extrudeFace(m, firstFace(m), 0.25)));
        meshTools.add(item("Extrude...", 0, 0, e -> viewportPanel.extrudeSelected()));
        meshTools.add(meshItem("Inset Face", "Inset Face", m -> MeshOps.insetFace(m, firstFace(m), 0.15)));
        meshTools.add(item("Inset...", 0, 0, e -> viewportPanel.insetSelectedFaces()));
        meshTools.add(item("Bevel Selected Faces...", 0, 0, e -> {
            double amount = askDouble("Bevel amount", 0.1);
            double height = askDouble("Bevel height", 0.05);
            applyMeshOp("Bevel", m -> MeshOps.bevelSelectedFaces(m, amount, height));
        }));
        meshTools.add(item("Bevel...", 0, 0, e -> viewportPanel.bevelSelected()));
        meshTools.addSeparator();
        meshTools.add(item("Loop Cut (selected edge)", 0, 0, e -> {
            applyMeshOp("Loop Cut", m -> {
                int seed = -1;
                for (com.threedjava.mesh.Edge ed : m.edges()) if (ed.selected) { seed = ed.id; break; }
                if (seed < 0 && m.edgeCount() > 0) seed = m.edges().get(0).id;
                MeshOps.loopCut(m, seed);
            });
        }));
        meshTools.add(item("Loop Cut (selected edge, slide)...", 0, 0, e -> {
            double t = askDouble("Slide (0..1)", 0.5);
            final double tt = t;
            applyMeshOp("Loop Cut", m -> {
                int seed=-1; for (com.threedjava.mesh.Edge ed:m.edges()) if(ed.selected){seed=ed.id;break;}
                if(seed<0&&m.edgeCount()>0) seed=m.edges().get(0).id;
                MeshOps.loopCut(m,seed,tt);
            });
        }));
        meshTools.add(item("Knife Cut (Plane)...", 0, 0, e -> {
            String axis = JOptionPane.showInputDialog(this, "Axis (X/Y/Z)", "X");
            if (axis == null) return;
            double offset = askDouble("Plane offset", 0.0);
            com.threedjava.math.Vec3 n = "Y".equalsIgnoreCase(axis) ? new com.threedjava.math.Vec3(0,1,0) : "Z".equalsIgnoreCase(axis) ? new com.threedjava.math.Vec3(0,0,1) : new com.threedjava.math.Vec3(1,0,0);
            com.threedjava.math.Vec3 p = n.mul(offset);
            applyMeshOp("Knife Cut", m -> MeshOps.knifePlane(m, p, n));
        }));
        meshTools.add(item("Bisect (Plane at Selection)...", 0, 0, e -> {
            SceneObject o = scene.active(); if (o==null) return;
            com.threedjava.math.Vec3 center = com.threedjava.math.Vec3.ZERO; int n=0;
            for (com.threedjava.mesh.Vertex v : o.mesh.vertices()) if (v.selected) { center = center.add(v.position); n++; }
            if (n==0) { for (com.threedjava.mesh.Face f : o.mesh.faces()) if (f.selected) { center = center.add(f.center); n++; } }
            if (n>0) center = center.mul(1.0/n);
            String axis = JOptionPane.showInputDialog(this, "Axis (X/Y/Z)", "Y");
            if (axis == null) return;
            com.threedjava.math.Vec3 nrm = "X".equalsIgnoreCase(axis) ? new com.threedjava.math.Vec3(1,0,0) : "Z".equalsIgnoreCase(axis) ? new com.threedjava.math.Vec3(0,0,1) : new com.threedjava.math.Vec3(0,1,0);
            final com.threedjava.math.Vec3 p = center; final com.threedjava.math.Vec3 nn = nrm;
            applyMeshOp("Bisect", m -> MeshOps.knifePlane(m, p, nn, false));
        }));
        meshTools.add(meshItem("Bridge Selected Faces", "Bridge", MeshOps::bridgeSelectedFaces));
        meshTools.add(meshItem("Poke Faces", "Poke Faces", com.threedjava.mesh.MeshOps::pokeSelectedFaces));
        mesh.add(meshTools);

        JMenu meshNormals = new JMenu("Normals");
        meshNormals.add(meshItem("Recalculate Normals", "Recalculate Normals", MeshOps::recalculateNormals));
        meshNormals.add(meshItem("Flip Normals", "Flip Normals", MeshOps::flipNormals));
        mesh.add(meshNormals);

        JMenu meshCleanup = new JMenu("Cleanup / Merge");
        meshCleanup.add(meshItem("Merge Selected Vertices", "Merge Vertices", MeshOps::mergeSelectedVertices));
        meshCleanup.add(meshItem("Merge by Distance", "Merge by Distance", m -> MeshOps.mergeVerticesByDistance(m, 1e-4)));
        meshCleanup.add(item("Weld by Distance...", 0, 0, e -> { SceneObject o=scene.active(); if(o==null) return; String sv=JOptionPane.showInputDialog(this,"Weld distance epsilon:","0.0001"); if(sv!=null){ try{ final double eps=Double.parseDouble(sv.trim()); applyMeshOp("Weld", m -> com.threedjava.mesh.MeshOps.weldByDistance(m, eps)); } catch(Exception ignored){} } }));
        meshCleanup.add(meshItem("Delete Loose Vertices", "Delete Loose", m -> com.threedjava.mesh.MeshOps.deleteLooseVertices(m)));
        meshCleanup.add(meshItem("Clean Degenerate", "Clean Degenerate", com.threedjava.mesh.MeshOps::cleanDegenerate));
        JMenu del = new JMenu("Delete Selected");
        del.add(item("Vertices", 0, 0, e -> applyMeshOp("Delete Vertices", MeshOps::deleteSelectedVertices)));
        del.add(item("Faces", 0, 0, e -> applyMeshOp("Delete Faces", MeshOps::deleteSelectedFaces)));
        del.add(item("Edges (dissolve faces)", 0, 0, e -> applyMeshOp("Delete Edges", m -> {
            // remove faces touching selected edges, then remove loose edges by rebuild+cleanup
            java.util.Set<Long> edgeKeys = new java.util.HashSet<>();
            for (com.threedjava.mesh.Edge ed : m.edges()) if (ed.selected) edgeKeys.add(((long)Math.min(ed.a,ed.b)<<32) | (long)Math.max(ed.a,ed.b));
            java.util.List<int[]> keep = new java.util.ArrayList<>();
            for (com.threedjava.mesh.Face f : m.faces()) {
                boolean drop=false; int[] v=f.verts; int n=v.length;
                for (int i=0;i<n;i++){ int a=v[i],b=v[(i+1)%n]; long k=((long)Math.min(a,b)<<32)|(long)Math.max(a,b); if(edgeKeys.contains(k)){drop=true;break;} }
                if(!drop) keep.add(v.clone());
            }
            m.clearFaces(); for(int[] fv:keep) m.addFace(fv); m.rebuild();
        })));
        meshCleanup.add(del);
        mesh.add(meshCleanup);

        JMenu meshUtil = new JMenu("Utility");
        meshUtil.add(meshItem("Subdivide", "Subdivide", MeshOps::subdivideSelectedFaces));
        meshUtil.add(meshItem("Triangulate", "Triangulate", MeshOps::triangulate));
        meshUtil.add(meshItem("Array", "Array", m -> MeshOps.array(m, 3, new com.threedjava.math.Vec3(2.5, 0, 0))));
        meshUtil.addSeparator();
        meshUtil.add(meshItem("Mirror X", "Mirror X", m -> MeshOps.mirror(m, Axis.X, true)));
        meshUtil.add(meshItem("Mirror Y", "Mirror Y", m -> MeshOps.mirror(m, Axis.Y, true)));
        meshUtil.add(meshItem("Mirror Z", "Mirror Z", m -> MeshOps.mirror(m, Axis.Z, true)));
        meshUtil.addSeparator();
        meshUtil.add(item("Smooth Vertices...", 0, 0, e -> { SceneObject o=scene.active(); if(o==null) return; String sv=JOptionPane.showInputDialog(this,"Smooth iterations,factor:","1,0.5"); if(sv!=null){ try{ String[] p=sv.split(","); final int it=Integer.parseInt(p[0].trim()); final double f=p.length>1?Double.parseDouble(p[1].trim()):0.5; applyMeshOp("Smooth Vertices", m -> com.threedjava.mesh.MeshOps.smoothVertices(m,it,f)); } catch(Exception ignored){} } }));
        meshUtil.add(item("Shrink/Fatten...", 0, 0, e -> { SceneObject o=scene.active(); if(o==null) return; String sv=JOptionPane.showInputDialog(this,"Shrink/Fatten amount:","0.1"); if(sv!=null){ try{ final double a=Double.parseDouble(sv.trim()); applyMeshOp("Shrink/Fatten", m -> com.threedjava.mesh.MeshOps.shrinkFatten(m,a)); } catch(Exception ignored){} } }));
        meshUtil.add(item("Decimate...", 0, 0, e -> { SceneObject o=scene.active(); if(o==null) return; String sv=JOptionPane.showInputDialog(this,"Decimate ratio (0.1..1):","0.5"); if(sv!=null){ try{ final double r=Double.parseDouble(sv.trim()); applyMeshOp("Decimate", m -> com.threedjava.mesh.MeshOps.decimate(m,r)); } catch(Exception ignored){} } }));
        meshUtil.add(item("Edge/Vertex Slide...", 0, 0, e -> { SceneObject o=scene.active(); if(o==null) return; String sv=JOptionPane.showInputDialog(this,"Slide factor (-1..1):","0.1"); if(sv!=null){ try{ final double f=Double.parseDouble(sv.trim()); applyMeshOp("Edge Slide", m -> com.threedjava.mesh.MeshOps.edgeSlideSelected(m,f)); } catch(Exception ignored){} } }));
        meshUtil.addSeparator();
        JMenu uv = new JMenu("UV");
        uv.add(meshItem("Project Planar XY", "UV Planar XY", m -> com.threedjava.mesh.MeshOps.uvProjectPlanarXY(m, 1.0)));
        uv.add(meshItem("Project Box", "UV Box", m -> com.threedjava.mesh.MeshOps.uvProjectBox(m, 1.0)));
        meshUtil.add(uv);
        meshUtil.addSeparator();
        meshUtil.add(item("Separate Selected Faces", 0, 0, e -> separateSelected()));
        meshUtil.add(item("Separate by Loose Parts", 0, 0, e -> separateLooseParts()));
        mesh.add(meshUtil);

        JMenu meshMods = new JMenu("Modifiers");
        JMenu addMod = new JMenu("Add");
        addMod.add(item("Mirror Modifier (X)", 0, 0, e -> addModifierToActive(() -> new com.threedjava.mesh.MirrorModifier(com.threedjava.mesh.Axis.X), "Mirror")));
        addMod.add(item("Mirror Modifier (Y)", 0, 0, e -> addModifierToActive(() -> new com.threedjava.mesh.MirrorModifier(com.threedjava.mesh.Axis.Y), "Mirror")));
        addMod.add(item("Mirror Modifier (Z)", 0, 0, e -> addModifierToActive(() -> new com.threedjava.mesh.MirrorModifier(com.threedjava.mesh.Axis.Z), "Mirror")));
        addMod.add(item("Subdivision Modifier (1)", 0, 0, e -> addModifierToActive(() -> new com.threedjava.mesh.SubdivisionModifier(1), "Subdivision")));
        addMod.add(item("Subsurf Modifier (Catmull-Clark, 1)", 0, 0, e -> addModifierToActive(() -> { com.threedjava.mesh.SubdivisionModifier sm=new com.threedjava.mesh.SubdivisionModifier(1); sm.catmullClark=true; return sm; }, "Subdivision")));
        addMod.add(item("Array Modifier (3, +2X)", 0, 0, e -> addModifierToActive(() -> new com.threedjava.mesh.ArrayModifier(3, new com.threedjava.math.Vec3(2,0,0)), "Array")));
        addMod.add(item("Bevel Modifier (0.1)", 0, 0, e -> addModifierToActive(() -> new com.threedjava.mesh.BevelModifier(0.1, 0.0), "Bevel")));
        addMod.add(item("Triangulate Modifier", 0, 0, e -> addModifierToActive(com.threedjava.mesh.TriangulateModifier::new, "Triangulate")));
        addMod.add(item("Solidify Modifier (0.1)", 0, 0, e -> addModifierToActive(() -> new com.threedjava.mesh.SolidifyModifier(0.1), "Solidify")));
        addMod.add(item("Smooth Modifier (1,0.5)", 0, 0, e -> addModifierToActive(() -> new com.threedjava.mesh.SmoothModifier(1,0.5), "Smooth")));
        addMod.add(item("Weld Modifier (0.0001)", 0, 0, e -> addModifierToActive(() -> new com.threedjava.mesh.WeldModifier(0.0001), "Weld")));
        addMod.add(item("Displace Modifier (0.2)", 0, 0, e -> addModifierToActive(() -> new com.threedjava.mesh.DisplaceModifier(0.2, 2.0), "Displace")));
        addMod.add(item("Decimate Modifier (0.5)", 0, 0, e -> addModifierToActive(() -> new com.threedjava.mesh.DecimateModifier(0.5), "Decimate")));
        meshMods.add(addMod);
        meshMods.add(item("Manage Modifiers...", 0, 0, e -> manageModifiers()));
        meshMods.add(item("Apply Modifiers", 0, 0, e -> {
            SceneObject o=scene.active(); if(o==null || o.modifiers.isEmpty()) return;
            final com.threedjava.mesh.Mesh before = o.mesh.copy();
            final java.util.List<com.threedjava.mesh.Modifier> mods = new java.util.ArrayList<>(o.modifiers);
            commandStack.execute(new com.threedjava.edit.Command() {
                public String name(){ return "Apply Modifiers"; }
                public void execute(){ o.mesh = o.evaluatedMesh(); o.modifiers.clear(); refreshOutliner(); viewportPanel.repaint(); refreshProps(); }
                public void undo(){ o.mesh = before.copy(); o.modifiers.clear(); o.modifiers.addAll(mods); refreshOutliner(); viewportPanel.repaint(); refreshProps(); }
            });
        }));
        meshMods.add(item("Clear Modifiers", 0, 0, e -> {
            SceneObject o=scene.active(); if(o==null || o.modifiers.isEmpty()) return;
            final java.util.List<com.threedjava.mesh.Modifier> mods = new java.util.ArrayList<>(o.modifiers);
            commandStack.execute(new com.threedjava.edit.Command() {
                public String name(){ return "Clear Modifiers"; }
                public void execute(){ o.modifiers.clear(); viewportPanel.repaint(); refreshOutliner(); refreshProps(); }
                public void undo(){ o.modifiers.clear(); o.modifiers.addAll(mods); viewportPanel.repaint(); refreshOutliner(); refreshProps(); }
            });
        }));
        mesh.add(meshMods);


        JMenu meshBoolean = new JMenu("Boolean (MVP)");
        meshBoolean.add(item("Union", 0, 0, e -> booleanOp(com.threedjava.mesh.MeshOps.BooleanOp.UNION)));
        meshBoolean.add(item("Difference", 0, 0, e -> booleanOp(com.threedjava.mesh.MeshOps.BooleanOp.DIFFERENCE)));
        meshBoolean.add(item("Intersect", 0, 0, e -> booleanOp(com.threedjava.mesh.MeshOps.BooleanOp.INTERSECT)));
        mesh.add(meshBoolean);
        bar.add(mesh);

        JMenu view = new JMenu("View");

        JMenu viewCamera = new JMenu("Camera / Frame");
        viewCamera.add(item("Frame All", KeyEvent.VK_F, 0, e -> viewportPanel.frameAll()));
        viewCamera.add(item("Frame Selected (Numpad .)", 0, 0, e -> viewportPanel.frameSelected()));
        viewCamera.add(item("Reset Camera", 0, 0, e -> { scene.camera().reset(); viewportPanel.repaint(); }));
        viewCamera.add(item("Zoom In", 0, 0, e -> { scene.camera().zoom(1.0/1.1); viewportPanel.repaint(); }));
        viewCamera.add(item("Zoom Out", 0, 0, e -> { scene.camera().zoom(1.1); viewportPanel.repaint(); }));
        viewCamera.addSeparator();
        viewCamera.add(item("Perspective", 0, 0, e -> { scene.camera().orthographic = false; viewportPanel.repaint(); }));
        viewCamera.add(item("Orthographic", 0, 0, e -> { scene.camera().orthographic = true; viewportPanel.repaint(); }));
        viewCamera.add(item("Toggle Perspective/Ortho (Numpad 5)", 0, 0, e -> { scene.camera().orthographic=!scene.camera().orthographic; viewportPanel.repaint(); }));
        JMenu presets = new JMenu("View Presets");
        presets.add(item("Front (Numpad 1)", 0, 0, e -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.FRONT); viewportPanel.repaint(); }));
        presets.add(item("Right (Numpad 3)", 0, 0, e -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.RIGHT); viewportPanel.repaint(); }));
        presets.add(item("Top (Numpad 7)", 0, 0, e -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.TOP); viewportPanel.repaint(); }));
        presets.add(item("Back (Ctrl+Numpad 1)", 0, 0, e -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.BACK); viewportPanel.repaint(); }));
        presets.add(item("Left (Ctrl+Numpad 3)", 0, 0, e -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.LEFT); viewportPanel.repaint(); }));
        presets.add(item("Bottom (Ctrl+Numpad 7)", 0, 0, e -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.BOTTOM); viewportPanel.repaint(); }));
        presets.add(item("User Perspective", 0, 0, e -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.FRONT_RIGHT_TOP_USER); scene.camera().orthographic=false; viewportPanel.repaint(); }));
        viewCamera.add(presets);
        view.add(viewCamera);

        JMenu viewDisplay = new JMenu("Display");
        viewDisplay.add(item("Toggle Grid", 0, 0, e -> { viewportPanel.renderer().style.grid = !viewportPanel.renderer().style.grid; viewportPanel.repaint(); }));
        viewDisplay.add(item("Toggle Axes", 0, 0, e -> { viewportPanel.renderer().style.axes = !viewportPanel.renderer().style.axes; viewportPanel.repaint(); }));
        viewDisplay.add(item("Toggle Backface Culling", 0, 0, e -> { viewportPanel.renderer().style.backfaceCulling = !viewportPanel.renderer().style.backfaceCulling; viewportPanel.repaint(); }));
        viewDisplay.add(item("Toggle Flat Fill (unlit)", 0, 0, e -> { viewportPanel.renderer().style.flatFill = !viewportPanel.renderer().style.flatFill; viewportPanel.repaint(); }));
        viewDisplay.add(item("Toggle Shadows (S11)", 0, 0, e -> { viewportPanel.renderer().style.shadows = !viewportPanel.renderer().style.shadows; viewportPanel.repaint(); }));
        viewDisplay.add(item("Show/Hide Orbit Lines", 0, 0, e -> { toggleOrbitLines(); viewportPanel.repaint(); }));
        viewDisplay.add(item("Toggle Origins", 0, 0, e -> { viewportPanel.renderer().style.showOrigins = !viewportPanel.renderer().style.showOrigins; viewportPanel.repaint(); }));
        viewDisplay.add(item("Toggle 3D Cursor", 0, 0, e -> { viewportPanel.renderer().style.show3dCursor = !viewportPanel.renderer().style.show3dCursor; viewportPanel.repaint(); }));
        viewDisplay.add(item("Toggle Face Normals", 0, 0, e -> { viewportPanel.renderer().style.showNormals = !viewportPanel.renderer().style.showNormals; viewportPanel.repaint(); }));
        viewDisplay.add(item("Toggle Face Orientation", 0, 0, e -> { viewportPanel.renderer().style.faceOrientation = !viewportPanel.renderer().style.faceOrientation; viewportPanel.repaint(); }));
        JMenu solidWire = new JMenu("Solid Wire Overlay");
        solidWire.add(item("Off (Blender-like)", 0, 0, e -> { viewportPanel.renderer().style.solidWireOverlay = com.threedjava.render.RenderStyle.SolidWireOverlay.OFF; viewportPanel.repaint(); updateStatusBar(); }));
        solidWire.add(item("Light Gray", 0, 0, e -> { viewportPanel.renderer().style.solidWireOverlay = com.threedjava.render.RenderStyle.SolidWireOverlay.LIGHT; viewportPanel.repaint(); updateStatusBar(); }));
        solidWire.add(item("Dark", 0, 0, e -> { viewportPanel.renderer().style.solidWireOverlay = com.threedjava.render.RenderStyle.SolidWireOverlay.DARK; viewportPanel.repaint(); updateStatusBar(); }));
        solidWire.add(item("Selected Edges Only", 0, 0, e -> { viewportPanel.renderer().style.solidWireOverlay = com.threedjava.render.RenderStyle.SolidWireOverlay.SELECTED_ONLY; viewportPanel.repaint(); updateStatusBar(); }));
        viewDisplay.add(solidWire);
        view.add(viewDisplay);

        JMenu viewSnap = new JMenu("Snap");
        viewSnap.add(item("Toggle Grid Snap", 0, 0, e -> { viewportPanel.toggleSnap(); viewportPanel.repaint(); }));
        viewSnap.add(item("Set Snap Grid...", 0, 0, e -> {
            String sv = JOptionPane.showInputDialog(this, "Snap grid increment:", String.valueOf(viewportPanel.snapGrid()));
            if (sv == null) return;
            try { viewportPanel.setSnapGrid(Double.parseDouble(sv.trim())); } catch (Exception ignored) {}
        }));
        viewSnap.add(item("Snap Selection to Grid (Ctrl+Shift+S)", 0, 0, e -> snapSelectionToGrid()));
        viewSnap.addSeparator();
        viewSnap.add(item("Selection to Cursor", 0, 0, e -> selectionToCursor()));
        viewSnap.add(item("Cursor to Selected", 0, 0, e -> cursorToSelected()));
        viewSnap.add(item("Cursor to World Origin", 0, 0, e -> { scene.cursor().cursorToOrigin(); viewportPanel.repaint(); }));
        view.add(viewSnap);

        JMenu viewShading = new JMenu("Shading");
        viewShading.add(item("Shade Smooth (Active)", 0, 0, e -> { SceneObject o=scene.active(); if(o==null) return; final boolean old=o.smoothShading; commandStack.execute(new com.threedjava.edit.Command(){ public void execute(){ o.smoothShading=true; viewportPanel.repaint(); refreshProps(); } public void undo(){ o.smoothShading=old; viewportPanel.repaint(); refreshProps(); } public String name(){ return "Shade Smooth"; } }); }));
        viewShading.add(item("Shade Flat (Active)", 0, 0, e -> { SceneObject o=scene.active(); if(o==null) return; final boolean old=o.smoothShading; commandStack.execute(new com.threedjava.edit.Command(){ public void execute(){ o.smoothShading=false; viewportPanel.repaint(); refreshProps(); } public void undo(){ o.smoothShading=old; viewportPanel.repaint(); refreshProps(); } public String name(){ return "Shade Flat"; } }); }));
        viewShading.add(item("Toggle Object Smooth Shading", 0, 0, e -> { SceneObject o = scene.active(); if(o==null) return; final boolean old=o.smoothShading; commandStack.execute(new com.threedjava.edit.Command(){ public void execute(){ o.smoothShading=!old; viewportPanel.repaint(); refreshProps(); } public void undo(){ o.smoothShading=old; viewportPanel.repaint(); refreshProps(); } public String name(){ return "Toggle Smooth Shading"; } }); }));
        viewShading.add(item("Toggle Smooth/Flat Shading (Global)", 0, 0, e -> { viewportPanel.renderer().style.smoothShading = !viewportPanel.renderer().style.smoothShading; viewportPanel.repaint(); }));
        viewShading.addSeparator();
        viewShading.add(item("Set Material Color...", 0, 0, e -> {
            SceneObject o = scene.active(); if (o == null) return;
            java.awt.Color c = javax.swing.JColorChooser.showDialog(this, "Material Color", java.awt.Color.GRAY);
            if (c == null) return;
            final com.threedjava.math.Vec3 old = o.material.albedo;
            final com.threedjava.math.Vec3 neu = new com.threedjava.math.Vec3(c.getRed()/255.0, c.getGreen()/255.0, c.getBlue()/255.0);
            commandStack.execute(new com.threedjava.edit.Command() {
                public String name(){ return "Set Material Color"; }
                public void execute(){ o.material.albedo = neu; viewportPanel.repaint(); refreshProps(); }
                public void undo(){ o.material.albedo = old; viewportPanel.repaint(); refreshProps(); }
            });
        }));
        view.add(viewShading);

        JMenu viewMode = new JMenu("Mode");
        viewMode.add(item("Edit Mode Toggle", KeyEvent.VK_TAB, 0, e -> {
            scene.setEditMode(scene.editMode() == EditMode.OBJECT ? EditMode.EDIT : EditMode.OBJECT);
            setTitle("three_d_java — " + scene.editMode());
            viewportPanel.repaint();
        }));
        JMenu elem = new JMenu("Select Elements");
        for (com.threedjava.scene.ElementMode em : com.threedjava.scene.ElementMode.values()) {
            elem.add(item(em.label(), 0, 0, e -> {
                scene.setEditMode(EditMode.EDIT);
                scene.setElementMode(em);
                viewportPanel.repaint();
            }));
        }
        viewMode.add(elem);
        JMenu renderModeMenu = new JMenu("Render Mode");
        renderModeMenu.add(item("Wireframe", 0, 0, e -> { viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.WIREFRAME; viewportPanel.renderer().style.flatFill = false; viewportPanel.repaint(); updateStatusBar(); }));
        renderModeMenu.add(item("Solid", 0, 0, e -> { viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.SOLID; viewportPanel.renderer().style.flatFill = true; viewportPanel.repaint(); updateStatusBar(); }));
        renderModeMenu.add(item("Solid (shaded)", 0, 0, e -> { viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.SOLID; viewportPanel.renderer().style.flatFill = true; viewportPanel.repaint(); updateStatusBar(); }));
        renderModeMenu.add(item("Edit", 0, 0, e -> { viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.EDIT; viewportPanel.renderer().style.flatFill = false; scene.setEditMode(EditMode.EDIT); viewportPanel.repaint(); updateStatusBar(); }));
        viewMode.add(renderModeMenu);
        view.add(viewMode);

        JMenu elemCmds = new JMenu("Element Commands");
        elemCmds.add(meshItem("Move Selected Vertices +X", "Move Vertex", m -> MeshOps.moveSelectedVertices(m, new com.threedjava.math.Vec3(0.1,0,0))));
        elemCmds.add(meshItem("Flip Selected Faces", "Flip Face", MeshOps::flipSelectedFaces));
        elemCmds.add(meshItem("Extrude Selected Faces", "Extrude Face", m -> MeshOps.extrudeSelectedFaces(m, 0.25)));
        elemCmds.add(meshItem("Inset Selected Faces", "Inset Face", m -> MeshOps.insetSelectedFaces(m, 0.15)));
        elemCmds.add(meshItem("Fill Hole (from boundary edge)", "Fill Hole", m -> {
            int seed = -1;
            for (com.threedjava.mesh.Edge e : m.edges()) if (e.selected && e.isBoundary()) { seed = e.id; break; }
            if (seed < 0) for (com.threedjava.mesh.Edge e : m.edges()) if (e.isBoundary()) { seed = e.id; break; }
            if (seed >= 0) MeshOps.fillHole(m, seed);
        }));
        view.add(elemCmds);

        JMenu viewTransformUi = new JMenu("Transform UI");
        JMenu orientMenu = new JMenu("Transform Orientation");
        for (com.threedjava.scene.TransformOrientation o : com.threedjava.scene.TransformOrientation.values()) {
            orientMenu.add(item(o.label(), 0, 0, e -> { scene.setOrientation(o); viewportPanel.repaint(); }));
        }
        viewTransformUi.add(orientMenu);
        JMenu pivotMenu = new JMenu("Pivot");
        for (com.threedjava.scene.Pivot p : com.threedjava.scene.Pivot.values()) {
            pivotMenu.add(item(p.name(), 0, 0, e -> { scene.setPivot(p); viewportPanel.repaint(); }));
        }
        pivotMenu.addSeparator();
        pivotMenu.add(item("Cursor to Origin", 0, 0, e -> { scene.cursor().cursorToOrigin(); viewportPanel.repaint(); }));
        pivotMenu.add(item("Cursor to Selected", 0, 0, e -> cursorToSelected()));
        pivotMenu.add(item("Selection to Cursor", 0, 0, e -> selectionToCursor()));
        viewTransformUi.add(pivotMenu);
        JMenu peMenu = new JMenu("Proportional Edit");
        peMenu.add(item("Toggle (O)", 0, 0, e -> { scene.setProportionalEdit(!scene.proportionalEdit()); updateStatusBar(); viewportPanel.repaint(); }));
        peMenu.add(item("Set Radius...", 0, 0, e -> { String v = JOptionPane.showInputDialog(this, "Proportional radius:", String.valueOf(scene.proportionalRadius())); if(v!=null){ try{ scene.setProportionalRadius(Double.parseDouble(v.trim())); updateStatusBar(); } catch(Exception ignored){} } }));
        peMenu.add(item("Radius 0.5", 0, 0, e -> { scene.setProportionalRadius(0.5); updateStatusBar(); }));
        peMenu.add(item("Radius 1.0", 0, 0, e -> { scene.setProportionalRadius(1.0); updateStatusBar(); }));
        peMenu.add(item("Radius 2.0", 0, 0, e -> { scene.setProportionalRadius(2.0); updateStatusBar(); }));
        viewTransformUi.add(peMenu);
        JMenu gizmoMenu = new JMenu("Gizmo");
        gizmoMenu.add(item("Move", 0, 0, e -> { viewportPanel.gizmo().setMode(com.threedjava.render.Gizmo.Mode.MOVE); viewportPanel.repaint(); }));
        gizmoMenu.add(item("Rotate", 0, 0, e -> { viewportPanel.gizmo().setMode(com.threedjava.render.Gizmo.Mode.ROTATE); viewportPanel.repaint(); }));
        gizmoMenu.add(item("Scale", 0, 0, e -> { viewportPanel.gizmo().setMode(com.threedjava.render.Gizmo.Mode.SCALE); viewportPanel.repaint(); }));
        gizmoMenu.addSeparator();
        for (com.threedjava.render.Gizmo.Corner c : com.threedjava.render.Gizmo.Corner.values()) {
            gizmoMenu.add(item(c.name(), 0, 0, e -> { viewportPanel.gizmo().setCorner(c); viewportPanel.repaint(); }));
        }
        viewTransformUi.add(gizmoMenu);
        view.add(viewTransformUi);

        JMenu themeMenu = new JMenu("Theme");
        for (Theme t : Theme.values()) {
            themeMenu.add(item(t.label(), 0, 0, e -> applyTheme(t)));
        }
        view.add(themeMenu);
        bar.add(view);

        JMenu select = new JMenu("Select");
        select.add(item("All (A)", 0, 0, e -> { SceneObject o=scene.active(); if(scene.editMode()==com.threedjava.scene.EditMode.EDIT && o!=null){ for(var v:o.mesh.vertices()) v.selected=true; for(var ed:o.mesh.edges()) ed.selected=true; for(var f:o.mesh.faces()) f.selected=true; } else { for(SceneObject so: scene.objects()) so.selected=true; } viewportPanel.repaint(); refreshOutliner(); }));
        select.add(item("None (Alt+A)", 0, 0, e -> { for(SceneObject so: scene.objects()){ so.selected=false; for(var v:so.mesh.vertices()) v.selected=false; for(var ed:so.mesh.edges()) ed.selected=false; for(var f:so.mesh.faces()) f.selected=false; } viewportPanel.repaint(); refreshOutliner(); }));
        select.add(item("Invert (Ctrl+I)", 0, 0, e -> { if(scene.editMode()==com.threedjava.scene.EditMode.EDIT){ SceneObject o=scene.active(); if(o!=null){ var em=scene.elementMode(); if(em==com.threedjava.scene.ElementMode.VERTEX){ for(var v:o.mesh.vertices()) v.selected=!v.selected; } else if(em==com.threedjava.scene.ElementMode.EDGE){ for(var ed:o.mesh.edges()) ed.selected=!ed.selected; } else { for(var f:o.mesh.faces()) f.selected=!f.selected; } } } else { for(SceneObject so: scene.objects()) so.selected=!so.selected; } viewportPanel.repaint(); refreshOutliner(); }));
        select.addSeparator();
        select.add(item("Grow (Ctrl+=)", 0, 0, e -> { SceneObject o=scene.active(); if(o!=null){ com.threedjava.mesh.MeshOps.growSelection(o.mesh); viewportPanel.repaint(); } }));
        select.add(item("Shrink (Ctrl+-)", 0, 0, e -> { SceneObject o=scene.active(); if(o!=null){ com.threedjava.mesh.MeshOps.shrinkSelection(o.mesh); viewportPanel.repaint(); } }));
        JMenu selectByTrait = new JMenu("By Trait / Linked");
        selectByTrait.add(item("Select Linked (Ctrl+L)", 0, 0, e -> { SceneObject o=scene.active(); if(o!=null){ com.threedjava.mesh.MeshOps.selectLinked(o.mesh); viewportPanel.repaint(); } }));
        selectByTrait.add(item("Edge Loop (Alt+L / Alt+Click)", 0, 0, e -> { SceneObject o=scene.active(); if(o!=null){ com.threedjava.mesh.MeshOps.selectEdgeLoop(o.mesh); viewportPanel.repaint(); } }));
        selectByTrait.add(item("Sharp Edges...", 0, 0, e -> { SceneObject o=scene.active(); if(o!=null){ String sv=JOptionPane.showInputDialog(this,"Angle (deg):","30"); if(sv!=null){ try{ com.threedjava.mesh.MeshOps.selectSharpEdges(o.mesh, Double.parseDouble(sv.trim())); viewportPanel.repaint(); }catch(Exception ignored){} } } }));
        selectByTrait.add(item("Random...", 0, 0, e -> { SceneObject o=scene.active(); if(o!=null){ String sv=JOptionPane.showInputDialog(this,"Ratio (0..1):","0.5"); if(sv!=null){ try{ com.threedjava.mesh.MeshOps.selectRandom(o.mesh, Double.parseDouble(sv.trim()), System.currentTimeMillis()); viewportPanel.repaint(); }catch(Exception ignored){} } } }));
        selectByTrait.add(item("Non-Manifold", 0, 0, e -> { SceneObject o=scene.active(); if(o!=null){ com.threedjava.mesh.MeshOps.selectNonManifold(o.mesh); viewportPanel.repaint(); } }));
        selectByTrait.add(item("Boundary (Open Edges)", 0, 0, e -> { SceneObject o=scene.active(); if(o!=null){ com.threedjava.mesh.MeshOps.selectBoundary(o.mesh); viewportPanel.repaint(); } }));
        select.add(selectByTrait);
        bar.add(select);

        JMenu animMenu = new JMenu("Animation");
        animMenu.add(item("Insert Keyframe (I)", 0, 0, e -> { if (timelinePanel.onInsertKeyframe!=null) timelinePanel.onInsertKeyframe.run(); }));
        animMenu.add(item("Delete Keyframe", 0, 0, e -> { if (timelinePanel.onDeleteKeyframe!=null) timelinePanel.onDeleteKeyframe.run(); }));
        animMenu.add(item("Go to Frame...", 0, 0, e -> { String v = JOptionPane.showInputDialog(this, "Frame:", String.valueOf(timelinePanel.animation.currentFrame)); if(v!=null){ try { timelinePanel.clock.scrub(Integer.parseInt(v.trim())); timelinePanel.syncUi(); timelinePanel.onFrame.run(); } catch(Exception ignored){} } }));
        animMenu.add(item("Play/Pause", 0, 0, e -> { timelinePanel.togglePlay(); }));
        animMenu.addSeparator();
        animMenu.add(item("Set Frame Range...", 0, 0, e -> {
            String v = JOptionPane.showInputDialog(this, "Frame count (end frame):", String.valueOf(timelinePanel.animation.frameCount));
            if (v!=null) { try { timelinePanel.animation.frameCount = Math.max(1, Integer.parseInt(v.trim())); timelinePanel.syncUi(); } catch(Exception ignored){} }
        }));
        animMenu.add(item("Set FPS...", 0, 0, e -> {
            String v = JOptionPane.showInputDialog(this, "FPS:", String.valueOf(timelinePanel.animation.fps));
            if (v!=null) { try { timelinePanel.animation.fps = Math.max(1, Integer.parseInt(v.trim())); timelinePanel.syncUi(); } catch(Exception ignored){} }
        }));
        animMenu.addSeparator();
        animMenu.add(item("Toggle Auto Key (MVP)", 0, 0, e -> { scene.setAutoKey(!scene.autoKey()); updateStatusBar(); }));
        animMenu.addSeparator();
        animMenu.add(item("Add Marker", 0, 0, e -> { String name = JOptionPane.showInputDialog(this, "Marker name:", "Marker"); if(name!=null){ String nm = name.trim().isEmpty()?"Marker":name.trim(); commandStack.execute(new com.threedjava.edit.AddMarkerCommand(timelinePanel.animation, timelinePanel.animation.currentFrame, nm)); timelinePanel.syncUi(); } }));
        animMenu.add(item("Delete Marker at Frame", 0, 0, e -> { commandStack.execute(new com.threedjava.edit.RemoveMarkerCommand(timelinePanel.animation, timelinePanel.animation.currentFrame)); timelinePanel.syncUi(); }));
        animMenu.add(item("Clear Markers", 0, 0, e -> { commandStack.execute(new com.threedjava.edit.ClearMarkersCommand(timelinePanel.animation)); timelinePanel.syncUi(); }));
        animMenu.addSeparator();
        JMenu interpMenu = new JMenu("Interpolation");
        for (com.threedjava.animation.Interpolation ip : com.threedjava.animation.Interpolation.values()) {
            interpMenu.add(item(ip.name(), 0, 0, e -> { timelinePanel.animation.interpolation = ip; timelinePanel.syncUi(); }));
        }
        animMenu.add(interpMenu);
        bar.add(animMenu);

        JMenu help = new JMenu("Help");
        help.add(item("Command Search (F3)...", 0, 0, e -> showCommandSearch()));
        help.add(item("Keymap...", 0, 0, e -> showKeymapDialog()));
        help.add(item("Hotkeys...", 0, 0, e -> showHotkeys()));
        bar.add(help);

        return bar;
    }

    private void showCommandSearch() {
        java.util.LinkedHashMap<String, Runnable> actions = new java.util.LinkedHashMap<>();
        actions.put("Add: Cube", () -> addPrimitive(PrimitiveType.CUBE));
        actions.put("Add: UV Sphere", () -> addPrimitive(PrimitiveType.UV_SPHERE));
        actions.put("Add: Cylinder", () -> addPrimitive(PrimitiveType.CYLINDER));
        actions.put("Add: Plane", () -> addPrimitive(PrimitiveType.PLANE));
        actions.put("Object: Duplicate", this::duplicateSelected);
        actions.put("Object: Delete", this::deleteSelected);
        actions.put("Object: Join Selected", this::joinSelected);
        actions.put("Object: Shade Smooth", () -> { SceneObject o=scene.active(); if(o==null) return; final boolean old=o.smoothShading; commandStack.execute(new com.threedjava.edit.Command(){ public void execute(){ o.smoothShading=true; viewportPanel.repaint(); refreshOutliner(); } public void undo(){ o.smoothShading=old; viewportPanel.repaint(); refreshOutliner(); } public String name(){ return "Shade Smooth"; } }); });
        actions.put("Object: Shade Flat", () -> { SceneObject o=scene.active(); if(o==null) return; final boolean old=o.smoothShading; commandStack.execute(new com.threedjava.edit.Command(){ public void execute(){ o.smoothShading=false; viewportPanel.repaint(); refreshOutliner(); } public void undo(){ o.smoothShading=old; viewportPanel.repaint(); refreshOutliner(); } public String name(){ return "Shade Flat"; } }); });
        actions.put("Mesh: Subdivide", () -> applyMeshOp("Subdivide", MeshOps::subdivideSelectedFaces));
        actions.put("Mesh: Triangulate", () -> applyMeshOp("Triangulate", MeshOps::triangulate));
        actions.put("Mesh: Recalculate Normals", () -> applyMeshOp("Recalculate Normals", MeshOps::recalculateNormals));
        actions.put("Mesh: Flip Normals", () -> applyMeshOp("Flip Normals", MeshOps::flipNormals));
        actions.put("Mesh: Merge by Distance", () -> applyMeshOp("Merge by Distance", m -> MeshOps.mergeVerticesByDistance(m, 1e-4)));
        actions.put("Mesh: Separate Loose Parts", this::separateLooseParts);
        actions.put("Mesh: Boolean Union (MVP)", () -> booleanOp(com.threedjava.mesh.MeshOps.BooleanOp.UNION));
        actions.put("Mesh: Boolean Difference (MVP)", () -> booleanOp(com.threedjava.mesh.MeshOps.BooleanOp.DIFFERENCE));
        actions.put("View: Frame All", () -> viewportPanel.frameAll());
        actions.put("View: Frame Selected", () -> viewportPanel.frameSelected());
        actions.put("View: Wireframe", () -> { viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.WIREFRAME; viewportPanel.renderer().style.flatFill=false; viewportPanel.repaint(); updateStatusBar(); });
        actions.put("View: Solid", () -> { viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.SOLID; viewportPanel.renderer().style.flatFill=true; viewportPanel.repaint(); updateStatusBar(); });
        actions.put("View: Solid Wire Overlay Off", () -> { viewportPanel.renderer().style.solidWireOverlay = com.threedjava.render.RenderStyle.SolidWireOverlay.OFF; viewportPanel.repaint(); updateStatusBar(); });
        actions.put("View: Solid Wire Overlay Light", () -> { viewportPanel.renderer().style.solidWireOverlay = com.threedjava.render.RenderStyle.SolidWireOverlay.LIGHT; viewportPanel.repaint(); updateStatusBar(); });
        actions.put("View: Toggle Origins", () -> { viewportPanel.renderer().style.showOrigins = !viewportPanel.renderer().style.showOrigins; viewportPanel.repaint(); });
        actions.put("View: Toggle Face Orientation", () -> { viewportPanel.renderer().style.faceOrientation = !viewportPanel.renderer().style.faceOrientation; viewportPanel.repaint(); });
        actions.put("View: Toggle Normals", () -> { viewportPanel.renderer().style.showNormals = !viewportPanel.renderer().style.showNormals; viewportPanel.repaint(); });
        actions.put("Transform: Orientation Global", () -> { scene.setOrientation(com.threedjava.scene.TransformOrientation.GLOBAL); updateStatusBar(); });
        actions.put("Transform: Orientation Local", () -> { scene.setOrientation(com.threedjava.scene.TransformOrientation.LOCAL); updateStatusBar(); });
        actions.put("Transform: Pivot Cursor", () -> { scene.setPivot(com.threedjava.scene.Pivot.CURSOR); updateStatusBar(); });
        actions.put("Transform: Pivot Selection Center", () -> { scene.setPivot(com.threedjava.scene.Pivot.SELECTION_CENTER); updateStatusBar(); });
        actions.put("Transform: Toggle Proportional Edit", () -> { scene.setProportionalEdit(!scene.proportionalEdit()); updateStatusBar(); viewportPanel.repaint(); });
        actions.put("Transform: Proportional Radius...", () -> { String v = JOptionPane.showInputDialog(this, "Proportional radius:", String.valueOf(scene.proportionalRadius())); if(v!=null){ try{ scene.setProportionalRadius(Double.parseDouble(v.trim())); updateStatusBar(); } catch(Exception ignored){} } });
        actions.put("Animation: Add Marker", () -> { String n = JOptionPane.showInputDialog(this, "Marker name:", "Marker"); if(n!=null){ timelinePanel.animation.addMarker(timelinePanel.animation.currentFrame, n.trim().isEmpty()?"Marker":n.trim()); timelinePanel.syncUi(); } });
        actions.put("Animation: Interpolation Linear", () -> { timelinePanel.animation.interpolation = com.threedjava.animation.Interpolation.LINEAR; timelinePanel.syncUi(); });
        actions.put("Animation: Interpolation Ease In Out", () -> { timelinePanel.animation.interpolation = com.threedjava.animation.Interpolation.EASE_IN_OUT; timelinePanel.syncUi(); });
        actions.put("Render: Current Frame PNG", this::renderCurrentFramePng);
        actions.put("Render: PNG Sequence", this::renderPngSequence);
        actions.put("Render: MP4", this::renderMp4);
        actions.put("File: Save Scene", this::saveScene);
        actions.put("File: Open Scene", this::openScene);

        javax.swing.JTextField filter = new javax.swing.JTextField();
        javax.swing.DefaultListModel<String> model = new javax.swing.DefaultListModel<>();
        for (String k : actions.keySet()) model.addElement(k);
        javax.swing.JList<String> list = new javax.swing.JList<>(model);
        list.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        if (!model.isEmpty()) list.setSelectedIndex(0);
        filter.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            void upd() { String q = filter.getText().toLowerCase(); model.clear(); for (String k : actions.keySet()) if (q.isEmpty() || k.toLowerCase().contains(q)) model.addElement(k); if (!model.isEmpty()) list.setSelectedIndex(0); }
            public void insertUpdate(javax.swing.event.DocumentEvent e) { upd(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { upd(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { upd(); }
        });
        javax.swing.JPanel panel = new javax.swing.JPanel(new java.awt.BorderLayout(4,4));
        panel.add(new javax.swing.JLabel("Search command (F3):"), java.awt.BorderLayout.NORTH);
        panel.add(filter, java.awt.BorderLayout.CENTER);
        panel.add(new javax.swing.JScrollPane(list), java.awt.BorderLayout.SOUTH);
        panel.setPreferredSize(new java.awt.Dimension(520, 360));
        int r = JOptionPane.showConfirmDialog(this, panel, "Command Search", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (r == JOptionPane.OK_OPTION) {
            String sel = list.getSelectedValue();
            if (sel != null) { Runnable run = actions.get(sel); if (run != null) run.run(); }
        }
    }

    private void showKeymapDialog() {
        try { keymap.load(keymap.defaultFile()); } catch (Exception ignored) {}
        java.util.List<String> actions = new java.util.ArrayList<>(keymap.bindings().keySet());
        java.util.Collections.sort(actions);
        String[] cols = {"Action", "Binding"};
        Object[][] data = new Object[actions.size()][2];
        for (int i=0;i<actions.size();i++) { String a = actions.get(i); data[i][0]=a; data[i][1]=String.valueOf(keymap.keyFor(a)); }
        javax.swing.table.DefaultTableModel model = new javax.swing.table.DefaultTableModel(data, cols) { public boolean isCellEditable(int r,int c){ return c==1; } };
        javax.swing.JTable table = new javax.swing.JTable(model);
        int r = JOptionPane.showConfirmDialog(this, new javax.swing.JScrollPane(table), "Keymap (MVP - edit binding text, e.g. control G)", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (r != JOptionPane.OK_OPTION) return;
        java.util.Map<String,String> seen = new java.util.HashMap<>();
        StringBuilder conflicts = new StringBuilder();
        for (int i=0;i<model.getRowCount();i++) {
            String action = String.valueOf(model.getValueAt(i,0));
            String bind = String.valueOf(model.getValueAt(i,1)).trim();
            if (bind.isEmpty() || "null".equals(bind)) continue;
            if (seen.containsKey(bind)) conflicts.append(bind).append(": ").append(seen.get(bind)).append(" / ").append(action).append("\n");
            seen.put(bind, action);
            javax.swing.KeyStroke ks = javax.swing.KeyStroke.getKeyStroke(bind);
            if (ks != null) keymap.bind(action, ks);
        }
        if (conflicts.length() > 0) {
            JOptionPane.showMessageDialog(this, "Keymap conflicts (saved anyway):\n" + conflicts, "Keymap conflicts", JOptionPane.WARNING_MESSAGE);
        }
        try { keymap.save(keymap.defaultFile()); JOptionPane.showMessageDialog(this, "Saved keymap to " + keymap.defaultFile()); }
        catch (Exception ex) { JOptionPane.showMessageDialog(this, "Could not save keymap: " + ex.getMessage(), "Keymap", JOptionPane.WARNING_MESSAGE); }
    }

    private void showHotkeys() {
        String msg = String.join("\n",
            "Navigation: MMB orbit, Shift+MMB pan, Wheel zoom, F frame, Home frame all, Numpad ./0 frame selected",
            "Views: Numpad 1/3/7 Front/Right/Top, Ctrl+Numpad opposite, Numpad 5 persp/ortho",
            "Transform: G move, R rotate, S scale, X/Y/Z axis, Shift+S snap toggle",
            "Edit: Tab edit mode, 1/2/3 Vertex/Edge/Face, A select toggle, Alt+A deselect, Ctrl+I invert, Ctrl+L select linked, Alt+L edge loop, Alt+click face/edge loop",
            "Mesh: E extrude, I inset, Ctrl+B bevel, Ctrl+R loop cut, K knife, M merge, P separate, Alt+F make face, Ctrl+Shift+N normals, Ctrl+F face menu, W specials",
            "Objects: Shift+A add, Shift+D duplicate, X/Delete delete, H hide, Alt+H unhide, Shift+H hide unselected, Ctrl+J join, F2 rename",
            "UI: N properties panel, Shift+Z wireframe/solid toggle, F1 hotkeys, F3 command search",
            "MCP: run with --mcp-tcp <port> --log <file>"
        );
        javax.swing.JTextArea ta = new javax.swing.JTextArea(msg, 12, 70);
        ta.setEditable(false);
        ta.setLineWrap(true);
        ta.setWrapStyleWord(true);
        JOptionPane.showMessageDialog(this, new javax.swing.JScrollPane(ta), "Hotkeys", JOptionPane.INFORMATION_MESSAGE);
    }

    private JMenuItem item(String label, int key, int modifiers, java.awt.event.ActionListener l) {
        JMenuItem it = new JMenuItem(label);
        if (key != 0) it.setAccelerator(KeyStroke.getKeyStroke(key, modifiers));
        it.addActionListener(l);
        return it;
    }

    private JMenuItem meshItem(String label, String commandName, java.util.function.Consumer<com.threedjava.mesh.Mesh> op) {
        JMenuItem it = new JMenuItem(label);
        it.addActionListener(e -> applyMeshOp(commandName, op));
        return it;
    }

    // ---------------------------------------------------------------- toolbar

    private javax.swing.JComponent buildViewportHeader() {
        javax.swing.JToolBar bar = new javax.swing.JToolBar();
        bar.setFloatable(false);
        bar.add(new javax.swing.JLabel(" Orientation: "));
        orientationCombo = new javax.swing.JComboBox<>(com.threedjava.scene.TransformOrientation.values());
        orientationCombo.setSelectedItem(scene.orientation());
        orientationCombo.addActionListener(e -> { if (syncingUi) return; Object v = orientationCombo.getSelectedItem(); if (v instanceof com.threedjava.scene.TransformOrientation o) { scene.setOrientation(o); updateStatusBar(); viewportPanel.repaint(); } });
        bar.add(orientationCombo);
        bar.addSeparator();
        bar.add(new javax.swing.JLabel(" Pivot: "));
        pivotCombo = new javax.swing.JComboBox<>(com.threedjava.scene.Pivot.values());
        pivotCombo.setSelectedItem(scene.pivot());
        pivotCombo.addActionListener(e -> { if (syncingUi) return; Object v = pivotCombo.getSelectedItem(); if (v instanceof com.threedjava.scene.Pivot p) { scene.setPivot(p); updateStatusBar(); viewportPanel.repaint(); } });
        bar.add(pivotCombo);
        bar.addSeparator();
        bar.add(new javax.swing.JLabel(" Shading: "));
        shadingCombo = new javax.swing.JComboBox<>(new String[]{"Wireframe","Solid","Solid+Wire","Solid (Selected Wire)"});
        shadingCombo.addActionListener(e -> {
            if (syncingUi) return;
            String v = String.valueOf(shadingCombo.getSelectedItem());
            if ("Wireframe".equals(v)) { viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.WIREFRAME; viewportPanel.renderer().style.flatFill=false; viewportPanel.renderer().style.solidWireOverlay = com.threedjava.render.RenderStyle.SolidWireOverlay.OFF; }
            else if ("Solid".equals(v)) { viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.SOLID; viewportPanel.renderer().style.flatFill=true; viewportPanel.renderer().style.solidWireOverlay = com.threedjava.render.RenderStyle.SolidWireOverlay.OFF; }
            else if ("Solid+Wire".equals(v)) { viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.SOLID; viewportPanel.renderer().style.flatFill=true; viewportPanel.renderer().style.solidWireOverlay = com.threedjava.render.RenderStyle.SolidWireOverlay.LIGHT; }
            else { viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.SOLID; viewportPanel.renderer().style.flatFill=true; viewportPanel.renderer().style.solidWireOverlay = com.threedjava.render.RenderStyle.SolidWireOverlay.SELECTED_ONLY; }
            viewportPanel.repaint(); updateStatusBar();
        });
        bar.add(shadingCombo);
        bar.addSeparator();
        snapCheck = new javax.swing.JCheckBox("Snap", viewportPanel.isSnapEnabled());
        snapCheck.addActionListener(e -> { if (syncingUi) return; if (snapCheck.isSelected() != viewportPanel.isSnapEnabled()) viewportPanel.toggleSnap(); viewportPanel.repaint(); updateStatusBar(); });
        bar.add(snapCheck);
        bar.addSeparator();
        propEditCheck = new javax.swing.JCheckBox("Proportional", scene.proportionalEdit());
        propEditCheck.addActionListener(e -> { if (syncingUi) return; scene.setProportionalEdit(propEditCheck.isSelected()); viewportPanel.repaint(); updateStatusBar(); });
        bar.add(propEditCheck);
        autoKeyCheck = new javax.swing.JCheckBox("Auto Key", scene.autoKey());
        autoKeyCheck.addActionListener(e -> { if (syncingUi) return; scene.setAutoKey(autoKeyCheck.isSelected()); updateStatusBar(); });
        bar.add(autoKeyCheck);
        return bar;
    }

    private JToolBar buildToolBar() {
        JToolBar bar = new JToolBar("Tools");
        bar.setFloatable(false);
        bar.add(toolButton("Select", e -> viewportPanel.toolManager().setActiveTool(new com.threedjava.edit.tools.SelectTool())));
        bar.add(toolButton("Move (G)", e -> viewportPanel.toolManager().setActiveTool(new com.threedjava.edit.tools.MoveTool())));
        bar.add(toolButton("Rotate (R)", e -> viewportPanel.activateRotateTool()));
        bar.add(toolButton("Scale (S)", e -> viewportPanel.toolManager().setActiveTool(new com.threedjava.edit.tools.ScaleTool())));
        bar.addSeparator();
        bar.add(toolButton("+Cube", e -> addPrimitive(PrimitiveType.CUBE)));
        bar.add(toolButton("+Sphere", e -> addPrimitive(PrimitiveType.UV_SPHERE)));
        bar.add(toolButton("+Cylinder", e -> addPrimitive(PrimitiveType.CYLINDER)));
        bar.addSeparator();
        bar.add(toolButton("Extrude", e -> applyMeshOp("Extrude Face", m -> MeshOps.extrudeFace(m, firstFace(m), 0.25))));
        bar.add(toolButton("Subdivide", e -> applyMeshOp("Subdivide", MeshOps::subdivideLinear)));
        bar.addSeparator();
        bar.add(toolButton("Undo", e -> viewportPanel.undo()));
        bar.add(toolButton("Redo", e -> viewportPanel.redo()));
        bar.add(toolButton("Frame", e -> viewportPanel.frameAll()));
        return bar;
    }

    private javax.swing.JToolBar buildLeftToolBar() {
        javax.swing.JToolBar bar = new javax.swing.JToolBar("Tools", javax.swing.JToolBar.VERTICAL);
        bar.setFloatable(false);
        // transform tools
        bar.add(iconButton("select", "Select (Box)", e -> viewportPanel.activateSelectTool()));
        bar.add(iconButton("move", "Move (G)", e -> viewportPanel.activateTransformTool(com.threedjava.edit.TransformSession.Mode.GRAB)));
        bar.add(iconButton("rotate", "Rotate (R)", e -> viewportPanel.activateTransformTool(com.threedjava.edit.TransformSession.Mode.ROTATE)));
        bar.add(iconButton("scale", "Scale (S)", e -> viewportPanel.activateTransformTool(com.threedjava.edit.TransformSession.Mode.SCALE)));
        bar.addSeparator();
        // element selection modes
        bar.add(iconButton("select-vertex", "Select Vertex (1)", e -> selectElementMode(com.threedjava.scene.ElementMode.VERTEX)));
        bar.add(iconButton("select-edge", "Select Edge (2)", e -> selectElementMode(com.threedjava.scene.ElementMode.EDGE)));
        bar.add(iconButton("select-hole", "Select Face (3)", e -> selectElementMode(com.threedjava.scene.ElementMode.FACE)));
        bar.addSeparator();
        // edit/object
        bar.add(iconButton("edit", "Edit Mode (Tab)", e -> { scene.setEditMode(scene.editMode()==EditMode.OBJECT?EditMode.EDIT:EditMode.OBJECT); viewportPanel.repaint(); }));
        bar.add(iconButton("object", "Object Mode", e -> { scene.setEditMode(EditMode.OBJECT); viewportPanel.repaint(); }));
        bar.addSeparator();
        // common ops
        bar.add(iconButton("undo", "Undo (Ctrl+Z)", e -> viewportPanel.undo()));
        bar.add(iconButton("redo", "Redo (Ctrl+Y)", e -> viewportPanel.redo()));
        bar.add(iconButton("duplicate", "Duplicate (Shift+D)", e -> duplicateSelected()));
        bar.add(iconButton("delete", "Delete (X)", e -> deleteSelected()));
        bar.addSeparator();
        // mesh ops
        bar.add(iconButton("extrude", "Extrude", e -> applyMeshOp("Extrude", m -> MeshOps.extrudeSelectedFaces(m, 0.25))));
        bar.add(iconButton("subdivide", "Subdivide", e -> applyMeshOp("Subdivide", MeshOps::subdivideSelectedFaces)));
        bar.add(iconButton("loopcut", "Loop Cut", e -> applyMeshOp("Loop Cut", m -> { int seed=-1; for (com.threedjava.mesh.Edge ed:m.edges()) if(ed.selected){seed=ed.id;break;} if(seed<0&&m.edgeCount()>0) seed=m.edges().get(0).id; MeshOps.loopCut(m,seed);} )));
        bar.add(iconButton("merge", "Merge Selected", e -> applyMeshOp("Merge Vertices", MeshOps::mergeSelectedVertices)));
        bar.add(iconButton("knife", "Knife (Plane)", e -> {
            String axis = JOptionPane.showInputDialog(this, "Axis (X/Y/Z)", "X");
            if (axis == null) return;
            double offset = askDouble("Plane offset", 0.0);
            com.threedjava.math.Vec3 n = "Y".equalsIgnoreCase(axis) ? new com.threedjava.math.Vec3(0,1,0) : "Z".equalsIgnoreCase(axis) ? new com.threedjava.math.Vec3(0,0,1) : new com.threedjava.math.Vec3(1,0,0);
            applyMeshOp("Knife Cut", m -> MeshOps.knifePlane(m, n.mul(offset), n));
        }));
        bar.addSeparator();
        // view/render shortcuts
        bar.add(iconButton("frame", "Frame All (F)", e -> viewportPanel.frameAll()));
        bar.add(iconButton("wire", "Wireframe", e -> { viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.WIREFRAME; viewportPanel.renderer().style.flatFill=false; viewportPanel.repaint(); }));
        bar.add(iconButton("solid", "Solid", e -> { viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.SOLID; viewportPanel.renderer().style.flatFill=true; viewportPanel.repaint(); }));
        bar.add(iconButton("shade", "Edit Render", e -> { viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.EDIT; scene.setEditMode(EditMode.EDIT); viewportPanel.repaint(); }));
        bar.addSeparator();
        // add primitives popup
        javax.swing.JPopupMenu addMenu = new javax.swing.JPopupMenu();
        for (PrimitiveType t : PrimitiveType.values()) {
            javax.swing.JMenuItem mi = new javax.swing.JMenuItem(t.label());
            mi.addActionListener(e -> addPrimitive(t));
            addMenu.add(mi);
        }
        javax.swing.JButton addBtn = iconButton("add", "Add Primitive", null);
        addBtn.addActionListener(e -> addMenu.show(addBtn, addBtn.getWidth(), 0));
        bar.add(addBtn);
        return bar;
    }

    private javax.swing.JButton iconButton(String id, String tooltip, java.awt.event.ActionListener l) {
        javax.swing.JButton b = new javax.swing.JButton(tooltip, ToolbarIcons.forCommand(id));
        b.setToolTipText(tooltip);
        b.setFocusable(false);
        b.setOpaque(true);
        b.setBorderPainted(true);
        b.setContentAreaFilled(true);
        b.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        b.setIconTextGap(6);
        b.setPreferredSize(new java.awt.Dimension(150, 32));
        b.setMinimumSize(new java.awt.Dimension(150, 32));
        b.setMargin(new java.awt.Insets(2, 6, 2, 6));
        if (l != null) b.addActionListener(l);
        return b;
    }

    private JButton toolButton(String label, java.awt.event.ActionListener l) {
        JButton b = new JButton(label);
        b.setHorizontalAlignment(SwingConstants.CENTER);
        b.addActionListener(l);
        return b;
    }

    // ---------------------------------------------------------------- actions

    private void maybeAutoKey(SceneObject o) {
        // fallback for cases where command bundling is not practical
        if (!scene.autoKey() || o == null) return;
        timelinePanel.animation.insertKeyframe(o.name, timelinePanel.animation.currentFrame, o.transform);
        timelinePanel.syncUi();
    }

    private void executeTransformCommand(SceneObject o, com.threedjava.scene.Transform before, com.threedjava.scene.Transform after, String name) {
        if (o == null) return;
        com.threedjava.edit.TransformCommand cmd = new com.threedjava.edit.TransformCommand(o, before, after, name);
        if (scene.autoKey()) {
            com.threedjava.edit.InsertKeyframeCommand kcmd = com.threedjava.edit.InsertKeyframeCommand.capture(
                    timelinePanel.animation, o.name, timelinePanel.animation.currentFrame, after);
            commandStack.execute(new com.threedjava.edit.CompositeCommand(name, java.util.List.of(cmd, kcmd)));
            timelinePanel.syncUi();
        } else {
            commandStack.execute(cmd);
        }
        viewportPanel.repaint(); refreshProps();
    }

    private void executeCommandWithAutoKey(com.threedjava.edit.Command cmd, SceneObject o) {
        if (cmd == null) return;
        if (scene.autoKey() && o != null) {
            com.threedjava.edit.InsertKeyframeCommand kcmd = com.threedjava.edit.InsertKeyframeCommand.captureFromObject(
                    timelinePanel.animation, o, timelinePanel.animation.currentFrame);
            commandStack.execute(new com.threedjava.edit.CompositeCommand(cmd.name(), java.util.List.of(cmd, kcmd)));
            timelinePanel.syncUi();
        } else {
            commandStack.execute(cmd);
        }
    }

    private void clearTransform(boolean loc, boolean rot, boolean scl) {
        SceneObject o = scene.active(); if (o == null) return;
        final com.threedjava.scene.Transform before = o.transform.copy();
        final com.threedjava.scene.Transform after = o.transform.copy();
        if (loc) after.position = com.threedjava.math.Vec3.ZERO;
        if (rot) after.rotation = com.threedjava.math.Vec3.ZERO;
        if (scl) after.scale = new com.threedjava.math.Vec3(1,1,1);
        executeTransformCommand(o, before, after, "Clear Transform");
    }

    private void cursorToSelected() {
        SceneObject o=scene.active(); if(o==null) return;
        com.threedjava.math.Vec3 p = o.mesh.bounds().center();
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            double x=0,y=0,z=0; int n=0;
            for (com.threedjava.mesh.Vertex v: o.mesh.vertices()) if (v.selected) { x+=v.position.x; y+=v.position.y; z+=v.position.z; n++; }
            if (n>0) p = new com.threedjava.math.Vec3(x/n,y/n,z/n);
        }
        scene.cursor().cursorToSelection(o.modelMatrix().transformPoint(p));
        viewportPanel.repaint();
    }

    private void selectionToCursor() {
        SceneObject o=scene.active(); if(o==null) return;
        final com.threedjava.math.Vec3 target = scene.cursor().position;
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            final com.threedjava.math.Vec3 local = o.modelMatrix().inverse().transformPoint(target);
            applyMeshOp("Selection to Cursor", m -> {
                boolean any=false; for (com.threedjava.mesh.Vertex v: m.vertices()) if (v.selected) { any=true; break; }
                for (com.threedjava.mesh.Vertex v: m.vertices()) if (!any || v.selected) v.position = local;
            });
        } else {
            final java.util.List<SceneObject> objs = new java.util.ArrayList<>(scene.selectedObjects());
            if (objs.isEmpty()) return;
            final java.util.List<com.threedjava.scene.Transform> befores = new java.util.ArrayList<>();
            for (SceneObject so : objs) befores.add(so.transform.copy());
            commandStack.execute(new com.threedjava.edit.Command() {
                public void execute() { for (SceneObject so : objs) { so.transform.position = target; } updateStatusBar(); refreshProps(); refreshOutliner(); viewportPanel.repaint(); }
                public void undo() { for (int i = 0; i < objs.size(); i++) objs.get(i).transform.copyFrom(befores.get(i)); updateStatusBar(); refreshProps(); refreshOutliner(); viewportPanel.repaint(); }
                public String name() { return "Selection to Cursor"; }
            });
        }
    }

    private void snapSelectionToGrid() {
        final double g = viewportPanel.snapGrid();
        SceneObject active = scene.active();
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT && active != null) {
            applyMeshOp("Snap to Grid", m -> {
                boolean any=false; for (com.threedjava.mesh.Vertex v: m.vertices()) if (v.selected) { any=true; break; }
                for (com.threedjava.mesh.Vertex v: m.vertices()) {
                    if (any && !v.selected) continue;
                    com.threedjava.math.Vec3 p = v.position;
                    v.position = new com.threedjava.math.Vec3(Math.round(p.x/g)*g, Math.round(p.y/g)*g, Math.round(p.z/g)*g);
                }
            });
            return;
        }
        final java.util.List<SceneObject> objs = new java.util.ArrayList<>(scene.selectedObjects());
        if (objs.isEmpty()) return;
        final java.util.List<com.threedjava.math.Vec3> before = new java.util.ArrayList<>();
        for (SceneObject o : objs) before.add(o.transform.position);
        com.threedjava.edit.Command cmd = new com.threedjava.edit.Command() {
            public String name(){ return "Snap to Grid"; }
            public void execute() {
                for (int i=0;i<objs.size();i++) { SceneObject o = objs.get(i); com.threedjava.math.Vec3 p=o.transform.position; o.transform.position = new com.threedjava.math.Vec3(Math.round(p.x/g)*g, Math.round(p.y/g)*g, Math.round(p.z/g)*g); }
                refreshOutliner(); viewportPanel.repaint(); refreshProps();
            }
            public void undo() {
                for (int i=0;i<objs.size();i++) objs.get(i).transform.position = before.get(i);
                refreshOutliner(); viewportPanel.repaint(); refreshProps();
            }
        };
        if (scene.autoKey()) {
            java.util.List<com.threedjava.edit.Command> all = new java.util.ArrayList<>();
            all.add(cmd);
            for (SceneObject o : objs) all.add(com.threedjava.edit.InsertKeyframeCommand.captureFromObject(timelinePanel.animation, o, timelinePanel.animation.currentFrame));
            commandStack.execute(new com.threedjava.edit.CompositeCommand(cmd.name(), all));
            timelinePanel.syncUi();
        } else {
            commandStack.execute(cmd);
        }
    }

    private void applyTransformFromProps() {
        SceneObject o = scene.active(); if (o == null) return;
        try {
            final com.threedjava.scene.Transform before = o.transform.copy();
            final com.threedjava.scene.Transform after = o.transform.copy();
            after.position = new com.threedjava.math.Vec3(Double.parseDouble(propPX.getText()), Double.parseDouble(propPY.getText()), Double.parseDouble(propPZ.getText()));
            after.rotation = new com.threedjava.math.Vec3(Double.parseDouble(propRX.getText()), Double.parseDouble(propRY.getText()), Double.parseDouble(propRZ.getText()));
            after.scale = new com.threedjava.math.Vec3(Double.parseDouble(propSX.getText()), Double.parseDouble(propSY.getText()), Double.parseDouble(propSZ.getText()));
            executeTransformCommand(o, before, after, "Set Transform");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Invalid transform values: " + ex.getMessage());
        }
    }

    private void setTransformDialog() {
        SceneObject o = scene.active(); if (o == null) return;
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
        if (JOptionPane.showConfirmDialog(this, msg, "Set Transform", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        try {
            final com.threedjava.scene.Transform before = o.transform.copy();
            final com.threedjava.scene.Transform after = o.transform.copy();
            after.position = new com.threedjava.math.Vec3(Double.parseDouble(px.getText()),Double.parseDouble(py.getText()),Double.parseDouble(pz.getText()));
            after.rotation = new com.threedjava.math.Vec3(Double.parseDouble(rx.getText()),Double.parseDouble(ry.getText()),Double.parseDouble(rz.getText()));
            after.scale = new com.threedjava.math.Vec3(Double.parseDouble(sx.getText()),Double.parseDouble(sy.getText()),Double.parseDouble(sz.getText()));
            executeTransformCommand(o, before, after, "Set Transform");
        } catch (Exception ignored) {}
    }

    private void showQuickAddMenu() {
        javax.swing.JPopupMenu m = new javax.swing.JPopupMenu("Add");
        for (PrimitiveType t : PrimitiveType.values()) {
            javax.swing.JMenuItem mi = new javax.swing.JMenuItem(t.label());
            mi.addActionListener(e -> addPrimitive(t));
            m.add(mi);
        }
        m.show(viewportPanel, viewportPanel.getWidth()/2, viewportPanel.getHeight()/2);
    }

    private void addPrimitive(PrimitiveType type) {
        String name = type.label() + "_" + (scene.objects().size() + 1);
        viewportPanel.execute(new AddPrimitiveCommand(scene, type, name));
        viewportPanel.frameSelected();
        viewportPanel.repaint();
    }

    private void applyMeshOp(String name, java.util.function.Consumer<com.threedjava.mesh.Mesh> op) {
        SceneObject obj = scene.active();
        if (obj == null) return;
        viewportPanel.execute(new MeshEditCommand(obj, name, op));
    }

    private void hideSelected() {
        java.util.List<SceneObject> targets = new java.util.ArrayList<>(scene.selectedObjects());
        if (targets.isEmpty()) return;
        commandStack.execute(new com.threedjava.edit.Command() {
            public String name(){ return "Hide"; }
            public void execute(){ for (SceneObject o: targets) o.visible=false; refreshOutliner(); viewportPanel.repaint(); }
            public void undo(){ for (SceneObject o: targets) o.visible=true; refreshOutliner(); viewportPanel.repaint(); }
        });
    }
    private void hideUnselected() {
        java.util.List<SceneObject> targets = new java.util.ArrayList<>();
        for (SceneObject o : scene.objects()) if (!o.selected) targets.add(o);
        if (targets.isEmpty()) return;
        commandStack.execute(new com.threedjava.edit.Command() {
            public String name(){ return "Hide Unselected"; }
            public void execute(){ for (SceneObject o: targets) o.visible=false; refreshOutliner(); viewportPanel.repaint(); }
            public void undo(){ for (SceneObject o: targets) o.visible=true; refreshOutliner(); viewportPanel.repaint(); }
        });
    }
    private void unhideAll() {
        java.util.List<SceneObject> targets = new java.util.ArrayList<>();
        for (SceneObject o : scene.objects()) if (!o.visible) targets.add(o);
        if (targets.isEmpty()) return;
        commandStack.execute(new com.threedjava.edit.Command() {
            public String name(){ return "Unhide All"; }
            public void execute(){ for (SceneObject o: targets) o.visible=true; refreshOutliner(); viewportPanel.repaint(); }
            public void undo(){ for (SceneObject o: targets) o.visible=false; refreshOutliner(); viewportPanel.repaint(); }
        });
    }

    private void renameSelected() {
        SceneObject o = scene.active();
        if (o == null) return;
        String name = JOptionPane.showInputDialog(this, "Rename object:", o.name);
        if (name == null) return;
        final String newName = name.trim();
        if (newName.isEmpty() || newName.equals(o.name)) return;
        final String oldName = o.name;
        commandStack.execute(new com.threedjava.edit.Command() {
            public String name(){ return "Rename"; }
            public void execute(){ renameObject(o, oldName, newName); }
            public void undo(){ renameObject(o, newName, oldName); }
        });
    }

    private void renameObject(SceneObject o, String from, String to) {
        if (timelinePanel.animation.tracks().containsKey(from)) {
            java.util.List<com.threedjava.animation.Keyframe> ks = timelinePanel.animation.tracks().remove(from);
            timelinePanel.animation.tracks().put(to, ks);
        }
        o.name = to;
        refreshOutliner(); viewportPanel.repaint();
    }

    private void duplicateSelected() {
        SceneObject obj = scene.active();
        if (obj == null) return;
        viewportPanel.execute(new com.threedjava.edit.DuplicateObjectCommand(scene, obj, timelinePanel.animation));
        // Blender-like: immediately enter Grab so user can place the duplicate
        viewportPanel.activateTransformTool(com.threedjava.edit.TransformSession.Mode.GRAB);
        refreshOutliner();
        viewportPanel.requestFocusInWindow();
    }

    private void addModifierToActive(java.util.function.Supplier<com.threedjava.mesh.Modifier> sup, String name) {
        SceneObject o = scene.active(); if (o == null) return;
        final com.threedjava.mesh.Modifier mod = sup.get();
        commandStack.execute(new com.threedjava.edit.Command() {
            public String name(){ return "Add " + name; }
            public void execute(){ o.modifiers.add(mod); viewportPanel.repaint(); refreshOutliner(); refreshProps(); }
            public void undo(){ o.modifiers.remove(mod); viewportPanel.repaint(); refreshOutliner(); refreshProps(); }
        });
    }

    private static void setModifierEnabled(com.threedjava.mesh.Modifier m, boolean enabled) {
        try {
            java.lang.reflect.Field f = m.getClass().getField("enabled");
            f.setBoolean(m, enabled);
        } catch (Exception ignored) {
            // fallback: no-op
        }
    }

    private void manageModifiers() {
        SceneObject o = scene.active();
        if (o == null) return;
        if (o.modifiers.isEmpty()) { JOptionPane.showMessageDialog(this, "No modifiers on " + o.name); return; }
        String[] names = new String[o.modifiers.size()];
        for (int i=0;i<o.modifiers.size();i++) names[i] = (i+1) + ". " + o.modifiers.get(i).name() + (o.modifiers.get(i).enabled()?"":" (off)");
        String sel = (String) JOptionPane.showInputDialog(this, "Select modifier to toggle/remove:", "Modifiers",
                JOptionPane.PLAIN_MESSAGE, null, names, names[0]);
        if (sel == null) return;
        int idx = 0; try { idx = Integer.parseInt(sel.substring(0, sel.indexOf('.'))) - 1; } catch (Exception ignored) {}
        if (idx < 0 || idx >= o.modifiers.size()) return;
        String[] actions = {"Toggle Enable", "Edit Params", "Remove", "Move Up", "Move Down", "Cancel"};
        int a = JOptionPane.showOptionDialog(this, "Action for " + o.modifiers.get(idx).name(), "Modifier",
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, actions, actions[0]);
        if (a == 1) {
            final byte[] before = snapshotState();
            editModifierParams(o.modifiers.get(idx));
            final byte[] after = snapshotState();
            if (!java.util.Arrays.equals(before, after)) {
                restoreState(before);
                commandStack.execute(new com.threedjava.edit.Command() {
                    public void execute(){ restoreState(after); }
                    public void undo(){ restoreState(before); }
                    public String name(){ return "Edit Modifier"; }
                });
            }
            viewportPanel.repaint(); refreshOutliner(); refreshProps(); return;
        }
        final byte[] before = snapshotState();
        boolean changed = false;
        if (a == 0) { try { java.lang.reflect.Field f = o.modifiers.get(idx).getClass().getField("enabled"); f.setBoolean(o.modifiers.get(idx), !f.getBoolean(o.modifiers.get(idx))); changed = true; } catch (Exception ignored) {} }
        else if (a == 2) { o.modifiers.remove(idx); changed = true; }
        else if (a == 3 && idx > 0) { o.modifiers.add(idx-1, o.modifiers.remove(idx)); changed = true; }
        else if (a == 4 && idx < o.modifiers.size()-1) { o.modifiers.add(idx+1, o.modifiers.remove(idx)); changed = true; }
        if (changed) {
            final byte[] after = snapshotState();
            restoreState(before);
            commandStack.execute(new com.threedjava.edit.Command() {
                public void execute(){ restoreState(after); }
                public void undo(){ restoreState(before); }
                public String name(){ return "Edit Modifier"; }
            });
        }
        viewportPanel.repaint(); refreshOutliner(); refreshProps();
    }

    private void editModifierParams(com.threedjava.mesh.Modifier m) {
        try {
            if (m instanceof com.threedjava.mesh.ArrayModifier am) {
                String s = JOptionPane.showInputDialog(this, "count,dx,dy,dz:", am.count + "," + am.offset.x + "," + am.offset.y + "," + am.offset.z);
                if (s==null) return; String[] p=s.split(","); am.count=Integer.parseInt(p[0].trim()); am.offset=new com.threedjava.math.Vec3(Double.parseDouble(p[1].trim()), Double.parseDouble(p[2].trim()), Double.parseDouble(p[3].trim()));
            } else if (m instanceof com.threedjava.mesh.BevelModifier bm) {
                String s = JOptionPane.showInputDialog(this, "amount,height:", bm.amount + "," + bm.height);
                if (s==null) return; String[] p=s.split(","); bm.amount=Double.parseDouble(p[0].trim()); bm.height=Double.parseDouble(p[1].trim());
            } else if (m instanceof com.threedjava.mesh.SolidifyModifier sm) {
                String s = JOptionPane.showInputDialog(this, "thickness:", String.valueOf(sm.thickness));
                if (s==null) return; sm.thickness=Double.parseDouble(s.trim());
            } else if (m instanceof com.threedjava.mesh.SubdivisionModifier sm) {
                String s = JOptionPane.showInputDialog(this, "levels,catmullClark(true/false):", sm.levels + "," + sm.catmullClark);
                if (s==null) return; String[] p=s.split(","); sm.levels=Integer.parseInt(p[0].trim()); sm.catmullClark = p.length>1 && Boolean.parseBoolean(p[1].trim());
            } else if (m instanceof com.threedjava.mesh.SmoothModifier sm) {
                String s = JOptionPane.showInputDialog(this, "iterations,factor:", sm.iterations + "," + sm.factor);
                if (s==null) return; String[] p=s.split(","); sm.iterations=Integer.parseInt(p[0].trim()); sm.factor=Double.parseDouble(p[1].trim());
            } else if (m instanceof com.threedjava.mesh.WeldModifier wm) {
                String s = JOptionPane.showInputDialog(this, "epsilon:", String.valueOf(wm.epsilon));
                if (s==null) return; wm.epsilon=Double.parseDouble(s.trim());
            } else if (m instanceof com.threedjava.mesh.DisplaceModifier dm) {
                String s = JOptionPane.showInputDialog(this, "strength,frequency:", dm.strength + "," + dm.frequency);
                if (s==null) return; String[] p=s.split(","); dm.strength=Double.parseDouble(p[0].trim()); dm.frequency=Double.parseDouble(p[1].trim());
            } else if (m instanceof com.threedjava.mesh.DecimateModifier dec) {
                String s = JOptionPane.showInputDialog(this, "ratio (0.05..1):", String.valueOf(dec.ratio));
                if (s==null) return; dec.ratio=Double.parseDouble(s.trim());
            } else if (m instanceof com.threedjava.mesh.MirrorModifier mm) {
                String s = JOptionPane.showInputDialog(this, "axis(X/Y/Z),mergeSeam(true/false):", mm.axis + "," + mm.mergeSeam);
                if (s==null) return; String[] p=s.split(","); mm.axis=com.threedjava.mesh.Axis.valueOf(p[0].trim().toUpperCase()); mm.mergeSeam = p.length>1 && Boolean.parseBoolean(p[1].trim());
            } else {
                JOptionPane.showMessageDialog(this, "No editable params for " + m.name());
            }
        } catch (Exception ignored) {}
    }

    private void applyTransformActive(boolean loc, boolean rot, boolean scl) {
        SceneObject o = scene.active();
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
                // apply only selected components to mesh
                for (int i=0;i<o.mesh.vertexCount();i++) {
                    com.threedjava.math.Vec3 p = m.transformPoint(o.mesh.vertex(i).position);
                    o.mesh.vertex(i).position = p;
                }
                o.mesh.rebuild();
                if (loc) o.transform.position = com.threedjava.math.Vec3.ZERO;
                if (rot) o.transform.rotation = com.threedjava.math.Vec3.ZERO;
                if (scl) o.transform.scale = new com.threedjava.math.Vec3(1,1,1);
                refreshOutliner(); viewportPanel.repaint();
            }
            public void undo() {
                o.mesh = before.copy();
                o.transform.position = oldPos; o.transform.rotation = oldRot; o.transform.scale = oldScale;
                o.mesh.rebuild(); refreshOutliner(); viewportPanel.repaint();
            }
        };
        executeCommandWithAutoKey(cmd, o);
    }

    private void booleanOp(com.threedjava.mesh.MeshOps.BooleanOp op) {
        SceneObject a = scene.active();
        SceneObject b = null;
        for (SceneObject o : scene.selectedObjects()) if (o != a) { b = o; break; }
        if (a == null || b == null) { JOptionPane.showMessageDialog(this, "Select active object (A) and one other object (B)."); return; }
        final SceneObject aa=a, bb=b;
        final com.threedjava.mesh.Mesh before = a.mesh.copy();
        final com.threedjava.scene.Transform beforeT = a.transform.copy();
        commandStack.execute(new com.threedjava.edit.Command() {
            public String name(){ return "Boolean " + op; }
            public void execute() {
                try {
                    com.threedjava.mesh.Mesh ma = aa.mesh.copy(); com.threedjava.mesh.MeshOps.applyTransform(ma, aa.modelMatrix());
                    com.threedjava.mesh.Mesh mb = bb.mesh.copy(); com.threedjava.mesh.MeshOps.applyTransform(mb, bb.modelMatrix());
                    com.threedjava.mesh.Mesh out = com.threedjava.mesh.MeshOps.booleanOp(ma, mb, op);
                    if (out == null || out.faceCount() == 0) {
                        JOptionPane.showMessageDialog(MainFrame.this, "Boolean produced empty result (MVP limitation). Mesh unchanged.");
                        aa.mesh = before.copy(); aa.transform.copyFrom(beforeT); aa.mesh.rebuild();
                        refreshOutliner(); viewportPanel.repaint();
                        return;
                    }
                    aa.mesh = out;
                    aa.transform.position = new com.threedjava.math.Vec3(0,0,0);
                    aa.transform.rotation = new com.threedjava.math.Vec3(0,0,0);
                    aa.transform.scale = new com.threedjava.math.Vec3(1,1,1);
                    aa.mesh.rebuild();
                    refreshOutliner(); viewportPanel.repaint();
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(MainFrame.this, "Boolean failed: " + ex.getMessage());
                    aa.mesh = before.copy(); aa.transform.copyFrom(beforeT); aa.mesh.rebuild();
                    refreshOutliner(); viewportPanel.repaint();
                }
            }
            public void undo() { aa.mesh = before.copy(); aa.transform.copyFrom(beforeT); aa.mesh.rebuild(); refreshOutliner(); viewportPanel.repaint(); }
        });
    }

    private void setParentToActive(boolean keepWorld) {
        SceneObject active = scene.active();
        if (active == null) return;
        java.util.List<SceneObject> targets = new java.util.ArrayList<>();
        for (SceneObject o : scene.selectedObjects()) if (o != active) targets.add(o);
        if (targets.isEmpty()) { JOptionPane.showMessageDialog(this, "Select child object(s) and an active parent."); return; }
        final java.util.List<SceneObject> objs = targets;
        final java.util.List<SceneObject> beforeParents = new java.util.ArrayList<>();
        final java.util.List<com.threedjava.scene.Transform> beforeTransforms = new java.util.ArrayList<>();
        for (SceneObject o : objs) { beforeParents.add(o.parent); beforeTransforms.add(o.transform.copy()); }
        commandStack.execute(new com.threedjava.edit.Command() {
            public String name(){ return "Set Parent"; }
            public void execute(){ for (SceneObject o : objs) o.setParent(active, keepWorld); refreshOutliner(); viewportPanel.repaint(); refreshProps(); }
            public void undo(){ for (int i=0;i<objs.size();i++){ SceneObject o=objs.get(i); o.setParent(beforeParents.get(i), false); o.transform.copyFrom(beforeTransforms.get(i)); } refreshOutliner(); viewportPanel.repaint(); refreshProps(); }
        });
    }

    private void selectHierarchy() {
        java.util.List<SceneObject> roots = new java.util.ArrayList<>(scene.selectedObjects());
        if (roots.isEmpty() && scene.active() != null) roots.add(scene.active());
        java.util.Set<SceneObject> out = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        java.util.ArrayDeque<SceneObject> q = new java.util.ArrayDeque<>(roots);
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
        refreshOutliner(); viewportPanel.repaint();
    }

    private void selectChildrenOnly() {
        java.util.List<SceneObject> roots = new java.util.ArrayList<>(scene.selectedObjects());
        if (roots.isEmpty() && scene.active() != null) roots.add(scene.active());
        java.util.Set<SceneObject> out = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        java.util.ArrayDeque<SceneObject> q = new java.util.ArrayDeque<>();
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
        refreshOutliner(); viewportPanel.repaint();
    }

    private void clearParentSelected(boolean keepWorld) {
        java.util.List<SceneObject> targets = new java.util.ArrayList<>(scene.selectedObjects());
        if (targets.isEmpty()) return;
        final java.util.List<SceneObject> objs = targets;
        final java.util.List<SceneObject> beforeParents = new java.util.ArrayList<>();
        final java.util.List<com.threedjava.scene.Transform> beforeTransforms = new java.util.ArrayList<>();
        for (SceneObject o : objs) { beforeParents.add(o.parent); beforeTransforms.add(o.transform.copy()); }
        commandStack.execute(new com.threedjava.edit.Command() {
            public String name(){ return "Clear Parent"; }
            public void execute(){ for (SceneObject o : objs) o.setParent(null, keepWorld); refreshOutliner(); viewportPanel.repaint(); refreshProps(); }
            public void undo(){ for (int i=0;i<objs.size();i++){ SceneObject o=objs.get(i); o.setParent(beforeParents.get(i), false); o.transform.copyFrom(beforeTransforms.get(i)); } refreshOutliner(); viewportPanel.repaint(); refreshProps(); }
        });
    }

    private void joinSelectedObjects() {
        SceneObject active = scene.active();
        if (active == null) return;
        java.util.List<SceneObject> sels = new java.util.ArrayList<>(scene.selectedObjects());
        if (sels.size() < 2) { JOptionPane.showMessageDialog(this, "Select 2+ objects (active = target)."); return; }
        if (!sels.contains(active)) sels.add(active);
        final com.threedjava.math.Mat4 inv = active.modelMatrix().inverse();
        commandStack.execute(new com.threedjava.edit.Command() {
            private final java.util.List<SceneObject> removed = new java.util.ArrayList<>();
            private com.threedjava.mesh.Mesh before;
            public String name(){ return "Join Objects"; }
            public void execute() {
                before = active.mesh.copy();
                for (SceneObject o : sels) {
                    if (o == active) continue;
                    com.threedjava.math.Mat4 m = o.modelMatrix();
                    com.threedjava.mesh.Mesh src = o.mesh;
                    int base = active.mesh.vertexCount();
                    for (int i=0;i<src.vertexCount();i++) {
                        com.threedjava.mesh.Vertex v = src.vertex(i);
                        com.threedjava.math.Vec3 wp = m.transformPoint(v.position);
                        com.threedjava.math.Vec3 lp = inv.transformPoint(wp);
                        active.mesh.addVertex(lp.x, lp.y, lp.z);
                        com.threedjava.mesh.Vertex nv = active.mesh.vertex(active.mesh.vertexCount()-1);
                        nv.u = v.u; nv.v = v.v; nv.normal = v.normal;
                    }
                    for (com.threedjava.mesh.Face f : src.faces()) {
                        int[] ids = new int[f.verts.length];
                        for (int i=0;i<f.verts.length;i++) ids[i] = base + f.verts[i];
                        active.mesh.addFace(ids);
                    }
                    removed.add(o);
                    scene.remove(o);
                }
                active.mesh.rebuild();
                scene.clearSelection(); active.selected = true; scene.setActive(active);
                refreshOutliner(); viewportPanel.repaint();
            }
            public void undo() {
                active.mesh = before.copy();
                for (SceneObject o : removed) scene.add(o);
                removed.clear();
                active.mesh.rebuild();
                scene.clearSelection(); active.selected = true; scene.setActive(active);
                refreshOutliner(); viewportPanel.repaint();
            }
        });
    }

    private void selectAllContext() {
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
    private void clearSelectionContext() {
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            SceneObject obj = scene.active(); if (obj == null) return;
            for (com.threedjava.mesh.Vertex x : obj.mesh.vertices()) x.selected = false;
            for (com.threedjava.mesh.Edge x : obj.mesh.edges()) x.selected = false;
            for (com.threedjava.mesh.Face x : obj.mesh.faces()) x.selected = false;
        } else scene.clearSelection();
    }
    private void invertSelectionContext() {
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            SceneObject obj = scene.active(); if (obj == null) return;
            if (scene.elementMode() == com.threedjava.scene.ElementMode.VERTEX) for (com.threedjava.mesh.Vertex x : obj.mesh.vertices()) x.selected = !x.selected;
            else if (scene.elementMode() == com.threedjava.scene.ElementMode.EDGE) for (com.threedjava.mesh.Edge x : obj.mesh.edges()) x.selected = !x.selected;
            else for (com.threedjava.mesh.Face x : obj.mesh.faces()) x.selected = !x.selected;
        } else scene.invertSelection();
    }

    private void joinSelected() {
        java.util.List<SceneObject> sel = scene.selectedObjects();
        if (sel.size() < 2) return;
        SceneObject target = scene.active() != null && sel.contains(scene.active()) ? scene.active() : sel.get(0);
        // bake transforms into meshes then merge
        com.threedjava.mesh.Mesh merged = new com.threedjava.mesh.Mesh();
        java.util.List<SceneObject> others = new java.util.ArrayList<>();
        for (SceneObject o : sel) {
            com.threedjava.mesh.Mesh copy = o.mesh.copy();
            MeshOps.applyTransform(copy, o.modelMatrix());
            MeshOps.merge(merged, copy);
            if (o != target) others.add(o);
        }
        // simple non-undoable compound (apply via command)
        final com.threedjava.mesh.Mesh before = target.mesh.copy();
        final com.threedjava.math.Vec3 posBefore = target.transform.position;
        final com.threedjava.math.Vec3 rotBefore = target.transform.rotation;
        final com.threedjava.math.Vec3 sclBefore = target.transform.scale;
        final com.threedjava.mesh.Mesh after = merged.copy();
        commandStack.execute(new com.threedjava.edit.Command() {
            private boolean first = true;
            @Override public void execute() {
                if (first) { first = false;
                    target.mesh = after.copy();
                    target.transform.position = new com.threedjava.math.Vec3(0,0,0);
                    target.transform.rotation = new com.threedjava.math.Vec3(0,0,0);
                    target.transform.scale = new com.threedjava.math.Vec3(1,1,1);
                    for (SceneObject o : others) scene.remove(o);
                    return;
                }
                target.mesh = after.copy();
                target.transform.position = new com.threedjava.math.Vec3(0,0,0);
                target.transform.rotation = new com.threedjava.math.Vec3(0,0,0);
                target.transform.scale = new com.threedjava.math.Vec3(1,1,1);
                for (SceneObject o : others) if (scene.objects().contains(o)) scene.remove(o);
                refreshOutliner(); viewportPanel.repaint();
            }
            @Override public void undo() {
                target.mesh = before.copy();
                target.transform.position = posBefore; target.transform.rotation = rotBefore; target.transform.scale = sclBefore;
                for (SceneObject o : others) if (!scene.objects().contains(o)) scene.add(o);
                refreshOutliner(); viewportPanel.repaint();
            }
            @Override public String name() { return "Join"; }
        });
        refreshOutliner(); viewportPanel.repaint();
    }

    private void separateLooseParts() {
        SceneObject obj = scene.active();
        if (obj == null) return;
        final com.threedjava.mesh.Mesh before = obj.mesh.copy();
        java.util.List<com.threedjava.mesh.Mesh> parts = com.threedjava.mesh.MeshOps.separateLooseParts(obj.mesh.copy());
        if (parts.size() <= 1) return;
        final java.util.List<com.threedjava.mesh.Mesh> finalParts = parts;
        final java.util.List<SceneObject> added = new java.util.ArrayList<>();
        commandStack.execute(new com.threedjava.edit.Command() {
            @Override public void execute() {
                obj.mesh = finalParts.get(0).copy(); obj.mesh.rebuild();
                if (added.isEmpty()) {
                    for (int i=1;i<finalParts.size();i++) added.add(scene.addMesh(obj.name + "_part" + i, finalParts.get(i).copy()));
                } else {
                    for (SceneObject o : added) if (!scene.objects().contains(o)) scene.add(o);
                }
                refreshOutliner(); viewportPanel.repaint();
            }
            @Override public void undo() {
                for (SceneObject o : added) scene.remove(o);
                obj.mesh = before.copy(); obj.mesh.rebuild();
                refreshOutliner(); viewportPanel.repaint();
            }
            @Override public String name() { return "Separate Loose Parts"; }
        });
    }

    private void separateSelected() {
        SceneObject obj = scene.active();
        if (obj == null) return;
        final com.threedjava.mesh.Mesh before = obj.mesh.copy();
        com.threedjava.mesh.Mesh probe = obj.mesh.copy();
        com.threedjava.mesh.Mesh part = MeshOps.separateSelectedFaces(probe);
        if (part.faceCount() == 0) return;
        final com.threedjava.mesh.Mesh afterSrc = probe.copy();
        final com.threedjava.mesh.Mesh afterPart = part.copy();
        final SceneObject[] added = new SceneObject[1];
        commandStack.execute(new com.threedjava.edit.Command() {
            @Override public void execute() {
                obj.mesh = afterSrc.copy(); obj.mesh.rebuild();
                if (added[0] == null) added[0] = scene.addMesh(obj.name + "_part", afterPart.copy());
                else { added[0].mesh = afterPart.copy(); if (!scene.objects().contains(added[0])) scene.add(added[0]); }
                refreshOutliner(); viewportPanel.repaint();
            }
            @Override public void undo() {
                if (added[0] != null) scene.remove(added[0]);
                obj.mesh = before.copy(); obj.mesh.rebuild();
                refreshOutliner(); viewportPanel.repaint();
            }
            @Override public String name() { return "Separate"; }
        });
    }

    private void deleteSelected() {
        SceneObject obj = scene.active();
        if (obj == null) return;
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            boolean hasSel = false;
            for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) if (v.selected) { hasSel = true; break; }
            if (!hasSel) for (com.threedjava.mesh.Face f : obj.mesh.faces()) if (f.selected) { hasSel = true; break; }
            if (!hasSel) for (com.threedjava.mesh.Edge e : obj.mesh.edges()) if (e.selected) { hasSel = true; break; }
            if (hasSel) {
                com.threedjava.scene.ElementMode em = scene.elementMode();
                if (em == com.threedjava.scene.ElementMode.VERTEX) {
                    applyMeshOp("Delete Vertices", MeshOps::deleteSelectedVertices);
                } else if (em == com.threedjava.scene.ElementMode.FACE) {
                    applyMeshOp("Delete Faces", MeshOps::deleteSelectedFaces);
                } else {
                    // EDGE mode: remove faces touching selected edges
                    applyMeshOp("Delete Edges", m -> {
                        java.util.Set<Long> edgeKeys = new java.util.HashSet<>();
                        for (com.threedjava.mesh.Edge ed : m.edges()) if (ed.selected) edgeKeys.add(((long)Math.min(ed.a,ed.b)<<32) | (long)Math.max(ed.a,ed.b));
                        boolean anyEdge = !edgeKeys.isEmpty();
                        if (!anyEdge) { MeshOps.deleteSelectedFaces(m); return; }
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
        java.util.List<SceneObject> targets = scene.selectedObjects();
        if (targets.isEmpty() && obj != null) targets = java.util.List.of(obj);
        if (targets.isEmpty()) return;
        if (targets.size() == 1) {
            viewportPanel.execute(new RemoveObjectCommand(scene, targets.get(0)));
            return;
        }
        final java.util.List<SceneObject> toDelete = new java.util.ArrayList<>(targets);
        viewportPanel.execute(new com.threedjava.edit.Command() {
            public String name(){ return "Delete Objects"; }
            public void execute(){ for (SceneObject o : toDelete) scene.remove(o); refreshOutliner(); }
            public void undo(){ for (SceneObject o : toDelete) if (!scene.objects().contains(o)) scene.add(o); refreshOutliner(); }
        });
    }

    private static int firstFace(com.threedjava.mesh.Mesh m) {
        return m.faceCount() == 0 ? 0 : 0;
    }

    private byte[] snapshotState() {
        try {
            java.nio.file.Path p = java.nio.file.Files.createTempFile("tdj-ui-snap-", ".tdj");
            com.threedjava.io.SceneIO.save(scene, timelinePanel.animation, p);
            byte[] b = java.nio.file.Files.readAllBytes(p);
            java.nio.file.Files.deleteIfExists(p);
            return b;
        } catch (Exception e) { return new byte[0]; }
    }

    private void restoreState(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return;
        try {
            java.nio.file.Path p = java.nio.file.Files.createTempFile("tdj-ui-snap-", ".tdj");
            java.nio.file.Files.write(p, bytes);
            Scene loaded = com.threedjava.io.SceneIO.load(p, timelinePanel.animation);
            java.nio.file.Files.deleteIfExists(p);
            applyLoadedScene(loaded);
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    private void applyLoadedScene(Scene loaded) {
        scene.clear();
        for (SceneObject o : loaded.objects()) scene.add(o);
        scene.camera().target = loaded.camera().target;
        scene.camera().distance = loaded.camera().distance;
        scene.camera().yaw = loaded.camera().yaw;
        scene.camera().pitch = loaded.camera().pitch;
        scene.camera().orthographic = loaded.camera().orthographic;
        scene.camera().orthoScale = loaded.camera().orthoScale;
        scene.setProportionalEdit(loaded.proportionalEdit());
        scene.setProportionalRadius(loaded.proportionalRadius());
        scene.setAutoKey(loaded.autoKey());
        solarBodies.clear();
        if (atoms != null) atoms.clear();
        SceneObject sel = null;
        for (SceneObject o : scene.objects()) if (o.selected) { sel = o; break; }
        if (sel != null) scene.setActive(sel);
        else if (!scene.objects().isEmpty()) { scene.setActive(scene.objects().get(0)); scene.objects().get(0).selected = true; }
        refreshOutliner(); timelinePanel.syncUi(); timelinePanel.onFrame.run(); viewportPanel.repaint();
    }

    private void executeStateCommand(String name, Runnable applyAfter) {
        final byte[] before = snapshotState();
        applyAfter.run();
        final byte[] after = snapshotState();
        restoreState(before);
        commandStack.execute(new com.threedjava.edit.Command() {
            public void execute(){ restoreState(after); }
            public void undo(){ restoreState(before); }
            public String name(){ return name; }
        });
    }

    private void openScene() {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            final java.nio.file.Path path = chooser.getSelectedFile().toPath();
            executeStateCommand("Open Scene", () -> {
                try {
                    Scene loaded = com.threedjava.io.SceneIO.load(path, timelinePanel.animation);
                    applyLoadedScene(loaded);
                } catch (Exception e) { throw new RuntimeException(e); }
            });
            updateStatusBar();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Open failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void saveScene() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("scene.tdj"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            com.threedjava.io.SceneIO.save(scene, timelinePanel.animation, chooser.getSelectedFile().toPath());
            JOptionPane.showMessageDialog(this, "Saved:\n" + chooser.getSelectedFile());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Save failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void importObj() {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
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
            executeStateCommand("Import OBJ", () -> {
                SceneObject o = scene.addMesh(objName, mesh.copy());
                o.material.albedo = md.kd;
                if (ftex != null) { o.material.texturePath = ftexPath; o.material.texture = ftex; }
            });
            SceneObject last = scene.objects().isEmpty() ? null : scene.objects().get(scene.objects().size()-1);
            if (last != null) { scene.clearSelection(); last.selected = true; scene.setActive(last); }
            scene.frameAll();
            refreshOutliner(); viewportPanel.repaint();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Import failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void importStl() {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            com.threedjava.mesh.Mesh mesh = com.threedjava.io.StlImporter.importAscii(chooser.getSelectedFile().toPath());
            String name = chooser.getSelectedFile().getName().replaceFirst("\\.[^.]+$", "");
            final String stlName = name.isEmpty() ? "ImportedSTL" : name;
            executeStateCommand("Import STL", () -> scene.addMesh(stlName, mesh.copy()));
            SceneObject last = scene.objects().isEmpty() ? null : scene.objects().get(scene.objects().size()-1);
            if (last != null) { scene.clearSelection(); last.selected = true; scene.setActive(last); }
            scene.frameAll();
            refreshOutliner(); viewportPanel.repaint();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Import failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void importGltf() {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            String name = chooser.getSelectedFile().getName().replaceFirst("\\.[^.]+$", "");
            com.threedjava.io.GltfImporter.ImportResult imported = com.threedjava.io.GltfImporter.importSceneWithAnimation(
                    chooser.getSelectedFile().toPath(), name.isEmpty() ? "ImportedGLTF" : name);
            executeStateCommand("Import glTF", () -> {
                for (SceneObject o : imported.scene.objects()) {
                    SceneObject c = scene.addMesh(o.name, o.mesh.copy());
                    c.transform.copyFrom(o.transform);
                    c.material = o.material; c.visible=o.visible; c.smoothShading=o.smoothShading;
                }
                if (imported.animation != null) {
                    for (java.util.Map.Entry<String, java.util.List<com.threedjava.animation.Keyframe>> en : imported.animation.tracks().entrySet()) {
                        for (com.threedjava.animation.Keyframe k : en.getValue()) {
                            timelinePanel.animation.insertKeyframe(en.getKey(), k.frame, k.transform);
                        }
                    }
                    timelinePanel.animation.frameCount = Math.max(timelinePanel.animation.frameCount, imported.animation.frameCount);
                    timelinePanel.animation.fps = imported.animation.fps > 0 ? imported.animation.fps : timelinePanel.animation.fps;
                    timelinePanel.animation.currentFrame = 0;
                    timelinePanel.syncUi();
                    timelinePanel.onFrame.run();
                }
            });
            SceneObject last = scene.objects().isEmpty() ? null : scene.objects().get(scene.objects().size()-1);
            if (last != null) { scene.clearSelection(); last.selected = true; scene.setActive(last); }
            scene.frameAll();
            refreshOutliner(); viewportPanel.repaint();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Import failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportObj() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("mesh.obj"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            ObjExporter.export(scene, chooser.getSelectedFile().toPath());
            JOptionPane.showMessageDialog(this, "Exported OBJ:\n" + chooser.getSelectedFile());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportGltf() {
        SceneObject o = scene.active();
        if (o == null) { JOptionPane.showMessageDialog(this, "No active object"); return; }
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(o.name + ".gltf"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            com.threedjava.io.GltfExporter.export(o.mesh, chooser.getSelectedFile().toPath(), o.name);
            JOptionPane.showMessageDialog(this, "Exported glTF:\n" + chooser.getSelectedFile());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportGltfScene() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("scene.gltf"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            java.nio.file.Path out = chooser.getSelectedFile().toPath();
            if (!out.toString().toLowerCase().endsWith(".gltf")) out = out.resolveSibling(out.getFileName().toString() + ".gltf");
            com.threedjava.io.GltfExporter.exportScene(scene, out, "scene", timelinePanel.animation);
            int tracks = timelinePanel.animation == null ? 0 : timelinePanel.animation.tracks().size();
            JOptionPane.showMessageDialog(this, "Exported glTF scene (" + tracks + " animation track(s)):\n" + out);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportGlbScene() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("scene.glb"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            java.nio.file.Path out = chooser.getSelectedFile().toPath();
            if (!out.toString().toLowerCase().endsWith(".glb")) out = out.resolveSibling(out.getFileName().toString() + ".glb");
            com.threedjava.io.GltfExporter.exportSceneGlb(scene, out, "scene", timelinePanel.animation);
            int tracks = timelinePanel.animation == null ? 0 : timelinePanel.animation.tracks().size();
            JOptionPane.showMessageDialog(this, "Exported GLB scene (" + tracks + " animation track(s)):\n" + out);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportStl() {
        SceneObject o = scene.active();
        if (o == null) { JOptionPane.showMessageDialog(this, "No active object"); return; }
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(o.name + ".stl"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            com.threedjava.io.StlExporter.export(o.mesh, chooser.getSelectedFile().toPath(), o.name);
            JOptionPane.showMessageDialog(this, "Exported STL:\n" + chooser.getSelectedFile());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void renderMp4() { showRenderDialog(); }
    private void renderPngSequence() { showRenderDialog(); }

    private void renderCurrentFramePng() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("frame.png"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            int w = even(Math.max(1, viewportPanel.getWidth()));
            int h = even(Math.max(1, viewportPanel.getHeight()));
            SceneObject a = scene.active();
            if (a != null && !timelinePanel.animation.keyframes().isEmpty()) timelinePanel.animation.applyCurrentTo(a);
            for (com.threedjava.animation.Atom atom : atoms) atom.applyFrame(timelinePanel.animation.currentFrame);
            java.awt.image.BufferedImage img = com.threedjava.render.FrameRenderer.render(scene, viewportPanel.renderer(), w, h);
            javax.imageio.ImageIO.write(img, "png", chooser.getSelectedFile());
            JOptionPane.showMessageDialog(this, "Rendered PNG:\n" + chooser.getSelectedFile() + "\n" + w + "x" + h);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Render failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static int lastRenderStart = 0, lastRenderEnd = -1, lastRenderFps = 24, lastRenderW = 1280, lastRenderH = 720;
    private static String lastRenderOut = new java.io.File("render.mp4").getAbsolutePath();
    private static int lastRenderFormat = 0;

    private void showRenderDialog() {
        javax.swing.JDialog dlg = new javax.swing.JDialog(this, "Render Animation", true);
        dlg.setLayout(new java.awt.BorderLayout());
        javax.swing.JPanel form = new javax.swing.JPanel(new java.awt.GridLayout(0, 2, 6, 6));
        javax.swing.JSpinner startSp = new javax.swing.JSpinner(new javax.swing.SpinnerNumberModel(Math.max(0,lastRenderStart), 0, 100000, 1));
        int defEnd = lastRenderEnd >= 0 ? lastRenderEnd : Math.min(timelinePanel.animation.frameCount, Math.max(0, timelinePanel.animation.currentFrame));
        javax.swing.JSpinner endSp = new javax.swing.JSpinner(new javax.swing.SpinnerNumberModel(defEnd, 0, 100000, 1));
        javax.swing.JSpinner fpsSp = new javax.swing.JSpinner(new javax.swing.SpinnerNumberModel(Math.max(1, lastRenderFps > 0 ? lastRenderFps : timelinePanel.animation.fps), 1, 240, 1));
        javax.swing.JSpinner wSp = new javax.swing.JSpinner(new javax.swing.SpinnerNumberModel(Math.max(16, lastRenderW), 16, 7680, 1));
        javax.swing.JSpinner hSp = new javax.swing.JSpinner(new javax.swing.SpinnerNumberModel(Math.max(16, lastRenderH), 16, 4320, 1));
        javax.swing.JComboBox<String> format = new javax.swing.JComboBox<>(new String[]{"MP4 (ffmpeg)", "PNG Sequence"});
        format.setSelectedIndex(lastRenderFormat == 1 ? 1 : 0);
        javax.swing.JTextField outField = new javax.swing.JTextField(lastRenderOut);
        javax.swing.JButton browse = new javax.swing.JButton("Browse...");
        browse.addActionListener(e -> {
            JFileChooser ch = new JFileChooser();
            boolean mp4 = format.getSelectedIndex() == 0;
            ch.setFileSelectionMode(mp4 ? JFileChooser.FILES_ONLY : JFileChooser.DIRECTORIES_ONLY);
            if (mp4) ch.setSelectedFile(new File(outField.getText()));
            if (ch.showSaveDialog(dlg) == JFileChooser.APPROVE_OPTION) outField.setText(ch.getSelectedFile().getAbsolutePath());
        });
        format.addActionListener(e -> {
            boolean mp4 = format.getSelectedIndex() == 0;
            String t = outField.getText();
            if (mp4 && !t.toLowerCase().endsWith(".mp4")) outField.setText(new java.io.File("render.mp4").getAbsolutePath());
            if (!mp4 && t.toLowerCase().endsWith(".mp4")) outField.setText(new java.io.File("frames").getAbsolutePath());
        });

        form.setBorder(BorderFactory.createEmptyBorder(10,10,10,10));
        form.add(new javax.swing.JLabel("Start frame:")); form.add(startSp);
        form.add(new javax.swing.JLabel("End frame:")); form.add(endSp);
        form.add(new javax.swing.JLabel("FPS:")); form.add(fpsSp);
        form.add(new javax.swing.JLabel("Width:")); form.add(wSp);
        form.add(new javax.swing.JLabel("Height:")); form.add(hSp);
        form.add(new javax.swing.JLabel("Format:")); form.add(format);
        form.add(new javax.swing.JLabel("Output:")); form.add(outField);

        javax.swing.JPanel outRow = new javax.swing.JPanel(new java.awt.BorderLayout(4,4));
        outRow.add(outField, java.awt.BorderLayout.CENTER);
        outRow.add(browse, java.awt.BorderLayout.EAST);
        // replace output row
        form.remove(outField);
        form.add(outRow);

        String ff = com.threedjava.render.VideoExporter.ffmpegCommand();
        String ffStatus = com.threedjava.render.VideoExporter.ffmpegAvailable() ? ("found: " + ff) : "NOT FOUND (PNG sequence still works)";
        if (ffStatus.length() > 90) ffStatus = ffStatus.substring(0, 90) + "...";
        javax.swing.JLabel status = new javax.swing.JLabel("FFmpeg: " + ffStatus);
        status.setBorder(BorderFactory.createEmptyBorder(0,10,10,10));

        javax.swing.JProgressBar progress = new javax.swing.JProgressBar(0, 100);
        progress.setStringPainted(true);
        progress.setString("Idle");
        progress.setBorder(BorderFactory.createEmptyBorder(0,10,10,10));

        javax.swing.JButton renderBtn = new javax.swing.JButton("Render");
        javax.swing.JButton cancelBtn = new javax.swing.JButton("Cancel");
        final java.util.concurrent.atomic.AtomicReference<javax.swing.SwingWorker<Void, Integer>> workerRef = new java.util.concurrent.atomic.AtomicReference<>();
        cancelBtn.addActionListener(e -> {
            javax.swing.SwingWorker<Void,Integer> w0 = workerRef.get();
            if (w0 != null && !w0.isDone()) w0.cancel(true);
            else dlg.dispose();
        });
        renderBtn.addActionListener(e -> {
            renderBtn.setEnabled(false);
            status.setText("Rendering...");
            progress.setValue(0);
            progress.setString("Starting...");
            int start = (Integer) startSp.getValue();
            int end = (Integer) endSp.getValue();
            int fps = (Integer) fpsSp.getValue();
            int w = even((Integer) wSp.getValue());
            int h = even((Integer) hSp.getValue());
            boolean mp4 = format.getSelectedIndex() == 0;
            String out = outField.getText().trim();
            lastRenderStart = start; lastRenderEnd = end; lastRenderFps = fps; lastRenderW = w; lastRenderH = h; lastRenderOut = out; lastRenderFormat = mp4 ? 0 : 1;
            javax.swing.SwingWorker<Void, Integer> worker = new javax.swing.SwingWorker<Void, Integer>() {
                private Exception err;
                private String result;
                @Override protected Void doInBackground() {
                    try {
                        if (end < start) throw new IllegalArgumentException("End frame must be >= start frame");
                        int total = Math.max(1, (end - start + 1));
                        if (mp4) {
                            if (!com.threedjava.render.VideoExporter.ffmpegAvailable()) {
                                throw new IllegalArgumentException("FFmpeg not found. Install ffmpeg or place it in tools/ffmpeg. You can also use PNG Sequence.");
                            }
                            java.nio.file.Path outMp4 = java.nio.file.Path.of(out);
                            java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("tdj_render");
                            try {
                                renderFramesToDir(dir, start, end, w, h, pct -> publish(pct), () -> isCancelled());
                                if (isCancelled()) return null;
                                publish(99);
                                com.threedjava.render.VideoExporter.exportMp4(dir, "frame_%05d.png", fps, outMp4);
                                publish(100);
                                result = "Rendered MP4:\n" + outMp4.toAbsolutePath();
                            } finally {
                                cleanupFrames(dir, start, end);
                            }
                        } else {
                            java.nio.file.Path dir = java.nio.file.Path.of(out);
                            java.nio.file.Files.createDirectories(dir);
                            renderFramesToDir(dir, start, end, w, h, pct -> publish(pct), () -> isCancelled());
                            if (isCancelled()) return null;
                            publish(100);
                            result = "Rendered PNG sequence:\n" + dir.toAbsolutePath() + "\nFrames " + start + ".." + end;
                        }
                    } catch (Exception ex) { err = ex; }
                    return null;
                }
                @Override protected void process(java.util.List<Integer> chunks) {
                    int v = chunks.get(chunks.size()-1);
                    progress.setValue(v);
                    progress.setString("Rendering " + v + "%");
                }
                @Override protected void done() {
                    renderBtn.setEnabled(true);
                    if (isCancelled()) {
                        status.setText("Cancelled.");
                        progress.setString("Cancelled");
                        return;
                    }
                    if (err != null) {
                        status.setText("Failed: " + shortMsg(err));
                        progress.setString("Failed");
                        showErrorDialog(dlg, "Render failed", err);
                    } else {
                        progress.setValue(100);
                        progress.setString("Done 100%");
                        status.setText("Done.");
                        Object[] opts = {"Open Folder", "Close"};
                        int choice = JOptionPane.showOptionDialog(dlg, result, "Render Complete", JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null, opts, opts[0]);
                        if (choice == 0) openContainingFolder(out);
                        dlg.dispose();
                    }
                }
            };
            workerRef.set(worker);
            worker.execute();
        });

        javax.swing.JPanel buttons = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT));
        buttons.add(cancelBtn); buttons.add(renderBtn);
        javax.swing.JPanel south = new javax.swing.JPanel(new java.awt.BorderLayout());
        south.add(progress, java.awt.BorderLayout.NORTH);
        south.add(buttons, java.awt.BorderLayout.SOUTH);

        dlg.add(form, java.awt.BorderLayout.CENTER);
        dlg.add(status, java.awt.BorderLayout.NORTH);
        dlg.add(south, java.awt.BorderLayout.SOUTH);
        dlg.pack();
        dlg.setLocationRelativeTo(this);
        dlg.setVisible(true);
    }

    private static int even(int v) { int n = Math.max(2, v); return (n % 2 == 0) ? n : n + 1; }

    private void renderFramesToDir(java.nio.file.Path dir, int start, int end, int w, int h,
            java.util.function.IntConsumer onProgress, java.util.function.BooleanSupplier cancelled) throws Exception {
        int total = Math.max(1, (end - start + 1));
        int done = 0;
        for (int f = start; f <= end; f++) {
            if (cancelled != null && cancelled.getAsBoolean()) return;
            final int frame = f;
            timelinePanel.animation.setCurrentFrame(frame);
            SceneObject a = scene.active();
            if (a != null && !timelinePanel.animation.keyframes().isEmpty()) timelinePanel.animation.applyCurrentTo(a);
            for (com.threedjava.animation.Atom atom : atoms) atom.applyFrame(frame);
            if (!solarBodies.isEmpty()) com.threedjava.demo.SolarSystemDemo.applyFrame(solarBodies, frame, timelinePanel.animation.frameCount);
            java.awt.image.BufferedImage img = com.threedjava.render.FrameRenderer.render(scene, viewportPanel.renderer(), w, h);
            java.nio.file.Path out = dir.resolve(String.format("frame_%05d.png", frame));
            javax.imageio.ImageIO.write(img, "png", out.toFile());
            done++;
            if (onProgress != null) onProgress.accept((int) (done * 100.0 / total));
        }
    }

    private void cleanupFrames(java.nio.file.Path dir, int start, int end) {
        for (int f = start; f <= end; f++) {
            try { java.nio.file.Files.deleteIfExists(dir.resolve(String.format("frame_%05d.png", f))); } catch (Exception ignored) {}
        }
        try { java.nio.file.Files.deleteIfExists(dir); } catch (Exception ignored) {}
    }

    private static String shortMsg(Throwable t) {
        String m = t.getMessage();
        if (m == null) return t.getClass().getSimpleName();
        m = m.replaceAll("\\s+", " ").trim();
        return m.length() > 180 ? m.substring(0, 180) + "..." : m;
    }

    private double askDouble(String label, double def) {
        String s = JOptionPane.showInputDialog(this, label, String.valueOf(def));
        if (s == null || s.isBlank()) return def;
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return def; }
    }

    private void toggleOrbitLines() {
        boolean anyVisible = false;
        for (SceneObject o : scene.objects()) if (o.name.endsWith("_Orbit")) { anyVisible = anyVisible || o.visible; }
        boolean newVis = !anyVisible;
        for (SceneObject o : scene.objects()) if (o.name.endsWith("_Orbit")) o.visible = newVis;
        refreshOutliner();
    }

    private void openContainingFolder(String path) {
        try {
            java.io.File f = new java.io.File(path);
            java.io.File dir = f.isDirectory() ? f : f.getParentFile();
            if (dir == null) return;
            if (java.awt.Desktop.isDesktopSupported()) java.awt.Desktop.getDesktop().open(dir);
        } catch (Exception ignored) { }
    }

    private void showErrorDialog(java.awt.Component parent, String title, Throwable t) {
        String msg = t.getMessage() == null ? t.toString() : t.getMessage();
        // keep dialog small; put full detail in scroll area
        if (msg.length() > 4000) msg = msg.substring(0, 4000) + "\n... (truncated)";
        javax.swing.JTextArea area = new javax.swing.JTextArea(msg, 12, 60);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setCaretPosition(0);
        javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(area);
        scroll.setPreferredSize(new java.awt.Dimension(700, 300));
        JOptionPane.showMessageDialog(parent, scroll, title, JOptionPane.ERROR_MESSAGE);
    }

    private java.util.List<com.threedjava.animation.Atom> atoms = new java.util.ArrayList<>();
    java.util.List<com.threedjava.demo.SolarSystemDemo.Body> solarBodies = new java.util.ArrayList<>();

    private void addTwoAtoms() {
        final byte[] before = snapshotState();
        commandStack.execute(new com.threedjava.edit.Command() {
            public void execute() {
                scene.clear();
                timelinePanel.animation.clear();
                atoms = com.threedjava.animation.Atom.twoAtoms(scene);   // 2 atoms; 12 electrons each
                solarBodies = new java.util.ArrayList<>();
                for (SceneObject o : scene.objects()) { o.visible = true; o.mesh.rebuild(); }
                scene.clearSelection();
                if (!scene.objects().isEmpty()) scene.objects().get(0).selected = true;
                scene.frameAll();
                timelinePanel.onFrame = () -> {
                    int f = timelinePanel.animation.currentFrame;
                    for (com.threedjava.animation.Atom a : atoms) a.applyFrame(f);
                    if (!solarBodies.isEmpty()) com.threedjava.demo.SolarSystemDemo.applyFrame(solarBodies, f, timelinePanel.animation.frameCount);
                    viewportPanel.repaint();
                };
                refreshOutliner(); timelinePanel.syncUi(); viewportPanel.repaint();
                setTitle("three_d_java — two atoms + animated electrons (" + scene.objects().size() + " objects)");
            }
            public void undo() {
                restoreState(before);
                atoms = new java.util.ArrayList<>();
                solarBodies = new java.util.ArrayList<>();
                timelinePanel.onFrame = () -> { int f = timelinePanel.animation.currentFrame; if (!solarBodies.isEmpty()) com.threedjava.demo.SolarSystemDemo.applyFrame(solarBodies, f, timelinePanel.animation.frameCount); for (com.threedjava.animation.Atom a : atoms) a.applyFrame(f); viewportPanel.repaint(); };
                timelinePanel.syncUi(); refreshOutliner(); viewportPanel.repaint();
            }
            public String name(){ return "Add Two Atoms"; }
        });
    }

    private void bakeSolarSystemKeyframes() {
        if (solarBodies.isEmpty()) { JOptionPane.showMessageDialog(this, "No solar system demo loaded."); return; }
        final int frames = timelinePanel.animation.frameCount;
        final int step = Math.max(1, frames / 120); // reasonable density
        executeStateCommand("Bake Solar System", () -> {
            for (int f = 0; f <= frames; f += step) {
                com.threedjava.demo.SolarSystemDemo.applyFrame(solarBodies, f, frames);
                for (com.threedjava.demo.SolarSystemDemo.Body b : solarBodies) {
                    if (b.object != null) timelinePanel.animation.insertKeyframe(b.object.name, f, b.object.transform);
                }
            }
            com.threedjava.demo.SolarSystemDemo.applyFrame(solarBodies, timelinePanel.animation.currentFrame, frames);
        });
        timelinePanel.syncUi();
        JOptionPane.showMessageDialog(this, "Baked solar system to keyframes (step " + step + ").");
    }

    void startMcpTcp(int port) {
        com.threedjava.mcp.McpServer server = new com.threedjava.mcp.McpServer(scene, timelinePanel.animation);
        server.setRenderStyle(viewportPanel.renderer().style);
        server.setOnSolarBodies(list -> { solarBodies.clear(); solarBodies.addAll(list); });
        server.setCommandStack(commandStack, r -> {
            try { javax.swing.SwingUtilities.invokeAndWait(r); }
            catch (Exception e) { throw new RuntimeException(e); }
        });
        server.setUndoRedo(() -> javax.swing.SwingUtilities.invokeLater(() -> { viewportPanel.undo(); refreshOutliner(); viewportPanel.repaint(); }),
                           () -> javax.swing.SwingUtilities.invokeLater(() -> { viewportPanel.redo(); refreshOutliner(); viewportPanel.repaint(); }));
        server.setOnChange(() -> javax.swing.SwingUtilities.invokeLater(() -> {
            refreshOutliner();
            timelinePanel.syncUi();
            viewportPanel.repaint();
        }));
        Thread t = new Thread(() -> {
            try { server.serveTcp(port); }
            catch (java.net.BindException e) { System.err.println("MCP TCP port " + port + " already in use (is another server running?). Skipping MCP TCP."); }
            catch (Exception e) { System.err.println("MCP TCP server error: " + e.getMessage()); }
        }, "mcp-tcp");
        t.setDaemon(true);
        t.start();
    }

    private void addSolarSystemDemo() {
        final byte[] before = snapshotState();
        commandStack.execute(new com.threedjava.edit.Command() {
            public void execute() {
                scene.clear();
                atoms = new java.util.ArrayList<>();
                timelinePanel.animation.clear();
                int frames = Math.max(1, timelinePanel.animation.frameCount);
                solarBodies = com.threedjava.demo.SolarSystemDemo.create(scene, frames, true);
                scene.frameAll();
                timelinePanel.onFrame = () -> {
                    int f = timelinePanel.animation.currentFrame;
                    if (!solarBodies.isEmpty()) com.threedjava.demo.SolarSystemDemo.applyFrame(solarBodies, f, timelinePanel.animation.frameCount);
                    for (com.threedjava.animation.Atom a : atoms) a.applyFrame(f);
                    viewportPanel.repaint();
                };
                timelinePanel.animation.currentFrame = 0;
                com.threedjava.demo.SolarSystemDemo.applyFrame(solarBodies, 0, frames);
                viewportPanel.renderer().renderMode = com.threedjava.render.RenderMode.SOLID;
                viewportPanel.renderer().style.flatFill = true;
                scene.camera().target = new com.threedjava.math.Vec3(0,0,0);
                scene.camera().distance = 40;
                scene.camera().yaw = 35;
                scene.camera().pitch = 55;
                viewportPanel.renderer().lights.clear();
                viewportPanel.renderer().lights.add(com.threedjava.rendering.Light.directional(new com.threedjava.math.Vec3(-0.3,-0.5,-0.8), new com.threedjava.math.Vec3(1.0,0.95,0.85), 1.1));
                viewportPanel.renderer().lights.add(com.threedjava.rendering.Light.ambient(new com.threedjava.math.Vec3(1,1,1), 0.35));
                refreshOutliner(); timelinePanel.syncUi(); viewportPanel.repaint();
                setTitle("three_d_java — solar system demo (" + scene.objects().size() + " objects)");
            }
            public void undo() {
                restoreState(before);
                atoms = new java.util.ArrayList<>();
                solarBodies = new java.util.ArrayList<>();
                timelinePanel.onFrame = () -> { int f = timelinePanel.animation.currentFrame; if (!solarBodies.isEmpty()) com.threedjava.demo.SolarSystemDemo.applyFrame(solarBodies, f, timelinePanel.animation.frameCount); for (com.threedjava.animation.Atom a : atoms) a.applyFrame(f); viewportPanel.repaint(); };
                timelinePanel.syncUi(); refreshOutliner(); viewportPanel.repaint();
            }
            public String name(){ return "Add Solar System"; }
        });
    }

    private void onChangeNoop() { }

    private void selectElementMode(com.threedjava.scene.ElementMode em) {
        scene.setEditMode(EditMode.EDIT);
        scene.setElementMode(em);
        viewportPanel.repaint();
    }

    private void installContextMenus() {
        javax.swing.JPopupMenu viewMenu = new javax.swing.JPopupMenu();
        viewMenu.add(item("Frame", 0, 0, e -> viewportPanel.frameAll()));
        viewMenu.add(item("Select All", 0, 0, e -> scene.selectAll()));
        viewMenu.add(item("Gizmo Move", 0, 0, e -> viewportPanel.gizmo().setMode(com.threedjava.render.Gizmo.Mode.MOVE)));
        viewMenu.add(item("Gizmo Rotate", 0, 0, e -> viewportPanel.gizmo().setMode(com.threedjava.render.Gizmo.Mode.ROTATE)));
        viewMenu.add(item("Gizmo Scale", 0, 0, e -> viewportPanel.gizmo().setMode(com.threedjava.render.Gizmo.Mode.SCALE)));
        viewportPanel.setComponentPopupMenu(viewMenu);

        javax.swing.JPopupMenu objMenu = new javax.swing.JPopupMenu();
        objMenu.add(item("Delete", 0, 0, e -> deleteSelected()));
        objMenu.add(item("Duplicate", 0, 0, e -> duplicateSelected()));
        outliner.setComponentPopupMenu(objMenu);
    }

    public void applyTheme(Theme theme) {
        themeManager.apply(theme, this);
        themeManager.renderStyle(theme, viewportPanel.renderer().style);
        viewportPanel.repaint();
    }

    public ThemeManager themeManager() { return themeManager; }

    // ---------------------------------------------------------------- outliner

    private javax.swing.JPanel buildRenderPropsPanel() {
        javax.swing.JPanel p = new javax.swing.JPanel();
        p.setLayout(new javax.swing.BoxLayout(p, javax.swing.BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createEmptyBorder(8,8,8,8));
        p.add(new javax.swing.JLabel("Viewport / Render"));
        p.add(javax.swing.Box.createVerticalStrut(8));
        javax.swing.JComboBox<String> overlay = new javax.swing.JComboBox<>(new String[]{"OFF","LIGHT","DARK","SELECTED_ONLY"});
        overlay.addActionListener(e -> { String v = (String) overlay.getSelectedItem(); if (v!=null) { try { viewportPanel.renderer().style.solidWireOverlay = com.threedjava.render.RenderStyle.SolidWireOverlay.valueOf(v); viewportPanel.repaint(); updateStatusBar(); } catch(Exception ignored){} } });
        p.add(new javax.swing.JLabel("Solid wire overlay:"));
        p.add(overlay);
        p.add(javax.swing.Box.createVerticalStrut(8));
        javax.swing.JCheckBox grid = new javax.swing.JCheckBox("Grid", viewportPanel.renderer().style.grid);
        grid.addActionListener(e -> { viewportPanel.renderer().style.grid = grid.isSelected(); viewportPanel.repaint(); });
        javax.swing.JCheckBox axes = new javax.swing.JCheckBox("Axes", viewportPanel.renderer().style.axes);
        axes.addActionListener(e -> { viewportPanel.renderer().style.axes = axes.isSelected(); viewportPanel.repaint(); });
        javax.swing.JCheckBox shadows = new javax.swing.JCheckBox("Shadows", viewportPanel.renderer().style.shadows);
        shadows.addActionListener(e -> { viewportPanel.renderer().style.shadows = shadows.isSelected(); viewportPanel.repaint(); });
        javax.swing.JCheckBox cull = new javax.swing.JCheckBox("Backface culling", viewportPanel.renderer().style.backfaceCulling);
        cull.addActionListener(e -> { viewportPanel.renderer().style.backfaceCulling = cull.isSelected(); viewportPanel.repaint(); });
        javax.swing.JCheckBox origins = new javax.swing.JCheckBox("Origins", viewportPanel.renderer().style.showOrigins);
        origins.addActionListener(e -> { viewportPanel.renderer().style.showOrigins = origins.isSelected(); viewportPanel.repaint(); });
        javax.swing.JCheckBox cursor = new javax.swing.JCheckBox("3D Cursor", viewportPanel.renderer().style.show3dCursor);
        cursor.addActionListener(e -> { viewportPanel.renderer().style.show3dCursor = cursor.isSelected(); viewportPanel.repaint(); });
        javax.swing.JCheckBox normals = new javax.swing.JCheckBox("Face Normals", viewportPanel.renderer().style.showNormals);
        normals.addActionListener(e -> { viewportPanel.renderer().style.showNormals = normals.isSelected(); viewportPanel.repaint(); });
        javax.swing.JCheckBox orient = new javax.swing.JCheckBox("Face Orientation", viewportPanel.renderer().style.faceOrientation);
        orient.addActionListener(e -> { viewportPanel.renderer().style.faceOrientation = orient.isSelected(); viewportPanel.repaint(); });
        javax.swing.JCheckBox objWire = new javax.swing.JCheckBox("Active object wire overlay");
        objWire.addActionListener(e -> { SceneObject o = scene.active(); if (o == null) return; final boolean old=o.showWire; final boolean val=objWire.isSelected(); if (old==val) return; commandStack.execute(new com.threedjava.edit.Command(){ public void execute(){ o.showWire=val; viewportPanel.repaint(); refreshOutliner(); refreshProps(); } public void undo(){ o.showWire=old; viewportPanel.repaint(); refreshOutliner(); refreshProps(); } public String name(){ return "Toggle Wire"; } }); });
        p.add(grid); p.add(axes); p.add(shadows); p.add(cull); p.add(origins); p.add(cursor); p.add(normals); p.add(orient); p.add(objWire);
        p.add(javax.swing.Box.createVerticalGlue());
        return p;
    }

    private javax.swing.JPanel buildModifierPropsPanel() {
        javax.swing.JPanel p = new javax.swing.JPanel(new java.awt.BorderLayout());
        p.setBorder(BorderFactory.createEmptyBorder(8,8,8,8));
        javax.swing.JList<String> list = new javax.swing.JList<>(modifierListModel);
        p.add(new javax.swing.JLabel("Modifiers (active object)"), java.awt.BorderLayout.NORTH);
        p.add(new javax.swing.JScrollPane(list), java.awt.BorderLayout.CENTER);
        Runnable refreshList = () -> {
            modifierListModel.clear();
            SceneObject o = scene.active();
            if (o != null) {
                for (int i = 0; i < o.modifiers.size(); i++) {
                    com.threedjava.mesh.Modifier m = o.modifiers.get(i);
                    modifierListModel.addElement((i + 1) + ". " + m.name() + (m.enabled() ? "" : " (off)"));
                }
            }
        };
        refreshModifierList = refreshList;
        javax.swing.JButton refresh = new javax.swing.JButton("Refresh");
        refresh.addActionListener(e -> refreshList.run());
        javax.swing.JButton toggle = new javax.swing.JButton("Toggle");
        toggle.addActionListener(e -> {
            SceneObject o = scene.active(); int idx = list.getSelectedIndex();
            if (o == null || idx < 0 || idx >= o.modifiers.size()) return;
            com.threedjava.mesh.Modifier m = o.modifiers.get(idx);
            final boolean before = m.enabled(); final boolean after = !before;
            commandStack.execute(new com.threedjava.edit.Command() {
                public String name(){ return "Toggle Modifier"; }
                public void execute(){ setModifierEnabled(m, after); viewportPanel.repaint(); refreshOutliner(); refreshProps(); refreshList.run(); }
                public void undo(){ setModifierEnabled(m, before); viewportPanel.repaint(); refreshOutliner(); refreshProps(); refreshList.run(); }
            });
        });
        javax.swing.JButton remove = new javax.swing.JButton("Remove");
        remove.addActionListener(e -> {
            SceneObject o = scene.active(); int idx = list.getSelectedIndex();
            if (o == null || idx < 0 || idx >= o.modifiers.size()) return;
            final com.threedjava.mesh.Modifier m = o.modifiers.get(idx); final int at = idx;
            commandStack.execute(new com.threedjava.edit.Command() {
                public String name(){ return "Remove Modifier"; }
                public void execute(){ o.modifiers.remove(m); viewportPanel.repaint(); refreshOutliner(); refreshProps(); refreshList.run(); }
                public void undo(){ o.modifiers.add(Math.min(at, o.modifiers.size()), m); viewportPanel.repaint(); refreshOutliner(); refreshProps(); refreshList.run(); }
            });
        });
        javax.swing.JButton up = new javax.swing.JButton("Up");
        up.addActionListener(e -> {
            SceneObject o = scene.active(); int idx = list.getSelectedIndex();
            if (o == null || idx <= 0 || idx >= o.modifiers.size()) return;
            commandStack.execute(new com.threedjava.edit.Command() {
                public String name(){ return "Move Modifier Up"; }
                public void execute(){ java.util.Collections.swap(o.modifiers, idx, idx-1); viewportPanel.repaint(); refreshOutliner(); refreshProps(); refreshList.run(); list.setSelectedIndex(idx-1); }
                public void undo(){ java.util.Collections.swap(o.modifiers, idx, idx-1); viewportPanel.repaint(); refreshOutliner(); refreshProps(); refreshList.run(); list.setSelectedIndex(idx); }
            });
        });
        javax.swing.JButton down = new javax.swing.JButton("Down");
        down.addActionListener(e -> {
            SceneObject o = scene.active(); int idx = list.getSelectedIndex();
            if (o == null || idx < 0 || idx >= o.modifiers.size()-1) return;
            commandStack.execute(new com.threedjava.edit.Command() {
                public String name(){ return "Move Modifier Down"; }
                public void execute(){ java.util.Collections.swap(o.modifiers, idx, idx+1); viewportPanel.repaint(); refreshOutliner(); refreshProps(); refreshList.run(); list.setSelectedIndex(idx+1); }
                public void undo(){ java.util.Collections.swap(o.modifiers, idx, idx+1); viewportPanel.repaint(); refreshOutliner(); refreshProps(); refreshList.run(); list.setSelectedIndex(idx); }
            });
        });
        javax.swing.JButton applyAll = new javax.swing.JButton("Apply All");
        applyAll.addActionListener(e -> {
            SceneObject o = scene.active(); if (o == null || o.modifiers.isEmpty()) return;
            final com.threedjava.mesh.Mesh before = o.mesh.copy();
            final java.util.List<com.threedjava.mesh.Modifier> mods = new java.util.ArrayList<>(o.modifiers);
            commandStack.execute(new com.threedjava.edit.Command() {
                public String name(){ return "Apply Modifiers"; }
                public void execute(){ o.mesh = o.evaluatedMesh(); o.modifiers.clear(); viewportPanel.repaint(); refreshOutliner(); refreshProps(); refreshList.run(); }
                public void undo(){ o.mesh = before.copy(); o.modifiers.clear(); o.modifiers.addAll(mods); viewportPanel.repaint(); refreshOutliner(); refreshProps(); refreshList.run(); }
            });
        });
        javax.swing.JPanel btns = new javax.swing.JPanel(new java.awt.GridLayout(0, 3, 4, 4));
        btns.add(refresh); btns.add(toggle); btns.add(remove); btns.add(up); btns.add(down); btns.add(applyAll);
        javax.swing.JButton manage = new javax.swing.JButton("Manage...");
        manage.addActionListener(e -> { manageModifiers(); refreshList.run(); });
        btns.add(manage);
        p.add(btns, java.awt.BorderLayout.SOUTH);
        refreshList.run();
        return p;
    }

    private javax.swing.JPanel buildPropsPanel() {
        javax.swing.JPanel p = new javax.swing.JPanel();
        p.setLayout(new javax.swing.BoxLayout(p, javax.swing.BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createTitledBorder("Properties"));
        p.add(propName); p.add(propTransform);
        java.util.function.BiFunction<String, javax.swing.JTextField[], javax.swing.JPanel> row = (label, fields) -> {
            javax.swing.JPanel r = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 2, 0));
            r.add(new javax.swing.JLabel(label));
            for (javax.swing.JTextField f : fields) r.add(f);
            r.setAlignmentX(0f);
            return r;
        };
        p.add(row.apply("Pos", new javax.swing.JTextField[]{propPX, propPY, propPZ}));
        p.add(row.apply("Rot", new javax.swing.JTextField[]{propRX, propRY, propRZ}));
        p.add(row.apply("Scl", new javax.swing.JTextField[]{propSX, propSY, propSZ}));
        javax.swing.JButton applyTransformBtn = new javax.swing.JButton("Apply Transform Fields");
        applyTransformBtn.setAlignmentX(0f);
        applyTransformBtn.addActionListener(e -> applyTransformFromProps());
        p.add(applyTransformBtn);
        p.add(propVerts); p.add(propMat); p.add(propTex); p.add(propShade); p.add(propMods);
        javax.swing.JButton colorBtn = new javax.swing.JButton("Set Material Color");
        colorBtn.addActionListener(e -> {
            SceneObject o = scene.active(); if (o == null) return;
            java.awt.Color c = javax.swing.JColorChooser.showDialog(this, "Material Color", java.awt.Color.GRAY);
            if (c != null) {
                final com.threedjava.math.Vec3 old = o.material.albedo;
                final com.threedjava.math.Vec3 neu = new com.threedjava.math.Vec3(c.getRed()/255.0, c.getGreen()/255.0, c.getBlue()/255.0);
                commandStack.execute(new com.threedjava.edit.Command() {
                    public String name(){ return "Set Material Color"; }
                    public void execute(){ o.material.albedo = neu; viewportPanel.repaint(); refreshProps(); }
                    public void undo(){ o.material.albedo = old; viewportPanel.repaint(); refreshProps(); }
                });
            }
        });
        p.add(colorBtn);
        javax.swing.JButton texBtn = new javax.swing.JButton("Load Texture...");
        texBtn.addActionListener(e -> loadTextureForActive());
        javax.swing.JButton clearTex = new javax.swing.JButton("Clear Texture");
        clearTex.addActionListener(e -> {
            SceneObject o = scene.active(); if (o==null) return;
            final java.awt.image.BufferedImage oldTex = o.material.texture; final String oldPath = o.material.texturePath;
            commandStack.execute(new com.threedjava.edit.Command() {
                public String name(){ return "Clear Texture"; }
                public void execute(){ o.material.texture=null; o.material.texturePath=null; viewportPanel.repaint(); refreshProps(); }
                public void undo(){ o.material.texture=oldTex; o.material.texturePath=oldPath; viewportPanel.repaint(); refreshProps(); }
            });
        });
        p.add(texBtn); p.add(clearTex);
        javax.swing.JButton visBtn = new javax.swing.JButton("Toggle Visible");
        visBtn.addActionListener(e -> { SceneObject o=scene.active(); if(o==null) return; o.visible=!o.visible; refreshOutliner(); viewportPanel.repaint(); refreshProps(); });
        javax.swing.JButton wireBtn = new javax.swing.JButton("Toggle Wire Overlay");
        wireBtn.addActionListener(e -> { SceneObject o=scene.active(); if(o==null) return; final boolean old=o.showWire; commandStack.execute(new com.threedjava.edit.Command(){ public void execute(){ o.showWire=!old; viewportPanel.repaint(); refreshProps(); refreshOutliner(); } public void undo(){ o.showWire=old; viewportPanel.repaint(); refreshProps(); refreshOutliner(); } public String name(){ return "Toggle Wire"; } }); });
        javax.swing.JButton renameBtn = new javax.swing.JButton("Rename...");
        renameBtn.addActionListener(e -> { SceneObject o=scene.active(); if(o==null) return; String n = JOptionPane.showInputDialog(this, "Name:", o.name); if(n!=null && !n.trim().isEmpty()){ o.name=n.trim(); refreshOutliner(); refreshProps(); }});
        javax.swing.JButton transformBtn = new javax.swing.JButton("Set Transform...");
        transformBtn.addActionListener(e -> setTransformDialog());
        javax.swing.JButton normalsBtn = new javax.swing.JButton("Recalc Normals");
        normalsBtn.addActionListener(e -> { SceneObject o=scene.active(); if(o==null) return; viewportPanel.execute(new com.threedjava.edit.MeshEditCommand(o, "Recalculate Normals", m -> com.threedjava.mesh.MeshOps.recalculateNormals(m))); });
        p.add(visBtn); p.add(wireBtn); p.add(renameBtn); p.add(transformBtn); p.add(normalsBtn);
        javax.swing.JButton modBtn = new javax.swing.JButton("Manage Modifiers...");
        modBtn.addActionListener(e -> manageModifiers());
        javax.swing.JButton applyMods = new javax.swing.JButton("Apply Modifiers");
        applyMods.addActionListener(e -> {
            SceneObject o=scene.active(); if(o==null || o.modifiers.isEmpty()) return;
            final com.threedjava.mesh.Mesh before = o.mesh.copy();
            final java.util.List<com.threedjava.mesh.Modifier> mods = new java.util.ArrayList<>(o.modifiers);
            commandStack.execute(new com.threedjava.edit.Command() {
                public String name(){ return "Apply Modifiers"; }
                public void execute(){ o.mesh = o.evaluatedMesh(); o.modifiers.clear(); refreshOutliner(); viewportPanel.repaint(); refreshProps(); }
                public void undo(){ o.mesh = before.copy(); o.modifiers.clear(); o.modifiers.addAll(mods); refreshOutliner(); viewportPanel.repaint(); refreshProps(); }
            });
        });
        p.add(modBtn); p.add(applyMods);
        return p;
    }

    private void loadTextureForActive() {
        SceneObject o = scene.active(); if (o == null) return;
        javax.swing.JFileChooser chooser = new javax.swing.JFileChooser();
        if (chooser.showOpenDialog(this) != javax.swing.JFileChooser.APPROVE_OPTION) return;
        try {
            java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(chooser.getSelectedFile());
            if (img == null) throw new IllegalArgumentException("Unsupported image");
            final java.awt.image.BufferedImage oldTex = o.material.texture; final String oldPath = o.material.texturePath;
            final java.awt.image.BufferedImage newTex = img; final String newPath = chooser.getSelectedFile().getPath();
            commandStack.execute(new com.threedjava.edit.Command() {
                public String name(){ return "Set Texture"; }
                public void execute(){ o.material.texture=newTex; o.material.texturePath=newPath; viewportPanel.repaint(); refreshProps(); }
                public void undo(){ o.material.texture=oldTex; o.material.texturePath=oldPath; viewportPanel.repaint(); refreshProps(); }
            });
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Texture load failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void refreshProps() {
        SceneObject o = scene.active();
        if (o == null) { propName.setText("Name: -"); propTransform.setText("Transform: -"); propPX.setText(""); propPY.setText(""); propPZ.setText(""); propRX.setText(""); propRY.setText(""); propRZ.setText(""); propSX.setText(""); propSY.setText(""); propSZ.setText(""); propVerts.setText("Verts: -"); propMat.setText("Material: -"); propTex.setText("Texture: -"); propShade.setText("Shading: -"); propMods.setText("Modifiers: -"); refreshModifierList.run(); return; }
        propName.setText("Name: " + o.name);
        propTransform.setText(String.format(java.util.Locale.ROOT,
                "Loc: %.2f %.2f %.2f  Rot: %.2f %.2f %.2f  Scl: %.2f %.2f %.2f",
                o.transform.position.x, o.transform.position.y, o.transform.position.z,
                o.transform.rotation.x, o.transform.rotation.y, o.transform.rotation.z,
                o.transform.scale.x, o.transform.scale.y, o.transform.scale.z));
        java.util.function.DoubleFunction<String> fmt = v -> String.format(java.util.Locale.ROOT, "%.4f", v);
        if (!propPX.isFocusOwner()) propPX.setText(fmt.apply(o.transform.position.x));
        if (!propPY.isFocusOwner()) propPY.setText(fmt.apply(o.transform.position.y));
        if (!propPZ.isFocusOwner()) propPZ.setText(fmt.apply(o.transform.position.z));
        if (!propRX.isFocusOwner()) propRX.setText(fmt.apply(o.transform.rotation.x));
        if (!propRY.isFocusOwner()) propRY.setText(fmt.apply(o.transform.rotation.y));
        if (!propRZ.isFocusOwner()) propRZ.setText(fmt.apply(o.transform.rotation.z));
        if (!propSX.isFocusOwner()) propSX.setText(fmt.apply(o.transform.scale.x));
        if (!propSY.isFocusOwner()) propSY.setText(fmt.apply(o.transform.scale.y));
        if (!propSZ.isFocusOwner()) propSZ.setText(fmt.apply(o.transform.scale.z));
        propVerts.setText("V:" + o.mesh.vertexCount() + " E:" + o.mesh.edgeCount() + " F:" + o.mesh.faceCount());
        com.threedjava.math.Vec3 a = o.material.albedo;
        propMat.setText(String.format("Material RGB: %.2f %.2f %.2f  M:%.2f R:%.2f", a.x, a.y, a.z, o.material.metallic, o.material.roughness));
        propTex.setText("Texture: " + (o.material.texturePath == null ? "(none)" : o.material.texturePath));
        propShade.setText("Shading: " + (o.smoothShading ? "Smooth" : "Flat") + "  Visible: " + o.visible + "  Wire: " + o.showWire);
        StringBuilder mods = new StringBuilder("Modifiers: ");
        if (o.modifiers.isEmpty()) mods.append("(none)");
        else for (int i=0;i<o.modifiers.size();i++) { if(i>0) mods.append(", "); mods.append(o.modifiers.get(i).name()); }
        int keyCount = 0;
        java.util.List<com.threedjava.animation.Keyframe> track = timelinePanel.animation.tracks().get(o.name);
        if (track != null) keyCount = track.size();
        propMods.setText(mods.toString() + "  |  Keys: " + keyCount);
        refreshModifierList.run();
    }

    private void syncViewportHeader() {
        if (syncingUi) return;
        syncingUi = true;
        try {
            if (orientationCombo != null && orientationCombo.getSelectedItem() != scene.orientation()) orientationCombo.setSelectedItem(scene.orientation());
            if (pivotCombo != null && pivotCombo.getSelectedItem() != scene.pivot()) pivotCombo.setSelectedItem(scene.pivot());
            if (snapCheck != null && snapCheck.isSelected() != viewportPanel.isSnapEnabled()) snapCheck.setSelected(viewportPanel.isSnapEnabled());
            if (propEditCheck != null && propEditCheck.isSelected() != scene.proportionalEdit()) propEditCheck.setSelected(scene.proportionalEdit());
            if (autoKeyCheck != null && autoKeyCheck.isSelected() != scene.autoKey()) autoKeyCheck.setSelected(scene.autoKey());
            if (shadingCombo != null) {
                String want = "Wireframe";
                if (viewportPanel.renderer().renderMode == com.threedjava.render.RenderMode.SOLID) {
                    com.threedjava.render.RenderStyle.SolidWireOverlay ov = viewportPanel.renderer().style.solidWireOverlay;
                    want = (ov == com.threedjava.render.RenderStyle.SolidWireOverlay.OFF) ? "Solid"
                            : (ov == com.threedjava.render.RenderStyle.SolidWireOverlay.SELECTED_ONLY ? "Solid (Selected Wire)" : "Solid+Wire");
                }
                if (!want.equals(shadingCombo.getSelectedItem())) shadingCombo.setSelectedItem(want);
            }
        } finally { syncingUi = false; }
    }

    private void updateStatusBar() {
        SceneObject a = scene.active();
        String name = a == null ? "(none)" : a.name;
        String mode = scene.editMode().name();
        String em = scene.editMode() == com.threedjava.scene.EditMode.EDIT ? " / " + scene.elementMode().name() : "";
        String snap = viewportPanel.isSnapEnabled() ? "ON(" + viewportPanel.snapGrid() + ")" : "OFF";
        String overlay = viewportPanel.renderer().style.solidWireOverlay.name();
        String hint = viewportPanel.statusHint();
        String pe = scene.proportionalEdit() ? "ON(r=" + scene.proportionalRadius() + ")" : "OFF";
        String ak = scene.autoKey() ? "ON" : "OFF";
        int selCount = scene.selectedObjects().size();
        int objCount = scene.objects().size();
        String elemSel = "";
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT && a != null) {
            int sv=0,se=0,sf=0;
            for (com.threedjava.mesh.Vertex v : a.mesh.vertices()) if (v.selected) sv++;
            for (com.threedjava.mesh.Edge e : a.mesh.edges()) if (e.selected) se++;
            for (com.threedjava.mesh.Face f : a.mesh.faces()) if (f.selected) sf++;
            elemSel = " | V/E/F sel: " + sv + "/" + se + "/" + sf;
        }
        statusBar.setText("Mode: " + mode + em + " | Orient: " + scene.orientation().label() + " | Pivot: " + scene.pivot() + " | PE: " + pe + " | AutoKey: " + ak + " | Active: " + name + " | Sel: " + selCount + "/" + objCount + elemSel + " | Snap: " + snap + " | Wire: " + overlay + " | " + hint);
        syncViewportHeader();
    }

    private void addOutlinerObjectNode(javax.swing.tree.DefaultMutableTreeNode parentNode, SceneObject o, java.util.Set<SceneObject> seen) {
        if (o == null || !seen.add(o)) return;
        javax.swing.tree.DefaultMutableTreeNode objNode = new javax.swing.tree.DefaultMutableTreeNode(o);
        objNode.add(new javax.swing.tree.DefaultMutableTreeNode("Vertices: " + o.mesh.vertexCount()));
        objNode.add(new javax.swing.tree.DefaultMutableTreeNode("Edges: " + o.mesh.edgeCount()));
        objNode.add(new javax.swing.tree.DefaultMutableTreeNode("Faces: " + o.mesh.faceCount()));
        int keys = timelinePanel.animation.tracks().get(o.name) == null ? 0 : timelinePanel.animation.tracks().get(o.name).size();
        if (keys > 0) objNode.add(new javax.swing.tree.DefaultMutableTreeNode("Keyframes: " + keys));
        for (SceneObject child : o.children) {
            if (scene.objects().contains(child)) addOutlinerObjectNode(objNode, child, seen);
        }
        parentNode.add(objNode);
    }

    void refreshOutliner() {
        outlinerRoot.removeAllChildren();
        java.util.Set<SceneObject> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (SceneObject o : scene.objects()) {
            if (o.parent != null && scene.objects().contains(o.parent)) continue; // child will be added under parent
            addOutlinerObjectNode(outlinerRoot, o, seen);
        }
        // safety: add any remaining objects (broken parent refs)
        for (SceneObject o : scene.objects()) {
            if (!seen.contains(o)) addOutlinerObjectNode(outlinerRoot, o, seen);
        }
        outlinerTreeModel.reload();
        // expand
        for (int i = 0; i < outliner.getRowCount(); i++) outliner.expandRow(i);
        refreshProps();
        updateStatusBar();
    }

    // keep AbstractAction referenced (scaffold convenience)
    @SuppressWarnings("unused")
    private static AbstractAction action(String name, java.util.function.Consumer<ActionEvent> fn) {
        return new AbstractAction(name) {
            @Override public void actionPerformed(ActionEvent e) { fn.accept(e); }
        };
    }
}
