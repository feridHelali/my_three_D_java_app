package com.threedjava.app;

import com.threedjava.mesh.Mesh;
import com.threedjava.edit.Command;
import com.threedjava.edit.CommandStack;
import com.threedjava.edit.Tool;
import com.threedjava.edit.ToolManager;
import com.threedjava.edit.TransformSession;
import com.threedjava.edit.tools.MoveTool;
import com.threedjava.edit.tools.RotateTool;
import com.threedjava.edit.tools.ScaleTool;
import com.threedjava.edit.tools.SelectTool;
import com.threedjava.input.ContextualMouseButton;
import com.threedjava.render.Gizmo;
import com.threedjava.math.Vec3;
import com.threedjava.mesh.Axis;
import com.threedjava.scene.Camera;
import com.threedjava.math.Mat4;
import com.threedjava.render.Picker;
import com.threedjava.render.Viewport;
import com.threedjava.render.WireframeRenderer;
import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.InputEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.event.KeyEvent;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import java.awt.image.BufferedImage;

/**
 * Swing viewport. Wireframe rendering; mouse orbit/pan/zoom; click pick; renders into a
 * {@link BufferedImage} then blits (simple double buffering). No shading/shadows.
 */
@SuppressWarnings("serial")
public final class ViewportPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private final Scene scene;
    private final CommandStack commandStack;
    private final WireframeRenderer renderer = new WireframeRenderer();
    private final Viewport viewport;

    private int lastX, lastY;
    private int transformStartX, transformStartY;
    private Runnable onChange = () -> { };

    /** Active editing tool (rotation/move/scale...). */
    private final ToolManager toolManager = new ToolManager();
    /** Contextual mouse-button policy for rotation. */
    private final ContextualMouseButton mousePolicy = new ContextualMouseButton();
    /** 3-axis transform gizmo (Move/Rotate/Scale) in a viewport corner. */
    private final Gizmo gizmo = new Gizmo();
    /** Active interactive Grab/Rotate/Scale session, or null. */
    private TransformSession transforming;
    private int lastDragDx, lastDragDy;
    private double lastDragWpp = 0.01;
    private com.threedjava.math.Vec3 lastDragRight = com.threedjava.math.Vec3.UNIT_X;
    private com.threedjava.math.Vec3 lastDragUp = com.threedjava.math.Vec3.UNIT_Y;
    private boolean snapBase;
    private double snapGrid = 1.0;
    public void toggleSnap() { this.snapBase = !this.snapBase; onChange.run(); }
    public boolean isSnapEnabled() { return snapBase; }
    public void setSnapGrid(double g) { this.snapGrid = Math.max(1e-6, g); onChange.run(); }
    public double snapGrid() { return snapGrid; }
    // box select
    private boolean boxSelecting;
    private boolean pendingSelectClick;
    private int boxX1, boxY1, boxX2, boxY2;
    // circle select (C)
    private boolean circleSelectMode;
    private int circleRadius = 24;
    private int circleX, circleY;
    // lasso select (Shift+J)
    private boolean lassoSelectMode;
    private boolean lassoActive;
    private final java.util.List<java.awt.Point> lassoPoints = new java.util.ArrayList<>();
    // knife (interactive)
    private boolean knifeMode;
    private final StringBuilder numericInput = new StringBuilder();
    private boolean knifeDragging;
    private int knifeX0, knifeY0, knifeX1, knifeY1;
    private Axis knifeAxis;
    // interactive edge/vertex slide (GG)
    private boolean sliding;
    private SceneObject slideObject;
    private com.threedjava.mesh.Mesh slideBefore;
    private int slideStartX;
    private double slideFactor;

    public ViewportPanel(Scene scene, CommandStack commandStack) {
        this.scene = scene;
        this.commandStack = commandStack;
        this.viewport = new Viewport(800, 600, scene.camera());
        setBackground(Color.DARK_GRAY);
        setPreferredSize(new Dimension(800, 600));
        setFocusable(true);

        MouseAdapter ma = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                lastX = e.getX(); lastY = e.getY();
                requestFocusInWindow();
                if (sliding) {
                    if (e.getButton() == MouseEvent.BUTTON1) { commitSlide(); return; }
                    if (e.getButton() == MouseEvent.BUTTON3) { cancelSlide(); return; }
                }
                if (knifeMode && e.getButton() == MouseEvent.BUTTON1) {
                    knifeDragging = true;
                    knifeX0 = e.getX(); knifeY0 = e.getY(); knifeX1 = knifeX0; knifeY1 = knifeY0;
                    repaint();
                    return;
                }
                if (transforming != null) {
                    // RMB cancels active transform; LMB release confirms (handled in mouseReleased)
                    if (e.getButton() == MouseEvent.BUTTON3) {
                        transforming.cancel();
                        transforming = null;
                        numericInput.setLength(0);
                        gizmo.setActiveHandle(com.threedjava.render.Gizmo.Handle.NONE);
                        setCursor(Cursor.getDefaultCursor());
                        repaint(); onChange.run();
                    }
                    return;
                }
                if ((circleSelectMode || lassoSelectMode) && e.getButton() == MouseEvent.BUTTON3) {
                    circleSelectMode = false; lassoSelectMode = false; lassoActive = false; lassoPoints.clear();
                    repaint(); onChange.run();
                    return;
                }
                if (e.getButton() == MouseEvent.BUTTON1 && !isPanGesture(e)) {
                    com.threedjava.render.Gizmo.Handle h = gizmo.hitTest(
                            e.getX(), e.getY(), Math.max(1, getWidth()), Math.max(1, getHeight()), scene.camera());
                    SceneObject sel = scene.active();
                    if (h != com.threedjava.render.Gizmo.Handle.NONE && sel != null && sel.selected) {
                        gizmo.setActiveHandle(h);
                        transforming = new TransformSession(sel, gizmoMode(), axisForHandle(h), snapBase, scene.orientation()); transforming.setPivot(scene.pivot(), scene.cursor().position); transforming.setSnapGrid(snapGrid); transforming.setProportional(scene.proportionalEdit(), scene.proportionalRadius());
                        numericInput.setLength(0);
                        transformStartX = e.getX();
                        transformStartY = e.getY();
                        setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
                        return;
                    }
                    TransformSession.Mode mode = transformMode();
                    if (mode != null) {
                        pickAt(e.getX(), e.getY(), e.isShiftDown(), e.isAltDown());
                        sel = scene.active();
                        if (sel != null && sel.selected) {
                            transforming = new TransformSession(sel, mode, null, snapBase, scene.orientation()); transforming.setPivot(scene.pivot(), scene.cursor().position); transforming.setSnapGrid(snapGrid); transforming.setProportional(scene.proportionalEdit(), scene.proportionalRadius()); transforming.setProportional(scene.proportionalEdit(), scene.proportionalRadius());
                            numericInput.setLength(0);
                            transformStartX = e.getX();
                            transformStartY = e.getY();
                            setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
                        }
                    } else {
                        // Select tool: defer pick to release; drag becomes box select
                        if (circleSelectMode) {
                            boxSelecting = false; pendingSelectClick = false;
                            circleX = e.getX(); circleY = e.getY();
                            applyCircleSelect(circleX, circleY, e.isShiftDown(), e.isControlDown());
                            repaint(); onChange.run();
                            return;
                        } else if (lassoSelectMode) {
                            boxSelecting = false; pendingSelectClick = false;
                            lassoActive = true;
                            lassoPoints.clear();
                            lassoPoints.add(new java.awt.Point(e.getX(), e.getY()));
                            repaint(); onChange.run();
                            return;
                        } else {
                            boxSelecting = false;
                            pendingSelectClick = true;
                            boxX1 = boxX2 = e.getX(); boxY1 = boxY2 = e.getY();
                        }
                    }
                }
            }
            @Override public void mouseReleased(MouseEvent e) {
                if (sliding && e.getButton() == MouseEvent.BUTTON1) { commitSlide(); return; }
                if (knifeDragging && e.getButton() == MouseEvent.BUTTON1) {
                    knifeDragging = false;
                    applyKnifeCut(knifeX0, knifeY0, knifeX1, knifeY1);
                    knifeMode = false;
                    knifeAxis = null;
                    repaint(); onChange.run();
                    return;
                }
                if (transforming != null) {
                    commitTransformWithAutoKey();
                } else if (lassoActive && e.getButton() == MouseEvent.BUTTON1) {
                    applyLassoSelect(e.isShiftDown(), e.isControlDown());
                    lassoActive = false;
                    lassoPoints.clear();
                    repaint(); onChange.run();
                } else if (boxSelecting && e.getButton() == MouseEvent.BUTTON1) {
                    boxSelect(boxX1, boxY1, boxX2, boxY2, e.isShiftDown(), e.isControlDown());
                    boxSelecting = false; pendingSelectClick = false;
                    repaint(); onChange.run();
                } else if (pendingSelectClick && e.getButton() == MouseEvent.BUTTON1) {
                    pickAt(e.getX(), e.getY(), e.isShiftDown(), e.isAltDown());
                    pendingSelectClick = false; boxSelecting = false;
                }
                pendingSelectClick = pendingSelectClick && e.getButton() != MouseEvent.BUTTON1;
                setCursor(Cursor.getDefaultCursor());
            }
            @Override public void mouseDragged(MouseEvent e) {
                if (knifeDragging) {
                    knifeX1 = e.getX(); knifeY1 = e.getY();
                    repaint();
                    return;
                }
                if (sliding) {
                    double speed = e.isShiftDown() ? 0.002 : 0.01;
                    slideFactor = (e.getX() - slideStartX) * speed;
                    if (slideObject != null && slideBefore != null) {
                        slideObject.mesh = slideBefore.copy();
                        final double f = slideFactor;
                        com.threedjava.mesh.MeshOps.edgeSlideSelected(slideObject.mesh, f);
                        slideObject.mesh.rebuild();
                    }
                    repaint(); onChange.run();
                    return;
                }
                int dx = e.getX() - lastX, dy = e.getY() - lastY;
                lastX = e.getX(); lastY = e.getY();
                if (transforming != null) {
                    int totalDx = e.getX() - transformStartX;
                    int totalDy = e.getY() - transformStartY;
                    applyTransformDrag(totalDx, totalDy, e);
                } else if (isRightDrag(e)) {
                    scene.camera().orbit(-dx * 0.01, dy * 0.01);
                    setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                } else if (isPanGesture(e)) {
                    scene.camera().pan(dx, dy, 0.002);
                    setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                } else if (circleSelectMode && (e.getModifiersEx() & InputEvent.BUTTON1_DOWN_MASK) != 0 && transformMode() == null) {
                    circleX = e.getX(); circleY = e.getY();
                    applyCircleSelect(circleX, circleY, e.isShiftDown(), e.isControlDown());
                } else if (lassoActive && (e.getModifiersEx() & InputEvent.BUTTON1_DOWN_MASK) != 0 && transformMode() == null) {
                    java.awt.Point p = new java.awt.Point(e.getX(), e.getY());
                    java.awt.Point last = lassoPoints.isEmpty() ? null : lassoPoints.get(lassoPoints.size() - 1);
                    if (last == null || last.distance(p) >= 2.0) lassoPoints.add(p);
                } else if ((e.getModifiersEx() & InputEvent.BUTTON1_DOWN_MASK) != 0 && transformMode() == null) {
                    // box select in select tool
                    boxX2 = e.getX(); boxY2 = e.getY();
                    if (Math.abs(boxX2 - boxX1) > 3 || Math.abs(boxY2 - boxY1) > 3) boxSelecting = true;
                }
                repaint(); onChange.run();
            }
            @Override public void mouseWheelMoved(MouseWheelEvent e) {
                if (circleSelectMode) {
                    int delta = e.getWheelRotation() < 0 ? 4 : -4;
                    circleRadius = Math.max(6, Math.min(400, circleRadius + delta));
                    repaint(); onChange.run();
                    return;
                }
                if (transforming != null && scene.proportionalEdit()) {
                    double factor = e.getWheelRotation() < 0 ? 1.1 : 0.9;
                    scene.setProportionalRadius(scene.proportionalRadius() * factor);
                    transforming.setProportional(true, scene.proportionalRadius());
                    transforming.drag(lastDragDx, lastDragDy, lastDragWpp, lastDragRight, lastDragUp);
                    repaint(); onChange.run();
                    return;
                }
                double factor = e.getWheelRotation() < 0 ? 1.0 / 1.1 : 1.1;
                scene.camera().zoom(factor);
                repaint(); onChange.run();
            }
        };
        addMouseListener(ma);
        addMouseMotionListener(ma);
        addMouseWheelListener(ma);

        addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                viewport.resize(getWidth(), getHeight());
                repaint();
            }
        });

        installKeyBindings();
        addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyTyped(java.awt.event.KeyEvent e) {
                if (transforming == null && !sliding) return;
                char c = e.getKeyChar();
                if ((c >= '0' && c <= '9') || c == '.' || c == '-') {
                    numericInput.append(c);
                    if (sliding && numericInput.length() > 0) {
                        try { slideFactor = Double.parseDouble(numericInput.toString()); if (slideObject!=null && slideBefore!=null){ slideObject.mesh = slideBefore.copy(); final double f=slideFactor; com.threedjava.mesh.MeshOps.edgeSlideSelected(slideObject.mesh, f); slideObject.mesh.rebuild(); repaint(); onChange.run(); } } catch (Exception ignored) { repaint(); onChange.run(); }
                    } else {
                        previewNumericIfPossible();
                        repaint(); onChange.run();
                    }
                } else if (c == '\b') {
                    if (numericInput.length() > 0) numericInput.setLength(numericInput.length()-1);
                    if (sliding) { /* handled by bind backspace too */ }
                    previewNumericIfPossible();
                    repaint(); onChange.run();
                } else if (c == '\n' || c == '\r') {
                    if (sliding) {
                        if (numericInput.length() > 0) { try { slideFactor = Double.parseDouble(numericInput.toString()); } catch (Exception ignored) {} }
                        commitSlide();
                    } else {
                        applyNumericTransform();
                    }
                }
            }
        });
    }

    private void installKeyBindings() {
        JComponent root = this;
        // Blender-style: G grab, R rotate, S scale, Tab edit-mode toggle placeholder
        bind(root, "g", () -> { if (transforming != null && transforming.mode() == TransformSession.Mode.GRAB) { edgeSlidePrompt(); } else { activateTransformTool(TransformSession.Mode.GRAB); } });
        bind(root, "G", () -> { if (transforming != null && transforming.mode() == TransformSession.Mode.GRAB) { edgeSlidePrompt(); } else { activateTransformTool(TransformSession.Mode.GRAB); } });
        bind(root, "r", () -> activateTransformTool(TransformSession.Mode.ROTATE));
        bind(root, "R", () -> activateTransformTool(TransformSession.Mode.ROTATE));
        bind(root, "s", () -> activateTransformTool(TransformSession.Mode.SCALE));
        bind(root, "S", () -> activateTransformTool(TransformSession.Mode.SCALE));
        // axis constraints during transform + standalone
        bind(root, "x", () -> setAxisKey(Axis.X));
        bind(root, "y", () -> setAxisKey(Axis.Y));
        bind(root, "z", () -> setAxisKey(Axis.Z));
        bind(root, "X", () -> setAxisKey(Axis.X));
        bind(root, "Y", () -> setAxisKey(Axis.Y));
        bind(root, "Z", () -> setAxisKey(Axis.Z));
        bind(root, "shift X", () -> setAxisKey(Axis.X, true));
        bind(root, "shift Y", () -> setAxisKey(Axis.Y, true));
        bind(root, "shift Z", () -> setAxisKey(Axis.Z, true));
        // snap toggle
        bind(root, "shift S", () -> { snapBase = !snapBase; repaint(); onChange.run(); });
        bind(root, "shift TAB", () -> { snapBase = !snapBase; repaint(); onChange.run(); });
        bind(root, "o", () -> { scene.setProportionalEdit(!scene.proportionalEdit()); repaint(); onChange.run(); });
        bind(root, "O", () -> { scene.setProportionalEdit(!scene.proportionalEdit()); repaint(); onChange.run(); });
        bind(root, "shift A", () -> showAddMenu());
        bind(root, "shift D", () -> {
            if (transforming != null || sliding) return;
            SceneObject obj = scene.active();
            if (obj == null) return;
            execute(new com.threedjava.edit.DuplicateObjectCommand(scene, obj));
            activateTransformTool(com.threedjava.edit.TransformSession.Mode.GRAB);
        });
        bind(root, "h", () -> { if (transforming == null && !sliding) hideSelectedObjects(); });
        bind(root, "H", () -> { if (transforming == null && !sliding) hideSelectedObjects(); });
        bind(root, "alt H", () -> { if (transforming == null && !sliding) unhideAllObjects(); });
        bind(root, "shift H", () -> { if (transforming == null && !sliding) hideUnselectedObjects(); });
        // undo/redo (also available via menus)
        bind(root, "control Z", () -> { undo(); });
        bind(root, "control shift Z", () -> { redo(); });
        bind(root, "control Y", () -> { redo(); });
        // clear transforms (object mode)
        bind(root, "alt G", () -> clearObjectTransform(true, false, false));
        bind(root, "alt R", () -> clearObjectTransform(false, true, false));
        bind(root, "alt S", () -> clearObjectTransform(false, false, true));
        // confirm/cancel
        bind(root, "ENTER", () -> {
            if (sliding) {
                if (numericInput.length() > 0) {
                    try { slideFactor = Double.parseDouble(numericInput.toString()); if (slideObject!=null && slideBefore!=null){ slideObject.mesh = slideBefore.copy(); final double f=slideFactor; com.threedjava.mesh.MeshOps.edgeSlideSelected(slideObject.mesh, f); slideObject.mesh.rebuild(); } } catch (Exception ignored) {}
                }
                commitSlide(); return;
            }
            if (transforming == null) return;
            if (numericInput.length() > 0) { applyNumericTransform(); return; }
            commitTransformWithAutoKey();
        });
        bind(root, "BACK_SPACE", () -> {
            if ((transforming != null || sliding) && numericInput.length() > 0) {
                numericInput.setLength(numericInput.length() - 1);
                if (sliding) {
                    if (slideObject != null && slideBefore != null) {
                        slideObject.mesh = slideBefore.copy();
                        if (numericInput.length() > 0) {
                            try { slideFactor = Double.parseDouble(numericInput.toString()); } catch (Exception ignored) {}
                        }
                        final double f = slideFactor;
                        com.threedjava.mesh.MeshOps.edgeSlideSelected(slideObject.mesh, f);
                        slideObject.mesh.rebuild();
                    }
                } else {
                    previewNumericIfPossible();
                }
                repaint(); onChange.run();
                return;
            }
            deleteSelected();
        });
        bind(root, "ESCAPE", this::cancelTransform);
        // edit mode / element modes
        bind(root, "TAB", () -> { if (transforming != null || sliding) return; scene.setEditMode(scene.editMode() == com.threedjava.scene.EditMode.OBJECT ? com.threedjava.scene.EditMode.EDIT : com.threedjava.scene.EditMode.OBJECT); repaint(); onChange.run(); });
        bind(root, "1", () -> { if (transforming != null || sliding) return; scene.setEditMode(com.threedjava.scene.EditMode.EDIT); scene.setElementMode(com.threedjava.scene.ElementMode.VERTEX); repaint(); onChange.run(); });
        bind(root, "2", () -> { if (transforming != null || sliding) return; scene.setEditMode(com.threedjava.scene.EditMode.EDIT); scene.setElementMode(com.threedjava.scene.ElementMode.EDGE); repaint(); onChange.run(); });
        bind(root, "3", () -> { if (transforming != null || sliding) return; scene.setEditMode(com.threedjava.scene.EditMode.EDIT); scene.setElementMode(com.threedjava.scene.ElementMode.FACE); repaint(); onChange.run(); });
        bind(root, "F", () -> frameAll());
        bind(root, "HOME", () -> frameAll());
        bind(root, "PERIOD", () -> frameSelected());
        bind(root, "DECIMAL", () -> frameSelected());
        bind(root, "shift C", () -> { scene.cursor().cursorToOrigin(); repaint(); onChange.run(); });
        bind(root, "NUMPAD1", () -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.FRONT); scene.camera().orthographic = true; repaint(); onChange.run(); });
        bind(root, "ctrl NUMPAD1", () -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.BACK); scene.camera().orthographic = true; repaint(); onChange.run(); });
        bind(root, "NUMPAD3", () -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.RIGHT); scene.camera().orthographic = true; repaint(); onChange.run(); });
        bind(root, "ctrl NUMPAD3", () -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.LEFT); scene.camera().orthographic = true; repaint(); onChange.run(); });
        bind(root, "NUMPAD7", () -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.TOP); scene.camera().orthographic = true; repaint(); onChange.run(); });
        bind(root, "ctrl NUMPAD7", () -> { scene.camera().applyViewPreset(com.threedjava.scene.ViewPreset.BOTTOM); scene.camera().orthographic = true; repaint(); onChange.run(); });
        bind(root, "NUMPAD5", () -> { scene.camera().orthographic = !scene.camera().orthographic; repaint(); onChange.run(); });
        bind(root, "DELETE", () -> { if (transforming != null || sliding || knifeMode || knifeDragging) return; deleteSelected(); });
        bind(root, "K", () -> { if (transforming != null || sliding) return; knifeMode = !knifeMode; knifeDragging = false; knifeAxis = null; repaint(); onChange.run(); });
        bind(root, "I", () -> { if (transforming != null || sliding) return; insetSelectedFaces(); });
        bind(root, "ctrl R", () -> { if (transforming != null || sliding) return; loopCutSelectedEdge(); });
        bind(root, "A", () -> { if (transforming != null || sliding) return; toggleSelectAll(); });
        bind(root, "alt A", () -> { scene.clearSelection(); repaint(); onChange.run(); });
        bind(root, "M", () -> { if (transforming != null || sliding) return; mergeSelectedVerticesMenu(); });
        bind(root, "P", () -> { if (transforming != null || sliding) return; separateMenu(); });
        bind(root, "shift V", () -> { if (transforming != null || sliding) return; edgeSlidePrompt(); });
        bind(root, "ctrl L", () -> { SceneObject obj = scene.active(); if (obj!=null && scene.editMode()==com.threedjava.scene.EditMode.EDIT){ execute(new com.threedjava.edit.MeshEditCommand(obj, "Select Linked", m -> com.threedjava.mesh.MeshOps.selectLinked(m))); } });
        bind(root, "L", () -> { SceneObject obj = scene.active(); if (obj!=null && scene.editMode()==com.threedjava.scene.EditMode.EDIT){ execute(new com.threedjava.edit.MeshEditCommand(obj, "Select Linked", m -> com.threedjava.mesh.MeshOps.selectLinked(m))); } });
        bind(root, "ctrl I", () -> invertSelection());
        bind(root, "ctrl EQUALS", () -> { SceneObject obj=scene.active(); if(obj!=null && scene.editMode()==com.threedjava.scene.EditMode.EDIT){ com.threedjava.mesh.MeshOps.growSelection(obj.mesh); repaint(); onChange.run(); } });
        bind(root, "ctrl MINUS", () -> { SceneObject obj=scene.active(); if(obj!=null && scene.editMode()==com.threedjava.scene.EditMode.EDIT){ com.threedjava.mesh.MeshOps.shrinkSelection(obj.mesh); repaint(); onChange.run(); } });
        bind(root, "ctrl ADD", () -> { SceneObject obj=scene.active(); if(obj!=null && scene.editMode()==com.threedjava.scene.EditMode.EDIT){ com.threedjava.mesh.MeshOps.growSelection(obj.mesh); repaint(); onChange.run(); } });
        bind(root, "ctrl SUBTRACT", () -> { SceneObject obj=scene.active(); if(obj!=null && scene.editMode()==com.threedjava.scene.EditMode.EDIT){ com.threedjava.mesh.MeshOps.shrinkSelection(obj.mesh); repaint(); onChange.run(); } });
        bind(root, "alt L", () -> { SceneObject obj = scene.active(); if (obj!=null && scene.editMode()==com.threedjava.scene.EditMode.EDIT){ execute(new com.threedjava.edit.MeshEditCommand(obj, "Select Edge Loop", m -> com.threedjava.mesh.MeshOps.selectEdgeLoop(m))); repaint(); } });
        bind(root, "alt F", () -> { SceneObject obj = scene.active(); if (obj!=null && scene.editMode()==com.threedjava.scene.EditMode.EDIT){ execute(new com.threedjava.edit.MeshEditCommand(obj, "Make Face", m -> com.threedjava.mesh.MeshOps.makeFaceFromSelected(m))); } });
        bind(root, "ctrl shift N", () -> { SceneObject obj = scene.active(); if (obj!=null){ execute(new com.threedjava.edit.MeshEditCommand(obj, "Recalculate Normals", m -> com.threedjava.mesh.MeshOps.recalculateNormals(m))); } });
        bind(root, "ctrl B", () -> bevelSelected());
        bind(root, "E", () -> { if (transforming != null || sliding) return; extrudeSelected(); });
        bind(root, "W", () -> specialsMenu());
        bind(root, "ctrl T", () -> { SceneObject obj = scene.active(); if (obj!=null){ execute(new com.threedjava.edit.MeshEditCommand(obj, "Triangulate", m -> com.threedjava.mesh.MeshOps.triangulate(m))); } });
        bind(root, "B", () -> { if (transforming != null || sliding) return; circleSelectMode = false; lassoSelectMode = false; lassoActive = false; lassoPoints.clear(); toolManager.setActiveTool(new com.threedjava.edit.tools.SelectTool()); repaint(); onChange.run(); });
        bind(root, "C", () -> { if (transforming != null || sliding) return; circleSelectMode = !circleSelectMode; lassoSelectMode = false; toolManager.setActiveTool(new com.threedjava.edit.tools.SelectTool()); repaint(); onChange.run(); });
        bind(root, "OPEN_BRACKET", () -> { if (circleSelectMode) { circleRadius = Math.max(6, circleRadius - 4); repaint(); onChange.run(); } });
        bind(root, "CLOSE_BRACKET", () -> { if (circleSelectMode) { circleRadius = Math.min(400, circleRadius + 4); repaint(); onChange.run(); } });
        bind(root, "shift J", () -> { if (transforming != null || sliding) return; lassoSelectMode = !lassoSelectMode; circleSelectMode = false; lassoActive = false; lassoPoints.clear(); toolManager.setActiveTool(new com.threedjava.edit.tools.SelectTool()); repaint(); onChange.run(); });
        bind(root, "ctrl F", () -> faceMenu());
    }

    private static void bind(JComponent root, String keyStroke, Runnable action) {
        String name = "kb_" + keyStroke + "_" + Integer.toHexString(System.identityHashCode(action));
        root.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(keyStroke), name);
        root.getActionMap().put(name, new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { action.run(); }
        });
    }

    private static boolean pointInPolygon(int x, int y, java.util.List<java.awt.Point> poly) {
        boolean inside = false;
        int n = poly.size();
        for (int i = 0, j = n - 1; i < n; j = i++) {
            int xi = poly.get(i).x, yi = poly.get(i).y;
            int xj = poly.get(j).x, yj = poly.get(j).y;
            boolean intersect = ((yi > y) != (yj > y)) && (x < (double)(xj - xi) * (y - yi) / ((double)(yj - yi) == 0 ? 1e-9 : (double)(yj - yi)) + xi);
            if (intersect) inside = !inside;
        }
        return inside;
    }

    private void applyLassoSelect(boolean additive, boolean subtract) {
        if (lassoPoints.size() < 3) return;
        viewport.resize(Math.max(1, getWidth()), Math.max(1, getHeight()));
        com.threedjava.math.Mat4 vp = viewport.viewProjection();
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            SceneObject obj = scene.active();
            if (obj == null) return;
            Mat4 model = obj.modelMatrix();
            if (!additive && !subtract) {
                for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) v.selected = false;
                for (com.threedjava.mesh.Edge ed : obj.mesh.edges()) ed.selected = false;
                for (com.threedjava.mesh.Face f : obj.mesh.faces()) f.selected = false;
            }
            com.threedjava.scene.ElementMode em = scene.elementMode();
            if (em == com.threedjava.scene.ElementMode.VERTEX) {
                for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) {
                    com.threedjava.render.ScreenPoint sp = viewport.projectToScreen(v.position, vp, model);
                    if (!sp.behindCamera && pointInPolygon((int)sp.x, (int)sp.y, lassoPoints)) v.selected = !subtract;
                }
            } else if (em == com.threedjava.scene.ElementMode.EDGE) {
                for (com.threedjava.mesh.Edge ed : obj.mesh.edges()) {
                    com.threedjava.render.ScreenPoint a = viewport.projectToScreen(obj.mesh.vertex(ed.a).position, vp, model);
                    com.threedjava.render.ScreenPoint b = viewport.projectToScreen(obj.mesh.vertex(ed.b).position, vp, model);
                    if (a.behindCamera || b.behindCamera) continue;
                    int mx = (int)((a.x+b.x)*0.5), my = (int)((a.y+b.y)*0.5);
                    if (pointInPolygon(mx, my, lassoPoints)) ed.selected = !subtract;
                }
            } else {
                for (com.threedjava.mesh.Face f : obj.mesh.faces()) {
                    com.threedjava.math.Vec3 c = com.threedjava.math.Vec3.ZERO;
                    for (int vi : f.verts) c = c.add(obj.mesh.vertex(vi).position);
                    c = c.mul(1.0 / f.verts.length);
                    com.threedjava.render.ScreenPoint sp = viewport.projectToScreen(c, vp, model);
                    if (!sp.behindCamera && pointInPolygon((int)sp.x, (int)sp.y, lassoPoints)) f.selected = !subtract;
                }
            }
        } else {
            if (!additive && !subtract) scene.clearSelection();
            for (SceneObject obj : scene.objects()) {
                com.threedjava.math.Vec3 center = obj.mesh.bounds().center();
                com.threedjava.render.ScreenPoint sp = viewport.projectToScreen(center, vp, obj.modelMatrix());
                if (!sp.behindCamera && pointInPolygon((int)sp.x, (int)sp.y, lassoPoints)) {
                    obj.selected = !subtract;
                    if (!subtract) scene.setActive(obj);
                }
            }
        }
    }

    private void applyCircleSelect(int cx, int cy, boolean additive, boolean subtract) {
        viewport.resize(Math.max(1, getWidth()), Math.max(1, getHeight()));
        com.threedjava.math.Mat4 vp = viewport.viewProjection();
        double r2 = (double) circleRadius * circleRadius;
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            SceneObject obj = scene.active();
            if (obj == null) return;
            Mat4 model = obj.modelMatrix();
            com.threedjava.scene.ElementMode em = scene.elementMode();
            if (em == com.threedjava.scene.ElementMode.VERTEX) {
                for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) {
                    com.threedjava.render.ScreenPoint sp = viewport.projectToScreen(v.position, vp, model);
                    if (sp.behindCamera) continue;
                    double dx = sp.x - cx, dy = sp.y - cy;
                    if (dx*dx + dy*dy <= r2) v.selected = !subtract;
                    else if (!additive && !subtract) { /* leave as is? no, circle paint shouldn't clear others */ }
                }
            } else if (em == com.threedjava.scene.ElementMode.EDGE) {
                for (com.threedjava.mesh.Edge ed : obj.mesh.edges()) {
                    com.threedjava.render.ScreenPoint a = viewport.projectToScreen(obj.mesh.vertex(ed.a).position, vp, model);
                    com.threedjava.render.ScreenPoint b = viewport.projectToScreen(obj.mesh.vertex(ed.b).position, vp, model);
                    if (a.behindCamera || b.behindCamera) continue;
                    double mx = (a.x+b.x)*0.5, my = (a.y+b.y)*0.5;
                    double dx = mx - cx, dy = my - cy;
                    if (dx*dx + dy*dy <= r2) ed.selected = !subtract;
                }
            } else {
                for (com.threedjava.mesh.Face f : obj.mesh.faces()) {
                    com.threedjava.math.Vec3 c = com.threedjava.math.Vec3.ZERO;
                    for (int vi : f.verts) c = c.add(obj.mesh.vertex(vi).position);
                    c = c.mul(1.0 / f.verts.length);
                    com.threedjava.render.ScreenPoint sp = viewport.projectToScreen(c, vp, model);
                    if (sp.behindCamera) continue;
                    double dx = sp.x - cx, dy = sp.y - cy;
                    if (dx*dx + dy*dy <= r2) f.selected = !subtract;
                }
            }
        } else {
            for (SceneObject obj : scene.objects()) {
                com.threedjava.math.Vec3 center = obj.mesh.bounds().center();
                com.threedjava.render.ScreenPoint sp = viewport.projectToScreen(center, vp, obj.modelMatrix());
                if (sp.behindCamera) continue;
                double dx = sp.x - cx, dy = sp.y - cy;
                if (dx*dx + dy*dy <= r2) { obj.selected = !subtract; if (!subtract) scene.setActive(obj); }
            }
        }
    }

    private void boxSelect(int x1, int y1, int x2, int y2, boolean additive, boolean subtract) {
        int minX = Math.min(x1,x2), maxX = Math.max(x1,x2);
        int minY = Math.min(y1,y2), maxY = Math.max(y1,y2);
        viewport.resize(Math.max(1, getWidth()), Math.max(1, getHeight()));
        com.threedjava.math.Mat4 vp = viewport.viewProjection();
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            SceneObject obj = scene.active();
            if (obj == null) return;
            if (!additive && !subtract) {
                for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) v.selected = false;
                for (com.threedjava.mesh.Edge ed : obj.mesh.edges()) ed.selected = false;
                for (com.threedjava.mesh.Face f : obj.mesh.faces()) f.selected = false;
            }
            com.threedjava.scene.ElementMode em = scene.elementMode();
            Mat4 model = obj.modelMatrix();
            if (em == com.threedjava.scene.ElementMode.VERTEX) {
                for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) {
                    com.threedjava.render.ScreenPoint sp = viewport.projectToScreen(v.position, vp, model);
                    if (!sp.behindCamera && sp.x >= minX && sp.x <= maxX && sp.y >= minY && sp.y <= maxY) v.selected = !subtract;
                }
            } else if (em == com.threedjava.scene.ElementMode.EDGE) {
                for (com.threedjava.mesh.Edge ed : obj.mesh.edges()) {
                    com.threedjava.render.ScreenPoint a = viewport.projectToScreen(obj.mesh.vertex(ed.a).position, vp, model);
                    com.threedjava.render.ScreenPoint b = viewport.projectToScreen(obj.mesh.vertex(ed.b).position, vp, model);
                    if (a.behindCamera || b.behindCamera) continue;
                    double mx = (a.x+b.x)*0.5, my = (a.y+b.y)*0.5;
                    if (mx >= minX && mx <= maxX && my >= minY && my <= maxY) ed.selected = !subtract;
                }
            } else {
                for (com.threedjava.mesh.Face f : obj.mesh.faces()) {
                    com.threedjava.math.Vec3 c = com.threedjava.math.Vec3.ZERO;
                    for (int vi : f.verts) c = c.add(obj.mesh.vertex(vi).position);
                    c = c.mul(1.0 / f.verts.length);
                    com.threedjava.render.ScreenPoint sp = viewport.projectToScreen(c, vp, model);
                    if (!sp.behindCamera && sp.x >= minX && sp.x <= maxX && sp.y >= minY && sp.y <= maxY) f.selected = !subtract;
                }
            }
        } else {
            if (!additive && !subtract) scene.clearSelection();
            for (SceneObject obj : scene.objects()) {
                com.threedjava.math.Vec3 center = obj.mesh.bounds().center();
                com.threedjava.render.ScreenPoint sp = viewport.projectToScreen(center, vp, obj.modelMatrix());
                if (!sp.behindCamera && sp.x >= minX && sp.x <= maxX && sp.y >= minY && sp.y <= maxY) {
                    obj.selected = !subtract;
                    if (!subtract) scene.setActive(obj);
                }
            }
        }
    }

    private void pickElement(int x, int y) { pickElement(x, y, false, false); }

    private void pickElement(int x, int y, boolean additive) { pickElement(x, y, additive, false); }

    private void pickElement(int x, int y, boolean additive, boolean alt) {
        SceneObject obj = scene.active();
        if (obj == null) {
            SceneObject hit = Picker.pickObject(scene, viewport, x, y);
            if (hit == null) return;
            scene.clearSelection(); hit.selected = true; scene.setActive(hit); obj = hit;
        }
        Mesh mesh = obj.mesh; mesh.rebuild();
        // clear element selection unless additive (Shift)
        if (!additive) {
            for (SceneObject o : scene.objects()) {
                for (com.threedjava.mesh.Vertex v : o.mesh.vertices()) v.selected = false;
                for (com.threedjava.mesh.Edge ed : o.mesh.edges()) ed.selected = false;
                for (com.threedjava.mesh.Face f : o.mesh.faces()) f.selected = false;
            }
        }
        com.threedjava.scene.ElementMode em = scene.elementMode();
        boolean hitElement = false;
        if (em == com.threedjava.scene.ElementMode.VERTEX) {
            int vi = com.threedjava.render.ElementPicker.pickVertex(obj, viewport, x, y, 10.0);
            if (vi >= 0 && vi < mesh.vertexCount()) { mesh.vertex(vi).selected = additive ? !mesh.vertex(vi).selected : true; hitElement = true; }
        } else if (em == com.threedjava.scene.ElementMode.EDGE) {
            int ei = com.threedjava.render.ElementPicker.pickEdge(obj, viewport, x, y, 10.0);
            if (ei >= 0) {
                for (com.threedjava.mesh.Edge ed : mesh.edges()) {
                    if (ed.id == ei) {
                        if (alt) {
                            if (!additive) for (com.threedjava.mesh.Edge e2 : mesh.edges()) e2.selected = false;
                            ed.selected = true;
                            com.threedjava.mesh.MeshOps.selectEdgeLoop(mesh);
                        } else {
                            ed.selected = additive ? !ed.selected : true;
                        }
                        hitElement = true; break;
                    }
                }
            }
        } else { // FACE / hole
            int fi = com.threedjava.render.ElementPicker.pickFace(obj, viewport, x, y);
            if (fi >= 0) {
                for (com.threedjava.mesh.Face f : mesh.faces()) {
                    if (f.id == fi) {
                        if (alt) {
                            if (!additive) for (com.threedjava.mesh.Face f2 : mesh.faces()) f2.selected = false;
                            f.selected = true;
                            com.threedjava.mesh.MeshOps.selectFaceLoop(mesh, f.id);
                        } else {
                            f.selected = additive ? !f.selected : true;
                        }
                        hitElement = true; break;
                    }
                }
            }
        }
        // if no element hit, allow picking another object
        if (!hitElement) {
            SceneObject hit = Picker.pickObject(scene, viewport, x, y);
            if (hit != null && hit != obj) {
                scene.clearSelection(); hit.selected = true; scene.setActive(hit);
            }
        }
    }

    private TransformSession.Mode gizmoMode() {
        return switch (gizmo.mode()) {
            case MOVE -> TransformSession.Mode.GRAB;
            case ROTATE -> TransformSession.Mode.ROTATE;
            case SCALE -> TransformSession.Mode.SCALE;
        };
    }

    private static Axis axisForHandle(com.threedjava.render.Gizmo.Handle h) {
        return switch (h) {
            case X -> Axis.X; case Y -> Axis.Y; case Z -> Axis.Z; default -> null;
        };
    }

    private TransformSession.Mode transformMode() {
        Tool t = toolManager.activeTool();
        if (t instanceof MoveTool) return TransformSession.Mode.GRAB;
        if (t instanceof RotateTool) return TransformSession.Mode.ROTATE;
        if (t instanceof ScaleTool) return TransformSession.Mode.SCALE;
        return null;
    }

    private void applyTransformDrag(int dx, int dy, MouseEvent e) {
        Camera cam = scene.camera();
        Vec3 fwd = cam.target.sub(cam.eye()).normalized();
        Vec3 right = fwd.cross(cam.up).normalized();
        Vec3 upv = right.cross(fwd).normalized();
        double worldPerPixel = Math.max(0.0001, cam.distance) * 0.002;
        boolean shift = (e.getModifiersEx() & InputEvent.SHIFT_DOWN_MASK) != 0;
        boolean ctrl = (e.getModifiersEx() & InputEvent.CTRL_DOWN_MASK) != 0;
        boolean effectiveSnap = snapBase != ctrl; // S38.1: Ctrl toggles snap during transform
        double precision = shift ? 0.1 : 1.0;       // S38.1: Shift = precision
        transforming.setSnap(effectiveSnap);
        lastDragDx = dx; lastDragDy = dy; lastDragWpp = worldPerPixel; lastDragRight = right; lastDragUp = upv;
        transforming.drag(dx * precision, dy * precision, worldPerPixel, right, upv);
    }

    /** Activate a transform tool by mode. Starts immediate transform if an object is selected. */
    public void activateTransformTool(TransformSession.Mode mode) {
        Tool t = switch (mode) {
            case GRAB -> new MoveTool();
            case ROTATE -> new RotateTool();
            case SCALE -> new ScaleTool();
        };
        toolManager.setActiveTool(t);
        SceneObject sel = scene.active();
        if (sel == null || !sel.selected) return;
        if (transforming != null) {
            // confirm current transform, then start new mode
            Command cmd = transforming.buildCommand();
            SceneObject tobj = transforming.object();
            boolean wasObjectTransform = transforming.isObjectTransform();
            if (cmd != null) {
                if (wasObjectTransform && scene.autoKey() && autoKeyAnimation != null) {
                    com.threedjava.edit.InsertKeyframeCommand kcmd = com.threedjava.edit.InsertKeyframeCommand.capture(
                            autoKeyAnimation, tobj.name, autoKeyFrame.getAsInt(), tobj.transform);
                    commandStack.execute(new com.threedjava.edit.CompositeCommand(cmd.name(), java.util.List.of(cmd, kcmd)));
                    if (onAutoKey != null) onAutoKey.accept(tobj);
                } else {
                    commandStack.execute(cmd);
                    if (wasObjectTransform) recordAutoKey(commandStack, tobj);
                }
            }
        }
        gizmo.setActiveHandle(com.threedjava.render.Gizmo.Handle.NONE);
        transforming = new TransformSession(sel, mode, null, snapBase, scene.orientation()); transforming.setPivot(scene.pivot(), scene.cursor().position); transforming.setSnapGrid(snapGrid); transforming.setProportional(scene.proportionalEdit(), scene.proportionalRadius());
        transformStartX = lastX;
        transformStartY = lastY;
        setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
        repaint(); onChange.run();
    }

    public void activateSelectTool() { toolManager.setActiveTool(new SelectTool()); }

    /** Constrain active transform to an axis (X/Y/Z), or null. */
    private void setAxisKey(Axis axis) {
        setAxisKey(axis, false);
    }

    private void setAxisKey(Axis axis, boolean plane) {
        if (knifeMode || knifeDragging) { knifeAxis = (knifeAxis == axis) ? null : axis; repaint(); return; }
        if (transforming != null) {
            if (plane && (transforming.mode() == com.threedjava.edit.TransformSession.Mode.GRAB || transforming.mode() == com.threedjava.edit.TransformSession.Mode.SCALE)) {
                // Shift+X/Y/Z = plane constraint (exclude axis), Blender-like (grab)
                if (transforming.axis() == axis && transforming.planeConstraint()) transforming.clearAxis();
                else transforming.setPlaneConstraint(axis);
            } else {
                // Blender-like: pressing the same axis toggles constraint off
                if (transforming.axis() == axis && !transforming.planeConstraint()) transforming.clearAxis();
                else transforming.setAxis(axis);
            }
            previewNumericIfPossible();
            repaint(); onChange.run();
            return;
        }
        // No active transform/knife: Z toggles wireframe overlay (quick viewport aid)
        if (axis == Axis.Z) {
            renderer.style.solidWireOverlay = (renderer.style.solidWireOverlay == com.threedjava.render.RenderStyle.SolidWireOverlay.OFF)
                    ? com.threedjava.render.RenderStyle.SolidWireOverlay.SELECTED_ONLY
                    : com.threedjava.render.RenderStyle.SolidWireOverlay.OFF;
            repaint(); onChange.run();
        }
    }
    public void setTransformAxis(Axis axis) { if (transforming != null) transforming.setAxis(axis); }
    public void cancelTransform() {
        if (sliding) { cancelSlide(); return; }
        if (transforming != null) { transforming.cancel(); transforming = null; numericInput.setLength(0); gizmo.setActiveHandle(com.threedjava.render.Gizmo.Handle.NONE); setCursor(Cursor.getDefaultCursor()); repaint(); onChange.run(); }
        if (knifeMode || knifeDragging) { knifeMode = false; knifeDragging = false; knifeAxis = null; repaint(); onChange.run(); }
        if (boxSelecting || pendingSelectClick) { boxSelecting = false; pendingSelectClick = false; repaint(); onChange.run(); }
        if (circleSelectMode) { circleSelectMode = false; repaint(); onChange.run(); }
        if (lassoSelectMode || lassoActive) { lassoSelectMode = false; lassoActive = false; lassoPoints.clear(); repaint(); onChange.run(); }
    }

    private void applyKnifeCut(int x0, int y0, int x1, int y1) {
        SceneObject obj = scene.active();
        if (obj == null) return;
        if (Math.abs(x1-x0) < 3 && Math.abs(y1-y0) < 3) return;
        Camera cam = scene.camera();
        Vec3 eye = cam.eye();
        Vec3 forward = cam.target.sub(eye).normalized();
        Vec3 up = cam.up.normalized();
        Vec3 right = forward.cross(up).normalized();
        Vec3 realUp = right.cross(forward).normalized();
        double aspect = Math.max(1, getWidth()) / (double) Math.max(1, getHeight());
        double tan = Math.tan(cam.fovY * 0.5);
        java.util.function.IntFunction<Vec3> worldOnPlane = (idx) -> {
            int px = (idx == 0) ? x0 : x1;
            int py = (idx == 0) ? y0 : y1;
            double nx = (2.0 * px / Math.max(1,getWidth()) - 1.0) * aspect * tan;
            double ny = (1.0 - 2.0 * py / Math.max(1,getHeight())) * tan;
            return forward.add(right.mul(nx)).add(realUp.mul(ny)).normalized();
        };
        Vec3 d0 = worldOnPlane.apply(0);
        Vec3 d1 = worldOnPlane.apply(1);
        Vec3 p0 = cam.target.add(d0);
        Vec3 p1 = cam.target.add(d1);
        Vec3 cutDir = p1.sub(p0);
        Vec3 normal = cutDir.cross(forward).normalized();
        if (normal.length() < 1e-9) return;
        Vec3 nFinal = normal;
        Vec3 pFinal = cam.target;
        if (knifeAxis != null) {
            nFinal = switch (knifeAxis) { case X -> new Vec3(1,0,0); case Y -> new Vec3(0,1,0); case Z -> new Vec3(0,0,1); };
            pFinal = cam.target;
        }
        final Vec3 n = nFinal;
        final Vec3 p = pFinal;
        final boolean selectedOnly = scene.editMode() == com.threedjava.scene.EditMode.EDIT;
        execute(new com.threedjava.edit.MeshEditCommand(obj, "Knife Cut", m -> { com.threedjava.mesh.MeshOps.knifePlane(m, p, n, selectedOnly); com.threedjava.mesh.MeshOps.weldByDistance(m, 1e-8); }));
    }

    public void deleteSelected() {
        SceneObject obj = scene.active();
        if (obj == null) return;
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            String[] opts = {"Vertices", "Faces", "Edges (dissolve)", "Cancel"};
            String def = opts[0];
            if (scene.elementMode() == com.threedjava.scene.ElementMode.FACE) def = opts[1];
            else if (scene.elementMode() == com.threedjava.scene.ElementMode.EDGE) def = opts[2];
            int choice = javax.swing.JOptionPane.showOptionDialog(this, "Delete selected:", "Delete",
                    javax.swing.JOptionPane.DEFAULT_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE, null, opts, def);
            if (choice == 0) execute(new com.threedjava.edit.MeshEditCommand(obj, "Delete Vertices", m -> com.threedjava.mesh.MeshOps.deleteSelectedVertices(m)));
            else if (choice == 1) execute(new com.threedjava.edit.MeshEditCommand(obj, "Delete Faces", m -> com.threedjava.mesh.MeshOps.deleteSelectedFaces(m)));
            else if (choice == 2) execute(new com.threedjava.edit.MeshEditCommand(obj, "Delete Edges", m -> com.threedjava.mesh.MeshOps.deleteSelectedEdges(m)));
            return;
        }
        execute(new com.threedjava.edit.RemoveObjectCommand(scene, obj));
    }

    public void insetSelectedFaces() {
        SceneObject obj = scene.active();
        if (obj == null || scene.editMode() != com.threedjava.scene.EditMode.EDIT) {
            javax.swing.JOptionPane.showMessageDialog(this, "Inset requires Edit mode with selected faces.");
            return;
        }
        String s = javax.swing.JOptionPane.showInputDialog(this, "Inset amount (0..1):", "0.15");
        if (s == null) return;
        final double amt;
        try { amt = Double.parseDouble(s.trim()); } catch (Exception ex) { return; }
        execute(new com.threedjava.edit.MeshEditCommand(obj, "Inset Faces", m -> com.threedjava.mesh.MeshOps.insetSelectedFaces(m, amt)));
    }

    public void toggleSelectAll() {
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            SceneObject obj = scene.active();
            if (obj == null) return;
            boolean any = false;
            for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) if (v.selected) { any = true; break; }
            if (!any) for (com.threedjava.mesh.Edge e : obj.mesh.edges()) if (e.selected) { any = true; break; }
            if (!any) for (com.threedjava.mesh.Face f : obj.mesh.faces()) if (f.selected) { any = true; break; }
            boolean sel = !any;
            for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) v.selected = sel;
            for (com.threedjava.mesh.Edge e : obj.mesh.edges()) e.selected = sel;
            for (com.threedjava.mesh.Face f : obj.mesh.faces()) f.selected = sel;
        } else {
            if (scene.selectedObjects().isEmpty()) scene.selectAll(); else scene.clearSelection();
        }
        repaint(); onChange.run();
    }

    public void mergeSelectedVerticesMenu() {
        SceneObject obj = scene.active();
        if (obj == null || scene.editMode() != com.threedjava.scene.EditMode.EDIT) return;
        String[] opts = {"At Center", "By Distance...", "Cancel"};
        int choice = javax.swing.JOptionPane.showOptionDialog(this, "Merge vertices:", "Merge",
                javax.swing.JOptionPane.DEFAULT_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE, null, opts, opts[0]);
        if (choice == 0) execute(new com.threedjava.edit.MeshEditCommand(obj, "Merge Vertices", m -> com.threedjava.mesh.MeshOps.mergeSelectedVertices(m)));
        else if (choice == 1) {
            String s = javax.swing.JOptionPane.showInputDialog(this, "Merge distance:", "0.001");
            if (s == null) return;
            try { final double d = Double.parseDouble(s.trim()); execute(new com.threedjava.edit.MeshEditCommand(obj, "Merge By Distance", m -> com.threedjava.mesh.MeshOps.mergeVerticesByDistance(m, d))); } catch (Exception ignored) {}
        }
    }

    public void separateMenu() {
        SceneObject obj = scene.active();
        if (obj == null || scene.editMode() != com.threedjava.scene.EditMode.EDIT) return;
        String[] opts = {"Selection", "Cancel"};
        int choice = javax.swing.JOptionPane.showOptionDialog(this, "Separate:", "Separate",
                javax.swing.JOptionPane.DEFAULT_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE, null, opts, opts[0]);
        if (choice == 0) {
            com.threedjava.mesh.Mesh newMesh = com.threedjava.mesh.MeshOps.separateSelectedFaces(obj.mesh);
            if (newMesh != null && newMesh.faceCount() > 0) {
                scene.addMesh(obj.name + "_sep", newMesh);
                repaint(); onChange.run();
            }
        }
    }

    private void invertSelection() {
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            SceneObject obj = scene.active(); if (obj == null) return;
            com.threedjava.scene.ElementMode em = scene.elementMode();
            if (em == com.threedjava.scene.ElementMode.VERTEX) {
                for (com.threedjava.mesh.Vertex v : obj.mesh.vertices()) v.selected = !v.selected;
            } else if (em == com.threedjava.scene.ElementMode.EDGE) {
                for (com.threedjava.mesh.Edge e : obj.mesh.edges()) e.selected = !e.selected;
            } else {
                for (com.threedjava.mesh.Face f : obj.mesh.faces()) f.selected = !f.selected;
            }
        } else {
            for (SceneObject o : scene.objects()) o.selected = !o.selected;
            // keep an active object if any selected
            if (scene.active() == null || !scene.active().selected) {
                for (SceneObject o : scene.objects()) if (o.selected) { scene.setActive(o); break; }
            }
        }
        repaint(); onChange.run();
    }

    public void faceMenu() {
        SceneObject obj = scene.active();
        if (obj == null) return;
        String[] opts = {"Triangulate", "Flip Normals", "Recalc Normals", "Make Face (Alt+F)", "Cancel"};
        int c = javax.swing.JOptionPane.showOptionDialog(this, "Face:", "Face Menu",
                javax.swing.JOptionPane.DEFAULT_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE, null, opts, opts[0]);
        if (c == 0) execute(new com.threedjava.edit.MeshEditCommand(obj, "Triangulate", m -> com.threedjava.mesh.MeshOps.triangulate(m)));
        else if (c == 1) execute(new com.threedjava.edit.MeshEditCommand(obj, "Flip Normals", m -> com.threedjava.mesh.MeshOps.flipNormals(m)));
        else if (c == 2) execute(new com.threedjava.edit.MeshEditCommand(obj, "Recalculate Normals", m -> com.threedjava.mesh.MeshOps.recalculateNormals(m)));
        else if (c == 3) execute(new com.threedjava.edit.MeshEditCommand(obj, "Make Face", m -> com.threedjava.mesh.MeshOps.makeFaceFromSelected(m)));
    }

    private void edgeSlidePrompt() {
        // GG: cancel active grab and start interactive edge/vertex slide (MVP)
        if (transforming != null) { transforming.cancel(); transforming = null; numericInput.setLength(0); setCursor(Cursor.getDefaultCursor()); }
        SceneObject obj = scene.active();
        if (obj == null || scene.editMode() != com.threedjava.scene.EditMode.EDIT) { repaint(); onChange.run(); return; }
        sliding = true;
        slideObject = obj;
        slideBefore = obj.mesh.copy();
        slideStartX = lastX;
        slideFactor = 0.0;
        numericInput.setLength(0);
        setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        repaint(); onChange.run();
    }

    private void cancelSlide() {
        if (!sliding) return;
        if (slideObject != null && slideBefore != null) { slideObject.mesh = slideBefore.copy(); slideObject.mesh.rebuild(); }
        sliding = false; slideObject = null; slideBefore = null; numericInput.setLength(0);
        setCursor(Cursor.getDefaultCursor()); repaint(); onChange.run();
    }

    private void commitSlide() {
        if (!sliding) return;
        SceneObject obj = slideObject;
        com.threedjava.mesh.Mesh before = slideBefore;
        com.threedjava.mesh.Mesh after = obj.mesh.copy();
        sliding = false; slideObject = null; slideBefore = null; numericInput.setLength(0);
        setCursor(Cursor.getDefaultCursor());
        // register undo (mesh already mutated)
        if (obj != null && before != null) {
            commandStack.execute(new com.threedjava.edit.Command() {
                private boolean first = true;
                public String name() { return "Edge/Vertex Slide"; }
                public void execute() { if (first) { first=false; obj.mesh = after.copy(); obj.mesh.rebuild(); return; } obj.mesh = after.copy(); obj.mesh.rebuild(); }
                public void undo() { obj.mesh = before.copy(); obj.mesh.rebuild(); }
            });
        }
        repaint(); onChange.run();
    }

    private void hideSelectedObjects() {
        if (scene.editMode() != com.threedjava.scene.EditMode.OBJECT) return;
        java.util.List<SceneObject> targets = scene.selectedObjects();
        if (targets.isEmpty()) return;
        final java.util.List<SceneObject> objs = new java.util.ArrayList<>(targets);
        final boolean[] before = new boolean[objs.size()];
        for (int i = 0; i < objs.size(); i++) before[i] = objs.get(i).visible;
        execute(new com.threedjava.edit.Command() {
            public String name() { return "Hide"; }
            public void execute() { for (SceneObject o : objs) o.visible = false; }
            public void undo() { for (int i = 0; i < objs.size(); i++) objs.get(i).visible = before[i]; }
        });
    }

    private void unhideAllObjects() {
        if (scene.editMode() != com.threedjava.scene.EditMode.OBJECT) return;
        java.util.List<SceneObject> objs = new java.util.ArrayList<>(scene.objects());
        final boolean[] before = new boolean[objs.size()];
        for (int i = 0; i < objs.size(); i++) before[i] = objs.get(i).visible;
        execute(new com.threedjava.edit.Command() {
            public String name() { return "Unhide All"; }
            public void execute() { for (SceneObject o : objs) o.visible = true; }
            public void undo() { for (int i = 0; i < objs.size(); i++) objs.get(i).visible = before[i]; }
        });
    }

    private void hideUnselectedObjects() {
        if (scene.editMode() != com.threedjava.scene.EditMode.OBJECT) return;
        java.util.List<SceneObject> objs = new java.util.ArrayList<>(scene.objects());
        final boolean[] before = new boolean[objs.size()];
        for (int i = 0; i < objs.size(); i++) before[i] = objs.get(i).visible;
        execute(new com.threedjava.edit.Command() {
            public String name() { return "Hide Unselected"; }
            public void execute() { for (SceneObject o : objs) if (!o.selected) o.visible = false; }
            public void undo() { for (int i = 0; i < objs.size(); i++) objs.get(i).visible = before[i]; }
        });
    }

    private void showAddMenu() {
        javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu("Add");
        java.util.function.Consumer<com.threedjava.mesh.PrimitiveType> add = (type) -> {
            javax.swing.JMenuItem it = new javax.swing.JMenuItem(type.label());
            it.addActionListener(e -> execute(new com.threedjava.edit.AddPrimitiveCommand(scene, type, type.label())));
            menu.add(it);
        };
        add.accept(com.threedjava.mesh.PrimitiveType.CUBE);
        add.accept(com.threedjava.mesh.PrimitiveType.PLANE);
        add.accept(com.threedjava.mesh.PrimitiveType.CYLINDER);
        add.accept(com.threedjava.mesh.PrimitiveType.UV_SPHERE);
        add.accept(com.threedjava.mesh.PrimitiveType.ICO_SPHERE);
        add.accept(com.threedjava.mesh.PrimitiveType.CONE);
        add.accept(com.threedjava.mesh.PrimitiveType.TORUS);
        add.accept(com.threedjava.mesh.PrimitiveType.GRID);
        menu.show(this, Math.max(0, getWidth() / 2 - 40), Math.max(0, getHeight() / 2 - 40));
    }

    private void clearObjectTransform(boolean loc, boolean rot, boolean scl) {
        SceneObject obj = scene.active();
        if (obj == null || scene.editMode() != com.threedjava.scene.EditMode.OBJECT) return;
        final com.threedjava.scene.Transform before = obj.transform.copy();
        final com.threedjava.scene.Transform after = obj.transform.copy();
        if (loc) after.position = com.threedjava.math.Vec3.ZERO;
        if (rot) after.rotation = com.threedjava.math.Vec3.ZERO;
        if (scl) after.scale = new com.threedjava.math.Vec3(1,1,1);
        boolean changed = before.position.distance(after.position) > 1e-12
                || before.rotation.distance(after.rotation) > 1e-12
                || before.scale.distance(after.scale) > 1e-12;
        if (!changed) return;
        execute(new com.threedjava.edit.TransformCommand(obj, before, after,
                (loc?"Clear Location":rot?"Clear Rotation":"Clear Scale") + " " + obj.name));
    }

    private void previewNumericIfPossible() {
        if (transforming == null) return;
        if (numericInput.length() == 0) {
            transforming.resetPreview();
            return;
        }
        try {
            double v = Double.parseDouble(numericInput.toString());
            transforming.previewNumeric(v);
        } catch (NumberFormatException ignored) {
            // partial input like "-" or "." - reset to original state
            transforming.resetPreview();
        }
    }

    private void applyNumericTransform() {
        if (transforming == null) return;
        if (numericInput.length() == 0) return;
        try {
            // Live preview already applied (object + element mode); commit the session.
            previewNumericIfPossible();
            Command cmd = transforming.buildCommand();
            SceneObject tobj = transforming.object();
            boolean wasObjectTransform = transforming.isObjectTransform();
            transforming = null;
            numericInput.setLength(0);
            setCursor(Cursor.getDefaultCursor());
            if (cmd != null) {
                if (wasObjectTransform && scene.autoKey() && autoKeyAnimation != null) {
                    com.threedjava.edit.InsertKeyframeCommand kcmd = com.threedjava.edit.InsertKeyframeCommand.capture(
                            autoKeyAnimation, tobj.name, autoKeyFrame.getAsInt(), tobj.transform);
                    commandStack.execute(new com.threedjava.edit.CompositeCommand(cmd.name(), java.util.List.of(cmd, kcmd)));
                    if (onAutoKey != null) onAutoKey.accept(tobj);
                } else {
                    commandStack.execute(cmd);
                    if (wasObjectTransform) recordAutoKey(commandStack, tobj);
                }
            }
            repaint(); onChange.run();
        } catch (Exception ignored) { numericInput.setLength(0); }
    }

    public void specialsMenu() {
        SceneObject obj = scene.active();
        if (obj == null) return;
        String[] opts = {"Subdivide", "Smooth Shading", "Flat Shading", "Recalc Normals", "Flip Normals", "Triangulate", "UV Project (Planar XY)", "UV Project (Box)", "Delete Loose Vertices", "Select Sharp Edges", "Edge/Vertex Slide...", "Weld by Distance...", "Smooth Vertices...", "Shrink/Fatten...", "Decimate...", "Clean Degenerate", "Select Non-Manifold", "Select Random...", "Poke Faces", "Cancel"};
        int c = javax.swing.JOptionPane.showOptionDialog(this, "Mesh Action:", "Specials (W)",
                javax.swing.JOptionPane.DEFAULT_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE, null, opts, opts[0]);
        if (c == 0) execute(new com.threedjava.edit.MeshEditCommand(obj, "Subdivide", m -> com.threedjava.mesh.MeshOps.subdivideLinear(m)));
        else if (c == 1) { final boolean before = obj.smoothShading; execute(new com.threedjava.edit.Command(){ public String name(){return "Smooth Shading";} public void execute(){ obj.smoothShading=true; } public void undo(){ obj.smoothShading=before; } }); }
        else if (c == 2) { final boolean before = obj.smoothShading; execute(new com.threedjava.edit.Command(){ public String name(){return "Flat Shading";} public void execute(){ obj.smoothShading=false; } public void undo(){ obj.smoothShading=before; } }); }
        else if (c == 3) execute(new com.threedjava.edit.MeshEditCommand(obj, "Recalculate Normals", m -> com.threedjava.mesh.MeshOps.recalculateNormals(m)));
        else if (c == 4) execute(new com.threedjava.edit.MeshEditCommand(obj, "Flip Normals", m -> com.threedjava.mesh.MeshOps.flipNormals(m)));
        else if (c == 5) execute(new com.threedjava.edit.MeshEditCommand(obj, "Triangulate", m -> com.threedjava.mesh.MeshOps.triangulate(m)));
        else if (c == 6) execute(new com.threedjava.edit.MeshEditCommand(obj, "UV Planar XY", m -> com.threedjava.mesh.MeshOps.uvProjectPlanarXY(m, 1.0)));
        else if (c == 7) execute(new com.threedjava.edit.MeshEditCommand(obj, "UV Box", m -> com.threedjava.mesh.MeshOps.uvProjectBox(m, 1.0)));
        else if (c == 8) execute(new com.threedjava.edit.MeshEditCommand(obj, "Delete Loose", m -> com.threedjava.mesh.MeshOps.deleteLooseVertices(m)));
        else if (c == 9) { com.threedjava.mesh.MeshOps.selectSharpEdges(obj.mesh, 30.0); repaint(); onChange.run(); }
        else if (c == 10) { edgeSlidePrompt(); }
        else if (c == 11) { String sv = javax.swing.JOptionPane.showInputDialog(this, "Weld distance epsilon:", "0.0001"); if (sv!=null) { try { final double eps = Double.parseDouble(sv.trim()); execute(new com.threedjava.edit.MeshEditCommand(obj, "Weld", m -> com.threedjava.mesh.MeshOps.weldByDistance(m, eps))); } catch(Exception ignored){} } }
        else if (c == 12) { String sv = javax.swing.JOptionPane.showInputDialog(this, "Smooth iterations,factor:", "1,0.5"); if (sv!=null) { try { String[] p=sv.split(","); final int it=Integer.parseInt(p[0].trim()); final double f=p.length>1?Double.parseDouble(p[1].trim()):0.5; execute(new com.threedjava.edit.MeshEditCommand(obj, "Smooth Vertices", m -> com.threedjava.mesh.MeshOps.smoothVertices(m, it, f))); } catch(Exception ignored){} } }
        else if (c == 13) { String sv = javax.swing.JOptionPane.showInputDialog(this, "Shrink/Fatten amount:", "0.1"); if (sv!=null) { try { final double a = Double.parseDouble(sv.trim()); execute(new com.threedjava.edit.MeshEditCommand(obj, "Shrink/Fatten", m -> com.threedjava.mesh.MeshOps.shrinkFatten(m, a))); } catch(Exception ignored){} } }
        else if (c == 14) { String sv = javax.swing.JOptionPane.showInputDialog(this, "Decimate ratio (0.1..1):", "0.5"); if (sv!=null) { try { final double r = Double.parseDouble(sv.trim()); execute(new com.threedjava.edit.MeshEditCommand(obj, "Decimate", m -> com.threedjava.mesh.MeshOps.decimate(m, r))); } catch(Exception ignored){} } }
        else if (c == 15) execute(new com.threedjava.edit.MeshEditCommand(obj, "Clean Degenerate", m -> com.threedjava.mesh.MeshOps.cleanDegenerate(m)));
        else if (c == 16) { com.threedjava.mesh.MeshOps.selectNonManifold(obj.mesh); repaint(); onChange.run(); }
        else if (c == 17) { String sv = javax.swing.JOptionPane.showInputDialog(this, "Random ratio (0..1):", "0.5"); if (sv!=null) { try { final double r=Double.parseDouble(sv.trim()); com.threedjava.mesh.MeshOps.selectRandom(obj.mesh, r, System.currentTimeMillis()); repaint(); onChange.run(); } catch(Exception ignored){} } }
        else if (c == 18) execute(new com.threedjava.edit.MeshEditCommand(obj, "Poke Faces", m -> com.threedjava.mesh.MeshOps.pokeSelectedFaces(m)));
    }

    public void extrudeSelected() {
        SceneObject obj = scene.active();
        if (obj == null || scene.editMode() != com.threedjava.scene.EditMode.EDIT) {
            javax.swing.JOptionPane.showMessageDialog(this, "Extrude requires Edit mode with selected faces.");
            return;
        }
        String s = javax.swing.JOptionPane.showInputDialog(this, "Extrude distance:", "0.25");
        if (s == null) return;
        try {
            final double d = Double.parseDouble(s.trim());
            execute(new com.threedjava.edit.MeshEditCommand(obj, "Extrude", m -> com.threedjava.mesh.MeshOps.extrudeSelectedFaces(m, d)));
        } catch (Exception ignored) {}
    }

    public void bevelSelected() {
        SceneObject obj = scene.active();
        if (obj == null) return;
        boolean edgeMode = scene.elementMode() == com.threedjava.scene.ElementMode.EDGE;
        boolean hasSelectedEdges = false;
        if (obj.mesh != null) for (com.threedjava.mesh.Edge e : obj.mesh.edges()) if (e.selected) { hasSelectedEdges = true; break; }
        String prompt = (edgeMode || hasSelectedEdges) ? "Bevel (edge mode) amount,height:" : "Bevel amount,height:";
        String s = javax.swing.JOptionPane.showInputDialog(this, prompt, "0.1,0.05");
        if (s == null) return;
        try {
            String[] p = s.split(",");
            final double amount = Double.parseDouble(p[0].trim());
            final double height = p.length > 1 ? Double.parseDouble(p[1].trim()) : 0.0;
            final boolean useEdge = edgeMode || hasSelectedEdges;
            execute(new com.threedjava.edit.MeshEditCommand(obj, "Bevel", m -> {
                if (useEdge) com.threedjava.mesh.MeshOps.bevelSelectedEdges(m, amount, height);
                else com.threedjava.mesh.MeshOps.bevelSelectedFaces(m, amount, height);
            }));
        } catch (Exception ignored) {}
    }

    public void loopCutSelectedEdge() {
        SceneObject obj = scene.active();
        if (obj == null) return;
        int edgeId = -1;
        for (com.threedjava.mesh.Edge e : obj.mesh.edges()) if (e.selected) { edgeId = e.id; break; }
        if (edgeId < 0 && !obj.mesh.edges().isEmpty()) edgeId = obj.mesh.edges().get(0).id;
        String s = javax.swing.JOptionPane.showInputDialog(this, "Loop cut edge id / slide t (0..1):", edgeId + ",0.5");
        if (s == null) return;
        try {
            String[] parts = s.split(",");
            final int eid = Integer.parseInt(parts[0].trim());
            final double t = parts.length > 1 ? Double.parseDouble(parts[1].trim()) : 0.5;
            execute(new com.threedjava.edit.MeshEditCommand(obj, "Loop Cut", m -> com.threedjava.mesh.MeshOps.loopCut(m, eid, t)));
        } catch (Exception ignored) { }
    }

    private boolean isRightDrag(MouseEvent e) {
        return e.getButton() == MouseEvent.BUTTON3
                || (e.getModifiersEx() & InputEvent.BUTTON3_DOWN_MASK) != 0;
    }

    private boolean isPanGesture(MouseEvent e) {
        return e.getButton() == MouseEvent.BUTTON2
                || (e.getModifiersEx() & InputEvent.SHIFT_DOWN_MASK) != 0
                || (e.getModifiersEx() & InputEvent.BUTTON2_DOWN_MASK) != 0;
    }

    private void pickAt(int x, int y) { pickAt(x, y, false, false); }

    private void pickAt(int x, int y, boolean additive) { pickAt(x, y, additive, false); }

    private void pickAt(int x, int y, boolean additive, boolean alt) {
        viewport.resize(Math.max(1, getWidth()), Math.max(1, getHeight()));
        // element selection in EDIT mode
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            pickElement(x, y, additive, alt);
            repaint(); onChange.run();
            return;
        }
        SceneObject hit = Picker.pickObject(scene, viewport, x, y);
        if (!additive) scene.clearSelection();
        if (hit != null) { hit.selected = !additive || !hit.selected ? true : true; scene.setActive(hit); }
        repaint(); onChange.run();
    }

    /** Execute a command, then repaint + notify. */
    public void execute(Command command) {
        commandStack.execute(command);
        maybeAutoKey(command);
        repaint(); onChange.run();
    }

    /** MVP auto-key: record active object's transform when an object transform is committed. */
    private void maybeAutoKey(Command command) {
        // legacy fallback (non-transform-session paths)
        if (!scene.autoKey() || command == null) return;
        if (!(command instanceof com.threedjava.edit.TransformCommand)) return;
        SceneObject a = scene.active();
        if (a == null) return;
        recordAutoKey(commandStack, a);
    }

    private void recordAutoKey(CommandStack stack, SceneObject obj) {
        if (!scene.autoKey() || obj == null) return;
        if (autoKeyAnimation != null) {
            com.threedjava.edit.InsertKeyframeCommand kcmd = com.threedjava.edit.InsertKeyframeCommand.capture(
                    autoKeyAnimation, obj.name, autoKeyFrame.getAsInt(), obj.transform);
            stack.execute(kcmd);
            if (onAutoKey != null) onAutoKey.accept(obj); // refresh UI
        } else {
            if (onAutoKey != null) onAutoKey.accept(obj);
        }
    }

    private void commitTransformWithAutoKey() {
        if (transforming == null) return;
        Command cmd = transforming.buildCommand();
        SceneObject tobj = transforming.object();
        boolean wasObjectTransform = transforming.isObjectTransform();
        transforming = null;
        numericInput.setLength(0);
        gizmo.setActiveHandle(com.threedjava.render.Gizmo.Handle.NONE);
        setCursor(Cursor.getDefaultCursor());
        if (cmd != null) {
            if (wasObjectTransform && scene.autoKey() && autoKeyAnimation != null) {
                com.threedjava.edit.InsertKeyframeCommand kcmd = com.threedjava.edit.InsertKeyframeCommand.capture(
                        autoKeyAnimation, tobj.name, autoKeyFrame.getAsInt(), tobj.transform);
                commandStack.execute(new com.threedjava.edit.CompositeCommand(cmd.name(), java.util.List.of(cmd, kcmd)));
                if (onAutoKey != null) onAutoKey.accept(tobj);
            } else {
                commandStack.execute(cmd);
                if (wasObjectTransform) recordAutoKey(commandStack, tobj);
            }
        }
        repaint(); onChange.run();
    }

    private java.util.function.Consumer<SceneObject> onAutoKey = o -> { };
    public void setOnAutoKey(java.util.function.Consumer<SceneObject> r) { this.onAutoKey = r == null ? o -> { } : r; }

    private com.threedjava.animation.Animation autoKeyAnimation;
    private java.util.function.IntSupplier autoKeyFrame = () -> 0;
    public void setAutoKeyContext(com.threedjava.animation.Animation anim, java.util.function.IntSupplier frame) {
        this.autoKeyAnimation = anim;
        this.autoKeyFrame = frame == null ? () -> 0 : frame;
    }

    public boolean undo() { boolean r = commandStack.undo(); repaint(); onChange.run(); return r; }
    public boolean redo() { boolean r = commandStack.redo(); repaint(); onChange.run(); return r; }

    public Scene scene() { return scene; }
    public CommandStack commandStack() { return commandStack; }
    public WireframeRenderer renderer() { return renderer; }
    public void setOnChange(Runnable r) { this.onChange = r == null ? () -> { } : r; }
    public void setProportionalRadiusLive(double radius) { if (transforming != null) transforming.setProportional(scene.proportionalEdit(), radius); }

    public String statusHint() {
        String tool = toolManager.activeTool() == null ? "None" : toolManager.activeTool().name();
        StringBuilder sb = new StringBuilder();
        sb.append("Tool: ").append(tool);
        if (transforming != null) {
            sb.append(" | ").append(transforming.mode());
            if (transforming.axis() != null) {
                sb.append(" [").append(transforming.planeConstraint() ? "Plane " : "").append(transforming.axis()).append("]");
            }
            if (transforming.snap()) sb.append(" SNAP");
            if (numericInput.length() > 0) sb.append(" | Value: ").append(numericInput);
            sb.append(" | LMB/Enter confirm, RMB/Esc cancel, Shift precision, Ctrl snap");
        }
        if (knifeMode) sb.append(" | KNIFE").append(knifeAxis == null ? "" : " axis=" + knifeAxis).append(" (LMB drag, Enter confirm)");
        if (boxSelecting) sb.append(" | BOX SELECT (Shift add, Ctrl subtract, Esc cancel)");
        if (circleSelectMode) sb.append(" | CIRCLE SELECT r=").append(circleRadius).append(" (LMB paint, Wheel size, Esc exit)");
        if (lassoSelectMode) sb.append(" | LASSO SELECT (drag, Shift add, Ctrl subtract, Esc exit)");
        if (sliding) sb.append(" | EDGE SLIDE factor=").append(String.format(java.util.Locale.ROOT, "%.3f", slideFactor));
        if (!sliding && numericInput.length() > 0 && transforming == null) sb.append(" | num=").append(numericInput);
        return sb.toString();
    }

    public void frameAll() { scene.frameAll(); repaint(); onChange.run(); }
    public void frameSelected() {
        com.threedjava.math.Bounds b = new com.threedjava.math.Bounds();
        SceneObject active = scene.active();
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT && active != null) {
            com.threedjava.math.Mat4 m = active.modelMatrix();
            boolean any = false;
            for (com.threedjava.mesh.Vertex v : active.mesh.vertices()) {
                if (v.selected) { b.include(m.transformPoint(v.position)); any = true; }
            }
            if (!any) {
                for (com.threedjava.mesh.Edge e : active.mesh.edges()) {
                    if (!e.selected) continue;
                    com.threedjava.mesh.Vertex v0 = active.mesh.vertex(e.a);
                    com.threedjava.mesh.Vertex v1 = active.mesh.vertex(e.b);
                    if (v0 != null) { b.include(m.transformPoint(v0.position)); any = true; }
                    if (v1 != null) { b.include(m.transformPoint(v1.position)); any = true; }
                }
            }
            if (!any) {
                for (com.threedjava.mesh.Face f : active.mesh.faces()) {
                    if (!f.selected) continue;
                    for (int vi : f.verts) {
                        com.threedjava.mesh.Vertex v = active.mesh.vertex(vi);
                        if (v != null) { b.include(m.transformPoint(v.position)); any = true; }
                    }
                }
            }
            if (any) { scene.camera().frame(b); repaint(); onChange.run(); return; }
        }
        for (com.threedjava.scene.SceneObject o : scene.selectedObjects()) {
            b.include(o.worldBounds());
        }
        if (b.isEmpty()) { frameAll(); return; }
        scene.camera().frame(b);
        repaint(); onChange.run();
    }

    @Override protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        int w = Math.max(1, getWidth()), h = Math.max(1, getHeight());
        viewport.resize(w, h);

        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try {
            renderer.render(scene, viewport, g);
        } finally {
            g.dispose();
        }
        g0.drawImage(img, 0, 0, null);
        if (g0 instanceof java.awt.Graphics2D g2) {
            // top-left Blender-like viewport header
            g2.setColor(new java.awt.Color(35,35,35,170));
            g2.fillRoundRect(8, 8, 640, 22, 8, 8);
            g2.setColor(new java.awt.Color(230,230,230));
            String header = "View: " + (scene.camera().orthographic ? "Ortho" : "Persp")
                    + "  |  Orient: " + scene.orientation().label()
                    + "  |  Pivot: " + scene.pivot()
                    + "  |  Snap: " + (snapBase ? "ON" : "OFF")
                    + (circleSelectMode ? "  |  CIRCLE r=" + circleRadius : "")
                    + (lassoSelectMode ? "  |  LASSO" : "");
            g2.drawString(header, 14, 24);
            SceneObject ao = scene.active();
            if (ao != null) {
                g2.setColor(new java.awt.Color(200,200,200,180));
                String mode = scene.editMode().name();
                String em = scene.editMode()==com.threedjava.scene.EditMode.EDIT ? " " + scene.elementMode().name() : "";
                String rm = renderer.renderMode.name();
                String snapLabel = snapBase ? " SNAP" : "";
                String sel = "";
                if (scene.editMode()==com.threedjava.scene.EditMode.EDIT) {
                    int sv=0,se=0,sf=0;
                    for (com.threedjava.mesh.Vertex v: ao.mesh.vertices()) if (v.selected) sv++;
                    for (com.threedjava.mesh.Edge e: ao.mesh.edges()) if (e.selected) se++;
                    for (com.threedjava.mesh.Face f: ao.mesh.faces()) if (f.selected) sf++;
                    sel = " | Sel V:" + sv + " E:" + se + " F:" + sf;
                }
                int y = (transforming != null || sliding) ? getHeight() - 24 : getHeight() - 10;
                String mod = ao.modifiers.isEmpty() ? "" : " | Mods:" + ao.modifiers.size();
                g2.drawString(ao.name + " | " + rm + " | " + mode + em + snapLabel + " | V:" + ao.mesh.vertexCount() + " E:" + ao.mesh.edgeCount() + " F:" + ao.mesh.faceCount() + sel + mod + " | Objects:" + scene.objects().size(), 10, y);
            }
            if (sliding) {
                g2.setColor(new java.awt.Color(120, 220, 255));
                String val = numericInput.length() > 0 ? " " + numericInput : String.format(" %.3f", slideFactor);
                g2.drawString("EDGE/VERTEX SLIDE" + val + "  (LMB/Enter confirm, RMB/Esc cancel, Shift finer)", 10, getHeight() - 10);
            } else if (transforming != null) {
                g2.setColor(new java.awt.Color(120, 220, 255));
                String axis = transforming.axis() == null ? "" : " [" + (transforming.planeConstraint() ? "Plane " : "") + transforming.axis() + "]";
                String num = numericInput.length() > 0 ? "  Value: " + numericInput : "";
                String snap = transforming.snap() ? "  SNAP" : "";
                String pe = scene.proportionalEdit() ? String.format("  PE radius=%.3f", scene.proportionalRadius()) : "";
                g2.drawString(transforming.mode() + axis + num + snap + pe + "  (LMB/Enter confirm, RMB/Esc cancel, X/Y/Z axis, Shift+X/Y/Z plane, Shift precision, Ctrl snap)", 10, getHeight() - 10);
            }
            gizmo.render(g2, w, h, scene.camera());
            if (boxSelecting) {
                int minX = Math.min(boxX1, boxX2), maxX = Math.max(boxX1, boxX2);
                int minY = Math.min(boxY1, boxY2), maxY = Math.max(boxY1, boxY2);
                g2.setColor(new java.awt.Color(100, 160, 255, 50));
                g2.fillRect(minX, minY, maxX - minX, maxY - minY);
                g2.setColor(new java.awt.Color(100, 160, 255, 200));
                g2.drawRect(minX, minY, maxX - minX, maxY - minY);
            }
            if (circleSelectMode) {
                g2.setColor(new java.awt.Color(255, 200, 80, 200));
                g2.drawOval(circleX - circleRadius, circleY - circleRadius, circleRadius * 2, circleRadius * 2);
                g2.drawString("CIRCLE SELECT r=" + circleRadius + " (LMB paint, Shift add, Ctrl subtract, Wheel size, Esc exit)", 10, getHeight() - 26);
            }
            if (lassoActive && lassoPoints.size() > 1) {
                g2.setColor(new java.awt.Color(120, 255, 160, 200));
                int n = lassoPoints.size();
                int[] xs = new int[n], ys = new int[n];
                for (int i = 0; i < n; i++) { xs[i] = lassoPoints.get(i).x; ys[i] = lassoPoints.get(i).y; }
                g2.drawPolyline(xs, ys, n);
                g2.drawString("LASSO SELECT (Shift add, Ctrl subtract, Esc cancel)", 10, getHeight() - 26);
            } else if (lassoSelectMode) {
                g2.setColor(new java.awt.Color(120, 255, 160, 200));
                g2.drawString("LASSO MODE (drag to select, Esc exit)", 10, getHeight() - 26);
            }
            if (knifeMode || knifeDragging) {
                g2.setColor(new java.awt.Color(255, 220, 80));
                String ax = knifeAxis == null ? "" : " axis=" + knifeAxis;
                g2.drawString("KNIFE (K): drag to cut, X/Y/Z axis" + ax + ", ESC cancel", 10, 20);
            }
            if (knifeDragging) {
                g2.setColor(new java.awt.Color(255, 80, 80));
                g2.drawLine(knifeX0, knifeY0, knifeX1, knifeY1);
                g2.fillOval(knifeX0-3, knifeY0-3, 6, 6);
                g2.fillOval(knifeX1-3, knifeY1-3, 6, 6);
            }
            if (transforming != null) {
                g2.setColor(new java.awt.Color(255, 255, 120));
                String ax = transforming.axis() == null ? "" : " axis=" + transforming.axis();
                String val = numericInput.length() > 0 ? " value=" + numericInput : "";
                g2.drawString(transforming.mode() + ax + val + "  (LMB/Enter confirm, RMB/Esc cancel)", 10, getHeight() - 10);
            }
        }
    }

    /** Exposed for tests. */
    public ToolManager toolManager() { return toolManager; }
    public ContextualMouseButton mousePolicy() { return mousePolicy; }
    public Gizmo gizmo() { return gizmo; }
    /** Activate the rotation tool (R). */
    public void activateRotateTool() { toolManager.setActiveTool(new RotateTool()); }
    public void activateRotateTool(com.threedjava.edit.ToolContext ctx) { toolManager.setActiveTool(new RotateTool(), ctx); }

    public Viewport viewport() { return viewport; }
    public Mat4 viewProjectionForTest() { return viewport.viewProjection(); }
}
