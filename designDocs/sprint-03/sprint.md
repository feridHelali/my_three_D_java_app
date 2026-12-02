# Sprint 3 — Sprint Plan

- **Sprint ID:** `S03`
- **Name:** Element-mode editing + orientation techniques + building-oriented modelling
- **Length:** 2 weeks
- **Depends on:** S01 + S02 (done + committed)

## Goal

> Edit mesh **elements**, add **orientation techniques**, and provide **building-oriented**
> modelling helpers. No shading/shadows; pure JDK; not full professional modelling.

## Committed stories

| ID | Story | Pts |
|----|-------|-----|
| S3-01 | As a designer, `EditMode.EDIT` + **vertex/edge/face selection**. | 5 |
| S3-02 | As a designer, I can **transform elements** (move/rotate/scale selected). | 3 |
| S3-03 | As a designer, element-level ops on selection (extrude/inset/subdivide faces; edge/vertex). | 3 |
| S3-04 | As a designer, **TransformOrientation** (GLOBAL/LOCAL/NORMAL/VIEW/CURSOR). | 3 |
| S3-05 | As a designer, **flip/recalc normals** + **orient faces** + **align-to-view/face**. | 2 |
| S3-06 | As a designer, **snapping** + **pivot** + **world/local**. | 2 |
| S3-07 | As a designer, **building-oriented** helpers + primitives (scaffold). | 5 |
| S3-08 | As a dev, pure-Java + tested. | 3 |

**Total:** 26 pts. 

## Scope in/out

**In:** element mode; orientation techniques; building-oriented helpers; tested core. 
**Out:** half-edge (S05); boolean (S05); shading/shadows; rendering; full architectural CAD; 
robust non-manifold. 

## See also

- [proposals.md](proposals.md) — extra feature proposals. 
- [../ROADMAP.md](../ROADMAP.md). 
