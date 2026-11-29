#!/usr/bin/env python3
"""Install a ValorSpire animation ZIP without touching source code or unrelated assets."""
import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
import re
import struct
import zipfile

ROOT = Path('app/src/main/assets/sprites')
CLIP = re.compile(r'^(?:player|enemy)/[a-z0-9_]+(?:/[a-z0-9_]+)+/(?:clip\.json|(?:frame|hair|cloth)_\d+\.png)$')

def inspect_pack(archive):
    groups = {}
    assets = {}
    for entry in archive.infolist():
        if entry.is_dir() or not entry.filename.startswith(ROOT.as_posix() + '/'):
            continue
        path = PurePosixPath(entry.filename)
        rel = path.relative_to(PurePosixPath(ROOT.as_posix())).as_posix()
        if '..' in path.parts or not CLIP.fullmatch(rel) or rel in assets:
            raise ValueError(f'Unsafe, unexpected or duplicate asset path: {entry.filename}')
        if entry.file_size > 4_000_000:
            raise ValueError(f'Asset exceeds 4 MB: {entry.filename}')
        data = archive.read(entry)
        assets[rel] = data
        groups.setdefault(str(PurePosixPath(rel).parent), {})[path.name] = data
    if not groups:
        raise ValueError('No animation clips found')
    count = 0
    for key, files in groups.items():
        meta = json.loads(files['clip.json'])
        if not 24 <= float(meta['fps']) <= 60 or not 1 <= int(meta.get('holdFrames', 1)) <= 60:
            raise ValueError(f'{key}: invalid playback metadata')
        frames = sorted((n for n in files if n.startswith('frame_')), key=lambda n: int(n[6:-4]))
        if not frames or [int(n[6:-4]) for n in frames] != list(range(len(frames))):
            raise ValueError(f'{key}: missing or out-of-order frames')
        dims = set()
        hashes = set()
        for name in frames:
            data = files[name]
            if len(data) < 33 or data[:8] != b'\x89PNG\r\n\x1a\n' or data[12:16] != b'IHDR':
                raise ValueError(f'{key}/{name}: invalid PNG header')
            w, h, depth, color = struct.unpack('>IIBB', data[16:26])
            if not 0 < w <= 2048 or not 0 < h <= 2048 or color not in (4, 6):
                raise ValueError(f'{key}/{name}: expected alpha-channel PNG up to 2048px')
            dims.add((w, h))
            hashes.add(hashlib.sha256(data).digest())
        if len(dims) != 1 or len(hashes) != len(frames):
            raise ValueError(f'{key}: inconsistent canvas or byte-identical frames')
        w, h = next(iter(dims))
        layers = {n for n in files if n.startswith(('hair_', 'cloth_'))}
        expected = {prefix + n[6:] for n in frames for prefix in ('hair_', 'cloth_')}
        if meta.get('separateLayers', False):
            if layers != expected:
                raise ValueError(f'{key}: requires one hair and cloth layer for every body frame')
            for name in layers:
                data = files[name]
                if len(data) < 33 or data[:8] != b'\x89PNG\r\n\x1a\n' or data[12:16] != b'IHDR':
                    raise ValueError(f'{key}/{name}: invalid layer PNG')
                lw, lh, depth, color = struct.unpack('>IIBB', data[16:26])
                if (lw, lh) != (w, h) or color not in (4, 6):
                    raise ValueError(f'{key}/{name}: layer must match body canvas and have alpha')
        elif layers:
            raise ValueError(f'{key}: layer files require separateLayers=true')
        if not (0 <= float(meta['anchorX']) <= w and 0 <= float(meta['anchorY']) <= h and 0 < float(meta['bodyHeight']) <= h):
            raise ValueError(f'{key}: anchor or body height outside canvas')
        count += len(frames)
    return assets, len(groups), count

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('archive', type=Path)
    p.add_argument('--check-only', action='store_true')
    p.add_argument('--replace', action='store_true', help='Replace changed files in matching clip folders; never deletes files')
    args = p.parse_args()
    with zipfile.ZipFile(args.archive) as archive:
        assets, clips, frames = inspect_pack(archive)
    print(f'Validated {frames} frame files in {clips} clips ({len(assets)} files including metadata).')
    if args.check_only:
        return
    if not Path('app/build.gradle.kts').is_file() or not ROOT.is_dir():
        p.error('Run from the ValorSpire repository root')
    base = ROOT.resolve()
    pending = []
    for name, data in assets.items():
        dest = ROOT / name
        if not dest.resolve().is_relative_to(base):
            p.error(f'Unsafe destination: {dest}')
        if dest.exists():
            if dest.read_bytes() == data:
                continue
            if not args.replace:
                p.error(f'Existing file differs: {dest}; review before using --replace')
        pending.append((dest, data))
    for dest, data in pending:
        dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_bytes(data)
    print(f'Installed {len(pending)} files; {len(assets)-len(pending)} already identical.')
    print('Run python tools/check_sprite_clips.py and build the Android APK.')

if __name__ == '__main__':
    main()
