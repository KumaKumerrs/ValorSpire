package com.valorspire.sanguineblight.game

import android.graphics.RectF
import android.view.KeyEvent
import android.view.MotionEvent
import kotlin.math.hypot

data class VirtualButton(
    val id: String,
    val label: String,
    val cx: Float,
    val cy: Float,
    val radius: Float,
    var pressed: Boolean = false
) {
    fun contains(x: Float, y: Float): Boolean {
        return hypot((x - cx).toDouble(), (y - cy).toDouble()) <= radius * 1.18
    }
}

class InputState {
    var moveX: Float = 0f
    var aimUp: Boolean = false
    var aimDown: Boolean = false
    var jumpHeld: Boolean = false

    var jumpPressed: Boolean = false
    var attackPressed: Boolean = false
    var attackHeld: Boolean = false
    var attackReleased: Boolean = false
    var parryHeld: Boolean = false
    var dashPressed: Boolean = false
    var parryPressed: Boolean = false
    var skillPressed: Boolean = false
    var switchSkillPressed: Boolean = false
    var healPressed: Boolean = false
    var interactPressed: Boolean = false
    var pausePressed: Boolean = false
    var tapAnywhere: Boolean = false
    var lastTapX: Float = 0f
    var lastTapY: Float = 0f

    private var keyLeft = false
    private var keyRight = false
    private var keyUp = false
    private var keyDown = false
    private var keyJump = false
    private var keyAttack = false
    private var keyParry = false

    val btnLeft = VirtualButton("LEFT", "<", 112f, 595f, 62f)
    val btnRight = VirtualButton("RIGHT", ">", 268f, 595f, 62f)
    val btnDown = VirtualButton("DOWN", "v", 190f, 655f, 44f)
    val btnUp = VirtualButton("UP", "^", 190f, 515f, 44f)

    val btnAttack = VirtualButton("ATK", "ATK", 1045f, 605f, 62f)
    val btnJump = VirtualButton("JUMP", "JMP", 1180f, 565f, 58f)
    val btnParry = VirtualButton("PARRY", "PARRY", 928f, 620f, 54f)
    val btnDash = VirtualButton("DASH", "DASH", 1168f, 440f, 50f)
    val btnSkill = VirtualButton("SKILL", "ART", 1042f, 472f, 52f)
    val btnSwitch = VirtualButton("CYCLE", "SWAP", 936f, 504f, 38f)
    val btnHeal = VirtualButton("HEAL", "BIND", 832f, 636f, 44f)
    val btnInteract = VirtualButton("ACT", "ECHO", 640f, 628f, 46f)
    val btnPause = VirtualButton("PAUSE", "||", 1222f, 48f, 32f)

    val actionButtons = listOf(
        btnLeft, btnRight, btnUp, btnDown,
        btnAttack, btnJump, btnParry, btnDash,
        btnSkill, btnSwitch, btnHeal, btnInteract, btnPause
    )

    // Shrine menu clickable rects (added Soul Forge button!)
    val shrineRects = listOf(
        RectF(330f, 225f, 950f, 292f), // Vitality
        RectF(330f, 308f, 950f, 375f), // Blade
        RectF(330f, 391f, 950f, 458f), // Focus/Stamina
        RectF(330f, 474f, 950f, 541f), // Reshape Boss Soul Weapon
        RectF(470f, 565f, 810f, 632f)  // Leave Shrine
    )

    // Soul Forge 14-weapon grid (5 columns x 3 rows) + Confirm button
    val soulForgeWeaponRects: List<RectF> = List(SoulWeaponType.entries.size) { idx ->
        val col = idx % 5
        val row = idx / 5
        val left = 115f + col * 214f
        val top = 175f + row * 116f
        RectF(left, top, left + 196f, top + 98f)
    }
    val soulForgeConfirmRect = RectF(450f, 595f, 830f, 662f)

    private val prevPressed = HashMap<String, Boolean>()

    fun handleTouchEvent(event: MotionEvent, viewW: Int, viewH: Int) {
        if (viewW <= 0 || viewH <= 0) return
        val sx = GameConfig.VIEW_W / viewW.toFloat()
        val sy = GameConfig.VIEW_H / viewH.toFloat()

        val action = event.actionMasked
        val actionIndex = event.actionIndex

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            tapAnywhere = true
            lastTapX = event.getX(actionIndex) * sx
            lastTapY = event.getY(actionIndex) * sy
        }

