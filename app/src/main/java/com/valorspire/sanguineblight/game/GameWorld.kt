package com.valorspire.sanguineblight.game

import kotlin.math.abs

import android.content.Context
import android.graphics.Color
import android.graphics.RectF
import kotlin.math.hypot
import kotlin.random.Random

class GameWorld(private val context: Context) {
    val player = Player()
    val input = InputState()
    val sound = SoundEngine()
    val particles = ParticleSystem()
    val adaptive = AdaptiveTracker()
    val packCoordinator = PackCoordinator()

    val zones: List<ZoneData> = LevelRepository.buildAll24Chapters()
    var currentChapterIndex: Int = 0
    val currentZone: ZoneData get() = zones[currentChapterIndex]

    val enemies = ArrayList<Enemy>()
    val projectiles = ArrayList<Projectile>()

    var mode: GameMode = GameMode.TITLE
    var dialogueQueue: List<DialoguePage> = emptyList()
    var dialogueIndex: Int = 0
    var activeShrine: Shrine? = null
    var bossSoulDrop: BossSoulDrop? = null

    // Chapter 1 Awakening Cutscene + Ambush + Cornered Tutorial + Boss Soul Drop
    var ch1Phase: Chapter1Phase = Chapter1Phase.CUTSCENE
    var cutsceneBeatIndex: Int = 0
    var cutsceneBeatTimer: Float = 0f
    var cutsceneElapsed: Float = 0f
    var tutorialStep: Int = 0

    // Checkpoint & Souls-like Remnant
    var lastShrineChapter: Int = 0
    var lastShrineX: Float = 215f
    var lastShrineY: Float = 538f
    var remnant: CrimsonRemnant? = null

    // Camera & Juice
    var camX: Float = 0f
    var camY: Float = 0f
    var shakeTimer: Float = 0f
    var shakeIntensity: Float = 0f
    var hitStopTimer: Float = 0f
    var worldTime: Float = 0f
    var zoneBannerTimer: Float = 0f
    var zoneBannerTitle: String = ""
    var zoneBannerSub: String = ""

    var nearbyPrompt: String? = null
    private var nextEnemyId: Int = 1

    val rainX = FloatArray(55) { Random.nextFloat() * GameConfig.VIEW_W }
    val rainY = FloatArray(55) { Random.nextFloat() * GameConfig.VIEW_H }

    init {
        loadProgress()
        enterChapter(lastShrineChapter, lastShrineX, lastShrineY, showBanner = false)
    }

    fun startNewOrContinue() {
        sound.startBgm()
        sound.playSkill()
        if (currentChapterIndex == 0 && ch1Phase != Chapter1Phase.COMPLETE) {
            ch1Phase = Chapter1Phase.CUTSCENE
            player.hasRustedSword = false
            player.equippedWeapon = null
            player.hasOffhandShield = false
            player.isUnarmed = true
            player.isLimping = true
            enterChapter(0, zones[0].spawnX, zones[0].spawnY, showBanner = false)
            cutsceneBeatIndex = 0
            cutsceneBeatTimer = 0f
            cutsceneElapsed = 0f
            mode = GameMode.AWAKENING_CUTSCENE
        } else {
            player.isUnarmed = player.equippedWeapon == null
            player.isLimping = false
            mode = GameMode.PLAYING
            showZoneBanner(currentZone.name, currentZone.subtitle)
        }
    }

    fun showZoneBanner(title: String, sub: String) {
        zoneBannerTitle = title
        zoneBannerSub = sub
        zoneBannerTimer = 3.2f
    }

    fun enterChapter(chapterIdx: Int, spawnX: Float, spawnY: Float, showBanner: Boolean = true) {
        currentChapterIndex = chapterIdx.coerceIn(0, zones.lastIndex)
        if (currentChapterIndex > 0) {
            ch1Phase = Chapter1Phase.COMPLETE
            player.isLimping = false
            if (player.equippedWeapon == null) {
                player.shapeSoulIntoWeapon(SoulWeaponType.SWORD)
            }
        }
        bossSoulDrop = null
        player.resetPosition(spawnX, spawnY)
        projectiles.clear()
        particles.clear()
        respawnChapterEnemies()
        snapCamera()
        if (showBanner) {
            showZoneBanner(currentZone.name, currentZone.subtitle)
        }
    }

    fun respawnChapterEnemies() {
        enemies.clear()
        for (sp in currentZone.spawns) {
            val dormant = sp.startDormant && currentChapterIndex == 0 && ch1Phase != Chapter1Phase.CORNERED_BOSS_TUTORIAL
            enemies.add(
                Enemy(
                    id = nextEnemyId++,
                    type = sp.type,
                    x = sp.x,
                    y = sp.y,
                    patrolMinX = sp.patrolMinX,
                    patrolMaxX = sp.patrolMaxX,
                    chapterNumber = currentZone.chapterNumber,
                    customBossTitle = sp.customBossTitle,
                    startDormant = dormant
                )
            )
        }
    }

    private fun snapCamera() {
        camX = (player.centerX - GameConfig.VIEW_W * 0.45f).coerceIn(0f, (currentZone.width - GameConfig.VIEW_W).coerceAtLeast(0f))
        camY = (player.centerY - GameConfig.VIEW_H * 0.56f).coerceIn(0f, (currentZone.height - GameConfig.VIEW_H).coerceAtLeast(0f))
    }

    fun currentObjectiveText(): String? {
        if (currentChapterIndex != 0) return null
        return when (ch1Phase) {
            Chapter1Phase.EXPLORE_UNARMED -> "WEAK & UNARMED — LIMP RIGHT TO INSPECT THE DARK CORRIDOR"
            Chapter1Phase.AMBUSH_CHASE -> "NO WEAPON! RUN ALL THE WAY BACK LEFT TO THE STARTING ROOM!"
            Chapter1Phase.CORNERED_BOSS_TUTORIAL -> when (tutorialStep) {
                0 -> "TUTORIAL [1/4]: TAP [DASH] TO EVADE THE STEEL BLADE!"
                1 -> "TUTORIAL [2/4]: WAIT FOR THE GOLD GLINT & TAP [PARRY]!"
                2 -> "TUTORIAL [3/4]: TAP [FIST] TO STRIKE & LAND A RIPOSTE!"
                else -> "TUTORIAL [4/4]: DEFEAT THE IRONBOUND JAILER TO CLAIM ITS BOSS SOUL!"
            }
            Chapter1Phase.BOSS_SOUL_DROPPED -> "BOSS SOUL DROPPED — TOUCH THE GLOWING SOUL TO SHAPE YOUR STARTER WEAPON!"
            Chapter1Phase.COMPLETE -> "SOUL WEAPON FORGED — HEAD RIGHT TO CHAPTER II"
            else -> null
        }
    }

