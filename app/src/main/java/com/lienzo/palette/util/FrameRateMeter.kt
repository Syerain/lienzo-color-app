package com.lienzo.palette.util

import android.view.Choreographer

/**
 * 实测帧率：用 Choreographer 统计单位时间内真正到达的 VSync 帧数。
 * 仅在界面持续重绘时（例如显示动画）读数才有意义。
 */
class FrameRateMeter {

    private var running = false
    private var frames = 0
    private var startNs = 0L
    private var callback: Choreographer.FrameCallback? = null
    private val choreographer: Choreographer by lazy { Choreographer.getInstance() }

    fun start(onSample: (Float) -> Unit) {
        if (running) return
        running = true
        frames = 0
        startNs = System.nanoTime()
        val cb = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!running) return
                frames++
                val elapsed = System.nanoTime() - startNs
                if (elapsed >= 1_000_000_000L) {
                    val fps = frames * 1e9f / elapsed
                    frames = 0
                    startNs = System.nanoTime()
                    onSample(fps)
                }
                choreographer.postFrameCallback(this)
            }
        }
        callback = cb
        choreographer.postFrameCallback(cb)
    }

    fun stop() {
        running = false
        callback?.let { runCatching { choreographer.removeFrameCallback(it) } }
        callback = null
    }
}
