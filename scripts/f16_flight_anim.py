#!/usr/bin/env python3
"""Build a realistic F-16 flight animation in the three_d_java editor over MCP.

Workflow (all through the app's MCP TCP server, no GUI clicking):
  1. new_scene + import the glTF/GLB (22 parts, livery textures).
  2. Convert the model from glTF Y-up to the app's Z-up, recenter on its
     bounding-box centre, and bake the transform into every part.
  3. Generate a coordinated climbing 360-degree turn (keys on *every* frame):
     smooth roll-in / roll-out, 4 deg nose-up, helix climb, 50 deg bank.
  4. Load the animation, mark the manoeuvre phases, frame the camera on the
     whole flight path, and save scene + animation files.
  5. Optional: render a few PNGs and report how much the picture changes,
     which proves the flight actually moves on screen.

Usage:
  python scripts/f16_flight_anim.py \
      --glb "D:/20_Models_3D/general_dynamics_f-16d_block_60.glb" \
      --out-anim assets/scenes/f16_flight_anim.json \
      --out-scene assets/scenes/f16_flight.tdj

Requires: the app running with `--mcp-tcp 8765` (or --port).
Pure stdlib (socket, json, math, struct, zlib); no third-party packages.
"""
from __future__ import annotations

import argparse
import json
import math
import hashlib
import os
import re
import socket
import struct
import sys
import zlib

# --------------------------------------------------------------------------- MCP


class Mcp:
    def __init__(self, host: str, port: int) -> None:
        self.s = socket.create_connection((host, port), timeout=120)
        self.s.settimeout(120)
        self.f = self.s.makefile("rw", encoding="utf-8", newline="\n")
        self.id = 0

    def _send(self, method: str, params=None) -> None:
        self.id += 1
        msg = {"jsonrpc": "2.0", "id": self.id, "method": method}
        if params is not None:
            msg["params"] = params
        self.f.write(json.dumps(msg) + "\n")
        self.f.flush()

    def _read(self):
        line = self.f.readline()
        if not line:
            raise RuntimeError("MCP connection closed")
        obj = json.loads(line)
        if "error" in obj:
            raise RuntimeError(str(obj["error"]))
        return obj

    def call(self, method: str, params=None):
        self._send(method, params)
        return self._read().get("result")

    def tool(self, name: str, arguments=None) -> str:
        res = self.call("tools/call", {"name": name, "arguments": arguments or {}})
        content = res.get("content", []) if isinstance(res, dict) else []
        text = content[0].get("text", "") if content else ""
        if isinstance(res, dict) and res.get("isError"):
            raise RuntimeError(f"{name}: {text}")
        return text

    def batch(self, calls) -> list[str]:
        """Pipeline many tool calls on one connection, then read all replies."""
        for name, args in calls:
            self._send("tools/call", {"name": name, "arguments": args or {}})
        self.f.flush()
        out = []
        for name, _ in calls:
            res = self._read().get("result") or {}
            content = res.get("content", [])
            text = content[0].get("text", "") if content else ""
            if res.get("isError"):
                raise RuntimeError(f"{name}: {text}")
            out.append(text)
        return out

    def close(self) -> None:
        try:
            self.f.close()
        finally:
            self.s.close()


# ------------------------------------------------------------------ glTF bbox


