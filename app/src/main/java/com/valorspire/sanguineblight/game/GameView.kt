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

        while (running) {
            val nowNs = System.nanoTime()
            val frameDt = ((nowNs - lastTimeNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastTimeNs = nowNs
            accumulator += frameDt

            synchronized(lock) {
                var steps = 0
                while (accumulator >= fixedDt && steps < 4) {
                    world.update(fixedDt)
                    accumulator -= fixedDt
                    steps++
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
                    }
                } finally {
                    try {
                        holder.unlockCanvasAndPost(canvas)
                    } catch (_: Throwable) {
                    }
                }
            }

            // Nanosecond frame pacing: target 60 presented frames per second.
            // Simulation remains fixed at 60Hz, even when rendering overruns.
            val remainingNs = 16_666_667L - (System.nanoTime() - nowNs)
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
            return world.input.onKeyDown(keyCode)
        }
    }

    fun onHardwareKeyUp(keyCode: Int): Boolean {
        synchronized(lock) {
            return world.input.onKeyUp(keyCode)
        }
    }
}
