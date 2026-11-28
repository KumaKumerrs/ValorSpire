package com.valorspire.sanguineblight.game

import android.graphics.RectF
import kotlin.math.abs

enum class AttackDirection {
    FORWARD, UP, DOWN_POGO
}

data class Projectile(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    val damage: Float,
    val postureDamage: Float,
    val fromPlayer: Boolean,
    val color: Int,
    var life: Float,
    val piercing: Boolean = false,
    val homing: Boolean = false,
    val attackWeight: AttackWeight = AttackWeight.LIGHT,
    val hitIds: HashSet<Int> = HashSet()
)

data class CrimsonRemnant(
    val chapterIndex: Int,
    val x: Float,
    val y: Float,
    val echoes: Int
)

data class BossSoulDrop(
    val x: Float,
    val y: Float,
    val soulName: String
) {
    val bounds: RectF get() = RectF(x - 42f, y - 82f, x + 42f, y + 6f)
}

class Player {
    var x: Float = 180f
    var y: Float = 520f
    val w: Float = 34f
    val h: Float = 62f
    var vx: Float = 0f
    var vy: Float = 0f
    var facing: Int = 1

    // Chapter 1 vulnerability & Soul-Shaped Weapon loadout
    var isUnarmed: Boolean = true
    var hasRustedSword: Boolean = false
    var isLimping: Boolean = true
    var equippedWeapon: SoulWeaponType? = null
    var hasOffhandShield: Boolean = false
    var bossSoulsCollected: Int = 0

    // Movement & platforming
    var onGround: Boolean = false
    var onWallDir: Int = 0
    var coyoteTimer: Float = 0f
    var jumpBufferTimer: Float = 0f
    var jumpsLeft: Int = 2
    var dashTimer: Float = 0f
    var dashCooldown: Float = 0f
    var invulnTimer: Float = 0f
    var hurtFlashTimer: Float = 0f
    var wallJumpLockTimer: Float = 0f
    // Visual state timers, independent of collision and game simulation.
    var jumpVisual: String = "jump"
    var landingVisualTimer: Float = 0f
    var crouching: Boolean = false
    var idleVisualTime: Float = 0f

    // Combat & Parry
    var attackTimer: Float = 0f
    var attackDuration: Float = GameConfig.ATTACK_DURATION
    var chargingAttack: Boolean = false
    var chargeTime: Float = 0f
    var heavyAttack: Boolean = false
    var dashAttack: Boolean = false
    var guardHeld: Boolean = false
    var riposteVisualTimer: Float = 0f
    var knockbackVisualTimer: Float = 0f
    var attackCooldown: Float = 0f
    var comboStep: Int = 0
    var comboResetTimer: Float = 0f
    var attackDir: AttackDirection = AttackDirection.FORWARD
    val attackHitIds = HashSet<Int>()

    var parryTimer: Float = 0f
    var parryCooldown: Float = 0f
    var parrySuccessFlash: Float = 0f

    // Unlockable Sanguine Arts
    val unlockedArts = ArrayList<SanguineArt>()
    var selectedArtIndex: Int = 0
    var activeArt: SanguineArt? = null
    var artTimer: Float = 0f
    var artCooldown: Float = 0f
    val artHitIds = HashSet<Int>()

    // Healing (Bind)
    var healTimer: Float = 0f

    // RPG / Souls stats
    var vitalityLevel: Int = 1
    var bladeLevel: Int = 1
    var focusLevel: Int = 1

    val maxHp: Float get() = 100f + (vitalityLevel - 1) * 28f
    val maxStamina: Float get() = 100f + (focusLevel - 1) * 18f
    val maxFocus: Float get() = 100f + (focusLevel - 1) * 20f

    val baseDamage: Float
        get() {
            val base = if (isUnarmed || equippedWeapon == null) {
                11f + (bladeLevel - 1) * 3f
            } else {
                (20f + (bladeLevel - 1) * 7f) * (equippedWeapon?.damageMult ?: 1f)
            }
            return if (hasRustedSword) base * 0.72f else base
        }

    val currentWeaponCooldown: Float
        get() = if (isUnarmed) GameConfig.ATTACK_COOLDOWN else (equippedWeapon?.attackCooldown ?: GameConfig.ATTACK_COOLDOWN)

    val currentWeaponPosture: Float
        get() = if (isUnarmed) 22f else (equippedWeapon?.postureDmg ?: 22f)

    val currentWeaponRiposteMult: Float
        get() = if (isUnarmed) 2.8f else (equippedWeapon?.riposteMult ?: 2.8f)

    val currentWeaponStaminaCost: Float
        get() = if (isUnarmed) 9f else (equippedWeapon?.staminaCost ?: 10f)

    val activeShieldBonus: Boolean
        get() = !isUnarmed && hasOffhandShield && (equippedWeapon?.isOneHanded == true)

    var hp: Float = 100f
    var stamina: Float = 100f
    var focus: Float = 45f
    var echoes: Int = 0

    // Flowing long white hair ribbon points
    val hairX = FloatArray(6) { 180f }
    val hairY = FloatArray(6) { 535f }
    var animTime: Float = 0f

    val centerX: Float get() = x + w * 0.5f
    val centerY: Float get() = y + h * 0.5f
    val bounds: RectF get() = RectF(x, y, x + w, y + h)

    val isPerfectParryActive: Boolean
        get() {
            val bonus = if (activeShieldBonus) 0.08f else 0f
            return parryTimer > (GameConfig.PARRY_GUARD_WINDOW - (GameConfig.PARRY_ACTIVE_WINDOW + bonus))
        }

    val isGuarding: Boolean
        get() = parryTimer > 0f || guardHeld

