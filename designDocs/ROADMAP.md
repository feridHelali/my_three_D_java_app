# Roadmap — three_d_java

Full plan, broken into **sub-sprints**. Product scope is fixed and narrow:

> **Design 3D meshes from primitives + a few mesh-enhancement tools.** Mesh-editing core has no
> shading; **Sprint 11 adds an optional rendering layer** (lights/shaders/shadows); **Sprint 12
> adds an MCP server**. Pure JDK 17, no external deps.

Order is dependency-driven but flexible. Each sub-sprint has a goal, in/out scope, and exit criteria.
Sprints 1–2 done + committed; **Sprint 3 is next.**

## Status

| Sprint | Title | Status |
|--------|-------|--------|
| S01 | Scaffold pure-JDK mesh-editor core | ✅ done + committed (`Sprint 1...`) |
| S02 | Interactive transform tools + **rotation control with contextual mouse button** | ✅ done + committed |
| S03 | Element-mode editing + orientation + building-oriented modelling | ✅ done |
| S04 | Oriented modelling + gizmos + element commands + building-oriented modelling | ⬜ planned |
| S05 | Mesh-enhancement depth (bevel, loop cut, extrude variants, Catmull-Clark) | 🔨 in progress |
| S06 | Boolean CSG + half-edge + robust geometry kernel | 🔨 in progress |
| S07 | Selection & navigation | 🔨 in progress |
| S08 | Persistence & IO | 🔨 in progress |
| S09 | UX & undo depth | 🔨 in progress |
| S10 | QA, packaging, docs | 🔨 in progress |
| S11 | Rendering (lights / shaders / shadows) | 🔨 in progress |
| S12 | MCP server (used by you / any Agent) | 🔨 in progress |
| S13 | Performance & scale | 🔨 in progress |
| S18 | Big refactoring + fill non-implemented gaps | 🔨 in progress |
| S14 | Left toolbar + icons + sub-menus; animation + 1200-frame timeline | 🔨 in progress |
| S15 | Animation timeline UI + playback | 🔨 in progress |
| S16 | Playback + apply animation | 🔨 in progress |
| S37 | Blender Feel MVP+ (modal transform UX, selection/object polish, hardening) | 🔨 in progress (MVP pass landed) |
| S38 | Transform precision + hierarchy/boolean polish | 🔨 in progress (S38.1-S38.3 landed) |
| S39 | R1+E1 architecture & UX foundations (refactor + operator/redo-last) | 🔨 in progress (S39.1-S39.4 slices landed) |
| S40 | Operator/redo-last foundations (registry reuse, adjust MVP) | 🔨 in progress (S40.1-S40.3 slices landed) |
| S41 | Operator properties & registry reuse (run-by-id, adjustable params) | 🔨 in progress (S41.1-S41.3 slices landed) |
| S42 | Blender parity & polish (gizmo/outliner/operators/decomposition) | 🔨 in progress (S42.1-S42.3 slices landed) |
| S43 | Blender parity (next) | 🔨 in progress (S43.1-S43.3 slices landed) |
| S44 | Blender parity (operator/UI polish) | 🔨 in progress (S44.1-S44.3 slices landed) |
| S45 | Blender parity (operator/outliner polish) | 🔨 in progress (S45.1-S45.3 slices landed) |
| S46 | Blender parity (operator panel foundations) | 🔨 in progress (S46.1-S46.3 slices landed) |
| S47 | Blender parity (operator feedback) | 🔨 in progress (S47.1-S47.3 slices landed) |
| S48 | Blender parity (operator UX) | 🔨 in progress (S48.1-S48.3 slices landed) |
| S49 | Blender parity (workflow polish) | 🔨 in progress (S49.1-S49.3 slices landed) |
| S50 | Blender parity (workflow polish) | 🔨 in progress (S50.1-S50.3 slices landed) |
| S51 | Blender parity (workflow polish) | 🔨 in progress (S51.1-S51.3 slices landed) |
| S52 | Blender parity (workflow polish) | 📋 planned |

---

## S01 — Scaffold pure-JDK mesh-editor core  (done)

- Pure JDK 17; `javac`; no external deps; layered `math/mesh/scene/edit/render/app`. 
- Math; shared-vertex `Mesh` + rebuilt edges + normals; Blender **primitives**; **MeshOps**
  (extrude/inset/subdivide/triangulate/flip/mirror/array/weld/merge); scene + camera; **command-stack
  undo/redo**; **wireframe** renderer (no shading/shadows); picking; OBJ; Swing scaffold; headless
  `SelfTest`. 
- **Exit:** clean `-Xlint:all -Werror`; `ALL SELF-TESTS PASSED`; committed. 
- Docs: `designDocs/sprint-01/`. Code: repo-root `src/` + `build.sh` + `run.sh`.