    fun update(dt: Float) {
        worldTime += dt
        updateRain(dt)

        if (zoneBannerTimer > 0f) zoneBannerTimer -= dt
        if (shakeTimer > 0f) shakeTimer -= dt

        when (mode) {
            GameMode.TITLE -> {
                if (input.tapAnywhere || input.jumpPressed || input.attackPressed) {
                    startNewOrContinue()
                }
                input.clearEdges()
                return
            }

            GameMode.AWAKENING_CUTSCENE -> {
                updateAwakeningCutscene(dt)
                input.clearEdges()
                return
            }

            GameMode.DIALOGUE -> {
                if (input.tapAnywhere || input.jumpPressed || input.attackPressed || input.interactPressed) {
                    val current = dialogueQueue.getOrNull(dialogueIndex)
                    current?.unlockArt?.let { art ->
                        if (player.unlockArt(art)) {
                            sound.playHeal()
                            particles.spawnRing(player.centerX, player.centerY, art.accentColor, 20f, 0.5f)
                            particles.spawnCallout(player.centerX, player.y - 30f, "UNLOCKED: ${art.displayName.uppercase()}", art.accentColor, 1.15f)
                            saveProgress()
                        }
                    }
                    dialogueIndex++
                    if (dialogueIndex >= dialogueQueue.size) {
                        mode = GameMode.PLAYING
                    }
                }
                input.clearEdges()
                return
            }

            GameMode.SOUL_FORGE -> {
                handleSoulForgeInput()
                input.clearEdges()
                return
            }

            GameMode.SHRINE_MENU -> {
                handleShrineMenuInput()
                input.clearEdges()
                return
            }

            GameMode.PAUSED -> {
                if (input.pausePressed || input.tapAnywhere) {
                    mode = GameMode.PLAYING
                }
                input.clearEdges()
                return
            }

            GameMode.DEAD -> {
                if (input.tapAnywhere || input.jumpPressed || input.interactPressed) {
                    respawnAtLastShrine()
                }
                input.clearEdges()
                return
            }

            GameMode.VICTORY -> {
                if (input.tapAnywhere || input.interactPressed) {
                    player.restAtShrine()
                    ch1Phase = Chapter1Phase.COMPLETE
                    enterChapter(1, zones[1].spawnX, zones[1].spawnY, showBanner = true)
                    mode = GameMode.PLAYING
                }
                input.clearEdges()
                return
            }

            GameMode.PLAYING -> Unit
        }

        if (input.pausePressed) {
            player.chargingAttack = false
            player.chargeTime = 0f
            player.guardHeld = false
            mode = GameMode.PAUSED
            input.clearEdges()
            return
        }

        if (hitStopTimer > 0f) {
            hitStopTimer -= dt
            particles.update(dt * 0.25f)
            input.clearEdges()
            return
        }

        adaptive.update(dt)
        updatePlayer(dt)
        updateChapter1ScriptedEvents()
        packCoordinator.update(dt, enemies, player)
        updateEnemies(dt)
        updateProjectiles(dt)
        checkCombatHits()
        checkWorldInteractions()
        particles.update(dt)
        updateCamera(dt)

        input.clearEdges()
    }

    private fun handleSoulForgeInput() {
        if (!input.tapAnywhere) return
        val tx = input.lastTapX
        val ty = input.lastTapY

        // Check all 14 Soul Weapon cards
        val weapons = SoulWeaponType.entries
        for (i in weapons.indices) {
            if (input.soulForgeWeaponRects[i].contains(tx, ty)) {
                if (player.hasRustedSword && weapons[i].isShield) return
                player.shapeSoulIntoWeapon(weapons[i])
                sound.playParryClang()
                saveProgress()
                return
            }
        }

        // Confirm & wield button
        if (input.soulForgeConfirmRect.contains(tx, ty) && player.equippedWeapon != null && !player.hasRustedSword) {
            sound.playHeal()
            if (currentChapterIndex == 0 && ch1Phase == Chapter1Phase.BOSS_SOUL_DROPPED) {
                ch1Phase = Chapter1Phase.COMPLETE
                bossSoulDrop = null
                player.hp = player.maxHp
                particles.spawnRing(player.centerX, player.centerY, GameConfig.GOLD_PARRY, 24f, 0.55f)
                particles.spawnCallout(player.centerX, player.y - 34f, "FORGED: ${player.weaponLabel()}", GameConfig.GOLD_PARRY, 1.25f)
            }
            saveProgress()
            mode = GameMode.PLAYING
        }
    }

    private fun updateAwakeningCutscene(dt: Float) {
        cutsceneElapsed += dt
        cutsceneBeatTimer += dt
        player.updateHair(dt)
        snapCamera()

        val beat = GameConfig.CH1_AWAKENING_BEATS.getOrNull(cutsceneBeatIndex)
        if (beat == null) {
            finishAwakeningCutscene()
            return
        }

        if (cutsceneBeatTimer >= beat.duration || (cutsceneBeatTimer > 1.1f && input.tapAnywhere)) {
            cutsceneBeatIndex++
            cutsceneBeatTimer = 0f
            if (cutsceneBeatIndex >= GameConfig.CH1_AWAKENING_BEATS.size) {
                finishAwakeningCutscene()
            }
        }
    }

    private fun finishAwakeningCutscene() {
        ch1Phase = Chapter1Phase.EXPLORE_UNARMED
        player.isUnarmed = true
        player.isLimping = true
        mode = GameMode.PLAYING
        showZoneBanner("CHAPTER I — THE BROKEN RELIQUARY", "Weak, limping, and unarmed — explore the corridor")
    }

    private fun updateChapter1ScriptedEvents() {
        if (currentChapterIndex != 0) return
        val jailer = enemies.firstOrNull { it.type == EnemyType.BOSS_JAILER } ?: return

        when (ch1Phase) {
            Chapter1Phase.EXPLORE_UNARMED -> {
                if (player.x >= 1060f) {
                    ch1Phase = Chapter1Phase.AMBUSH_CHASE
                    player.isLimping = false
                    jailer.state = EnemyState.APPROACH
                    jailer.facing = -1
                    jailer.x = 1440f
                    sound.playShriek()
                    triggerShake(0.35f, 12f)
                    dialogueQueue = listOf(
                        DialoguePage(
                            speaker = "AMBUSH IN THE DARK CORNER",
                            title = "COLD STEEL IN THE SHADOWS",
                            body = "A grotesque Blighted executioner drags a jagged steel cleaver out of the dark corner and swings straight at you! You have NO WEAPON—only your bare fists! Run all the way back to the chamber!"
                        )
                    )
                    dialogueIndex = 0
                    mode = GameMode.DIALOGUE
                }
            }

            Chapter1Phase.AMBUSH_CHASE -> {
                if (player.x <= 245f) {
                    ch1Phase = Chapter1Phase.CORNERED_BOSS_TUTORIAL
                    tutorialStep = 0
                    player.equipRustedSword()
                    if (jailer.x > 640f) jailer.x = 640f
                    jailer.state = EnemyState.APPROACH
                    jailer.attackCooldown = 0.85f
                    player.facing = 1
                    sound.playPostureBreak()
                    dialogueQueue = listOf(
                        DialoguePage(
                            speaker = "DEAD END — NO WAY OUT",
                            title = "FIGHT FOR YOUR LIFE",
                            body = "Your back hits the collapsed stone seal. There is no way out—and the Ironbound Jailer blocks the doorway with his steel weapon. You find a discarded rusted sword beside the sealed doorway."
                        ),
                        DialoguePage(
                            speaker = "COMBAT TUTORIAL — STORY BOSS",
                            title = "TRUE DAMAGE & BOSS SOUL",
                            body = "Every enemy deals TRUE DAMAGE—heavy blows can kill you in ONE HIT no matter your HP! Use [DASH] to evade red slams, [PARRY] on the GOLD GLINT to shatter his posture, and [ATK] for the follow-up. Slay him to claim his Boss Soul and shape your starter weapon!"
                        )
                    )
                    dialogueIndex = 0
                    mode = GameMode.DIALOGUE
                }
            }

            else -> Unit
        }
    }