def glb_bbox(path: str):
    """Bounding box of a .glb after applying its node hierarchy (world space).

    Used to find the model centre so the aircraft can be recentred on the origin
    (the pivot for all flight rotations).  Returns (min, max) as 3-tuples.
    """
    data = open(path, "rb").read()
    magic, _ver, _len = struct.unpack_from("<III", data, 0)
    if magic != 0x46546C67:
        raise ValueError("not a GLB file")
    off, doc = 12, None
    while off + 8 <= len(data):
        clen, ctype = struct.unpack_from("<II", data, off)
        off += 8
        chunk = data[off : off + clen]
        off += clen
        if ctype == 0x4E4F534A:
            doc = json.loads(chunk.decode("utf-8").rstrip("\x00 "))
    if doc is None:
        raise ValueError("GLB has no JSON chunk")

    def mat_mul(a, b):
        return [sum(a[r * 4 + k] * b[k * 4 + c] for k in range(4)) for r in range(4) for c in range(4)]

    def node_matrix(n):
        if "matrix" in n:
            m = n["matrix"]
            return [m[0], m[4], m[8], m[12], m[1], m[5], m[9], m[13],
                    m[2], m[6], m[10], m[14], m[3], m[7], m[11], m[15]]
        t = n.get("translation", [0, 0, 0])
        x, y, z, w = n.get("rotation", [0, 0, 0, 1])
        s = n.get("scale", [1, 1, 1])
        rot = [1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w),
               2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w),
               2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]
        return [rot[0] * s[0], rot[1] * s[1], rot[2] * s[2], t[0],
                rot[3] * s[0], rot[4] * s[1], rot[5] * s[2], t[1],
                rot[6] * s[0], rot[7] * s[1], rot[8] * s[2], t[2],
                0, 0, 0, 1]

    def apply(m, p):
        return (m[0] * p[0] + m[1] * p[1] + m[2] * p[2] + m[3],
                m[4] * p[0] + m[5] * p[1] + m[6] * p[2] + m[7],
                m[8] * p[0] + m[9] * p[1] + m[10] * p[2] + m[11])

    nodes, meshes, acc = doc["nodes"], doc["meshes"], doc["accessors"]
    lo, hi = [math.inf] * 3, [-math.inf] * 3

    def walk(index, parent):
        node = nodes[index]
        world = mat_mul(parent, node_matrix(node))
        if "mesh" in node:
            for prim in meshes[node["mesh"]].get("primitives", []):
                a = acc[prim["attributes"]["POSITION"]]
                mn, mx = a.get("min"), a.get("max")
                if mn and mx:
                    for cx in (mn[0], mx[0]):
                        for cy in (mn[1], mx[1]):
                            for cz in (mn[2], mx[2]):
                                q = apply(world, (cx, cy, cz))
                                for k in range(3):
                                    lo[k] = min(lo[k], q[k])
                                    hi[k] = max(hi[k], q[k])
        for child in node.get("children", []):
            walk(child, world)

    ident = [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]
    scene = doc.get("scenes", [{}])[doc.get("scene", 0)]
    for root in scene.get("nodes", range(len(nodes))):
        walk(root, ident)
    return tuple(lo), tuple(hi)


# --------------------------------------------------------------- glTF textures


def glb_part_textures(path: str):
    """Per mesh-bearing node, in import order: (node, material, image bytes, mime).

    The importer walks scene roots depth-first and creates one object per mesh
    node, so this list lines up with list_objects.  Images may live in the GLB
    binary chunk or in a data URI.
    """
    data = open(path, "rb").read()
    off, doc, binchunk = 12, None, b""
    while off + 8 <= len(data):
        clen, ctype = struct.unpack_from("<II", data, off)
        off += 8
        chunk = data[off : off + clen]
        off += clen
        if ctype == 0x4E4F534A:
            doc = json.loads(chunk.decode("utf-8").rstrip("\x00 "))
        elif ctype == 0x004E4942:
            binchunk = chunk
    if doc is None:
        raise ValueError("GLB has no JSON chunk")

    materials = doc.get("materials", [])
    textures = doc.get("textures", [])
    images = doc.get("images", [])
    views = doc.get("bufferViews", [])
    nodes = doc.get("nodes", [])
    meshes = doc.get("meshes", [])

    def image_bytes(index):
        img = images[index]
        if "bufferView" in img and binchunk:
            view = views[img["bufferView"]]
            start = view.get("byteOffset", 0)
            stop = start + view["byteLength"]
            return bytes(binchunk[start:stop]), img.get("mimeType", "image/png")
        uri = img.get("uri") or ""
        if uri.startswith("data:"):
            import base64
            head, _, b64 = uri.partition(",")
            return base64.b64decode(b64), head[5:].split(";")[0] or "image/png"
        return None, None

    parts = []

    def walk(index):
        node = nodes[index]
        if "mesh" in node and 0 <= node["mesh"] < len(meshes):
            prims = meshes[node["mesh"]].get("primitives") or []
            if prims:
                mi = prims[0].get("material")
                mat = materials[mi] if mi is not None and 0 <= mi < len(materials) else {}
                name = mat.get("name") or f"material_{mi}"
                blob, mime = None, None
                bct = mat.get("pbrMetallicRoughness", {}).get("baseColorTexture")
                if bct:
                    ti = bct.get("index", -1)
                    if 0 <= ti < len(textures):
                        src = textures[ti].get("source", -1)
                        if 0 <= src < len(images):
                            blob, mime = image_bytes(src)
                parts.append((node.get("name", ""), name, blob, mime))
        for child in node.get("children", []):
            walk(child)

    scene = doc.get("scenes", [{}])[doc.get("scene", 0)]
    for root in scene.get("nodes", range(len(nodes))):
        walk(root)
    return parts


