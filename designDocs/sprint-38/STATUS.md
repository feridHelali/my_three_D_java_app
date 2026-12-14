# Sprint 38 Status (rolling)

## Planned
- S38.4 Hardening/docs

## Landed
- **S38.1 Transform precision/snap policy:** during modal transform drag, `Shift` = precision (0.1x) and `Ctrl` = snap toggle (inverts snap on/off). Viewport hints/overlay updated. (Policy replaces old Shift=snap-invert behavior.)
- **S38.2 Hierarchy UX polish (initial):** outliner drag-drop parenting (drop on object = reparent keep-world, drop on root clears parent; undoable). Empty-mesh objects marked `[Empty]` in outliner labels.
- **S38.3 Boolean coplanar policy (controlled):** tri-state point classification (`INSIDE/OUTSIDE/ON_SURFACE`) for boolean face classification. Explicit per-op coplanar policy: UNION keeps A on-surface (drops B on-surface duplicates); DIFFERENCE drops on-surface; INTERSECT keeps A on-surface only. Added touching-coplanar SelfTests. Safe-fail/fallback preserved.

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 470 passed / 0 failed).

## Notes
- Boolean kernel remains conservative MVP (not full robust CSG). Coplanar policy is deterministic but simple.
- Drag-drop parenting is minimal (single-node drag). Needs manual smoke on Win/Linux.
