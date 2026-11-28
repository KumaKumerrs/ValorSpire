package com.valorspire.sanguineblight.game

import android.graphics.Color
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class ParticleKind {
    SPARK, PETAL, RING, SMOKE, RAIN
}

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    var maxLife: Float,
    var size: Float,
    var color: Int,
    var kind: ParticleKind,
    var gravity: Float = 0f
)

data class FloatingCallout(
    var x: Float,
    var y: Float,
    var vy: Float,
    var text: String,
    var color: Int,
    var life: Float,
    var maxLife: Float,
    var scale: Float = 1f
)

data class Afterimage(
    var x: Float,
    var y: Float,
    var facing: Int,
    var life: Float,
    var maxLife: Float,
    var color: Int
)

class ParticleSystem {
    val particles = ArrayList<Particle>(320)
    val callouts = ArrayList<FloatingCallout>(40)
    val afterimages = ArrayList<Afterimage>(24)

    fun clear() {
        particles.clear()
        callouts.clear()
        afterimages.clear()
    }

    fun spawnBloodBurst(x: Float, y: Float, count: Int = 14, color: Int = GameConfig.CRIMSON_BRIGHT) {
        repeat(count) {
            val ang = Random.nextFloat() * (Math.PI * 2.0).toFloat()
            val spd = 90f + Random.nextFloat() * 320f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = cos(ang) * spd,
                    vy = sin(ang) * spd - 60f,
                    life = 0.25f + Random.nextFloat() * 0.35f,
                    maxLife = 0.6f,
                    size = 3f + Random.nextFloat() * 5.5f,
                    color = color,
                    kind = ParticleKind.PETAL,
                    gravity = 680f
                )
            )
        }
    }

    fun spawnParryShockwave(x: Float, y: Float) {
        particles.add(
            Particle(
                x = x,
                y = y,
                vx = 0f,
                vy = 0f,
                life = 0.34f,
                maxLife = 0.34f,
                size = 18f,
                color = GameConfig.GOLD_PARRY,
                kind = ParticleKind.RING
            )
        )
        repeat(22) {
            val ang = Random.nextFloat() * (Math.PI * 2.0).toFloat()
            val spd = 180f + Random.nextFloat() * 440f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = cos(ang) * spd,
                    vy = sin(ang) * spd,
                    life = 0.22f + Random.nextFloat() * 0.28f,
                    maxLife = 0.5f,
                    size = 3.5f + Random.nextFloat() * 4f,
                    color = if (it % 3 == 0) Color.WHITE else GameConfig.GOLD_PARRY,
                    kind = ParticleKind.SPARK,
                    gravity = 320f
                )
            )
        }
    }

    fun spawnRing(x: Float, y: Float, color: Int, startSize: Float = 16f, duration: Float = 0.32f) {
        particles.add(
            Particle(
                x = x, y = y, vx = 0f, vy = 0f,
                life = duration, maxLife = duration,
                size = startSize, color = color, kind = ParticleKind.RING
            )
        )
    }

    fun spawnCallout(x: Float, y: Float, text: String, color: Int, scale: Float = 1f) {
        callouts.add(
            FloatingCallout(
                x = x,
                y = y,
                vy = -58f,
                text = text,
                color = color,
                life = 0.95f,
                maxLife = 0.95f,
                scale = scale
            )
        )
    }

    fun spawnAfterimage(x: Float, y: Float, facing: Int, color: Int = GameConfig.CRIMSON) {
        afterimages.add(Afterimage(x, y, facing, 0.22f, 0.22f, color))
    }

    fun update(dt: Float) {
        var i = particles.size - 1
        while (i >= 0) {
            val p = particles[i]
            p.life -= dt
            if (p.life <= 0f) {
                particles.removeAt(i)
            } else {
                p.vy += p.gravity * dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                if (p.kind == ParticleKind.RING) {
                    p.size += 360f * dt
                }
            }
            i--
        }

        var c = callouts.size - 1
        while (c >= 0) {
            val co = callouts[c]
            co.life -= dt
            if (co.life <= 0f) {
                callouts.removeAt(c)
            } else {
                co.y += co.vy * dt
                co.vy *= 0.95f
            }
            c--
        }

        var a = afterimages.size - 1
        while (a >= 0) {
            val img = afterimages[a]
            img.life -= dt
            if (img.life <= 0f) afterimages.removeAt(a)
            a--
        }
    }
}
