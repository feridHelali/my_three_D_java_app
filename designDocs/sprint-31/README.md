# Sprint 31 — Scene import formats (Blender + 3 standard/known)

## Goal
Import common scene/mesh formats.

## In
- **Blender `.blend`**: begin with practical import path (via Blender-exported glTF/OBJ bridge or minimal .blend reader) — document supported path; prefer robust `.blend`->glTF/OBJ guidance + direct importer where feasible.
- **glTF 2.0 (.gltf/.glb)** import (standard).
- **STL** import (standard, existing export complement).
- **OBJ** import improvements (existing) / confirm as standard.
- Import dialog/options (scale, axis, normals).
- Scene graph/material/texture hooks (integrates with S30).

## Notes
- Blender native `.blend` is complex; first milestone: reliable import of Blender-authored assets via glTF 2.0 and documented `.blend` workflow, plus direct parser spike if safe.

## Exit
- Import tests for glTF/STL/OBJ; Blender workflow documented; `./build.sh` green.
