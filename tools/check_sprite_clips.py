#!/usr/bin/env python3
"""Validate imported sprite clips without counting repeated poses as new art."""
import hashlib
import json
import re
import struct
import sys
from pathlib import Path

ROOT = Path("app/src/main/assets/sprites")
FRAME = re.compile(r"frame_(\d+)\.png")
errors = []
warnings = []
clips = 0
unique_total = 0
for meta_path in sorted(ROOT.rglob("clip.json")):
    clips += 1
    folder = meta_path.parent
    try:
        meta = json.loads(meta_path.read_text(encoding="utf-8"))
        fps = float(meta.get("fps", 24))
        if not 24 <= fps <= 60:
            raise ValueError("fps must be between 24 and 60")
        hold = int(meta.get("holdFrames", 1))
        if not 1 <= hold <= 60:
            raise ValueError("holdFrames must be between 1 and 60")
        frames = sorted((p for p in folder.glob("*.png") if FRAME.fullmatch(p.name)),
                        key=lambda p: int(FRAME.fullmatch(p.name).group(1)))
        if not frames:
            raise ValueError("no numbered PNGs")
        nums = [int(FRAME.fullmatch(p.name).group(1)) for p in frames]
        if nums != list(range(nums[0], nums[0]+len(nums))) or nums[0] != 0:
            raise ValueError("frames must be consecutively numbered from zero")
        dims = set()
        hashes = set()
        for frame in frames:
            data = frame.read_bytes()
            if len(data) < 33 or data[:8] != b"\x89PNG\r\n\x1a\n" or data[12:16] != b"IHDR":
                raise ValueError(f"invalid PNG: {frame.name}")
            w, h, depth, color = struct.unpack(">IIBB", data[16:26])
            if color not in (4, 6):
                raise ValueError(f"expected alpha-channel PNG: {frame.name}")
            dims.add((w, h))
            hashes.add(hashlib.sha256(data).hexdigest())
        if len(dims) != 1:
            raise ValueError("inconsistent frame canvas dimensions")
        w, h = next(iter(dims))
        layers = {p.name for p in folder.glob("*.png") if p.name.startswith(("hair_", "cloth_"))}
        expected = {prefix + f.name[6:] for f in frames for prefix in ("hair_", "cloth_")}
        if meta.get("separateLayers", False):
            if layers != expected:
                raise ValueError("missing or extra hair/cloth layers")
            for name in layers:
                data = (folder / name).read_bytes()
                if len(data) < 33 or data[:8] != b"\x89PNG\r\n\x1a\n" or data[12:16] != b"IHDR":
                    raise ValueError(f"invalid layer PNG: {name}")
                lw, lh, depth, color = struct.unpack(">IIBB", data[16:26])
                if (lw, lh) != (w, h) or color not in (4, 6):
                    raise ValueError(f"layer canvas/alpha mismatch: {name}")
        elif layers:
            raise ValueError("layer PNGs require separateLayers=true")
        ax, ay = float(meta["anchorX"]), float(meta["anchorY"])
        body = float(meta["bodyHeight"])
        if not 0 <= ax <= w or not 0 <= ay <= h or not 0 < body <= h:
            raise ValueError("anchor or bodyHeight outside canvas")
        unique_total += len(hashes)
        if len(hashes) != len(frames):
            warnings.append(f"{folder}: {len(frames)-len(hashes)} byte-identical duplicate frames")
        if len(hashes) < 12:
            warnings.append(f"{folder}: only {len(hashes)} unique files (high-frame-count art pending)")
        print(f"{folder}: {len(frames)} frames, {len(hashes)} unique files, {w}x{h}, {fps:g} fps, hold={hold}")
    except (ValueError, KeyError, TypeError, OSError) as exc:
        errors.append(f"{folder}: {exc}")
for message in warnings:
    print("WARNING:", message)
for message in errors:
    print("ERROR:", message)
if clips == 0:
    print("WARNING: no imported clips found; game is using legacy artwork")
print(f"Validated {clips} clips, {unique_total} unique PNG files, {len(errors)} errors.")
sys.exit(1 if errors else 0)
