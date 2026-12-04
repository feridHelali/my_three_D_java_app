package com.threedjava.demo;

import com.threedjava.math.Vec3;
import com.threedjava.mesh.MeshOps;
import com.threedjava.mesh.PrimitiveFactory;
import com.threedjava.scene.Scene;
import com.threedjava.scene.SceneObject;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Solar system demo: sun + planets + moon, textures/materials, orbit lines, animation keyframes. */
public final class SolarSystemDemo {

    public static final class Body {
        public final String name;
        public final double radius;
        public final double orbitRadius;
        public final double orbitDays; // period
        public final Color color;
        public final Color color2;
        public SceneObject object;
        public Body(String name, double radius, double orbitRadius, double orbitDays, Color color, Color color2) {
            this.name=name; this.radius=radius; this.orbitRadius=orbitRadius; this.orbitDays=orbitDays; this.color=color; this.color2=color2;
        }
    }

    private SolarSystemDemo() {}

    public static List<Body> create(Scene scene, int frames, boolean includeOrbits) {
        scene.clear();
        List<Body> bodies = new ArrayList<>();
        bodies.add(new Body("Sun", 2.2, 0.0, 1.0, new Color(255, 200, 40), new Color(255, 120, 20)));
        bodies.add(new Body("Mercury", 0.25, 3.5, 88, new Color(170,170,170), new Color(110,110,110)));
        bodies.add(new Body("Venus", 0.45, 5.0, 225, new Color(230,200,120), new Color(180,150,80)));
        bodies.add(new Body("Earth", 0.5, 6.8, 365, new Color(60,100,220), new Color(60,160,70)));
        bodies.add(new Body("Mars", 0.35, 8.5, 687, new Color(210,90,60), new Color(140,60,40)));
        bodies.add(new Body("Jupiter", 1.1, 11.5, 4333, new Color(210,170,130), new Color(170,130,90)));
        bodies.add(new Body("Saturn", 0.95, 14.5, 10759, new Color(220,200,140), new Color(180,160,110)));
        bodies.add(new Body("Moon", 0.14, 1.0, 27, new Color(200,200,200), new Color(140,140,140))); // orbits earth

        for (Body b : bodies) {
            SceneObject o = scene.addMesh(b.name, PrimitiveFactory.uvSphere(b.radius, 24, 16));
            b.object = o;
            o.material.albedo = new Vec3(b.color.getRed()/255.0, b.color.getGreen()/255.0, b.color.getBlue()/255.0);
            o.material.texture = makeTexture(b.name, b.color, b.color2);
            // save texture to assets/textures for reuse
            try {
                Path dir = Path.of("assets", "textures");
                java.nio.file.Files.createDirectories(dir);
                File f = dir.resolve(slug(b.name) + ".png").toFile();
                ImageIO.write(o.material.texture, "png", f);
                o.material.texturePath = f.getPath();
            } catch (Exception ignored) {}
        }

        // Saturn ring
        Body saturn = null; for (Body b : bodies) if ("Saturn".equals(b.name)) saturn = b;
        if (saturn != null) {
            SceneObject ring = scene.addMesh("Saturn_Ring", saturnRing(1.4, 2.2, 96));
            ring.material.albedo = new Vec3(0.80, 0.74, 0.58);
            Body ringBody = new Body("Saturn_Ring", 0, -1, 1, new Color(200,190,150), new Color(180,170,130));
            ringBody.object = ring;
            bodies.add(ringBody);
        }

        if (includeOrbits) {
            for (Body b : bodies) {
                if (b.orbitRadius <= 0 || "Moon".equals(b.name)) continue;
                scene.addMesh(b.name + "_Orbit", orbitRing(b.orbitRadius, 128));
            }
            // moon orbit ring around earth position is dynamic; add a reference ring at origin small
            scene.addMesh("Moon_Orbit", orbitRing(bodies.get(7).orbitRadius, 64));
        }

        // initial positions
        applyFrame(bodies, 0, frames);
        return bodies;
    }

    public static void applyFrame(List<Body> bodies, int frame, int totalFrames) {
        Body earth = null;
        Body saturn = null;
        for (Body b : bodies) if ("Earth".equals(b.name)) earth = b; else if ("Saturn".equals(b.name)) saturn = b;
        for (Body b : bodies) {
            if (b.object == null) continue;
            double t = (totalFrames <= 0) ? 0 : (double) frame / (double) totalFrames;
            if ("Saturn_Ring".equals(b.name)) {
                if (saturn != null && saturn.object != null) b.object.transform.position = saturn.object.transform.position;
                b.object.transform.rotation = new Vec3(20, 0, 0);
                continue;
            }
            // self-rotation (spin)
            double spin = (t * 360.0 * (b.orbitRadius <= 0 ? 2.0 : Math.max(1.0, 365.0 / Math.max(1.0,b.orbitDays)) )) % 360.0;
            b.object.transform.rotation = new Vec3(b.object.transform.rotation.x, spin, b.object.transform.rotation.z);
            if (b.orbitRadius <= 0) { b.object.transform.position = new Vec3(0,0,0); continue; }
            double angle = t * 2 * Math.PI * (365.0 / b.orbitDays); // normalized to earth year over full timeline
            double x = Math.cos(angle) * b.orbitRadius;
            double z = Math.sin(angle) * b.orbitRadius;
            if ("Moon".equals(b.name) && earth != null) {
                // moon around earth
                double ma = t * 2 * Math.PI * (365.0 / 27.0);
                x = earth.object.transform.position.x + Math.cos(ma) * b.orbitRadius;
                z = earth.object.transform.position.z + Math.sin(ma) * b.orbitRadius;
            }
            b.object.transform.position = new Vec3(x, 0, z);
        }
    }