def apply_textures(mcp: "Mcp", objects, glb: str, out_dir: str) -> None:
    """Write the GLB's embedded base-colour images to files and assign them.

    Paths are kept relative to the repo root so the saved .tdj reloads with its
    livery on Windows and Ubuntu alike.
    """
    parts = glb_part_textures(glb)
    if len(parts) != len(objects):
        print(f"  ! {len(parts)} textured nodes vs {len(objects)} objects: textures skipped")
        return
    os.makedirs(out_dir, exist_ok=True)
    calls = []
    seen = {}
    for index, (_node, name, blob, mime) in enumerate(parts):
        if not blob:
            continue
        digest = hashlib.sha1(blob).hexdigest()
        if digest in seen:
            rel = seen[digest]  # shared material: reuse the same file
        else:
            ext = ".jpg" if "jpeg" in (mime or "") else ".png"
            safe = re.sub(r"[^A-Za-z0-9._-]+", "_", name)
            rel = os.path.join(out_dir, f"{index:02d}_{safe}{ext}").replace("\\", "/")
            with open(rel, "wb") as fh:
                fh.write(blob)
            seen[digest] = rel
        calls.append(("set_texture", {"object": objects[index], "path": rel}))
    if calls:
        mcp.batch(calls)
    print(f"applied {len(calls)} livery textures ({len(seen)} files) from {out_dir}")


# --------------------------------------------------------------- flight maths


def smoothstep(u: float) -> float:
    u = max(0.0, min(1.0, u))
    return u * u * (3.0 - 2.0 * u)


def unwrap(prev: float, angle: float) -> float:
    """Keep Euler angles continuous so linear interpolation never spins backwards."""
    while angle - prev > math.pi:
        angle -= 2.0 * math.pi
    while angle - prev < -math.pi:
        angle += 2.0 * math.pi
    return angle


def euler_deg(psi: float, theta: float, phi: float):
    """Aircraft attitude -> the app's Euler XYZ (radians), order Rx*Ry*Rz.

    Local axes after the Y-up -> Z-up fix: right = +X, nose = +Y, up = +Z.
    psi = heading (0 = +Y, positive turns toward +X), theta = pitch up,
    phi = bank right (positive = right wing down).
    """
    ct, st = math.cos(theta), math.sin(theta)
    cp, sp = math.cos(psi), math.sin(psi)
    forward = (sp * ct, cp * ct, st)
    right0 = (cp, -sp, 0.0)
    up0 = (right0[1] * forward[2] - right0[2] * forward[1],
           right0[2] * forward[0] - right0[0] * forward[2],
           right0[0] * forward[1] - right0[1] * forward[0])
    cb, sb = math.cos(phi), math.sin(phi)
    right = tuple(right0[i] * cb - up0[i] * sb for i in range(3))
    up = tuple(up0[i] * cb + right0[i] * sb for i in range(3))
    # rows of the rotation matrix whose columns are (right, forward, up)
    m00, m01, m02 = right[0], forward[0], up[0]
    m10, m11, m12 = right[1], forward[1], up[1]
    m20, m21, m22 = right[2], forward[2], up[2]
    x = math.atan2(-m12, m22)          # rotation about X
    y = math.asin(max(-1.0, min(1.0, m02)))  # rotation about Y
    z = math.atan2(-m01, m00)          # rotation about Z
    return x, y, z


def flight_transform(t: float, duration: float, radius: float,
                     bank_deg: float, climb_deg: float):
    """Coordinated climbing 360 deg turn: position (m) + Euler rotation (rad)."""
    u = t / duration
    arc = 2.0 * math.pi * smoothstep(u)          # swept heading
    ramp = smoothstep(t / 1.2) * smoothstep((duration - t) / 1.2)
    phi = math.radians(bank_deg) * ramp
    theta = math.radians(climb_deg)
    x = radius * math.sin(arc)
    y = radius * (math.cos(arc) - 1.0)
    z = radius * arc * math.tan(theta)           # helix: constant climb angle
    return (x, y, z), (arc, theta, phi)


