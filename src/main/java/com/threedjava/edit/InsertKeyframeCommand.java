package com.threedjava.edit;

import com.threedjava.animation.Animation;
import com.threedjava.scene.SceneObject;
import com.threedjava.scene.Transform;

/** Undoable keyframe insertion (replaces existing key at same object/frame). */
public final class InsertKeyframeCommand implements Command {

    private final Animation animation;
    private final String objectName;
    private final int frame;
    private final SceneObject sourceObject; // if non-null, capture "after" from this object at execute time
    private final Transform afterFixed;
    private Transform afterApplied;
    private final Transform before;
    private final boolean existed;

    private InsertKeyframeCommand(Animation animation, String objectName, int frame, SceneObject sourceObject, Transform afterFixed, Transform before, boolean existed) {
        this.animation = animation;
        this.objectName = objectName;
        this.frame = frame;
        this.sourceObject = sourceObject;
        this.afterFixed = afterFixed == null ? null : afterFixed.copy();
        this.before = before == null ? null : before.copy();
        this.existed = existed;
    }

    /** Capture previous key now; capture inserted transform from object at execute time. */
    public static InsertKeyframeCommand captureFromObject(Animation animation, SceneObject obj, int frame) {
        Transform prev = null;
        boolean had = false;
        if (animation != null && obj != null && obj.name != null) {
            java.util.List<com.threedjava.animation.Keyframe> track = animation.tracks().get(obj.name);
            if (track != null) {
                for (com.threedjava.animation.Keyframe k : track) {
                    if (k.frame == frame) { prev = k.transform.copy(); had = true; break; }
                }
            }
        }
        return new InsertKeyframeCommand(animation, obj == null ? null : obj.name, frame, obj, null, prev, had);
    }

    /** Capture previous key now and use a fixed transform as the inserted value. */
    public static InsertKeyframeCommand capture(Animation animation, String objectName, int frame, Transform after) {
        Transform prev = null;
        boolean had = false;
        if (animation != null && objectName != null) {
            java.util.List<com.threedjava.animation.Keyframe> track = animation.tracks().get(objectName);
            if (track != null) {
                for (com.threedjava.animation.Keyframe k : track) {
                    if (k.frame == frame) { prev = k.transform.copy(); had = true; break; }
                }
            }
        }
        return new InsertKeyframeCommand(animation, objectName, frame, null, after, prev, had);
    }

    @Override
    public void execute() {
        if (animation == null || objectName == null) return;
        Transform t = afterFixed != null ? afterFixed.copy()
                : (sourceObject != null ? sourceObject.transform.copy() : new Transform());
        afterApplied = t.copy();
        animation.insertKeyframe(objectName, frame, t);
    }

    @Override
    public void undo() {
        if (animation == null || objectName == null) return;
        animation.removeKeyframe(objectName, frame);
        if (existed && before != null) {
            animation.insertKeyframe(objectName, frame, before.copy());
        }
    }

    @Override
    public String name() { return "Insert Keyframe"; }
}