## S02 — Interactive transform tools + rotation control with contextual mouse button  (done)

**Goal:** turn scaffolded tools into real, verifiable interaction. Add **rotation control** whose
**mouse button is contextual**. 

**In:** `MoveTool`/`RotateTool`/`ScaleTool` (object mode first); pivot; axis constraints (X/Y/Z +
view); **snapping** (e.g. 15° angles; grid translate); **`RotationController`**; 
**`ContextualMouseButton`** policy (which button starts rotation + `RotationTarget`
VIEW/OBJECT/ELEMENT; configurable; Blender-style defaults); `TransformCommand` wiring; viewport
integration; hover/picking context; shortcuts (G/R/S; X/Y/Z; Shift snap-invert); numeric entry
scaffold. 
**Out:** element-mode (S03); full 3-axis gizmo rendering polish; snapping UI panels; physics. 
**Exit:** pure-Java core + policy unit-tested; rotation correctness tested (axis, snap, pivot);
compiles clean; existing `SelfTest` still green; interaction documented. 
**Docs:** `designDocs/sprint-02/`.

## S03 — Element-mode editing + orientation techniques + building-oriented modelling  (done)

**Goal:** edit mesh elements, not just objects; add **orientation techniques**; propose
**building/architectural** modelling helpers. Still no shading/shadows; not a full professional
modelling tool.
**In (element mode):** `EditMode.EDIT`; **vertex/edge/face selection** (+hover; multi-select;
selection modes); element transforms; element-level ops (extrude/inset/subdivide selected; edge/
vertex ops); selection convert.
**In (orientation techniques):** `TransformOrientation` (GLOBAL/LOCAL/NORMAL/VIEW/CURSOR);
**flip/recalculate normals**; **orient faces**; **align-to-view/face**; **snapping**; **mirror**;
**array**; **pivot** (origin/center/cursor); **world vs local**.
**In (building-oriented modelling, proposed):** grid-snap; wall/floor/roof/column/stairs/door/
window/room primitives; **extrude walls**; **inset windows/doors**; **mirror/array** repetition;
**profile extrude**; **knife** scaffold. (No shading/shadows.)
**Out:** half-edge (S06); robust non-manifold; shading; rendering; full architectural CAD.
**Exit:** element selection + transforms + element-level enhancement tested; orientation + building
helpers tested; object ops still work.

## S04 — Oriented modelling + gizmos + element commands + building-oriented modelling

**Goal:** **right-button world orbit**; **3-axis gizmo**; **element commands**; **orientation
techniques**; **building-oriented** modelling. No shading/shadows.
**In:** right-drag orbit; `render.Gizmo` 3-axis + center (MOVE/ROTATE/SCALE, left corner);
`scene.ElementMode` VERTEX/EDGE/FACE; `render.ElementPicker`; selected-element commands; `fillHole`;
`scene.TransformOrientation`; `MeshOps.orientFacesConsistent`; `mesh.BuildingPrimitives`.
**Out:** full individual-arrow gizmo drag; half-edge; boolean; shading; rendering; full CAD.
**Exit:** pure-Java + tested. **Docs:** `designDocs/sprint-04/`.

## S05 — Mesh-enhancement depth

**Goal:** richer, robust enhancement tools. 
**In:** **Bevel** (vertex/edge/face); **loop cut / ring cut**; **edge extrude**; **vertex extrude**;
**Catmull-Clark** smooth subdivision; **Inset/Extrude** robustness (multi-face, boundary); **Knife**
scaffold; **Bridge**; **Fill**; **Spin**; **Bend**? (maybe S-later). Rebuild invariants kept. 
**Out:** boolean (S06); shading. 
**Exit:** each op has deterministic tests (counts/topology/normals); no degenerate introduction.

## S06 — Boolean CSG + half-edge + robust geometry kernel

**Goal:** robust topology. 
**In:** **half-edge** mesh upgrade; **CSG union/subtract/intersect**; exact predicates (or robust
fallbacks); non-manifold handling; self-intersection repair; `mergeVertices` robust; weld; 
`recalculateNormals` robust. 
**Out:** shading/shadows; full professional kernel. 
**Exit:** boolean tests on canonical shapes; invariants hold; performance acceptable.

## S07 — Selection & navigation

**Goal:** fluent selection + camera. 
**In:** **box select**; multi-select; select by mode; invert; select loop/ring (edit mode); 
**view presets** (front/back/left/right/top/bottom + numeric pad); **frame selection/all**; 
**orbit styles**; **perspective/ortho** toggle; **snapping** (also S02); cursor/pivot; 
**zoom region**; align view. 
**Out:** shading. 
**Exit:** selection state tested; camera math tested.

