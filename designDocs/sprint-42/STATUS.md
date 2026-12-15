# Sprint 42 Status (rolling)

## Goal
Blender parity & polish (small, safe increments).

## Landed
- **S42 plan:** created sprint plan/roadmap entry.
- **S42.1:** viewport overlay and status bar show active object parent (hierarchy visibility polish).
- **S42.1b:** outliner refresh restores selection/active node after tree reload.
- **S42.2:** adjustable last-op params for mesh ops (extrude/bevel/loop cut) via op-param capture + Shift+F9 adjust dialog.
- **S42.2b:** added adjust-last params for inset and smooth (iterations/factor).
- **S42.3 (cont.):** split transform-session and interaction-basics tests into `SelfTestTransform` / `SelfTestScene` (runner unchanged).

## Verification
- `./build.sh` green (`ALL SELF-TESTS PASSED`, 470 passed / 0 failed).

## Manual smoke checklist (Win/Linux)
- [ ] Parent shown in status/overlay for active child object
- [ ] Outliner keeps selection after refresh/commands
- [ ] Shift+F9 adjusts extrude/bevel/loop cut/inset/smooth with prefilled params

## Follow-ups (S43)
- More mesh op adjust coverage + better last-op UI
- More decomposition (MainFrame/ViewportPanel/SelfTest)
- Viewport/gizmo/outliner parity polish
