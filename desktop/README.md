# ValorSpire — Windows movement lab (Phase 0)

Clean standalone Godot 4.4 project. No Android dependencies. Open `project.godot` with Godot 4.4 or compatible Godot 4.x and press F5 (project). The Windows export preset produces an x86-64 Windows executable with an embedded PCK; install matching Godot export templates first.

## Scope
A single unarmed Seraphina character, an infinite flat physics plane, blank background, smooth camera, acceleration/deceleration, variable-height jump, jump buffering and coyote time. No enemies, equipment, combat, stats, menus, or level assets. The optional ground ticks and readout are hidden by default.

| Control | Action |
|---|---|
| A / D or left / right | Walk |
| Hold Shift | Run |
| Space | Jump (release early for a shorter jump) |
| R | Reset position |
| F2 | Toggle ground reference marks |
| F3 | Toggle debug readout |
| F11 | Toggle fullscreen |

## Artwork
26 recovered unarmed poses: 6 idle, 6 walk, 6 run, 4 jump, 2 fall, 2 land. No artificially duplicated frames. `assets/movement.png` is a compact 40px-cell atlas. The downloadable source package also includes `assets/movement_hd.png` (224px-cell atlas), automatically preferred if present. Both use identical cell ordering and anchors. Source artwork is inherited from earlier character sheets, not new animation. The 60 Hz physics/rendering target does not imply 60 unique poses per action.

## Testing
On Windows, open with Godot, press F5, toggle F2/F3 and walk/run in both directions, jump repeatedly, resize the window and test reset. Move beyond 8192 pixels in either direction to exercise origin rebasing. Verify feet align with the floor, motion remains responsive and no seams or unintended weapon images appear. Device/runtime verification is still required.
