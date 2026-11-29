# ValorSpire HD sprite animation import guide

The Android game simulation runs at 60 updates per second. Imported artwork clips are separate from gameplay timers. This is an import/playback upgrade, not newly drawn frames.

## Folder convention

```
app/src/main/assets/sprites/player/
  shared/idle/
    clip.json
    frame_000.png
    frame_001.png
  unarmed/weak_idle/
  unarmed/limp/
  sword/attack_1/
  sword/attack_2/
  sword/attack_3/
  sword/attack_up/
  sword/attack_down/
  greatsword/idle/
```

Use the lowercase enum name for equipped weapons: sword, twin_sword, greatsword, dagger, axe, hammer, staff, whip, halberd, lance, mace. Shield remains an offhand overlay unless an imported clip includes it; existing game roster and rules are unchanged.

Supported renderer states: idle, weak_idle, low_hp_idle, limp, run, jump, fall, wall, dash, hurt, heal, parry, attack_1, attack_2, attack_3, attack_up, attack_down. Each state resolves a loadout clip first and shared clip second. Missing clips retain legacy artwork. Other requested states need additional state-machine wiring.

## Metadata example (256x256)

```json
{
  "fps": 30,
  "loop": true,
  "anchorX": 128,
  "anchorY": 224,
  "bodyHeight": 128,
  "equipmentBaked": false,
  "shieldBaked": false,
  "effectsBaked": false
}
```

These are example pixel values, not measurements of existing artwork. Use the same body scale and anchor coordinate system for every frame in a clip. Use clean transparent RGBA PNGs without labels, neighboring poses, guide lines or backgrounds. Number frames sequentially. Do not use duplicated poses merely to inflate the frame count. Set the baked flags only when the appropriate visual layer is included.

Looping clips support 24–60 FPS, with no fixed frame-count ceiling. Actions bound to existing gameplay timers sample clips by normalized elapsed progress, not their metadata FPS. For example, an existing 0.20-second action can display at most roughly 12 distinct samples at 60 FPS. A 40-frame action needs about 0.67 seconds to show every frame at 60 FPS; any future duration changes must be separately tested rather than silently slowing controls.

Suggested art targets: idle 24, run 16–24, jump/fall 24–36, short actions 12–24 and extended sequences 36–60 unique frames. Use 96–256+ pixel canvases as appropriate, with bodyHeight and anchors matching the actual artwork.

Decoded new frames are cached with a 32 MiB LRU limit; this is not a total app memory limit. Test first-use decoding and frame pacing on target devices. Keep nearest-neighbor rendering and separate effects where practical.

## Layered hair and dress

For fully authored rear layers, set `"separateLayers": true` in the clip metadata.
Each `frame_000.png` is the body, including all core outfit coverage, with
`hair_000.png` and `cloth_000.png` on the exact same transparent canvas.
Repeat for every frame. The rear layers are drawn first and deformed using
independent motion waves with pinned attachment edges. The body retains the
original anchor. The importer and CI validator require matching layer sets.
Do not remove hair/cloth from the core body unless the corresponding layer
contains the removed pixels.

The 12 compact prologue poses on main and the full-resolution unarmed idle
and limp clips automatically separate conservative rear regions. This is
approximate segmentation, not hand-authored layered artwork.
For other poses supply actual layers or authored damage-tier clips.
Clothing-only fray fallback changes the rear fabric layer; the core body
and hair pixels are untouched. Existing HP thresholds (75%, 50%, 25%) select
the visual damage tier. Authored `damage_1`, `damage_2`, `damage_3` clips
override procedural wear.

## Verification

The compact prologue atlas contains 6 idle and 6 limp poses. Full-resolution
individual clips override it. The 24–60 FPS engine and continuous motion
do not constitute 24–60 independently drawn poses. The 336-frame external
import pack is not yet committed; run the installer to add it. Complete
weapon-specific action art, fully authored layers on all states, and real
device performance/visual testing are still outstanding.
