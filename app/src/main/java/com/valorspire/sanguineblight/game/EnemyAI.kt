package com.valorspire.sanguineblight.game

import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.random.Random

enum class EnemyType(
    val displayName: String,
    val baseHp: Float,
    val basePosture: Float,
    val speed: Float,
    val w: Float,
    val h: Float,
    val echoReward: Int,
    val isBoss: Boolean = false
) {
    STALKER("Blighted Stalker", 55f, 45f, 265f, 42f, 44f, 28),
    HALBERDIER("Crimson Halberdier", 105f, 75f, 168f, 46f, 76f, 48),
    SHRIEKER("Sanguine Shrieker", 50f, 38f, 195f, 40f, 44f, 36),
    BRUTE("Marrow Brute", 165f, 100f, 134f, 64f, 88f, 75),
    CRAWLING_HUSK("Crawling Husk", 45f, 35f, 140f, 55f, 28f, 24),
    BELLBORNE_ACOLYTE("Bellborne Acolyte", 85f, 55f, 115f, 42f, 70f, 42),
    // Story Bosses across the 24-chapter saga
    BOSS_JAILER("The Ironbound Jailer", 160f, 75f, 205f, 56f, 90f, 140, isBoss = true),
    BOSS_ALDRIC("Prince Aldric, Blighted Regent", 520f, 170f, 255f, 54f, 88f, 650, isBoss = true)
}

enum class EnemyState {
    DORMANT,
    PATROL,
    APPROACH,
    FLANK_LEAP,
    WINDUP,
    FEINT_PAUSE,
    ATTACK,
    RECOVER,
    BLOCKING,
    STAGGERED,
    DEAD
}

enum class PackRole {
    SOLO,
    VANGUARD,
    FLANKER,
    SUPPORT
}

enum class AttackTelegraph {
    PARRYABLE,    // Gold glint -> parry & riposte!
    UNBLOCKABLE,  // Crimson glint -> lethal heavy attack, must dodge!
    FEINT         // Violet shimmer -> delayed strike to bait early parries!
}

/**
 * True Damage Engine:
 * - ALL enemy damage is TRUE DAMAGE scaled as a percentage of the player's Max HP,
 *   so stacking infinite HP never trivializes Valorspire.
 * - Enemies scale stronger with each of the 24 chapters.
 * - Normal mobs (LIGHT / MEDIUM attacks) are capped strictly below 100% Max HP so they can't one-shot you.
 * - Heavy / Execution attacks (Brutes, Bosses, and late-chapter Halberdier cleaves) scale up to
 *   100%+ Max HP True Damage and CAN one-hit you if not parried or dodged!
 */
object TrueDamageRules {
    fun computeTrueDamage(
        playerMaxHp: Float,
        chapterNumber: Int,
        weight: AttackWeight,
        isBoss: Boolean,
        isChapter1Tutorial: Boolean = false
    ): Float {
        // Chapter 1 story-boss tutorial still deals true damage, with heavy strikes very lethal
        // unless parried/dodged, while light strikes give room to learn.
        val prog = ((chapterNumber - 1).coerceAtLeast(0)) / 23f // 0.0 (Ch1) .. 1.0 (Ch24)
        val frac = when (weight) {
            AttackWeight.LIGHT -> (0.24f + prog * 0.24f).coerceAtMost(0.50f)      // 24% -> 48% Max HP (never 1-shots)
            AttackWeight.MEDIUM -> (0.38f + prog * 0.30f).coerceAtMost(0.70f)     // 38% -> 68% Max HP (never 1-shots)
            AttackWeight.HEAVY -> {
                if (isChapter1Tutorial) 0.72f
                else if (isBoss) 0.88f + prog * 0.32f                              // 88% -> 120% (1-shots!)
                else 0.78f + prog * 0.34f                                          // 78% -> 112% (Brute/Elite heavy 1-shots in mid/late chapters!)
            }
            AttackWeight.EXECUTION -> {
                if (isChapter1Tutorial) 1.05f                                      // Even Ch1 Boss heavy steel cleave can 1-hit if not dodged/parried!
                else 1.08f + prog * 0.35f                                          // Guaranteed 1-hit True Damage if unmitigated!
            }
        }
        return (playerMaxHp * frac).coerceAtLeast(10f)
    }
}

class AdaptiveTracker {
    var spamScore: Float = 0f
    var parryScore: Float = 0f
    var airScore: Float = 0f
    var healPunishScore: Float = 0f

