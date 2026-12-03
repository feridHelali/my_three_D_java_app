package com.threedjava.animation;

import com.threedjava.scene.Transform;

/** A keyframe at a frame number. */
public final class Keyframe {

    public int frame;
    public Transform transform;

    public Keyframe(int frame, Transform transform) {
        this.frame = frame;
        this.transform = transform.copy();
    }
}
