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
    private boolean snapBase;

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
                if (transforming != null) {
                    // RMB cancels active transform; LMB release confirms (handled in mouseReleased)
                    if (e.getButton() == MouseEvent.BUTTON3) {
                        transforming.cancel();
                        transforming = null;
                        gizmo.setActiveHandle(com.threedjava.render.Gizmo.Handle.NONE);
                        setCursor(Cursor.getDefaultCursor());
                        repaint(); onChange.run();
                    }
                    return;
                }
                if (e.getButton() == MouseEvent.BUTTON1 && !isPanGesture(e)) {
                    // 3-axis gizmo first: grab an arrow/center to control transform
                    com.threedjava.render.Gizmo.Handle h = gizmo.hitTest(
                            e.getX(), e.getY(), Math.max(1, getWidth()), Math.max(1, getHeight()), scene.camera());
                    SceneObject sel = scene.active();
                    if (h != com.threedjava.render.Gizmo.Handle.NONE && sel != null && sel.selected) {
                        gizmo.setActiveHandle(h);
                        transforming = new TransformSession(sel, gizmoMode(), axisForHandle(h), snapBase);
                        transformStartX = e.getX();
                        transformStartY = e.getY();
                        setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
                        return; // don't also pick
                    }
                    pickAt(e.getX(), e.getY());
                    // begin interactive Grab/Rotate/Scale if a transform tool is active
                    TransformSession.Mode mode = transformMode();
                    sel = scene.active();
                    if (mode != null && sel != null && sel.selected) {
                        transforming = new TransformSession(sel, mode, null, snapBase);
                        transformStartX = e.getX();
                        transformStartY = e.getY();
                        setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
                    }
                }
            }
            @Override public void mouseReleased(MouseEvent e) {
                if (transforming != null) {
                    transforming.commit(commandStack);
                    transforming = null;
                    gizmo.setActiveHandle(com.threedjava.render.Gizmo.Handle.NONE);
                    repaint(); onChange.run();
                }
                setCursor(Cursor.getDefaultCursor());
            }
            @Override public void mouseDragged(MouseEvent e) {
                int dx = e.getX() - lastX, dy = e.getY() - lastY;
                lastX = e.getX(); lastY = e.getY();
                if (transforming != null) {
                    // ABSOLUTE total drag from press; TransformSession applies once from original 'before'
                    int totalDx = e.getX() - transformStartX;
                    int totalDy = e.getY() - transformStartY;
                    applyTransformDrag(totalDx, totalDy, e);
                } else if (isRightDrag(e)) {
                    // RIGHT button: rotate the world (orbit camera)
                    scene.camera().orbit(-dx * 0.01, dy * 0.01);
                    setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                } else if (isPanGesture(e)) {
                    scene.camera().pan(dx, dy, 0.002);
                    setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                } else if (e.getButton() == MouseEvent.BUTTON1 && transformMode() == null) {
                    scene.camera().orbit(-dx * 0.01, dy * 0.01);
                }
                repaint(); onChange.run();
            }
            @Override public void mouseWheelMoved(MouseWheelEvent e) {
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
    }

    private void installKeyBindings() {
        JComponent root = this;
        // Blender-style: G grab, R rotate, S scale, Tab edit-mode toggle placeholder
        bind(root, "g", () -> activateTransformTool(TransformSession.Mode.GRAB));
        bind(root, "G", () -> activateTransformTool(TransformSession.Mode.GRAB));
        bind(root, "r", () -> activateTransformTool(TransformSession.Mode.ROTATE));
        bind(root, "R", () -> activateTransformTool(TransformSession.Mode.ROTATE));
        bind(root, "s", () -> activateTransformTool(TransformSession.Mode.SCALE));
        bind(root, "S", () -> activateTransformTool(TransformSession.Mode.SCALE));
        // axis constraints during transform + standalone
        bind(root, "x", () -> setTransformAxis(Axis.X));
        bind(root, "y", () -> setTransformAxis(Axis.Y));
        bind(root, "z", () -> setTransformAxis(Axis.Z));
        bind(root, "X", () -> setTransformAxis(Axis.X));
        bind(root, "Y", () -> setTransformAxis(Axis.Y));
        bind(root, "Z", () -> setTransformAxis(Axis.Z));
        // snap toggle
        bind(root, "shift S", () -> { snapBase = !snapBase; });
        // cancel
        bind(root, "ESCAPE", this::cancelTransform);
    }

    private static void bind(JComponent root, String keyStroke, Runnable action) {
        String name = "kb_" + keyStroke + "_" + Integer.toHexString(System.identityHashCode(action));
        root.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(keyStroke), name);
        root.getActionMap().put(name, new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { action.run(); }
        });
    }

    private void pickElement(int x, int y) {
        SceneObject obj = scene.active();
        if (obj == null) {
            SceneObject hit = Picker.pickObject(scene, viewport, x, y);
            if (hit == null) return;
            scene.clearSelection(); hit.selected = true; scene.setActive(hit); obj = hit;
        }
        Mesh mesh = obj.mesh; mesh.rebuild();
        // clear element selection on ALL objects (one element selection)
        for (SceneObject o : scene.objects()) {
            for (com.threedjava.mesh.Vertex v : o.mesh.vertices()) v.selected = false;
            for (com.threedjava.mesh.Edge ed : o.mesh.edges()) ed.selected = false;
            for (com.threedjava.mesh.Face f : o.mesh.faces()) f.selected = false;
        }
        com.threedjava.scene.ElementMode em = scene.elementMode();
        boolean hitElement = false;
        if (em == com.threedjava.scene.ElementMode.VERTEX) {
            int vi = com.threedjava.render.ElementPicker.pickVertex(obj, viewport, x, y, 10.0);
            if (vi >= 0 && vi < mesh.vertexCount()) { mesh.vertex(vi).selected = true; hitElement = true; }
        } else if (em == com.threedjava.scene.ElementMode.EDGE) {
            int ei = com.threedjava.render.ElementPicker.pickEdge(obj, viewport, x, y, 10.0);
            if (ei >= 0) {
                for (com.threedjava.mesh.Edge ed : mesh.edges()) {
                    if (ed.id == ei) { ed.selected = true; hitElement = true; break; }
                }
            }
        } else { // FACE / hole
            int fi = com.threedjava.render.ElementPicker.pickFace(obj, viewport, x, y);
            if (fi >= 0) {
                for (com.threedjava.mesh.Face f : mesh.faces()) {
                    if (f.id == fi) { f.selected = true; hitElement = true; break; }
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
        boolean snapInvert = (e.getModifiersEx() & InputEvent.SHIFT_DOWN_MASK) != 0;
        transforming.setSnap(snapBase != snapInvert);
        transforming.drag(dx, dy, worldPerPixel, right, upv);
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
            transforming.commit(commandStack);
        }
        gizmo.setActiveHandle(com.threedjava.render.Gizmo.Handle.NONE);
        transforming = new TransformSession(sel, mode, null, snapBase);
        transformStartX = lastX;
        transformStartY = lastY;
        setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
        repaint(); onChange.run();
    }

    public void activateSelectTool() { toolManager.setActiveTool(new SelectTool()); }

    /** Constrain active transform to an axis (X/Y/Z), or null. */
    public void setTransformAxis(Axis axis) { if (transforming != null) transforming.setAxis(axis); }
    public void cancelTransform() { if (transforming != null) { transforming.cancel(); transforming = null; gizmo.setActiveHandle(com.threedjava.render.Gizmo.Handle.NONE); repaint(); } }

    private boolean isRightDrag(MouseEvent e) {
        return e.getButton() == MouseEvent.BUTTON3
                || (e.getModifiersEx() & InputEvent.BUTTON3_DOWN_MASK) != 0;
    }

    private boolean isPanGesture(MouseEvent e) {
        return e.getButton() == MouseEvent.BUTTON2
                || (e.getModifiersEx() & InputEvent.SHIFT_DOWN_MASK) != 0
                || (e.getModifiersEx() & InputEvent.BUTTON2_DOWN_MASK) != 0;
    }

    private void pickAt(int x, int y) {
        viewport.resize(Math.max(1, getWidth()), Math.max(1, getHeight()));
        // element selection in EDIT mode
        if (scene.editMode() == com.threedjava.scene.EditMode.EDIT) {
            pickElement(x, y);
            repaint(); onChange.run();
            return;
        }
        SceneObject hit = Picker.pickObject(scene, viewport, x, y);
        scene.clearSelection();
        if (hit != null) { hit.selected = true; scene.setActive(hit); }
        repaint(); onChange.run();
    }

    /** Execute a command, then repaint + notify. */
    public void execute(Command command) {
        commandStack.execute(command);
        repaint(); onChange.run();
    }

    public boolean undo() { boolean r = commandStack.undo(); repaint(); onChange.run(); return r; }
    public boolean redo() { boolean r = commandStack.redo(); repaint(); onChange.run(); return r; }

    public Scene scene() { return scene; }
    public CommandStack commandStack() { return commandStack; }
    public WireframeRenderer renderer() { return renderer; }
    public void setOnChange(Runnable r) { this.onChange = r == null ? () -> { } : r; }

    public void frameAll() { scene.frameAll(); repaint(); onChange.run(); }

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
        if (g0 instanceof java.awt.Graphics2D g2) gizmo.render(g2, w, h, scene.camera());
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