    val antiSpamActive: Boolean get() = spamScore >= 2.4f
    val feintActive: Boolean get() = parryScore >= 2.1f
    val antiAirActive: Boolean get() = airScore >= 2.0f
    val aggressivePunish: Boolean get() = healPunishScore >= 1.5f

    fun recordLightAttack() {
        spamScore = (spamScore + 0.85f).coerceAtMost(5f)
    }

    fun recordParrySuccess() {
        parryScore = (parryScore + 1.35f).coerceAtMost(5f)
    }

    fun recordAirAttack() {
        airScore = (airScore + 1.1f).coerceAtMost(5f)
    }

    fun recordHealOrRanged() {
        healPunishScore = (healPunishScore + 1.2f).coerceAtMost(4f)
    }

    fun update(dt: Float) {
        spamScore = (spamScore - dt * 0.24f).coerceAtLeast(0f)
        parryScore = (parryScore - dt * 0.16f).coerceAtLeast(0f)
        airScore = (airScore - dt * 0.20f).coerceAtLeast(0f)
        healPunishScore = (healPunishScore - dt * 0.22f).coerceAtLeast(0f)
    }

    fun activeAdaptationSummary(): String? = when {
        feintActive -> "BLIGHT ADAPTED: FEINT STRIKES"
        antiSpamActive -> "BLIGHT ADAPTED: COUNTER-GUARD"
        antiAirActive -> "BLIGHT ADAPTED: ANTI-AIR"
        aggressivePunish -> "BLIGHT ADAPTED: HEAL PUNISH"
        else -> null
    }
}

data class PackTether(
    val x1: Float, val y1: Float,
    val x2: Float, val y2: Float,
    var life: Float
)

