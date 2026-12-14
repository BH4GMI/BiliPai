package com.android.purebilibili.feature.enhancement.gl

import com.android.purebilibili.feature.enhancement.npu.NpuEnhancementNative
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors

// 两条推理链共用串行队列，关闭旧会话后才在同一 HTP 上创建新会话。
internal val npuWorker = Executors.newSingleThreadScheduledExecutor { work -> Thread(work, "BiliPai-HTP") }

// 建图（createItm/createCunny）要 4~6 秒，必须与逐帧推理分开，否则换档期间画面会冻住。
internal val npuBuildWorker = Executors.newSingleThreadExecutor { work -> Thread(work, "BiliPai-HTP-Init") }

/** 每个播放表面独立统计已完成的 graphExecute 时间，不包含 GL 与工作队列。 */
internal class NpuInference {
    private data class Sample(val end: Long, val duration: Long)
    private val samples = ArrayDeque<Sample>()

    @Volatile private var generation = 0L

    fun reset() = synchronized(samples) {
        generation++
        samples.clear()
    }

    fun submitCunny(handle: Long): CompletableFuture<Long> {
        val token = generation
        return CompletableFuture.supplyAsync({ execute(token) { NpuEnhancementNative.inferCunny(handle) } }, npuWorker)
    }

    fun submitItm(handle: Long, force: Boolean = false): CompletableFuture<Long> {
        val token = generation
        return CompletableFuture.supplyAsync({ execute(token) { NpuEnhancementNative.inferItm(handle, force) } }, npuWorker)
    }

    // 返回值为负数表示本帧按差分结果跳过了推理，没有占用 HTP，不计入采样。
    private inline fun execute(token: Long, crossinline inferCall: () -> Long): Long {
        val micros = inferCall()
        if (micros <= 0L) return micros
        val now = System.nanoTime()
        synchronized(samples) {
            if (token != generation) return micros
            trim(now)
            samples.addLast(Sample(now, micros * 1000L))
        }
        return micros
    }

    fun percent(): Int = synchronized(samples) {
        val now = System.nanoTime()
        trim(now)
        val ns = samples.sumOf { minOf(it.duration, WINDOW_NS - (now - it.end)) }
        ((ns + 5_000_000L) / 10_000_000L).toInt().coerceIn(0, 100)
    }

    private fun trim(now: Long) {
        while (samples.isNotEmpty() && now - samples.first().end >= WINDOW_NS) samples.removeFirst()
    }

    private companion object { const val WINDOW_NS = 1_000_000_000L }
}
