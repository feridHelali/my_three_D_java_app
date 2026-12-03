package com.threedjava.scene;

import com.threedjava.math.Vec3;

/** 3D cursor (Blender-style): pivot/snapping origin. */
public final class Cursor3D {
    public Vec3 position = Vec3.ZERO;
    public void cursorToOrigin() { position = Vec3.ZERO; }
    public void cursorToSelection(Vec3 p) { position = p; }
    public void selectionToCursor(SceneObject obj) { obj.transform.position = position; }
}
