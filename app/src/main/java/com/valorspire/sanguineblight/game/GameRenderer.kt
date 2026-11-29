package com.valorspire.sanguineblight.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LightingColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

class GameRenderer(context: Context) {
    private val sprites = PixelSpriteAtlas(context)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pixelPaint = Paint().apply {
        isAntiAlias = false
        isFilterBitmap = false
    }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = true
    }
    private val flashFilter = LightingColorFilter(Color.WHITE, Color.rgb(210, 210, 210))
    private val staggerFilter = LightingColorFilter(Color.rgb(255, 220, 120), Color.rgb(60, 42, 0))
    private val stoneTilePaint = Paint().apply {
        isAntiAlias = false
        isFilterBitmap = false
        val sh = BitmapShader(sprites.stoneTile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        val m = Matrix()
        m.setScale(1.1f, 1.1f)
        sh.setLocalMatrix(m)
        shader = sh
    }
    private val spriteDst = RectF()
    private val bgDst = RectF()
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val path = Path()

    private fun drawPixelSprite(
        canvas: Canvas,
        bmp: Bitmap,
        centerX: Float,
        bottomY: Float,
        drawW: Float,
        drawH: Float,
        facing: Int,
        colorFilter: LightingColorFilter? = null
    ) {
        pixelPaint.colorFilter = colorFilter
        canvas.save()
        canvas.translate(centerX, bottomY)
        canvas.scale(if (facing < 0) -1f else 1f, 1f)
        spriteDst.set(-drawW * 0.5f, -drawH, drawW * 0.5f, 0f)
        canvas.drawBitmap(bmp, null, spriteDst, pixelPaint)
        canvas.restore()
        pixelPaint.colorFilter = null
    }

    fun render(canvas: Canvas, world: GameWorld, viewW: Int, viewH: Int) {
        if (viewW <= 0 || viewH <= 0) return

        canvas.save()
        canvas.scale(viewW / GameConfig.VIEW_W, viewH / GameConfig.VIEW_H)

        when (world.mode) {
            GameMode.TITLE -> renderTitleScreen(canvas, world)
            GameMode.AWAKENING_CUTSCENE -> renderAwakeningCutscene(canvas, world)
            else -> {
                renderGameplay(canvas, world)
                when (world.mode) {
                    GameMode.DIALOGUE -> renderDialogueOverlay(canvas, world)
                    GameMode.SOUL_FORGE -> renderSoulForgeOverlay(canvas, world)
                    GameMode.SHRINE_MENU -> renderShrineMenu(canvas, world)
                    GameMode.PAUSED -> renderCenterOverlay(
                        canvas,
                        "VIGIL PAUSED",
                        "Chapter ${world.currentZone.roman} / XXIV  •  Tap anywhere to resume",
                        Color.rgb(225, 225, 235)
                    )
                    GameMode.DEAD -> renderCenterOverlay(
                        canvas,
                        "THE BLIGHT CLAIMS YOU",
                        "Heavy True Damage is unforgiving — Tap to awaken and fight again",
                        GameConfig.CRIMSON_BRIGHT
                    )
                    GameMode.VICTORY -> renderVictoryScreen(canvas)
                    else -> Unit
                }
            }
        }

        canvas.restore()
    }

    // Optional performance overlay; Android Logcat also receives the same metrics.
    private val perfPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    fun renderPerformance(canvas: Canvas, viewW: Int, viewH: Int, stats: String) {
        if (viewW <= 0 || viewH <= 0) return
        canvas.save()
        canvas.scale(viewW / GameConfig.VIEW_W, viewH / GameConfig.VIEW_H)
        perfPaint.color = Color.argb(220, 12, 10, 18)
        canvas.drawRoundRect(12f, 10f, 900f, 48f, 5f, 5f, perfPaint)
        perfPaint.color = Color.WHITE
        perfPaint.textSize = 18f
        perfPaint.typeface = Typeface.MONOSPACE
        canvas.drawText(stats, 24f, 35f, perfPaint)
        canvas.restore()
    }

    private fun renderTitleScreen(canvas: Canvas, world: GameWorld) {
        sprites.titleBg?.let { bg ->
            bgDst.set(0f, 0f, GameConfig.VIEW_W, GameConfig.VIEW_H)
            canvas.drawBitmap(bg, null, bgDst, bgPaint)
            paint.color = Color.argb(155, 6, 3, 10)
            canvas.drawRect(0f, 0f, GameConfig.VIEW_W, GameConfig.VIEW_H, paint)
        } ?: renderBackdrop(canvas, world)

        // Seraphina Portrait on left side of Title Screen
        sprites.seraphinaPortrait?.let { port ->
            bgDst.set(36f, 115f, 340f, 650f)
            canvas.drawBitmap(port, null, bgDst, bgPaint)
            strokePaint.color = Color.argb(180, 165, 36, 62)
            strokePaint.strokeWidth = 3f
            canvas.drawRect(bgDst, strokePaint)
        }

        paint.shader = RadialGradient(
            GameConfig.VIEW_W * 0.5f, GameConfig.VIEW_H * 0.45f, 760f,
            intArrayOf(Color.TRANSPARENT, Color.argb(235, 3, 2, 5)),
            floatArrayOf(0.25f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, GameConfig.VIEW_W, GameConfig.VIEW_H, paint)
        paint.shader = null

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textPaint.color = GameConfig.CRIMSON_BRIGHT
        textPaint.textSize = 21f
        canvas.drawText("24-CHAPTER DARK FANTASY ANIME SOULS-LIKE", GameConfig.VIEW_W * 0.5f, 182f, textPaint)

        textPaint.color = GameConfig.SILVER
        textPaint.textSize = 76f
        canvas.drawText("VALORSPIRE", GameConfig.VIEW_W * 0.5f, 272f, textPaint)

        textPaint.color = GameConfig.CRIMSON
        textPaint.textSize = 36f
        canvas.drawText("SANGUINE BLIGHT", GameConfig.VIEW_W * 0.5f, 324f, textPaint)

        paint.color = GameConfig.CRIMSON
        canvas.drawRect(390f, 350f, 890f, 354f, paint)

        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textPaint.color = Color.argb(225, 220, 215, 224)
        textPaint.textSize = 21f
        canvas.drawText(
            "Princess Seraphina — Shape Boss Souls Into 14 Weapon Classes + Shield",
            GameConfig.VIEW_W * 0.5f, 400f, textPaint
        )
        textPaint.textSize = 18f
        textPaint.color = Color.argb(180, 190, 178, 194)
        canvas.drawText(
            "Strictly Dark Atmosphere  •  True Damage Combat  •  Adaptive Pack AI  •  Dark Fantasy BGM",
            GameConfig.VIEW_W * 0.5f, 438f, textPaint
        )

        val pulse = (155 + (sin(world.worldTime * 4.0) * 90).toInt()).coerceIn(75, 255)
        textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textPaint.color = Color.argb(pulse, 245, 198, 86)
        textPaint.textSize = 30f
        canvas.drawText("TAP ANYWHERE TO AWAKEN IN CHAPTER I", GameConfig.VIEW_W * 0.5f, 558f, textPaint)
    }

    private fun renderAwakeningCutscene(canvas: Canvas, world: GameWorld) {
        renderBackdrop(canvas, world)

        canvas.save()
        canvas.translate(-world.camX, -world.camY)
        renderWorldGeometry(canvas, world)
        renderChapter1DarkRoomAtmosphere(canvas, world)

        val riseProgress = (world.cutsceneElapsed / 8.5f).coerceIn(0f, 1f)
        canvas.save()
        val crouchOffset = (1f - riseProgress) * 24f
        canvas.translate(0f, crouchOffset)
        renderPlayer(canvas, world)
        canvas.restore()
        canvas.restore()

        val fadeAlpha = ((1f - (world.cutsceneElapsed / 3.5f).coerceIn(0f, 1f)) * 250).toInt()
        if (fadeAlpha > 0) {
            paint.color = Color.argb(fadeAlpha, 0, 0, 0)
            canvas.drawRect(0f, 0f, GameConfig.VIEW_W, GameConfig.VIEW_H, paint)
        }

        paint.color = Color.BLACK
        canvas.drawRect(0f, 0f, GameConfig.VIEW_W, 88f, paint)
        canvas.drawRect(0f, GameConfig.VIEW_H - 148f, GameConfig.VIEW_W, GameConfig.VIEW_H, paint)

        val beat = GameConfig.CH1_AWAKENING_BEATS.getOrNull(world.cutsceneBeatIndex)
        if (beat != null) {
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textPaint.color = GameConfig.CRIMSON_BRIGHT
            textPaint.textSize = 19f
            canvas.drawText(beat.speaker, GameConfig.VIEW_W * 0.5f, GameConfig.VIEW_H - 110f, textPaint)

            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textPaint.color = Color.rgb(232, 226, 234)
            textPaint.textSize = 22f
            drawWrappedText(canvas, beat.caption, 140f, GameConfig.VIEW_H - 72f, 1000f, 30f, centered = true)
        }
    }

    private fun renderChapter1DarkRoomAtmosphere(canvas: Canvas, world: GameWorld) {
        if (world.currentZone.chapterNumber != 1) return

        // Narrow shaft of pale moonlight peeking through the broken ceiling gap
        path.reset()
        path.moveTo(192f, 0f)
        path.lineTo(283f, 0f)
        path.lineTo(400f, 600f)
        path.lineTo(140f, 600f)
        path.close()
        paint.shader = LinearGradient(
            240f, 0f, 260f, 600f,
            Color.argb(65, 200, 212, 235),
            Color.argb(10, 160, 155, 185),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, paint)
        paint.shader = null

        paint.color = Color.argb(105, 225, 228, 242)
        for (i in 0..14) {
            val mx = 185f + ((i * 37 + world.worldTime * 8f) % 165f)
            val my = 120f + ((i * 53 + sin(world.worldTime * 0.9 + i).toFloat() * 18f) % 460f)
            canvas.drawCircle(mx, my, 2.2f, paint)
        }

        // Dead-end rubble on left wall
        paint.color = Color.rgb(30, 24, 34)
        canvas.drawRect(38f, 540f, 92f, 600f, paint)
        canvas.drawRect(38f, 495f, 68f, 540f, paint)

        // Oppressive blackness in the ambush corner
        paint.shader = LinearGradient(
            1120f, 0f, 1500f, 0f,
            Color.TRANSPARENT, Color.argb(230, 2, 1, 4), Shader.TileMode.CLAMP
        )
        canvas.drawRect(1120f, 130f, 1720f, 600f, paint)
        paint.shader = null
    }

    private fun renderBackdrop(canvas: Canvas, world: GameWorld) {
        val zone = world.currentZone
        val bgBmp = when {
            zone.chapterNumber == 1 -> sprites.ch1ReliquaryBg
            zone.isDarkInterior -> sprites.ch1ReliquaryBg
            else -> sprites.cathedralBg ?: sprites.titleBg
        }

        if (bgBmp != null) {
            // Smooth scrolling parallax gothic pixel-art environment!
            val parallaxOffset = -(world.camX * 0.18f) % GameConfig.VIEW_W
            bgDst.set(parallaxOffset, 0f, parallaxOffset + GameConfig.VIEW_W, GameConfig.VIEW_H)
            canvas.drawBitmap(bgBmp, null, bgDst, bgPaint)
            bgDst.set(parallaxOffset + GameConfig.VIEW_W, 0f, parallaxOffset + GameConfig.VIEW_W * 2f, GameConfig.VIEW_H)
            canvas.drawBitmap(bgBmp, null, bgDst, bgPaint)

            // Strictly dark gothic tint overlay so foreground sprites & glints pop cleanly
            paint.color = Color.argb(if (zone.chapterNumber == 1) 148 else 118, 6, 4, 12)
            canvas.drawRect(0f, 0f, GameConfig.VIEW_W, GameConfig.VIEW_H, paint)
        } else {
            paint.color = Color.rgb(6, 4, 10)
            canvas.drawRect(0f, 0f, GameConfig.VIEW_W, GameConfig.VIEW_H, paint)
        }

        if (zone.hasRain) {
            strokePaint.color = Color.argb(55, 185, 180, 200)
            strokePaint.strokeWidth = 1.8f
            for (i in world.rainX.indices) {
                val rx = world.rainX[i]
                val ry = world.rainY[i]
                canvas.drawLine(rx, ry, rx - 8f, ry + 26f, strokePaint)
            }
        }
    }

    private fun renderGameplay(canvas: Canvas, world: GameWorld) {
        renderBackdrop(canvas, world)

        val shakeX = if (world.shakeTimer > 0f) (Random.nextFloat() * 2f - 1f) * world.shakeIntensity else 0f
        val shakeY = if (world.shakeTimer > 0f) (Random.nextFloat() * 2f - 1f) * world.shakeIntensity else 0f

        canvas.save()
        canvas.translate(-world.camX + shakeX, -world.camY + shakeY)

        renderWorldGeometry(canvas, world)
        renderChapter1DarkRoomAtmosphere(canvas, world)
        renderInteractiveObjects(canvas, world)
        renderPackTethers(canvas, world)
        renderAfterimages(canvas, world)
        renderEnemies(canvas, world)
        renderPlayer(canvas, world)
        renderProjectiles(canvas, world)
        renderParticles(canvas, world)

        canvas.restore()

        // Strictly dark atmospheric vignette at all times (intensifies in dark rooms & low HP)
        val isLowHp = world.player.hp < world.player.maxHp * 0.35f
        val rCol = if (isLowHp) 155 else 4
        val alpha = if (isLowHp) (110 + sin(world.worldTime * 8.0) * 35).toInt() else 175
        paint.shader = RadialGradient(
            GameConfig.VIEW_W * 0.5f, GameConfig.VIEW_H * 0.5f, 720f,
            intArrayOf(Color.TRANSPARENT, Color.argb(alpha, rCol, 2, 8)),
            floatArrayOf(0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, GameConfig.VIEW_W, GameConfig.VIEW_H, paint)
        paint.shader = null

        renderHud(canvas, world)
        if (world.mode == GameMode.PLAYING) {
            renderTouchControls(canvas, world)
        }
    }

    private fun renderWorldGeometry(canvas: Canvas, world: GameWorld) {
        for (plat in world.currentZone.platforms) {
            canvas.drawRect(plat.rect, stoneTilePaint)

            paint.color = GameConfig.STONE_EDGE
            canvas.drawRect(plat.rect.left, plat.rect.top, plat.rect.right, (plat.rect.top + 6f).coerceAtMost(plat.rect.bottom), paint)

            strokePaint.color = Color.argb(95, 92, 78, 106)
            strokePaint.strokeWidth = 1.8f
            canvas.drawRect(plat.rect, strokePaint)
        }

        for (haz in world.currentZone.hazards) {
            val r = haz.rect
            val spikeW = 20f
            var sx = r.left
            while (sx < r.right) {
                path.reset()
                path.moveTo(sx, r.bottom)
                path.lineTo(sx + spikeW * 0.5f, r.top)
                path.lineTo((sx + spikeW).coerceAtMost(r.right), r.bottom)
                path.close()
                paint.color = Color.rgb(98, 18, 34)
                canvas.drawPath(path, paint)
                strokePaint.color = GameConfig.CRIMSON_BRIGHT
                strokePaint.strokeWidth = 1.6f
                canvas.drawPath(path, strokePaint)
                sx += spikeW
            }
        }
    }

    private fun renderInteractiveObjects(canvas: Canvas, world: GameWorld) {
        // Glowing Boss Soul Drop Orb (Walk into it to shape your Soul Weapon!)
        world.bossSoulDrop?.let { drop ->
            val sy = drop.y - 44f + sin(world.worldTime * 4.5).toFloat() * 8f
            paint.shader = RadialGradient(
                drop.x, sy, 76f,
                intArrayOf(Color.argb(200, 245, 200, 95), Color.argb(95, 210, 35, 65), Color.TRANSPARENT),
                floatArrayOf(0.2f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(drop.x, sy, 76f, paint)
            paint.shader = null
            paint.color = Color.WHITE
            canvas.drawCircle(drop.x, sy, 14f, paint)
            strokePaint.color = GameConfig.GOLD_PARRY
            strokePaint.strokeWidth = 3f
            canvas.drawCircle(drop.x, sy, 22f + sin(world.worldTime * 6.0).toFloat() * 3f, strokePaint)
        }

        for (shrine in world.currentZone.shrines) {
            val glowR = 88f + sin(world.worldTime * 5.0).toFloat() * 8f
            paint.shader = RadialGradient(
                shrine.x, shrine.y - 48f, glowR,
                intArrayOf(Color.argb(130, 225, 45, 78), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(shrine.x, shrine.y - 48f, glowR, paint)
            paint.shader = null
            sprites.propShrine?.let { bmp ->
                drawPixelSprite(canvas, bmp, shrine.x, shrine.y + 2f, 138f, 78f, 1)
            } ?: run {
                paint.color = Color.rgb(55, 48, 62)
                canvas.drawRect(shrine.x - 4f, shrine.y - 68f, shrine.x + 4f, shrine.y, paint)
                paint.color = GameConfig.LANTERN_GLOW
                canvas.drawCircle(shrine.x, shrine.y - 58f, 9f, paint)
            }
        }

        for (echo in world.currentZone.echoes) {
            val bob = sin(world.worldTime * 3.5 + echo.x).toFloat() * 6f
            val ey = echo.y - 46f + bob
            val baseCol = if (echo.collected) Color.rgb(120, 128, 152) else GameConfig.CRIMSON_BRIGHT
            paint.shader = RadialGradient(
                echo.x, ey, 56f,
                intArrayOf(Color.argb(135, Color.red(baseCol), Color.green(baseCol), Color.blue(baseCol)), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(echo.x, ey, 56f, paint)
            paint.shader = null
            paint.color = Color.WHITE
            canvas.drawCircle(echo.x, ey, 10f, paint)
        }

        val aliveBoss = world.enemies.any { it.isAlive && it.type.isBoss }
        for (portal in world.currentZone.portals) {
            val r = portal.rect
            val locked = portal.targetChapterIndex > world.currentChapterIndex && (aliveBoss || world.bossSoulDrop != null)
            paint.shader = LinearGradient(
                r.left, r.top, r.left, r.bottom,
                if (locked) Color.argb(80, 55, 48, 60) else Color.argb(165, 165, 22, 54),
                Color.argb(30, 20, 6, 16), Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(r, 26f, 26f, paint)
            paint.shader = null
            strokePaint.color = if (locked) Color.DKGRAY else GameConfig.CRIMSON_BRIGHT
            strokePaint.strokeWidth = 3f
            canvas.drawRoundRect(r, 26f, 26f, strokePaint)
        }

        world.remnant?.let { rem ->
            if (rem.chapterIndex == world.currentChapterIndex) {
                val ry = rem.y - 34f + sin(world.worldTime * 5.0).toFloat() * 6f
                paint.color = GameConfig.GOLD_PARRY
                canvas.drawCircle(rem.x, ry, 12f, paint)
            }
        }
    }

    private fun renderPackTethers(canvas: Canvas, world: GameWorld) {
        for (t in world.packCoordinator.tethers) {
            val alpha = ((t.life / 0.45f) * 190).toInt().coerceIn(0, 190)
            strokePaint.color = Color.argb(alpha, 235, 42, 72)
            strokePaint.strokeWidth = 3f
            canvas.drawLine(t.x1, t.y1, t.x2, t.y2, strokePaint)
        }
    }

    private fun renderAfterimages(canvas: Canvas, world: GameWorld) {
        for (img in world.particles.afterimages) {
            val alpha = ((img.life / img.maxLife) * 120).toInt().coerceIn(0, 120)
            paint.color = Color.argb(alpha, Color.red(img.color), Color.green(img.color), Color.blue(img.color))
            canvas.drawRoundRect(img.x, img.y, img.x + world.player.w, img.y + world.player.h, 10f, 10f, paint)
        }
    }

    /**
     * Renders Princess Seraphina using crisp hand-crafted Dark Fantasy Anime PIXEL ART
     * (long flowing white hair, torn white gothic dress, silver tiara, crimson wrist veins),
     * plus whichever of the 14 Soul Weapons (+ optional Off-Hand Shield) she shaped!
     */
    private var lastPlayer: Player? = null
    private var playerClipKey = ""
    private var playerClipStart = 0f
    private var playerLastAnimTime = -1f
    private var playerLastAttackTimer = 0f
    private var playerLastDashTimer = 0f
    private var playerLastParryTimer = 0f
    private data class EnemyClipClock(val entity: Enemy, val key: String, val start: Float)
    private val enemyClipClocks = HashMap<Int, EnemyClipClock>()

    private val clothMeshSize = 8
    private val clothMesh = FloatArray((clothMeshSize + 1) * (clothMeshSize + 1) * 2)

    // Continuous secondary motion on legacy body art. Keep collision/feet anchored.
    private fun drawSecondaryMotion(canvas: Canvas, frame: PixelSpriteAtlas.PlayerFrame,
                                    player: Player, state: String, layer: Int = 0) {
        val bmp = frame.bitmap
        val speed = (abs(player.vx) / GameConfig.MOVE_SPEED).coerceIn(0f, 1f)
        val t = player.animTime
        val still = state in setOf("idle", "weak_idle", "low_hp_idle", "cute_idle", "block", "charge")
        val breath = sin((t * if (state == "low_hp_idle") 7f else 3.3f).toDouble()).toFloat()
        val crouch = if (state == "crouch" || state == "crouch_walk") 0.15f else 0f
        val bodyHeight = 76f / frame.scale
        var i = 0
        for (row in 0..clothMeshSize) {
            val y = bmp.height * row.toFloat() / clothMeshSize
            val heightAboveFeet = ((frame.anchorY - y) / bodyHeight).coerceIn(0f, 1f)
            val pin = (heightAboveFeet * 4f).coerceIn(0f, 1f)
            for (col in 0..clothMeshSize) {
                val x = bmp.width * col.toFloat() / clothMeshSize
                val trailing = ((frame.anchorX - x - bodyHeight * 0.22f) / (bodyHeight * 0.48f)).coerceIn(0f, 1f)
                val hairBand = ((heightAboveFeet - 0.55f) * 9f).coerceIn(0f, 1f)
                val clothBand = ((0.47f - heightAboveFeet) * 10f).coerceIn(0f, 1f)
                val hairWeight = if (layer == 0 || layer == 1) trailing * hairBand * pin else 0f
                val clothWeight = if (layer == 0 || layer == 2) trailing * clothBand * pin else 0f
                val hairWave = sin((t * (5f + speed * 8f) + row * 0.6f).toDouble()).toFloat()
                val clothWave = sin((t * (3f + speed * 5f) + row * 0.85f - 0.8f).toDouble()).toFloat()
                val dx = (hairWeight * hairWave * (0.8f + speed * 2.4f) +
                    clothWeight * clothWave * (0.6f + speed * 1.9f)) / frame.scale
                val dy = (hairWeight * hairWave * 0.8f + clothWeight * clothWave * 1.2f +
                    (if (still) breath * 0.85f * heightAboveFeet else 0f)) / frame.scale +
                    (frame.anchorY - y) * crouch
                clothMesh[i++] = (x - frame.anchorX + dx) * frame.scale
                clothMesh[i++] = (y - frame.anchorY + dy) * frame.scale
            }
        }
        canvas.drawBitmapMesh(bmp, clothMeshSize, clothMeshSize, clothMesh, 0, null, 0, pixelPaint)
    }

    private fun drawPlayerFrame(canvas: Canvas, frame: PixelSpriteAtlas.PlayerFrame,
                                player: Player, filter: LightingColorFilter?, state: String) {
        val bmp = frame.bitmap
        val scale = frame.scale
        pixelPaint.colorFilter = filter
        canvas.save()
        canvas.translate(player.centerX, player.y + player.h + 2f)
        canvas.scale(if (player.facing < 0) -1f else 1f, 1f)
        spriteDst.set(-frame.anchorX * scale, -frame.anchorY * scale,
            (bmp.width - frame.anchorX) * scale, (bmp.height - frame.anchorY) * scale)
        if (frame.hairLayer != null && frame.clothLayer != null) {
            drawSecondaryMotion(canvas, frame.copy(bitmap = frame.hairLayer), player, state, 1)
            drawSecondaryMotion(canvas, frame.copy(bitmap = frame.clothLayer), player, state, 2)
            drawSecondaryMotion(canvas, frame, player, state, 3)
        } else if (frame.proceduralMotion && !frame.effectsBaked) {
            drawSecondaryMotion(canvas, frame, player, state)
        } else {
            canvas.drawBitmap(bmp, null, spriteDst, pixelPaint)
        }
        canvas.restore()
        pixelPaint.colorFilter = null
    }

    private fun renderPlayer(canvas: Canvas, world: GameWorld) {
        val p = world.player
        val limpBob = if (p.isLimping && abs(p.vx) > 15f) abs(sin(p.animTime * 8.0)).toFloat() * 4f else 0f

        val moving = abs(p.vx) > 35f
        val lowHp = p.hp < p.maxHp * 0.35f
        val loadout = when {
            p.hasRustedSword -> "rusted_sword"
            p.isUnarmed || p.equippedWeapon == null -> "unarmed"
            else -> p.equippedWeapon!!.name.lowercase(java.util.Locale.ROOT)
        }
        val damageStage = when {
            p.hp < p.maxHp * 0.25f -> 3
            p.hp < p.maxHp * 0.50f -> 2
            p.hp < p.maxHp * 0.75f -> 1
            else -> 0
        }
        val state = when {
            p.knockbackVisualTimer > 0f -> "knockback"
            p.hurtFlashTimer > 0f -> "hurt"
            p.riposteVisualTimer > 0f -> "riposte"
            p.dashTimer > 0f -> "dash"
            p.attackTimer > 0f && p.heavyAttack -> "attack_heavy"
            p.attackTimer > 0f && p.dashAttack -> "attack_dash"
            p.attackTimer > 0f -> when (p.attackDir) {
                AttackDirection.UP -> "attack_up"
                AttackDirection.DOWN_POGO -> "attack_down"
                else -> "attack_" + p.comboStep.coerceIn(1, 3)
            }
            p.parrySuccessFlash > 0f -> "parry_success"
            p.parryTimer > 0f -> "parry"
            p.guardHeld -> "block"
            p.chargingAttack && p.chargeTime >= 0.10f -> "charge"
            p.healTimer > 0f -> "heal"
            !p.onGround && p.wallJumpLockTimer > 0f -> "wall_jump"
            !p.onGround && p.onWallDir != 0 && p.vy >= 0f -> "wall"
            !p.onGround && p.vy < 0f -> p.jumpVisual
            !p.onGround -> "fall"
            p.isLimping && moving -> "limp"
            p.isLimping -> "weak_idle"
            p.crouching && moving -> "crouch_walk"
            p.crouching -> "crouch"
            p.landingVisualTimer > 0f -> "land"
            lowHp && !moving -> "low_hp_idle"
            moving && abs(p.vx) < GameConfig.MOVE_SPEED * 0.65f -> "walk"
            moving -> "run"
            p.idleVisualTime in 6f..8f -> "cute_idle"
            else -> "idle"
        }
        val key = "$loadout/$state/$damageStage"
        // Restart action-local playback on transitions and repeated activations.
        if (lastPlayer !== p || key != playerClipKey || p.animTime < playerLastAnimTime ||
            p.attackTimer > playerLastAttackTimer + 0.001f ||
            p.dashTimer > playerLastDashTimer + 0.001f ||
            p.parryTimer > playerLastParryTimer + 0.001f) {
            playerClipStart = p.animTime
            playerClipKey = key
        }
        lastPlayer = p
        playerLastAnimTime = p.animTime
        playerLastAttackTimer = p.attackTimer
        playerLastDashTimer = p.dashTimer
        playerLastParryTimer = p.parryTimer
        val elapsed = (p.animTime - playerClipStart).coerceAtLeast(0f)
        val looping = state in setOf("idle", "weak_idle", "low_hp_idle", "run", "walk", "limp", "fall", "wall", "crouch_walk", "block", "charge")
        val fps = when (state) {
            "idle", "weak_idle", "low_hp_idle", "limp" -> 24f
            "run", "walk", "fall", "wall", "jump", "crouch", "crouch_walk", "cute_idle" -> 30f
            else -> 60f
        }
        // Action progress follows existing simulation durations. No extra input lock.
        val progress = when {
            state.startsWith("attack_") -> 1f - p.attackTimer / p.attackDuration
            state == "riposte" -> 1f - p.riposteVisualTimer / 0.30f
            state == "knockback" -> 1f - p.knockbackVisualTimer / 0.32f
            state == "dash" -> 1f - p.dashTimer / GameConfig.DASH_DURATION
            state == "parry" -> 1f - p.parryTimer / GameConfig.PARRY_GUARD_WINDOW
            state == "hurt" -> 1f - p.hurtFlashTimer / 0.25f
            state == "heal" -> 1f - p.healTimer / GameConfig.HEAL_DURATION
            state == "land" -> 1f - p.landingVisualTimer / 0.18f
            state == "parry_success" -> 1f - p.parrySuccessFlash / 0.35f
            else -> null
        }
        val authoredDamage = if (damageStage > 0) sprites.playerFrame("$loadout/damage_$damageStage", state, elapsed, fps, looping, progress) else null
        val imported = authoredDamage ?: sprites.playerFrame(loadout, state, elapsed, fps, looping, progress)
            ?: when (state) {
                "cute_idle", "low_hp_idle", "weak_idle" -> sprites.playerFrame(loadout, "idle", elapsed, 24f, true)
                "walk", "crouch_walk" -> sprites.playerFrame(loadout, "run", elapsed, 30f, true)
                "wall_jump", "double_jump", "fall", "wall" -> sprites.playerFrame(loadout, "jump", elapsed, 30f, false)
                "parry_success", "block" -> sprites.playerFrame(loadout, "parry", elapsed, 60f, false, progress)
                "knockback" -> sprites.playerFrame(loadout, "hurt", elapsed, 60f, false, progress)
                "attack_2", "attack_3", "attack_heavy", "attack_dash", "riposte" -> sprites.playerFrame(loadout, "attack_1", elapsed, 60f, false, progress)
                "charge" -> sprites.playerFrame(loadout, "idle", elapsed, 24f, true)
                else -> null
            }
        val baseFrame = imported ?: run {
            // Preserve the existing artwork as a fallback without fabricating extra frames.
            val legacy = when {
                // Legacy attack/parry pictures contain a baked generic weapon/effect.
                // Use neutral body art with the real equipment overlay instead.
                state.startsWith("attack_") || state == "riposte" -> sprites.seraphinaRun[0]
                state == "parry" || state == "parry_success" || state == "block" -> sprites.seraphinaIdle[0]
                state == "dash" -> sprites.seraphinaDash
                !p.onGround -> sprites.seraphinaJump
                state == "limp" -> sprites.seraphinaLimp[(elapsed * 4f).toInt() % sprites.seraphinaLimp.size]
                state == "run" || state == "walk" || state == "crouch_walk" -> sprites.seraphinaRun[(elapsed * 10f).toInt() % sprites.seraphinaRun.size]
                else -> sprites.seraphinaIdle[(elapsed * 4f).toInt() % sprites.seraphinaIdle.size]
            }
            sprites.legacyPlayerFrame(legacy)
        }

        val frame = if (authoredDamage == null) sprites.wornFrame(baseFrame, damageStage) else baseFrame
        val filter = if (p.hurtFlashTimer > 0f) flashFilter else null
        drawPlayerFrame(canvas, frame, p, filter, state)

        // Equipped Soul-Shaped Weapon visual
        if (!frame.equipmentBaked && !p.isUnarmed && p.equippedWeapon != null) {
            renderEquippedSoulWeapon(canvas, p, p.equippedWeapon!!, limpBob, state)
        }

        // Off-hand art is rendered separately only when not baked into the body clip.
        if (!frame.shieldBaked && p.activeShieldBonus) {
            val art = sprites.equipmentArt("shield")
            if (art != null) drawEquipmentArt(canvas, art, p.centerX + p.facing * 17f,
                p.centerY + 3f + limpBob, p.facing, 0f, false)
        }

        if (p.isGuarding) {
            val parryCol = if (p.isPerfectParryActive) GameConfig.GOLD_PARRY else GameConfig.SILVER
            strokePaint.color = parryCol
            strokePaint.strokeWidth = if (p.isPerfectParryActive) 5f else 3f
            canvas.drawCircle(p.centerX + p.facing * 12f, p.centerY, if (p.activeShieldBonus) 38f else 34f, strokePaint)
        }

        if (p.healTimer > 0f) {
            strokePaint.color = GameConfig.CRIMSON_BRIGHT
            strokePaint.strokeWidth = 4f
            canvas.drawCircle(p.centerX, p.centerY, 26f + sin(world.worldTime * 24.0).toFloat() * 5f, strokePaint)
        }

        // Attack slash / fist burst
        if (!frame.effectsBaked) p.getAttackHitbox()?.let { box ->
            if (p.isUnarmed || p.equippedWeapon == SoulWeaponType.FIST_WEAPON) {
                paint.color = Color.argb(150, 255, 225, 210)
                canvas.drawCircle(box.centerX(), box.centerY(), 20f, paint)
                strokePaint.color = GameConfig.CRIMSON_BRIGHT
                strokePaint.strokeWidth = 3f
                canvas.drawCircle(box.centerX(), box.centerY(), 24f, strokePaint)
            } else {
                // Pale-violet & silver anime slash arc matching weapon animation sheets!
                val slashCol = if (p.comboStep == 3) Color.rgb(225, 165, 255) else Color.rgb(205, 185, 245)
                paint.color = Color.argb(115, Color.red(slashCol), Color.green(slashCol), Color.blue(slashCol))
                canvas.drawOval(box, paint)
                strokePaint.color = Color.WHITE
                strokePaint.strokeWidth = 4f
                canvas.drawArc(box, if (p.facing > 0) -65f else 115f, 130f, false, strokePaint)
            }
        }

        p.getArtHitbox()?.let { box ->
            val artCol = p.activeArt?.accentColor ?: GameConfig.CRIMSON_BRIGHT
            paint.color = Color.argb(95, Color.red(artCol), Color.green(artCol), Color.blue(artCol))
            canvas.drawOval(box, paint)
            strokePaint.color = artCol
            strokePaint.strokeWidth = 5f
            canvas.drawOval(box, strokePaint)
        }
    }

    private val rustedArtFilter = LightingColorFilter(Color.rgb(170, 125, 95), Color.rgb(28, 12, 5))

    private fun drawEquipmentArt(canvas: Canvas, art: PixelSpriteAtlas.EquipmentArt,
                                 x: Float, y: Float, facing: Int, rotation: Float, rusted: Boolean) {
        val scale = art.scale
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(if (facing < 0) -1f else 1f, 1f)
        canvas.rotate(rotation)
        spriteDst.set(-art.anchorX * scale, -art.anchorY * scale,
            (art.bitmap.width - art.anchorX) * scale, (art.bitmap.height - art.anchorY) * scale)
        pixelPaint.colorFilter = if (rusted) rustedArtFilter else null
        canvas.drawBitmap(art.bitmap, null, spriteDst, pixelPaint)
        pixelPaint.colorFilter = null
        canvas.restore()
    }

    private fun renderEquippedSoulWeapon(canvas: Canvas, p: Player, weapon: SoulWeaponType,
                                         limpBob: Float, state: String) {
        val key = weapon.name.lowercase(java.util.Locale.ROOT)
        val art = (if (p.hasRustedSword) sprites.equipmentArt("rusted_sword") else null)
            ?: sprites.equipmentArt(key) ?: return
        // Stylized game-only pose animation. The authored per-weapon full-body
        // clip takes precedence when available; no duplicate equipment overlays.
        val t = p.animTime
        val sway = sin((t * 7f).toDouble()).toFloat()
        val angle = when {
            state == "charge" -> -50f + sway * 3f
            state == "block" || state == "parry" || state == "parry_success" -> -70f
            state == "attack_up" -> -80f
            state == "attack_down" -> 80f
            state.startsWith("attack_") || state == "riposte" -> {
                val phase = if (p.attackTimer > 0f) (1f - p.attackTimer / p.attackDuration).coerceIn(0f, 1f)
                    else (1f - p.riposteVisualTimer / 0.30f).coerceIn(0f, 1f)
                -35f + 65f * sin((phase * Math.PI).toDouble()).toFloat()
            }
            else -> 18f + sway * (if (abs(p.vx) > 35f) 5f else 2f)
        }
        val sx = p.centerX + p.facing * 8f
        val sy = p.centerY + 4f + limpBob + sway * 0.8f
        drawEquipmentArt(canvas, art, sx, sy, p.facing, angle, p.hasRustedSword)
    }

    private fun renderSoulForgeOverlay(canvas: Canvas, world: GameWorld) {
        paint.color = Color.argb(228, 5, 3, 8)
        canvas.drawRect(0f, 0f, GameConfig.VIEW_W, GameConfig.VIEW_H, paint)

        val panel = RectF(75f, 36f, 1205f, 686f)
        paint.color = Color.rgb(16, 10, 22)
        canvas.drawRoundRect(panel, 10f, 10f, paint)
        strokePaint.color = Color.rgb(166, 152, 184)
        strokePaint.strokeWidth = 2.4f
        canvas.drawRoundRect(panel, 10f, 10f, strokePaint)
        strokePaint.color = Color.argb(120, 178, 34, 62)
        strokePaint.strokeWidth = 1.4f
        canvas.drawRoundRect(RectF(83f, 44f, 1197f, 678f), 8f, 8f, strokePaint)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textPaint.color = GameConfig.GOLD_PARRY
        textPaint.textSize = 32f
        canvas.drawText("SOUL FORGE — SHAPE YOUR BOSS SOUL WEAPON", 640f, 88f, textPaint)

        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textPaint.color = GameConfig.SILVER
        textPaint.textSize = 18f
        canvas.drawText(
            "CURRENT LOADOUT: ${world.player.weaponLabel()}   •   TAP ANY 1H WEAPON + SHIELD TO COMBINE",
            640f, 122f, textPaint
        )

        val desc = world.player.equippedWeapon?.description ?: "Select any starter weapon below to shape the dropped Boss Soul."
        textPaint.color = GameConfig.CRIMSON_BRIGHT
        textPaint.textSize = 17f
        canvas.drawText(desc, 640f, 152f, textPaint)

        val weapons = SoulWeaponType.entries
        for (i in weapons.indices) {
            val w = weapons[i]
            val rect = world.input.soulForgeWeaponRects[i]
            val selected = if (w.isShield) world.player.activeShieldBonus else (world.player.equippedWeapon == w)

            paint.color = when {
                selected -> Color.rgb(78, 18, 36)
                w.isShield && world.player.equippedWeapon?.isOneHanded == true -> Color.rgb(34, 28, 46)
                else -> Color.rgb(22, 16, 28)
            }
            canvas.drawRoundRect(rect, 10f, 10f, paint)
            strokePaint.color = if (selected) GameConfig.GOLD_PARRY else Color.rgb(85, 72, 98)
            strokePaint.strokeWidth = if (selected) 3f else 1.8f
            canvas.drawRoundRect(rect, 10f, 10f, strokePaint)

            textPaint.textAlign = Paint.Align.CENTER
            textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textPaint.color = if (selected) GameConfig.GOLD_PARRY else Color.WHITE
            textPaint.textSize = 18f
            canvas.drawText(w.shortName, rect.centerX(), rect.top + 38f, textPaint)

            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textPaint.color = Color.rgb(185, 178, 196)
            textPaint.textSize = 13f
            val sub = when {
                w.isShield -> if (world.player.activeShieldBonus) "EQUIPPED (1H)" else "OFF-HAND (1H)"
                w.isOneHanded -> "1H • +SHIELD OK"
                else -> "2H HEAVY/DUAL"
            }
            canvas.drawText(sub, rect.centerX(), rect.top + 66f, textPaint)
        }

        // Confirm button
        val canConfirm = world.player.equippedWeapon != null
        val cRect = world.input.soulForgeConfirmRect
        paint.color = if (canConfirm) Color.rgb(120, 22, 44) else Color.rgb(38, 32, 42)
        canvas.drawRoundRect(cRect, 12f, 12f, paint)
        strokePaint.color = if (canConfirm) GameConfig.GOLD_PARRY else Color.GRAY
        strokePaint.strokeWidth = 2.5f
        canvas.drawRoundRect(cRect, 12f, 12f, strokePaint)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textPaint.color = if (canConfirm) Color.WHITE else Color.GRAY
        textPaint.textSize = 22f
        canvas.drawText(
            if (canConfirm) "FORGE & WIELD ${world.player.weaponLabel()}" else "CHOOSE A WEAPON ABOVE",
            cRect.centerX(), cRect.centerY() + 8f, textPaint
        )
    }

    private fun renderEnemies(canvas: Canvas, world: GameWorld) {
        enemyClipClocks.keys.retainAll(world.enemies.map { it.id }.toSet())
        for (e in world.enemies) {
            if (!e.isAlive) continue

            if (e.type.isBoss && e.bossPhase == 2) {
                paint.shader = RadialGradient(
                    e.centerX, e.centerY, 96f,
                    intArrayOf(Color.argb(145, 210, 20, 48), Color.TRANSPARENT),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawCircle(e.centerX, e.centerY, 96f, paint)
                paint.shader = null
            }

            val animIdx = ((e.animTime * 4.5f).toInt()) % 2
            val isAtkFrame = e.state == EnemyState.ATTACK || e.state == EnemyState.WINDUP
            val bmp = when (e.type) {
                EnemyType.BOSS_JAILER -> sprites.jailerFrames[if (isAtkFrame) 1 % sprites.jailerFrames.size else 0]
                EnemyType.STALKER -> sprites.thrallFrames[if (isAtkFrame) 1 % sprites.thrallFrames.size else animIdx % sprites.thrallFrames.size]
                EnemyType.HALBERDIER -> sprites.watchmanFrames[if (isAtkFrame) 1 % sprites.watchmanFrames.size else animIdx % sprites.watchmanFrames.size]
                EnemyType.SHRIEKER -> sprites.wretchFrames[((e.animTime * 7f).toInt()) % sprites.wretchFrames.size]
                EnemyType.BRUTE -> sprites.acolyteFrames[if (isAtkFrame) 1 % sprites.acolyteFrames.size else animIdx % sprites.acolyteFrames.size]
                EnemyType.CRAWLING_HUSK -> sprites.huskFrames[animIdx % sprites.huskFrames.size]
                EnemyType.BELLBORNE_ACOLYTE -> sprites.acolyteFrames[animIdx % sprites.acolyteFrames.size]
                EnemyType.BOSS_ALDRIC -> sprites.jailerFrames[if (isAtkFrame) 1 % sprites.jailerFrames.size else 0]
            }
            val drawH = when (e.type) {
                EnemyType.BOSS_JAILER -> 132f
                EnemyType.BOSS_ALDRIC -> 124f
                EnemyType.BRUTE -> 108f
                EnemyType.HALBERDIER -> 94f
                EnemyType.SHRIEKER -> 68f
                EnemyType.STALKER -> 62f
                EnemyType.CRAWLING_HUSK -> 40f
                EnemyType.BELLBORNE_ACOLYTE -> 94f
            }
            val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
            val drawW = (drawH * aspect).coerceIn(48f, 165f)
            val eFilter = when {
                e.hurtFlash > 0f -> flashFilter
                e.state == EnemyState.STAGGERED -> staggerFilter
                else -> null
            }
            val enemyState = when {
                e.hurtFlash > 0f -> "hurt"
                e.state == EnemyState.PATROL || e.state == EnemyState.APPROACH ->
                    if (abs(e.vx) > 10f) "move" else "idle"
                else -> e.state.name.lowercase(java.util.Locale.ROOT)
            }
            val enemyKey = "${e.type.name}/$enemyState"
            val oldClock = enemyClipClocks[e.id]
            val clock = if (oldClock == null || oldClock.entity !== e || oldClock.key != enemyKey ||
                e.animTime < oldClock.start) {
                EnemyClipClock(e, enemyKey, e.animTime).also { enemyClipClocks[e.id] = it }
            } else oldClock
            val enemyLoop = enemyState in setOf("idle", "move", "dormant", "blocking")
            val importedEnemy = sprites.enemyFrame(e.type, enemyState,
                (e.animTime - clock.start).coerceAtLeast(0f), if (enemyLoop) 30f else 60f, enemyLoop, drawH)
            if (importedEnemy != null) {
                val art = importedEnemy
                pixelPaint.colorFilter = eFilter
                canvas.save()
                canvas.translate(e.centerX, e.y + e.h + 2f)
                canvas.scale(if (e.facing < 0) -1f else 1f, 1f)
                spriteDst.set(-art.anchorX * art.scale, -art.anchorY * art.scale,
                    (art.bitmap.width - art.anchorX) * art.scale, (art.bitmap.height - art.anchorY) * art.scale)
                canvas.drawBitmap(art.bitmap, null, spriteDst, pixelPaint)
                canvas.restore()
                pixelPaint.colorFilter = null
            } else {
                drawPixelSprite(canvas, bmp, e.centerX, e.y + e.h + 2f, drawW, drawH, e.facing, eFilter)
            }

            if (e.state == EnemyState.WINDUP || e.state == EnemyState.FEINT_PAUSE) {
                val glintCol = when (e.telegraph) {
                    AttackTelegraph.PARRYABLE -> GameConfig.GOLD_PARRY
                    AttackTelegraph.UNBLOCKABLE -> GameConfig.CRIMSON_BRIGHT
                    AttackTelegraph.FEINT -> GameConfig.PURPLE_FEINT
                }
                val gx = e.centerX + e.facing * 24f
                val gy = e.y + 18f
                strokePaint.color = glintCol
                strokePaint.strokeWidth = 4f
                canvas.drawLine(gx - 18f, gy, gx + 18f, gy, strokePaint)
                canvas.drawLine(gx, gy - 18f, gx, gy + 18f, strokePaint)
                canvas.drawCircle(gx, gy, 10f, strokePaint)

                if (e.currentAttackWeight == AttackWeight.EXECUTION || e.currentAttackWeight == AttackWeight.HEAVY) {
                    textPaint.textAlign = Paint.Align.CENTER
                    textPaint.color = GameConfig.CRIMSON_BRIGHT
                    textPaint.textSize = 14f
                    canvas.drawText("LETHAL!", e.centerX, e.y - 24f, textPaint)
                }
            }

            e.getAttackHitbox()?.let { box ->
                val col = if (e.telegraph == AttackTelegraph.UNBLOCKABLE) GameConfig.CRIMSON_BRIGHT else Color.rgb(255, 130, 145)
                paint.color = Color.argb(115, Color.red(col), Color.green(col), Color.blue(col))
                canvas.drawOval(box, paint)
            }

            if (e.state == EnemyState.BLOCKING) {
                strokePaint.color = GameConfig.SILVER
                strokePaint.strokeWidth = 5f
                val sx = if (e.facing > 0) e.x + e.w + 8f else e.x - 8f
                canvas.drawLine(sx, e.y + 8f, sx, e.y + e.h - 8f, strokePaint)
            }

            if (!e.type.isBoss) {
                val barW = e.w + 16f
                val bx = e.centerX - barW * 0.5f
                val by = e.y - 18f
                paint.color = Color.argb(180, 10, 8, 12)
                canvas.drawRect(bx, by, bx + barW, by + 11f, paint)
                paint.color = GameConfig.CRIMSON_BRIGHT
                canvas.drawRect(bx, by, bx + barW * (e.hp / e.maxHp).coerceIn(0f, 1f), by + 6f, paint)
                paint.color = GameConfig.GOLD_PARRY
                canvas.drawRect(bx, by + 7f, bx + barW * (e.posture / e.maxPosture).coerceIn(0f, 1f), by + 11f, paint)
            }
        }
    }

    private fun renderProjectiles(canvas: Canvas, world: GameWorld) {
        for (pr in world.projectiles) {
            paint.color = pr.color
            canvas.drawCircle(pr.x, pr.y, pr.radius, paint)
            paint.color = Color.WHITE
            canvas.drawCircle(pr.x, pr.y, pr.radius * 0.45f, paint)
        }
    }

    private fun renderParticles(canvas: Canvas, world: GameWorld) {
        for (p in world.particles.particles) {
            val alpha = ((p.life / p.maxLife) * 255).toInt().coerceIn(0, 255)
            val col = Color.argb(alpha, Color.red(p.color), Color.green(p.color), Color.blue(p.color))
            when (p.kind) {
                ParticleKind.RING -> {
                    strokePaint.color = col
                    strokePaint.strokeWidth = 4f
                    canvas.drawCircle(p.x, p.y, p.size, strokePaint)
                }
                else -> {
                    paint.color = col
                    canvas.drawCircle(p.x, p.y, p.size, paint)
                }
            }
        }

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        for (co in world.particles.callouts) {
            val alpha = ((co.life / co.maxLife) * 255).toInt().coerceIn(0, 255)
            textPaint.color = Color.argb(alpha, Color.red(co.color), Color.green(co.color), Color.blue(co.color))
            textPaint.textSize = 21f * co.scale
            canvas.drawText(co.text, co.x, co.y, textPaint)
        }
    }

    private fun renderHud(canvas: Canvas, world: GameWorld) {
        val p = world.player
        val level = (p.vitalityLevel + p.bladeLevel + p.focusLevel) - 2

        // 1. TOP-LEFT ORNATE CIRCULAR PORTRAIT (strictly using previous Seraphina reference!)
        val portCx = 58f
        val portCy = 58f
        val portR = 38f
        paint.color = Color.rgb(18, 12, 24)
        canvas.drawCircle(portCx, portCy, portR + 3f, paint)
        sprites.seraphinaPortrait?.let { port ->
            canvas.save()
            path.reset()
            path.addCircle(portCx, portCy, portR, Path.Direction.CW)
            canvas.clipPath(path)
            // Focus on upper portrait face/hair from previous reference
            bgDst.set(portCx - portR - 4f, portCy - portR - 2f, portCx + portR + 12f, portCy + portR + 48f)
            canvas.drawBitmap(port, null, bgDst, bgPaint)
            canvas.restore()
        }
        // Double silver ornate ring around portrait
        strokePaint.color = Color.rgb(198, 192, 212)
        strokePaint.strokeWidth = 3f
        canvas.drawCircle(portCx, portCy, portR, strokePaint)
        strokePaint.color = Color.rgb(92, 74, 108)
        strokePaint.strokeWidth = 1.5f
        canvas.drawCircle(portCx, portCy, portR + 4f, strokePaint)

        // Level pill ("Lv. X") directly beneath portrait
        val lvRect = RectF(26f, 88f, 90f, 110f)
        paint.color = Color.rgb(16, 11, 22)
        canvas.drawRoundRect(lvRect, 6f, 6f, paint)
        strokePaint.color = Color.rgb(168, 158, 184)
        strokePaint.strokeWidth = 1.6f
        canvas.drawRoundRect(lvRect, 6f, 6f, strokePaint)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textPaint.color = Color.WHITE
        textPaint.textSize = 13f
        canvas.drawText("Lv. $level", lvRect.centerX(), lvRect.bottom - 6f, textPaint)

        // 2. ORNATE GOTHIC BARS: HP (Crimson), ST (Emerald Green), SB (Royal Violet)
        drawGothicBar(canvas, 106f, 26f, 290f, 15f, p.hp / p.maxHp, Color.rgb(188, 26, 48), Color.rgb(240, 68, 92))
        drawGothicBar(canvas, 106f, 49f, 232f, 11f, p.stamina / p.maxStamina, Color.rgb(42, 138, 72), Color.rgb(92, 212, 122))
        drawGothicBar(canvas, 106f, 68f, 196f, 10f, p.focus / p.maxFocus, Color.rgb(112, 54, 178), Color.rgb(192, 126, 255))

        // 3. FOCUS / PARRY CHARGE DIAMONDS beneath bars (matching UI reference!)
        val charges = ((p.focus / p.maxFocus) * 3f).toInt().coerceIn(0, 3)
        for (i in 0 until 3) {
            val dx = 114f + i * 22f
            val dy = 93f
            path.reset()
            path.moveTo(dx, dy - 7f)
            path.lineTo(dx + 6f, dy)
            path.lineTo(dx, dy + 7f)
            path.lineTo(dx - 6f, dy)
            path.close()
            paint.color = if (i < charges) Color.rgb(235, 232, 248) else Color.rgb(34, 26, 42)
            canvas.drawPath(path, paint)
            strokePaint.color = Color.rgb(172, 162, 192)
            strokePaint.strokeWidth = 1.5f
            canvas.drawPath(path, strokePaint)
        }

        // Chapter & Weapon subtitle next to diamonds
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textPaint.color = Color.rgb(212, 206, 224)
        textPaint.textSize = 13f
        canvas.drawText("CH. ${world.currentZone.roman}/XXIV  •  ${p.weaponLabel()}", 180f, 98f, textPaint)

        // 4. TOP-RIGHT ECHOES COUNTER (Crimson Flame + Count) & LIVE MINI-MAP
        val mapRight = 1172f
        val mapLeft = 992f
        val mapTop = 52f
        val mapBottom = 132f

        // Crimson Flame Echo icon + counter above mini-map
        paint.color = GameConfig.CRIMSON_BRIGHT
        canvas.drawCircle(mapRight - 88f, 34f, 6f, paint)
        paint.color = GameConfig.GOLD_PARRY
        canvas.drawCircle(mapRight - 88f, 35f, 3f, paint)
        textPaint.textAlign = Paint.Align.RIGHT
        textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textPaint.color = Color.rgb(240, 236, 245)
        textPaint.textSize = 18f
        canvas.drawText("${p.echoes}", mapRight - 4f, 40f, textPaint)

        // Live Gothic Mini-Map (Castlevania / Souls explored room style!)
        renderMiniMap(canvas, world, mapLeft, mapTop, mapRight, mapBottom)

        // 5. QUICK SLOTS (Weapon + Crimson Flask + Sanguine Art) tucked cleanly at top-left below portrait
        renderQuickSlots(canvas, world)

        // Chapter 1 Objective / Interactive Tutorial Banner
        world.currentObjectiveText()?.let { obj ->
            paint.color = Color.argb(215, 22, 10, 22)
            canvas.drawRoundRect(416f, 18f, 974f, 52f, 8f, 8f, paint)
            strokePaint.color = GameConfig.GOLD_PARRY
            strokePaint.strokeWidth = 1.8f
            canvas.drawRoundRect(416f, 18f, 974f, 52f, 8f, 8f, strokePaint)
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.color = GameConfig.GOLD_PARRY
            textPaint.textSize = 14f
            canvas.drawText(obj, 695f, 40f, textPaint)
        } ?: world.adaptive.activeAdaptationSummary()?.let { summary ->
            paint.color = Color.argb(195, 36, 12, 30)
            canvas.drawRoundRect(440f, 18f, 840f, 48f, 12f, 12f, paint)
            strokePaint.color = GameConfig.PURPLE_FEINT
            strokePaint.strokeWidth = 1.8f
            canvas.drawRoundRect(440f, 18f, 840f, 48f, 12f, 12f, strokePaint)
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.color = GameConfig.PURPLE_FEINT
            textPaint.textSize = 14f
            canvas.drawText(summary, 640f, 38f, textPaint)
        }

        if (world.zoneBannerTimer > 0f) {
            val alpha = (world.zoneBannerTimer.coerceAtMost(1f) * 240).toInt()
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textPaint.color = Color.argb(alpha, 240, 232, 238)
            textPaint.textSize = 34f
            canvas.drawText(world.zoneBannerTitle, GameConfig.VIEW_W * 0.5f, 175f, textPaint)
            textPaint.textSize = 19f
            textPaint.color = Color.argb(alpha, 225, 68, 92)
            canvas.drawText(world.zoneBannerSub, GameConfig.VIEW_W * 0.5f, 205f, textPaint)
        }

        world.nearbyPrompt?.let { prompt ->
            paint.color = Color.argb(215, 14, 9, 20)
            canvas.drawRoundRect(390f, 515f, 890f, 558f, 8f, 8f, paint)
            strokePaint.color = GameConfig.GOLD_PARRY
            strokePaint.strokeWidth = 2f
            canvas.drawRoundRect(390f, 515f, 890f, 558f, 8f, 8f, strokePaint)
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.color = GameConfig.GOLD_PARRY
            textPaint.textSize = 17f
            canvas.drawText(prompt, 640f, 543f, textPaint)
        }

        val boss = world.enemies.firstOrNull { it.type.isBoss && it.isAlive && it.state != EnemyState.DORMANT }
        if (boss != null && abs(boss.centerX - p.centerX) < 1200f) {
            val bx = 340f
            val by = 82f
            val bw = 600f
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textPaint.color = GameConfig.SILVER
            textPaint.textSize = 19f
            canvas.drawText(boss.title.uppercase(), 640f, by - 8f, textPaint)

            drawGothicBar(canvas, bx, by, bw, 16f, boss.hp / boss.maxHp, Color.rgb(175, 22, 44), Color.rgb(235, 58, 82))
            drawGothicBar(canvas, bx + 55f, by + 20f, bw - 110f, 8f, boss.posture / boss.maxPosture, Color.rgb(198, 152, 46), GameConfig.GOLD_PARRY)
        }
    }

    private fun drawGothicBar(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        frac: Float,
        darkCol: Int,
        brightCol: Int
    ) {
        val f = frac.coerceIn(0f, 1f)
        // Dark interior track
        paint.color = Color.rgb(18, 13, 24)
        canvas.drawRect(x, y, x + w, y + h, paint)

        // Gradient fill
        if (f > 0.005f) {
            paint.shader = LinearGradient(x, y, x + w * f, y, darkCol, brightCol, Shader.TileMode.CLAMP)
            canvas.drawRect(x + 1.5f, y + 1.5f, x + (w - 3f) * f + 1.5f, y + h - 1.5f, paint)
            paint.shader = null
        }

        // Silver gothic border + pointed diamond endcap
        strokePaint.color = Color.rgb(176, 168, 194)
        strokePaint.strokeWidth = 1.8f
        canvas.drawRect(x, y, x + w, y + h, strokePaint)

        val cy = y + h * 0.5f
        path.reset()
        path.moveTo(x + w, y - 1f)
        path.lineTo(x + w + 8f, cy)
        path.lineTo(x + w, y + h + 1f)
        path.close()
        paint.color = Color.rgb(196, 188, 212)
        canvas.drawPath(path, paint)
    }

    private fun renderMiniMap(canvas: Canvas, world: GameWorld, left: Float, top: Float, right: Float, bottom: Float) {
        paint.color = Color.argb(195, 14, 10, 20)
        canvas.drawRect(left, top, right, bottom, paint)
        strokePaint.color = Color.rgb(148, 138, 168)
        strokePaint.strokeWidth = 2f
        canvas.drawRect(left, top, right, bottom, strokePaint)

        val zone = world.currentZone
        val mapW = right - left - 12f
        val mapH = bottom - top - 12f
        val sx = mapW / zone.width.coerceAtLeast(1f)
        val sy = mapH / zone.height.coerceAtLeast(1f)
        val ox = left + 6f
        val oy = top + 6f

        // Platforms / rooms
        paint.color = Color.rgb(92, 86, 114)
        for (plat in zone.platforms) {
            if (plat.rect.left < 0f || plat.rect.left >= zone.width) continue
            canvas.drawRect(
                ox + plat.rect.left * sx,
                oy + plat.rect.top * sy,
                ox + plat.rect.right * sx,
                oy + (plat.rect.top + 28f).coerceAtMost(plat.rect.bottom) * sy,
                paint
            )
        }

        // Shrines (amber dots)
        paint.color = GameConfig.LANTERN_GLOW
        for (shrine in zone.shrines) {
            canvas.drawCircle(ox + shrine.x * sx, oy + shrine.y * sy - 2f, 3f, paint)
        }

        // Living Boss (crimson marker)
        paint.color = GameConfig.CRIMSON_BRIGHT
        for (e in world.enemies) {
            if (e.isAlive && e.type.isBoss) {
                canvas.drawCircle(ox + e.centerX * sx, oy + e.centerY * sy, 3.8f, paint)
            }
        }

        // Seraphina live crimson pointer triangle
        val px = ox + world.player.centerX * sx
        val py = oy + world.player.centerY * sy
        path.reset()
        path.moveTo(px, py - 5f)
        path.lineTo(px + 4f, py + 4f)
        path.lineTo(px - 4f, py + 4f)
        path.close()
        paint.color = Color.rgb(255, 76, 102)
        canvas.drawPath(path, paint)
    }

    private fun renderQuickSlots(canvas: Canvas, world: GameWorld) {
        val p = world.player
        val slotY = 122f
        val slots = listOf(
            Pair(p.equippedWeapon?.shortName ?: "FISTS", if (p.activeShieldBonus) "+SHLD" else "WPN"),
            Pair("FLASK", "${(p.focus / GameConfig.HEAL_FOCUS_COST).toInt()}"),
            Pair(p.selectedArt?.shortLabel ?: "NONE", "ART")
        )
        slots.forEachIndexed { idx, (mainTxt, subTxt) ->
            val sx = 24f + idx * 62f
            val rect = RectF(sx, slotY, sx + 54f, slotY + 54f)
            paint.color = Color.argb(195, 16, 11, 22)
            canvas.drawRect(rect, paint)
            strokePaint.color = if (idx == 0) Color.rgb(198, 188, 214) else Color.rgb(122, 108, 142)
            strokePaint.strokeWidth = 1.8f
            canvas.drawRect(rect, strokePaint)

            textPaint.textAlign = Paint.Align.CENTER
            textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textPaint.color = Color.WHITE
            textPaint.textSize = 10.5f
            canvas.drawText(mainTxt.take(7), rect.centerX(), rect.centerY() + 2f, textPaint)

            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textPaint.color = if (idx == 1) GameConfig.CRIMSON_BRIGHT else GameConfig.GOLD_PARRY
            textPaint.textSize = 10f
            canvas.drawText(subTxt, rect.centerX(), rect.bottom - 6f, textPaint)
        }
    }

    private fun drawBar(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, frac: Float, color: Int, label: String) {
        paint.color = Color.rgb(26, 18, 30)
        canvas.drawRoundRect(x, y, x + w, y + h, 5f, 5f, paint)
        paint.color = color
        canvas.drawRoundRect(x, y, x + w * frac.coerceIn(0f, 1f), y + h, 5f, 5f, paint)
        if (label.isNotEmpty()) {
            textPaint.textAlign = Paint.Align.RIGHT
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textPaint.color = Color.WHITE
            textPaint.textSize = 12f
            canvas.drawText(label, x + w - 6f, y + h - 4f, textPaint)
        }
    }

    private fun renderTouchControls(canvas: Canvas, world: GameWorld) {
        for (btn in world.input.actionButtons) {
            if (btn.id == "ACT" && world.nearbyPrompt == null) continue
            if (btn.id == "CYCLE" && world.player.unlockedArts.size < 2) continue
            if (btn.id == "SKILL" && world.player.isUnarmed) continue

            val accent = when (btn.id) {
                "PARRY" -> GameConfig.GOLD_PARRY
                "SKILL" -> world.player.selectedArt?.accentColor ?: Color.GRAY
                "HEAL" -> Color.rgb(120, 245, 165)
                "ATK" -> GameConfig.CRIMSON_BRIGHT
                "ACT" -> GameConfig.GOLD_PARRY
                else -> GameConfig.SILVER
            }

            paint.color = if (btn.pressed) {
                Color.argb(145, Color.red(accent), Color.green(accent), Color.blue(accent))
            } else {
                Color.argb(85, 16, 12, 22)
            }
            canvas.drawCircle(btn.cx, btn.cy, btn.radius, paint)

            strokePaint.color = Color.argb(if (btn.pressed) 255 else 155, Color.red(accent), Color.green(accent), Color.blue(accent))
            strokePaint.strokeWidth = 3f
            canvas.drawCircle(btn.cx, btn.cy, btn.radius, strokePaint)

            textPaint.textAlign = Paint.Align.CENTER
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textPaint.color = Color.WHITE
            textPaint.textSize = if (btn.radius < 45f) 15f else 19f
            val label = when {
                btn.id == "ATK" && world.player.isUnarmed -> "FIST"
                btn.id == "SKILL" -> world.player.selectedArt?.shortLabel ?: "LOCKED"
                else -> btn.label
            }
            canvas.drawText(label, btn.cx, btn.cy + 7f, textPaint)
        }
    }

    private fun renderDialogueOverlay(canvas: Canvas, world: GameWorld) {
        val page = world.dialogueQueue.getOrNull(world.dialogueIndex) ?: return

        paint.color = Color.argb(185, 4, 2, 7)
        canvas.drawRect(0f, 0f, GameConfig.VIEW_W, GameConfig.VIEW_H, paint)

        val box = RectF(140f, 195f, 1140f, 565f)
        paint.color = Color.argb(242, 14, 9, 19)
        canvas.drawRoundRect(box, 16f, 16f, paint)
        strokePaint.color = GameConfig.CRIMSON
        strokePaint.strokeWidth = 3f
        canvas.drawRoundRect(box, 16f, 16f, strokePaint)

        textPaint.textAlign = Paint.Align.LEFT
        textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textPaint.color = GameConfig.CRIMSON_BRIGHT
        textPaint.textSize = 20f
        canvas.drawText(page.speaker, 185f, 248f, textPaint)

        textPaint.color = GameConfig.SILVER
        textPaint.textSize = 29f
        canvas.drawText(page.title, 185f, 290f, textPaint)

        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textPaint.color = Color.rgb(225, 218, 228)
        textPaint.textSize = 21f
        drawWrappedText(canvas, page.body, 185f, 340f, 910f, 31f)

        page.unlockArt?.let { art ->
            textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textPaint.color = GameConfig.GOLD_PARRY
            textPaint.textSize = 22f
            canvas.drawText("SANGUINE ART AWAKENED: ${art.displayName.uppercase()}", 185f, 498f, textPaint)
        }

        textPaint.textAlign = Paint.Align.RIGHT
        textPaint.color = GameConfig.GOLD_PARRY
        textPaint.textSize = 18f
        canvas.drawText("TAP TO CONTINUE  ▸", 1100f, 538f, textPaint)
    }

    private fun renderShrineMenu(canvas: Canvas, world: GameWorld) {
        val p = world.player
        paint.color = Color.argb(205, 5, 3, 8)
        canvas.drawRect(0f, 0f, GameConfig.VIEW_W, GameConfig.VIEW_H, paint)

        val panel = RectF(260f, 70f, 1020f, 660f)
        paint.color = Color.rgb(16, 10, 22)
        canvas.drawRoundRect(panel, 10f, 10f, paint)
        strokePaint.color = Color.rgb(166, 152, 184)
        strokePaint.strokeWidth = 2.4f
        canvas.drawRoundRect(panel, 10f, 10f, strokePaint)
        strokePaint.color = Color.argb(120, 178, 34, 62)
        strokePaint.strokeWidth = 1.4f
        canvas.drawRoundRect(RectF(268f, 78f, 1012f, 652f), 8f, 8f, strokePaint)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textPaint.color = GameConfig.LANTERN_GLOW
        textPaint.textSize = 31f
        canvas.drawText(world.activeShrine?.name?.uppercase() ?: "BLOOD-LANTERN SHRINE", 640f, 128f, textPaint)

        textPaint.color = GameConfig.GOLD_PARRY
        textPaint.textSize = 19f
        canvas.drawText("CHAPTER ${world.currentZone.roman} / XXIV   •   ECHOES: ${p.echoes}   •   ${p.weaponLabel()}", 640f, 174f, textPaint)

        val options = listOf(
            "VITALITY LV.${p.vitalityLevel} (+28 MAX HP)   —   ${p.upgradeCost(p.vitalityLevel)} ECHOES",
            "SOUL WEAPON LV.${p.bladeLevel} (+7 DMG)   —   ${p.upgradeCost(p.bladeLevel)} ECHOES",
            "BLOOD FOCUS LV.${p.focusLevel} (+STAMINA & FOCUS)   —   ${p.upgradeCost(p.focusLevel)} ECHOES",
            "OPEN SOUL FORGE — RESHAPE WEAPON (14 CLASSES + SHIELD)",
            "DEPART INTO THE NIGHT"
        )

        options.forEachIndexed { i, label ->
            val rect = world.input.shrineRects[i]
            paint.color = when (i) {
                3 -> Color.rgb(52, 22, 42)
                4 -> Color.rgb(88, 18, 34)
                else -> Color.rgb(28, 20, 38)
            }
            canvas.drawRoundRect(rect, 12f, 12f, paint)
            strokePaint.color = if (i == 3) GameConfig.GOLD_PARRY else if (i == 4) GameConfig.CRIMSON_BRIGHT else GameConfig.SILVER
            strokePaint.strokeWidth = 2f
            canvas.drawRoundRect(rect, 12f, 12f, strokePaint)

            textPaint.color = Color.WHITE
            textPaint.textSize = 19f
            canvas.drawText(label, rect.centerX(), rect.centerY() + 7f, textPaint)
        }
    }

    private fun renderVictoryScreen(canvas: Canvas) {
        paint.color = Color.argb(230, 6, 2, 10)
        canvas.drawRect(0f, 0f, GameConfig.VIEW_W, GameConfig.VIEW_H, paint)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textPaint.color = GameConfig.GOLD_PARRY
        textPaint.textSize = 52f
        canvas.drawText("CHAPTER XXIV — CORONATION OF ASHES", 640f, 225f, textPaint)

        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textPaint.color = GameConfig.SILVER
        textPaint.textSize = 24f
        drawWrappedText(
            canvas,
            "As Prince Aldric's corrupted blade shatters into crimson ash, his eyes clear one final time. \"Thank you... little sister,\" he whispers. Rain washes the blood from the Throne of Thorns. Alone beneath the dawn, Princess Seraphina lifts the broken crown of Valorspire.",
            200f, 305f, 880f, 36f, centered = true
        )

        textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textPaint.color = GameConfig.CRIMSON_BRIGHT
        textPaint.textSize = 26f
        canvas.drawText("TAP ANYWHERE TO BEGIN A NEW VIGIL", 640f, 540f, textPaint)
    }

    private fun renderCenterOverlay(canvas: Canvas, title: String, subtitle: String, color: Int) {
        paint.color = Color.argb(205, 4, 2, 7)
        canvas.drawRect(0f, 0f, GameConfig.VIEW_W, GameConfig.VIEW_H, paint)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textPaint.color = color
        textPaint.textSize = 54f
        canvas.drawText(title, 640f, 330f, textPaint)
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textPaint.color = GameConfig.SILVER
        textPaint.textSize = 22f
        canvas.drawText(subtitle, 640f, 390f, textPaint)
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        centered: Boolean = false
    ) {
        val words = text.split(" ")
        val line = StringBuilder()
        var y = startY
        for (word in words) {
            val test = if (line.isEmpty()) word else "$line $word"
            if (textPaint.measureText(test) > maxWidth) {
                canvas.drawText(line.toString(), if (centered) x + maxWidth * 0.5f else x, y, textPaint)
                line.clear()
                line.append(word)
                y += lineHeight
            } else {
                if (line.isNotEmpty()) line.append(' ')
                line.append(word)
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line.toString(), if (centered) x + maxWidth * 0.5f else x, y, textPaint)
        }
    }
}
