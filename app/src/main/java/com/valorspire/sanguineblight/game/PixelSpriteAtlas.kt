package com.valorspire.sanguineblight.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color

/**
 * Loads the real sliced pixel-art character sprites, enemy sprites, gothic tileset props,
 * and dark-fantasy environment backdrops directly from app/src/main/assets/.
 */
class PixelSpriteAtlas(private val context: Context) {

    data class Placement(val anchorX: Float, val anchorY: Float)
    private val placements = java.util.IdentityHashMap<Bitmap, Placement>()

    fun playerPlacement(bitmap: Bitmap): Placement =
        placements[bitmap] ?: Placement(bitmap.width * 0.5f, bitmap.height.toFloat())

    // High-frame-count clips are discovered once and decoded on demand.
    // The 32 MiB cache prevents loading every weapon's HD sequence into RAM.
    data class PlayerFrame(
        val bitmap: Bitmap, val anchorX: Float, val anchorY: Float,
        val scale: Float, val equipmentBaked: Boolean = false,
        val shieldBaked: Boolean = false, val effectsBaked: Boolean = false,
        val proceduralMotion: Boolean = false,
        val hairLayer: Bitmap? = null, val clothLayer: Bitmap? = null
    )

    private data class Clip(
        val paths: List<String>, val fps: Float, val loop: Boolean, val holdFrames: Int,
        val anchorX: Float, val anchorY: Float, val bodyHeight: Float,
        val equipmentBaked: Boolean, val shieldBaked: Boolean, val effectsBaked: Boolean,
        val proceduralMotion: Boolean, val separateLayers: Boolean,
        val autoSeparate: Boolean
    )

