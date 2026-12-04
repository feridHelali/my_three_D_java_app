# Sprint 28 gap inventory

Focus: control, rendering, editing, one element selection.

## designDocs/sprint-02/tasks.md
- [ ] full gizmo rendering + Swing interactive drag (wire `ViewportPanel` + `ToolManager`). 
- [ ] pivot UI; numeric entry UI. 
- [ ] **interactive drag-merge**: live object rotation + single `TransformCommand` on release. 
- [ ] shortcuts G/R/S; X/Y/Z; snap invert. 

## designDocs/sprint-03/tasks.md
- [ ] `EditMode.EDIT` wiring. 
- [ ] vertex/edge/face selection. 
- [ ] element transforms. 
- [x] delete selected vertices/faces in EDIT mode (menu Delete); MeshOps.deleteSelectedFaces/Vertices. 
- [x] apply orientation in TransformSession (LOCAL axis constraint) + Scene.orientation + menu. 
- [ ] orient faces. 
- [ ] align-to-view/face. 
- [ ] snapping + pivot. 
- [ ] grid snap. 
- [ ] wall/floor/roof/column/stairs/door/window/room. 
- [ ] extrude walls; inset windows/doors. 
- [ ] profile extrude; knife. 
- [ ] `SelfTest`. 

## designDocs/sprint-04/tasks.md
- [ ] full individual-arrow drag. 
- [x] apply orientation in TransformSession (LOCAL axis constraint) + Scene.orientation + menu. 
- [ ] hole/window/door cuts (needs boolean S05). 

## designDocs/sprint-05/tasks.md
- [ ] bevel. 
- [x] basic loop cut (quad ring, selected edge seed) + menu. 
- [ ] knife / bridge. 
- [ ] spin. 
- [ ] inset/extrude robustness. 

## designDocs/sprint-06/tasks.md
- [ ] robust predicates / non-manifold. 

## designDocs/sprint-07/tasks.md
- [x] box select (object mode + edit element modes, rubber band, shift-add). 
- [ ] zoom region. 

## designDocs/sprint-09/tasks.md
- [ ] accessibility/localization. 

## designDocs/sprint-11/tasks.md
- [ ] z-buffer/shaded pass. 
- [ ] shadows. 
- [ ] shader abstraction. 

## designDocs/sprint-12/tasks.md
- [ ] preview. 

## designDocs/sprint-13/tasks.md
- [ ] culling. 
- [ ] batching. 
- [ ] async. 
- [ ] spatial index. 
- [ ] dirty-region. 

## designDocs/sprint-15/tasks.md
- [ ] keyframe UI (scaffold). 

## designDocs/sprint-17/tasks.md
- [ ] graph editor (scaffold). 

## Known
- control / rendering / editing / one element selection not working as expected
## Fixed in this pass
- [x] Gizmo: view-synced render/hitTest (camera-aware axes, foreshortening), backward-compatible overloads.
- [x] RenderMode menu items repaint viewport; Wireframe/Solid/Edit sync flatFill.
- [x] Edit mode / element mode menu items repaint.
- [x] Gizmo menu items repaint.
- [x] WireframeRenderer highlights selected vertex/edge/face in EDIT mode.
- [x] ViewportPanel.pickElement: one-element selection, clears all objects, id-based edge/face lookup, object fallback.
- [x] G/R/S start immediate transform; RMB cancels active transform; LMB release confirms.
- [x] SelfTest: RenderMode render, element selection, ElementPicker vertex/edge/face (242 passed).

- [x] Z-buffered solid fill pass (scene-wide depth buffer, software rasterizer) in WireframeRenderer.

- [x] Merge selected vertices at center + compact (menu). 
