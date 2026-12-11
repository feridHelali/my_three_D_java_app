package com.threedjava.edit;

import com.threedjava.animation.Animation;

/** Undoable marker rename. */
public final class RenameMarkerCommand implements Command {
    private final Animation animation;
    private final int frame;
    private final String newName;
    private final String oldName;
    private final boolean existed;

    public RenameMarkerCommand(Animation animation, int frame, String newName) {
        this.animation = animation;
        this.frame = Math.max(0, frame);
        this.newName = newName == null ? "Marker" : newName;
        String old = null; boolean ex = false;
        if (animation != null) {
            for (Animation.Marker m : animation.markers()) {
                if (m.frame == this.frame) { old = m.name; ex = true; break; }
            }
        }
        this.oldName = old;
        this.existed = ex;
    }

    @Override public void execute() {
        if (animation == null || !existed) return;
        for (Animation.Marker m : animation.markers()) { if (m.frame == frame) { m.name = newName; break; } }
    }
    @Override public void undo() {
        if (animation == null || !existed) return;
        for (Animation.Marker m : animation.markers()) { if (m.frame == frame) { m.name = oldName; break; } }
    }
    @Override public String name() { return "Rename Marker"; }
}