    private val clips = HashMap<String, Clip?>()
    private val frameCache = object : android.util.LruCache<String, Bitmap>(32 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    private fun findClip(key: String, defaultFps: Float, loop: Boolean): Clip? {
        if (clips.containsKey(key)) return clips[key]
        val dir = "sprites/$key"
        val clip = try {
            val names = (context.assets.list(dir) ?: emptyArray<String>())
                .filter { it.matches(Regex("frame_[0-9]+[.]png")) }
                .sortedBy { it.substringAfter("frame_").substringBefore(".png").toIntOrNull() ?: Int.MAX_VALUE }
            if (names.isEmpty()) null else {
                val meta = try {
                    context.assets.open("$dir/clip.json").bufferedReader().use {
                        org.json.JSONObject(it.readText())
                    }
                } catch (_: Exception) { org.json.JSONObject() }
                Clip(names.map { "$dir/$it" },
                    meta.optDouble("fps", defaultFps.toDouble()).toFloat().coerceIn(24f, 60f),
                    meta.optBoolean("loop", loop),
                    meta.optInt("holdFrames", 1).coerceIn(1, 60),
                    meta.optDouble("anchorX", -1.0).toFloat(),
                    meta.optDouble("anchorY", -1.0).toFloat(),
                    meta.optDouble("bodyHeight", -1.0).toFloat(),
                    meta.optBoolean("equipmentBaked", false),
                    meta.optBoolean("shieldBaked", false),
                    meta.optBoolean("effectsBaked", false),
                    meta.optBoolean("proceduralMotion", false),
                    meta.optBoolean("separateLayers", false),
                    key == "player/unarmed/idle" || key == "player/unarmed/limp")
            }
        } catch (_: Exception) { null }
        clips[key] = clip
        return clip
    }

    /**
     * elapsed is state-local time. For timer-bound actions, progress is normalized
     * by the existing simulation timer so sprite counts never extend gameplay.
     */
    fun playerFrame(loadout: String, state: String, elapsed: Float, fps: Float,
                    loop: Boolean, progress: Float? = null,
                    allowShared: Boolean = true): PlayerFrame? {
        val exact = findClip("player/$loadout/$state", fps, loop)
        // A generic body clip must not carry a baked weapon or shield.
        val sharedKey = if (loadout.contains("/damage_"))
            "shared/" + loadout.substringAfter('/') else "shared"
        val shared = if (allowShared && exact == null)
            findClip("player/$sharedKey/$state", fps, loop)
                ?.takeUnless { it.equipmentBaked || it.shieldBaked } else null
        val clip = exact ?: shared
        if (clip != null) return sampleClip(clip, elapsed, progress, 76f)
        if (loadout.contains("/damage_")) return null
        // Neutral full-resolution movement may be used with a separate equipment overlay.
        val neutralState = if (state == "weak_idle" || state == "cute_idle") "idle" else state
        if (neutralState in setOf("idle", "limp", "walk", "run", "jump", "fall", "land", "dash", "wall_jump", "double_jump", "low_hp_idle", "hurt", "knockback")) {
            val neutral = findClip("player/unarmed/$neutralState", fps, loop)
            if (neutral != null && !neutral.equipmentBaked && !neutral.shieldBaked)
                sampleClip(neutral, elapsed, progress, 76f)?.let { return it }
        }
        return prologuePreviewFrame(state, elapsed)
    }

    fun enemyFrame(type: EnemyType, state: String, elapsed: Float, fps: Float,
                   loop: Boolean, height: Float): PlayerFrame? {
        val key = type.name.lowercase(java.util.Locale.ROOT)
        val exact = findClip("enemy/$key/$state", fps, loop)
        if (exact != null) return sampleClip(exact, elapsed, null, height)
        if (type == EnemyType.BOSS_JAILER) {
            jailerPreviewFrame(state, elapsed, height)?.let { return it }
        }
        if (type == EnemyType.CRAWLING_HUSK || type == EnemyType.BELLBORNE_ACOLYTE) {
            additionalEnemyFrame(type, state, elapsed, height)?.let { return it }
        }
        val idle = findClip("enemy/$key/idle", 24f, true) ?: return null
        return sampleClip(idle, elapsed, null, height)
    }

    // Twelve original poses from the Chapter I board, not replicated frames.
    // Full-resolution individual PNG clips take priority whenever installed.
    private val jailerPreviewAtlas by lazy { loadAsset("sprites/enemy/jailer_preview_atlas.png") }
    private val jailerPreviewFrames by lazy {
        val atlas = jailerPreviewAtlas
        if (atlas == null || atlas.width != 320 || atlas.height != 192) emptyList<Bitmap>()
        else List(12) { i -> Bitmap.createBitmap(atlas, i % 4 * 80, i / 4 * 64, 80, 64) }
    }

    private fun jailerPreviewFrame(state: String, elapsed: Float, height: Float): PlayerFrame? {
        if (jailerPreviewFrames.size != 12) return null
        val (start, count, looping, poseRate) = when (state) {
            "move", "approach", "patrol" -> JailerSpan(2, 2, true, 8f)
            "attack" -> JailerSpan(4, 3, false, 12f)
            "windup", "feint_pause" -> JailerSpan(7, 3, false, 8f)
            "hurt", "staggered" -> JailerSpan(10, 2, false, 10f)
            else -> JailerSpan(0, 2, true, 6f)
        }
        val step = (elapsed.coerceAtLeast(0f) * poseRate).toInt()
        val index = start + if (looping) step % count else step.coerceAtMost(count - 1)
        return PlayerFrame(jailerPreviewFrames[index], 32f, 55f, height / 32f,
            effectsBaked = state == "attack")
    }

    private data class JailerSpan(val start: Int, val count: Int, val looping: Boolean, val poseRate: Float)

    // Compact recovered poses; the full resolution imported clips override these.
    private val additionalEnemyFrames by lazy {
        val atlas = loadAsset("sprites/enemy/additional_enemy_preview.png")
        if (atlas == null || atlas.width != 240 || atlas.height != 160) emptyList<Bitmap>()
        else List(17) { i -> Bitmap.createBitmap(atlas, i % 5 * 48, i / 5 * 40, 48, 40) }
    }

    private fun additionalEnemyFrame(type: EnemyType, state: String, elapsed: Float, height: Float): PlayerFrame? {
        if (additionalEnemyFrames.size != 17) return null
        val husk = type == EnemyType.CRAWLING_HUSK
        val offset = if (husk) 0 else 8
        val idleCount = if (husk) 2 else 3
        val span = when (state) {
            "move", "approach", "patrol" -> JailerSpan(offset + idleCount, 3, true, 8f)
            "attack" -> JailerSpan(offset + idleCount + 3, 3, false, 12f)
            else -> JailerSpan(offset, idleCount, true, 8f)
        }
        val step = (elapsed.coerceAtLeast(0f) * span.poseRate).toInt()
        val index = span.start + if (span.looping) step % span.count else step.coerceAtMost(span.count - 1)
        return PlayerFrame(additionalEnemyFrames[index], 19.2f, 32.65f, height / 19f)
    }

    private fun sampleClip(clip: Clip, elapsed: Float, progress: Float?, height: Float): PlayerFrame? {
        val count = clip.paths.size
        val index = if (progress != null) {
            (progress.coerceIn(0f, 1f) * count).toInt().coerceIn(0, count - 1)
        } else {
            val frame = (elapsed.coerceAtLeast(0f) * clip.fps).toInt() / clip.holdFrames
            if (clip.loop) frame % count else frame.coerceIn(0, count - 1)
        }
        val path = clip.paths[index]
        val bmp = cachedBitmap(path) ?: return null
        val ax = if (clip.anchorX >= 0f) clip.anchorX else bmp.width * 0.5f
        val ay = if (clip.anchorY >= 0f) clip.anchorY else bmp.height * 0.875f
        val bodyHeight = if (clip.bodyHeight > 0f) clip.bodyHeight else bmp.height * 0.60f
        val frame = PlayerFrame(bmp, ax, ay, height / bodyHeight,
            clip.equipmentBaked, clip.shieldBaked, clip.effectsBaked, clip.proceduralMotion)
        if (clip.separateLayers) {
            val hair = cachedBitmap(path.replace("/frame_", "/hair_")) ?: return null
            val cloth = cachedBitmap(path.replace("/frame_", "/cloth_")) ?: return null
            if (hair.width != bmp.width || hair.height != bmp.height || cloth.width != bmp.width || cloth.height != bmp.height) return null
            return frame.copy(hairLayer = hair, clothLayer = cloth)
        }
        return if (clip.autoSeparate && !clip.equipmentBaked && !clip.effectsBaked) splitTrailingLayers(frame) else frame
    }

    private fun cachedBitmap(path: String): Bitmap? =
        frameCache.get(path) ?: loadAsset(path)?.also { frameCache.put(path, it) }

    private val prologueFrames by lazy {
        val bmp = loadAsset("sprites/player/prologue_preview.png")
        if (bmp == null || bmp.width != 288 || bmp.height != 96) emptyList<Bitmap>()
        else List(12) { i -> Bitmap.createBitmap(bmp, i % 6 * 48, i / 6 * 48, 48, 48) }
    }

    private fun prologuePreviewFrame(state: String, elapsed: Float): PlayerFrame? {
        if (prologueFrames.size != 12) return null
        val offset = when (state) {
            "idle", "weak_idle", "cute_idle", "low_hp_idle" -> 0
            "limp" -> 6
            else -> return null
        }
        val i = (elapsed.coerceAtLeast(0f) * 8f).toInt() % 6 + offset
        // Source 224px square cropped at (8,32), resized to 48px.
        val unit = 48f / 224f
        return splitTrailingLayers(PlayerFrame(prologueFrames[i], 112f * unit, 188f * unit,
            76f / (128f * unit), proceduralMotion = true))
    }

    private data class LayerKey(val bitmap: Bitmap, val x: Float, val y: Float, val scale: Float)
    private data class SplitLayers(val body: Bitmap, val hair: Bitmap, val cloth: Bitmap)
    private val splitCache = object : android.util.LruCache<LayerKey, SplitLayers>(8 * 1024 * 1024) {
        override fun sizeOf(key: LayerKey, value: SplitLayers): Int =
            value.body.allocationByteCount + value.hair.allocationByteCount + value.cloth.allocationByteCount
    }

    // Split only known neutral rear-facing fabric/hair regions. All source pixels
    // are retained exactly once; core outfit, face, hands and boots stay on body.
    private fun splitTrailingLayers(frame: PlayerFrame): PlayerFrame {
        val bmp = frame.bitmap
        val key = LayerKey(bmp, frame.anchorX, frame.anchorY, frame.scale)
        val layers = splitCache.get(key) ?: run {
            val w = bmp.width
            val h = bmp.height
            val body = IntArray(w * h)
            bmp.getPixels(body, 0, w, 0, 0, w, h)
            val hair = IntArray(w * h)
            val cloth = IntArray(w * h)
            val sourceHeight = 76f / frame.scale
            for (y in 0 until h) {
                val v = (frame.anchorY - y) / sourceHeight
                for (x in 0 until w) {
                    if (x >= frame.anchorX - sourceHeight * 0.22f) continue
                    val i = y * w + x
                    if (v in 0.58f..1.04f) {
                        hair[i] = body[i]
                        body[i] = 0
                    } else if (v in 0.12f..0.46f) {
                        cloth[i] = body[i]
                        body[i] = 0
                    }
                }
            }
            SplitLayers(Bitmap.createBitmap(body, w, h, Bitmap.Config.ARGB_8888),
                Bitmap.createBitmap(hair, w, h, Bitmap.Config.ARGB_8888),
                Bitmap.createBitmap(cloth, w, h, Bitmap.Config.ARGB_8888)).also { splitCache.put(key, it) }
        }
        return frame.copy(bitmap = layers.body, hairLayer = layers.hair, clothLayer = layers.cloth)
    }

    private data class WearKey(val bitmap: Bitmap, val stage: Int, val scale: Float)
    private val wearCache = object : android.util.LruCache<WearKey, Bitmap>(4 * 1024 * 1024) {
        override fun sizeOf(key: WearKey, value: Bitmap): Int = value.allocationByteCount
    }

    // Clothing-only degradation: small exterior frays and muted fabric tones.
    // No pixels on the body or hair layer are altered. Authored damage clips
    // take precedence over this procedural option.
    fun wornFrame(frame: PlayerFrame, stage: Int): PlayerFrame {
        val cloth = frame.clothLayer ?: return frame
        if (stage <= 0) return frame
        val tier = stage.coerceIn(1, 3)
        val key = WearKey(cloth, tier, frame.scale)
        val worn = wearCache.get(key) ?: run {
            val w = cloth.width
            val h = cloth.height
            val pixels = IntArray(w * h)
            cloth.getPixels(pixels, 0, w, 0, 0, w, h)
            val sourceHeight = 76f / frame.scale
            val maxFray = (sourceHeight * (0.018f + tier * 0.012f)).toInt().coerceAtLeast(1)
            for (y in 0 until h) {
                val v = (frame.anchorY - y) / sourceHeight
                if (v !in 0.12f..0.42f) continue
                val edge = (0 until w).firstOrNull { Color.alpha(pixels[y * w + it]) > 64 } ?: continue
                val stripe = ((v * 26f).toInt() + 2) % 5
                val fray = if (stripe < tier) maxFray else 0
                for (x in edge until w) {
                    val i = y * w + x
                    val c = pixels[i]
                    if (Color.alpha(c) == 0) continue
                    if (x < edge + fray && x < frame.anchorX - sourceHeight * 0.29f) {
                        pixels[i] = 0
                    } else {
                        val shade = 1f - tier * 0.075f
                        pixels[i] = Color.argb(Color.alpha(c), (Color.red(c) * shade).toInt(),
                            (Color.green(c) * shade).toInt(), (Color.blue(c) * shade).toInt())
                    }
                }
            }
            Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).also { wearCache.put(key, it) }
        }
        return frame.copy(clothLayer = worn)
    }

