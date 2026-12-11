package com.threedjava.edit;

import com.threedjava.animation.Animation;
import com.threedjava.animation.Keyframe;
import com.threedjava.scene.Transform;

import java.util.ArrayList;
import java.util.List;

/** Undoable keyframe deletion for an object track (and legacy track frame). */
public final class DeleteKeyframeCommand implements Command {

    private final Animation animation;
    private final String objectName; // may be null -> legacy-only delete by frame
    private final int frame;
    private final List<Keyframe> removedTrackKeys = new ArrayList<>();
    private final List<Keyframe> removedLegacyKeys = new ArrayList<>();

    public DeleteKeyframeCommand(Animation animation, String objectName, int frame) {
        this.animation = animation;
        this.objectName = objectName;
        this.frame = frame;
        if (animation != null) {
            if (objectName != null) {
                List<Keyframe> track = animation.tracks().get(objectName);
                if (track != null) {
                    for (Keyframe k : track) if (k.frame == frame) removedTrackKeys.add(new Keyframe(k.frame, k.transform.copy()));
                }
            }
            for (Keyframe k : animation.keyframes()) {
                if (k.frame == frame) removedLegacyKeys.add(new Keyframe(k.frame, k.transform.copy()));
            }
        }
    }

    @Override
    public void execute() {
        if (animation == null) return;
        if (objectName != null) animation.removeKeyframe(objectName, frame);
        else animation.removeKeyframe(frame);
    }

    @Override
    public void undo() {
        if (animation == null) return;
        for (Keyframe k : removedLegacyKeys) animation.insertKeyframe(k.frame, k.transform.copy());
        if (objectName != null) {
            for (Keyframe k : removedTrackKeys) animation.insertKeyframe(objectName, k.frame, k.transform.copy());
        }
    }

    @Override
    public String name() { return "Delete Keyframe"; }
}
