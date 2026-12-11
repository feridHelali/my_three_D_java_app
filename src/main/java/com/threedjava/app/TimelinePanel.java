package com.threedjava.app;

import com.threedjava.animation.Animation;
import com.threedjava.animation.AnimationClock;
import com.threedjava.animation.Interpolation;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.FlowLayout;

/**
 * Animation controls (Blender-like). 1200-frame default. Play/pause/stop/scrub/keyframe/transition.
 */
@SuppressWarnings("serial")
public final class TimelinePanel extends JPanel {

    public final Animation animation = new Animation();
    public final AnimationClock clock = new AnimationClock(animation);

    private final JSlider slider;
    private final JLabel label;
    private final JButton play;
    private final Timer timer;
    private final JComboBox<Interpolation> interp;
    private JSpinner fpsSpinner;
    private JSpinner frameCountSpinner;

    /** callback to apply animation to scene. */
    public Runnable onFrame = () -> { };
    /** callback to insert keyframe for current selection (wired by MainFrame). */
    public Runnable onInsertKeyframe = () -> { };
    /** callback to delete keyframe for current selection. */
    public Runnable onDeleteKeyframe = () -> { };
    /** callback for marker mutations (wired by MainFrame for undo support). */
    public java.util.function.BiConsumer<Integer, String> onAddMarker = null;
    public java.util.function.IntConsumer onDeleteMarker = null;
    public Runnable onClearMarkers = null;
    public DopeSheetPanel dopeSheet;
    public GraphEditorPanel graphEditor;
    public String activeObjectName = null;