    private fun handleShrineMenuInput() {
        if (input.pausePressed) {
            mode = GameMode.PLAYING
            return
        }
        if (!input.tapAnywhere) return
        val tx = input.lastTapX
        val ty = input.lastTapY

        when {
            input.shrineRects[0].contains(tx, ty) -> {
                val cost = player.upgradeCost(player.vitalityLevel)
                if (player.echoes >= cost) {
                    player.echoes -= cost
                    player.vitalityLevel++
                    player.hp = player.maxHp
                    sound.playHeal()
                    saveProgress()
                }
            }
            input.shrineRects[1].contains(tx, ty) -> {
                val cost = player.upgradeCost(player.bladeLevel)
                if (player.echoes >= cost) {
                    player.echoes -= cost
                    player.bladeLevel++
                    sound.playParryClang()
                    saveProgress()
                }
            }
            input.shrineRects[2].contains(tx, ty) -> {
                val cost = player.upgradeCost(player.focusLevel)
                if (player.echoes >= cost) {
                    player.echoes -= cost
                    player.focusLevel++
                    player.stamina = player.maxStamina
                    player.focus = player.maxFocus
                    sound.playSkill()
                    saveProgress()
                }
            }
            input.shrineRects[3].contains(tx, ty) -> {
                if (player.bossSoulsCollected > 0 || player.equippedWeapon != null) {
                    sound.playSkill()
                    mode = GameMode.SOUL_FORGE
                }
            }
            input.shrineRects[4].contains(tx, ty) -> {
                mode = GameMode.PLAYING
            }
        }
    }

