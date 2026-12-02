# Definition of Done — Sprint 1

A story is **Done** when **all** apply. A sprint is Done when every committed story is Done and the
[sprint success metrics](sprint.md#success-metrics) hold.

## Code
- [ ] Compiles clean on **JDK 17** with `javac -Xlint:all -Werror` via `build.sh`. **No warnings.**
- [ ] **No external dependencies** added; pure `java.*` / `javax.swing`. 
- [ ] **No shading / no shadows / no materials / no lights / no shader pipeline** introduced.
- [ ] Core (`math`/`mesh`/`scene`/`edit`/`io`) has **no `java.awt`/`javax.swing`** imports.
- [ ] Naming, package, and style consistent with surrounding code; small single-purpose classes.
- [ ] No `TODO`/`FIXME` left in committed code for in-scope work; deferred work noted in backlog.
- [ ] No secrets/keys; no bundled third-party assets; generated meshes are original.
- [ ] Mesh invariant holds: after structural edits `rebuild()` ran; ids renumbered; edges unique;
  normals recomputed; no degenerate faces introduced by ops; empty-mesh safe; finite checks.

## Tests / verification
- [ ] `java -cp build/classes com.threedjava.SelfTest` prints **`ALL SELF-TESTS PASSED`**, exit 0.
- [ ] New ops/primitives have headless assertions (counts, topology, normals, undo).
- [ ] A check is only counted if it could have failed (no assert-value-equals-itself).

## Docs
- [ ] `designDocs` sprint docs updated if scope/architecture changed. 
- [ ] Public API has Javadoc; README/build instructions accurate. 

## Product scope
- [ ] Feature is within Sprint 1 scope; nothing from "Out of scope" added. 
- [ ] Behavior matches requirement acceptance criteria. 

## Review
- [ ] Self-reviewed diff; no debug prints; formatting clean. 
