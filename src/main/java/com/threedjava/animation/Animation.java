package com.threedjava.animation;

import com.threedjava.math.Vec3;
import com.threedjava.scene.Transform;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Blender-style animation. **1200-frame timeline default.** Keyframed transforms; linear sample.
 */
public final class Animation {

    /** Default timeline length in frames. */
    public static final int DEFAULT_FRAME_COUNT = 1200;
    public static final int DEFAULT_FPS = 24;

    public int frameCount = DEFAULT_FRAME_COUNT;
    public int fps = DEFAULT_FPS;
    public int currentFrame = 0;

    private final List<Keyframe> keyframes = new ArrayList<>();

    public void insertKeyframe(int frame, Transform transform) {
        keyframes.removeIf(k -> k.frame == frame);
        keyframes.add(new Keyframe(frame, transform));
        keyframes.sort(Comparator.comparingInt(k -> k.frame));
    }

    public List<Keyframe> keyframes() { return keyframes; }

    /** Sample interpolated transform at {@code frame} (linear between keyframes; clamped ends). */
    public Transform sample(int frame) {
        if (keyframes.isEmpty()) return new Transform();
        if (keyframes.size() == 1) return keyframes.get(0).transform.copy();
        if (frame <= keyframes.get(0).frame) return keyframes.get(0).transform.copy();
        if (frame >= keyframes.get(keyframes.size() - 1).frame) return keyframes.get(keyframes.size() - 1).transform.copy();
        // find surrounding
        for (int i = 0; i + 1 < keyframes.size(); i++) {
            Keyframe a = keyframes.get(i), b = keyframes.get(i + 1);
            if (frame >= a.frame && frame <= b.frame) {
                double t = b.frame == a.frame ? 0 : (double) (frame - a.frame) / (b.frame - a.frame);
                Transform out = new Transform();
                out.position = a.transform.position.lerp(b.transform.position, t);
                out.rotation = a.transform.rotation.lerp(b.transform.rotation, t);
                out.scale = a.transform.scale.lerp(b.transform.scale, t);
                return out;
            }
        }
        return keyframes.get(keyframes.size() - 1).transform.copy();
    }

    public void setCurrentFrame(int frame) { this.currentFrame = Math.max(0, Math.min(frameCount, frame)); }
    public Transform sampleCurrent() { return sample(currentFrame); }

    /** Apply sampled transform at {@code frame} to a scene object. */
    public void applyTo(com.threedjava.scene.SceneObject obj, int frame) {
        if (obj == null) return;
        obj.transform.copyFrom(sample(frame));
    }

    public void applyCurrentTo(com.threedjava.scene.SceneObject obj) { applyTo(obj, currentFrame); }

    /** total seconds. */
    public double durationSeconds() { return frameCount / (double) fps; }
}