    private fun updatePlayer(dt: Float) {
        val wasGrounded = player.onGround
        player.riposteVisualTimer = (player.riposteVisualTimer - dt).coerceAtLeast(0f)
        player.knockbackVisualTimer = (player.knockbackVisualTimer - dt).coerceAtLeast(0f)
        player.guardHeld = input.parryHeld && !player.isLimping && player.stamina > 0f &&
            player.dashTimer <= 0f && player.attackTimer <= 0f && player.healTimer <= 0f
        player.landingVisualTimer = (player.landingVisualTimer - dt).coerceAtLeast(0f)
        if (player.dashCooldown > 0f) player.dashCooldown -= dt
        if (player.attackCooldown > 0f) player.attackCooldown -= dt
        if (player.attackTimer > 0f) player.attackTimer -= dt
        if (player.comboResetTimer > 0f) {
            player.comboResetTimer -= dt
            if (player.comboResetTimer <= 0f) player.comboStep = 0
        }
        if (player.parryCooldown > 0f) player.parryCooldown -= dt
        if (player.parryTimer > 0f) player.parryTimer -= dt
        if (player.parrySuccessFlash > 0f) player.parrySuccessFlash -= dt
        if (player.invulnTimer > 0f) player.invulnTimer -= dt
        if (player.hurtFlashTimer > 0f) player.hurtFlashTimer -= dt
        if (player.artCooldown > 0f) player.artCooldown -= dt
        if (player.wallJumpLockTimer > 0f) player.wallJumpLockTimer -= dt

        if (player.attackTimer <= 0f && player.dashTimer <= 0f && !player.isGuarding && !player.chargingAttack) {
            player.stamina = (player.stamina + 42f * dt).coerceAtMost(player.maxStamina)
        }

        if (input.switchSkillPressed) {
            player.cycleArt()
            player.selectedArt?.let {
                particles.spawnCallout(player.centerX, player.y - 24f, it.displayName, it.accentColor, 0.9f)
            }
        }

        if (player.healTimer > 0f) {
            player.healTimer -= dt
            player.vx *= 0.8f
            if (player.healTimer <= 0f) {
                val healAmt = player.maxHp * GameConfig.HEAL_AMOUNT_FRAC
                player.hp = (player.hp + healAmt).coerceAtMost(player.maxHp)
                sound.playHeal()
                particles.spawnRing(player.centerX, player.centerY, GameConfig.CRIMSON_BRIGHT, 14f, 0.4f)
                particles.spawnCallout(player.centerX, player.y - 18f, "+${healAmt.toInt()} HP", Color.rgb(120, 255, 160), 1f)
            }
        } else if (input.healPressed && !player.isLimping && player.onGround && player.hp < player.maxHp && player.focus >= GameConfig.HEAL_FOCUS_COST) {
            player.focus -= GameConfig.HEAL_FOCUS_COST
            player.healTimer = GameConfig.HEAL_DURATION
            adaptive.recordHealOrRanged()
            particles.spawnCallout(player.centerX, player.y - 20f, "BINDING...", GameConfig.CRIMSON_BRIGHT, 0.85f)
        }

        if (player.artTimer > 0f) {
            player.artTimer -= dt
            when (player.activeArt) {
                SanguineArt.CRIMSON_LUNGE -> {
                    player.vx = player.facing * 1080f
                    player.vy = 0f
                    particles.spawnAfterimage(player.x, player.y, player.facing, GameConfig.CRIMSON_BRIGHT)
                }
                SanguineArt.SANGUINE_TEMPEST -> {
                    player.vx = input.moveX * GameConfig.MOVE_SPEED * 0.75f
                    player.vy = (player.vy * 0.7f).coerceAtMost(120f)
                }
                else -> Unit
            }
            if (player.artTimer <= 0f) player.activeArt = null
        }

        val chosenArt = player.selectedArt
        if (input.skillPressed && !player.isUnarmed && chosenArt != null && player.artCooldown <= 0f && player.focus >= chosenArt.focusCost && player.healTimer <= 0f) {
            triggerSanguineArt(chosenArt)
        }

        if (input.parryPressed && !player.isLimping && player.parryCooldown <= 0f && player.dashTimer <= 0f && player.healTimer <= 0f) {
            player.parryTimer = GameConfig.PARRY_GUARD_WINDOW
            player.parryCooldown = GameConfig.PARRY_COOLDOWN
            player.vx *= 0.35f
            sound.playSlash(if (player.activeShieldBonus) 0.85f else 1.45f)
        }

        if (input.dashPressed && !player.isLimping && player.dashCooldown <= 0f && player.stamina >= 18f && player.healTimer <= 0f) {
            player.stamina -= 18f
            player.dashTimer = GameConfig.DASH_DURATION
            player.dashCooldown = GameConfig.DASH_COOLDOWN
            player.invulnTimer = GameConfig.DASH_DURATION + 0.08f
            player.vy = 0f
            if (input.moveX != 0f) player.facing = if (input.moveX > 0f) 1 else -1
            player.vx = player.facing * GameConfig.DASH_SPEED
            sound.playDash()
            if (currentChapterIndex == 0 && ch1Phase == Chapter1Phase.CORNERED_BOSS_TUTORIAL && tutorialStep == 0) {
                tutorialStep = 1
                particles.spawnCallout(player.centerX, player.y - 30f, "DODGE MASTERED!", GameConfig.GOLD_PARRY, 1.1f)
            }
        }

        // Tap-release for a basic action; hold-release for the charged variant.
        val canCharge = !player.isLimping && player.healTimer <= 0f && player.hurtFlashTimer <= 0f && !player.isGuarding
        if (input.attackPressed && canCharge) {
            player.chargingAttack = true
            player.chargeTime = 0f
        }
        if (!canCharge) {
            player.chargingAttack = false
            player.chargeTime = 0f
        }
        if (player.chargingAttack && input.attackHeld) player.chargeTime = (player.chargeTime + dt).coerceAtMost(1f)
        val released = player.chargingAttack && input.attackReleased
        val charged = released && player.chargeTime >= 0.38f
        if (player.chargingAttack && !input.attackHeld) {
            player.chargingAttack = false
            player.chargeTime = 0f
        }
        val stamCost = player.currentWeaponStaminaCost * if (charged) 1.5f else 1f
        if (released && canCharge && player.attackCooldown <= 0f && player.stamina >= stamCost) {
            player.stamina -= stamCost
            player.heavyAttack = charged
            player.dashAttack = player.dashTimer > 0f
            if (player.dashAttack) player.dashTimer = 0f
            player.attackDuration = if (charged) 0.42f else GameConfig.ATTACK_DURATION
            player.attackTimer = player.attackDuration
            player.attackCooldown = maxOf(player.currentWeaponCooldown, if (charged) 0.48f else 0f)
            player.comboStep = (player.comboStep % 3) + 1
            player.comboResetTimer = GameConfig.COMBO_RESET_TIME
            player.attackHitIds.clear()

            player.attackDir = when {
                !player.isUnarmed && !player.onGround && input.aimDown -> {
                    adaptive.recordAirAttack()
                    AttackDirection.DOWN_POGO
                }
                !player.isUnarmed && input.aimUp -> AttackDirection.UP
                else -> {
                    adaptive.recordLightAttack()
                    AttackDirection.FORWARD
                }
            }
            if (player.onGround && player.attackDir == AttackDirection.FORWARD) {
                player.vx += player.facing * (if (player.isUnarmed) 80f else 115f)
            }

            // Staff fires a dark-crimson arcane bolt on every swing!
            if (player.equippedWeapon?.shootsArcane == true) {
                projectiles.add(
                    Projectile(
                        x = player.centerX + player.facing * 26f,
                        y = player.centerY - 4f,
                        vx = player.facing * 680f,
                        vy = 0f,
                        radius = 10f,
                        damage = player.baseDamage * 0.9f,
                        postureDamage = 14f,
                        fromPlayer = true,
                        color = GameConfig.CRIMSON_BRIGHT,
                        life = 1.2f
                    )
                )
            }

            val pitch = when (player.equippedWeapon) {
                SoulWeaponType.GREATSWORD, SoulWeaponType.HAMMER -> 0.58f
                SoulWeaponType.DAGGER, SoulWeaponType.TWIN_SWORD -> 1.45f
                SoulWeaponType.WHIP -> 1.35f
                else -> if (player.isUnarmed) 0.78f else 1.0f + player.comboStep * 0.1f
            }
            sound.playSlash(pitch)
        }

        if (player.onGround) {
            player.coyoteTimer = GameConfig.COYOTE_TIME
            player.jumpsLeft = if (player.isLimping) 1 else 2
        } else {
            player.coyoteTimer = (player.coyoteTimer - dt).coerceAtLeast(0f)
        }

        if (input.jumpPressed) {
            player.jumpBufferTimer = GameConfig.JUMP_BUFFER
        } else {
            player.jumpBufferTimer = (player.jumpBufferTimer - dt).coerceAtLeast(0f)
        }

        if (player.dashTimer > 0f) {
            player.dashTimer -= dt
            player.vy = 0f
            particles.spawnAfterimage(player.x, player.y, player.facing, Color.rgb(220, 220, 235))
        } else if (player.activeArt != SanguineArt.CRIMSON_LUNGE) {
            if (player.healTimer <= 0f && player.wallJumpLockTimer <= 0f) {
                val speed = if (player.isLimping) GameConfig.MOVE_SPEED * GameConfig.LIMP_SPEED_MULT else GameConfig.MOVE_SPEED
                val movementFactor = when {
                    player.isGuarding || player.chargingAttack -> 0.45f
                    input.aimDown && player.onGround && !player.isLimping -> 0.42f
                    else -> 1f
                }
                val targetVx = input.moveX * speed * movementFactor
                val accel = if (player.onGround) 24f else 14f
                player.vx += (targetVx - player.vx) * (accel * dt).coerceAtMost(1f)
                if (input.moveX != 0f && player.attackTimer <= 0f) {
                    player.facing = if (input.moveX > 0f) 1 else -1
                }
            }

            if (player.jumpBufferTimer > 0f && player.healTimer <= 0f) {
                when {
                    player.coyoteTimer > 0f -> {
                        player.vy = if (player.isLimping) GameConfig.JUMP_VELOCITY * 0.65f else GameConfig.JUMP_VELOCITY
                        player.onGround = false
                        player.jumpVisual = "jump"
                        player.coyoteTimer = 0f
                        player.jumpsLeft = if (player.isLimping) 0 else 1
                        player.jumpBufferTimer = 0f
                        sound.playDash()
                    }
                    !player.isLimping && player.onWallDir != 0 && !player.onGround -> {
                        player.vx = -player.onWallDir * GameConfig.WALL_JUMP_VX
                        player.vy = GameConfig.WALL_JUMP_VY
                        player.facing = -player.onWallDir
                        player.wallJumpLockTimer = 0.14f
                        player.jumpVisual = "wall_jump"
                        player.jumpsLeft = 1
                        player.jumpBufferTimer = 0f
                        sound.playDash()
                    }
                    !player.isLimping && player.jumpsLeft > 0 -> {
                        player.vy = GameConfig.DOUBLE_JUMP_VELOCITY
                        player.jumpVisual = "double_jump"
                        player.jumpsLeft--
                        player.jumpBufferTimer = 0f
                        particles.spawnRing(player.centerX, player.y + player.h, GameConfig.SILVER, 8f, 0.24f)
                        sound.playDash()
                    }
                }
            }

            if (!input.jumpHeld && player.vy < -280f) {
                player.vy *= 0.68f
            }

            player.vy = (player.vy + GameConfig.GRAVITY * dt).coerceAtMost(GameConfig.MAX_FALL_SPEED)
            if (!player.isLimping && player.onWallDir != 0 && !player.onGround && player.vy > GameConfig.WALL_SLIDE_SPEED) {
                player.vy = GameConfig.WALL_SLIDE_SPEED
            }
        }

        moveAndCollidePlayer(dt)
        if (!wasGrounded && player.onGround) player.landingVisualTimer = 0.18f
        if (player.onGround) player.jumpVisual = "jump"
        player.crouching = player.onGround && input.aimDown && !player.isLimping &&
            player.attackTimer <= 0f && player.dashTimer <= 0f && player.healTimer <= 0f && !player.isGuarding
        val resting = player.onGround && abs(player.vx) <= 15f && !player.crouching &&
            !player.isLimping && player.attackTimer <= 0f && player.dashTimer <= 0f &&
            player.healTimer <= 0f && !player.isGuarding && player.hurtFlashTimer <= 0f
        player.idleVisualTime = if (resting) player.idleVisualTime + dt else 0f
        player.updateHair(dt)
    }

