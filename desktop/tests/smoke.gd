extends SceneTree

var failures: Array[String] = []

func _initialize() -> void:
    call_deferred("_run")

func _check(condition: bool, message: String) -> void:
    if not condition:
        failures.append(message)
        push_error(message)

func _ticks(n: int) -> void:
    for i in range(n):
        await physics_frame

func _run() -> void:
    var scene = load("res://scenes/world.tscn").instantiate()
    root.add_child(scene)
    var p = scene.get_node("Player")
    await _ticks(30)
    _check(p.is_on_floor(), "Player settles on infinite plane")
    _check(p.animation_state == "idle_1", "Celandine uses breathing idle")
    _check(p.CHARACTER_NAME == "Celandine", "New protagonist name")
    _check(p.hd_art, "Unified HD atlas loads")
    var atlas: Texture2D = load("res://assets/celandine_unified_hd.png")
    _check(atlas.get_size() == Vector2(1152, 3200), "HD atlas canvas is 6x10 cells")
    var img: Image = atlas.get_image()
    var hashes := {}
    for i in range(60):
        var rect := Rect2i(i % 6 * 192, floori(float(i) / 6.0) * 320, 192, 320)
        var frame: Image = img.get_region(rect)
        var bounds: Rect2i = frame.get_used_rect()
        _check(bounds.size.y >= 265 and bounds.size.y <= 300, "Frame height in standard range")
        _check(bounds.end.y >= 298 and bounds.end.y <= 308, "Ground anchor alignment")
        hashes[hash(frame.get_data())] = true
    _check(hashes.size() >= 24, "Atlas contains distinct animation poses")
    _check(img.get_region(Rect2i(0, 0, 192, 320)).get_data() == img.get_region(Rect2i(0, 640, 192, 320)).get_data(), "Idle clips start from identical master pose")
    p.preview_sway()
    await _ticks(30)
    _check(p.animation_state == "idle_2" and p.idle_pose_count == 24, "Sway uses 24 source poses")
    _check(p.animator._sway > 0.0 and p.animator._sway < 7.0, "Sway clock advances")
    Input.action_press("move_right")
    await _ticks(30)
    _check(p.position.x > 20.0 and p.animation_state == "walk", "Walk right interrupts sway")
    _check(p.idle_pose_count == 24 and p.animator._from_index >= 36 and p.animator._from_index < 60, "Walk selects its own 24-frame range")
    Input.action_press("sprint")
    await _ticks(30)
    _check(p.velocity.x > p.walk_speed and p.animation_state == "run", "Run right")
    Input.action_release("sprint")
    Input.action_release("move_right")
    Input.action_press("move_left")
    await _ticks(40)
    _check(p.velocity.x < 0 and p.visual.scale.x < 0, "Walk left and face left")
    Input.action_release("move_left")
    await _ticks(20)
    # A jump requested on a physics-frame boundary should remain buffered.
    Input.action_press("jump")
    await _ticks(12)
    _check(not p.is_on_floor() and p.position.y < -10, "Jump rises above plane")
    Input.action_release("jump")
    await _ticks(90)
    _check(p.is_on_floor(), "Landing returns to infinite plane")
    p.position.x = 9000.0
    await _ticks(5)
    _check(absf(p.position.x) < 100.0 and scene.distance_origin >= 9000.0, "Origin rebasing preserves distance")
    p.reset_player()
    await _ticks(20)
    _check(absf(p.position.x) < 0.1 and p.is_on_floor(), "Reset returns to ground")
    # Test full duration independently from rendering rate.
    p.animator.reset()
    p.animator.start_sway()
    p.animator.advance("idle", 6.9)
    _check(p.animator.state == "idle_2", "Sway remains active at 6.9 seconds")
    p.animator.advance("idle", 0.11)
    _check(p.animator.state == "idle_1", "Sway returns to normal idle after seven seconds")
    print("MOVEMENT SMOKE TEST: ", "PASS" if failures.is_empty() else "FAIL")
    quit(0 if failures.is_empty() else 1)
