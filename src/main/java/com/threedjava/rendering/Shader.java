package com.threedjava.rendering;

import com.threedjava.math.Vec3;

/** Minimal shader abstraction (S11). */
public interface Shader {
    /** Returns lit RGB color (0..1). */
    Vec3 shade(Vec3 normal, Vec3 lightDir, Vec3 viewDir, Material material, Light light, double ambient);
}
