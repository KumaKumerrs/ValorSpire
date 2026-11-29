extends Node2D

@onready var player = $Player
@onready var camera: Camera2D = $Player/Camera2D
@onready var readout: Label = $Debug/Readout
var distance_origin: float = 0.0
var show_grid: bool = false

func _physics_process(_delta: float) -> void:
    # An infinite physics plane requires no terrain generation. Rebasing keeps
    # the character near the origin, preserving precision on long journeys.
    if absf(player.position.x) >= 8192.0:
        distance_origin += player.position.x
        player.position.x = 0.0
        camera.reset_smoothing()

func _process(_delta: float) -> void:
    queue_redraw()
    if readout.visible:
        var count: int = player.idle_pose_count
        readout.text = "CELANDINE / MOVEMENT LAB   |   FPS %d\n%s  %d/%d   |   X %.0f   |   Speed %.0f\n%s atlas   |   I sway   F2 grid   F3 debug   R reset" % [
            Engine.get_frames_per_second(), player.animation_state, player.frame_index + 1, count,
            distance_origin + player.position.x, absf(player.velocity.x), "48-sample gait" if player.animation_state in ["walk", "run"] else "Continuous idle"]

func _draw() -> void:
    if not is_instance_valid(player):
        return
    var center: float = camera.get_screen_center_position().x
    var span: float = maxf(3000.0, get_viewport_rect().size.x * 2.0)
    var left: float = center - span
    var right: float = center + span
    draw_rect(Rect2(left, 0, span * 2.0, 3000), Color("25262e"))
    draw_line(Vector2(left, 0), Vector2(right, 0), Color("555764"), 1.0)
    if show_grid:
        var first: float = floorf((left + distance_origin) / 128.0) * 128.0 - distance_origin
        var x: float = first
        while x <= right:
            draw_line(Vector2(x, 0), Vector2(x, 12), Color("727581"), 1.0)
            x += 128.0

func _unhandled_key_input(event: InputEvent) -> void:
    if event is InputEventKey and event.pressed and not event.echo:
        match event.physical_keycode:
            KEY_F2:
                show_grid = not show_grid
            KEY_F3:
                readout.visible = not readout.visible
            KEY_I:
                player.preview_sway()
            KEY_R:
                distance_origin = 0.0
                player.reset_player()
            KEY_F11:
                var fullscreen: bool = DisplayServer.window_get_mode() == DisplayServer.WINDOW_MODE_FULLSCREEN
                DisplayServer.window_set_mode(DisplayServer.WINDOW_MODE_WINDOWED if fullscreen else DisplayServer.WINDOW_MODE_FULLSCREEN)
