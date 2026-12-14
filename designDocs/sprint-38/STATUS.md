# Sprint 38 Status (rolling)

## Planned
- S38.3 Boolean coplanar policy (controlled)
- S38.4 Hardening/docs

## Landed
- **S38.1 Transform precision/snap policy:** during modal transform drag, `Shift` = precision (0.1x) and `Ctrl` = snap toggle (inverts snap on/off). Viewport hints/overlay updated. (Policy replaces old Shift=snap-invert behavior.)
- **S38.2 Hierarchy UX polish (initial):** outliner drag-drop parenting (drop on object = reparent keep-world, drop on root clears parent; undoable). Empty-mesh objects marked `[Empty]` in outliner labels.

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 462 passed / 0 failed).

## Notes
- Drag-drop parenting is minimal (single selected node drag). Needs manual smoke on Win/Linux.
- Current boolean kernel remains conservative MVP (safe-fail, no full coplanar CSG).
