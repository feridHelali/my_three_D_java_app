package com.threedjava.render;

import java.awt.Color;

/** Wireframe render options. No shading/shadows. */
public final class RenderStyle {

    public boolean flatFill = false;      // optional UNLIT flat fill; never shadows
    public boolean smoothShading = true;  // smooth (vertex normals) vs flat (face normal)
    public boolean backfaceCulling = false; // hide backfaces in solid mode
    public boolean shadows = false;         // simple shadow map (S11)
    public boolean grid = true;
    public boolean axes = true;
    public boolean vertices = true;
    public boolean antialias = true;
    public boolean showOrigins = false;
    public boolean show3dCursor = true;
    public boolean showNormals = false;
    public boolean faceOrientation = false;

    public enum SolidWireOverlay { OFF, LIGHT, DARK, SELECTED_ONLY }
    public SolidWireOverlay solidWireOverlay = SolidWireOverlay.OFF; // Blender-like solid default

    public Color background = new Color(0x30, 0x30, 0x30);   // Blender-ish dark
    public Color edge = new Color(0xD0, 0xD0, 0xD0);
    public Color edgeSelected = new Color(0xFF, 0x9E, 0x3D); // orange
    public Color objectSelected = new Color(0xFF, 0xA0, 0x40);
    public Color boundaryEdge = new Color(0x80, 0x80, 0x80);
    public Color vertexColor = new Color(0xFF, 0xFF, 0xFF);
    public Color vertexSelected = new Color(0xFF, 0x9E, 0x3D);
    public Color gridColor = new Color(0x55, 0x55, 0x55);
    public Color gridMajor = new Color(0x70, 0x70, 0x70);
    public Color flatFillColor = new Color(0x8A, 0x8A, 0x8A); // unlit

    public int gridLines = 10;            // cells from -N..N
    public double gridStep = 1.0;

    // Blender RGB axes
    public Color axisX = new Color(0xE0, 0x3A, 0x3A);
    public Color axisY = new Color(0x5F, 0xCF, 0x5F);
    public Color axisZ = new Color(0x3A, 0x6F, 0xE0);
}
