# ValorSpire — Celandine movement lab

Godot 4.4 Windows prototype. Open project.godot and press F5. No Android dependencies. Infinite blank horizontal physics plane; no enemies, combat or equipment.

## Controls
A/D or arrows: walk. Shift: run. Space: variable-height jump. I: preview the secondary idle. R: reset. F2: grid, F3: diagnostics, F11: fullscreen.

## Character and animations
The protagonist is Celandine. The two approved idle sequences use 12 original breathing poses over 3 seconds and 24 original sway poses over 7 seconds, automatically alternating after 6 seconds of uninterrupted rest. Movement and jumping immediately interrupt the sway. The character retains the new outfit during movement; walk, run and jump artwork still needs to be authored for Celandine, so those states temporarily show a neutral pose.

Both clips share a fixed boot anchor and a common palette. The compact atlas contains the same 36 source poses in a 6x6 grid. The committed HD atlas contains 192x320 cells and a motion-flow texture, providing alpha-aware motion interpolation between adjacent poses. The renderer samples interpolation every display frame rather than inventing extra drawn poses. Target is 60 FPS, not a measured device guarantee. In the compact fallback, alpha-aware interpolation is used without flow. Cross-clip transitions blend over 0.18 seconds. No gameplay physics are changed.

Both HD assets are already committed in assets/ and load automatically. The compact atlas remains a fallback only. The source art is normalized to a shared 239-color palette plus transparency, and optical flow is generated from adjacent frames. Interpolation is estimated, not newly hand-drawn artwork. The old movement atlas is retained in Git history and is not used by this character.

## Verification
Run Godot headless asset import and tests/smoke.gd. On Windows, check visual transitions, clipping, actual FPS, and boot alignment. Export Windows Desktop after installing matching export templates.