class Enemy(
    val id: Int,
    val type: EnemyType,
    var x: Float,
    var y: Float,
    val patrolMinX: Float,
    val patrolMaxX: Float,
    val chapterNumber: Int,
    val customBossTitle: String? = null,
    startDormant: Boolean = false
) {
    val w: Float = type.w
    val h: Float = type.h
    var vx: Float = 0f
    var vy: Float = 0f
    var facing: Int = -1
    var onGround: Boolean = false

    private val chapterScale = 1f + (chapterNumber - 1) * 0.085f
    val maxHp: Float = type.baseHp * chapterScale
    val maxPosture: Float = type.basePosture * (1f + (chapterNumber - 1) * 0.04f)
    val moveSpeed: Float = type.speed * (1f + (chapterNumber - 1) * 0.012f).coerceAtMost(1.32f)

    var hp: Float = maxHp
    var posture: Float = 0f

    var state: EnemyState = if (startDormant) EnemyState.DORMANT else EnemyState.PATROL
    var stateTimer: Float = 0f
    var attackCooldown: Float = 0.6f + Random.nextFloat() * 0.45f
    var hurtFlash: Float = 0f

    var role: PackRole = PackRole.SOLO
    var telegraph: AttackTelegraph = AttackTelegraph.PARRYABLE
    var currentAttackWeight: AttackWeight = AttackWeight.LIGHT
    var attackHitDelivered: Boolean = false
    var isFeintStrike: Boolean = false

    var bossPhase: Int = 1
    var bossComboRemaining: Int = 0
    var bossDialogueShownP2: Boolean = false
    var animTime: Float = Random.nextFloat() * 6f

    val title: String get() = customBossTitle ?: type.displayName
    val centerX: Float get() = x + w * 0.5f
    val centerY: Float get() = y + h * 0.5f
    val bounds: RectF get() = RectF(x, y, x + w, y + h)
    val isAlive: Boolean get() = state != EnemyState.DEAD && hp > 0f

    fun getAttackHitbox(): RectF? {
        if (state != EnemyState.ATTACK) return null
        val reach = when (type) {
            EnemyType.STALKER -> 64f
            EnemyType.HALBERDIER -> 96f
            EnemyType.BRUTE -> 112f
            EnemyType.BOSS_JAILER -> 114f
            EnemyType.BOSS_ALDRIC -> if (bossPhase == 2) 120f else 100f
            EnemyType.SHRIEKER -> 48f
            EnemyType.CRAWLING_HUSK -> 52f
            EnemyType.BELLBORNE_ACOLYTE -> 85f
        }
        val topPad = if (type == EnemyType.BRUTE || type.isBoss) -26f else -8f
        return if (facing > 0) {
            RectF(x + w * 0.3f, y + topPad, x + w * 0.3f + reach, y + h + 8f)
        } else {
            RectF(x + w * 0.7f - reach, y + topPad, x + w * 0.7f, y + h + 8f)
        }
    }

    fun takeParryStagger(duration: Float = 2.0f) {
        state = EnemyState.STAGGERED
        stateTimer = duration
        posture = maxPosture
        vx = -facing * 220f
        attackHitDelivered = true
    }

    fun updateAI(
        dt: Float,
        player: Player,
        adaptive: AdaptiveTracker,
        projectiles: MutableList<Projectile>,
        particles: ParticleSystem,
        sound: SoundEngine,
        chaseOnly: Boolean = false,
        onBossPhaseTwo: () -> Unit
    ) {
        animTime += dt
        if (hurtFlash > 0f) hurtFlash -= dt
        if (attackCooldown > 0f) attackCooldown -= dt
        if (state == EnemyState.DEAD || state == EnemyState.DORMANT) return

        if (state != EnemyState.STAGGERED && posture > 0f) {
            posture = (posture - dt * 5.5f).coerceAtLeast(0f)
        }

        // Boss Phase 2 transition at 50% HP
        if (type.isBoss && bossPhase == 1 && hp <= maxHp * 0.5f) {
            bossPhase = 2
            state = EnemyState.RECOVER
            stateTimer = 0.65f
            particles.spawnRing(centerX, centerY, GameConfig.CRIMSON_BRIGHT, 26f, 0.55f)
            particles.spawnBloodBurst(centerX, centerY, 26, GameConfig.CRIMSON)
            particles.spawnCallout(centerX, y - 34f, "PHASE II: LETHAL FURY", GameConfig.CRIMSON_BRIGHT, 1.25f)
            sound.playShriek()
            if (!bossDialogueShownP2) {
                bossDialogueShownP2 = true
                onBossPhaseTwo()
            }
            return
        }

        val dx = player.centerX - centerX
        val dy = player.centerY - centerY
        val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()

        // Chapter 1 Ambush Chase mode: relentlessly stalks Seraphina back to the dead-end room!
        if (chaseOnly) {
            facing = if (dx >= 0) 1 else -1
            vx = facing * (moveSpeed * 1.15f)
            if (abs(dx) < 110f && attackCooldown <= 0f) {
                state = EnemyState.WINDUP
                stateTimer = 0.42f
                telegraph = AttackTelegraph.UNBLOCKABLE
                currentAttackWeight = AttackWeight.LIGHT
                attackHitDelivered = false
                attackCooldown = 1.2f
            }
            return
        }

        val detectRange = if (type.isBoss) 1250f else 560f

        when (state) {
            EnemyState.STAGGERED -> {
                vx *= 0.85f
                stateTimer -= dt
                if (stateTimer <= 0f) {
                    posture = 0f
                    state = EnemyState.APPROACH
                    attackCooldown = 0.6f
                }
            }

            EnemyState.BLOCKING -> {
                vx *= 0.8f
                facing = if (dx >= 0) 1 else -1
                stateTimer -= dt
                if (stateTimer <= 0f) {
                    startAttack(player, adaptive, sound, forceCounter = true)
                }
            }

            EnemyState.PATROL -> {
                if (dist < detectRange) {
                    state = EnemyState.APPROACH
                    if (type == EnemyType.SHRIEKER || type.isBoss) {
                        sound.playShriek()
                    }
                } else {
                    vx = facing * moveSpeed * 0.42f
                    if (x < patrolMinX) facing = 1
                    if (x + w > patrolMaxX) facing = -1
                }
            }

            EnemyState.FLANK_LEAP -> {
                stateTimer -= dt
                if (stateTimer <= 0f || (onGround && vy >= 0f)) {
                    facing = if (dx >= 0) 1 else -1
                    state = EnemyState.APPROACH
                    if (dist < 130f && attackCooldown <= 0f) {
                        startAttack(player, adaptive, sound)
                    }
                }
            }

            EnemyState.APPROACH -> {
                facing = if (dx >= 0) 1 else -1

                // Adaptive Heal-Punish
                if (player.healTimer > 0f && dist < 340f && attackCooldown <= 0.25f) {
                    if (type == EnemyType.STALKER || type.isBoss) {
                        vx = facing * moveSpeed * 1.6f
                        particles.spawnCallout(centerX, y - 20f, "PUNISH!", GameConfig.CRIMSON_BRIGHT, 0.9f)
                        startAttack(player, adaptive, sound)
                        return
                    }
                }

                if (type == EnemyType.SHRIEKER) {
                    val idealDist = 270f
                    vx = when {
                        dist < idealDist - 55f -> -facing * moveSpeed * 0.85f
                        dist > idealDist + 65f -> facing * moveSpeed * 0.85f
                        else -> 0f
                    }
                    val targetY = (player.y - 120f).coerceAtLeast(80f)
                    vy = ((targetY - y) * 3.2f).coerceIn(-220f, 220f)
                    if (attackCooldown <= 0f && dist < 520f) {
                        startAttack(player, adaptive, sound)
                    }
                } else {
                    if (type != EnemyType.CRAWLING_HUSK && type != EnemyType.BELLBORNE_ACOLYTE && role == PackRole.FLANKER && onGround && dist in 110f..250f && Random.nextFloat() < 0.045f) {
                        vy = -660f
                        vx = facing * (moveSpeed * 1.85f)
                        state = EnemyState.FLANK_LEAP
                        stateTimer = 0.55f
                        particles.spawnCallout(centerX, y - 16f, "FLANK", GameConfig.PURPLE_FEINT, 0.85f)
                        return
                    }

                    val desiredRange = when (type) {
                        EnemyType.STALKER -> 74f
                        EnemyType.CRAWLING_HUSK -> 55f
                        EnemyType.BELLBORNE_ACOLYTE -> 82f
                        EnemyType.HALBERDIER -> 96f
                        EnemyType.BRUTE -> 108f
                        EnemyType.BOSS_JAILER -> 105f
                        EnemyType.BOSS_ALDRIC -> if (bossPhase == 2) 135f else 104f
                        else -> 80f
                    }

                    val speedMul = if (role == PackRole.FLANKER) 1.18f else 1.0f
                    if (abs(dx) > desiredRange - 12f) {
                        vx = sign(dx) * moveSpeed * speedMul
                    } else {
                        vx *= 0.7f
                    }

                    if (adaptive.antiAirActive && dy < -75f && abs(dx) < 110f && attackCooldown <= 0f) {
                        startAttack(player, adaptive, sound)
                        return
                    }

                    if (abs(dx) <= desiredRange + 24f && abs(dy) < 110f && attackCooldown <= 0f) {
                        startAttack(player, adaptive, sound)
                    } else if (type == EnemyType.BOSS_ALDRIC && abs(dx) > 260f && attackCooldown <= 0f) {
                        vx = facing * 640f
                        startAttack(player, adaptive, sound)
                    }
                }
            }

            EnemyState.WINDUP -> {
                vx *= 0.82f
                stateTimer -= dt
                if (stateTimer <= 0f) {
                    if (isFeintStrike) {
                        isFeintStrike = false
                        state = EnemyState.FEINT_PAUSE
                        stateTimer = 0.24f
                        particles.spawnCallout(centerX, y - 22f, "FEINT!", GameConfig.PURPLE_FEINT, 0.9f)
                    } else {
                        executeAttackStrike(player, projectiles, particles, sound)
                    }
                }
            }

            EnemyState.FEINT_PAUSE -> {
                vx *= 0.85f
                facing = if (dx >= 0) 1 else -1
                stateTimer -= dt
                if (stateTimer <= 0f) {
                    telegraph = AttackTelegraph.PARRYABLE
                    executeAttackStrike(player, projectiles, particles, sound)
                }
            }

            EnemyState.ATTACK -> {
                vx *= 0.90f
                stateTimer -= dt
                if (stateTimer <= 0f) {
                    if (type.isBoss && bossComboRemaining > 0) {
                        bossComboRemaining--
                        facing = if (dx >= 0) 1 else -1
                        state = EnemyState.WINDUP
                        stateTimer = if (bossPhase == 2) 0.34f else 0.44f
                        val isHeavyFinisher = bossComboRemaining == 0 && bossPhase == 2
                        telegraph = if (isHeavyFinisher) AttackTelegraph.UNBLOCKABLE else AttackTelegraph.PARRYABLE
                        currentAttackWeight = if (isHeavyFinisher) AttackWeight.EXECUTION else AttackWeight.MEDIUM
                        attackHitDelivered = false
                    } else {
                        state = EnemyState.RECOVER
                        stateTimer = when (type) {
                            EnemyType.STALKER -> 0.36f
                            EnemyType.HALBERDIER -> 0.48f
                            EnemyType.BRUTE -> 0.72f
                            EnemyType.BOSS_JAILER -> 0.62f
                            EnemyType.BOSS_ALDRIC -> if (bossPhase == 2) 0.44f else 0.56f
                            EnemyType.SHRIEKER -> 0.55f
                            EnemyType.CRAWLING_HUSK -> 0.45f
                            EnemyType.BELLBORNE_ACOLYTE -> 0.62f
                        }
                        attackCooldown = when (type) {
                            EnemyType.STALKER -> 0.78f
                            EnemyType.HALBERDIER -> 1.05f
                            EnemyType.BRUTE -> 1.45f
                            EnemyType.SHRIEKER -> 1.65f
                            EnemyType.CRAWLING_HUSK -> 1.1f
                            EnemyType.BELLBORNE_ACOLYTE -> 1.55f
                            EnemyType.BOSS_JAILER -> 1.15f
                            EnemyType.BOSS_ALDRIC -> if (bossPhase == 2) 0.72f else 0.95f
                        }
                    }
                }
            }

            EnemyState.RECOVER -> {
                vx *= 0.82f
                stateTimer -= dt
                if (stateTimer <= 0f) {
                    state = EnemyState.APPROACH
                }
            }

            EnemyState.DEAD, EnemyState.DORMANT -> Unit
        }
    }

    private fun startAttack(
        player: Player,
        adaptive: AdaptiveTracker,
        sound: SoundEngine,
        forceCounter: Boolean = false
    ) {
        state = EnemyState.WINDUP
        attackHitDelivered = false
        facing = if (player.centerX >= centerX) 1 else -1

        val canFeint = (type == EnemyType.HALBERDIER || type == EnemyType.BOSS_ALDRIC || type == EnemyType.STALKER)
        isFeintStrike = !forceCounter && canFeint && adaptive.feintActive && Random.nextFloat() < 0.42f

        // Assign attack weight (determines True Damage & one-shot lethality!)
        currentAttackWeight = when (type) {
            EnemyType.STALKER, EnemyType.SHRIEKER, EnemyType.CRAWLING_HUSK -> AttackWeight.LIGHT
            EnemyType.BELLBORNE_ACOLYTE -> AttackWeight.MEDIUM
            EnemyType.HALBERDIER -> {
                if (chapterNumber >= 10 && Random.nextFloat() < 0.35f) AttackWeight.HEAVY else AttackWeight.MEDIUM
            }
            EnemyType.BRUTE -> {
                if (Random.nextFloat() < 0.55f) AttackWeight.EXECUTION else AttackWeight.HEAVY
            }
            EnemyType.BOSS_JAILER -> {
                if (bossPhase == 2 && Random.nextFloat() < 0.40f) AttackWeight.EXECUTION
                else if (Random.nextFloat() < 0.40f) AttackWeight.HEAVY
                else AttackWeight.MEDIUM
            }
            EnemyType.BOSS_ALDRIC -> {
                if (bossPhase == 2 && Random.nextFloat() < 0.42f) AttackWeight.EXECUTION
                else if (Random.nextFloat() < 0.35f) AttackWeight.HEAVY
                else AttackWeight.MEDIUM
            }
        }

        telegraph = when {
            isFeintStrike -> AttackTelegraph.FEINT
            currentAttackWeight == AttackWeight.EXECUTION -> AttackTelegraph.UNBLOCKABLE
            type == EnemyType.BRUTE && currentAttackWeight == AttackWeight.HEAVY -> AttackTelegraph.UNBLOCKABLE
            else -> AttackTelegraph.PARRYABLE
        }

        stateTimer = when (type) {
            EnemyType.STALKER -> 0.35f
            EnemyType.CRAWLING_HUSK -> 0.42f
            EnemyType.BELLBORNE_ACOLYTE -> 0.6f
            EnemyType.HALBERDIER -> 0.45f
            EnemyType.SHRIEKER -> 0.48f
            EnemyType.BRUTE -> 0.65f
            EnemyType.BOSS_JAILER -> if (currentAttackWeight == AttackWeight.EXECUTION) 0.68f else 0.52f
            EnemyType.BOSS_ALDRIC -> if (bossPhase == 2) 0.36f else 0.44f
        }

        if (type == EnemyType.BOSS_ALDRIC) {
            bossComboRemaining = if (bossPhase == 2) 2 else 1
        } else if (type == EnemyType.BOSS_JAILER) {
            bossComboRemaining = if (bossPhase == 2) 1 else 0
        }

        if (type == EnemyType.SHRIEKER) sound.playShriek()
    }

    private fun executeAttackStrike(
        player: Player,
        projectiles: MutableList<Projectile>,
        particles: ParticleSystem,
        sound: SoundEngine
    ) {
        state = EnemyState.ATTACK
        stateTimer = when (type) {
            EnemyType.BRUTE, EnemyType.BOSS_JAILER -> 0.24f
            EnemyType.BOSS_ALDRIC -> 0.20f
            else -> 0.17f
        }

        if (type == EnemyType.SHRIEKER) {
            val dx = player.centerX - centerX
            val dy = player.centerY - centerY
            val len = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
            val spd = 420f
            projectiles.add(
                Projectile(
                    x = centerX,
                    y = centerY,
                    vx = (dx / len) * spd,
                    vy = (dy / len) * spd,
                    radius = 10f,
                    damage = 0f, // True damage computed on hit
                    postureDamage = 0f,
                    fromPlayer = false,
                    color = GameConfig.CRIMSON_BRIGHT,
                    life = 2.6f,
                    attackWeight = AttackWeight.LIGHT
                )
            )
            attackHitDelivered = true
            return
        }

        val lunge = when (type) {
            EnemyType.STALKER -> 430f
            EnemyType.CRAWLING_HUSK -> 170f
            EnemyType.BELLBORNE_ACOLYTE -> 0f
            EnemyType.HALBERDIER -> 260f
            EnemyType.BRUTE -> 320f
            EnemyType.BOSS_JAILER -> 340f
            EnemyType.BOSS_ALDRIC -> if (bossPhase == 2) 540f else 390f
            else -> 0f
        }
        vx = facing * lunge
        sound.playSlash(if (type == EnemyType.BRUTE || type == EnemyType.BOSS_JAILER) 0.62f else 0.9f)

        if (type == EnemyType.BOSS_ALDRIC && bossPhase == 2 && telegraph == AttackTelegraph.UNBLOCKABLE) {
            projectiles.add(
                Projectile(
                    x = centerX + facing * 30f,
                    y = centerY,
                    vx = facing * 540f,
                    vy = 0f,
                    radius = 18f,
                    damage = 0f,
                    postureDamage = 0f,
                    fromPlayer = false,
                    color = GameConfig.CRIMSON_BRIGHT,
                    life = 1.9f,
                    piercing = true,
                    attackWeight = AttackWeight.HEAVY
                )
            )
            particles.spawnRing(centerX, centerY, GameConfig.CRIMSON_BRIGHT, 22f, 0.35f)
        }
    }
}

