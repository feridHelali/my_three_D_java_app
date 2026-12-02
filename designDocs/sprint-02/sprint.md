# Sprint 2 — Sprint Plan

- **Sprint ID:** `S02`
- **Name:** Interactive transform tools + rotation control with contextual mouse button
- **Length:** 2 weeks
- **Depends on:** S01 (done + committed)

## Goal

> Add verifiable interactive transforms; **rotation control** whose **mouse button is contextual**;
> keep everything undoable; no shading/shadows; pure JDK.

## Scope

**In:** see [requirements.md](requirements.md). Core (policy + rotation math + tool) implemented +
tested. Swing wiring minimal; full gizmo rendering deferred.

**Out:** element-mode (S03); boolean (S05); shading/shadows; full professional modelling.

## Committed stories

| ID | Story | Pts |
|----|-------|-----|
| S2-01 | As a designer, I can **rotate** the selected object(s); undoable. | 3 |
| S2-02 | As a designer, **which mouse button starts rotation + what rotates is contextual**, not hard-coded. | 3 |
| S2-03 | As a designer, rotation supports **principal-axis** (X/Y/Z) + view constraints + **pivot**. | 3 |
| S2-04 | As a designer, rotation supports **snapping** (e.g. 15°) with invert-modifier scaffold. | 2 |
| S2-05 | As a dev, rotation **core + contextual policy are pure-Java + unit-tested**. | 3 |
| S2-06 | As a designer, `MoveTool`/`ScaleTool` scaffolds are filled + wired (object mode). | 3 |
| S2-07 | As a designer, shortcuts **G/R/S** + **X/Y/Z** + snap invert (scaffold). | 1 |
| S2-08 | As a designer, `TransformCommand` wiring yields clean undo/redo. | 2 |

**Total:** 20 pts. 

## Definition of Done

[Sprint-1 DoD](../sprint-01/definition-of-done.md). Plus: no shading/shadows; pure JDK; core +
`SelfTest` green; `-Xlint:all -Werror`; contextual mapping documented + tested.

## Interpretation note (ambiguity)

"contextual mouse button" isn't a standard single term. I implement it as a **`ContextualMouseButton`
policy** (configurable mapping; `MouseContext`-driven; `RotationTarget`). Defaults are
Blender-style. **If you meant a specific button (e.g. always middle/right), remap `rotationButton`.**
