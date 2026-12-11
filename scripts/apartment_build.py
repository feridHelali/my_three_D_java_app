#!/usr/bin/env python3
"""Design a furnished three-room apartment in three_d_java, over MCP.

The apartment is built from primitives only (boxes, cylinders, cones, spheres),
one object per element, with a real floor plan rather than a pile of blocks:

  * 12 x 9 m shell, 2.8 m walls, exterior walls with openings, balcony
  * three rooms + bathroom: open living/kitchen, bedroom, office, bathroom
  * doors with frames and handles, windows with sills, frames and mullions
  * kitchen run (cooktop, sink, hood, cabinets, fridge), dining table + chairs
  * sofa, coffee table, TV wall, floor lamp, plants, art
  * bed, nightstands, wardrobe, dresser, reading chair
  * desk, monitor, chair, bookshelf with books
  * bathtub, shower, toilet, vanity, mirror, towel rail
  * balcony with glass railing, bistro table and stools

It also audits the design numerically (objects inside their room, furniture
collisions, door clearances), checks the created meshes against the plan, and
renders a top view and a hero image.  Everything goes through the app's MCP
server, so it doubles as an end-to-end test of the editor.

Usage:
  python scripts/apartment_build.py
  python scripts/apartment_build.py --skip-build --out-dir build/apartment
"""

import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from f16_flight_anim import Mcp  # noqa: E402  (MCP TCP client, flushing)

# ------------------------------------------------------------------ dimensions

H = 2.80           # wall height
EXT = 0.24         # exterior wall thickness
INT = 0.12         # interior wall thickness
FOOT = 0.03        # floor finish thickness

# ------------------------------------------------------------------ materials

PALETTE = {
    # name:            r,    g,    b,    metallic, roughness
    "wall":        (0.91, 0.89, 0.85, 0.00, 0.90),
    "wall_warm":   (0.94, 0.90, 0.83, 0.00, 0.90),
    "accent":      (0.15, 0.26, 0.33, 0.00, 0.85),
    "wood":        (0.42, 0.27, 0.14, 0.00, 0.55),
    "wood_light":  (0.64, 0.47, 0.30, 0.00, 0.60),
    "floor_wood":  (0.50, 0.34, 0.19, 0.00, 0.50),
    "floor_wood2": (0.58, 0.42, 0.26, 0.00, 0.50),
    "carpet":      (0.57, 0.52, 0.46, 0.00, 0.95),
    "tile":        (0.82, 0.85, 0.86, 0.00, 0.30),
    "stone":       (0.80, 0.79, 0.76, 0.00, 0.35),
    "cabinet":     (0.13, 0.17, 0.21, 0.00, 0.60),
    "sofa":        (0.20, 0.30, 0.42, 0.00, 0.90),
    "fabric":      (0.72, 0.69, 0.64, 0.00, 0.95),
    "black":       (0.05, 0.05, 0.06, 0.35, 0.40),
    "metal":       (0.62, 0.64, 0.66, 0.85, 0.30),
    "appliance":   (0.74, 0.75, 0.76, 0.60, 0.30),
    "glass":       (0.55, 0.72, 0.80, 0.60, 0.08),
    "water":       (0.45, 0.72, 0.80, 0.30, 0.05),
    "white":       (0.92, 0.92, 0.90, 0.00, 0.30),
    "green":       (0.13, 0.42, 0.16, 0.00, 0.85),
    "green_dark":  (0.09, 0.30, 0.12, 0.00, 0.90),
    "dirt":        (0.18, 0.14, 0.10, 0.00, 1.00),
    "rug_red":     (0.52, 0.20, 0.17, 0.00, 1.00),
    "rug_blue":    (0.22, 0.32, 0.42, 0.00, 1.00),
    "bedding":     (0.89, 0.89, 0.86, 0.00, 0.90),
    "blue":        (0.30, 0.47, 0.62, 0.00, 0.80),
    "orange":      (0.84, 0.44, 0.12, 0.00, 0.70),
    "mirror":      (0.80, 0.85, 0.88, 0.90, 0.05),
    "screen":      (0.04, 0.07, 0.11, 0.20, 0.15),
    "concrete":    (0.55, 0.55, 0.54, 0.00, 0.90),
    "paper":       (0.93, 0.91, 0.85, 0.00, 0.90),
}

# ------------------------------------------------------------------ plan model


class Plan:
    def __init__(self):
        self.calls = []
        self.items = []
        self.names = set()

    def add(self, name, prim, cx, cy, cz, sx, sy, sz, mat,
            group=None, room=None, kind="furniture", rx=0.0, ry=0.0, rz=0.0,
            aabb=None):
        if name in self.names:
            raise ValueError("duplicate object name: " + name)
        self.names.add(name)
        r, g, b, met, rough = PALETTE[mat]
        self.calls.append(("add_primitive", {"name": name, "type": prim}))
        self.calls.append(("transform_object", {
            "object": name,
            "px": cx, "py": cy, "pz": cz,
            "sx": sx, "sy": sy, "sz": sz,
            "rx": rx, "ry": ry, "rz": rz}))
        self.calls.append(("set_material", {
            "object": name, "r": r, "g": g, "b": b,
            "metallic": met, "roughness": rough}))
        if prim in ("CUBE", "BOX"):
            self.calls.append(("set_shading", {"object": name, "smooth": False}))
        if aabb is None:
            aabb = (cx - sx, cx + sx, cy - sy, cy + sy, cz - sz, cz + sz)
        self.items.append({"name": name, "group": group or name, "room": room,
                           "kind": kind, "aabb": aabb, "mat": mat,
                           "center": (cx, cy, cz), "rz": rz,
                           "dims": (2 * sx, 2 * sy, 2 * sz)})

    def flush(self, mcp, label):
        if not self.calls:
            return
        done = 0
        for i in range(0, len(self.calls), 120):
            chunk = self.calls[i:i + 120]
            mcp.batch(chunk)
            done += len(chunk)
        print(f"  {label:<10} {done:4d} calls")
        self.calls = []


def rot_aabb(x0, x1, y0, y1, z0, z1, cx, cy, angle):
    ca, sa = math.cos(angle), math.sin(angle)
    xs, ys = [], []
    for x in (x0, x1):
        for y in (y0, y1):
            dx, dy = x - cx, y - cy
            xs.append(cx + dx * ca - dy * sa)
            ys.append(cy + dx * sa + dy * ca)
    return (min(xs), max(xs), min(ys), max(ys), z0, z1)