## S08 — Persistence & IO

**Goal:** save/load + interop. 
**In:** **native scene** save/load (JSON); **OBJ** full import + export; **STL**; **glTF** export 
(scaffold); autosave; units; **mesh** save/load; recent files. 
**Out:** cloud; rendering output. 
**Exit:** round-trip tests; format validation.

## S09 — UX & undo depth

**Goal:** polished workflow + robust history. 
**In:** **named undo history**; **undo grouping/merging**; **redo**; **preferences** persistence; 
**keymap** customization; **theming**; **toolbar/tool** polish; **context menus** (see S02 
contextual mouse button); **status bar**; **outliner** features; **accessibility** basics; 
**localization** scaffold. 
**Out:** shading. 
**Exit:** prefs round-trip; keymap tested.

## S10 — QA, packaging, docs

**Goal:** ship-quality. 
**In:** expanded `SelfTest`; **JUnit5** wiring (optional); CI script; **packaging** (jpackage 
scaffold); **installer** scaffold; full **docs**; `LICENSE`; `CHANGELOG`; `CONTRIBUTING`; 
**README**. 
**Out:** external store. 
**Exit:** clean build; tests; package produced.

## S13 — Performance & scale

**Goal:** larger meshes. 
**In:** render **culling**; **LOD**?; **vertex batching**; off-EDT async (`SwingWorker`); 
**spatial index** for picking; memory profiling; **dirty-region** render. 
**Out:** GPU/shaders. 
**Exit:** perf targets met; no regressions.

---

## Cross-cutting constraints (all sprints)

- Pure JDK 17; no external runtime deps. 
- **No shading / no shadows / no materials / no lights / no shader pipeline.** Wireframe + optional
  **unlit** flat fill. 
- **Not a full professional modelling tool.** 
- Core (`math/mesh/scene/edit/io`) free of AWT/Swing. 
- `rebuild()` invariant; CCW; **Z-up**; determinism. 
- Definition of Done applies each sprint (`sprint-01/definition-of-done.md`). 

## Sprint-2 rotation requirement (added)

**"add rotation control with contextual mouse button"** → see `sprint-02/`. 
- **Rotation control** = object/element rotation tool + `RotationController`. 
- **Contextual mouse button** = `ContextualMouseButton` policy choosing which `MouseButton` starts
  rotation + `RotationTarget`, from `MouseContext`. **Not hard-coded.** Defaults documented; mapping
  configurable. _(Interpretation note in chat; adjust mapping if needed.)_

## S29 — Gap closure / stabilization (before new features)

**Goal:** finish remaining gaps from `sprint-18/gaps.md` / sprint-28; stabilize control/render/edit/selection/MCP. 
**In:** control feel, axis/orientation/pivot completeness, gizmo polish; S11 follow-ups (shadows optional, shader/material hookup), solid/wireframe/edit consistency; element ops (bevel/knife basics), selection robustness; cumulative/box selection; outliner sync; MCP tools in sync. 
**Out:** new format/import/video features. 
**Exit:** key gaps closed or explicitly deferred with tests/docs; `./build.sh` green.

## S30 — Materials & Textures (after S29 gap closure)

**Goal:** material and texture support. 
**In:** material model (base color, roughness/metallic simple, unlit, opacity); texture maps (albedo via ImageIO PNG/JPG); UVs (per-vertex, basic box/planar projection); material assignment per object/face (scoped); viewport textured solid toggle + material inspector; IO: native + OBJ/MTL material/texture refs. 
**Out:** full PBR node editor, baking, GPU shaders. 
**Exit:** material/texture round-trip tests; viewport shows textured solid; `./build.sh` green.

## S31 — Scene import formats (Blender + 3 standard/known)

**Goal:** import common scene/mesh formats. 
**In:** **glTF 2.0 (.gltf/.glb)** import (standard); **STL** import; **OBJ** import improvements (standard); **Blender `.blend`**: practical path (glTF/OBJ workflow documented + direct parser spike where safe). Import options (scale/axis/normals). Scene graph/material/texture hooks (S30). 
**Out:** full Blender parity. 
**Exit:** import tests for glTF/STL/OBJ; Blender workflow documented; `./build.sh` green.

## S32 — Video render / MP4 export

**Goal:** render animation to video. 
**In:** render frames to PNG sequence; animation range/fps/resolution settings; **MP4 export** via ffmpeg/ProcessBuilder integration (documented) with PNG-sequence fallback (pure-Java encoder if feasible); progress/cancel UI; camera/render settings. 
**Out:** NLE, compositing, GPU rendering, audio (initially). 
**Exit:** can render short animation to MP4 (or PNG sequence + documented ffmpeg command); frame-sequence test; `./build.sh` green.
