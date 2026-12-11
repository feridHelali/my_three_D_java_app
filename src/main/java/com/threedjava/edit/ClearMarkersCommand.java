package com.threedjava.edit;

import com.threedjava.animation.Animation;
import java.util.ArrayList;
import java.util.List;

/** Undoable clear-all-markers. */
public final class ClearMarkersCommand implements Command {
    private final Animation animation;
    private final List<Animation.Marker> previous = new ArrayList<>();

    public ClearMarkersCommand(Animation animation) {
        this.animation = animation;
        if (animation != null) {
            for (Animation.Marker m : animation.markers()) previous.add(new Animation.Marker(m.frame, m.name));
        }
    }

    @Override public void execute() { if (animation != null) animation.markers().clear(); }
    @Override public void undo() {
        if (animation == null) return;
        animation.markers().clear();
        for (Animation.Marker m : previous) animation.addMarker(m.frame, m.name);
    }
    @Override public String name() { return "Clear Markers"; }
}
