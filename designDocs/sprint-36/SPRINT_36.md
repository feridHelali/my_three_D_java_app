# Sprint 36 — Blender-Parity Interaction

## Goal
Close high-value interaction gaps so common Blender workflows feel natural.

## Current baseline (already landed)
- Keymap: G/R/S, axis constraints, Tab/1/2/3, A/Alt+A, X/Delete, Shift+D, Ctrl+J, H/Alt+H/Shift+H, M/P/I/E/Ctrl+R/K/Ctrl+B, F/Alt+F, numeric transform MVP, GG edge slide MVP, Alt+click edge loop, etc.
- Selection: vertex/edge/face, box select, linked, sharp edges.
- Tools: move/rotate/scale, extrude, inset, bevel, loop cut+slide, knife, bridge, merge.

## Scope
### 1. Transform workflow
- True interactive GG (edge slide) with mouse, not prompt.
- Numeric input for element-mode transforms and free-move axis entry (X/Y/Z then value).
- Confirm/cancel visuals and status bar hints.

### 2. Selection
- Alt+click face loop (not only edge loop).
- Box/circle/lasso selection mode parity improvements.
- Grow/shrink/select similar basics.

### 3. Undo/commands
- Make remaining direct mutations undoable (selection-mode changes where useful, modifier param edits as commands optionally).
- Consistent command naming and state refresh.

### 4. UI parity
- Modifier stack panel.
- Tool options/status hints.
- Better outliner icons/actions.

## Validation / tests
- Manual checklist for G/R/S/GG/numeric/loop select.
- SelfTest for command-stack undo on transform/modifier ops.

## Risks
- Input-mode complexity (modal transform + numeric + axis constraints) can regress existing tools.
