# Sprint 40 — Operator/Redo-Last Foundations (E1 continued)

## Goal
Move from ad-hoc actions toward Blender-like operators: reusable action IDs, better command discoverability, and redo-last/adjust foundations.

## Scope (in)
### S40.1 Action registry reuse
- Central action registry/provider (id/label/run/enabled) reused by F3, repeat-last, and menus where safe.
- Expose action IDs in command search/help.
- Add missing common actions (transform toggles, shading, modifiers, view modes).

### S40.2 Redo-last adjust MVP
- Track last adjustable operator invocation metadata.
- F9 repeats; Shift+F9 (or panel) opens small adjust dialog for supported actions (primitive add params, bevel/extrude amount, etc.) where feasible.

### S40.3 Decomposition follow-up
- Continue splitting MainFrame/ViewportPanel hotspots.
- Continue SelfTest domain split.

## Out of scope
- Full Blender operator RNA/property system.
- Full keymap editor rewrite.

## Exit criteria
- Registry reused by more than command search.
- Repeat/adjust workflow improved for at least a few actions.
- `./build.sh` green.
