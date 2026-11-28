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
    val seraphinaDash: Bitmap = loadAsset("sprites/seraphina_dash_0.png") ?: seraphinaRun.first()
    val seraphinaJump: Bitmap = loadAsset("sprites/seraphina_jump_0.png") ?: seraphinaIdle.first()
    val seraphinaParry: Bitmap = loadAsset("sprites/seraphina_parry_0.png") ?: seraphinaIdle.first()
    val seraphinaAttack: Bitmap = loadAsset("sprites/seraphina_attack_0.png") ?: seraphinaIdle.first()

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
            loadAsset("$prefix$i.png")?.let { list.add(it) }
        }
        if (list.isEmpty()) {
            list.add(buildFallbackSprite())
        }
        return list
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
