package com.threedjava.app;

import com.threedjava.edit.Command;
import com.threedjava.edit.CommandStack;
import com.threedjava.edit.ToolManager;
import com.threedjava.edit.tools.RotateTool;
import com.threedjava.input.ContextualMouseButton;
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
    private Runnable onChange = () -> { };

    /** Active editing tool (rotation/move/scale...). */
    private final ToolManager toolManager = new ToolManager();
    /** Contextual mouse-button policy for rotation. */
    private final ContextualMouseButton mousePolicy = new ContextualMouseButton();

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
                if (e.getButton() == MouseEvent.BUTTON1 && !isPanGesture(e)) {
                    pickAt(e.getX(), e.getY());
                }
            }
            @Override public void mouseReleased(MouseEvent e) {  setCursor(Cursor.getDefaultCursor()); }
            @Override public void mouseDragged(MouseEvent e) {
                int dx = e.getX() - lastX, dy = e.getY() - lastY;
                lastX = e.getX(); lastY = e.getY();
                if (isPanGesture(e)) {
                    scene.camera().pan(dx, dy, 0.002);
                    setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                } else if (e.getButton() == MouseEvent.BUTTON1) {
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
    }

    private boolean isPanGesture(MouseEvent e) {
        return e.getButton() == MouseEvent.BUTTON2
                || (e.getModifiersEx() & InputEvent.SHIFT_DOWN_MASK) != 0
                || (e.getModifiersEx() & InputEvent.BUTTON2_DOWN_MASK) != 0;
    }

    private void pickAt(int x, int y) {
        viewport.resize(Math.max(1, getWidth()), Math.max(1, getHeight()));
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
    }

    /** Exposed for tests. */
    public ToolManager toolManager() { return toolManager; }
    public ContextualMouseButton mousePolicy() { return mousePolicy; }
    /** Activate the rotation tool (R). */
    public void activateRotateTool() { toolManager.setActiveTool(new RotateTool()); }
    public void activateRotateTool(com.threedjava.edit.ToolContext ctx) { toolManager.setActiveTool(new RotateTool(), ctx); }

    public Viewport viewport() { return viewport; }
    public Mat4 viewProjectionForTest() { return viewport.viewProjection(); }
}
