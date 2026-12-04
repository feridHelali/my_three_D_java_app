# Gap Analysis (planned / implemented / Blender not yet implemented)

Date: 2026-03 (Sprint 33 MVP)

## Implemented (current)
- **Core:** pure JDK 17, Swing UI, build.sh/run.sh, headless SelfTest (290+).
- **Scene:** objects, outliner tree, selection, duplicate/delete/join/separate, camera orbit/pan/zoom/frame.
- **Mesh/edit:** primitives, extrude/inset/subdivide/loop cut/merge/delete, bevel basic, triangulate/flip/recalc normals, element selection (V/E/F), box select, transform G/R/S with axis/orientation/pivot.
- **Render:** wireframe/solid/edit modes, z-buffer, basic Lambert multi-light, shadows (basic PCF), smooth/flat, backface culling, material base color + texture (planar MVP), PNG frame/sequence export, MP4 via ffmpeg.
- **Animation:** timeline 1200 frames, play/scrub/keyframe (single-track), atom demo, solar system demo (frame callback).
- **IO:** native scene save/load, OBJ/STL/glTF(.gltf/.glb) import, OBJ+MTL/STL export.
- **MCP:** stdio JSON-RPC server with scene/mesh/io/render/animation tools; solar system + capabilities tools.

## Planned but not fully implemented
- **S11:** full shadows/lighting controls, per-object materials/textures/shaders, UVs.
- **S30:** real UV editor/mapping, texture import in all paths, material inspector (PBR-ish).
- **S31:** full glTF (materials/textures/nodes/animations), .blend direct import, DAE/FBX/USD.
- **S32:** in-app MP4 encoder (pure Java) optional, render progress per frame in UI done, audio/compositor not planned.
- **S29 gaps:** robust bevel/knife/boolean, CSG manifold robustness, constraints/snapping completeness.

## Blender features not yet implemented (major)
- **Modeling:** modifier stack (array/mirror/subsurf/bevel/boolean as modifiers), knife tool, sculpt mode, retopo, geometry nodes.
- **UV/Materials:** UV unwrap/editor, node-based materials, PBR texture sets, baking.
- **Animation/Rigging:** armatures, skinning, NLA, graph editor/dope sheet full, constraints, drivers.
- **Rendering:** Cycles/EEVEE-class renderer, GPU, PBR, environment maps, denoise, compositing.
- **Simulation/VFX:** particles, physics, cloth, fluids, grease pencil.
- **Workflow:** multi-window/layouts, Python API/add-ons, full keymap parity, undo for every action.

## Priority next
1. S33 solar system: real textures, per-object animation tracks, orbits/labels/camera.
2. S30 UVs + proper texture mapping.
3. S31 glTF materials/nodes/multi-object.
4. S29 knife/bevel/boolean robustness.
