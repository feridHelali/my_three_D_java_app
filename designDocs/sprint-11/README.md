# Sprint 11 — Rendering (lights / shaders / shadows)

**Scope change.** The project was mesh-only (no shading/shadows). Now a **separate optional rendering
sprint**. See [`../ROADMAP.md`](../ROADMAP.md).

## Goal

> Add **optional** rendering on top of the mesh editor: **lights, shaders, shadows**. Keep
> mesh-editing core intact; rendering is a **separate layer**; **don't forget to complete current
> sub-sprints.**

## Artifacts

- [sprint.md](sprint.md)
- [tasks.md](tasks.md)

## Honest note

This **reverses** the original “no shading / no shadows” line **for a new optional render layer**,
not by polluting the mesh editor. Pure JDK 17 still; no external GPU libs assumed. 
