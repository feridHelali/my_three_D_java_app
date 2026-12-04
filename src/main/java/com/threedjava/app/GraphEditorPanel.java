package com.threedjava.app;

import com.threedjava.animation.Animation;
import com.threedjava.animation.Keyframe;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.List;

/** Minimal graph editor: plots active track position X/Y/Z over frames. */
@SuppressWarnings("serial")
public final class GraphEditorPanel extends JPanel {
    private final Animation animation;
    private final java.util.function.Supplier<String> activeObject;

    public GraphEditorPanel(Animation animation, java.util.function.Supplier<String> activeObject) {
        this.animation = animation;
        this.activeObject = activeObject;
        setPreferredSize(new Dimension(400, 100));
        setBackground(new Color(35,35,35));
    }

    @Override protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        String name = activeObject == null ? null : activeObject.get();
        List<Keyframe> keys = name == null ? java.util.Collections.emptyList() : animation.tracks().get(name);
        g.setColor(Color.GRAY);
        g.drawString("Graph (pos X/Y/Z): " + (name == null ? "(no selection)" : name), 8, 14);
        if (keys == null || keys.isEmpty()) return;
        int left=40, right=getWidth()-10, top=20, bottom=getHeight()-10;
        double min=Double.POSITIVE_INFINITY, max=Double.NEGATIVE_INFINITY;
        for (Keyframe k: keys){ min=Math.min(min, Math.min(k.transform.position.x, Math.min(k.transform.position.y,k.transform.position.z))); max=Math.max(max, Math.max(k.transform.position.x, Math.max(k.transform.position.y,k.transform.position.z))); }
        if (max-min < 1e-6) { max=min+1; }
        drawCurve(g, keys, left,right,top,bottom,min,max, 0, new Color(220,90,90));
        drawCurve(g, keys, left,right,top,bottom,min,max, 1, new Color(90,220,90));
        drawCurve(g, keys, left,right,top,bottom,min,max, 2, new Color(90,140,255));
        // current frame line
        int cx = left + (int)((animation.currentFrame/(double)Math.max(1,animation.frameCount))*(right-left));
        g.setColor(new Color(255,120,80));
        g.drawLine(cx, top, cx, bottom);
    }

    private void drawCurve(Graphics2D g, List<Keyframe> keys, int left,int right,int top,int bottom,double min,double max,int comp, Color c) {
        g.setColor(c);
        int px=-1, py=-1;
        for (Keyframe k: keys) {
            double v = comp==0?k.transform.position.x:comp==1?k.transform.position.y:k.transform.position.z;
            int x = left + (int)((k.frame/(double)Math.max(1,animation.frameCount))*(right-left));
            int y = bottom - (int)(((v-min)/(max-min))*(bottom-top));
            if (px>=0) g.drawLine(px,py,x,y);
            g.fillRect(x-2,y-2,4,4);
            px=x; py=y;
        }
    }
}
