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

## Verification pending

No new PNGs were added in this implementation. Verify Android compilation, actual frame playback, consistent silhouette scale, left/right mirroring, anchor positions, missing-file fallback, and memory usage. Existing one-frame actions remain one-frame until real assets are imported. Crouch, cute idle, explicit landing, double/wall-jump transitions, held guard, heavy-charge and rusted-sword progression need further assets/state integration. Existing enemy animation logic is not changed.
