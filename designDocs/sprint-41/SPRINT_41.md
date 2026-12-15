# Sprint 41 — Operator Properties & Registry Reuse

## Goal
Make actions/operators more Blender-like: reusable IDs, callable actions, and adjustable last-operation foundations.

## Scope (in)
### S41.1 Registry/API reuse
- Run actions by ID (UI/help/MCP-friendly path).
- Reuse registry for more entry points (menus where safe).
- Keep F3/repeat/adjust working.

### S41.2 Adjustable operator properties (MVP)
- Store last operator params for selected actions.
- Adjust-last opens parameter editor for supported ops (not only prompt fallback).

### S41.3 Decomposition/polish
- Continue MainFrame/ViewportPanel/SelfTest splits.
- Viewport/outliner polish.

## Exit criteria
- Actions runnable by stable ID.
- More than one op family has adjustable params.
- `./build.sh` green.
