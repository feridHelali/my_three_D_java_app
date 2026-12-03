package com.threedjava.animation;

/** Playback clock. `advance(dtSeconds)`. */
public final class AnimationClock {

    public final Animation animation;
    public boolean playing = false;
    public boolean loop = true;
    public double frameAccumulator = 0.0;

    public AnimationClock(Animation animation) { this.animation = animation; }

    public void play() { playing = true; }
    public void pause() { playing = false; }
    public void toggle() { playing = !playing; }

    /** Advance; returns current frame. */
    public int advance(double dtSeconds) {
        if (!playing) return animation.currentFrame;
        frameAccumulator += dtSeconds * animation.fps;
        while (frameAccumulator >= 1.0) {
            frameAccumulator -= 1.0;
            int next = animation.currentFrame + 1;
            if (next > animation.frameCount) { if (loop) next = 0; else { next = animation.frameCount; playing = false; } }
            animation.currentFrame = next;
        }
        return animation.currentFrame;
    }

    public void scrub(int frame) { animation.setCurrentFrame(frame); }
}
