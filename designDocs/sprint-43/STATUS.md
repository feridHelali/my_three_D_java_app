# Sprint 43 Status (rolling)

## Planned
- S43.2 Viewport/outliner polish (more)
- S43.3 Decomposition/hardening (continue)

## Landed
- **S43 plan:** created sprint plan/roadmap entry.
- **S43.1a:** adjust-last param capture/replay for mesh Merge by Distance (`mesh.merge_by_distance`).
- **S43.1b:** adjust-last param capture/replay for Weld, Shrink/Fatten, Decimate mesh ops.
- **S43.2a:** viewport overlay/status bar show hidden state for active object.
- **S43.3a:** split basic math/primitive/mesh/undo self-tests into `SelfTestBasics` (runner unchanged).
- **S43.3b:** split IO/import/export self-test into `SelfTestIoRender` (runner unchanged).
- **S43.3c:** split Sprint 28 control/render/edit-selection self-tests into `SelfTestSprint28` (runner unchanged).

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 470 passed / 0 failed).
