# Gap Analysis (planned / implemented / Blender not yet implemented)

Date: 2026-12-05 (post MCP control + scene generation pass)

## Implemented (current)
- **Core:** pure JDK 17, Swing UI, build.sh/run.sh, headless SelfTest.
- **Scene:** objects, outliner tree (hierarchy), selection, rename (F2), duplicate/delete/hide (H/Alt+H/Shift+H), join/separate, camera orbit/pan/zoom/frame, view presets (numpad 1/3/7/5, Ctrl variants) + ortho/perspective toggle.
- **Mesh/edit:** primitives, extrude/inset/subdivide/loop cut (slide)/merge/delete, bevel (prompt), bridge edge loops, knife plane + interactive knife (K, axis constraint), triangulate/flip/recalc normals, element selection (V/E/F), box select, Shift additive selection, transform G/R/S with axis/orientation/pivot, snap toggle.
- **Render:** wireframe/solid/edit modes, z-buffer, basic Lambert multi-light, shadows (basic PCF), smooth/flat, backface culling, material base color + texture (planar MVP), PNG frame/sequence export, MP4 via ffmpeg (bundled `tools/ffmpeg` lookup), render dialog.
- **Animation:** timeline 1200 frames, play/scrub/keyframe, per-object keyframe tracks, dope sheet (drag keys, multi-select/delete, double-click insert), graph editor lite (X/Y/Z curves), atom demo, solar system demo (procedural/real textures, orbits, bake to keyframes).
- **IO:** native scene save/load, OBJ/STL/glTF(.gltf/.glb) import (MVP), OBJ+MTL/STL export.
- **MCP:** stdio JSON-RPC + TCP mode (`--tcp`), app control mode (`./run.sh --mcp-tcp <port>`), tools for scene/mesh/material/texture/camera/animation/render/import-export, `new_scene`, `set_material`, `set_texture`, `animation_save/load`, `bake_solar_system`, `list_capabilities`.

## Planned but not fully implemented
- **S11:** full shadows/lighting controls, per-object materials/textures/shaders, UVs.
- **S30:** real UV editor/mapping, texture import in all paths, material inspector (PBR-ish).
- **S31:** full glTF (materials/textures/nodes/animations), .blend direct import, DAE/FBX/USD.
- **S32:** in-app MP4 encoder (pure Java) optional; audio/compositor not planned.
- **S29 gaps:** robust bevel/knife/boolean, CSG manifold robustness, constraints/snapping completeness.

## Blender features not yet implemented (major)
- **Modeling:** modifier stack (array/mirror/subsurf/bevel/boolean as modifiers), sculpt mode, retopo, geometry nodes.
- **UV/Materials:** UV unwrap/editor, node-based materials, PBR texture sets, baking.
- **Animation/Rigging:** armatures, skinning, NLA, full graph editor/dope sheet, constraints, drivers.
- **Rendering:** Cycles/EEVEE-class renderer, GPU, PBR, environment maps, denoise, compositing.
- **Simulation/VFX:** particles, physics, cloth, fluids, grease pencil.
- **Workflow:** multi-window/layouts, Python API/add-ons, full keymap parity, undo for every action.

## Priority next
1. [DONE MVP] Persist animation inside scene format (or unified project save/load in UI) — SceneIO now saves/loads anim tracks+keyframes+visibility; UI/MCP use it.
2. [DONE MVP] UVs + proper texture mapping/material inspector — per-vertex UVs, OBJ vt import, UV texture sampling fallback to planar, properties panel shows material/texture/shading.
3. glTF materials/nodes/multi-object + texture export/import completeness.
4. Knife/bevel/boolean robustness + modifier-style non-destructive workflow.
5. More Blender keymap parity (GG slide, I inset, Ctrl+R loop cut interactive, etc.).
