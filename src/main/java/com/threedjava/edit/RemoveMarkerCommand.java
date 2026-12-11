package com.threedjava.edit;

import com.threedjava.animation.Animation;

/** Undoable marker removal at frame. */
public final class RemoveMarkerCommand implements Command {
    private final Animation animation;
    private final int frame;
    private final Animation.Marker previous;

    public RemoveMarkerCommand(Animation animation, int frame) {
        this.animation = animation;
        this.frame = Math.max(0, frame);
        Animation.Marker prev = null;
        if (animation != null) {
            for (Animation.Marker m : animation.markers()) {
                if (m.frame == this.frame) { prev = new Animation.Marker(m.frame, m.name); break; }
            }
        }
        this.previous = prev;
    }

    @Override public void execute() { if (animation != null) animation.removeMarker(frame); }
    @Override public void undo() { if (animation != null && previous != null) animation.addMarker(previous.frame, previous.name); }
    @Override public String name() { return "Remove Marker"; }
}
