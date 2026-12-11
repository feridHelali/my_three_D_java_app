package com.threedjava.edit;

import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

/** Duplicate a scene object; undo removes the copy. */
public final class DuplicateObjectCommand implements Command {

    private final Scene scene;
    private final SceneObject source;
    private final com.threedjava.animation.Animation animation;
    private SceneObject created;
    private java.util.List<com.threedjava.animation.Keyframe> copiedTrack;

    public DuplicateObjectCommand(Scene scene, SceneObject source) {
        this(scene, source, null);
    }

    public DuplicateObjectCommand(Scene scene, SceneObject source, com.threedjava.animation.Animation animation) {
        this.scene = scene;
        this.source = source;
        this.animation = animation;
    }

    @Override public void execute() {
        created = scene.duplicate(source);
        if (created != null) {
            scene.clearSelection();
            created.selected = true;
            scene.setActive(created);
            if (animation != null && source != null) {
                java.util.List<com.threedjava.animation.Keyframe> srcTrack = animation.tracks().get(source.name);
                if (srcTrack != null && !srcTrack.isEmpty()) {
                    copiedTrack = new java.util.ArrayList<>();
                    for (com.threedjava.animation.Keyframe k : srcTrack) {
                        com.threedjava.animation.Keyframe nk = new com.threedjava.animation.Keyframe(k.frame, k.transform);
                        copiedTrack.add(nk);
                        animation.insertKeyframe(created.name, nk.frame, nk.transform);
                    }
                }
            }
        }
    }

    @Override public void undo() {
        if (created != null) {
            if (animation != null && copiedTrack != null) {
                java.util.List<com.threedjava.animation.Keyframe> t = animation.tracks().get(created.name);
                if (t != null) t.clear();
                animation.tracks().remove(created.name);
            }
            scene.remove(created);
        }
    }

    @Override public String name() { return "Duplicate " + (source == null ? "Object" : source.name); }

    public SceneObject created() { return created; }
}