    private fun triggerSanguineArt(art: SanguineArt) {
        player.focus -= art.focusCost
        player.artCooldown = art.cooldown
        player.activeArt = art
        player.artHitIds.clear()
        sound.playSkill()
        triggerShake(0.14f, 6f)

        when (art) {
            SanguineArt.CRIMSON_LUNGE -> {
                player.artTimer = 0.24f
                player.invulnTimer = 0.26f
                particles.spawnBloodBurst(player.centerX, player.centerY, 16, art.accentColor)
            }
            SanguineArt.BLOOD_NEEDLES -> {
                player.artTimer = 0.12f
                adaptive.recordHealOrRanged()
                val angles = floatArrayOf(-0.14f, 0f, 0.14f)
                for (ang in angles) {
                    val spd = 720f
                    projectiles.add(
                        Projectile(
                            x = player.centerX + player.facing * 20f,
                            y = player.centerY - 4f,
                            vx = player.facing * spd * kotlin.math.cos(ang),
                            vy = spd * kotlin.math.sin(ang),
                            radius = 9f,
                            damage = player.baseDamage * 0.85f,
                            postureDamage = 18f,
                            fromPlayer = true,
                            color = art.accentColor,
                            life = 1.6f,
                            homing = true
                        )
                    )
                }
            }
            SanguineArt.SANGUINE_TEMPEST -> {
                player.artTimer = 0.36f
                particles.spawnRing(player.centerX, player.centerY, art.accentColor, 26f, 0.36f)
                particles.spawnBloodBurst(player.centerX, player.centerY, 22, art.accentColor)
            }
            SanguineArt.ECLIPSE_EXECUTION -> {
                player.artTimer = 0.28f
                particles.spawnRing(player.centerX, player.centerY, art.accentColor, 30f, 0.42f)
                projectiles.add(
                    Projectile(
                        x = player.centerX + player.facing * 28f,
                        y = player.centerY,
                        vx = player.facing * 640f,
                        vy = 0f,
                        radius = 28f,
                        damage = player.baseDamage * 2.4f,
                        postureDamage = 55f,
                        fromPlayer = true,
                        color = art.accentColor,
                        life = 1.1f,
                        piercing = true
                    )
                )
            }
        }
    }

    private fun moveAndCollidePlayer(dt: Float) {
        player.onWallDir = 0
        player.x += player.vx * dt
        val pRect = player.bounds
        for (plat in currentZone.platforms) {
            if (RectF.intersects(pRect, plat.rect)) {
                if (player.vx > 0f) {
                    player.x = plat.rect.left - player.w
                    player.onWallDir = 1
                } else if (player.vx < 0f) {
                    player.x = plat.rect.right
                    player.onWallDir = -1
                }
                player.vx = 0f
                pRect.set(player.x, player.y, player.x + player.w, player.y + player.h)
            }
        }

        player.onGround = false
        player.y += player.vy * dt
        pRect.set(player.x, player.y, player.x + player.w, player.y + player.h)
        for (plat in currentZone.platforms) {
            if (RectF.intersects(pRect, plat.rect)) {
                if (player.vy > 0f) {
                    player.y = plat.rect.top - player.h
                    player.onGround = true
                } else if (player.vy < 0f) {
                    player.y = plat.rect.bottom
                }
                player.vy = 0f
                pRect.set(player.x, player.y, player.x + player.w, player.y + player.h)
            }
        }

        if (player.y > currentZone.height + 120f) {
            killPlayer()
        }
    }

    private fun updateEnemies(dt: Float) {
        val isCh1Chase = currentChapterIndex == 0 && ch1Phase == Chapter1Phase.AMBUSH_CHASE
        for (enemy in enemies) {
            if (!enemy.isAlive) continue
            enemy.updateAI(
                dt = dt,
                player = player,
                adaptive = adaptive,
                projectiles = projectiles,
                particles = particles,
                sound = sound,
                chaseOnly = isCh1Chase,
                onBossPhaseTwo = {
                    val speaker = enemy.title.uppercase()
                    val body = if (enemy.type == EnemyType.BOSS_ALDRIC) {
                        "\"S-Seraphina... run! I can feel it tearing through my ribs—strike me down before there is nothing left of your brother!\""
                    } else {
                        "The monstrous boss roars as the Sanguine Blight surges—its heavy steel strikes are now LETHAL TRUE DAMAGE!"
                    }
                    dialogueQueue = listOf(DialoguePage(speaker, "PHASE II — BLOOD UNLEASHED", body))
                    dialogueIndex = 0
                    mode = GameMode.DIALOGUE
                }
            )

            if (enemy.type != EnemyType.SHRIEKER) {
                enemy.vy = (enemy.vy + GameConfig.GRAVITY * dt).coerceAtMost(GameConfig.MAX_FALL_SPEED)
            }

            enemy.x += enemy.vx * dt
            val eRect = enemy.bounds
            for (plat in currentZone.platforms) {
                if (RectF.intersects(eRect, plat.rect)) {
                    if (enemy.vx > 0f) enemy.x = plat.rect.left - enemy.w
                    else if (enemy.vx < 0f) enemy.x = plat.rect.right
                    enemy.vx = 0f
                    eRect.set(enemy.x, enemy.y, enemy.x + enemy.w, enemy.y + enemy.h)
                }
            }

            enemy.onGround = false
            enemy.y += enemy.vy * dt
            eRect.set(enemy.x, enemy.y, enemy.x + enemy.w, enemy.y + enemy.h)
            for (plat in currentZone.platforms) {
                if (RectF.intersects(eRect, plat.rect)) {
                    if (enemy.vy > 0f) {
                        enemy.y = plat.rect.top - enemy.h
                        enemy.onGround = true
                    } else if (enemy.vy < 0f) {
                        enemy.y = plat.rect.bottom
                    }
                    enemy.vy = 0f
                    eRect.set(enemy.x, enemy.y, enemy.x + enemy.w, enemy.y + enemy.h)
                }
            }
        }
    }

