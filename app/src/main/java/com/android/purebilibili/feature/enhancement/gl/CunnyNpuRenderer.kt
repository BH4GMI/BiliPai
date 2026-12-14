package com.android.purebilibili.feature.enhancement.gl

import android.content.Context
import android.util.Log
import com.android.purebilibili.feature.enhancement.npu.NpuEnhancementNative
import java.util.concurrent.CompletableFuture

/** GL 保留正在推理的原帧。推理结束后只和对应的 RGB 合成，忙时不累积解码帧。 */
internal class CunnyNpuRenderer(
    private val context: Context,
    private val npu: NpuInference,
    private val requestRender: () -> Unit,
) {
    private val available by lazy { NpuEnhancementNative.cunnyAvailable(context) }
    private val pool = FboManager()
    private var opening: CompletableFuture<Long>? = null
    private var handle = 0L
    private var pending: CompletableFuture<Long>? = null
    private var input: FboTarget? = null
    private var output: FboTarget? = null
    private var disabled = false
    @Volatile private var generation = 0
    val protectedTexture get() = input?.texture
    val awaitingFirstOutput get() = pending != null && output == null
    val completed get() = pending?.isDone == true

    fun render(source: FboTarget, submit: Boolean): FboTarget? {
        if (disabled || !available) return null
        val width = (source.width + 9) and -2
        val height = source.height + 8
        try {
            val session = opening ?: CompletableFuture.supplyAsync({
                NpuEnhancementNative.createCunny(context, width, height)
            }, npuBuildWorker).also { opening = it }
            if (!session.isDone) return null
            if (handle == 0L) {
                handle = session.join()
                NpuEnhancementNative.prepareGl(handle)
            }
            val job = pending
            if (job != null) {
                if (!job.isDone) return output
                job.join()
                val original = requireNotNull(input)
                val next = pool.obtain(original.width * 2, original.height * 2, FboPrecision.RGBA8,
                    setOfNotNull(output?.texture))
                NpuEnhancementNative.composeCunny(
                    handle, original.texture, next.framebuffer, next.width, next.height,
                )
                output = next
                input = null
                pending = null
            }
            if (submit) {
                val packed = pool.obtain(width / 2, height, FboPrecision.RGBA8)
                val current = handle
                NpuEnhancementNative.packCunny(current, source.texture, packed.framebuffer)
                input = source
                val token = generation
                pending = npu.submitCunny(current).also {
                    it.whenComplete { _, _ -> if (token == generation) requestRender() }
                }
            }
            return output
        } catch (error: RuntimeException) {
            Log.w("CunnyNpu", "HTP unavailable, continuing on GPU", error)
            release()
            disabled = true
            return null
        }
    }

    fun release(glAlive: Boolean = true) {
        if (opening == null && !disabled) return
        generation++
        if (glAlive && handle != 0L) NpuEnhancementNative.releaseGl(handle)
        if (glAlive) pool.release() else pool.abandon()
        opening?.whenCompleteAsync({ id, error ->
            if (error == null) NpuEnhancementNative.close(id)
            else Log.w("CunnyNpu", "Cannot create CuNNy graph", error)
        }, npuWorker)
        opening = null
        pending = null
        handle = 0L
        input = null
        output = null
        disabled = false
    }
}
