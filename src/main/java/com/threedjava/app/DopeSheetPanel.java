package com.threedjava.app;

import com.threedjava.animation.Animation;
import com.threedjava.animation.Keyframe;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Map;

/** Minimal dope sheet: rows=tracks, columns=frames, diamonds=keyframes. */
@SuppressWarnings("serial")
public final class DopeSheetPanel extends JPanel {
    private final Animation animation;
    private final Runnable onScrub;
    private final java.util.function.Supplier<String> activeObject;
    public Runnable onInsert = () -> {};
    public java.util.function.BiConsumer<String, Integer> onDeleteKey = null; // (track, frame)
    public java.util.function.IntConsumer onDeleteMarker = null;
    public java.util.function.BiConsumer<Integer, String> onRenameMarker = null; // (frame, newName)
    public java.util.function.Consumer<com.threedjava.edit.Command> onCommand = null; // for move etc.
    private String dragTrack;
    private Keyframe dragKey;
    private int dragFrame;
    private final java.util.Set<Keyframe> selectedKeys = new java.util.LinkedHashSet<>();

    public DopeSheetPanel(Animation animation, Runnable onScrub, java.util.function.Supplier<String> activeObject) {
        this.animation = animation;
        this.onScrub = onScrub;
        this.activeObject = activeObject;
        setPreferredSize(new Dimension(400, 80));
        setBackground(new Color(45,45,45));
        MouseAdapter ma = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                dragTrack = null; dragKey = null;
                com.threedjava.animation.Animation.Marker mk = findMarker(e.getX(), e.getY());
                if (mk != null) {
                    if (javax.swing.SwingUtilities.isRightMouseButton(e)) {
                        if (onDeleteMarker != null) onDeleteMarker.accept(mk.frame);
                        else animation.removeMarker(mk.frame);
                    } else {
                        String name = javax.swing.JOptionPane.showInputDialog(DopeSheetPanel.this, "Marker name:", mk.name);
                        if (name != null && !name.trim().isEmpty()) {
                            String nm = name.trim();
                            if (onRenameMarker != null) onRenameMarker.accept(mk.frame, nm);
                            else mk.name = nm;
                        }
                        animation.setCurrentFrame(mk.frame);
                    }
                    if (onScrub != null) onScrub.run();
                    repaint();
                    return;
                }
                KeyHit hit = findKey(e.getX(), e.getY());
                if (hit != null && javax.swing.SwingUtilities.isRightMouseButton(e)) {
                    if (onDeleteKey != null) onDeleteKey.accept(hit.track, hit.key.frame);
                    else animation.removeKeyframe(hit.track, hit.key.frame);
                    if (onScrub != null) onScrub.run();
                    repaint();
                    return;
                }
                if (hit != null) {
                    if (!e.isShiftDown()) selectedKeys.clear();
                    if (selectedKeys.contains(hit.key)) selectedKeys.remove(hit.key); else selectedKeys.add(hit.key);
                    dragTrack = hit.track; dragKey = hit.key; dragFrame = hit.key.frame; repaint(); return; }

                if (!e.isShiftDown()) selectedKeys.clear();
                int frame = frameAt(e.getX());
                animation.setCurrentFrame(frame);
                if (onScrub != null) onScrub.run();
                if (e.getClickCount() == 2 && onInsert != null) onInsert.run();
                repaint();
            }
            @Override public void mouseDragged(MouseEvent e) {
                if (dragKey != null) {
                    dragFrame = frameAt(e.getX());
                    repaint();
                }
            }
            @Override public void mouseReleased(MouseEvent e) {
                if (dragKey != null && dragTrack != null) {
                    int newFrame = frameAt(e.getX());
                    int oldFrame = dragKey.frame;
                    if (onCommand != null && newFrame != oldFrame) {
                        onCommand.accept(new com.threedjava.edit.MoveKeyframeCommand(animation, dragTrack, oldFrame, newFrame));
                    } else {
                        moveKey(dragTrack, dragKey, newFrame);
                    }
                    dragKey = null; dragTrack = null;
                    if (onScrub != null) onScrub.run();
                    repaint();
                }
            }
        };
        addMouseListener(ma);
        addMouseMotionListener(ma);
        setFocusable(true);
        getInputMap(WHEN_FOCUSED).put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_DELETE,0), "delKeys");
        getActionMap().put("delKeys", new javax.swing.AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ deleteSelectedKeys(); }});
    }

    private void deleteSelectedKeys() {
        if (selectedKeys.isEmpty()) return;
        if (onCommand != null) {
            java.util.List<com.threedjava.edit.Command> cmds = new java.util.ArrayList<>();
            for (Map.Entry<String, List<Keyframe>> en : animation.tracks().entrySet()) {
                for (Keyframe k : en.getValue()) {
                    if (selectedKeys.contains(k)) cmds.add(new com.threedjava.edit.DeleteKeyframeCommand(animation, en.getKey(), k.frame));
                }
            }
            if (!cmds.isEmpty()) onCommand.accept(new com.threedjava.edit.CompositeCommand("Delete Keyframes", cmds));
        } else {
            for (Map.Entry<String, List<Keyframe>> en : animation.tracks().entrySet()) {
                en.getValue().removeIf(k -> selectedKeys.contains(k));
            }
            animation.keyframes().removeIf(k -> selectedKeys.contains(k));
        }
        selectedKeys.clear();
        repaint();
    }

    private int frameAt(int x) {
        int w = Math.max(1, getWidth() - 100);
        int f = (int) Math.round((x - 100) / (double) w * Math.max(1, animation.frameCount));
        return Math.max(0, Math.min(animation.frameCount, f));
    }

    private int xForFrame(int frame) {
        int w = Math.max(1, getWidth() - 100);
        return 100 + (int) Math.round(frame / (double) Math.max(1, animation.frameCount) * w);
    }

    private static final class KeyHit { final String track; final Keyframe key; KeyHit(String t, Keyframe k){track=t; key=k;} }

    private com.threedjava.animation.Animation.Marker findMarker(int x, int y) {
        if (y > 28) return null;
        for (com.threedjava.animation.Animation.Marker m : animation.markers()) {
            int mx = xForFrame(m.frame);
            if (Math.abs(x - mx) <= 6) return m;
        }
        return null;
    }

    private KeyHit findKey(int x, int y) {
        int rowY = 28;
        for (Map.Entry<String, List<Keyframe>> e : animation.tracks().entrySet()) {
            for (Keyframe k : e.getValue()) {
                int kx = xForFrame(k.frame);
                if (Math.abs(x-kx) <= 5 && Math.abs(y-(rowY-4)) <= 6) return new KeyHit(e.getKey(), k);
            }
            rowY += 16;
        }
        return null;
    }

    private void moveKey(String track, Keyframe key, int newFrame) {
        List<Keyframe> list = animation.tracks().get(track);
        if (list == null) return;
        final int nf = Math.max(0, Math.min(animation.frameCount, newFrame));
        // avoid duplicate frame
        for (Keyframe other : list) if (other != key && other.frame == nf) return;
        key.frame = nf;
        list.sort(java.util.Comparator.comparingInt(k -> k.frame));
        // also sync legacy keyframes if this is active object track
        List<Keyframe> legacy = animation.keyframes();
        legacy.removeIf(k -> k.frame == nf);
        // keep legacy roughly in sync by rebuilding from active track
        if (track.equals(activeObject == null ? null : activeObject.get())) {
            legacy.clear();
            for (Keyframe k : list) legacy.add(new Keyframe(k.frame, k.transform.copy()));
        }
    }

    @Override protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        int h = getHeight();
        // frame ruler
        g.setColor(new Color(80,80,80));
        g.drawLine(100, 14, getWidth()-5, 14);
        g.setColor(Color.LIGHT_GRAY);
        for (int f=0; f<=animation.frameCount; f+=Math.max(1, animation.frameCount/10)) {
            int x = xForFrame(f);
            g.drawLine(x, 10, x, 18);
            g.drawString(String.valueOf(f), x+2, 12);
        }
        // markers
        for (com.threedjava.animation.Animation.Marker mk : animation.markers()) {
            int mx = xForFrame(mk.frame);
            g.setColor(new Color(255, 210, 80));
            g.drawLine(mx, 14, mx, h-2);
            g.fillPolygon(new int[]{mx-4,mx+4,mx}, new int[]{14,14,20}, 3);
            g.drawString(mk.name, mx+5, 24);
        }
        // current frame
        int cx = xForFrame(animation.currentFrame);
        g.setColor(new Color(255,120,80));
        g.drawLine(cx, 14, cx, h-2);

        int rowY = 28;
        String active = activeObject == null ? null : activeObject.get();
        for (Map.Entry<String, List<Keyframe>> e : animation.tracks().entrySet()) {
            if (rowY > h-10) break;
            boolean isActive = e.getKey().equals(active);
            g.setColor(isActive ? new Color(255,220,120) : Color.WHITE);
            g.drawString(e.getKey(), 4, rowY);
            g.setColor(new Color(90,90,90));
            g.drawLine(100, rowY-4, getWidth()-5, rowY-4);
            for (Keyframe k : e.getValue()) {
                boolean dragging = (k == dragKey);
                int frame = dragging ? dragFrame : k.frame;
                int x = xForFrame(frame);
                boolean sel = selectedKeys.contains(k);
                g.setColor(dragging ? new Color(255,120,120) : sel ? new Color(255,160,60) : (isActive ? new Color(255,200,60) : new Color(120,200,255)));
                int[] xs = {x, x+4, x, x-4};
                int[] ys = {rowY-8, rowY-4, rowY, rowY-4};
                g.fillPolygon(xs, ys, 4);
            }
            rowY += 16;
        }
        if (animation.tracks().isEmpty()) {
            g.setColor(Color.GRAY);
            g.drawString("(no object tracks)", 110, 32);
        }
    }
}
