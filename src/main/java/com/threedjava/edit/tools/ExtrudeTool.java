package com.threedjava.edit.tools;

import com.threedjava.edit.Tool;

/** Extrude tool (scaffold; uses {@code MeshOps.extrudeFace}). */
public final class ExtrudeTool implements Tool {
    @Override public String id() { return "extrude"; }
    @Override public String name() { return "Extrude"; }
}
