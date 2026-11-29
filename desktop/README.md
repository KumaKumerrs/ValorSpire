# ValorSpire — Celandine movement lab

Godot 4.4 Windows prototype. Open project.godot and press F5. Infinite blank world; no combat, enemies or equipment.

A/D or arrows: walk. Shift: faster movement (temporary reuse of walk). Space: jump. I: preview Idle 2. R: reset. F2: grid, F3: diagnostics, F11: fullscreen.

## Animation repair
The original unified atlas had a 239-entry palette but used index 255 for transparency. Its palette and transparency table now cover all 256 indices. Both idles sample the same master image and apply continuous, grounded shader deformation. Idle 1 breathes on a 3 s cycle; Idle 2 starts automatically after 6 s of rest or with I, lasts 7 s, and returns to neutral. The 12/24 readout counts represent logical phases, not separate hand-drawn poses.

The separate 6x8 walking atlas contains 48 rig-generated samples (24 gait positions plus 24 intermediate samples), derived from the master artwork. Walking advances by distance rather than a fixed timer. A 120 source-pixel stride corresponds to 46.67 world pixels at the existing display scale. The default speeds are 58/96 px/s to match this cycle, with acceleration and deceleration. Direction follows actual velocity. No image crossfade between gait samples, to avoid ghost limbs. Sprint reuses the gait; jumping uses neutral artwork. This is a provisional cutout rig, not a newly hand-drawn animation.

## Verification
CI checks transparency, distinct gait samples, alignment, automatic and manual idle timing, movement and reset. Visual review on Windows is required to assess seams, gait and frame rate.