def box(plan, name, x0, x1, y0, y1, z0, z1, mat, **kw):
    rz = kw.pop("rz", 0.0)
    cx, cy, cz = (x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2
    aabb = rot_aabb(x0, x1, y0, y1, z0, z1, cx, cy, rz)
    plan.add(name, "CUBE", cx, cy, cz, (x1 - x0) / 2, (y1 - y0) / 2,
             (z1 - z0) / 2, mat, rz=rz, aabb=aabb, **kw)


def rbox(plan, name, cx, cy, w, d, z0, z1, angle, mat, **kw):
    box(plan, name, cx - w / 2, cx + w / 2, cy - d / 2, cy + d / 2,
        z0, z1, mat, rz=angle, **kw)


def cyl(plan, name, cx, cy, z0, z1, r, mat, **kw):
    plan.add(name, "CYLINDER", cx, cy, (z0 + z1) / 2, r, r, (z1 - z0) / 2,
             mat, **kw)


def cylx(plan, name, x0, x1, cy, cz, r, mat, **kw):
    ln = x1 - x0
    plan.add(name, "CYLINDER", (x0 + x1) / 2, cy, cz, r, r, ln / 2, mat,
             rx=0.0, ry=math.pi / 2, rz=0.0,
             aabb=(min(x0, x1), max(x0, x1), cy - r, cy + r, cz - r, cz + r),
             **kw)


def cyly(plan, name, y0, y1, cx, cz, r, mat, **kw):
    ln = y1 - y0
    plan.add(name, "CYLINDER", cx, (y0 + y1) / 2, cz, r, r, ln / 2, mat,
             rx=math.pi / 2, ry=0.0, rz=0.0,
             aabb=(cx - r, cx + r, min(y0, y1), max(y0, y1), cz - r, cz + r),
             **kw)


def ball(plan, name, cx, cy, cz, rx, ry, rz, mat, **kw):
    plan.add(name, "UV_SPHERE", cx, cy, cz, rx, ry, rz, mat, **kw)


def cone(plan, name, cx, cy, cz, r, h, mat, flip=False, **kw):
    plan.add(name, "CONE", cx, cy, cz, r, r, h / 2, mat,
             rx=math.pi if flip else 0.0, **kw)


# ------------------------------------------------------------------ shell


def wall_x(plan, base, y, t, x0, x1, openings, mat="wall"):
    cur = x0
    n = 0
    for a, b, z0, z1 in sorted(openings):
        if a - cur > 1e-6:
            n += 1
            box(plan, f"{base} {n}", cur, a, y - t / 2, y + t / 2, 0, H, mat,
                group="Walls", kind="wall")
        if z0 > 1e-6:
            n += 1
            box(plan, f"{base} {n}", a, b, y - t / 2, y + t / 2, 0, z0, mat,
                group="Walls", kind="wall")
        if z1 < H - 1e-6:
            n += 1
            box(plan, f"{base} {n}", a, b, y - t / 2, y + t / 2, z1, H, mat,
                group="Walls", kind="wall")
        cur = b
    if x1 - cur > 1e-6:
        n += 1
        box(plan, f"{base} {n}", cur, x1, y - t / 2, y + t / 2, 0, H, mat,
            group="Walls", kind="wall")


def wall_y(plan, base, x, t, y0, y1, openings, mat="wall"):
    cur = y0
    n = 0
    for a, b, z0, z1 in sorted(openings):
        if a - cur > 1e-6:
            n += 1
            box(plan, f"{base} {n}", x - t / 2, x + t / 2, cur, a, 0, H, mat,
                group="Walls", kind="wall")
        if z0 > 1e-6:
            n += 1
            box(plan, f"{base} {n}", x - t / 2, x + t / 2, a, b, 0, z0, mat,
                group="Walls", kind="wall")
        if z1 < H - 1e-6:
            n += 1
            box(plan, f"{base} {n}", x - t / 2, x + t / 2, a, b, z1, H, mat,
                group="Walls", kind="wall")
        cur = b
    if y1 - cur > 1e-6:
        n += 1
        box(plan, f"{base} {n}", x - t / 2, x + t / 2, cur, y1, 0, H, mat,
            group="Walls", kind="wall")


def window(plan, prefix, horizontal, pos, a, b, z0, z1, t):
    """A framed window with glass, sill and mullions in a wall opening."""
    depth = 0.06
    def wbox(name, u0, u1, v0, v1, zz0, zz1, mat, kind):
        if horizontal:   # wall runs along X at y=pos
            box(plan, name, u0, u1, v0, v1, zz0, zz1, mat,
                group=f"Window {prefix}", kind=kind)
        else:            # wall runs along Y at x=pos
            box(plan, name, v0, v1, u0, u1, zz0, zz1, mat,
                group=f"Window {prefix}", kind=kind)

    jamb = 0.05
    wbox(f"{prefix} Frame L", a, a + jamb, pos - depth / 2, pos + depth / 2,
         z0, z1, "white", "window")
    wbox(f"{prefix} Frame R", b - jamb, b, pos - depth / 2, pos + depth / 2,
         z0, z1, "white", "window")
    wbox(f"{prefix} Frame Head", a, b, pos - depth / 2, pos + depth / 2,
         z1 - jamb, z1, "white", "window")
    wbox(f"{prefix} Frame Foot", a, b, pos - depth / 2, pos + depth / 2,
         z0, z0 + jamb, "white", "window")
    wbox(f"{prefix} Sill", a - 0.05, b + 0.05, pos - t / 2 - 0.06,
         pos + t / 2 + 0.06, z0 - 0.05, z0, "stone", "window")
    wbox(f"{prefix} Glass", a + jamb, b - jamb, pos - 0.012, pos + 0.012,
         z0 + jamb, z1 - jamb, "glass", "window")

    span = b - a
    bars = max(0, int(round(span / 1.0)) - 1)
    for i in range(bars):
        u = a + span * (i + 1) / (bars + 1)
        wbox(f"{prefix} Mullion {i + 1}", u - 0.02, u + 0.02,
             pos - 0.02, pos + 0.02, z0 + jamb, z1 - jamb, "white", "window")


def door_frame(plan, prefix, horizontal, pos, a, b, t):
    depth = t + 0.04
    def dbox(name, u0, u1, v0, v1, zz0, zz1):
        if horizontal:
            box(plan, name, u0, u1, v0, v1, zz0, zz1, "white",
                group=f"Door {prefix}", kind="door")
        else:
            box(plan, name, v0, v1, u0, u1, zz0, zz1, "white",
                group=f"Door {prefix}", kind="door")
    dbox(f"{prefix} Frame L", a, a + 0.03, pos - depth / 2, pos + depth / 2, 0, 2.14)
    dbox(f"{prefix} Frame R", b - 0.03, b, pos - depth / 2, pos + depth / 2, 0, 2.14)
    dbox(f"{prefix} Frame Head", a, b, pos - depth / 2, pos + depth / 2, 2.10, 2.14)


def door_leaf(plan, name, hx, hy, angle, width, z0, z1, mat, room, glass=False):
    """Hinged leaf: hinge at (hx,hy), opens along `angle` (radians)."""
    ux, uy = math.cos(angle), math.sin(angle)
    vx, vy = -math.sin(angle), math.cos(angle)
    grp = f"Door {name}"

    def at(s, t):
        return hx + ux * s + vx * t, hy + uy * s + vy * t

    if not glass:
        cx, cy = at(width / 2, 0)
        rbox(plan, f"{name} Leaf", cx, cy, width - 0.02, 0.045, z0, z1,
             angle, mat, group=grp, room=room, kind="door")
    else:
        stile = 0.07
        for tag, s in (("L", stile / 2), ("R", width - stile / 2)):
            cx, cy = at(s, 0)
            rbox(plan, f"{name} Stile {tag}", cx, cy, stile, 0.05, z0, z1,
                 angle, mat, group=grp, room=room, kind="door")
        for tag, zz0, zz1 in (("Foot", z0, z0 + 0.28), ("Head", z1 - 0.09, z1)):
            cx, cy = at(width / 2, 0)
            rbox(plan, f"{name} Rail {tag}", cx, cy, width - 2 * stile, 0.05,
                 zz0, zz1, angle, mat, group=grp, room=room, kind="door")
        cx, cy = at(width / 2, 0)
        rbox(plan, f"{name} Glass", cx, cy, width - 2 * stile,
             0.02, z0 + 0.28, z1 - 0.09, angle, "glass",
             group=grp, room=room, kind="door")

    hxp, hyp = at(width - 0.12, 0.055)
    cyl(plan, f"{name} Handle", hxp, hyp, 0.98, 1.12, 0.014, "metal",
        group=grp, room=room, kind="door")


# ------------------------------------------------------------------ rooms


def shell(plan):
    # base slab + balcony slab
    box(plan, "Foundation Slab", -0.12, 12.12, -0.12, 9.12, -0.20, 0.0,
        "concrete", group="Shell", kind="slab")
    box(plan, "Balcony Slab", 3.70, 6.30, -1.50, 0.02, -0.15, 0.0,
        "concrete", group="Balcony", room="balcony", kind="slab")

    # floor finishes
    box(plan, "Living Floor", 0.12, 9.14, 0.12, 5.34, 0.0, FOOT,
        "floor_wood", group="Floors", room="living", kind="floor")
    box(plan, "Bedroom Floor", 0.12, 6.14, 5.46, 8.88, 0.0, FOOT,
        "carpet", group="Floors", room="bedroom", kind="floor")
    box(plan, "Office Floor", 6.26, 11.88, 5.46, 8.88, 0.0, FOOT,
        "floor_wood2", group="Floors", room="office", kind="floor")
    box(plan, "Bathroom Floor", 9.26, 11.88, 0.12, 5.34, 0.0, FOOT,
        "tile", group="Floors", room="bathroom", kind="floor")

    # exterior walls (openings: start, end, sill, head)
    wall_x(plan, "Wall South", 0, EXT, 0, 12, [
        (1.2, 2.4, 0.90, 2.20),     # kitchen window
        (4.0, 6.0, 0.00, 2.20),     # balcony french door
        (7.6, 8.6, 0.00, 2.10),     # entrance
        (9.8, 11.0, 1.10, 2.00),    # bathroom window
    ])
    wall_x(plan, "Wall North", 9, EXT, 0, 12, [
        (2.0, 4.2, 0.90, 2.20),     # bedroom window
        (8.6, 10.6, 0.90, 2.20),    # office window
    ])
    wall_y(plan, "Wall West", 0, EXT, 0, 9, [
        (0.6, 1.8, 1.00, 2.20),     # kitchen window over the sink
    ])
    wall_y(plan, "Wall East", 12, EXT, 0, 9, [
        (6.5, 8.1, 0.90, 2.20),     # office window
    ])

    # interior walls
    wall_x(plan, "Wall Mid", 5.4, INT, 0, 12, [
        (4.7, 5.6, 0.0, 2.10),      # bedroom door
        (10.2, 11.1, 0.0, 2.10),    # office door
    ])
    wall_y(plan, "Wall Bed Office", 6.2, INT, 5.4, 9, [])
    wall_y(plan, "Wall Bath", 9.2, INT, 0, 5.4, [
        (1.0, 1.9, 0.0, 2.10),      # bathroom door
    ])

    # accent panel on the TV wall (living side, split around the bathroom door)
    box(plan, "Accent Panel A", 9.14, 9.155, 0.20, 1.00, 0.03, 2.70,
        "accent", group="Accent", room="living", kind="art")
    box(plan, "Accent Panel B", 9.14, 9.155, 1.90, 5.20, 0.03, 2.70,
        "accent", group="Accent", room="living", kind="art")

    # windows
    window(plan, "Kitchen S", True, 0, 1.2, 2.4, 0.90, 2.20, EXT)
    window(plan, "Bath S", True, 0, 9.8, 11.0, 1.10, 2.00, EXT)
    window(plan, "Bedroom N", True, 9, 2.0, 4.2, 0.90, 2.20, EXT)
    window(plan, "Office N", True, 9, 8.6, 10.6, 0.90, 2.20, EXT)
    window(plan, "Kitchen W", False, 0, 0.6, 1.8, 1.00, 2.20, EXT)
    window(plan, "Office E", False, 12, 6.5, 8.1, 0.90, 2.20, EXT)

    # door frames
    door_frame(plan, "Entrance", True, 0, 7.6, 8.6, EXT)
    door_frame(plan, "Bedroom", True, 5.4, 4.7, 5.6, INT)
    door_frame(plan, "Office", True, 5.4, 10.2, 11.1, INT)
    door_frame(plan, "Bathroom", False, 9.2, 1.0, 1.9, INT)

    # door leaves
    door_leaf(plan, "Entrance Door", 7.6, 0.0, 0.0, 0.98, 0.03, 2.08, "wood", "living")
    door_leaf(plan, "Bedroom Door", 4.7, 5.46, math.pi / 2, 0.88, 0.03, 2.06, "wood_light", "bedroom")
    door_leaf(plan, "Office Door", 11.1, 5.46, math.pi / 2, 0.88, 0.03, 2.06, "wood_light", "office")
    door_leaf(plan, "Bathroom Door", 9.26, 1.0, math.radians(80), 0.88, 0.03, 2.06, "wood_light", "bathroom")
    door_leaf(plan, "Balcony Door L", 4.0, 0.0, math.radians(-95), 0.98, 0.03, 2.15, "wood_light", "balcony", glass=True)
    door_leaf(plan, "Balcony Door R", 6.0, 0.0, math.radians(-85), 0.98, 0.03, 2.15, "wood_light", "balcony", glass=True)

    # balcony railing
    box(plan, "Balcony Rail Glass S", 3.75, 6.25, -1.50, -1.47, 0.05, 1.05,
        "glass", group="Balcony", room="balcony", kind="fixture")
    box(plan, "Balcony Rail Glass W", 3.70, 3.73, -1.47, -0.02, 0.05, 1.05,
        "glass", group="Balcony", room="balcony", kind="fixture")
    box(plan, "Balcony Rail Glass E", 6.27, 6.30, -1.47, -0.02, 0.05, 1.05,
        "glass", group="Balcony", room="balcony", kind="fixture")
    for i, x in enumerate((3.75, 4.38, 5.0, 5.62, 6.25)):
        cyl(plan, f"Balcony Rail Post {i + 1}", x, -1.485, 0.0, 1.11, 0.025,
            "metal", group="Balcony", room="balcony", kind="fixture")
    box(plan, "Balcony Handrail S", 3.72, 6.28, -1.51, -1.46, 1.05, 1.11,
        "metal", group="Balcony", room="balcony", kind="fixture")
    box(plan, "Balcony Handrail W", 3.70, 3.75, -1.51, -0.02, 1.05, 1.11,
        "metal", group="Balcony", room="balcony", kind="fixture")
    box(plan, "Balcony Handrail E", 6.25, 6.30, -1.51, -0.02, 1.05, 1.11,
        "metal", group="Balcony", room="balcony", kind="fixture")


# ------------------------------------------------------------------ kitchen


def kitchen(plan):
    box(plan, "Kitchen Base", 0.12, 0.86, 0.30, 3.30, 0.03, 0.90,
        "cabinet", group="Kitchen", room="living")
    box(plan, "Kitchen Counter", 0.12, 0.90, 0.28, 3.32, 0.90, 0.94,
        "stone", group="Kitchen", room="living")
    box(plan, "Kitchen Sink", 0.26, 0.72, 0.95, 1.55, 0.941, 0.947,
        "metal", group="Kitchen", room="living")
    cyl(plan, "Kitchen Faucet", 0.22, 1.25, 0.94, 1.22, 0.018, "metal",
        group="Kitchen", room="living")
    cylx(plan, "Kitchen Spout", 0.22, 0.40, 1.25, 1.20, 0.015, "metal",
         group="Kitchen", room="living")
    box(plan, "Kitchen Cooktop", 0.16, 0.84, 2.18, 2.88, 0.94, 0.965,
        "black", group="Kitchen", room="living")
    for i, (bx, by) in enumerate(((0.34, 2.33), (0.66, 2.33),
                                  (0.34, 2.73), (0.66, 2.73))):
        cyl(plan, f"Kitchen Burner {i + 1}", bx, by, 0.965, 0.975, 0.085,
            "metal", group="Kitchen", room="living")
    box(plan, "Kitchen Hood", 0.12, 0.60, 2.15, 2.90, 1.30, 1.45,
        "metal", group="Kitchen", room="living")
    box(plan, "Kitchen Duct", 0.22, 0.44, 2.38, 2.66, 2.30, 2.80,
        "metal", group="Kitchen", room="living")
    box(plan, "Kitchen Upper Cabinet", 0.12, 0.48, 2.28, 3.30, 1.55, 2.30,
        "cabinet", group="Kitchen", room="living")
    cyl(plan, "Kitchen Upper Handle A", 0.49, 2.36, 1.62, 2.02, 0.010,
        "metal", group="Kitchen", room="living")
    cyl(plan, "Kitchen Upper Handle B", 0.49, 3.22, 1.62, 2.02, 0.010,
        "metal", group="Kitchen", room="living")
    box(plan, "Kitchen Fridge", 0.12, 0.90, 3.52, 4.30, 0.03, 1.92,
        "appliance", group="Kitchen", room="living")
    cyl(plan, "Kitchen Fridge Handle A", 0.93, 3.62, 0.45, 0.85, 0.014,
        "metal", group="Kitchen", room="living")
    cyl(plan, "Kitchen Fridge Handle B", 0.93, 3.62, 1.00, 1.45, 0.014,
        "metal", group="Kitchen", room="living")
    for i, y in enumerate((0.8, 1.8)):
        cyl(plan, f"Kitchen Pendant Cord {i + 1}", 0.55, y, 2.30, 2.80, 0.008,
            "black", group="Kitchen", room="living", kind="fixture")
        cone(plan, f"Kitchen Pendant Shade {i + 1}", 0.55, y, 2.22, 0.13, 0.16,
             "black", group="Kitchen", room="living", kind="fixture")


# ------------------------------------------------------------------ dining


def dining(plan):
    tx, ty = 3.35, 2.45
    cyl(plan, "Dining Table Top", tx, ty, 0.72, 0.77, 0.65, "wood",
        group="Dining", room="living")
    cyl(plan, "Dining Table Leg", tx, ty, 0.07, 0.72, 0.07, "black",
        group="Dining", room="living")
    cyl(plan, "Dining Table Base", tx, ty, 0.03, 0.07, 0.32, "black",
        group="Dining", room="living")
    cyl(plan, "Dining Table Runner", tx, ty, 0.771, 0.775, 0.20, "fabric",
        group="Dining", room="living")

    for i, deg in enumerate((45, 135, 225, 315)):
        theta = math.radians(deg)
        cx = tx + 0.95 * math.cos(theta)
        cy = ty + 0.95 * math.sin(theta)
        phi = theta + math.pi / 2
        grp = f"Dining Chair {i + 1}"
        rbox(plan, f"{grp} Seat", cx, cy, 0.45, 0.45, 0.44, 0.49, phi,
             "wood_light", group=grp, room="living")
        rbox(plan, f"{grp} Back", cx + 0.19 * math.cos(theta),
             cy + 0.19 * math.sin(theta), 0.45, 0.04, 0.49, 0.95, phi,
             "wood_light", group=grp, room="living")
        for j, (sx, sy) in enumerate(((-0.16, -0.16), (0.16, -0.16),
                                      (-0.16, 0.16), (0.16, 0.16))):
            lx = cx + sx * math.cos(phi) - sy * math.sin(phi)
            ly = cy + sx * math.sin(phi) + sy * math.cos(phi)
            rbox(plan, f"{grp} Leg {j + 1}", lx, ly, 0.04, 0.04, 0.03, 0.44,
                 phi, "black", group=grp, room="living")


# ------------------------------------------------------------------ living


def living(plan):
    box(plan, "Living Rug", 6.90, 9.05, 2.35, 4.95, 0.031, 0.050,
        "rug_blue", group="Living Rug", room="living", kind="rug")
    box(plan, "Entry Mat", 7.70, 8.50, 0.20, 0.75, 0.031, 0.050,
        "fabric", group="Entry Mat", room="living", kind="rug")

    # sofa facing the TV wall (+X)
    box(plan, "Sofa Base", 6.25, 7.25, 2.55, 4.75, 0.12, 0.45, "sofa",
        group="Sofa", room="living")
    for i, (lx, ly) in enumerate(((6.31, 2.61), (7.19, 2.61),
                                  (6.31, 4.69), (7.19, 4.69))):
        box(plan, f"Sofa Leg {i + 1}", lx - 0.03, lx + 0.03, ly - 0.03,
            ly + 0.03, 0.03, 0.12, "black", group="Sofa", room="living")
    box(plan, "Sofa Cushion A", 6.30, 7.16, 2.62, 3.60, 0.45, 0.60,
        "sofa", group="Sofa", room="living")
    box(plan, "Sofa Cushion B", 6.30, 7.16, 3.70, 4.68, 0.45, 0.60,
        "sofa", group="Sofa", room="living")
    box(plan, "Sofa Back", 6.25, 6.52, 2.55, 4.75, 0.45, 1.08,
        "sofa", group="Sofa", room="living")
    box(plan, "Sofa Arm A", 6.25, 7.25, 2.55, 2.73, 0.45, 0.86,
        "sofa", group="Sofa", room="living")
    box(plan, "Sofa Arm B", 6.25, 7.25, 4.57, 4.75, 0.45, 0.86,
        "sofa", group="Sofa", room="living")
    box(plan, "Sofa Pillow A", 6.60, 6.76, 2.95, 3.35, 0.58, 0.96,
        "orange", group="Sofa", room="living")
    box(plan, "Sofa Pillow B", 6.60, 6.76, 3.95, 4.35, 0.58, 0.96,
        "fabric", group="Sofa", room="living")
    box(plan, "Sofa Throw", 6.55, 6.95, 4.57, 4.75, 0.86, 0.89,
        "orange", group="Sofa", room="living")

    # coffee table
    box(plan, "Coffee Table Top", 7.55, 8.45, 3.10, 4.20, 0.40, 0.45,
        "wood", group="Coffee Table", room="living")
    box(plan, "Coffee Table Shelf", 7.62, 8.38, 3.17, 4.13, 0.15, 0.18,
        "wood_light", group="Coffee Table", room="living")
    for i, (lx, ly) in enumerate(((7.60, 3.15), (8.40, 3.15),
                                  (7.60, 4.15), (8.40, 4.15))):
        box(plan, f"Coffee Table Leg {i + 1}", lx - 0.025, lx + 0.025,
            ly - 0.025, ly + 0.025, 0.03, 0.40, "black",
            group="Coffee Table", room="living")
    box(plan, "Coffee Table Book A", 7.70, 7.95, 3.35, 3.75, 0.45, 0.48,
        "accent", group="Coffee Table", room="living")
    box(plan, "Coffee Table Book B", 7.70, 7.93, 3.40, 3.70, 0.48, 0.505,
        "paper", group="Coffee Table", room="living")
    cyl(plan, "Coffee Table Bowl", 8.15, 3.85, 0.45, 0.50, 0.10, "white",
        group="Coffee Table", room="living")

    # TV wall
    box(plan, "TV Console", 8.62, 9.14, 2.95, 4.45, 0.03, 0.45, "wood",
        group="TV", room="living")
    box(plan, "TV Console Drawer A", 8.60, 8.62, 3.00, 3.65, 0.10, 0.22,
        "black", group="TV", room="living")
    box(plan, "TV Console Drawer B", 8.60, 8.62, 3.75, 4.40, 0.10, 0.22,
        "black", group="TV", room="living")
    box(plan, "TV Panel", 9.05, 9.13, 3.05, 4.35, 1.05, 1.75, "black",
        group="TV", room="living", kind="decor")
    box(plan, "TV Screen", 9.04, 9.06, 3.09, 4.31, 1.09, 1.71, "screen",
        group="TV", room="living", kind="decor")
    box(plan, "TV Mount", 9.13, 9.145, 3.30, 4.10, 1.30, 1.50, "black",
        group="TV", room="living", kind="decor")

    # floor lamp
    cyl(plan, "Living Floor Lamp Base", 6.95, 4.98, 0.03, 0.06, 0.15,
        "black", group="Living Lamp", room="living")
    cyl(plan, "Living Floor Lamp Pole", 6.95, 4.98, 0.06, 1.62, 0.018,
        "black", group="Living Lamp", room="living")
    cyl(plan, "Living Floor Lamp Shade", 6.95, 4.98, 1.55, 1.80, 0.17,
        "fabric", group="Living Lamp", room="living")

    # plant by the balcony door
    cyl(plan, "Living Plant Pot", 3.45, 0.90, 0.03, 0.38, 0.18, "stone",
        group="Living Plant", room="living")
    ball(plan, "Living Plant Leaves A", 3.45, 0.90, 0.62, 0.22, 0.22, 0.26,
         "green", group="Living Plant", room="living")
    ball(plan, "Living Plant Leaves B", 3.30, 0.82, 0.86, 0.16, 0.16, 0.20,
         "green_dark", group="Living Plant", room="living")
    ball(plan, "Living Plant Leaves C", 3.60, 0.98, 0.90, 0.15, 0.15, 0.18,
         "green", group="Living Plant", room="living")

    # art on the mid wall (living side)
    box(plan, "Living Art Frame", 7.20, 8.40, 5.30, 5.34, 1.35, 2.15,
        "black", group="Living Art", room="living", kind="art")
    box(plan, "Living Art Canvas", 7.26, 8.34, 5.29, 5.30, 1.41, 2.09,
        "orange", group="Living Art", room="living", kind="art")

    cyl(plan, "Living Ceiling Light", 4.60, 3.40, 2.72, 2.78, 0.20,
        "white", group="Living Light", room="living", kind="fixture")


# ------------------------------------------------------------------ bedroom


def bedroom(plan):
    box(plan, "Bedroom Rug", 1.30, 4.10, 7.10, 8.85, 0.031, 0.048,
        "rug_red", group="Bedroom Rug", room="bedroom", kind="rug")
    box(plan, "Bed Frame", 1.72, 3.68, 6.72, 8.85, 0.03, 0.34, "wood",
        group="Bed", room="bedroom")
    box(plan, "Bed Mattress", 1.78, 3.62, 6.78, 8.80, 0.34, 0.54,
        "bedding", group="Bed", room="bedroom")
    box(plan, "Bed Duvet", 1.76, 3.64, 7.05, 8.60, 0.54, 0.63, "blue",
        group="Bed", room="bedroom")
    box(plan, "Bed Pillow A", 2.00, 2.55, 8.35, 8.70, 0.63, 0.76,
        "white", group="Bed", room="bedroom")
    box(plan, "Bed Pillow B", 2.85, 3.40, 8.35, 8.70, 0.63, 0.76,
        "white", group="Bed", room="bedroom")
    box(plan, "Bed Headboard", 1.65, 3.75, 8.84, 8.88, 0.03, 1.15,
        "wood_light", group="Bed", room="bedroom")
    box(plan, "Bed Bench", 2.05, 3.35, 6.25, 6.60, 0.32, 0.45,
        "fabric", group="Bed", room="bedroom")
    for i, (lx, ly) in enumerate(((2.10, 6.30), (3.30, 6.30),
                                  (2.10, 6.55), (3.30, 6.55))):
        box(plan, f"Bed Bench Leg {i + 1}", lx - 0.025, lx + 0.025,
            ly - 0.02, ly + 0.02, 0.03, 0.32, "black",
            group="Bed", room="bedroom")

    for i, (x0, x1) in enumerate(((1.10, 1.55), (3.85, 4.30))):
        grp = f"Nightstand {i + 1}"
        box(plan, f"{grp} Body", x0, x1, 8.30, 8.75, 0.03, 0.50,
            "wood", group=grp, room="bedroom")
        box(plan, f"{grp} Drawer", x0 + 0.03, x1 - 0.03, 8.27, 8.30,
            0.14, 0.28, "wood_light", group=grp, room="bedroom")
        ball(plan, f"{grp} Knob", (x0 + x1) / 2, 8.26, 0.21, 0.02, 0.02, 0.02,
             "metal", group=grp, room="bedroom")
    for i, lx in enumerate((1.325, 4.075)):
        grp = f"Bed Lamp {i + 1}"
        cyl(plan, f"{grp} Base", lx, 8.52, 0.50, 0.54, 0.07, "black",
            group=grp, room="bedroom")
        cyl(plan, f"{grp} Pole", lx, 8.52, 0.54, 0.74, 0.015, "black",
            group=grp, room="bedroom")
        cone(plan, f"{grp} Shade", lx, 8.52, 0.83, 0.14, 0.22, "fabric",
             flip=True, group=grp, room="bedroom")

    box(plan, "Wardrobe", 0.12, 0.74, 6.00, 8.20, 0.03, 2.38,
        "wood_light", group="Wardrobe", room="bedroom")
    box(plan, "Wardrobe Door A", 0.74, 0.76, 6.03, 7.07, 0.10, 2.31,
        "wood", group="Wardrobe", room="bedroom")
    box(plan, "Wardrobe Door B", 0.74, 0.76, 7.13, 8.17, 0.10, 2.31,
        "wood", group="Wardrobe", room="bedroom")
    cyl(plan, "Wardrobe Handle A", 0.78, 7.05, 1.00, 1.30, 0.012, "metal",
        group="Wardrobe", room="bedroom")
    cyl(plan, "Wardrobe Handle B", 0.78, 7.15, 1.00, 1.30, 0.012, "metal",
        group="Wardrobe", room="bedroom")

    box(plan, "Dresser", 5.55, 6.14, 7.00, 8.20, 0.03, 0.88, "wood",
        group="Dresser", room="bedroom")
    for i, (z0, z1) in enumerate(((0.12, 0.30), (0.33, 0.51), (0.54, 0.72))):
        box(plan, f"Dresser Drawer {i + 1}", 5.53, 5.55, 7.04, 8.16,
            z0, z1, "wood_light", group="Dresser", room="bedroom")
        ball(plan, f"Dresser Knob {i + 1}", 5.51, 7.60, (z0 + z1) / 2,
             0.02, 0.02, 0.02, "metal", group="Dresser", room="bedroom")
    box(plan, "Bedroom Mirror", 6.10, 6.14, 7.05, 7.95, 1.05, 1.85,
        "mirror", group="Bedroom Mirror", room="bedroom", kind="decor")

    # reading corner
    box(plan, "Armchair Base", 2.30, 2.90, 5.65, 6.20, 0.12, 0.35,
        "fabric", group="Armchair", room="bedroom")
    box(plan, "Armchair Seat", 2.33, 2.87, 5.68, 6.17, 0.35, 0.47,
        "fabric", group="Armchair", room="bedroom")
    box(plan, "Armchair Back", 2.30, 2.90, 5.65, 5.78, 0.47, 0.98,
        "fabric", group="Armchair", room="bedroom")
    box(plan, "Armchair Arm A", 2.30, 2.42, 5.78, 6.20, 0.47, 0.72,
        "fabric", group="Armchair", room="bedroom")
    box(plan, "Armchair Arm B", 2.78, 2.90, 5.78, 6.20, 0.47, 0.72,
        "fabric", group="Armchair", room="bedroom")
    for i, (lx, ly) in enumerate(((2.34, 5.69), (2.86, 5.69),
                                  (2.34, 6.16), (2.86, 6.16))):
        box(plan, f"Armchair Leg {i + 1}", lx - 0.02, lx + 0.02,
            ly - 0.02, ly + 0.02, 0.03, 0.12, "black",
            group="Armchair", room="bedroom")
    cyl(plan, "Bedroom Floor Lamp Base", 3.55, 6.10, 0.03, 0.06, 0.14,
        "black", group="Bedroom Lamp", room="bedroom")
    cyl(plan, "Bedroom Floor Lamp Pole", 3.55, 6.10, 0.06, 1.55, 0.018,
        "black", group="Bedroom Lamp", room="bedroom")
    cyl(plan, "Bedroom Floor Lamp Shade", 3.55, 6.10, 1.48, 1.73, 0.16,
        "fabric", group="Bedroom Lamp", room="bedroom")

    box(plan, "Bedroom Art Frame", 2.20, 3.20, 8.85, 8.88, 1.35, 1.95,
        "black", group="Bedroom Art", room="bedroom", kind="art")
    box(plan, "Bedroom Art Canvas", 2.26, 3.14, 8.84, 8.85, 1.41, 1.89,
        "rug_blue", group="Bedroom Art", room="bedroom", kind="art")
    cyl(plan, "Bedroom Ceiling Light", 3.10, 7.40, 2.72, 2.78, 0.18,
        "white", group="Bedroom Light", room="bedroom", kind="fixture")


# ------------------------------------------------------------------ office


def office(plan):
    box(plan, "Office Rug", 7.00, 9.10, 6.70, 8.00, 0.031, 0.048,
        "rug_blue", group="Office Rug", room="office", kind="rug")
    box(plan, "Desk Top", 6.70, 8.95, 8.18, 8.86, 0.72, 0.76, "wood",
        group="Desk", room="office")
    box(plan, "Desk Modesty", 6.80, 8.85, 8.78, 8.82, 0.32, 0.72,
        "wood_light", group="Desk", room="office")
    for i, (lx, ly) in enumerate(((6.75, 8.23), (8.90, 8.23),
                                  (6.75, 8.81), (8.90, 8.81))):
        box(plan, f"Desk Leg {i + 1}", lx - 0.025, lx + 0.025,
            ly - 0.025, ly + 0.025, 0.03, 0.72, "black",
            group="Desk", room="office")

    # task chair
    cyl(plan, "Office Chair Base", 7.85, 7.55, 0.03, 0.07, 0.26, "black",
        group="Office Chair", room="office")
    cyl(plan, "Office Chair Pole", 7.85, 7.55, 0.07, 0.40, 0.035, "black",
        group="Office Chair", room="office")
    cyl(plan, "Office Chair Seat", 7.85, 7.55, 0.40, 0.47, 0.24, "black",
        group="Office Chair", room="office")
    box(plan, "Office Chair Back", 7.66, 8.04, 7.34, 7.39, 0.47, 0.99,
        "black", group="Office Chair", room="office")

    # monitor, keyboard, mouse, lamp
    box(plan, "Monitor Stand", 7.60, 7.90, 8.60, 8.75, 0.76, 0.78,
        "black", group="Desk", room="office")
    box(plan, "Monitor Pole", 7.70, 7.80, 8.66, 8.70, 0.78, 0.95,
        "black", group="Desk", room="office")
    box(plan, "Monitor Screen", 7.40, 8.30, 8.66, 8.70, 0.95, 1.32,
        "screen", group="Desk", room="office")
    box(plan, "Keyboard", 7.50, 8.10, 8.25, 8.42, 0.76, 0.785,
        "black", group="Desk", room="office")
    ball(plan, "Mouse", 8.30, 8.33, 0.772, 0.035, 0.05, 0.018,
         "black", group="Desk", room="office")
    cyl(plan, "Desk Lamp Base", 8.62, 8.55, 0.76, 0.79, 0.07, "black",
        group="Desk", room="office")
    cyl(plan, "Desk Lamp Arm", 8.62, 8.55, 0.79, 1.22, 0.012, "black",
        group="Desk", room="office")
    cone(plan, "Desk Lamp Shade", 8.62, 8.48, 1.28, 0.11, 0.12, "black",
         group="Desk", room="office")

    # bookshelf with books
    box(plan, "Bookshelf", 6.45, 7.85, 5.47, 5.77, 0.03, 2.10, "wood",
        group="Bookshelf", room="office")
    for i, z in enumerate((0.42, 0.92, 1.42, 1.92)):
        box(plan, f"Bookshelf Shelf {i + 1}", 6.47, 7.83, 5.49, 5.75,
            z - 0.03, z, "wood_light", group="Bookshelf", room="office")
    book_colors = ("rug_red", "accent", "paper", "blue", "orange",
                   "green", "fabric", "rug_blue")
    for i in range(9):
        shelf = i // 3
        z = 0.45 + shelf * 0.5
        x = 6.55 + (i % 3) * 0.24
        h = 0.28 + 0.02 * (i % 3)
        box(plan, f"Bookshelf Book {i + 1}", x, x + 0.06, 5.52, 5.72,
            z, z + h, book_colors[i % len(book_colors)],
            group="Bookshelf", room="office")

    # plant + art
    cyl(plan, "Office Plant Pot", 11.45, 8.55, 0.03, 0.35, 0.17, "stone",
        group="Office Plant", room="office")
    ball(plan, "Office Plant Leaves A", 11.45, 8.55, 0.58, 0.20, 0.20, 0.25,
         "green", group="Office Plant", room="office")
    ball(plan, "Office Plant Leaves B", 11.30, 8.42, 0.83, 0.14, 0.14, 0.18,
         "green_dark", group="Office Plant", room="office")
    box(plan, "Office Art Frame", 6.26, 6.29, 6.60, 7.60, 1.40, 2.00,
        "black", group="Office Art", room="office", kind="art")
    box(plan, "Office Art Canvas", 6.29, 6.30, 6.66, 7.54, 1.46, 1.94,
        "green", group="Office Art", room="office", kind="art")
    cyl(plan, "Office Ceiling Light", 9.30, 7.20, 2.72, 2.78, 0.18,
        "white", group="Office Light", room="office", kind="fixture")


# ------------------------------------------------------------------ bathroom


def bathroom(plan):
    box(plan, "Vanity", 9.50, 11.05, 4.72, 5.32, 0.03, 0.85,
        "wood_light", group="Vanity", room="bathroom")
    box(plan, "Vanity Counter", 9.46, 11.09, 4.68, 5.34, 0.85, 0.89,
        "stone", group="Vanity", room="bathroom")
    box(plan, "Vanity Basin", 10.05, 10.55, 4.85, 5.15, 0.891, 0.897,
        "white", group="Vanity", room="bathroom")
    cyl(plan, "Vanity Faucet", 10.30, 5.20, 0.89, 1.10, 0.015, "metal",
        group="Vanity", room="bathroom")
    cyly(plan, "Vanity Spout", 5.06, 5.20, 10.30, 1.08, 0.013, "metal",
         group="Vanity", room="bathroom")
    box(plan, "Bathroom Mirror", 9.60, 10.95, 5.32, 5.34, 1.10, 1.90,
        "mirror", group="Bathroom Mirror", room="bathroom", kind="decor")

    # toilet
    box(plan, "Toilet Tank", 11.58, 11.88, 2.02, 2.58, 0.03, 0.80,
        "white", group="Toilet", room="bathroom")
    cyl(plan, "Toilet Bowl", 11.35, 2.30, 0.03, 0.42, 0.21, "white",
        group="Toilet", room="bathroom")
    cyl(plan, "Toilet Seat", 11.35, 2.30, 0.42, 0.46, 0.235, "white",
        group="Toilet", room="bathroom")
    box(plan, "Toilet Button", 11.68, 11.78, 2.26, 2.34, 0.80, 0.815,
        "metal", group="Toilet", room="bathroom")

    # bathtub
    box(plan, "Tub Base", 10.62, 11.88, 3.10, 4.68, 0.03, 0.12,
        "white", group="Tub", room="bathroom")
    box(plan, "Tub Side W", 10.62, 10.70, 3.10, 4.68, 0.12, 0.55,
        "white", group="Tub", room="bathroom")
    box(plan, "Tub Side E", 11.80, 11.88, 3.10, 4.68, 0.12, 0.55,
        "white", group="Tub", room="bathroom")
    box(plan, "Tub Side S", 10.70, 11.80, 3.10, 3.18, 0.12, 0.55,
        "white", group="Tub", room="bathroom")
    box(plan, "Tub Side N", 10.70, 11.80, 4.60, 4.68, 0.12, 0.55,
        "white", group="Tub", room="bathroom")
    box(plan, "Tub Water", 10.70, 11.80, 3.18, 4.60, 0.40, 0.415,
        "water", group="Tub", room="bathroom")
    cyl(plan, "Tub Tap", 10.80, 4.55, 0.55, 0.72, 0.02, "metal",
        group="Tub", room="bathroom")

    # shower
    box(plan, "Shower Tray", 10.55, 11.86, 0.16, 1.44, 0.03, 0.08,
        "tile", group="Shower", room="bathroom")
    box(plan, "Shower Glass W", 10.55, 10.58, 0.16, 1.44, 0.08, 2.00,
        "glass", group="Shower", room="bathroom")
    box(plan, "Shower Glass S", 10.58, 11.86, 1.41, 1.44, 0.08, 2.00,
        "glass", group="Shower", room="bathroom")
    box(plan, "Shower Frame W", 10.55, 10.59, 1.40, 1.45, 0.08, 2.02,
        "metal", group="Shower", room="bathroom")
    box(plan, "Shower Frame S", 11.84, 11.88, 0.14, 1.45, 0.08, 2.02,
        "metal", group="Shower", room="bathroom")
    cyl(plan, "Shower Column", 11.78, 0.40, 0.08, 2.10, 0.02, "metal",
        group="Shower", room="bathroom")
    cylx(plan, "Shower Arm", 11.55, 11.78, 0.40, 2.08, 0.015, "metal",
         group="Shower", room="bathroom")
    cyl(plan, "Shower Head", 11.55, 0.40, 2.04, 2.08, 0.09, "metal",
        group="Shower", room="bathroom")

    # towel rail + mat
    cyly(plan, "Towel Rail", 2.55, 3.25, 9.32, 1.25, 0.012, "metal",
         group="Towel", room="bathroom")
    box(plan, "Towel", 9.28, 9.34, 2.70, 3.10, 1.00, 1.25, "fabric",
        group="Towel", room="bathroom")
    box(plan, "Bath Mat", 9.55, 10.35, 2.55, 3.35, 0.031, 0.050,
        "fabric", group="Bath Mat", room="bathroom", kind="rug")
    cyl(plan, "Bathroom Plant Pot", 9.55, 0.45, 0.03, 0.30, 0.13, "stone",
        group="Bathroom Plant", room="bathroom")
    ball(plan, "Bathroom Plant Leaves", 9.55, 0.45, 0.48, 0.17, 0.17, 0.20,
         "green", group="Bathroom Plant", room="bathroom")
    cyl(plan, "Bathroom Ceiling Light", 10.60, 2.90, 2.72, 2.78, 0.16,
        "white", group="Bathroom Light", room="bathroom", kind="fixture")


# ------------------------------------------------------------------ balcony


def balcony(plan):
    cyl(plan, "Balcony Table Top", 5.00, -0.72, 0.70, 0.74, 0.33, "wood",
        group="Balcony Table", room="balcony")
    cyl(plan, "Balcony Table Pole", 5.00, -0.72, 0.03, 0.70, 0.04, "black",
        group="Balcony Table", room="balcony")
    cyl(plan, "Balcony Table Base", 5.00, -0.72, 0.03, 0.06, 0.22, "black",
        group="Balcony Table", room="balcony")
    for i, x in enumerate((4.42, 5.58)):
        grp = f"Balcony Stool {i + 1}"
        cyl(plan, f"{grp} Seat", x, -0.72, 0.42, 0.48, 0.17, "wood_light",
            group=grp, room="balcony")
        cyl(plan, f"{grp} Pole", x, -0.72, 0.03, 0.42, 0.035, "black",
            group=grp, room="balcony")
        cyl(plan, f"{grp} Base", x, -0.72, 0.03, 0.06, 0.14, "black",
            group=grp, room="balcony")
    cyl(plan, "Balcony Plant Pot", 3.95, -1.20, 0.03, 0.32, 0.15, "stone",
        group="Balcony Plant", room="balcony")
    ball(plan, "Balcony Plant Leaves", 3.95, -1.20, 0.52, 0.20, 0.20, 0.22,
         "green", group="Balcony Plant", room="balcony")


# ------------------------------------------------------------------ audit


ROOMS = {
    "living":   (0.12, 9.14, 0.12, 5.34),
    "bedroom":  (0.12, 6.14, 5.46, 8.88),
    "office":   (6.26, 11.88, 5.46, 8.88),
    "bathroom": (9.26, 11.88, 0.12, 5.34),
}

# free passage in front of a door, inside the room it opens into
CLEARANCES = [
    ("bedroom door", 4.65, 5.65, 5.46, 6.90),
    ("office door", 10.15, 11.15, 5.46, 6.90),
    ("bathroom door", 9.26, 10.40, 0.95, 1.95),
    ("entrance", 7.55, 8.65, 0.12, 1.50),
    ("balcony door", 3.95, 6.05, 0.12, 1.30),
]


def overlap(a, b, eps=0.02):
    ax0, ax1, ay0, ay1, az0, az1 = a
    bx0, bx1, by0, by1, bz0, bz1 = b
    dx = min(ax1, bx1) - max(ax0, bx0)
    dy = min(ay1, by1) - max(ay0, by0)
    dz = min(az1, bz1) - max(az0, bz0)
    return dx > eps and dy > eps and dz > eps


def audit(plan):
    issues = []
    solid = [it for it in plan.items
             if it["kind"] in ("furniture", "fixture", "decor")]

    # every furniture item inside its room (x/y footprint)
    for it in solid:
        room = it["room"]
        if room not in ROOMS:
            continue
        x0, x1, y0, y1 = ROOMS[room]
        a = it["aabb"]
        if (a[0] < x0 - 0.02 or a[1] > x1 + 0.02 or
                a[2] < y0 - 0.02 or a[3] > y1 + 0.02):
            issues.append(f"{it['name']} leaves room {room}: "
                          f"x {a[0]:.2f}..{a[1]:.2f} y {a[2]:.2f}..{a[3]:.2f}")

    # furniture against furniture (same group may touch on purpose)
    for i, a in enumerate(solid):
        for b in solid[i + 1:]:
            if a["group"] == b["group"]:
                continue
            if overlap(a["aabb"], b["aabb"]):
                issues.append(f"overlap: {a['name']} <-> {b['name']}")

    # door passages must stay clear
    for label, x0, x1, y0, y1 in CLEARANCES:
        vol = (x0, x1, y0, y1, 0.10, 2.10)
        for it in solid:
            if it["kind"] == "rug":
                continue
            if overlap(it["aabb"], vol):
                issues.append(f"{label} blocked by {it['name']}")
    return issues


# ------------------------------------------------------------------ verify


def verify(plan, mcp):
    report = {"objects": len(plan.items)}
    listing = mcp.tool("list_objects")
    lines = [ln for ln in listing.splitlines() if ln.strip()]
    report["appObjects"] = len(lines)
    if len(lines) != len(plan.items):
        report["error"] = (f"object count mismatch: app {len(lines)} "
                           f"!= plan {len(plan.items)}")

    # transforms of a few representative objects (name -> pos/scale/rot)
    samples = ["Wall South 2", "Dining Chair 1 Back", "Sofa Base",
               "Bed Frame", "Toilet Tank", "Balcony Rail Glass S"]
    import re
    items = {it["name"]: it for it in plan.items}
    checks = []
    for name in samples:
        it = items.get(name)
        if it is None:
            checks.append((name, "not in plan", True))
            continue
        try:
            txt = mcp.tool("object_info", {"object": name})
        except RuntimeError:
            checks.append((name, "missing in scene", True))
            continue
        pos = scale = None
        for key in ("pos", "scale"):
            mm = re.search(key + r"=([-\d.eE+]+),([-\d.eE+]+),([-\d.eE+]+)", txt)
            if mm:
                val = tuple(float(x) for x in mm.groups())
                if key == "pos":
                    pos = val
                else:
                    scale = val
        if pos is None or scale is None:
            checks.append((name, "unparsed object_info", True))
            continue
        exp_pos, exp_scale = it["center"], tuple(d / 2 for d in it["dims"])
        bad = (max(abs(a - b) for a, b in zip(pos, exp_pos)) > 0.002 or
               max(abs(a - b) for a, b in zip(scale, exp_scale)) > 0.002)
        detail = (f"pos {pos[0]:.2f},{pos[1]:.2f},{pos[2]:.2f} "
                  f"scale {scale[0]:.2f},{scale[1]:.2f},{scale[2]:.2f}")
        checks.append((name, detail, bad))
    report["transformChecks"] = checks
    if any(bad for _, _, bad in checks):
        report["error"] = report.get("error", "transform mismatch")
    return report


def render_views(mcp, out_dir):
    os.makedirs(out_dir, exist_ok=True)
    mcp.tool("set_render_mode", {"mode": "SOLID"})
    mcp.tool("set_view_overlay", {"grid": False, "axes": False,
                                  "shadows": False, "show3dCursor": False,
                                  "solidWireOverlay": "OFF"})

    mcp.tool("set_camera", {"distance": 20.0, "yaw": math.radians(90),
                            "pitch": math.radians(89.0),
                            "tx": 6.0, "ty": 4.5, "tz": 0.4})
    top = os.path.join(out_dir, "apartment_top.png")
    mcp.tool("viewport_screenshot", {"path": top, "width": 1200,
                                     "height": 900, "frame": 0})

    mcp.tool("set_camera", {"distance": 20.0, "yaw": math.radians(38),
                            "pitch": math.radians(32),
                            "tx": 6.0, "ty": 4.3, "tz": 1.0})
    hero = os.path.join(out_dir, "apartment_hero.png")
    mcp.tool("viewport_screenshot", {"path": hero, "width": 1600,
                                     "height": 900, "frame": 0})
    return top, hero


def png_read(path):
    """Decode an 8-bit RGB/RGBA PNG into (w, h, channels, bytes)."""
    import struct
    import zlib
    raw = open(path, "rb").read()
    if raw[:8] != b"\x89PNG\r\n\x1a\n":
        raise ValueError("not a PNG: " + path)
    pos, w, h = 8, 0, 0
    idat, ctype, depth = b"", 0, 0
    while pos < len(raw):
        length = struct.unpack_from(">I", raw, pos)[0]
        kind = raw[pos + 4:pos + 8]
        body = raw[pos + 8:pos + 8 + length]
        pos += 12 + length
        if kind == b"IHDR":
            w, h, depth, ctype = struct.unpack(">IIBB", body[:10])
        elif kind == b"IDAT":
            idat += body
        elif kind == b"IEND":
            break
    if depth != 8 or ctype not in (2, 6):
        raise ValueError(f"unsupported PNG: depth={depth} color={ctype}")
    ch = 4 if ctype == 6 else 3
    stride = w * ch
    data = zlib.decompress(idat)
    out = bytearray()
    prev = bytearray(stride)
    p = 0
    for _ in range(h):
        ftype = data[p]
        p += 1
        line = bytearray(data[p:p + stride])
        p += stride
        for i in range(stride):
            a = line[i - ch] if i >= ch else 0
            b = prev[i]
            c = prev[i - ch] if i >= ch else 0
            if ftype == 1:
                line[i] = (line[i] + a) & 255
            elif ftype == 2:
                line[i] = (line[i] + b) & 255
            elif ftype == 3:
                line[i] = (line[i] + ((a + b) >> 1)) & 255
            elif ftype == 4:
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                pr = a if pa <= pb and pa <= pc else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 255
        out += line
        prev = line
    return w, h, ch, bytes(out)


def image_stats(path):
    """Occupied pixels, bbox and distinct colours, using only the stdlib."""
    w, h, ch, data = png_read(path)
    bg = data[0:3]
    occ = 0
    x0, y0, x1, y1 = w, h, -1, -1
    colors = set()
    for y in range(h):
        row = y * w * ch
        for x in range(w):
            i = row + x * ch
            if data[i:i + 3] != bg:
                occ += 1
                colors.add(data[i:i + 3])
                if x < x0: x0 = x
                if x > x1: x1 = x
                if y < y0: y0 = y
                if y > y1: y1 = y
    return {"w": w, "h": h, "occupied": occ,
            "coverage": round(100.0 * occ / (w * h), 2),
            "bbox": (x0, y0, x1, y1), "colors": len(colors)}


# ------------------------------------------------------------------ main


def main(argv):
    import argparse
    ap = argparse.ArgumentParser(description="Build the MCP apartment demo")
    ap.add_argument("--host", default="127.0.0.1")
    ap.add_argument("--port", type=int, default=8765)
    ap.add_argument("--out-scene", default="assets/scenes/apartment.tdj")
    ap.add_argument("--out-dir", default="build/apartment")
    ap.add_argument("--skip-build", action="store_true",
                    help="reuse the scene in the editor, only audit/render")
    args = ap.parse_args(argv)

    mcp = Mcp(args.host, args.port)
    plan = Plan()
    report = {"error": "skipped"}

    if not args.skip_build:
        print(mcp.tool("new_scene"))
        # the previous scene's animation was 240 frames long; keep this one still
        print(mcp.tool("set_animation",
                       {"frameCount": 1, "fps": 24, "currentFrame": 0}))
        print(mcp.tool("set_frame", {"frame": 0}))
        stages = [
            ("shell", shell), ("kitchen", kitchen), ("dining", dining),
            ("living", living), ("bedroom", bedroom), ("office", office),
            ("bathroom", bathroom), ("balcony", balcony),
        ]
        for label, fn in stages:
            fn(plan)
            plan.flush(mcp, label)

    issues = audit(plan)
    print(f"design objects: {len(plan.items)}")
    counts = {}
    for it in plan.items:
        counts[it["room"] or "shell"] = counts.get(it["room"] or "shell", 0) + 1
    print("per zone:", ", ".join(f"{k} {v}" for k, v in sorted(counts.items())))
    if issues:
        print(f"design audit: {len(issues)} issue(s)")
        for s in issues[:30]:
            print("  ! " + s)
    else:
        print("design audit: clean (rooms, collisions, door clearance)")

    if not args.skip_build:
        report = verify(plan, mcp)
        print("scene:", mcp.tool("scene_info"))
        print("objects:", report["appObjects"], "expected:", report["objects"])
        for name, detail, bad in report["transformChecks"]:
            print(f"  {'BAD' if bad else 'ok '} {name:<22} {detail}")

    top, hero = render_views(mcp, args.out_dir)
    ts = image_stats(top)
    hs = image_stats(hero)
    print(f"top view:  {ts['w']}x{ts['h']} coverage={ts['coverage']}% "
          f"bbox={ts['bbox']} colors={ts['colors']}")
    print(f"hero view: {hs['w']}x{hs['h']} coverage={hs['coverage']}% "
          f"bbox={hs['bbox']} colors={hs['colors']}")
    aspect = 0.0
    if ts["bbox"][2] > ts["bbox"][0] and ts["bbox"][3] > ts["bbox"][1]:
        aspect = (ts["bbox"][2] - ts["bbox"][0]) / (ts["bbox"][3] - ts["bbox"][1])
    print(f"top view footprint aspect: {aspect:.2f} (plan 12.2 x 10.6 = 1.15)")

    if not args.skip_build:
        mcp.tool("set_frame", {"frame": 0})
        os.makedirs(os.path.dirname(args.out_scene), exist_ok=True)
        mcp.tool("scene_save", {"path": args.out_scene})
        print(f"saved {args.out_scene} "
              f"({os.path.getsize(args.out_scene) / 1024:.0f} KiB)")

    mcp.close()
    ok = (not issues and 12 <= ts["coverage"] <= 35 and ts["colors"] > 15
          and not report.get("error"))
    print("APARTMENT CHECK:", "PASS" if ok else "CHECK")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
