# Sprint 37 Status (rolling)

## Landed (pushed)
- Modal transform UX: live mode/axis/plane/snap/numeric overlay + status hints, axis toggle, plane constraint (Grab), numeric preview (object+element), empty/invalid numeric reset, confirm/cancel flow.
- Workflow/parity: duplicate-then-grab (Shift+D), clear transforms (Alt+G/R/S), hide/unhide (H/Alt+H/Shift+H), box select add/subtract, circle select MVP (C), lasso select MVP (Shift+J), viewport add menu (Shift+A), select linked (L/Ctrl+L), grow/shrink (Ctrl+=/- and Ctrl+Numpad +/-), numpad view presets.
- UI: status shows sel/total + edit V/E/F selected counts, transform readout in properties, modifier stack list controls (toggle/remove/up/down/apply all), hidden/modifier markers in outliner, snap/header hints.
- Hardening: guards during active transform for disruptive commands, SelfTests for numeric preview/reset/plane constraint (`410 passed / 0 failed`).

## Remaining
- S37.1b: finer precision modifier (Shift) behavior vs snap-invert policy decision; orientation/pivot parity in numeric/plane modes.
- S37.2b: lasso/circle select MVP, select similar/more-less menu parity.
- S37.4b: richer properties editing (editable transform/modifier params), outliner context actions.
- S37.5b: more command-flow tests, manual smoke pass on Win/Linux.