    fun legacyPlayerFrame(bitmap: Bitmap): PlayerFrame {
        val anchor = playerPlacement(bitmap)
        // All existing player crops originate from roughly the same source scale.
        // Keep the scale constant even when a pose is crouched or contains VFX.
        return PlayerFrame(bitmap, anchor.anchorX, anchor.anchorY, 76f / 70f, proceduralMotion = true)
    }

    data class EquipmentArt(val bitmap: Bitmap, val anchorX: Float, val anchorY: Float, val scale: Float)
    private val equipmentCache = HashMap<String, EquipmentArt?>()
    private val approvedArsenal by lazy { loadAsset("sprites/equipment/approved_arsenal.png") }
    private val arsenalKeys = listOf("sword", "twin_sword", "greatsword", "dagger",
        "axe", "hammer", "staff", "whip", "halberd", "lance", "mace", "shield")

    private fun arsenalArt(key: String): EquipmentArt? {
        val index = arsenalKeys.indexOf(key)
        val atlas = approvedArsenal ?: return null
        if (index < 0 || atlas.width != 160 || atlas.height != 120) return null
        val flip = android.graphics.Matrix()
        if (key == "greatsword") flip.setScale(-1f, 1f)
        val bmp = Bitmap.createBitmap(atlas, index % 4 * 40, index / 4 * 40,
            40, 40, flip, false)
        val grip = when (key) {
            "shield" -> 20f
            "sword", "twin_sword", "greatsword", "dagger" -> 11f
            "whip" -> 7f
            else -> 10f
        }
        val scale = when (key) {
            "dagger" -> 0.70f
            "sword", "twin_sword", "mace" -> 1.05f
            "greatsword", "halberd", "lance", "staff" -> 1.65f
            "hammer", "axe", "whip" -> 1.35f
            "shield" -> 1.0f
            else -> 1f
        }
        return EquipmentArt(bmp, grip, 20f, scale)
    }

