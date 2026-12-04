package com.threedjava.rendering;

import com.threedjava.math.Vec3;

/** Lambert diffuse shader. */
public final class LambertShader implements Shader {
    @Override
    public Vec3 shade(Vec3 normal, Vec3 lightDir, Vec3 viewDir, Material material, Light light, double ambient) {
        Vec3 albedo = material == null ? Vec3.ONE : material.albedo;
        Vec3 lc = light == null ? Vec3.ONE : light.color.mul(light.intensity);
        return ShadingModel.lambert(normal, lightDir, lc, albedo, 1.0, ambient);
    }
}
