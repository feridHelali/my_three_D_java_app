package com.threedjava.edit;

import com.threedjava.animation.Animation;

/** Undoable add/replace marker at frame. */
public final class AddMarkerCommand implements Command {
    private final Animation animation;
    private final int frame;
    private final String name;
    private final Animation.Marker previous;

    public AddMarkerCommand(Animation animation, int frame, String name) {
        this.animation = animation;
        this.frame = Math.max(0, frame);
        this.name = name == null ? "Marker" : name;
        Animation.Marker prev = null;
        if (animation != null) {
            for (Animation.Marker m : animation.markers()) {
                if (m.frame == this.frame) { prev = new Animation.Marker(m.frame, m.name); break; }
            }
        }
        this.previous = prev;
    }

    @Override public void execute() { if (animation != null) animation.addMarker(frame, name); }
    @Override public void undo() {
        if (animation == null) return;
        animation.removeMarker(frame);
        if (previous != null) animation.addMarker(previous.frame, previous.name);
    }
    @Override public String name() { return "Add Marker"; }
}
