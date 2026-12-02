package com.threedjava.edit.tools;

import com.threedjava.edit.Tool;

/** Inset tool (scaffold; uses {@code MeshOps.insetFace}). */
public final class InsetTool implements Tool {
    @Override public String id() { return "inset"; }
    @Override public String name() { return "Inset"; }
}