class PackCoordinator {
    val tethers = ArrayList<PackTether>()
    private var syncTimer: Float = 0f

    fun update(dt: Float, enemies: List<Enemy>, player: Player) {
        var i = tethers.size - 1
        while (i >= 0) {
            tethers[i].life -= dt
            if (tethers[i].life <= 0f) tethers.removeAt(i)
            i--
        }

        syncTimer -= dt
        if (syncTimer > 0f) return
        syncTimer = 0.55f

        val active = enemies.filter {
            it.isAlive && !it.type.isBoss && it.state != EnemyState.DORMANT &&
                abs(it.centerX - player.centerX) < 580f &&
                abs(it.centerY - player.centerY) < 320f
        }

        if (active.size < 2) {
            active.forEach { it.role = PackRole.SOLO }
            return
        }

        val sorted = active.sortedBy { abs(it.centerX - player.centerX) }
        sorted.forEachIndexed { idx, enemy ->
            enemy.role = when {
                enemy.type == EnemyType.SHRIEKER || enemy.type == EnemyType.BELLBORNE_ACOLYTE -> PackRole.SUPPORT
                idx == 0 -> PackRole.VANGUARD
                else -> PackRole.FLANKER
            }
        }

        val leader = sorted.first()
        for (k in 1 until sorted.size.coerceAtMost(3)) {
            val mate = sorted[k]
            tethers.add(PackTether(leader.centerX, leader.centerY, mate.centerX, mate.centerY, 0.45f))
        }
    }
}