        for (b in actionButtons) b.pressed = false

        val pointerCount = event.pointerCount
        for (i in 0 until pointerCount) {
            if (action == MotionEvent.ACTION_CANCEL) break
            if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP || action == MotionEvent.ACTION_CANCEL)
                && i == actionIndex
            ) {
                continue
            }
            val vx = event.getX(i) * sx
            val vy = event.getY(i) * sy

            if (vx < 360f && vy > 430f) {
                if (btnLeft.contains(vx, vy) || vx < 168f) btnLeft.pressed = true
                if (btnRight.contains(vx, vy) || vx > 212f) btnRight.pressed = true
                if (btnUp.contains(vx, vy) || vy < 545f) btnUp.pressed = true
                if (btnDown.contains(vx, vy) || vy > 635f) btnDown.pressed = true
                continue
            }

            for (b in actionButtons) {
                if (b.id in listOf("LEFT", "RIGHT", "UP", "DOWN")) continue
                if (b.contains(vx, vy)) {
                    b.pressed = true
                }
            }
        }

        detectEdge(btnJump) { jumpPressed = true }
        detectEdge(btnAttack) { attackPressed = true }
        detectEdge(btnDash) { dashPressed = true }
        detectEdge(btnParry) { parryPressed = true }
        detectEdge(btnSkill) { skillPressed = true }
        detectEdge(btnSwitch) { switchSkillPressed = true }
        detectEdge(btnHeal) { healPressed = true }
        detectEdge(btnInteract) { interactPressed = true }
        detectEdge(btnPause) { pausePressed = true }

        syncContinuous()
        if (action == MotionEvent.ACTION_CANCEL) attackReleased = false
    }

    private fun detectEdge(btn: VirtualButton, onPress: () -> Unit) {
        val was = prevPressed[btn.id] ?: false
        if (btn.pressed && !was) {
            onPress()
        }
        prevPressed[btn.id] = btn.pressed
    }

    fun onKeyDown(keyCode: Int): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> keyLeft = true
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> keyRight = true
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP -> keyUp = true
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> keyDown = true
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_K -> {
                if (!keyJump) jumpPressed = true
                keyJump = true
            }
            KeyEvent.KEYCODE_J -> {
                if (!keyAttack) attackPressed = true
                keyAttack = true
            }
            KeyEvent.KEYCODE_L, KeyEvent.KEYCODE_SHIFT_LEFT -> dashPressed = true
            KeyEvent.KEYCODE_U -> {
                if (!keyParry) parryPressed = true
                keyParry = true
            }
            KeyEvent.KEYCODE_I -> skillPressed = true
            KeyEvent.KEYCODE_Q -> switchSkillPressed = true
            KeyEvent.KEYCODE_H -> healPressed = true
            KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_ENTER -> {
                interactPressed = true
                tapAnywhere = true
            }
            KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_P -> pausePressed = true
            else -> return false
        }
        syncContinuous()
        return true
    }

    fun onKeyUp(keyCode: Int): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> keyLeft = false
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> keyRight = false
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP -> keyUp = false
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> keyDown = false
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_K -> keyJump = false
            KeyEvent.KEYCODE_J -> keyAttack = false
            KeyEvent.KEYCODE_U -> keyParry = false
            else -> return false
        }
        syncContinuous()
        return true
    }

    private fun syncContinuous() {
        val left = btnLeft.pressed || keyLeft
        val right = btnRight.pressed || keyRight
        moveX = when {
            left && !right -> -1f
            right && !left -> 1f
            else -> 0f
        }
        aimUp = btnUp.pressed || keyUp
        aimDown = btnDown.pressed || keyDown
        jumpHeld = btnJump.pressed || keyJump
        val nextAttack = btnAttack.pressed || keyAttack
        if (attackHeld && !nextAttack) attackReleased = true
        attackHeld = nextAttack
        parryHeld = btnParry.pressed || keyParry
    }

    fun clearEdges() {
        jumpPressed = false
        attackPressed = false
        attackReleased = false
        dashPressed = false
        parryPressed = false
        skillPressed = false
        switchSkillPressed = false
        healPressed = false
        interactPressed = false
        pausePressed = false
        tapAnywhere = false
    }
}