    private fun updateProjectiles(dt: Float) {
        var i = projectiles.size - 1
        while (i >= 0) {
            val pr = projectiles[i]
            pr.life -= dt
            if (pr.life <= 0f) {
                projectiles.removeAt(i)
                i--
                continue
            }

            if (pr.homing && pr.fromPlayer) {
                val target = enemies.filter { it.isAlive }
                    .minByOrNull { hypot((it.centerX - pr.x).toDouble(), (it.centerY - pr.y).toDouble()) }
                if (target != null) {
                    val dx = target.centerX - pr.x
                    val dy = target.centerY - pr.y
                    val d = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
                    if (d < 460f) {
                        pr.vx += (dx / d) * 1450f * dt
                        pr.vy += (dy / d) * 1450f * dt
                    }
                }
            }

            pr.x += pr.vx * dt
            pr.y += pr.vy * dt

            if (!pr.fromPlayer && player.activeArt == SanguineArt.SANGUINE_TEMPEST && player.artTimer > 0f) {
                if (hypot((pr.x - player.centerX).toDouble(), (pr.y - player.centerY).toDouble()) < 112.0) {
                    projectiles.removeAt(i)
                    particles.spawnParryShockwave(pr.x, pr.y)
                    sound.playParryClang()
                    i--
                    continue
                }
            }

            val prRect = RectF(pr.x - pr.radius, pr.y - pr.radius, pr.x + pr.radius, pr.y + pr.radius)
            if (!pr.piercing && currentZone.platforms.any { RectF.intersects(prRect, it.rect) }) {
                particles.spawnBloodBurst(pr.x, pr.y, 6, pr.color)
                projectiles.removeAt(i)
                i--
                continue
            }

            if (pr.fromPlayer) {
                var consumed = false
                for (enemy in enemies) {
                    if (!enemy.isAlive || pr.hitIds.contains(enemy.id)) continue
                    if (RectF.intersects(prRect, enemy.bounds)) {
                        pr.hitIds.add(enemy.id)
                        damageEnemy(enemy, pr.damage, pr.postureDamage, isArt = true)
                        if (!pr.piercing) {
                            consumed = true
                            break
                        }
                    }
                }
                if (consumed) projectiles.removeAt(i)
            } else if (RectF.intersects(prRect, player.bounds)) {
                if (player.isPerfectParryActive) {
                    player.focus = (player.focus + 18f).coerceAtMost(player.maxFocus)
                    sound.playParryClang()
                    particles.spawnParryShockwave(pr.x, pr.y)
                    particles.spawnCallout(player.centerX, player.y - 26f, "DEFLECT!", GameConfig.GOLD_PARRY, 1.15f)
                    hitStopTimer = 0.07f
                    projectiles.removeAt(i)
                } else {
                    val trueDmg = TrueDamageRules.computeTrueDamage(
                        playerMaxHp = player.maxHp,
                        chapterNumber = currentZone.chapterNumber,
                        weight = pr.attackWeight,
                        isBoss = pr.attackWeight == AttackWeight.HEAVY
                    )
                    damagePlayerTrue(trueDmg, if (pr.vx >= 0) 1 else -1, unblockable = false, weight = pr.attackWeight)
                    projectiles.removeAt(i)
                }
            }
            i--
        }
    }

    private fun checkCombatHits() {
        val atkBox = player.getAttackHitbox()
        if (atkBox != null) {
            if (!player.isUnarmed && player.attackDir == AttackDirection.DOWN_POGO && !player.attackHitIds.contains(-999)) {
                for (haz in currentZone.hazards) {
                    if (RectF.intersects(atkBox, haz.rect)) {
                        player.attackHitIds.add(-999)
                        player.vy = GameConfig.POGO_BOUNCE_VY
                        player.jumpsLeft = 1
                        sound.playParryClang()
                        particles.spawnBloodBurst(player.centerX, player.y + player.h + 16f, 8, GameConfig.SILVER)
                        break
                    }
                }
            }

            for (enemy in enemies) {
                if (!enemy.isAlive || player.attackHitIds.contains(enemy.id)) continue
                if (RectF.intersects(atkBox, enemy.bounds)) {
                    player.attackHitIds.add(enemy.id)
                    if (player.attackDir == AttackDirection.DOWN_POGO) {
                        player.vy = GameConfig.POGO_BOUNCE_VY
                        player.jumpsLeft = 1
                    }
                    val dmgMul = if (player.heavyAttack) 1.45f else if (player.comboStep == 3) 1.35f else 1.0f
                    damageEnemy(enemy, player.baseDamage * dmgMul, player.currentWeaponPosture * dmgMul, isArt = false)
                }
            }
        }

        val artBox = player.getArtHitbox()
        val art = player.activeArt
        if (artBox != null && art != null) {
            for (enemy in enemies) {
                if (!enemy.isAlive || player.artHitIds.contains(enemy.id)) continue
                if (RectF.intersects(artBox, enemy.bounds)) {
                    player.artHitIds.add(enemy.id)
                    val mult = when (art) {
                        SanguineArt.CRIMSON_LUNGE -> 1.85f
                        SanguineArt.SANGUINE_TEMPEST -> 1.65f
                        SanguineArt.ECLIPSE_EXECUTION -> 2.5f
                        else -> 1.2f
                    }
                    damageEnemy(enemy, player.baseDamage * mult, 48f, isArt = true)
                }
            }
        }

        val pBounds = player.bounds
        for (enemy in enemies) {
            if (!enemy.isAlive || enemy.attackHitDelivered) continue
            val eAtk = enemy.getAttackHitbox() ?: continue
            if (RectF.intersects(eAtk, pBounds)) {
                enemy.attackHitDelivered = true
                val unblockable = enemy.telegraph == AttackTelegraph.UNBLOCKABLE
                if (!unblockable && player.isPerfectParryActive) {
                    enemy.takeParryStagger(2.2f)
                    adaptive.recordParrySuccess()
                    player.focus = (player.focus + 30f).coerceAtMost(player.maxFocus)
                    player.stamina = (player.stamina + 25f).coerceAtMost(player.maxStamina)
                    player.parrySuccessFlash = 0.35f
                    player.parryCooldown = 0.12f
                    hitStopTimer = 0.11f
                    triggerShake(0.22f, 11f)
                    sound.playParryClang()
                    particles.spawnParryShockwave((player.centerX + enemy.centerX) * 0.5f, player.centerY)
                    particles.spawnCallout(player.centerX, player.y - 30f, "PERFECT PARRY!", GameConfig.GOLD_PARRY, 1.3f)

                    if (currentChapterIndex == 0 && ch1Phase == Chapter1Phase.CORNERED_BOSS_TUTORIAL && tutorialStep <= 1) {
                        tutorialStep = 2
                    }
                } else {
                    val isCh1Tut = currentChapterIndex == 0 && ch1Phase == Chapter1Phase.CORNERED_BOSS_TUTORIAL
                    val trueDmg = TrueDamageRules.computeTrueDamage(
                        playerMaxHp = player.maxHp,
                        chapterNumber = currentZone.chapterNumber,
                        weight = enemy.currentAttackWeight,
                        isBoss = enemy.type.isBoss,
                        isChapter1Tutorial = isCh1Tut
                    )
                    damagePlayerTrue(trueDmg, enemy.facing, unblockable, enemy.currentAttackWeight)
                }
            }
        }

        for (haz in currentZone.hazards) {
            if (RectF.intersects(pBounds, haz.rect)) {
                val spikeTrue = player.maxHp * 0.22f
                damagePlayerTrue(spikeTrue, -player.facing, unblockable = true, weight = AttackWeight.LIGHT)
                player.vy = -480f
            }
        }
    }

