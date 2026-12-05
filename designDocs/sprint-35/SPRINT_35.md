# Sprint 35 — glTF Completeness

## Goal
Improve glTF/GLB interoperability for real scene round-trips.

## Current baseline (already landed)
- Import: `.gltf`/`.glb`, nodes/transforms, meshes/primitives, POSITION/indices, TEXCOORD_0, baseColorFactor/metallic/roughness, baseColorTexture (URI/data URI/bufferView). Imports as separate scene objects per node-mesh.
- Export: single object glTF/GLB and scene glTF/GLB with transforms, materials, UVs, baseColorTexture PNG export (or embedded data URI for GLB temp path).

## Scope
### 1. Node hierarchy / transforms
- Preserve parent-child hierarchy (SceneObject parent or hierarchy metadata).
- Option to keep local transforms instead of baking world transform into vertices.

### 2. Texture/material round-trip
- Export embedded images via bufferView/image (not only external PNG/data URI).
- Import/export texture wrap/sampler basics where representable.
- Preserve material name/alpha mode basics.

### 3. Animation
- Import/export glTF animations (translation/rotation/scale channels, sampler interpolation).
- Map to Animation per-object tracks.

### 4. Extras
- Cameras/lights (best-effort mapping).
- Morph targets / skins: detect and report unsupported; import skeleton/skin later sprint if needed.

## Validation / tests
- Round-trip: export scene -> import -> object count/names/materials/textures/UVs present.
- Manual: Blender/Craft-imported glTF sample with textures and animation.

## Risks
- Scene graph parenting not fully represented in current flat scene model.
- Animation interpolation differences (linear/step/cubic).
