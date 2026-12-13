package com.egemen.a55diagnostic

import android.view.Choreographer

class FrameMonitor : Choreographer.FrameCallback {
    @Volatile var totalFrames: Long = 0
        private set
    @Volatile var slowFrames: Long = 0
        private set
    @Volatile var worstFrameMs: Double = 0.0
        private set
    private var previousFrameNanos = 0L
    @Volatile private var running = false

    fun start() {
        if (running) return
        running = true
        previousFrameNanos = 0L
        Choreographer.getInstance().postFrameCallback(this)
    }

    fun stop() {
        running = false
        Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        if (previousFrameNanos != 0L) {
            val durationMs = (frameTimeNanos - previousFrameNanos) / 1_000_000.0
            totalFrames++
            if (durationMs > 32.0) slowFrames++
            if (durationMs > worstFrameMs) worstFrameMs = durationMs
        }
        previousFrameNanos = frameTimeNanos
        Choreographer.getInstance().postFrameCallback(this)
    }
}