    val selectedArt: SanguineArt?
        get() = if (unlockedArts.isEmpty()) null else unlockedArts[selectedArtIndex % unlockedArts.size]

    fun equipRustedSword() {
        hasRustedSword = true
        equippedWeapon = SoulWeaponType.SWORD
        isUnarmed = false
        hasOffhandShield = false
    }

    fun shapeSoulIntoWeapon(weapon: SoulWeaponType) {
        if (weapon.isShield) {
            if (equippedWeapon == null) {
                equippedWeapon = SoulWeaponType.SWORD
                isUnarmed = false
            }
            if (equippedWeapon?.isOneHanded == true) {
                hasOffhandShield = !hasOffhandShield
            }
            return
        }
        hasRustedSword = false
        equippedWeapon = weapon
        isUnarmed = false
        if (!weapon.isOneHanded) {
            hasOffhandShield = false
        }
    }

    fun weaponLabel(): String {
        if (isUnarmed || equippedWeapon == null) return "UNARMED (FISTS)"
        if (hasRustedSword) return "RUSTED SWORD"
        val wName = equippedWeapon!!.displayName.uppercase()
        return if (activeShieldBonus) "$wName + SHIELD" else wName
    }

    fun unlockArt(art: SanguineArt): Boolean {
        if (!unlockedArts.contains(art)) {
            unlockedArts.add(art)
            selectedArtIndex = unlockedArts.size - 1
            return true
        }
        return false
    }

    fun cycleArt() {
        if (unlockedArts.size > 1) {
            selectedArtIndex = (selectedArtIndex + 1) % unlockedArts.size
        }
    }

    fun upgradeCost(level: Int): Int = 60 + (level - 1) * 55

    fun restAtShrine() {
        hp = maxHp
        stamina = maxStamina
        if (focus < maxFocus * 0.6f) focus = maxFocus * 0.6f
        healTimer = 0f
        hurtFlashTimer = 0f
    }

    fun resetPosition(spawnX: Float, spawnY: Float) {
        x = spawnX
        y = spawnY
        vx = 0f
        vy = 0f
        dashTimer = 0f
        jumpVisual = "jump"
        landingVisualTimer = 0f
        crouching = false
        idleVisualTime = 0f
        attackTimer = 0f
        attackDuration = GameConfig.ATTACK_DURATION
        chargingAttack = false
        chargeTime = 0f
        heavyAttack = false
        dashAttack = false
        guardHeld = false
        riposteVisualTimer = 0f
        knockbackVisualTimer = 0f
        parryTimer = 0f
        artTimer = 0f
        activeArt = null
        healTimer = 0f
        for (i in hairX.indices) {
            hairX[i] = x + w * 0.5f
            hairY[i] = y + 14f
        }
    }

    fun getAttackHitbox(): RectF? {
        if (attackTimer <= 0f) return null
        if (isUnarmed || equippedWeapon == null) {
            val reach = 46f
            return if (facing > 0) RectF(x + w * 0.4f, y + 12f, x + w * 0.4f + reach, y + h - 8f)
            else RectF(x + w * 0.6f - reach, y + 12f, x + w * 0.6f, y + h - 8f)
        }
        val baseReach = equippedWeapon!!.reach
        return when (attackDir) {
            AttackDirection.FORWARD -> {
                val reach = if (comboStep == 3) baseReach * 1.16f else baseReach
                val padY = if (equippedWeapon == SoulWeaponType.GREATSWORD || equippedWeapon == SoulWeaponType.HAMMER || equippedWeapon == SoulWeaponType.GLAIVE) -14f else 4f
                if (facing > 0) RectF(x + w * 0.35f, y + padY, x + w * 0.35f + reach, y + h)
                else RectF(x + w * 0.65f - reach, y + padY, x + w * 0.65f, y + h)
            }
            AttackDirection.UP -> RectF(x - 26f, y - (baseReach * 0.78f).coerceAtLeast(56f), x + w + 26f, y + 18f)
            AttackDirection.DOWN_POGO -> RectF(x - 24f, y + h - 10f, x + w + 24f, y + h + (baseReach * 0.76f).coerceAtLeast(60f))
        }
    }

    fun getArtHitbox(): RectF? {
        if (isUnarmed) return null
        val art = activeArt ?: return null
        if (artTimer <= 0f) return null
        return when (art) {
            SanguineArt.CRIMSON_LUNGE -> RectF(x - 22f, y - 4f, x + w + 22f, y + h + 4f)
            SanguineArt.SANGUINE_TEMPEST -> RectF(centerX - 108f, centerY - 108f, centerX + 108f, centerY + 108f)
            SanguineArt.ECLIPSE_EXECUTION -> {
                val reach = 148f
                if (facing > 0) RectF(centerX - 10f, y - 24f, centerX + reach, y + h + 20f)
                else RectF(centerX - reach, y - 24f, centerX + 10f, y + h + 20f)
            }
            SanguineArt.BLOOD_NEEDLES -> null
        }
    }

    fun updateHair(dt: Float) {
        animTime += dt
        val anchorX = centerX - facing * 4f
        val anchorY = y + 12f
        hairX[0] = anchorX
        hairY[0] = anchorY
        for (i in 1 until hairX.size) {
            val targetX = hairX[i - 1] - facing * 9.5f - vx * 0.015f
            val targetY = hairY[i - 1] + 7.2f + (if (abs(vx) > 35f) kotlin.math.sin(animTime * 13f + i) * 2.4f else 0f)
            val lerp = (18f * dt).coerceAtMost(0.85f)
            hairX[i] += (targetX - hairX[i]) * lerp
            hairY[i] += (targetY - hairY[i]) * lerp
        }
    }
}
