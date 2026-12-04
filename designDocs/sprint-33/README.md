# Sprint 33 — Solar System Animation Demo (textured planets + orbits)

## Goal
Generate an animated solar system scene: Sun + planets + Moon, with textures/materials, orbit paths shown as lines/rings, and frame-based animation around the Sun.

## Requested scope
- Bodies: Sun, Mercury, Venus, Earth, Mars, Jupiter, Saturn, Moon (extensible).
- Actual textures: use real planet texture images when provided in `assets/textures/` (e.g. `sun.png`, `earth.png`, `mars.png`, `moon.png`, `jupiter.png`, `mercury.png`, `venus.png`, `saturn.png`). If missing, generate procedural texture maps at runtime (pure JDK ImageIO) and save them to `assets/textures/`.
- Animation: planets orbit around Sun over timeline frames; Moon orbits Earth.
- Orbits: visible orbit lines/rings for each planet.
- Controls: playable from timeline; renderable to PNG/MP4.

## Implemented (MVP)
- `com.threedjava.demo.SolarSystemDemo` creates bodies, materials, textures, orbit rings, and per-frame positions.
- UI: `Add > Solar System Demo`.
- MCP: `add_solar_system` (frames, includeOrbits), works with `set_frame` / `render_png_sequence` / `render_mp4`.
- Frame application hooks in viewport timeline and render export.

## Next (to complete)
- Add real NASA/public-domain texture assets in `assets/textures/` (user-provided/downloaded).
- Per-object keyframe tracks (current animation is single-track; solar demo uses frame callback).
- Elliptical orbits, axial tilt/self-rotation, orbit speed controls.
- Labels/billboards, camera presets, lighting (sun light source).
- Saturn ring mesh, better sphere UV mapping.

## Exit
- Solar system scene can be created from UI and MCP.
- Animation plays in timeline and renders to PNG/MP4.
- `./build.sh` green.
