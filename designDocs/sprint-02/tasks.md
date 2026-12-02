# Sprint 2 Tasks

## Contextual mouse button
- [x] `MouseButton` enum (NONE/LEFT/MIDDLE/RIGHT). 
- [x] `MouseContext` record. 
- [x] `RotationTarget` enum. 
- [x] `ContextualMouseButton` policy: `rotationButton`, `startsRotation`, `rotationTarget`; defaults;
  configurable. 
- [x] `package-info`. 

## Rotation
- [x] `RotationController`: `snapAngleRad`, `snapEuler`, `rotatedTransform`, `rotateObject`,
  `rotateObjectAroundAxis`, `eulerDeltaForAxis`, `axisVector`. 
- [x] `RotateTool` filled: controller, snap, axis, `rotate(...)`. 
- [ ] full gizmo rendering + Swing interactive drag (wire `ViewportPanel` + `ToolManager`). 
- [ ] pivot UI; numeric entry UI. 

## Transform tools
- [x] `RotateTool`. 
- [x] `MoveTool` filled. 
- [x] `ScaleTool` filled. 
- [x] `ToolManager` + viewport `activeTool`. (`ViewportPanel.toolManager()`; `activateRotateTool`;
  toolbar Select/Move/Rotate/Scale.) 
- [ ] **interactive drag-merge**: live object rotation + single `TransformCommand` on release. 
- [ ] shortcuts G/R/S; X/Y/Z; snap invert. 

## Undo
- [x] `TransformCommand`. (reused) 
- [x] `CommandStack`. (reused) 

## Tests
- [x] `SelfTest`: `ContextualMouseButton` cases; `RotationController` (snap, axis, rotated
  transform, undo via `TransformCommand` + `CommandStack`). 

## Docs
- [x] `designDocs/ROADMAP.md`. 
- [x] `designDocs/sprint-02/`. 
