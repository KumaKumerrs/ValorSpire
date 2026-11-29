extends RefCounted
# One master sprite for both idles. Walk artwork is a provisional 24-frame cycle.
const IDLE_COUNT := 12
const SWAY_COUNT := 24
const WALK_COUNT := 24
const IDLE_PERIOD := 3.0
const SWAY_PERIOD := 7.0
const WAIT_PERIOD := 6.0
const TRANSITION := 0.18
const STRIDE_DISTANCE := 96.0

var sprite: Sprite2D
var material: ShaderMaterial
var hd_art := true
var has_flow := false
var frame_index := 0
var state := "idle_1"
var _rest := 0.0
var _sway := -1.0
var _clock := 0.0
var _walk_phase := 0.0
var _last_motion := "idle"
var _requested_sway := false
var _from_index := 0
var _to_index := 0
var _blend := 0.0
var _entry_pose := 0

func setup(target: Sprite2D) -> void:
    sprite = target
    var atlas: Texture2D = preload("res://assets/celandine_unified_hd.png")
    assert(atlas.get_size() == Vector2(1152, 3200))
    var blank := Image.create(192, 320, false, Image.FORMAT_RGBA8)
    blank.fill(Color.WHITE)
    sprite.texture = ImageTexture.create_from_image(blank)
    sprite.centered = false
    sprite.offset = Vector2(-96, -304)
    sprite.scale = Vector2.ONE * (112.0 / 288.0)
    material = ShaderMaterial.new()
    material.shader = preload("res://scripts/idle_interpolation.gdshader")
    material.set_shader_parameter("color_atlas", atlas)
    sprite.material = material
    reset()

func reset() -> void:
    _rest = 0.0
    _sway = -1.0
    _clock = 0.0
    _walk_phase = 0.0
    _last_motion = "idle"
    _requested_sway = false
    state = "idle_1"
    _show(0, 0, 0.0)

func start_sway() -> void:
    if _last_motion == "idle" and _sway < 0.0:
        _entry_pose = _from_index if _blend < 0.5 else _to_index
        _sway = 0.0
        _rest = 0.0

func advance(motion: String, delta: float, speed: float = 0.0) -> void:
    if motion != "idle":
        if _last_motion != "walk" and _last_motion != "run":
            _walk_phase = 0.0
        _last_motion = motion
        _rest = 0.0
        _sway = -1.0
        _clock = 0.0
        state = motion
        if motion == "walk" or motion == "run":
            # Advance in proportion to horizontal travel, not elapsed idle time.
            _walk_phase = fposmod(_walk_phase + absf(speed) * delta / STRIDE_DISTANCE, 1.0)
            var index := mini(floori(_walk_phase * WALK_COUNT), WALK_COUNT - 1)
            # No crossfade between leg poses: avoid duplicate/ghost limbs.
            _show(36 + index, 36 + index, 0.0)
            frame_index = index
        else:
            _show(0, 0, 0.0)
        return
    if _last_motion != "idle":
        _clock = 0.0
        _rest = 0.0
        _sway = -1.0
    _last_motion = "idle"
    if _sway < 0.0:
        _rest += delta
        _clock = fposmod(_clock + delta, IDLE_PERIOD)
        if _rest >= WAIT_PERIOD:
            start_sway()
        else:
            state = "idle_1"
            _sample(0, IDLE_COUNT, _clock / IDLE_PERIOD)
            return
    _sway += delta
    if _sway >= SWAY_PERIOD:
        _sway = -1.0
        _rest = 0.0
        _clock = 0.0
        state = "idle_1"
        _show(0, 0, 0.0)
        return
    state = "idle_2"
    if _sway < TRANSITION:
        _show(_entry_pose, IDLE_COUNT, smoothstep(0.0, TRANSITION, _sway))
        frame_index = 0
    else:
        # Last pose interpolates back into the exact same master pose as Idle 1.
        var progress := (_sway - TRANSITION) / (SWAY_PERIOD - TRANSITION)
        _sample(IDLE_COUNT, SWAY_COUNT, progress)

func _sample(start: int, count: int, progress: float) -> void:
    var pose := clampf(progress * count, 0.0, float(count) - 0.0001)
    var index := floori(pose)
    _show(start + index, start + (index + 1) % count, pose - float(index))
    frame_index = index

func _cell(index: int) -> Vector2:
    return Vector2(index % 6, floori(float(index) / 6.0))

func _show(a: int, b: int, amount: float) -> void:
    _from_index = a
    _to_index = b
    _blend = amount
    frame_index = a
    material.set_shader_parameter("from_cell", _cell(a))
    material.set_shader_parameter("to_cell", _cell(b))
    material.set_shader_parameter("blend_amount", amount)
