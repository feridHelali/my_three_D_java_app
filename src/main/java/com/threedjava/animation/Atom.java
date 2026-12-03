package com.threedjava.animation;

import com.threedjava.math.Mat4;
import com.threedjava.math.Vec3;
import com.threedjava.mesh.PrimitiveFactory;
import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Simple atom: nucleus + **12 electrons** navigating (orbiting) around it. No shading requirement;
 * animation is keyframed/orbital. Builds scene objects + optional {@link Animation} keyframes.
 */
public final class Atom {

    public static final int ELECTRON_COUNT = 12;
    public static final int DEFAULT_FRAMES = Animation.DEFAULT_FRAME_COUNT; // 1200

    public final Vec3 center;
    public final double nucleusRadius;
    public final double orbitRadius;
    public final double electronRadius;

    public final SceneObject nucleus;
    public final List<SceneObject> electrons = new ArrayList<>();

    public Atom(Scene scene, Vec3 center, double nucleusRadius, double orbitRadius, double electronRadius, String name) {
        this.center = center; this.nucleusRadius = nucleusRadius; this.orbitRadius = orbitRadius; this.electronRadius = electronRadius;
        // nucleus
        nucleus = new SceneObject(scene.objects().size(), name + "_nucleus", PrimitiveFactory.uvSphere(nucleusRadius, 16, 8));
        nucleus.transform.position = center;
        scene.add(nucleus);
        // 12 electrons
        for (int i = 0; i < ELECTRON_COUNT; i++) {
            SceneObject e = new SceneObject(scene.objects().size(), name + "_e" + i, PrimitiveFactory.uvSphere(electronRadius, 8, 4));
            e.transform.position = orbitPosition(i, 0, center, orbitRadius);
            scene.add(e);
            electrons.add(e);
        }
    }

    /** Position of electron {@code i} at {@code frame} (0..1200); orbit in a tilted plane scaffold. */
    public Vec3 orbitPosition(int i, int frame, Vec3 c, double r) {
        int n = ELECTRON_COUNT;
        double phase = 2.0 * Math.PI * i / n;
        double angle = phase + 2.0 * Math.PI * frame / DEFAULT_FRAMES;
        // two rings of 6 for variety; tilt
        boolean upper = (i % 2) == 0;
        double tilt = upper ? 0.5 : -0.5;
        double x = c.x + r * Math.cos(angle);
        double y = c.y + r * Math.sin(angle);
        double z = c.z + tilt * Math.sin(angle);
        return new Vec3(x, y, z);
    }

    /** Advance electrons to {@code frame}. */
    public void applyFrame(int frame) {
        for (int i = 0; i < electrons.size(); i++) electrons.get(i).transform.position = orbitPosition(i, frame, center, orbitRadius);
    }

    /** Build keyframed animation for all electrons over 1200 frames. */
    public List<Animation> buildAnimations() {
        List<Animation> out = new ArrayList<>();
        for (int i = 0; i < electrons.size(); i++) {
            Animation a = new Animation(); // 1200
            SceneObject e = electrons.get(i);
            com.threedjava.scene.Transform t = e.transform.copy();
            // sample a few keyframes; linear sample fills
            a.insertKeyframe(0, withPos(t, orbitPosition(i, 0, center, orbitRadius)));
            a.insertKeyframe(DEFAULT_FRAMES / 4, withPos(t, orbitPosition(i, DEFAULT_FRAMES / 4, center, orbitRadius)));
            a.insertKeyframe(DEFAULT_FRAMES / 2, withPos(t, orbitPosition(i, DEFAULT_FRAMES / 2, center, orbitRadius)));
            a.insertKeyframe(3 * DEFAULT_FRAMES / 4, withPos(t, orbitPosition(i, 3 * DEFAULT_FRAMES / 4, center, orbitRadius)));
            a.insertKeyframe(DEFAULT_FRAMES, withPos(t, orbitPosition(i, DEFAULT_FRAMES, center, orbitRadius)));
            out.add(a);
        }
        return out;
    }

    private static com.threedjava.scene.Transform withPos(com.threedjava.scene.Transform t, Vec3 p) {
        com.threedjava.scene.Transform c = t.copy(); c.position = p; return c;
    }

    /** Convenience: build **two** simple atoms, 12 electrons each. */
    public static List<Atom> twoAtoms(Scene scene) {
        List<Atom> atoms = new ArrayList<>();
        atoms.add(new Atom(scene, new Vec3(-3, 0, 0), 0.8, 1.6, 0.2, "atomA"));
        atoms.add(new Atom(scene, new Vec3(3, 0, 0), 0.8, 1.6, 0.2, "atomB"));
        return atoms;
    }
}