    public TimelinePanel() {
        super(new BorderLayout());
        slider = new JSlider(0, animation.frameCount, 0);
        slider.setOrientation(SwingConstants.HORIZONTAL);
        label = new JLabel(labelText());
        slider.addChangeListener(e -> { clock.scrub(slider.getValue()); updateLabel(); onFrame.run(); });

        play = iconBtn("▶ Play", "Play / Pause");
        play.addActionListener(e -> togglePlay());
        JButton stop = iconBtn("⏹ Stop", "Stop and rewind");
        stop.addActionListener(e -> stop());
        JButton rewind = iconBtn("⏮", "Rewind to start");
        rewind.addActionListener(e -> scrub(0));
        JButton prev = iconBtn("◀", "Previous frame");
        prev.addActionListener(e -> scrub(animation.currentFrame - 1));
        JButton next = iconBtn("▶|", "Next frame");
        next.addActionListener(e -> scrub(animation.currentFrame + 1));
        JButton end = iconBtn("⏭", "Go to end");
        end.addActionListener(e -> scrub(animation.frameCount));
        JButton key = iconBtn("◆ Key", "Insert keyframe at current frame");
        key.addActionListener(e -> { if (onInsertKeyframe != null) onInsertKeyframe.run(); updateLabel(); });
        JButton delKey = iconBtn("◇ Del Key", "Delete keyframe at current frame");
        delKey.addActionListener(e -> { if (onDeleteKeyframe != null) onDeleteKeyframe.run(); updateLabel(); });
        JToggleButton loop = new JToggleButton("↺ Loop", true);
        loop.setToolTipText("Loop playback");
        loop.addActionListener(e -> clock.loop = loop.isSelected());

        fpsSpinner = new JSpinner(new SpinnerNumberModel(animation.fps, 1, 240, 1));
        fpsSpinner.setToolTipText("Frames per second");
        fpsSpinner.addChangeListener(e -> { animation.fps = (Integer) fpsSpinner.getValue(); updateLabel(); });

        interp = new JComboBox<>(Interpolation.values());
        interp.setSelectedItem(animation.interpolation);
        interp.setToolTipText("Transition / interpolation");
        interp.addActionListener(e -> animation.interpolation = (Interpolation) interp.getSelectedItem());

        frameCountSpinner = new JSpinner(new SpinnerNumberModel(animation.frameCount, 1, 100000, 1));
        frameCountSpinner.setToolTipText("Frame count / insert frames (timeline length)");
        frameCountSpinner.addChangeListener(e -> {
            animation.frameCount = (Integer) frameCountSpinner.getValue();
            slider.setMaximum(animation.frameCount);
            updateLabel();
        });

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        controls.add(rewind); controls.add(prev); controls.add(play); controls.add(stop); controls.add(next); controls.add(end);
        controls.add(new JLabel(" fps ")); controls.add(fpsSpinner);
        controls.add(new JLabel(" frames ")); controls.add(frameCountSpinner);
        controls.add(new JLabel(" transition ")); controls.add(interp);
        controls.add(loop);
        controls.add(key); controls.add(delKey);
        JButton markerBtn = iconBtn("⚑ Marker", "Add marker at current frame");
        markerBtn.addActionListener(e -> {
            String name = javax.swing.JOptionPane.showInputDialog(TimelinePanel.this, "Marker name:", "Marker");
            if (name == null) return;
            String nm = name.trim().isEmpty() ? "Marker" : name.trim();
            if (onAddMarker != null) onAddMarker.accept(animation.currentFrame, nm);
            else animation.addMarker(animation.currentFrame, nm);
            syncUi();
        });
        JButton delMarkerBtn = iconBtn("⚐ Del Marker", "Remove marker at current frame");
        delMarkerBtn.addActionListener(e -> {
            if (onDeleteMarker != null) onDeleteMarker.accept(animation.currentFrame);
            else animation.removeMarker(animation.currentFrame);
            syncUi();
        });
        JButton prevMarker = iconBtn("◀⚑", "Previous marker");
        prevMarker.addActionListener(e -> jumpMarker(-1));
        JButton nextMarker = iconBtn("⚑▶", "Next marker");
        nextMarker.addActionListener(e -> jumpMarker(1));
        JButton markersBtn = iconBtn("Markers", "List/jump to markers");
        markersBtn.addActionListener(e -> showMarkers());
        JButton tracksBtn = iconBtn("Tracks", "Show keyed object tracks");
        tracksBtn.addActionListener(e -> showTracks());
        controls.add(markerBtn); controls.add(delMarkerBtn); controls.add(prevMarker); controls.add(nextMarker); controls.add(markersBtn);
        controls.add(tracksBtn);
        controls.add(label);

        timer = new Timer(Math.max(1, 1000 / Math.max(1, animation.fps)), null);
        timer.addActionListener(e -> {
            int f = clock.advance(1.0 / Math.max(1, animation.fps));
            slider.setValue(f); updateLabel(); onFrame.run();
            if (!clock.playing) { timer.stop(); play.setText("▶ Play"); }
        });

        add(slider, BorderLayout.CENTER);
        add(controls, BorderLayout.NORTH);
        dopeSheet = new DopeSheetPanel(animation, () -> { slider.setValue(animation.currentFrame); updateLabel(); onFrame.run(); }, () -> activeObjectName);
        dopeSheet.onInsert = () -> { if (onInsertKeyframe != null) onInsertKeyframe.run(); updateLabel(); dopeSheet.repaint(); };
        graphEditor = new GraphEditorPanel(animation, () -> activeObjectName);
        javax.swing.JSplitPane animSplit = new javax.swing.JSplitPane(javax.swing.JSplitPane.VERTICAL_SPLIT, dopeSheet, graphEditor);
        animSplit.setResizeWeight(0.5);
        animSplit.setDividerLocation(90);
        add(animSplit, BorderLayout.SOUTH);
    }

    private static JButton iconBtn(String text, String tip) {
        JButton b = new JButton(text);
        b.setToolTipText(tip);
        b.setFocusable(false);
        return b;
    }

    public void togglePlay() {
        clock.toggle(); play.setText(clock.playing ? "⏸ Pause" : "▶ Play");
        if (clock.playing) { timer.setDelay(Math.max(1, 1000 / Math.max(1, animation.fps))); timer.start(); } else timer.stop();
    }

