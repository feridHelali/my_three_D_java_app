package com.threedjava.render;

/** 3 render modes. **WIREFRAME**, **SOLID**, **EDIT**. */
public enum RenderMode {

    /** Wireframe edges only. */
    WIREFRAME,
    /** Solid (flat-filled; unlit by default, optional shading in Sprint 11). */
    SOLID,
    /** Edit mode: wireframe + element markers (vertex/edge/face/hole) + selection. */
    EDIT;

    public String label() { return switch (this) { case WIREFRAME -> "Wireframe"; case SOLID -> "Solid"; case EDIT -> "Edit"; }; }
}