def build_tracks(objects, frames: int, fps: int, radius: float,
                 bank_deg: float, climb_deg: float, markers):
    duration = frames / fps
    rotations = {o: [0.0, 0.0, 0.0] for o in objects}
    tracks = {o: [] for o in objects}
    for f in range(frames + 1):
        (px, py, pz), (psi, theta, phi) = flight_transform(
            f / fps, duration, radius, bank_deg, climb_deg)
        rx, ry, rz = euler_deg(psi, theta, phi)
        for o in objects:
            prev = rotations[o]
            cur = [unwrap(prev[0], rx), unwrap(prev[1], ry), unwrap(prev[2], rz)]
            rotations[o] = cur
            tracks[o].append({
                "frame": f,
                "px": px, "py": py, "pz": pz,
                "rx": cur[0], "ry": cur[1], "rz": cur[2],
                "sx": 1.0, "sy": 1.0, "sz": 1.0,
            })
    return {
        "frameCount": frames,
        "fps": fps,
        "currentFrame": 0,
        "interpolation": "LINEAR",   # keys on every frame: exact motion
        "markers": markers,
        "tracks": [{"name": o, "keys": keys} for o, keys in tracks.items()],
    }


# ------------------------------------------------------------------ PNG check


def png_size_and_diff(path_a: str, path_b: str):
    """Decode two PNGs (RGB/RGBA, 8-bit) and count changed pixels + their bbox."""
    def decode(path):
        raw = open(path, "rb").read()
        if raw[:8] != b"\x89PNG\r\n\x1a\n":
            raise ValueError("not a PNG")
        pos, w, h = 8, 0, 0
        idat, ctype, depth = b"", 0, 0
        while pos < len(raw):
            length = struct.unpack_from(">I", raw, pos)[0]
            kind = raw[pos + 4 : pos + 8]
            body = raw[pos + 8 : pos + 8 + length]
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
            line = bytearray(data[p : p + stride])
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

    w, h, ch, a = decode(path_a)
    w2, h2, ch2, b = decode(path_b)
    if (w, h, ch) != (w2, h2, ch2):
        raise ValueError("image sizes differ")
    changed = 0
    x0, y0, x1, y1 = w, h, -1, -1
    for y in range(h):
        row = y * w * ch
        for x in range(w):
            i = row + x * ch
            if a[i : i + 3] != b[i : i + 3]:
                changed += 1
                x0, y0 = min(x0, x), min(y0, y)
                x1, y1 = max(x1, x), max(y1, y)
    return w, h, changed, (x0, y0, x1, y1)


# ----------------------------------------------------------------------- main


