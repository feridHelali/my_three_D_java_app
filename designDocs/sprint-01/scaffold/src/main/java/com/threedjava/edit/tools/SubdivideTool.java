package com.threedjava.edit.tools;

import com.threedjava.edit.Tool;

/** Subdivide tool (scaffold; uses {@code MeshOps.subdivideLinear}). */
public final class SubdivideTool implements Tool {
    @Override public String id() { return "subdivide"; }
    @Override public String name() { return "Subdivide"; }
}