    private static com.threedjava.mesh.Mesh orbitRing(double radius, int segments) {
        // thin ring (line-like) as flat ribbon
        com.threedjava.mesh.Mesh m = new com.threedjava.mesh.Mesh();
        double w = Math.max(0.01, radius * 0.005);
        for (int i = 0; i < segments; i++) {
            double a0 = 2 * Math.PI * i / segments;
            double a1 = 2 * Math.PI * (i + 1) / segments;
            double c0=Math.cos(a0), s0=Math.sin(a0), c1=Math.cos(a1), s1=Math.sin(a1);
            int v0 = m.addVertex(c0*(radius-w), 0, s0*(radius-w));
            int v1 = m.addVertex(c1*(radius-w), 0, s1*(radius-w));
            int v2 = m.addVertex(c1*(radius+w), 0, s1*(radius+w));
            int v3 = m.addVertex(c0*(radius+w), 0, s0*(radius+w));
            m.addFace(v0,v1,v2,v3);
        }
        m.rebuild();
        return m;
    }

    private static com.threedjava.mesh.Mesh saturnRing(double inner, double outer, int segments) {
        com.threedjava.mesh.Mesh m = new com.threedjava.mesh.Mesh();
        for (int i = 0; i < segments; i++) {
            double a0 = 2 * Math.PI * i / segments;
            double a1 = 2 * Math.PI * (i + 1) / segments;
            double c0=Math.cos(a0), s0=Math.sin(a0), c1=Math.cos(a1), s1=Math.sin(a1);
            int v0 = m.addVertex(c0*inner, 0, s0*inner);
            int v1 = m.addVertex(c1*inner, 0, s1*inner);
            int v2 = m.addVertex(c1*outer, 0, s1*outer);
            int v3 = m.addVertex(c0*outer, 0, s0*outer);
            m.addFace(v0,v1,v2,v3);
            m.addFace(v0,v3,v2,v1); // double sided
        }
        m.rebuild();
        return m;
    }

    private static BufferedImage makeTexture(String name, Color c1, Color c2) {
        // try assets/textures/<name>.png|jpg
        for (String ext : new String[]{".png", ".jpg", ".jpeg"}) {
            try {
                File f = Path.of("assets","textures", slug(name) + ext).toFile();
                if (f.exists()) {
                    BufferedImage img = ImageIO.read(f);
                    if (img != null) return img;
                }
            } catch (Exception ignored) {}
        }
        int w=256,h=128;
        BufferedImage img = new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        for (int y=0;y<h;y++) {
            float t = (float)y/(float)(h-1);
            int r = (int)(c1.getRed()*(1-t) + c2.getRed()*t);
            int gr = (int)(c1.getGreen()*(1-t) + c2.getGreen()*t);
            int b = (int)(c1.getBlue()*(1-t) + c2.getBlue()*t);
            g.setColor(new Color(clamp(r),clamp(gr),clamp(b)));
            g.drawLine(0,y,w,y);
        }
        // some bands/noise for "texture"
        g.setColor(new Color(c2.getRed(), c2.getGreen(), c2.getBlue(), 60));
        for (int i=0;i<12;i++) {
            int y = (i*h)/12;
            g.fillRect(0,y,w,Math.max(2,h/24));
        }
        if ("Earth".equals(name)) {
            g.setColor(new Color(40,140,60,180));
            g.fillOval(30,30,60,35); g.fillOval(140,50,70,30); g.fillOval(90,70,40,25);
        } else if ("Jupiter".equals(name)) {
            g.setColor(new Color(160,110,70,120));
            for(int i=0;i<8;i++) g.fillRect(0,i*h/8,w,h/16);
        } else if ("Saturn".equals(name)) {
            g.setColor(new Color(180,150,90,120));
            for(int i=0;i<7;i++) g.fillRect(0,i*h/7,w,h/14);
        }
        g.dispose();
        return img;
    }

    private static String slug(String s){ return s.toLowerCase().replaceAll("[^a-z0-9]+","_"); }
    private static int clamp(int v){ return Math.max(0, Math.min(255,v)); }
}