    public void play() { if (!clock.playing) togglePlay(); }
    public void pause() { if (clock.playing) togglePlay(); }
    public void stop() { pause(); scrub(0); }
    public void scrub(int frame) { clock.scrub(frame); slider.setValue(animation.currentFrame); updateLabel(); onFrame.run(); }
    public void insertKeyframe() { if (onInsertKeyframe != null) onInsertKeyframe.run(); }
    public void setLoop(boolean loop) { clock.loop = loop; }

    private String labelText() {
        String tracks = String.join(",", animation.tracks().keySet());
        if (tracks.length() > 40) tracks = tracks.substring(0, 40) + "...";
        String t = tracks.isEmpty() ? "" : "  tracks: " + tracks;
        String m = animation.markers().isEmpty() ? "" : "  markers: " + animation.markers().size();
        return "frame " + animation.currentFrame + " / " + animation.frameCount + "  (" + animation.fps + "fps)" + t + m;
    }
    private void updateLabel() { label.setText(labelText()); }

    public void syncUi() {
        slider.setMaximum(animation.frameCount);
        slider.setValue(animation.currentFrame);
        if (fpsSpinner != null && ((Integer) fpsSpinner.getValue()) != animation.fps) fpsSpinner.setValue(animation.fps);
        if (frameCountSpinner != null && ((Integer) frameCountSpinner.getValue()) != animation.frameCount) frameCountSpinner.setValue(animation.frameCount);
        if (interp.getSelectedItem() != animation.interpolation) interp.setSelectedItem(animation.interpolation);
        updateLabel();
        if (dopeSheet != null) dopeSheet.repaint();
        if (graphEditor != null) graphEditor.repaint();
    }

    private void jumpMarker(int dir) {
        if (animation.markers().isEmpty()) return;
        com.threedjava.animation.Animation.Marker best = null;
        for (com.threedjava.animation.Animation.Marker m : animation.markers()) {
            if (dir > 0 && m.frame > animation.currentFrame) { if (best == null || m.frame < best.frame) best = m; }
            if (dir < 0 && m.frame < animation.currentFrame) { if (best == null || m.frame > best.frame) best = m; }
        }
        if (best == null) {
            // wrap
            best = animation.markers().get(dir > 0 ? 0 : animation.markers().size()-1);
        }
        scrub(best.frame);
    }

    private void showMarkers() {
        if (animation.markers().isEmpty()) {
            javax.swing.JOptionPane.showMessageDialog(this, "No markers.");
            return;
        }
        String[] items = new String[animation.markers().size()];
        for (int i=0;i<items.length;i++) {
            com.threedjava.animation.Animation.Marker m = animation.markers().get(i);
            items[i] = m.frame + ": " + m.name;
        }
        String sel = (String) javax.swing.JOptionPane.showInputDialog(this, "Jump to marker:", "Markers",
                javax.swing.JOptionPane.PLAIN_MESSAGE, null, items, items[0]);
        if (sel == null) return;
        try {
            int frame = Integer.parseInt(sel.substring(0, sel.indexOf(':')).trim());
            scrub(frame);
        } catch (Exception ignored) {}
    }

    private void showTracks() {
        StringBuilder sb = new StringBuilder();
        if (animation.tracks().isEmpty()) sb.append("(no per-object tracks)\n");
        for (java.util.Map.Entry<String, java.util.List<com.threedjava.animation.Keyframe>> e : animation.tracks().entrySet()) {
            sb.append(e.getKey()).append(": ").append(e.getValue().size()).append(" keyframes\n");
        }
        javax.swing.JTextArea area = new javax.swing.JTextArea(sb.toString(), 10, 40);
        area.setEditable(false);
        javax.swing.JOptionPane.showMessageDialog(this, new javax.swing.JScrollPane(area), "Animation Tracks", javax.swing.JOptionPane.INFORMATION_MESSAGE);
    }
}
