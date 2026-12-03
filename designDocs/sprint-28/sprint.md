# Sprint 28 — Sprint Plan

- **Sprint ID:** `S28`

## Goal

> **control**, **rendering**, **editing**, **one element selection** not working → fix. **Refactor.**

## Areas

### Control
`TransformSession`, `ViewportPanel`, `Gizmo`, right-orbit, G/R/S, absolute-total-drag, move-fix, 
gizmo handle, `ContextualMouseButton`. 

### Rendering
`RenderMode` WIREFRAME/SOLID/EDIT, `WireframeRenderer`, flat/shaded, viewport. 

### Editing
`EditMode`, `MeshOps`, undo, `MeshEditCommand`. 

### One element selection
`ElementMode` VERTEX/EDGE/FACE(hole), `ElementPicker`, `pickElement`, `MeshOps.*Selected`. 

## Refactor

Consolidate; remove dead scaffolds; clarify `scene`/`render`/`edit` boundaries. 

## Done

[Sprint-1 DoD](../sprint-01/definition-of-done.md). 
