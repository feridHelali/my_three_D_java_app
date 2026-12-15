# Sprint 44 Status (rolling)

## Planned
- S44.2 Outliner/properties polish (more)
- S44.3 Decomposition/hardening (continue)

## Landed
- **S44 plan:** created sprint plan/roadmap entry.
- **S44.1a:** status bar shows last action ID and adjust hint (`F9/Shift+F9`).
- **S44.1b:** Merge-by-Distance action now prompts/records param and is adjustable (supports both action IDs).
- **S44.2a:** properties panel shows active object parent.
- **S44.2b:** outliner context menu adds "Select Children" action.
- **S44.3a:** extracted GUI MCP TCP wiring into `McpGuiBridge` (MainFrame delegates).
- **S44.3b:** extracted demo actions (two atoms / solar system / bake) into `DemoActions`.

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 470 passed / 0 failed).
