package com.threedjava.mesh;

import java.util.HashSet;
import java.util.Set;

/** S39.3a: extracted selection operations (no behavior change). */
public final class MeshSelectionOps {
    private MeshSelectionOps() {}

    public static void growSelection(Mesh mesh) {
        mesh.rebuild();
        Set<Integer> vsel = new HashSet<>();
        for (Vertex v : mesh.vertices()) if (v.selected) vsel.add(v.id);
        Set<Integer> add = new HashSet<>();
        for (Edge e : mesh.edges()) {
            if (vsel.contains(e.a)) add.add(e.b);
            if (vsel.contains(e.b)) add.add(e.a);
        }
        for (int id : add) mesh.vertex(id).selected = true;
        for (Edge e : mesh.edges()) if (mesh.vertex(e.a).selected && mesh.vertex(e.b).selected) e.selected = true;
        for (Face f : mesh.faces()) { boolean all=true; for (int vid:f.verts) if(!mesh.vertex(vid).selected){all=false;break;} if(all) f.selected=true; }
    }

    public static void shrinkSelection(Mesh mesh) {
        mesh.rebuild();
        Set<Integer> vsel = new HashSet<>();
        for (Vertex v : mesh.vertices()) if (v.selected) vsel.add(v.id);
        Set<Integer> boundary = new HashSet<>();
        for (Edge e : mesh.edges()) {
            boolean as = vsel.contains(e.a), bs = vsel.contains(e.b);
            if (as && !bs) boundary.add(e.a);
            if (bs && !as) boundary.add(e.b);
        }
        if (boundary.isEmpty()) {
            boolean any=false; for (Vertex v:mesh.vertices()) if(v.selected){any=true;break;}
            if (any) for (Vertex v:mesh.vertices()) v.selected=false;
        } else {
            for (int id : boundary) mesh.vertex(id).selected = false;
        }
        for (Edge e : mesh.edges()) e.selected = mesh.vertex(e.a).selected && mesh.vertex(e.b).selected;
        for (Face f : mesh.faces()) { boolean all=true; for (int vid:f.verts) if(!mesh.vertex(vid).selected){all=false;break;} f.selected = all; }
    }

    public static void selectLinked(Mesh mesh) {
        Set<Integer> selected = new HashSet<>();
        for (Vertex v : mesh.vertices()) if (v.selected) selected.add(v.id);
        if (selected.isEmpty()) {
            for (Face f : mesh.faces()) if (f.selected) { for (int vid : f.verts) selected.add(vid); break; }
        }
        if (selected.isEmpty()) return;
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Face f : mesh.faces()) {
                boolean touches = false;
                for (int vid : f.verts) if (selected.contains(vid)) { touches = true; break; }
                if (touches) {
                    for (int vid : f.verts) if (selected.add(vid)) changed = true;
                }
            }
        }
        for (Vertex v : mesh.vertices()) if (selected.contains(v.id)) v.selected = true;
        for (Face f : mesh.faces()) {
            boolean all = true; for (int vid : f.verts) if (!selected.contains(vid)) { all = false; break; }
            if (all) f.selected = true;
        }
        for (Edge e : mesh.edges()) if (selected.contains(e.a) && selected.contains(e.b)) e.selected = true;
    }
}
