extends CharacterBody2D

@export var walk_speed: float = 58.0
@export var run_speed: float = 96.0
@export var acceleration: float = 900.0
@export var deceleration: float = 1100.0
@export var gravity: float = 1600.0
@export var jump_speed: float = 640.0
@export var coyote_seconds: float = 0.10
@export var buffer_seconds: float = 0.12

const IdleAnimator = preload("res://scripts/celandine_animator.gd")
const CHARACTER_NAME := "Celandine"
@onready var visual: Node2D = $Visual
@onready var sprite: Sprite2D = $Visual/Sprite
var animation_state: String = "idle"
var frame_index: int = 0
var hd_art: bool = false
var animator = IdleAnimator.new()
var idle_pose_count: int = 12
var _motion: String = "idle"
var _coyote: float = 0.0
var _buffer: float = 0.0
var _land: float = 0.0
var _facing: float = 1.0

func _ready() -> void:
    _bind("move_left", [KEY_A, KEY_LEFT])
    _bind("move_right", [KEY_D, KEY_RIGHT])
    _bind("sprint", [KEY_SHIFT])
    _bind("jump", [KEY_SPACE])
    animator.setup(sprite)
    hd_art = animator.hd_art
    animation_state = animator.state

func _process(delta: float) -> void:
    animator.advance(_motion, delta, absf(velocity.x))
    animation_state = animator.state
    frame_index = animator.frame_index
    idle_pose_count = 24 if animation_state in ["idle_2", "walk", "run"] else 12 if animation_state == "idle_1" else 1

func preview_sway() -> void:
    animator.start_sway()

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
    if absf(velocity.x) > 1.0:
        _facing = signf(velocity.x)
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
    elif absf(velocity.x) > 1.0:
        next = "run" if absf(velocity.x) > walk_speed + 15.0 else "walk"
    _motion = next

func reset_player() -> void:
    position = Vector2(0, -1)
    velocity = Vector2.ZERO
    _buffer = 0.0
    _coyote = 0.0
    _land = 0.0
    _motion = "idle"
    _facing = 1.0
    visual.scale.x = 1.0
    animator.reset()
    animation_state = animator.state
    frame_index = 0
    idle_pose_count = 12
    $Camera2D.reset_smoothing()
