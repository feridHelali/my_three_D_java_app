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

    public DopeSheetPanel(Animation animation, Runnable onScrub, java.util.function.Supplier<String> activeObject) {
        this.animation = animation;
        this.onScrub = onScrub;
        this.activeObject = activeObject;
        setPreferredSize(new Dimension(400, 80));
        setBackground(new Color(45,45,45));
        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                int frame = frameAt(e.getX());
                animation.setCurrentFrame(frame);
                if (onScrub != null) onScrub.run();
                repaint();
            }
        });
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
                int x = xForFrame(k.frame);
                g.setColor(isActive ? new Color(255,200,60) : new Color(120,200,255));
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
