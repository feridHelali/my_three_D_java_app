# Sprint 4 — Robust Modeling / Modifiers (planned)

## Status
Planned (substantial). Small safe slices already landed on master.

## Landed (micro-slices)
- Solidify / Smooth / Weld / Displace / Decimate modifiers + SceneIO + MCP + param editor.
- Mesh ops: weld by distance, smooth vertices, shrink/fatten, decimate MVP, clean degenerate.
- Robustness: bevel/solidify input guards, knife cut post-weld cleanup.

## Remaining (needs dedicated implementation)
1. **Boolean CSG (real)**
   - Target: union/difference/intersect on closed manifold meshes.
   - Approach: BSP-tree or triangle-split + classification; preserve normals/UVs where possible.
   - Acceptance: cube±sphere/cylinder cases; no crash on non-manifold input (report error).
2. **Knife/Bevel topology robustness**
   - Knife: handle coplanar faces, multiple cuts, avoid duplicate verts/zero-area faces.
   - Bevel: support edge bevel (not only face inset MVP), clamp overlaps, preserve winding.
3. **Modifier stack UI**
   - Non-modal stack panel (list, enable, reorder drag, per-param controls, apply/delete).
4. **Decimate quality**
   - Quadric error metrics (QEM) replacement for shortest-edge MVP; preserve boundaries/UV seams.
5. **Validation**
   - Add SelfTest cases for weld/decimate/clean/solidify/boolean invariants.

## Risks
- Boolean/knife are topology-heavy; MVP must fail safely (no corrupted mesh).
- Performance: keep O(n log n) where possible; guard large meshes.

## Suggested order
1. Validation + cleanup invariants
2. Boolean MVP (union/intersect/difference) with safe failure
3. Knife robustness
4. Bevel edge mode
5. Modifier stack UI
6. Decimate QEM
