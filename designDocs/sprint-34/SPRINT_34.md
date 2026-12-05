# Sprint 34 — Robust Modeling / Modifiers

## Goal
Make mesh editing and modifiers robust enough for real modeling workflows (safe failures, no corrupted meshes).

## Current baseline (already landed)
- Modifiers: Mirror, Subdiv/Catmull-Clark, Array, Bevel, Triangulate, Solidify, Smooth(Laplacian), Weld, Displace, Decimate(MVP).
- SceneIO/MCP/UI: modifier persistence, add/manage/edit params, apply modifiers (undoable).
- Mesh ops: weld by distance, smooth vertices, shrink/fatten, decimate MVP, clean degenerate, knife post-weld cleanup.
- Guards: bevel/solidify input guards.

## Scope
### 1. Boolean CSG (MVP, safe)
- Union / Difference / Intersect between two selected objects.
- Triangle split + face classification (BSP or winding/ray parity MVP).
- Keep normals; UVs best-effort.
- If non-manifold/unsupported: do not mutate mesh, return clear error.

### 2. Knife/Bevel robustness
- Knife: handle coplanar/near-coplanar faces, dedupe intersection verts, remove zero-area faces.
- Bevel: edge bevel mode (not only face inset), clamp overlap, preserve winding.

### 3. Modifier stack UI
- Non-modal stack panel: enable/disable, reorder, edit params, apply, duplicate, delete.
- Live preview already exists via evaluated mesh; ensure param edits repaint.

### 4. Decimate quality
- Replace/augment MVP with QEM (quadric error metrics) collapse.
- Preserve boundaries; avoid non-manifold collapses.

## Validation / tests
- SelfTest: weld removes doubles, decimate reduces faces, cleanDegenerate removes bad faces, solidify produces manifold-ish closed shell for closed input.
- Manual: cube-sphere boolean, knife across n-gon, bevel on cube edge.

## Risks
- Boolean/knife topology correctness is the main risk; prefer safe-fail over corrupted geometry.
- Performance on large meshes; add guards/limits.

## Out of scope
- Full Blender modifier parity, ngons/kernel rewrite, simulation modifiers.