    private fun damageEnemy(enemy: Enemy, rawDamage: Float, postureDmg: Float, isArt: Boolean) {
        if (!isArt && enemy.state == EnemyState.APPROACH &&
            (enemy.type == EnemyType.HALBERDIER || enemy.type == EnemyType.BOSS_ALDRIC) &&
            adaptive.antiSpamActive && Random.nextFloat() < 0.40f
        ) {
            enemy.state = EnemyState.BLOCKING
            enemy.stateTimer = 0.45f
            sound.playParryClang()
            particles.spawnCallout(enemy.centerX, enemy.y - 24f, "GUARDED!", GameConfig.SILVER, 0.95f)
            return
        }

        val isRiposte = enemy.state == EnemyState.STAGGERED
        val finalDmg = if (isRiposte) rawDamage * player.currentWeaponRiposteMult else rawDamage

        enemy.hp -= finalDmg
        enemy.hurtFlash = 0.16f
        enemy.posture = (enemy.posture + postureDmg).coerceAtMost(enemy.maxPosture)
        val focusGain = if (player.equippedWeapon == SoulWeaponType.STAFF) 18f else 12f
        player.focus = (player.focus + if (isRiposte) 24f else focusGain).coerceAtMost(player.maxFocus)

        val pushDir = if (enemy.centerX >= player.centerX) 1 else -1
        enemy.vx = pushDir * (if (enemy.type == EnemyType.BRUTE || enemy.type.isBoss) 95f else 220f)

        particles.spawnBloodBurst(enemy.centerX, enemy.centerY, if (isRiposte) 24 else 12)
        if (isRiposte) {
            player.riposteVisualTimer = 0.30f
            hitStopTimer = 0.09f
            triggerShake(0.24f, 12f)
            sound.playPostureBreak()
            particles.spawnCallout(enemy.centerX, enemy.y - 34f, "RIPOSTE ${finalDmg.toInt()}!", GameConfig.GOLD_PARRY, 1.35f)
            enemy.state = EnemyState.RECOVER
            enemy.stateTimer = 0.35f
            enemy.posture = 0f
            if (currentChapterIndex == 0 && ch1Phase == Chapter1Phase.CORNERED_BOSS_TUTORIAL && tutorialStep == 2) {
                tutorialStep = 3
            }
        } else {
            sound.playHit(isArt)
            particles.spawnCallout(enemy.centerX, enemy.y - 18f, "${finalDmg.toInt()}", Color.WHITE, if (isArt) 1.15f else 0.95f)
            if (currentChapterIndex == 0 && ch1Phase == Chapter1Phase.CORNERED_BOSS_TUTORIAL && tutorialStep == 2) {
                tutorialStep = 3
            }
            if (enemy.posture >= enemy.maxPosture && enemy.state != EnemyState.STAGGERED) {
                enemy.takeParryStagger(1.8f)
                sound.playPostureBreak()
                particles.spawnCallout(enemy.centerX, enemy.y - 36f, "POSTURE BROKEN!", GameConfig.GOLD_PARRY, 1.2f)
            }
        }

        if (enemy.hp <= 0f) {
            enemy.state = EnemyState.DEAD
            player.echoes += enemy.type.echoReward
            particles.spawnBloodBurst(enemy.centerX, enemy.centerY, 26, GameConfig.CRIMSON)
            particles.spawnCallout(enemy.centerX, enemy.y - 26f, "+${enemy.type.echoReward} ECHOES", GameConfig.CRIMSON_BRIGHT, 1.1f)
            triggerShake(0.18f, 8f)

            if (enemy.type.isBoss) {
                player.bossSoulsCollected++
                bossSoulDrop = BossSoulDrop(enemy.centerX, enemy.y + enemy.h, "Soul of ${enemy.title}")
                particles.spawnRing(enemy.centerX, enemy.centerY, GameConfig.GOLD_PARRY, 28f, 0.7f)
                particles.spawnCallout(enemy.centerX, enemy.y - 52f, "BOSS SOUL DROPPED!", GameConfig.GOLD_PARRY, 1.3f)
                if (currentChapterIndex == 0 && enemy.type == EnemyType.BOSS_JAILER) {
                    ch1Phase = Chapter1Phase.BOSS_SOUL_DROPPED
                    player.isLimping = false
                    dialogueQueue = listOf(
                        DialoguePage(
                            speaker = "BOSS SOUL MATERIALIZED",
                            title = "SHAPE YOUR STARTER SOUL WEAPON",
                            body = "The Ironbound Jailer collapses into black ash, leaving behind a pulsing crimson-silver Boss Soul! Walk into the glowing Soul to shape it into ANY weapon (Sword, Twin Sword, Greatsword, Dagger, Axe, Hammer, Staff, Whip, Halberd, Lance, Mace, Fist Weapon, Glaive — plus a Shield for any 1H weapon)!"
                        )
                    )
                    dialogueIndex = 0
                    mode = GameMode.DIALOGUE
                } else if (currentChapterIndex == GameConfig.TOTAL_CHAPTERS - 1 && enemy.type == EnemyType.BOSS_ALDRIC) {
                    sound.playPostureBreak()
                    mode = GameMode.VICTORY
                }
            }
            saveProgress()
        }
    }

    private fun damagePlayerTrue(trueDamage: Float, knockDir: Int, unblockable: Boolean, weight: AttackWeight) {
        if (player.invulnTimer > 0f) return

        val actualDmg = if (!unblockable && player.isGuarding) {
            val shieldMitigation = if (player.activeShieldBonus) 0.12f else 0.35f
            val stamDrain = if (player.activeShieldBonus) 12f else 22f
            player.stamina = (player.stamina - stamDrain).coerceAtLeast(0f)
            particles.spawnCallout(
                player.centerX, player.y - 22f,
                if (player.activeShieldBonus) "SHIELD BLOCK!" else "GUARD",
                GameConfig.SILVER, 0.95f
            )
            sound.playParryClang()
            trueDamage * shieldMitigation
        } else {
            sound.playHit(weight == AttackWeight.HEAVY || weight == AttackWeight.EXECUTION)
            trueDamage
        }

        player.hp -= actualDmg
        player.hurtFlashTimer = 0.25f
        player.knockbackVisualTimer = 0.32f
        player.chargingAttack = false
        player.chargeTime = 0f
        player.guardHeld = false
        player.invulnTimer = 0.72f
        player.healTimer = 0f
        player.vx = knockDir * 300f
        player.vy = -260f
        triggerShake(0.24f, if (weight == AttackWeight.EXECUTION) 14f else 10f)
        particles.spawnBloodBurst(player.centerX, player.centerY, 16, GameConfig.CRIMSON_BRIGHT)

        val tag = if (actualDmg >= player.maxHp) "ONE-HIT TRUE DMG!" else "-${actualDmg.toInt()} TRUE DMG"
        particles.spawnCallout(player.centerX, player.y - 34f, tag, GameConfig.CRIMSON_BRIGHT, if (actualDmg >= player.maxHp) 1.25f else 0.95f)

        if (player.hp <= 0f) {
            killPlayer()
        }
    }

    private fun killPlayer() {
        player.hp = 0f
        if (player.echoes > 0) {
            remnant = CrimsonRemnant(currentChapterIndex, player.centerX, player.y + player.h, player.echoes)
            player.echoes = 0
        }
        mode = GameMode.DEAD
        sound.playPostureBreak()
        saveProgress()
    }

    private fun respawnAtLastShrine() {
        player.restAtShrine()
        if (currentChapterIndex == 0 && ch1Phase == Chapter1Phase.CORNERED_BOSS_TUTORIAL) {
            enterChapter(0, 215f, 538f, showBanner = false)
            player.equipRustedSword()
            player.isLimping = false
            enemies.firstOrNull { it.type == EnemyType.BOSS_JAILER }?.let { boss ->
                boss.x = 640f
                boss.state = EnemyState.APPROACH
            }
        } else {
            enterChapter(lastShrineChapter, lastShrineX, lastShrineY, showBanner = true)
        }
        mode = GameMode.PLAYING
    }

