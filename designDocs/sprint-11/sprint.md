# Sprint 11 — Sprint Plan

- **Sprint ID:** `S11`
- **Name:** Rendering (lights / shaders / shadows)
- **Scope change.** previously “no shading/shadows”; now optional render layer. 
- **Depends on:** S01–S10 complete (don't forget current sub-sprints).

## Goal

> Add optional rendering: lights, shaders, shadows. Separate `com.threedjava.rendering` layer;
> mesh core untouched. Pure JDK 17.

## Committed

| ID | Story | Pts |
|----|-------|-----|
| S11-01 | `Light` (point/directional/ambient/spot) + `Material`. | 5 |
| S11-02 | Shading model scaffold (Lambert + Blinn-Phong/PBR-lite). | 5 |
| S11-03 | Software rasterizer scaffold (z-buffer) OR retain wireframe + optional shaded pass. | 5 |
| S11-04 | Shadows scaffold (shadow map / basic). | 5 |
| S11-05 | Shader abstraction (GLSL-style source + software fallback). | 3 |
| S11-06 | Keep mesh editor wireframe mode; rendering optional. | 2 |

**Total:** 25 pts. 

## Prereq

**Complete current sub-sprints first.** 

## Out

External GPU/OpenGL/Vulkan; full professional renderer. 
