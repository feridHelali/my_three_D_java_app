package com.threedjava.rendering;

import com.threedjava.math.Vec3;

/** Shading. Sprint 11. Lambert + Blinn-Phong/PBR-lite. No external shader lib. */
public final class ShadingModel {

    private ShadingModel() { }

    /** Lambert diffuse + ambient. */
    public static Vec3 lambert(Vec3 normal, Vec3 lightDir, Vec3 lightColor, Vec3 albedo, double intensity, double ambient) {
        Vec3 n = normal.normalized(); Vec3 l = lightDir.normalized().neg();
        double ndotl = Math.max(0.0, n.dot(l));
        Vec3 diffuse = albedo.mul(lightColor).mul(ndotl * intensity);
        return diffuse.add(albedo.mul(ambient)).clamp(0, 1);
    }

    /** Blinn-Phong diffuse + specular. */
    public static Vec3 blinnPhong(Vec3 normal, Vec3 lightDir, Vec3 viewDir, Vec3 lightColor, Vec3 albedo, double intensity, double shininess) {
        Vec3 n = normal.normalized(); Vec3 l = lightDir.normalized().neg(); Vec3 v = viewDir.normalized();
        double ndotl = Math.max(0.0, n.dot(l));
        Vec3 diffuse = albedo.mul(lightColor).mul(ndotl * intensity);
        Vec3 h = l.add(v).normalized();
        double spec = Math.pow(Math.max(0.0, n.dot(h)), shininess);
        return diffuse.add(lightColor.mul(spec)).clamp(0, 1);
    }
}
