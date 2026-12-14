# Sprint 38 Status (rolling)

## Landed
- **S38.1 Transform precision/snap policy:** during modal transform drag, `Shift` = precision (0.1x) and `Ctrl` = snap toggle (inverts snap on/off). Viewport hints/overlay updated. (Policy replaces old Shift=snap-invert behavior.)
- **S38.2 Hierarchy UX polish (initial):** outliner drag-drop parenting (drop on object = reparent keep-world, drop on root clears parent; undoable). Empty-mesh objects marked `[Empty]` in outliner labels.
- **S38.3 Boolean coplanar policy (controlled):** tri-state point classification (`INSIDE/OUTSIDE/ON_SURFACE`) for boolean face classification. Explicit per-op coplanar policy: UNION keeps A on-surface (drops B on-surface duplicates); DIFFERENCE drops on-surface; INTERSECT keeps A on-surface only. Added touching-coplanar SelfTests. Safe-fail/fallback preserved.
- **S38.4 Hardening/docs (initial):** status/roadmap/docs updated; manual smoke checklist recorded.

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 470 passed / 0 failed).

## Manual smoke checklist (Win/Linux)
- [ ] G/R/S drag: `Shift` slows movement (precision), `Ctrl` toggles snap
- [ ] Confirm/cancel transform still works (LMB/Enter, RMB/Esc)
- [ ] Outliner drag object onto another => becomes child (world position preserved)
- [ ] Outliner drag child to root => parent cleared (world position preserved)
- [ ] Undo/redo reparent
- [ ] glTF import with nested nodes shows hierarchy/placeholders
- [ ] Boolean union/difference/intersect on overlapping cubes
- [ ] Boolean union on touching-coplanar cubes (no crash, sane result)

## Notes
- Boolean kernel remains conservative MVP (not full robust CSG). Coplanar policy is deterministic but simple.
- Drag-drop parenting is minimal (single-node drag). Needs manual smoke on Win/Linux.
