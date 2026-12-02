# Sprint 4 — Sprint Plan

- **Sprint ID:** `S04`
- **Name:** Oriented modelling + gizmos + element commands + building-oriented modelling
- **Length:** 2 weeks
- **Depends on:** S01–S03

## Goal

> Add **right-button world orbit**, **3-axis gizmo**, **element commands** (vertex/edge/face/hole),
> **orientation techniques**, **building-oriented modelling**. No shading/shadows; pure JDK.

## Committed stories

| ID | Story | Pts |
|----|-------|-----|
| S4-01 | As a designer, I can **rotate the world with the right mouse button**. | 2 |
| S4-02 | As a designer, I have a **3-axis gizmo** (3 arrows + center) on a **left corner** for **move/rotate/scale** (Blender-style). | 5 |
| S4-03 | As a designer, I can select **vertices / edges / faces** (element mode). | 5 |
| S4-04 | As a designer, commands apply to **selected vertices, edges, or faces**. | 3 |
| S4-05 | As a designer, I can **fill a hole** (boundary-edge loop). | 2 |
| S4-06 | As a designer, **orientation techniques**: `TransformOrientation`, orient normals, align, snapping, pivot, world/local. | 3 |
| S4-07 | As a designer, **building-oriented** modelling: walls/floors/roofs/columns/stairs/rooms + extrude/inset/mirror/array/grid. | 5 |
| S4-08 | As a dev, pure-Java + tested. | 3 |

**Total:** 28 pts. 

## Scope in/out

**In:** above. 
**Out:** full Blender gizmo drag on individual arrows (scaffold + hit-test + axis constraints),
half-edge, boolean, shading/shadows, rendering, full architectural CAD, robust non-manifold. 

## Carried from Sprint 3

Some Sprint-3 scaffolds already landed; Sprint 4 hardens them. 

## Definition of Done

[Sprint-1 DoD](../sprint-01/definition-of-done.md); no shading/shadows; pure JDK; `SelfTest`.
