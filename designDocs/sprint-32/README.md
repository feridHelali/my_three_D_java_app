# Sprint 32 — Video render / MP4 export

## Goal
Render animation to video (MP4).

## In
- Frame renderer: render viewport/scene frames to images (PNG sequence).
- Animation range/fps/resolution settings.
- **MP4 export**: use pure-Java encoder if feasible, or bundled ffmpeg/ProcessBuilder integration (documented dependency) with PNG-sequence fallback.
- Render progress/cancel UI.
- Camera/render settings (resolution, aspect, background).
- Audio: out of scope initially.

## Out
- Full NLE, compositing, GPU rendering.

## Exit
- Can render a short animation to MP4 (or PNG sequence + documented ffmpeg command) from UI; test for frame sequence generation; `./build.sh` green.
