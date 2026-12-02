# Sprint 2 — Interactive transform tools + rotation control with contextual mouse button

First pending sub-sprint after Sprint 1 (`S01` done + committed). See [`../ROADMAP.md`](../ROADMAP.md).

## Goal

Turn scaffolded tools into verifiable interaction. Add **rotation control** whose **mouse button is
contextual**. 

## Artifacts

| File | What |
|------|------|
| [sprint.md](sprint.md) | sprint plan |
| [requirements.md](requirements.md) | requirements incl. rotation + contextual mouse button |
| [tasks.md](tasks.md) | task breakdown |

## What this sprint adds (implemented core)

- `com.threedjava.input.MouseButton` 
- `com.threedjava.input.MouseContext` 
- `com.threedjava.input.RotationTarget` (VIEW / OBJECT / ELEMENT / NONE) 
- **`com.threedjava.input.ContextualMouseButton`** — policy: which button starts rotation + what
  rotates, from context; configurable; Blender-style defaults. 
- **`com.threedjava.edit.RotationController`** — rotation math + snapping + `TransformCommand`. 
- **`RotateTool`** (filled in; uses `RotationController`; snap; axis). 
- Headless tests in `SelfTest`. 

**No shading / no shadows.** No new external deps. 

## Build & verify

```bash
cd ../sprint-01/scaffold
./build.sh
```
