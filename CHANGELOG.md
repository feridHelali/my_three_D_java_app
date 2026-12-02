# Changelog

All notable changes. This project is a scaffold; versions are informal.

## [Unreleased]

### Changed
- **Restructured artifacts**: source moved out of `designDocs` to repo-root `src/`
  (`src/main/java`); tests in `tests/`; `designDocs/` is documentation only. 
- `SelfTest` moved to `tests/com/threedjava/SelfTest.java`; `Main` no longer references it;
  `Main --smoke` removed (use `build.sh` / `SelfTest`). 
- `build.sh` now compiles main -> `build/classes`, test (`tests/`) -> `build/test-classes`, runs `SelfTest`. 
- `scaffold/` subfolder removed; optional `pom.xml` at repo root. 

### Added
- `build.sh` + `run.sh`. 
- `LICENSE`, `README`, `CHANGELOG`, root `.gitignore`. 

## Sprint 2
- `com.threedjava.input`: `MouseButton`, `MouseContext`, `RotationTarget`, `ContextualMouseButton`. 
- `RotationController`; `RotateTool`; `MoveTool`; `ScaleTool`. 
- `ViewportPanel` `ToolManager` + `ContextualMouseButton`. 
- `designDocs/ROADMAP.md`; `designDocs/sprint-02/`. 

## Sprint 1
- pure-JDK mesh editor scaffold; math; mesh; primitives; `MeshOps`; scene; undo; wireframe; picking;
  OBJ; Swing; `SelfTest`; `designDocs/sprint-01/`. 
