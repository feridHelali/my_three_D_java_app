package com.threedjava.edit;

import com.threedjava.animation.Animation;
import com.threedjava.animation.Keyframe;
import com.threedjava.scene.Transform;

import java.util.List;

/** Undoable move of a keyframe within a track. */
public final class MoveKeyframeCommand implements Command {
    private final Animation animation;
    private final String track;
    private final int fromFrame;
    private final int toFrame;
    private final Transform transform;
    private final boolean hadFrom;
    private final Transform replacedTo;
    private final boolean hadTo;

    public MoveKeyframeCommand(Animation animation, String track, int fromFrame, int toFrame) {
        this.animation = animation;
        this.track = track;
        this.fromFrame = fromFrame;
        this.toFrame = toFrame;
        Transform t = null; boolean hadF = false;
        Transform rt = null; boolean hadT = false;
        if (animation != null && track != null) {
            List<Keyframe> list = animation.tracks().get(track);
            if (list != null) {
                for (Keyframe k : list) {
                    if (k.frame == fromFrame) { t = k.transform.copy(); hadF = true; }
                    if (k.frame == toFrame) { rt = k.transform.copy(); hadT = true; }
                }
            }
        }
        this.transform = t;
        this.hadFrom = hadF;
        this.replacedTo = rt;
        this.hadTo = hadT;
    }

    @Override public void execute() {
        if (animation == null || track == null || !hadFrom || fromFrame == toFrame) return;
        // do not overwrite an existing different key
        List<Keyframe> list = animation.tracks().get(track);
        if (list == null) return;
        for (Keyframe k : list) if (k.frame == toFrame) return;
        animation.removeKeyframe(track, fromFrame);
        animation.insertKeyframe(track, toFrame, transform.copy());
    }

    @Override public void undo() {
        if (animation == null || track == null || !hadFrom || fromFrame == toFrame) return;
        List<Keyframe> list = animation.tracks().get(track);
        if (list == null) return;
        // remove moved key
        animation.removeKeyframe(track, toFrame);
        // restore original
        animation.insertKeyframe(track, fromFrame, transform.copy());
        // restore replaced if any (shouldn't happen given execute guard, but safe)
        if (hadTo && replacedTo != null) animation.insertKeyframe(track, toFrame, replacedTo.copy());
    }

    @Override public String name() { return "Move Keyframe"; }
}
