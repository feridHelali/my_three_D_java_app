# Sprint 47 Status (rolling)

## Goal
Blender parity (operator feedback): operator log/feedback and small workflow polish.

## Landed
- **S47 plan:** created sprint plan/roadmap entry.
- **S47.1a:** added in-memory operator log and "Operator Log..." dialog/action (records recent actions).
- **S47.1b:** adjust-last paths now also record to operator log (consistency).
- **S47.2a:** outliner root shows scene object/selection counts.
- **S47.3a:** extracted small UI helpers (`openContainingFolder`, `showErrorDialog`) into `UiUtils`.

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 470 passed / 0 failed).

## Manual smoke checklist (Win/Linux)
- [ ] Operator Log shows recent actions (run/repeat/adjust/mesh ops)
- [ ] Outliner root shows object/selection counts
- [ ] Error/render dialogs still work after UiUtils extraction

## Follow-ups (S48)
- Richer operator log/redo-last UI foundation
- More outliner/properties parity polish
- Continue MainFrame/ViewportPanel decomposition
