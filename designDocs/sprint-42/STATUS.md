# Sprint 42 Status (rolling)

## Planned
- S42.3 Decomposition (continue)

## Landed
- **S42 plan:** created sprint plan/roadmap entry.
- **S42.1 (started):** viewport overlay and status bar show active object parent (hierarchy visibility polish).
- **S42.1b:** outliner refresh restores selection/active node after tree reload.
- **S42.2 (started):** adjustable last-op params for mesh ops (extrude/bevel/loop cut) via op-param capture + Shift+F9 adjust dialog.
- **S42.2b:** added adjust-last params for inset and smooth (iterations/factor).
- **S42.3 (started):** split transform-session self-tests into `SelfTestTransform`; moved copy/contextual-mouse/rotation-controller tests into `SelfTestScene`.

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 470 passed / 0 failed).
