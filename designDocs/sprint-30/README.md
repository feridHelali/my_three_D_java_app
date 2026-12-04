# Sprint 30 — Materials & Textures (after gap closure)

## Goal
Add material and texture support (scoped, pure-JDK where possible).

## In
- Material model: base color, roughness/metallic (simple), unlit flag, opacity.
- Texture maps: baseColor/albedo image texture, UV mapping basics.
- UVs: per-vertex UVs, basic projection (box/planar), UV import/export where format supports.
- Texture loading: PNG/JPG via ImageIO.
- Material assignment per object/face (scoped).
- Viewport: textured/untextured solid render toggle; material inspector.
- IO: preserve materials/textures in native format; OBJ+MTL material/texture refs.

## Out
- Full PBR/node editor, baking, GPU shaders.

## Exit
- Material/texture round-trip tests; viewport shows textured solid; `./build.sh` green.