    // Optional isolated equipment artwork. Never use a reference-board image as a sprite.
    fun equipmentArt(key: String): EquipmentArt? {
        if (equipmentCache.containsKey(key)) return equipmentCache[key]
        val art = loadAsset("sprites/equipment/$key.png")?.let { bmp ->
            val meta = try {
                context.assets.open("sprites/equipment/$key.json").bufferedReader().use {
                    org.json.JSONObject(it.readText())
                }
            } catch (_: Exception) { org.json.JSONObject() }
            EquipmentArt(bmp,
                meta.optDouble("anchorX", bmp.width * 0.25).toFloat().coerceIn(0f, bmp.width.toFloat()),
                meta.optDouble("anchorY", bmp.height * 0.5).toFloat().coerceIn(0f, bmp.height.toFloat()),
                meta.optDouble("scale", 1.0).toFloat().coerceIn(0.05f, 8f))
        }
        val resolved = art ?: arsenalArt(key)
        equipmentCache[key] = resolved
        return resolved
    }

    // Environment Backdrops & Character Portrait
    val titleBg: Bitmap? = loadAsset("env/title_bg.jpg")
    val ch1ReliquaryBg: Bitmap? = loadAsset("env/ch1_reliquary_bg.jpg")
    val cathedralBg: Bitmap? = loadAsset("env/cathedral_panorama_bg.jpg")
    val seraphinaPortrait: Bitmap? = loadAsset("env/seraphina_portrait.jpg")

