package com.threedjava.app;

import com.threedjava.animation.Animation;
import com.threedjava.animation.AnimationClock;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import java.awt.BorderLayout;

/** Timeline scaffold: scrub slider + play/pause + frame label. 1200-frame default. */
@SuppressWarnings("serial")
public final class TimelinePanel extends JPanel {

    public final Animation animation = new Animation();   // DEFAULT_FRAME_COUNT=1200
    public final AnimationClock clock = new AnimationClock(animation);

    private final JSlider slider;
    private final JLabel label;

    public TimelinePanel() {
        super(new BorderLayout());
        slider = new JSlider(0, animation.frameCount, 0);
        label = new JLabel("0 / " + animation.frameCount);
        slider.addChangeListener(e -> { clock.scrub(slider.getValue()); label.setText(slider.getValue() + " / " + animation.frameCount); });

        JPanel controls = new JPanel();
        JButton play = new JButton("Play");
        play.addActionListener(e -> { clock.toggle(); play.setText(clock.playing ? "Pause" : "Play"); });
        controls.add(play);
        controls.add(label);

        add(slider, BorderLayout.CENTER);
        add(controls, BorderLayout.NORTH);
    }
}
