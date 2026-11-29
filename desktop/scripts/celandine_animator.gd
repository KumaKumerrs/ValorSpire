extends RefCounted
## Celandine's source poses are preserved. Rendering samples them independently of physics.
const IDLE_COUNT := 12
const SWAY_COUNT := 24
const IDLE_PERIOD := 3.0
const SWAY_PERIOD := 7.0
const WAIT_PERIOD := 6.0
const TRANSITION := 0.18

var sprite: Sprite2D
var material: ShaderMaterial
var hd_art: bool = false
var has_flow: bool = false
var frame_index: int = 0
var state: String = "idle_1"
var _rest: float = 0.0
var _sway: float = -1.0
var _clock: float = 0.0
var _last_motion: String = "idle"
var _from_index: int = 0
var _to_index: int = 0
var _blend: float = 0.0
var _flow: bool = false

func setup(target: Sprite2D) -> void:
    sprite = target
    var atlas: Texture2D = preload("res://assets/celandine_idle.png")
    var hd_path := "res://assets/celandine_idle_hd.png"
    if ResourceLoader.exists(hd_path):
        var candidate = load(hd_path)
        if candidate is Texture2D and candidate.get_size() == Vector2(1152, 1920):
            atlas = candidate
            hd_art = true
    var cell := Vector2i(192, 320) if hd_art else Vector2i(24, 40)
    var blank := Image.create(cell.x, cell.y, false, Image.FORMAT_RGBA8)
    blank.fill(Color.WHITE)
    sprite.texture = ImageTexture.create_from_image(blank)
    sprite.centered = false
    sprite.offset = Vector2(-96, -304) * (float(cell.y) / 320.0)
    sprite.scale = Vector2.ONE * (112.0 / (288.0 * float(cell.y) / 320.0))
    material = ShaderMaterial.new()
    material.shader = preload("res://scripts/idle_interpolation.gdshader")
    material.set_shader_parameter("color_atlas", atlas)
    material.set_shader_parameter("cell_pixels", Vector2(cell))
    var flow_path := "res://assets/celandine_flow.png"
    if hd_art and ResourceLoader.exists(flow_path):
        var flow_tex = load(flow_path)
        if flow_tex is Texture2D and flow_tex.get_size() == Vector2(288, 480):
            material.set_shader_parameter("flow_atlas", flow_tex)
            has_flow = true
    sprite.material = material
    reset()

func reset() -> void:
    _rest = 0.0
    _sway = -1.0
    _clock = 0.0
    _last_motion = "idle"
    state = "idle_1"
    _show(0, 1, 0.0, true)

func start_sway() -> void:
    if _last_motion == "idle" and _sway < 0.0:
        _sway = 0.0
        _rest = 0.0

func advance(motion: String, delta: float) -> void:
    if motion != "idle":
        _last_motion = motion
        _rest = 0.0
        _sway = -1.0
        _clock = 0.0
        state = motion
        # Keep Celandine's approved appearance. No old Seraphina movement art.
        # New locomotion clips are intentionally deferred until authored.
        _show(0, 0, 0.0, false)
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
            _sway = 0.0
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
        _show(0, 1, 0.0, true)
        return
    state = "idle_2"
    if _sway < TRANSITION:
        var previous := int(_clock / IDLE_PERIOD * IDLE_COUNT) % IDLE_COUNT
        _show(previous, IDLE_COUNT, smoothstep(0.0, TRANSITION, _sway), false)
        frame_index = 0
    elif _sway > SWAY_PERIOD - TRANSITION:
        _show(IDLE_COUNT + SWAY_COUNT - 1, 0, smoothstep(SWAY_PERIOD - TRANSITION, SWAY_PERIOD, _sway), false)
        frame_index = SWAY_COUNT - 1
    else:
        var progress := (_sway - TRANSITION) / (SWAY_PERIOD - 2.0 * TRANSITION)
        _sample(IDLE_COUNT, SWAY_COUNT, progress * float(SWAY_COUNT - 1) / float(SWAY_COUNT))

func _sample(start: int, count: int, progress: float) -> void:
    var pose := clampf(progress * count, 0.0, float(count) - 0.0001)
    var index := floori(pose)
    _show(start + index, start + (index + 1) % count, pose - float(index), true)
    frame_index = index

func _cell(index: int) -> Vector2:
    return Vector2(index % 6, floori(float(index) / 6.0))

func _show(a: int, b: int, amount: float, use_flow: bool) -> void:
    _from_index = a
    _to_index = b
    _blend = amount
    _flow = use_flow
    frame_index = a
    material.set_shader_parameter("from_cell", _cell(a))
    material.set_shader_parameter("to_cell", _cell(b))
    material.set_shader_parameter("blend_amount", amount)
    material.set_shader_parameter("use_flow", has_flow and use_flow)
