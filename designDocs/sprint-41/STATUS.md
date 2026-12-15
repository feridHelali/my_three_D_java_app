# Sprint 41 Status (rolling)

## Planned
- S41.3 Decomposition/polish

## Landed
- **S41 plan:** created sprint plan/roadmap entry.
- **S41.1a:** added `runActionById(id)` + "Run Action by ID..." (Help/menu/action registry) for stable operator-style invocation.
- **S41.1b:** exposed `list_actions` and `run_action` MCP tools; GUI MCP server wired to action registry.
- **S41.2a (MVP):** adjust-last remembers last params for supported actions (proportional radius, snap grid, marker name) and pre-fills dialogs.
- **S41.2b:** supported prompt-based actions record params on normal execution (proportional radius, snap grid, marker name) via shared prompt helpers.
- **S41.3a (cont.):** split projection/picking/overlay-default tests into `SelfTestScene` (runner unchanged).

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 470 passed / 0 failed).