    // Props & Tileset
    val stoneTile: Bitmap = loadAsset("sprites/tile_stone.png") ?: buildFallbackStone()
    val propShrine: Bitmap? = loadAsset("sprites/prop_shrine.png")
    val propSpikes: Bitmap? = loadAsset("sprites/prop_spikes.png")
    val propBanner: Bitmap? = loadAsset("sprites/prop_banner.png")

    // Seraphina Sliced Pixel-Art Animations
    val seraphinaIdle: List<Bitmap> = loadList("sprites/seraphina_idle_", 4)
    val seraphinaRun: List<Bitmap> = loadList("sprites/seraphina_run_", 4)
    val seraphinaLimp: List<Bitmap> = loadList("sprites/seraphina_limp_", 2)
    val seraphinaDash: Bitmap = loadSpriteAsset("sprites/seraphina_dash_0.png") ?: seraphinaRun.first()
    val seraphinaJump: Bitmap = loadSpriteAsset("sprites/seraphina_jump_0.png") ?: seraphinaIdle.first()
    val seraphinaParry: Bitmap = loadSpriteAsset("sprites/seraphina_parry_0.png") ?: seraphinaIdle.first()
    val seraphinaAttack: Bitmap = loadSpriteAsset("sprites/seraphina_attack_0.png") ?: seraphinaIdle.first()

