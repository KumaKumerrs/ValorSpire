package com.valorspire.sanguineblight.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural Dark Fantasy Audio Engine:
 * 1) Continuous streaming Dark Fantasy BGM (haunting D-Phrygian gothic organ/cello drone + melancholic bell arpeggio).
 * 2) Crisp combat SFX (parry clangs, heavy steel cleaves, soul-shaping chime, posture breaks).
 */
class SoundEngine {
    private val sampleRate = 22050
    private val executor = Executors.newFixedThreadPool(3)
    @Volatile var muted = false

    @Volatile private var bgmRunning = false
    private var bgmThread: Thread? = null

    fun startBgm() {
        if (bgmRunning) return
        bgmRunning = true
        bgmThread = Thread({
            var track: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                track.play()

                // Haunting dark-fantasy D-Phrygian / D-minor lament (Hz)
                val bassNotes = doubleArrayOf(73.42, 73.42, 77.78, 65.41, 73.42, 58.27, 65.41, 55.00)
                val bellNotes = doubleArrayOf(
                    293.66, 349.23, 311.13, 293.66,
                    220.00, 233.08, 293.66, 261.63,
                    293.66, 440.00, 349.23, 311.13,
                    293.66, 220.00, 233.08, 220.00
                )

                val chunkSamples = 2048
                val buf = ShortArray(chunkSamples)
                var sampleIndex = 0L

                while (bgmRunning) {
                    if (muted) {
                        buf.fill(0)
                        track.write(buf, 0, chunkSamples)
                        Thread.sleep(60)
                        continue
                    }

                    for (i in 0 until chunkSamples) {
                        val t = sampleIndex.toDouble() / sampleRate

                        // Slow dark gothic cello/organ drone changing every 4 seconds
                        val barIdx = ((t / 4.0).toInt()) % bassNotes.size
                        val bassF = bassNotes[barIdx]
                        val drone = sin(2.0 * PI * bassF * t) * 0.45 +
                            sin(2.0 * PI * (bassF * 2.0) * t) * 0.22 +
                            sin(2.0 * PI * (bassF * 1.5) * t) * 0.14
                        val swell = 0.65 + 0.35 * sin(2.0 * PI * 0.125 * t)

                        // Melancholic distant cathedral chime/harp note every 1.25 seconds
                        val noteDur = 1.25
                        val notePos = t % noteDur
                        val noteIdx = ((t / noteDur).toInt()) % bellNotes.size
                        val bellF = bellNotes[noteIdx]
                        val bellEnv = exp(-notePos * 2.9)
                        val bell = (sin(2.0 * PI * bellF * t) + 0.35 * sin(2.0 * PI * bellF * 2.0 * t)) * bellEnv * 0.38

                        val mix = (drone * swell * 0.55 + bell) * 3400.0
                        buf[i] = mix.toInt().coerceIn(-32767, 32767).toShort()
                        sampleIndex++
                    }
                    track.write(buf, 0, chunkSamples)
                }
            } catch (_: Throwable) {
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }, "ValorspireDarkBGM").apply { start() }
    }

    fun stopBgm() {
        bgmRunning = false
        try {
            bgmThread?.join(250)
        } catch (_: InterruptedException) {
        }
        bgmThread = null
    }

    fun playSlash(pitchMul: Float = 1f) = playAsync {
        val dur = 0.11f
        val n = (sampleRate * dur).toInt()
        ShortArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 28f)
            val sweep = sin(2.0 * PI * (920.0 * pitchMul - t * 4800.0).coerceAtLeast(140.0) * t)
            val noise = (Random.nextFloat() * 2f - 1f) * 0.45f
            ((sweep * 0.55 + noise) * env * 11000).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    fun playParryClang() = playAsync {
        val dur = 0.42f
        val n = (sampleRate * dur).toInt()
        ShortArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 8.5f)
            val ring1 = sin(2.0 * PI * 1480.0 * t)
            val ring2 = sin(2.0 * PI * 2230.0 * t) * 0.65
            val ring3 = sin(2.0 * PI * 3190.0 * t) * 0.35
            val impact = if (t < 0.025f) (Random.nextFloat() * 2f - 1f) * 0.8 else 0.0
            (((ring1 + ring2 + ring3) * 0.45 + impact) * env * 18500).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    fun playPostureBreak() = playAsync {
        val dur = 0.48f
        val n = (sampleRate * dur).toInt()
        ShortArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 6.5f)
            val sub = sin(2.0 * PI * (120.0 - t * 80.0).coerceAtLeast(45.0) * t)
            val chime = sin(2.0 * PI * 660.0 * t) * exp(-t * 10f)
            ((sub * 0.75 + chime * 0.5) * env * 20000).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    fun playDash() = playAsync {
        val dur = 0.14f
        val n = (sampleRate * dur).toInt()
        ShortArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = sin(PI * (t / dur)).toFloat() * exp(-t * 6f)
            val noise = Random.nextFloat() * 2f - 1f
            val tone = sin(2.0 * PI * (440.0 + t * 1400.0) * t) * 0.25
            ((noise * 0.6 + tone) * env * 9500).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    fun playHit(heavy: Boolean = false) = playAsync {
        val dur = if (heavy) 0.22f else 0.13f
        val n = (sampleRate * dur).toInt()
        ShortArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * (if (heavy) 14f else 22f))
            val low = sin(2.0 * PI * (if (heavy) 115.0 else 185.0) * t)
            val crunch = (Random.nextFloat() * 2f - 1f) * 0.65
            ((low * 0.6 + crunch) * env * (if (heavy) 18000 else 13000)).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    fun playHeal() = playAsync {
        val dur = 0.45f
        val n = (sampleRate * dur).toInt()
        ShortArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = sin(PI * (t / dur)).toFloat()
            val c1 = sin(2.0 * PI * 293.66 * t)
            val c2 = sin(2.0 * PI * 349.23 * t) * 0.7
            val c3 = sin(2.0 * PI * 440.00 * t) * 0.5
            ((c1 + c2 + c3) * 0.35 * env * 12000).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    fun playShriek() = playAsync {
        val dur = 0.28f
        val n = (sampleRate * dur).toInt()
        ShortArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 8f)
            val freq = 760.0 + sin(2.0 * PI * 32.0 * t) * 180.0 - t * 600.0
            val s = sin(2.0 * PI * freq.coerceAtLeast(180.0) * t)
            val grit = (Random.nextFloat() * 2f - 1f) * 0.3
            ((s * 0.7 + grit) * env * 11500).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    fun playSkill() = playAsync {
        val dur = 0.32f
        val n = (sampleRate * dur).toInt()
        ShortArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 7.5f)
            val sweep = sin(2.0 * PI * (310.0 + t * 1800.0) * t)
            val sub = sin(2.0 * PI * 145.0 * t) * 0.6
            ((sweep * 0.5 + sub) * env * 14500).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun playAsync(generator: () -> ShortArray) {
        if (muted) return
        try {
            executor.execute {
                var track: AudioTrack? = null
                try {
                    val data = generator()
                    val bufBytes = data.size * 2
                    track = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(bufBytes.coerceAtLeast(2048))
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()
                    track.write(data, 0, data.size)
                    track.play()
                    Thread.sleep((data.size * 1000L / sampleRate) + 40L)
                } catch (_: Throwable) {
                } finally {
                    try {
                        track?.stop()
                        track?.release()
                    } catch (_: Throwable) {
                    }
                }
            }
        } catch (_: Throwable) {
        }
    }

    fun shutdown() {
        stopBgm()
        executor.shutdownNow()
    }
}
