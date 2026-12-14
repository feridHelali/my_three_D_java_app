package com.threedjava.edit;

import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

/** Duplicate a scene object (and children hierarchy); undo removes copies. */
public final class DuplicateObjectCommand implements Command {

    private final Scene scene;
    private final SceneObject source;
    private final com.threedjava.animation.Animation animation;
    private SceneObject created;
    private final java.util.List<SceneObject> createdAll = new java.util.ArrayList<>();
    private final java.util.Map<String, java.util.List<com.threedjava.animation.Keyframe>> copiedTracks = new java.util.HashMap<>();

    public DuplicateObjectCommand(Scene scene, SceneObject source) {
        this(scene, source, null);
    }

    public DuplicateObjectCommand(Scene scene, SceneObject source, com.threedjava.animation.Animation animation) {
        this.scene = scene;
        this.source = source;
        this.animation = animation;
    }

    @Override public void execute() {
        createdAll.clear();
        copiedTracks.clear();
        created = duplicateRecursive(source, source == null ? null : source.parent);
        if (created != null) {
            scene.clearSelection();
            created.selected = true;
            scene.setActive(created);
        }
    }

    private SceneObject duplicateRecursive(SceneObject src, SceneObject parent) {
        if (src == null) return null;
        SceneObject copy = scene.duplicate(src);
        if (copy == null) return null;
        copy.setParent(parent, false);
        createdAll.add(copy);
        copyTrack(src, copy);
        // Duplicate children (snapshot: scene.duplicate adds copies to scene, not to src.children)
        for (SceneObject child : new java.util.ArrayList<>(src.children)) {
            duplicateRecursive(child, copy);
        }
        return copy;
    }

    private void copyTrack(SceneObject src, SceneObject copy) {
        if (animation == null || src == null || copy == null) return;
        java.util.List<com.threedjava.animation.Keyframe> srcTrack = animation.tracks().get(src.name);
        if (srcTrack == null || srcTrack.isEmpty()) return;
        java.util.List<com.threedjava.animation.Keyframe> copiedTrack = new java.util.ArrayList<>();
        for (com.threedjava.animation.Keyframe k : srcTrack) {
            com.threedjava.animation.Keyframe nk = new com.threedjava.animation.Keyframe(k.frame, k.transform);
            copiedTrack.add(nk);
            animation.insertKeyframe(copy.name, nk.frame, nk.transform);
        }
        copiedTracks.put(copy.name, copiedTrack);
    }

    @Override public void undo() {
        if (animation != null) {
            for (String name : copiedTracks.keySet()) {
                java.util.List<com.threedjava.animation.Keyframe> t = animation.tracks().get(name);
                if (t != null) t.clear();
                animation.tracks().remove(name);
            }
        }
        // remove children first to avoid odd detach side effects
        for (int i = createdAll.size() - 1; i >= 0; i--) scene.remove(createdAll.get(i));
        createdAll.clear();
        created = null;
        copiedTracks.clear();
    }

    @Override public String name() { return "Duplicate " + (source == null ? "Object" : source.name); }

    public SceneObject created() { return created; }
}
