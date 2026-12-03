package com.threedjava.app;

import com.threedjava.animation.Animation;
import com.threedjava.animation.AnimationClock;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.BorderLayout;

/**
 * Blender-style animation controls. **1200-frame default.** Scrub; play/pause; stop; rewind;
 * step; loop; fps; keyframe insert; playback `Swing Timer`. 
 */
@SuppressWarnings("serial")
public final class TimelinePanel extends JPanel {

    public final Animation animation = new Animation();   // DEFAULT_FRAME_COUNT=1200
    public final AnimationClock clock = new AnimationClock(animation);

    private final JSlider slider;
    private final JLabel label;
    private final JButton play;
    private final Timer timer;

    /** callback to apply animation to scene. */
    public Runnable onFrame = () -> { };

    public TimelinePanel() {
        super(new BorderLayout());
        slider = new JSlider(0, animation.frameCount, 0);
        slider.setOrientation(SwingConstants.HORIZONTAL);
        label = new JLabel("0 / " + animation.frameCount + "  fps=" + animation.fps);
        slider.addChangeListener(e -> { clock.scrub(slider.getValue()); updateLabel(); onFrame.run(); });

        play = new JButton("Play");
        play.addActionListener(e -> togglePlay());

        JButton stop = new JButton("Stop");
        stop.addActionListener(e -> stop());
        JButton rewind = new JButton("|<");
        rewind.addActionListener(e -> scrub(0));
        JButton prev = new JButton("<");
        prev.addActionListener(e -> scrub(animation.currentFrame - 1));
        JButton next = new JButton(">");
        next.addActionListener(e -> scrub(animation.currentFrame + 1));
        JButton end = new JButton(">|");
        end.addActionListener(e -> scrub(animation.frameCount));
        JButton key = new JButton("Insert Keyframe");
        key.addActionListener(e -> insertKeyframe());

        JSpinner fpsSpinner = new JSpinner(new SpinnerNumberModel(animation.fps, 1, 240, 1));
        fpsSpinner.addChangeListener(e -> { animation.fps = (Integer) fpsSpinner.getValue(); updateLabel(); });

        JPanel controls = new JPanel();
        controls.add(rewind); controls.add(prev); controls.add(play); controls.add(stop); controls.add(next); controls.add(end);
        controls.add(new JLabel(" fps ")); controls.add(fpsSpinner);
        controls.add(key); controls.add(label);

        // Blender-like playback timer (not sleeping; check ready)
        timer = new Timer(Math.max(1, 1000 / Math.max(1, animation.fps)), null);
        timer.addActionListener(e -> {
            int f = clock.advance(1.0 / Math.max(1, animation.fps));
            slider.setValue(f); updateLabel(); onFrame.run();
            if (!clock.playing) { timer.stop(); play.setText("Play"); }
        });

        add(slider, BorderLayout.CENTER);
        add(controls, BorderLayout.NORTH);
    }

    public void togglePlay() {
        clock.toggle(); play.setText(clock.playing ? "Pause" : "Play");
        if (clock.playing) { timer.setDelay(Math.max(1, 1000 / Math.max(1, animation.fps))); timer.start(); } else timer.stop();
    }

    public void play() { if (!clock.playing) togglePlay(); }
    public void pause() { if (clock.playing) togglePlay(); }
    public void stop() { pause(); scrub(0); }
    public void scrub(int frame) { clock.scrub(frame); slider.setValue(animation.currentFrame); updateLabel(); onFrame.run(); }
    public void insertKeyframe() { /* keyframe current selection externally */ }
    public void setLoop(boolean loop) { clock.loop = loop; }

    private void updateLabel() { label.setText(animation.currentFrame + " / " + animation.frameCount + "  fps=" + animation.fps); }
}
