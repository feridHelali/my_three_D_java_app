package com.threedjava.rendering;

import com.threedjava.math.Vec3;

/** Surface material. Sprint 11. */
public final class Material {

    public Vec3 albedo = Vec3.ONE;      // base color rgb 0..1
    public double metallic = 0.0;       // 0..1
    public double roughness = 0.5;      // 0..1
    public double emissive = 0.0;
    public boolean shadeless = false;   // unlit
    public boolean castShadows = true;
    public boolean receiveShadows = true;
    public String texturePath;
    public transient java.awt.image.BufferedImage texture;

    public Material() { }
    public Material(Vec3 albedo) { this.albedo = albedo; }
}
