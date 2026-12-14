# Sprint 38 Status (rolling)

## Planned
- S38.2 Hierarchy UX polish
- S38.3 Boolean coplanar policy (controlled)
- S38.4 Hardening/docs

## Landed
- **S38.1 Transform precision/snap policy:** during modal transform drag, `Shift` = precision (0.1x) and `Ctrl` = snap toggle (inverts snap on/off). Viewport hints/overlay updated. (Policy replaces old Shift=snap-invert behavior.)

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 462 passed / 0 failed).

## Notes
- Current boolean kernel remains conservative MVP (safe-fail, no full coplanar CSG).
- S35 hierarchy groundwork already landed (parent links, glTF hierarchy import/export, SceneIO v3 parent links, outliner tree, parent commands).
