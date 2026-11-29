extends CharacterBody2D

@export var walk_speed: float = 220.0
@export var run_speed: float = 360.0
@export var acceleration: float = 2200.0
@export var deceleration: float = 2500.0
@export var gravity: float = 1600.0
@export var jump_speed: float = 640.0
@export var coyote_seconds: float = 0.10
@export var buffer_seconds: float = 0.12

# Start index, distinct pose count, poses per second, loop.
const CLIPS = {
    "idle": [0, 6, 8.0, true], "walk": [6, 6, 10.0, true],
    "run": [12, 6, 14.0, true], "jump": [18, 4, 12.0, false],
    "fall": [22, 2, 10.0, false], "land": [24, 2, 16.0, false]
}
@onready var visual: Node2D = $Visual
@onready var sprite: Sprite2D = $Visual/Sprite
var animation_state: String = "idle"
var frame_index: int = 0
var hd_art: bool = false
var _atlas: AtlasTexture
var _cell: int = 40
var _clock: float = 0.0
var _coyote: float = 0.0
var _buffer: float = 0.0
var _land: float = 0.0
var _facing: float = 1.0

func _ready() -> void:
    _bind("move_left", [KEY_A, KEY_LEFT])
    _bind("move_right", [KEY_D, KEY_RIGHT])
    _bind("sprint", [KEY_SHIFT])
    _bind("jump", [KEY_SPACE])
    var texture: Texture2D = preload("res://assets/movement.png")
    if ResourceLoader.exists("res://assets/movement_hd.png"):
        var candidate = load("res://assets/movement_hd.png")
        if candidate is Texture2D and candidate.get_size() == Vector2(1344, 1120):
            texture = candidate
            _cell = 224
            hd_art = true
    _atlas = AtlasTexture.new()
    _atlas.atlas = texture
    _atlas.filter_clip = true
    sprite.texture = _atlas
    # Match the same body size and floor anchor for both atlas resolutions.
    var ratio: float = float(_cell) / 224.0
    sprite.offset = Vector2(-112, -188) * ratio
    sprite.scale = Vector2.ONE * (112.0 / (128.0 * ratio))
    _show_frame(0)

func _bind(action: StringName, keys: Array) -> void:
    if not InputMap.has_action(action):
        InputMap.add_action(action)
    for code in keys:
        var event := InputEventKey.new()
        event.physical_keycode = code
        if not InputMap.action_has_event(action, event):
            InputMap.action_add_event(action, event)

func _physics_process(delta: float) -> void:
    var grounded: bool = is_on_floor()
    _coyote = coyote_seconds if grounded else maxf(0.0, _coyote - delta)
    _buffer = buffer_seconds if Input.is_action_just_pressed("jump") else maxf(0.0, _buffer - delta)
    _land = maxf(0.0, _land - delta)
    var axis: float = Input.get_axis("move_left", "move_right")
    var running: bool = Input.is_action_pressed("sprint")
    var target: float = axis * (run_speed if running else walk_speed)
    velocity.x = move_toward(velocity.x, target, (acceleration if axis != 0.0 else deceleration) * delta)
    if axis != 0.0:
        _facing = signf(axis)
        visual.scale.x = _facing
    if not grounded:
        velocity.y += gravity * delta
    if _buffer > 0.0 and _coyote > 0.0:
        velocity.y = -jump_speed
        _buffer = 0.0
        _coyote = 0.0
        _land = 0.0
    if Input.is_action_just_released("jump") and velocity.y < -260.0:
        velocity.y = -260.0
    move_and_slide()
    if not grounded and is_on_floor():
        _land = 0.125
    var next: String = "idle"
    if not is_on_floor():
        next = "jump" if velocity.y < 0.0 else "fall"
    elif _land > 0.0:
        next = "land"
    elif absf(velocity.x) > 8.0:
        next = "run" if absf(velocity.x) > walk_speed + 15.0 else "walk"
    _advance_animation(next, delta)

func _advance_animation(next: String, delta: float) -> void:
    if animation_state != next:
        animation_state = next
        _clock = 0.0
    else:
        _clock += delta
    var clip: Array = CLIPS[animation_state]
    var count: int = clip[1]
    var index: int = int(_clock * float(clip[2]))
    frame_index = index % count if clip[3] else mini(index, count - 1)
    _show_frame(int(clip[0]) + frame_index)

func _show_frame(index: int) -> void:
    _atlas.region = Rect2((index % 6) * _cell, floori(float(index) / 6.0) * _cell, _cell, _cell)

func reset_player() -> void:
    position = Vector2(0, -1)
    velocity = Vector2.ZERO
    _buffer = 0.0
    _coyote = 0.0
    _land = 0.0
    _clock = 0.0
    _facing = 1.0
    visual.scale.x = 1.0
    animation_state = "idle"
    frame_index = 0
    _show_frame(0)
    $Camera2D.reset_smoothing()
