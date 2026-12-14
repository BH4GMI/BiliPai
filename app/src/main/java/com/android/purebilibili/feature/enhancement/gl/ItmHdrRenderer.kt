package com.android.purebilibili.feature.enhancement.gl

import android.content.Context
import android.opengl.GLES30
import android.util.Log
import com.android.purebilibili.feature.enhancement.npu.NpuEnhancementNative
import java.util.concurrent.CompletableFuture

/**
 * 在 QNN HTP 上运行 HDRTVNet++ (Ensemble_AGCM_LE)，支持固定档位或按 NPU 负载在后台无感升降分辨率。
 */
internal class ItmHdrRenderer(
    private val context: Context,
    private val npu: NpuInference,
    private val requestRender: () -> Unit,
) {
    private data class Tier(val width: Int, val height: Int, val mode: ItmHdrResolutionMode) {
        val label: String get() = mode.label
    }

    private val available by lazy { NpuEnhancementNative.itmAvailable(context) }
    private val downsamplePool = FboManager()
    private var activeTierIndex = -1
    private var targetTierIndex = 2
    private var pendingTierIndex = -1
    private var pendingOpen: CompletableFuture<Long>? = null
    private var handle = 0L
    private var pendingInfer: CompletableFuture<Long>? = null
    private var lut3dTex = 0
    private val delta2dTextures = IntArray(2)
    private var activeDeltaIndex = 0
    private var deltaTexWidth = 0
    private var deltaTexHeight = 0
    private var hasValidOutput = false
    private var disabled = false
    private var lastScaleEvalNs = 0L
    private var highLoadStreak = 0
    private var lowLoadStreak = 0
    // 单帧推理耗时决定档位上限：一旦超预算就只能停在能跑满帧率的档位，避免升降档死循环。
    private var inferMsEma = 0f
    private var minAllowedTierIndex = 0
    private var fadeFrames = 0
    private var lastSubmitNs = 0L
    private var estimatedFps = 0f
    private var resolutionMode = ItmHdrResolutionMode.AUTO
    // 推理链上仍被引用的源帧：打包读回中 / 正在推理 / 已产出但仍在显示。
    private var pboSource: FboTarget? = null
    private var inferSource: FboTarget? = null
    private var readySource: FboTarget? = null
    private var needsTierRefresh = false
    // 微动画面（嘴部/眨眼/字幕）降频推理、静止帧跳过推理都在原生线程判定，
    // 这里只负责统计日志。
    private var skippedInferCount = 0
    var frameMotion: FrameMotion = FrameMotion.ACTIVE
        private set
    var dirtyRegion: DirtyRegion? = null
        private set
    @Volatile private var generation = 0

    val ready get() = hasValidOutput && !disabled
    val failed get() = disabled
    val lut3dTexture get() = lut3dTex
    val delta2dTexture get() = delta2dTextures[activeDeltaIndex]

    /** 这些源帧纹理不能被 FBO 复用，否则残差图会配到别的画面上。 */
    val protectedTextures: Set<Int>
        get() = buildSet {
            pboSource?.let { add(it.texture) }
            inferSource?.let { add(it.texture) }
            readySource?.let { add(it.texture) }
        }

    /** 与当前 LUT / 空间残差严格对应的源帧；HDR 显示必须用它，避免拖影。 */
    val matchedSource: FboTarget?
        get() = if (ready) readySource else null
    val activeResolutionLabel: String?
        get() = TIERS.getOrNull(activeTierIndex)?.label
    val blendAlpha: Float
        get() = if (!ready) 0f else (fadeFrames / FADE_IN_FRAMES.toFloat()).coerceIn(0f, 1f)

    fun setResolutionMode(mode: ItmHdrResolutionMode) {
        if (resolutionMode == mode) return
        resolutionMode = mode
        highLoadStreak = 0
        lowLoadStreak = 0
        minAllowedTierIndex = 0
        inferMsEma = 0f
        if (mode != ItmHdrResolutionMode.AUTO && activeTierIndex >= 0 && pendingOpen == null) {
            val fixedIdx = TIERS.indexOfFirst { it.mode == mode }
            if (fixedIdx in TIERS.indices && fixedIdx != activeTierIndex) {
                startOpenTier(fixedIdx)
            }
        }
    }

    fun update(
        source: FboTarget,
        newFrame: Boolean,
        playing: Boolean,
        sourceFps: Float,
        thermal: Boolean,
        nowNs: Long,
        glSubmitMs: Float = 0f,
    ): Boolean {
        if (disabled || !available) return false
        if (newFrame) updateEstimatedFps(nowNs)
        val effectiveFps = when {
            sourceFps > 1f -> sourceFps
            estimatedFps > 1f -> estimatedFps
            else -> 60f
        }
        val fixedIdx = if (resolutionMode == ItmHdrResolutionMode.AUTO) -1 else TIERS.indexOfFirst { it.mode == resolutionMode }
        targetTierIndex = when {
            fixedIdx in TIERS.indices -> fixedIdx
            // 上一个视频跑稳的档位已有建图缓存，直接命中可省掉启动期的逐档降级。
            lastStableTierIndex in TIERS.indices -> lastStableTierIndex
            effectiveFps <= 35f -> 0 // 1280x720
            else -> 2                // 960x544
        }
        if (activeTierIndex < 0 && pendingOpen == null) {
            startOpenTier(targetTierIndex)
        } else {
            evaluateDynamicResolution(nowNs, thermal, fixedIdx, effectiveFps, glSubmitMs)
        }

        val opening = pendingOpen
        if (opening != null && opening.isDone && pendingInfer == null) {
            try {
                val newHandle = opening.join()
                pendingOpen = null
                val oldHandle = handle
                handle = newHandle
                activeTierIndex = pendingTierIndex
                pendingTierIndex = -1
                if (fixedIdx !in TIERS.indices) lastStableTierIndex = activeTierIndex
                // 新档位的推理耗时与旧档位无关，重新采样。
                inferMsEma = 0f
                frameMotion = FrameMotion.ACTIVE
                dirtyRegion = null
                NpuEnhancementNative.prepareGl(handle)
                // 旧档位的残差图继续沿用，等新档位首帧推理完成再重建纹理，避免闪一帧空白。
                pboSource = null
                needsTierRefresh = true
                if (oldHandle != 0L) {
                    NpuEnhancementNative.releaseGl(oldHandle)
                    CompletableFuture.runAsync({ NpuEnhancementNative.close(oldHandle) }, npuWorker)
                }
            } catch (error: Throwable) {
                Log.w(TAG, "HDRTVNet++ tier switch failed", error)
                pendingOpen = null
                pendingTierIndex = -1
                if (handle == 0L) {
                    disabled = true
                    release()
                    return false
                }
            }
        }

        val currentHandle = handle
        if (currentHandle == 0L) return hasValidOutput

        val job = pendingInfer
        if (job != null && job.isDone) {
            try {
                val result = job.join()
                if (result < 0L) {
                    // 原生判定本帧无需推理（静止或微动降频）：LUT/残差图沿用上一份。
                    val (motion, region) = decodeItmInferSkip(result)
                    frameMotion = motion
                    dirtyRegion = region
                    skippedInferCount++
                    if (inferSource != null) readySource = inferSource
                } else {
                    inferMsEma = if (inferMsEma <= 0f) result / 1000f else inferMsEma * 0.85f + result / 1000f * 0.15f
                    TIERS.getOrNull(activeTierIndex)?.let(::ensureTextures)
                    val nextIndex = activeDeltaIndex xor 1
                    NpuEnhancementNative.uploadItm(currentHandle, lut3dTex, delta2dTextures[nextIndex])
                    // 写下一个缓冲，避免写入正在被上一帧采样的纹理触发管线同步停顿。
                    activeDeltaIndex = nextIndex
                    readySource = inferSource
                    hasValidOutput = true
                    needsTierRefresh = false
                    frameMotion = FrameMotion.ACTIVE
                    dirtyRegion = null
                }
                inferSource = null
                fadeFrames = if (playing) (fadeFrames + 1).coerceAtMost(FADE_IN_FRAMES) else FADE_IN_FRAMES
                pendingInfer = null
            } catch (error: Throwable) {
                Log.w(TAG, "HDRTVNet++ inference failed", error)
                disabled = true
                release()
                return false
            }
        }

        val shouldSubmit = !thermal && (newFrame || !hasValidOutput || needsTierRefresh)
        if (pendingInfer == null && shouldSubmit && activeTierIndex in TIERS.indices) {
            val tier = TIERS[activeTierIndex]
            val target = downsamplePool.obtain(tier.width, tier.height, FboPrecision.RGBA8)
            try {
                val previousPbo = pboSource
                val packResult = NpuEnhancementNative.packItm(currentHandle, source.texture, target.framebuffer)
                if (packResult != 0L) {
                    // 读回的数据属于上一次打包的源帧，残差图必须和它配对显示。
                    pboSource = source
                    // 首帧与换档后必须完整推理一次，其余帧由原生差分结果决定是否跳过。
                    inferNow(currentHandle, previousPbo, !hasValidOutput || needsTierRefresh)
                } else {
                    if (pboSource == null) pboSource = source
                    // 暂停时没有新解码帧触发重绘，这里自唤醒以完成首帧或换档后的一次刷新。
                    if (!hasValidOutput || needsTierRefresh) requestRender()
                }
            } catch (error: Throwable) {
                Log.w(TAG, "HDRTVNet++ pack failed", error)
                disabled = true
                release()
                return false
            }
        }
        return hasValidOutput
    }

    private fun inferNow(handle: Long, previousPbo: FboTarget?, force: Boolean) {
        inferSource = previousPbo
        val token = generation
        pendingInfer = npu.submitItm(handle, force).also {
            it.whenComplete { _, _ -> if (token == generation) requestRender() }
        }
    }

    fun clearFrameRefs() {
        pboSource = null
        inferSource = null
        readySource = null
        needsTierRefresh = true
        frameMotion = FrameMotion.ACTIVE
        dirtyRegion = null
    }

    fun resetTemporal() {
        fadeFrames = 0
        highLoadStreak = 0
        lowLoadStreak = 0
        lastSubmitNs = 0L
        estimatedFps = 0f
        minAllowedTierIndex = 0
        frameMotion = FrameMotion.ACTIVE
        dirtyRegion = null
        // 重新开启 HDR 时暂停状态下也要立刻产出结果，不能等下一个解码帧。
        needsTierRefresh = true
    }

    fun release(glAlive: Boolean = true) {
        generation++
        val job = pendingInfer
        pendingInfer = null
        val opening = pendingOpen
        pendingOpen = null
        val active = handle
        handle = 0L
        activeTierIndex = -1
        pendingTierIndex = -1
        hasValidOutput = false
        fadeFrames = 0
        pboSource = null
        inferSource = null
        readySource = null
        needsTierRefresh = true
        highLoadStreak = 0
        lowLoadStreak = 0
        lastSubmitNs = 0L
        estimatedFps = 0f
        minAllowedTierIndex = 0
        inferMsEma = 0f
        frameMotion = FrameMotion.ACTIVE
        dirtyRegion = null
        if (glAlive) {
            downsamplePool.release()
            if (active != 0L) NpuEnhancementNative.releaseGl(active)
            val toDelete = intArrayOf(lut3dTex, delta2dTextures[0], delta2dTextures[1])
                .filter { it != 0 }
                .toIntArray()
            if (toDelete.isNotEmpty()) GLES30.glDeleteTextures(toDelete.size, toDelete, 0)
        }
        lut3dTex = 0
        delta2dTextures[0] = 0
        delta2dTextures[1] = 0
        activeDeltaIndex = 0
        deltaTexWidth = 0
        deltaTexHeight = 0
        if (active != 0L || opening != null) {
            val waitJob = job ?: CompletableFuture.completedFuture(0L)
            waitJob.whenCompleteAsync({ _, _ ->
                if (active != 0L) NpuEnhancementNative.close(active)
                val extra = opening?.runCatching { join() }?.getOrNull() ?: 0L
                if (extra != 0L) NpuEnhancementNative.close(extra)
            }, npuWorker)
        }
    }

    private fun updateEstimatedFps(nowNs: Long) {
        val prev = lastSubmitNs
        lastSubmitNs = nowNs
        if (prev <= 0L) return
        val dtNs = nowNs - prev
        if (dtNs !in 4_000_000L..120_000_000L) return
        val inst = 1_000_000_000f / dtNs.toFloat()
        estimatedFps = if (estimatedFps <= 0f) inst else estimatedFps * 0.85f + inst * 0.15f
    }

    private fun startOpenTier(tierIndex: Int) {
        val tier = TIERS[tierIndex]
        pendingTierIndex = tierIndex
        pendingOpen = CompletableFuture.supplyAsync({
            NpuEnhancementNative.createItm(context, tier.width, tier.height)
        }, npuBuildWorker)
    }

    private fun evaluateDynamicResolution(
        nowNs: Long,
        thermal: Boolean,
        fixedIdx: Int,
        effectiveFps: Float,
        glSubmitMs: Float,
    ) {
        if (pendingOpen != null || activeTierIndex !in TIERS.indices) return
        val fixed = fixedIdx in TIERS.indices
        if (fixed && activeTierIndex != fixedIdx) startOpenTier(fixedIdx)
        // 诊断日志对固定档位同样每秒输出，否则无法判断跳过/微动是否生效。
        if (nowNs - lastScaleEvalNs < SCALE_EVAL_INTERVAL_NS) return
        lastScaleEvalNs = nowNs

        val load = npu.percent()
        // 每帧可用的时间预算：单帧推理或 GL 提交任一起过预算，实际帧率就会掉下去。
        // NPU 占用率在“因为超预算而少跑几次”时反而偏低，不能拿它判断负载。
        val budgetMs = 1000f / effectiveFps.coerceIn(24f, 120f)
        Log.d(
            TAG,
            "tier=${TIERS[activeTierIndex].label} inferMs=$inferMsEma glMs=$glSubmitMs " +
                "budgetMs=$budgetMs fps=$effectiveFps npu=$load% floor=${TIERS[minAllowedTierIndex].label}" +
                " skip=$skippedInferCount motion=$frameMotion",
        )
        skippedInferCount = 0
        if (fixed) return

        val inferKnown = inferMsEma > 0.05f
        val inferBound = inferKnown && inferMsEma > budgetMs * INFER_HIGH_BUDGET_RATIO
        val glBound = glSubmitMs > budgetMs * GL_HIGH_BUDGET_RATIO
        val inferRoom = inferKnown && inferMsEma < budgetMs * INFER_LOW_BUDGET_RATIO
        val glRoom = glSubmitMs < budgetMs * GL_LOW_BUDGET_RATIO
        if ((thermal || inferBound || glBound) && activeTierIndex < TIERS.lastIndex) {
            highLoadStreak++
            lowLoadStreak = 0
            if (highLoadStreak >= 2) {
                highLoadStreak = 0
                // 只有单纯过热造成的降档才允许之后回升；算力不够就记住这条下限。
                if (!thermal || inferBound || glBound) {
                    minAllowedTierIndex = maxOf(minAllowedTierIndex, activeTierIndex + 1)
                }
                startOpenTier(activeTierIndex + 1)
            }
        } else if (!thermal && inferRoom && glRoom && activeTierIndex > minAllowedTierIndex) {
            lowLoadStreak++
            highLoadStreak = 0
            if (lowLoadStreak >= 3) {
                lowLoadStreak = 0
                startOpenTier(activeTierIndex - 1)
            }
        } else {
            highLoadStreak = 0
            lowLoadStreak = 0
        }
    }

    private fun ensureTextures(tier: Tier) {
        if (lut3dTex == 0) {
            val ids = IntArray(1)
            GLES30.glGenTextures(1, ids, 0)
            lut3dTex = ids[0]
            GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, lut3dTex)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_WRAP_R, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexImage3D(
                GLES30.GL_TEXTURE_3D, 0, GLES30.GL_RGBA16F,
                LUT_DIM, LUT_DIM, LUT_DIM, 0,
                GLES30.GL_RGBA, GLES30.GL_HALF_FLOAT, null,
            )
        }
        if (delta2dTextures[0] == 0 || delta2dTextures[1] == 0 ||
            deltaTexWidth != tier.width || deltaTexHeight != tier.height
        ) {
            val stale = delta2dTextures.filter { it != 0 }.toIntArray()
            if (stale.isNotEmpty()) GLES30.glDeleteTextures(stale.size, stale, 0)
            for (index in 0 until 2) {
                val ids = IntArray(1)
                GLES30.glGenTextures(1, ids, 0)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ids[0])
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
                // RGBA16F：Adreno 能直接按 64-bit 像素上传，不会在 CPU 上重排 RGB。
                GLES30.glTexImage2D(
                    GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA16F,
                    tier.width, tier.height, 0,
                    GLES30.GL_RGBA, GLES30.GL_HALF_FLOAT, null,
                )
                delta2dTextures[index] = ids[0]
            }
            deltaTexWidth = tier.width
            deltaTexHeight = tier.height
            activeDeltaIndex = 0
        }
    }

    private companion object {
        const val TAG = "ItmHdr"
        const val LUT_DIM = 17
        const val FADE_IN_FRAMES = 6
        const val SCALE_EVAL_INTERVAL_NS = 1_000_000_000L
        const val INFER_HIGH_BUDGET_RATIO = 0.78f
        const val INFER_LOW_BUDGET_RATIO = 0.45f
        const val GL_HIGH_BUDGET_RATIO = 0.55f
        const val GL_LOW_BUDGET_RATIO = 0.35f
        // AUTO 模式下最近一次跑稳的档位（其建图结果已缓存），下次开播直接从这里起步。
        @Volatile
        private var lastStableTierIndex = -1
        // 微动画面下每 4 帧真正推理一次（60fps → 15fps），中间帧复用上一个 LUT/残差图。
        val TIERS = listOf(
            Tier(1280, 720, ItmHdrResolutionMode.R1280_720),
            Tier(1088, 616, ItmHdrResolutionMode.R1088_616),
            Tier(960, 544, ItmHdrResolutionMode.R960_544),
            Tier(864, 488, ItmHdrResolutionMode.R864_488),
            Tier(768, 432, ItmHdrResolutionMode.R768_432),
            Tier(640, 360, ItmHdrResolutionMode.R640_360),
            Tier(480, 272, ItmHdrResolutionMode.R480_272),
        )
    }
}
