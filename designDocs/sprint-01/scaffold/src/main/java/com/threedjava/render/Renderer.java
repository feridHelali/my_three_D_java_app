package com.threedjava.render;

import com.threedjava.scene.Scene;

import java.awt.Graphics2D;

/** Renders a scene to a {@link Graphics2D}. NO shading/shadows/materials/lights. */
public interface Renderer {
    void render(Scene scene, Viewport viewport, Graphics2D g);
}
