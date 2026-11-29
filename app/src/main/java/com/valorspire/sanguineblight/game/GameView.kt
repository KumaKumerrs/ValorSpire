package com.valorspire.sanguineblight.game

import android.content.Context
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView

class GameView(context: Context) : SurfaceView(context), SurfaceHolder.Callback, Runnable {
    private val world = GameWorld(context)
    private val renderer = GameRenderer(context)

    @Volatile private var running = false
    private var gameThread: Thread? = null
    private val lock = Any()
    @Volatile private var showPerformance = false
    private var lastF3Down = false

    init {
        holder.addCallback(this)
        isFocusable = true
        isFocusableInTouchMode = true
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        startLoop()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        stopLoop()
    }

    fun resumeGame() {
        if (holder.surface.isValid) {
            startLoop()
        }
        if (world.mode != GameMode.TITLE) {
            world.sound.startBgm()
        }
    }

    fun pauseGame() {
        world.sound.stopBgm()
        world.saveProgress()
        stopLoop()
    }

    private fun startLoop() {
        if (running) return
        running = true
        gameThread = Thread(this, "ValorspireLoop").apply { start() }
    }

    private fun stopLoop() {
        running = false
        try {
            gameThread?.join(500)
        } catch (_: InterruptedException) {
        }
        gameThread = null
    }

    override fun run() {
        var lastTimeNs = System.nanoTime()
        val fixedDt = 1f / 60f
        var accumulator = 0f
        var sampleStart = lastTimeNs
        var renderedFrames = 0
        var updateSteps = 0
        var longestFrameNs = 0L
        var slowFrames = 0
        var frameStats = "Measuring..."

        while (running) {
            val nowNs = System.nanoTime()
            val rawIntervalNs = (nowNs - lastTimeNs).coerceAtLeast(0L)
            val frameDt = (rawIntervalNs / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastTimeNs = nowNs
            accumulator += frameDt

            synchronized(lock) {
                var steps = 0
                while (accumulator >= fixedDt && steps < 4) {
                    world.update(fixedDt)
                    accumulator -= fixedDt
                    steps++
                    updateSteps++
                }
            }

            val canvas = try {
                holder.lockHardwareCanvas()
            } catch (_: Throwable) {
                try {
                    holder.lockCanvas()
                } catch (_: Throwable) {
                    null
                }
            }

            if (canvas != null) {
                try {
                    synchronized(lock) {
                        renderer.render(canvas, world, width, height)
                        if (showPerformance) renderer.renderPerformance(canvas, width, height, frameStats)
                    }
                } finally {
                    try {
                        holder.unlockCanvasAndPost(canvas)
                        renderedFrames++
                    } catch (_: Throwable) {
                    }
                }
            }

            // Nanosecond frame pacing: target 60 presented frames per second.
            // Simulation remains fixed at 60Hz, even when rendering overruns.
            val workNs = System.nanoTime() - nowNs
            val intervalNs = rawIntervalNs
            longestFrameNs = maxOf(longestFrameNs, intervalNs)
            if (intervalNs > 25_000_000L) slowFrames++
            val sampleNs = System.nanoTime() - sampleStart
            if (sampleNs >= 1_000_000_000L) {
                val seconds = sampleNs / 1_000_000_000.0
                val runtime = Runtime.getRuntime()
                val heapMiB = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
                frameStats = String.format(java.util.Locale.US, "FPS %.1f | SIM %.1f | max %.1f ms | slow %d | heap %d MiB",
                    renderedFrames / seconds, updateSteps / seconds, longestFrameNs / 1_000_000.0, slowFrames, heapMiB)
                android.util.Log.d("ValorSpirePerf", frameStats)
                sampleStart = System.nanoTime()
                renderedFrames = 0
                updateSteps = 0
                longestFrameNs = 0L
                slowFrames = 0
            }
            val remainingNs = 16_666_667L - workNs
            if (remainingNs > 0L) {
                try {
                    Thread.sleep(remainingNs / 1_000_000L, (remainingNs % 1_000_000L).toInt())
                } catch (_: InterruptedException) {
                }
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        synchronized(lock) {
            world.input.handleTouchEvent(event, width, height)
        }
        return true
    }

    fun onHardwareKeyDown(keyCode: Int): Boolean {
        synchronized(lock) {
            if (keyCode == android.view.KeyEvent.KEYCODE_F3) {
                if (!lastF3Down) showPerformance = !showPerformance
                lastF3Down = true
                return true
            }
            return world.input.onKeyDown(keyCode)
        }
    }

    fun onHardwareKeyUp(keyCode: Int): Boolean {
        synchronized(lock) {
            if (keyCode == android.view.KeyEvent.KEYCODE_F3) {
                lastF3Down = false
                return true
            }
            return world.input.onKeyUp(keyCode)
        }
    }
}