    private fun checkWorldInteractions() {
        nearbyPrompt = null
        val pBounds = player.bounds

        // 1. Dropped Boss Soul -> open Soul Forge immediately on touch!
        bossSoulDrop?.let { drop ->
            if (RectF.intersects(pBounds, drop.bounds)) {
                sound.playSkill()
                mode = GameMode.SOUL_FORGE
                return
            }
        }

        remnant?.let { rem ->
            if (rem.chapterIndex == currentChapterIndex) {
                val rRect = RectF(rem.x - 36f, rem.y - 68f, rem.x + 36f, rem.y + 8f)
                if (RectF.intersects(pBounds, rRect)) {
                    player.echoes += rem.echoes
                    particles.spawnRing(rem.x, rem.y - 30f, GameConfig.CRIMSON_BRIGHT, 20f, 0.45f)
                    particles.spawnCallout(rem.x, rem.y - 54f, "RECLAIMED ${rem.echoes} ECHOES", GameConfig.GOLD_PARRY, 1.2f)
                    sound.playHeal()
                    remnant = null
                    saveProgress()
                }
            }
        }

        for (shrine in currentZone.shrines) {
            if (RectF.intersects(pBounds, shrine.bounds)) {
                nearbyPrompt = "TAP [ECHO] TO REST AT ${shrine.name.uppercase()}"
                if (input.interactPressed) {
                    activeShrine = shrine
                    lastShrineChapter = currentChapterIndex
                    lastShrineX = shrine.x - player.w * 0.5f
                    lastShrineY = shrine.y - player.h
                    player.restAtShrine()
                    respawnChapterEnemies()
                    sound.playHeal()
                    particles.spawnRing(shrine.x, shrine.y - 40f, GameConfig.LANTERN_GLOW, 20f, 0.5f)
                    saveProgress()
                    mode = GameMode.SHRINE_MENU
                    return
                }
            }
        }

        for (echo in currentZone.echoes) {
            if (RectF.intersects(pBounds, echo.bounds)) {
                nearbyPrompt = "TAP [ECHO] TO COMMUNE WITH MEMORY"
                if (input.interactPressed) {
                    echo.collected = true
                    dialogueQueue = echo.pages
                    dialogueIndex = 0
                    sound.playSkill()
                    mode = GameMode.DIALOGUE
                    return
                }
            }
        }

        val aliveBoss = enemies.any { it.isAlive && it.type.isBoss }
        for (portal in currentZone.portals) {
            if (RectF.intersects(pBounds, portal.rect)) {
                val isForward = portal.targetChapterIndex > currentChapterIndex
                if (isForward && (aliveBoss || bossSoulDrop != null)) {
                    nearbyPrompt = if (bossSoulDrop != null) {
                        "CLAIM THE BOSS SOUL TO SHAPE YOUR WEAPON FIRST"
                    } else {
                        "SEALED — DEFEAT THE STORY BOSS TO ADVANCE"
                    }
                } else {
                    nearbyPrompt = "TAP [ECHO] — ${portal.label}"
                    if (input.interactPressed) {
                        sound.playDash()
                        lastShrineChapter = portal.targetChapterIndex
                        lastShrineX = portal.targetX
                        lastShrineY = portal.targetY
                        enterChapter(portal.targetChapterIndex, portal.targetX, portal.targetY, showBanner = true)
                        saveProgress()
                        return
                    }
                }
            }
        }
    }

    private fun updateCamera(dt: Float) {
        val lookAhead = player.facing * 95f
        val targetX = (player.centerX + lookAhead - GameConfig.VIEW_W * 0.46f)
            .coerceIn(0f, (currentZone.width - GameConfig.VIEW_W).coerceAtLeast(0f))
        val targetY = (player.centerY - GameConfig.VIEW_H * 0.56f)
            .coerceIn(0f, (currentZone.height - GameConfig.VIEW_H).coerceAtLeast(0f))

        camX += (targetX - camX) * (7.5f * dt).coerceAtMost(1f)
        camY += (targetY - camY) * (6.5f * dt).coerceAtMost(1f)
    }

    private fun updateRain(dt: Float) {
        for (i in rainX.indices) {
            rainX[i] -= 180f * dt
            rainY[i] += 690f * dt
            if (rainY[i] > GameConfig.VIEW_H) {
                rainY[i] = -20f
                rainX[i] = Random.nextFloat() * (GameConfig.VIEW_W + 220f)
            }
        }
    }

    fun triggerShake(duration: Float, intensity: Float) {
        if (duration > shakeTimer) shakeTimer = duration
        if (intensity > shakeIntensity) shakeIntensity = intensity
    }

    fun saveProgress() {
        val prefs = context.getSharedPreferences("valorspire_save_v3", Context.MODE_PRIVATE)
        val artsStr = player.unlockedArts.joinToString(",") { it.name }
        prefs.edit()
            .putInt("chapter", lastShrineChapter)
            .putFloat("sx", lastShrineX)
            .putFloat("sy", lastShrineY)
            .putInt("echoes", player.echoes)
            .putInt("vit", player.vitalityLevel)
            .putInt("blade", player.bladeLevel)
            .putInt("focus", player.focusLevel)
            .putBoolean("ch1_done", ch1Phase == Chapter1Phase.COMPLETE)
            .putString("weapon", if (player.hasRustedSword) "" else player.equippedWeapon?.name ?: "")
            .putBoolean("shield", player.hasOffhandShield)
            .putInt("boss_souls", player.bossSoulsCollected)
            .putString("arts", artsStr)
            .apply()
    }

    private fun loadProgress() {
        val prefs = context.getSharedPreferences("valorspire_save_v3", Context.MODE_PRIVATE)
        val ch1Done = prefs.getBoolean("ch1_done", false)
        ch1Phase = if (ch1Done) Chapter1Phase.COMPLETE else Chapter1Phase.CUTSCENE
        lastShrineChapter = prefs.getInt("chapter", 0).coerceIn(0, zones.lastIndex)
        lastShrineX = prefs.getFloat("sx", zones[lastShrineChapter].spawnX)
        lastShrineY = prefs.getFloat("sy", zones[lastShrineChapter].spawnY)
        player.echoes = prefs.getInt("echoes", 0)
        player.vitalityLevel = prefs.getInt("vit", 1)
        player.bladeLevel = prefs.getInt("blade", 1)
        player.focusLevel = prefs.getInt("focus", 1)
        player.bossSoulsCollected = prefs.getInt("boss_souls", 0)

        val wStr = prefs.getString("weapon", "") ?: ""
        player.equippedWeapon = if (wStr.isNotEmpty()) runCatching { SoulWeaponType.valueOf(wStr) }.getOrNull() else null
        player.hasOffhandShield = prefs.getBoolean("shield", false)
        player.isUnarmed = player.equippedWeapon == null
        player.isLimping = !ch1Done && lastShrineChapter == 0
        player.restAtShrine()

        val artsStr = prefs.getString("arts", "") ?: ""
        if (artsStr.isNotEmpty()) {
            artsStr.split(",").forEach { name ->
                runCatching { SanguineArt.valueOf(name) }.getOrNull()?.let { player.unlockArt(it) }
            }
        }
    }
}