def parse_objects(listing: str) -> list[str]:
    names = []
    for line in listing.splitlines():
        m = re.match(r"^(.*) \((\d+)v/(\d+)f,", line.strip())
        if m:
            names.append(m.group(1).strip())
    return names


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--host", default="127.0.0.1")
    ap.add_argument("--port", type=int, default=8765)
    ap.add_argument("--glb", default=r"D:\20_Models_3D\general_dynamics_f-16d_block_60.glb")
    ap.add_argument("--frames", type=int, default=240, help="timeline length (frames)")
    ap.add_argument("--fps", type=int, default=24)
    ap.add_argument("--radius", type=float, default=30.0, help="turn radius, model units (m)")
    ap.add_argument("--bank", type=float, default=50.0, help="max bank angle, degrees")
    ap.add_argument("--climb", type=float, default=4.0, help="climb angle, degrees")
    ap.add_argument("--out-anim", default="assets/scenes/f16_flight_anim.json")
    ap.add_argument("--out-scene", default="assets/scenes/f16_flight.tdj")
    ap.add_argument("--textures", default="assets/textures/f16",
                    help="dir for the GLB's embedded textures (relative paths are saved)")
    ap.add_argument("--no-textures", action="store_true", help="skip texture extraction")
    ap.add_argument("--checks", default="", help="optional dir for verification PNGs")
    ap.add_argument("--skip-import", action="store_true",
                    help="reuse the already imported+corrected objects")
    args = ap.parse_args()

    m = Mcp(args.host, args.port)
    m.call("initialize", {"protocolVersion": "2024-11-05", "capabilities": {},
                          "clientInfo": {"name": "f16-flight", "version": "1"}})

    if not args.skip_import:
        print(m.tool("new_scene"))
        print(m.tool("import_gltf", {"path": args.glb, "name": "F16"}))
        objects = parse_objects(m.tool("list_objects"))
        if not objects:
            raise RuntimeError("import produced no objects")
        print(f"imported {len(objects)} parts")

        # glTF is Y-up with the nose along -Z.  Rotate +90 deg about X to get
        # the app's Z-up world (nose +Y, up +Z), then recentre on the bbox.
        lo, hi = glb_bbox(args.glb)
        center = [(lo[i] + hi[i]) * 0.5 for i in range(3)]
        # R(+90 about X): (x,y,z) -> (x,-z,y);  position cancels R*center
        pos = (-center[0], center[2], -center[1])
        rot = (math.pi / 2, 0.0, 0.0)
        print(f"model centre {tuple(round(c, 3) for c in center)} -> recentred, baked")
        m.batch([("transform_object", {"object": o, "px": pos[0], "py": pos[1],
                                       "pz": pos[2], "rx": rot[0], "ry": 0, "rz": 0})
                 for o in objects])
        m.batch([("apply_transform", {"object": o}) for o in objects])
        if not args.no_textures:
            apply_textures(m, objects, args.glb, args.textures)
    else:
        objects = parse_objects(m.tool("list_objects"))
        print(f"reusing {len(objects)} parts")

    markers = [
        {"frame": 0, "name": "Roll-in"},
        {"frame": max(1, int(args.frames * 0.25)), "name": "Banked turn"},
        {"frame": max(1, int(args.frames * 0.90)), "name": "Roll-out"},
        {"frame": args.frames, "name": "Level"},
    ]
    anim = build_tracks(objects, args.frames, args.fps, args.radius,
                        args.bank, args.climb, markers)
    out_anim = os.path.abspath(args.out_anim)
    os.makedirs(os.path.dirname(out_anim), exist_ok=True)
    with open(out_anim, "w", encoding="utf-8") as fh:
        json.dump(anim, fh)
    print(f"wrote {out_anim} ({os.path.getsize(out_anim) / 1024:.0f} KiB, "
          f"{len(objects)} tracks x {args.frames + 1} keys)")

    print(m.tool("animation_load", {"path": out_anim}))
    print(m.tool("set_frame", {"frame": 0}))

    # Frame the whole flight path, not just the aircraft at frame 0.
    cy = -args.radius
    cz = args.radius * 2.0 * math.pi * math.tan(math.radians(args.climb)) * 0.5
    print(m.tool("set_camera", {"tx": 0.0, "ty": cy, "tz": cz,
                                "distance": max(110.0, args.radius * 4.0),
                                "yaw": math.radians(45), "pitch": math.radians(28)}))
    print(m.tool("set_render_mode", {"mode": "SOLID"}))

    out_scene = os.path.abspath(args.out_scene)
    os.makedirs(os.path.dirname(out_scene), exist_ok=True)
    print(m.tool("scene_save", {"path": out_scene}))
    print(f"saved scene {out_scene} ({os.path.getsize(out_scene) / 1024:.0f} KiB)")

    if args.checks:
        os.makedirs(args.checks, exist_ok=True)
        shots = {}
        for f in (0, args.frames // 4, args.frames // 2, 3 * args.frames // 4, args.frames):
            path = os.path.join(args.checks, f"frame_{f:04d}.png")
            # Pass the frame with the render so the sample is atomic: a playing
            # timeline or a camera change cannot slip between set_frame and shot.
            m.tool("viewport_screenshot", {"path": path, "width": 640, "height": 360, "frame": f})
            shots[f] = path
        base = shots[0]
        failures = []
        for f, path in shots.items():
            if f == 0:
                continue
            w, h, changed, box = png_size_and_diff(base, path)
            pct = 100.0 * changed / (w * h)
            print(f"frame {f:3d}: {changed:6d} px changed vs frame 0 "
                  f"({pct:.1f}%), bbox={box}")
            if changed == 0:
                failures.append(f)
        if failures:
            print(f"  ! no pixel change at frames {failures}: the jet is off-screen or "
                  f"the camera does not show the turn")
        m.tool("set_frame", {"frame": 0})

    print(m.tool("animation_info"))
    m.close()
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except Exception as exc:  # noqa: BLE001 - CLI entry point
        print(f"error: {exc}", file=sys.stderr)
        sys.exit(1)