    // Chapter I Story Boss (The Ironbound Jailer) & Enemies
    val jailerFrames: List<Bitmap> = loadList("sprites/boss_jailer_", 2)
    val thrallFrames: List<Bitmap> = loadList("sprites/enemy_thrall_", 2)
    val watchmanFrames: List<Bitmap> = loadList("sprites/enemy_watchman_", 2)
    val huskFrames: List<Bitmap> = loadList("sprites/enemy_husk_", 2)
    val acolyteFrames: List<Bitmap> = loadList("sprites/enemy_acolyte_", 2)
    val wretchFrames: List<Bitmap> = loadList("sprites/enemy_wretch_", 2)

    private fun loadAsset(path: String): Bitmap? {
        return try {
            context.assets.open(path).use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun loadList(prefix: String, count: Int): List<Bitmap> {
        val list = ArrayList<Bitmap>(count)
        for (i in 0 until count) {
            loadSpriteAsset("$prefix$i.png")?.let { list.add(it) }
        }
        if (list.isEmpty()) {
            list.add(buildFallbackSprite())
        }
        return list
    }

    // Existing PNGs were cut from illustrated reference boards, not a uniform atlas.
    // Only apply these corrections to the exact legacy dimensions. New exports
    // should use clean transparent frames and explicit anchors instead.
    private fun loadSpriteAsset(path: String): Bitmap? {
        val source = loadAsset(path) ?: return null
        val name = path.substringAfterLast('/')
        data class Crop(val w: Int, val h: Int, val l: Int, val t: Int,
                        val r: Int, val b: Int, val ax: Float = -1f, val ay: Float = -1f)
        val crop = when (name) {
            "seraphina_idle_0.png" -> Crop(97,76,0,3,97,74,60f,74f)
            "seraphina_idle_1.png" -> Crop(97,76,0,3,97,74,59f,74f)
            "seraphina_idle_2.png" -> Crop(97,76,0,3,97,74,62f,74f)
            "seraphina_idle_3.png" -> Crop(97,76,0,3,97,74,63f,74f)
            "seraphina_run_0.png" -> Crop(76,62,0,0,76,61,43f,60f)
            "seraphina_run_1.png" -> Crop(82,62,0,0,82,60,47f,59f)
            "seraphina_run_2.png" -> Crop(83,66,0,0,83,64,47f,63f)
            "seraphina_run_3.png" -> Crop(71,60,0,0,71,59,42f,58f)
            "seraphina_limp_0.png" -> Crop(82,58,0,0,82,54,41f,54f)
            "seraphina_limp_1.png" -> Crop(82,58,0,0,82,54,43f,54f)
            "seraphina_attack_0.png" -> Crop(118,83,0,0,118,81,44f,79f)
            "seraphina_dash_0.png" -> Crop(153,56,0,0,153,51,99f,48f)
            "seraphina_jump_0.png" -> Crop(60,71,0,0,60,68,32f,65f)
            "seraphina_parry_0.png" -> Crop(100,76,0,0,100,74,44f,73f)
            "boss_jailer_0.png" -> Crop(73,63,0,0,36,42)
            "boss_jailer_1.png" -> Crop(82,67,17,0,72,44)
            "enemy_watchman_1.png" -> Crop(75,52,31,6,75,44)
            "enemy_husk_0.png" -> Crop(84,41,12,0,84,33)
            "enemy_husk_1.png" -> Crop(71,35,0,0,34,27)
            "enemy_acolyte_0.png" -> Crop(63,52,6,0,55,36)
            "enemy_acolyte_1.png" -> Crop(77,52,29,0,73,40)
            "enemy_wretch_0.png" -> Crop(87,47,24,0,87,34)
            "enemy_wretch_1.png" -> Crop(82,47,30,0,67,32)
            else -> null
        }
        if (crop == null || source.width != crop.w || source.height != crop.h) return source
        val frame = Bitmap.createBitmap(source, crop.l, crop.t, crop.r - crop.l, crop.b - crop.t)
        if (crop.ax >= 0f) placements[frame] =
            Placement(crop.ax - crop.l, crop.ay - crop.t)
        return frame
    }

    private fun buildFallbackSprite(): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        return bmp
    }

    private fun buildFallbackStone(): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(22, 18, 30))
        return bmp
    }
}
