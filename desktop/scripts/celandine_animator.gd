extends RefCounted
# Both idles deform one master sprite; gait uses a separate, phase-continuous rig.
const IDLE_COUNT := 12
const SWAY_COUNT := 24
const WALK_COUNT := 24
const WALK_SAMPLES := 48
const IDLE_PERIOD := 3.0
const SWAY_PERIOD := 7.0
const WAIT_PERIOD := 6.0
const TRANSITION := 0.20
const DISPLAY_SCALE := 112.0 / 288.0
const STRIDE_DISTANCE := 120.0 * DISPLAY_SCALE
const PASSING_PHASE := 0.28

var sprite: Sprite2D
var material: ShaderMaterial
var hd_art := true
var frame_index := 0
var sample_index := 0
var state := "idle_1"
var _rest := 0.0
var _sway := -1.0
var _clock := 0.0
var _walk_phase := PASSING_PHASE
var _last_motion := "idle"
var _requested_sway := false
var _pose := Vector3.ZERO
var _entry_pose := Vector3.ZERO
var _idle_entry := 1.0

func setup(target: Sprite2D) -> void:
    sprite = target
    var atlas: Texture2D = preload("res://assets/celandine_unified_hd.png")
    var walk: Texture2D = preload("res://assets/celandine_walk_repaired.png")
    assert(atlas.get_size() == Vector2(1152, 3200))
    assert(walk.get_size() == Vector2(1152, 2560))
    var blank := Image.create(192, 320, false, Image.FORMAT_RGBA8)
    blank.fill(Color.WHITE)
    sprite.texture = ImageTexture.create_from_image(blank)
    sprite.centered = false
    sprite.offset = Vector2(-96, -304)
    sprite.scale = Vector2.ONE * DISPLAY_SCALE
    material = ShaderMaterial.new()
    material.shader = preload("res://scripts/idle_interpolation.gdshader")
    material.set_shader_parameter("color_atlas", atlas)
    material.set_shader_parameter("walk_atlas", walk)
    sprite.material = material
    reset()

func reset() -> void:
    _rest = 0.0
    _sway = -1.0
    _clock = 0.0
    _walk_phase = PASSING_PHASE
    _last_motion = "idle"
    _requested_sway = false
    _idle_entry = 1.0
    _entry_pose = Vector3.ZERO
    state = "idle_1"
    _show_idle(Vector3.ZERO, 0)

func start_sway() -> void:
    if _last_motion in ["idle", "land"] and _sway < 0.0:
        _requested_sway = true

func advance(motion: String, delta: float, speed: float = 0.0) -> void:
    if motion != "idle":
        if _last_motion not in ["walk", "run"]:
            _walk_phase = PASSING_PHASE
        _last_motion = motion
        _rest = 0.0
        _sway = -1.0
        _clock = 0.0
        _idle_entry = 0.0
        if motion != "land":
            _requested_sway = false
        state = motion
        if motion in ["walk", "run"]:
            _walk_phase = fposmod(_walk_phase + absf(speed) * delta / STRIDE_DISTANCE, 1.0)
            frame_index = mini(floori(_walk_phase * WALK_COUNT), WALK_COUNT - 1)
            sample_index = mini(floori(_walk_phase * WALK_SAMPLES), WALK_SAMPLES - 1)
            material.set_shader_parameter("walk_mode", true)
            material.set_shader_parameter("walk_cell", Vector2(sample_index % 6, floori(float(sample_index) / 6.0)))
        else:
            _show_idle(Vector3.ZERO, 0)
        return

    if _last_motion != "idle":
        _rest = 0.0
        _clock = 0.0
        _sway = -1.0
        _idle_entry = 0.0
    _last_motion = "idle"
    _idle_entry = minf(_idle_entry + delta / TRANSITION, 1.0)
    if _sway < 0.0:
        _rest += delta
        _clock = fposmod(_clock + delta, IDLE_PERIOD)
        var phase := _clock / IDLE_PERIOD
        var breathe := (1.0 - cos(TAU * phase)) * 0.5
        var ease := smoothstep(0.0, 1.0, _idle_entry)
        var pose := Vector3(breathe, 0.0, 0.28 * sin(TAU * phase)) * ease
        state = "idle_1"
        _show_idle(pose, mini(floori(phase * IDLE_COUNT), IDLE_COUNT - 1))
        if not _requested_sway and _rest < WAIT_PERIOD:
            return
        _entry_pose = _pose
        _sway = 0.0
        _requested_sway = false
    _sway += delta
    if _sway >= SWAY_PERIOD:
        _sway = -1.0
        _rest = 0.0
        _clock = 0.0
        state = "idle_1"
        _show_idle(Vector3.ZERO, 0)
        return
    state = "idle_2"
    var phase := _sway / SWAY_PERIOD
    var envelope: float = pow(sin(PI * phase), 2.0)
    var pose := Vector3(0.5 * envelope, sin(TAU * phase) * envelope, sin(TAU * phase - 0.5) * envelope)
    pose = _entry_pose.lerp(pose, smoothstep(0.0, TRANSITION, _sway))
    _show_idle(pose, mini(floori(phase * SWAY_COUNT), SWAY_COUNT - 1))

func _show_idle(pose: Vector3, index: int) -> void:
    _pose = pose
    frame_index = index
    sample_index = index
    material.set_shader_parameter("walk_mode", false)
    material.set_shader_parameter("idle_pose", pose)
