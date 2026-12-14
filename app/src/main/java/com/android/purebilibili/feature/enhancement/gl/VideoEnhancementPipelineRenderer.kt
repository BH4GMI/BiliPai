package com.android.purebilibili.feature.enhancement.gl

import android.content.Context
import android.opengl.EGL14
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import android.view.Surface
import com.android.purebilibili.core.ui.adaptive.DeviceThermalBudgetState
import com.android.purebilibili.core.ui.adaptive.DeviceThermalTier
import com.android.purebilibili.core.ui.performance.DEFAULT_ADPF_TARGET_FRAME_NANOS
import com.android.purebilibili.core.ui.performance.PerformanceHintSessionController
import com.android.purebilibili.core.ui.performance.currentAdpfClockNanos
import com.android.purebilibili.core.ui.performance.resolveAdaptiveGlTargetFrameDurationNanos
import com.android.purebilibili.plugin.sdk.VideoEnhancementAlgorithm
import com.android.purebilibili.plugin.sdk.VideoEnhancementConfig

internal class VideoEnhancementPipelineRenderer(
    context: Context,
    initialConfig: VideoEnhancementConfig,
    private val onFrameAvailable: () -> Unit,
    private val onInputSurfaceChanged: (Surface?) -> Unit,
    private val onFirstFrameRendered: () -> Unit,
    private val onPipelineError: (Throwable) -> Unit,
    private val onPerformance: (EnhancementPerformance) -> Unit = {},
) : GLSurfaceView.Renderer {

    private data class ProgramHandles(
        val program: Int,
        val positionAttr: Int,
        val texCoordAttr: Int,
        val texMatrixUniform: Int,
        val flipUniform: Int,
        val positionScaleUniform: Int,
        val textureUniform: Int,
        val sharpenUniform: Int,
        val hdrModeUniform: Int,
        val hdrBlendUniform: Int,
        val hdrStrengthUniform: Int,
        val localStrengthUniform: Int,
        val hdrSaturationUniform: Int,
        val highlightBoostUniform: Int,
        val lut3dUniform: Int,
        val delta2dUniform: Int,
    )

    @Volatile var hdrSurfaceActive = false
    val npu = NpuInference()
    private val cunny = CunnyNpuRenderer(context.applicationContext, npu, onFrameAvailable)
    private val itm = ItmHdrRenderer(context.applicationContext, npu, onFrameAvailable)
    private var itmConfig = ItmHdrConfig()
    private var sourceFps = 0f
    private var playbackSpeed = 1f
    private var playing = false
    private var upscaleEnabled = false
    private var itmEnabled = false
    private var lastSource: FboTarget? = null
    private val motionDetector = FrameMotionDetector()
    private var lastDisplayedSource: FboTarget? = null
    private var lastRenderedTarget: FboTarget? = null
    private var lastPerformanceUpdateNs = 0L
    private var lastPerformance = EnhancementPerformance()
    private val spatial = SpatialUpscaler(context.applicationContext)

    fun setItmHdrConfig(value: ItmHdrConfig) {
        itmConfig = value
        itm.setResolutionMode(value.resolutionMode)
    }

    fun setPlaybackEffects(
        sourceFps: Float,
        playing: Boolean,
        speed: Float,
        upscale: Boolean,
        itmHdr: Boolean = false,
    ) {
        if (!playing || (!upscale && !itmHdr)) npu.reset()
        val onlySpatialChanged = upscale != upscaleEnabled &&
            sourceFps == this.sourceFps && speed == playbackSpeed &&
            playing == this.playing && itmHdr == itmEnabled
        cunny.release()
        if (!itmHdr) itm.release() else if (itmHdr != itmEnabled) itm.resetTemporal()
        this.sourceFps = sourceFps
        this.playing = playing
        playbackSpeed = speed
        upscaleEnabled = upscale
        itmEnabled = itmHdr
        if (upscale) spatial.resetQueue() else spatial.release()
        if (!upscale || !playing) motionDetector.clearFrameRefs()
        if (!onlySpatialChanged) lastSource = null
        lastRenderedTarget = null
        lastDisplayedSource = null
    }

    private val programBinaryCache = GlProgramBinaryCache(context.applicationContext.cacheDir)
    private val performanceHintSession = PerformanceHintSessionController(context)
    private val fboManager = FboManager()
    private val textureMatrix = FloatArray(16)
    private val identityMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }

    private var externalTextureId = 0
    private var inputSurface: VideoEnhancementInputSurface? = null
    private var outputWidth = 0
    private var outputHeight = 0
    private var inputWidth = 0
    private var inputHeight = 0
    private var flipHorizontal = false
    private var flipVertical = false
    private var displayScaleMode = VideoEnhancementDisplayScaleMode.FIT
    private var config = initialConfig
    @Volatile
    private var frameAvailable = false
    private var hasLatchedFrame = false
    private var notifiedFirstFrame = false
    private var failed = false
    private var renderSampleCount = 0
    private var accumulatedRenderNs = 0L
    // 给 NPU 档位策略用的 GL 提交耗时指数平均，代表本帧的 GL 线程负担。
    private var renderTimeEmaMs = 0f
    private var explicitTargetFrameRateHz = 0f
    private var activeAdpfTargetDurationNs = DEFAULT_ADPF_TARGET_FRAME_NANOS
    private var pendingAdpfTargetDurationNs = 0L
    private var pendingAdpfTargetHits = 0
    private var lastLatchedFrameNs = 0L
    private var skipNextAdpfReport = true
    private var externalHandles: ProgramHandles? = null
    private var displayHandles: ProgramHandles? = null

    override fun onSurfaceCreated(
        unused: javax.microedition.khronos.opengles.GL10?,
        eglConfig: javax.microedition.khronos.egl.EGLConfig?
    ) {
        failed = false
        hasLatchedFrame = false
        notifiedFirstFrame = false
        resetPerformanceStats()
        // EGLSurface 的真正色彩空间由驱动决定，直接查一遍比依赖工厂回调更可靠：
        // 旧 surface 的延迟销毁会误把 hdrSurfaceActive 清掉，导致把 SDR 像素画到 BT.2020 PQ 上而发灰。
        syncSurfaceColorSpace()
        try {
            // EGL 上下文已更换，旧同步对象不可在新上下文删除。
            cunny.release(glAlive = false)
            itm.release(glAlive = false)
            spatial.release(glAlive = false)
            motionDetector.release(glAlive = false)
            releaseGlResources(releaseInput = true)
            programBinaryCache.onGlContextReady()
            skipNextAdpfReport = true
            lastLatchedFrameNs = 0L
            performanceHintSession.ensureStartedForCurrentThread(activeAdpfTargetDurationNs)
            externalHandles = createProgramHandles(
                fragmentSource = VideoEnhancementShaders.EXTERNAL_COPY,
                description = "OES 输入转换",
                textureUniformName = "uTexture",
            )
            displayHandles = createProgramHandles(
                fragmentSource = VideoEnhancementShaders.DISPLAY_COPY,
                description = "最终画面输出",
                textureUniformName = "uTexture",
            )

            ensureInputSurface()
            GLES30.glDisable(GLES30.GL_BLEND)
            GLES30.glClearColor(0f, 0f, 0f, 0f)
        } catch (error: Throwable) {
            failPipeline(error)
        }
    }

    private fun syncSurfaceColorSpace() {
        val display = EGL14.eglGetCurrentDisplay()
        val surface = EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW)
        if (display == null || surface == null || surface == EGL14.EGL_NO_SURFACE) return
        val value = IntArray(1)
        if (!EGL14.eglQuerySurface(display, surface, EGL_GL_COLORSPACE_KHR, value, 0)) return
        val hdr = value[0] == EGL_GL_COLORSPACE_BT2020_PQ_EXT
        hdrSurfaceActive = hdr
        Log.i(TAG, "EGL surface colorspace=0x${value[0].toString(16)} hdr=$hdr")
    }

    override fun onSurfaceChanged(
        unused: javax.microedition.khronos.opengles.GL10?,
        width: Int,
        height: Int
    ) {
        val safeWidth = width.coerceAtLeast(1)
        val safeHeight = height.coerceAtLeast(1)
        if (outputWidth != safeWidth || outputHeight != safeHeight) {
            outputWidth = safeWidth
            outputHeight = safeHeight
            // 仅视口改变，输入帧与最近一次输出仍可复用。
            skipNextAdpfReport = true
            resetPerformanceStats()
        }
    }

    override fun onDrawFrame(unused: javax.microedition.khronos.opengles.GL10?) {
        if (failed) return
        try {
            val frameStartedNs = System.nanoTime()
            val renderStartedNs = currentAdpfClockNanos()
            val latchedNewFrame = frameAvailable
            if (latchedNewFrame) {
                frameAvailable = false
                inputSurface?.surfaceTexture?.updateTexImage()
                inputSurface?.surfaceTexture?.getTransformMatrix(textureMatrix)
                hasLatchedFrame = true
                updateAdaptiveAdpfTarget(renderStartedNs)
            }
            if (!hasLatchedFrame || outputWidth <= 0 || outputHeight <= 0) {
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
                return
            }

            performanceHintSession.ensureStartedForCurrentThread(activeAdpfTargetDurationNs)
            drawPlaybackFrame(latchedNewFrame, frameStartedNs)
            val renderFinishedNs = currentAdpfClockNanos()
            val renderElapsedNs = (renderFinishedNs - renderStartedNs).coerceAtLeast(0L)
            if (skipNextAdpfReport) {
                // 跳过首帧与 FBO 重建首帧，避免一次性显存分配毛刺误触发 PowerHAL 长时间拉频。
                skipNextAdpfReport = false
            } else {
                performanceHintSession.reportWorkDuration(
                    actualDurationNanos = renderElapsedNs,
                    nowNanos = renderFinishedNs,
                )
            }
            observeRenderTime(renderElapsedNs)
            if (!notifiedFirstFrame) {
                notifiedFirstFrame = true
                Log.i(
                    TAG,
                    "GL first frame algo=${config.algorithm} " +
                        "${inputWidth}x${inputHeight} -> ${outputWidth}x${outputHeight}",
                )
                onFirstFrameRendered()
            }
        } catch (error: Throwable) {
            failPipeline(error)
        }
    }

    fun setConfig(value: VideoEnhancementConfig) {
        if (config.algorithm == value.algorithm) return
        cunny.release()
        npu.reset()
        config = value
        lastRenderedTarget = null
        spatial.release()
        resetPerformanceStats()
    }

    fun setInputSize(width: Int, height: Int) {
        val safeWidth = width.coerceAtLeast(0)
        val safeHeight = height.coerceAtLeast(0)
        if (inputWidth != safeWidth || inputHeight != safeHeight) {
            inputWidth = safeWidth
            inputHeight = safeHeight
            invalidateFboTargets()
            resetPerformanceStats()
        }
        inputSurface?.setDefaultBufferSize(inputWidth, inputHeight)
    }

    fun setFlip(horizontal: Boolean, vertical: Boolean) {
        if (flipHorizontal == horizontal && flipVertical == vertical) return
        cunny.release()
        itm.clearFrameRefs()
        motionDetector.clearFrameRefs()
        flipHorizontal = horizontal
        flipVertical = vertical
        spatial.resetQueue()
        lastSource = null
        lastRenderedTarget = null
        lastDisplayedSource = null
    }

    fun setDisplayScaleMode(scaleMode: VideoEnhancementDisplayScaleMode) {
        displayScaleMode = scaleMode
    }

    fun setTargetFrameRateHz(frameRateHz: Float) {
        explicitTargetFrameRateHz = if (frameRateHz.isFinite() && frameRateHz > 1f) frameRateHz else 0f
        if (explicitTargetFrameRateHz > 1f) {
            activeAdpfTargetDurationNs = resolveAdaptiveGlTargetFrameDurationNanos(
                observedFrameIntervalNanos = 0L,
                explicitFrameRateHz = explicitTargetFrameRateHz,
            )
            pendingAdpfTargetDurationNs = 0L
            pendingAdpfTargetHits = 0
        }
    }

    /** 宿主 GLSurfaceView 进入 onPause 时主动释放输入 Surface 并关闭 ADPF 会话，防止后台驻留。 */
    fun onHostPaused() {
        performanceHintSession.close()
        lastLatchedFrameNs = 0L
        skipNextAdpfReport = true
        releaseInputSurface()
    }

    fun ensureInputSurface() {
        if (inputSurface != null || failed) return
        externalTextureId = IntArray(1).also { GLES30.glGenTextures(1, it, 0) }[0]
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, externalTextureId)
        GLES30.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES30.GL_TEXTURE_MIN_FILTER,
            GLES30.GL_LINEAR
        )
        GLES30.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES30.GL_TEXTURE_MAG_FILTER,
            GLES30.GL_LINEAR
        )
        GLES30.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES30.GL_TEXTURE_WRAP_S,
            GLES30.GL_CLAMP_TO_EDGE
        )
        GLES30.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES30.GL_TEXTURE_WRAP_T,
            GLES30.GL_CLAMP_TO_EDGE
        )
        inputSurface = VideoEnhancementInputSurface(externalTextureId) {
            frameAvailable = true
            onFrameAvailable()
        }.also { it.setDefaultBufferSize(inputWidth, inputHeight) }
        onInputSurfaceChanged(inputSurface?.surface)
    }

    fun releaseInputSurface() {
        npu.reset()
        cunny.release()
        itm.release()
        motionDetector.release()
        lastSource = null
        lastRenderedTarget = null
        lastDisplayedSource = null
        spatial.resetQueue()
        lastPerformance = EnhancementPerformance()
        onPerformance(lastPerformance)
        inputSurface?.let {
            onInputSurfaceChanged(null)
            it.release()
        }
        inputSurface = null
        if (externalTextureId != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(externalTextureId), 0)
            externalTextureId = 0
        }
        hasLatchedFrame = false
        frameAvailable = false
    }

    fun release() {
        releaseGlResources(releaseInput = true)
    }

    /** GL 线程退出并销毁 EGL 后调用；此时只释放独立的原生输入资源，不再调用 GLES。 */
    fun releaseInputAfterThreadExit() {
        npu.reset()
        cunny.release(glAlive = false)
        itm.release(glAlive = false)
        spatial.release(glAlive = false)
        motionDetector.release(glAlive = false)
        performanceHintSession.close()
        val detachedInput = inputSurface
        inputSurface = null
        externalTextureId = 0
        hasLatchedFrame = false
        frameAvailable = false
        if (detachedInput != null) {
            onInputSurfaceChanged(null)
            detachedInput.release()
        }
    }

    private fun updateAdaptiveAdpfTarget(frameStartNs: Long) {
        if (explicitTargetFrameRateHz > 1f) return
        val prevNs = lastLatchedFrameNs
        lastLatchedFrameNs = frameStartNs
        if (prevNs <= 0L) return
        val intervalNs = frameStartNs - prevNs
        val candidate = resolveAdaptiveGlTargetFrameDurationNanos(intervalNs)
        if (candidate == activeAdpfTargetDurationNs) {
            pendingAdpfTargetDurationNs = 0L
            pendingAdpfTargetHits = 0
            return
        }
        if (candidate == pendingAdpfTargetDurationNs) {
            pendingAdpfTargetHits += 1
            if (pendingAdpfTargetHits >= 2) {
                activeAdpfTargetDurationNs = candidate
                pendingAdpfTargetDurationNs = 0L
                pendingAdpfTargetHits = 0
            }
        } else {
            pendingAdpfTargetDurationNs = candidate
            pendingAdpfTargetHits = 1
        }
    }

    private fun drawPlaybackFrame(newFrame: Boolean, startedNs: Long) {
        val thermal = DeviceThermalBudgetState.tier != DeviceThermalTier.NORMAL
        performanceHintSession.setPreferPowerEfficiency(thermal)
        val sourceWidth = inputWidth.takeIf { it > 0 } ?: outputWidth
        val sourceHeight = inputHeight.takeIf { it > 0 } ?: outputHeight
        val existingTarget = lastRenderedTarget
        val source = lastSource?.takeUnless { newFrame }
            ?: fboManager.obtain(sourceWidth, sourceHeight, FboPrecision.RGBA8, protectedSourceTextures())
                .also(::drawExternal)
        lastSource = source
        val itmActive = itmEnabled && hdrSurfaceActive
        val itmStatus = when {
            !itmEnabled -> ItmHdrStatus.OFF
            !hdrSurfaceActive -> ItmHdrStatus.ERROR
            else -> {
                val ready = itm.update(
                    source = source,
                    newFrame = newFrame,
                    playing = playing,
                    sourceFps = sourceFps,
                    thermal = thermal,
                    nowNs = startedNs,
                    glSubmitMs = renderTimeEmaMs,
                )
                when {
                    itm.failed -> ItmHdrStatus.ERROR
                    thermal -> ItmHdrStatus.THERMAL
                    ready -> ItmHdrStatus.ACTIVE
                    else -> ItmHdrStatus.WAITING
                }
            }
        }
        val hdrMode = when {
            !hdrSurfaceActive -> 0
            itmActive && itm.ready -> 2
            else -> 1
        }
        // 空间残差图只对产出它的那一帧有效：显示必须回到同源帧，否则运动画面会拖影。
        // 运动信号只走一条路径，避免 HDR 与纯超分的脏区串用。
        val frameMotion: FrameMotion
        val dirtyRegion: DirtyRegion?
        val displaySource: FboTarget
        if (itmActive) {
            displaySource = itm.matchedSource ?: source
            frameMotion = itm.frameMotion
            dirtyRegion = itm.dirtyRegion
            motionDetector.clearFrameRefs()
        } else if (upscaleEnabled && playing && !thermal) {
            displaySource = motionDetector.update(source, newFrame)
            frameMotion = motionDetector.frameMotion
            dirtyRegion = motionDetector.dirtyRegion
        } else {
            displaySource = source
            frameMotion = FrameMotion.ACTIVE
            dirtyRegion = null
            motionDetector.clearFrameRefs()
        }
        // 没有新帧（暂停、参数预览）时整条链都不跑，直接重画上一帧，拖滑杆可实时预览。
        if (!newFrame && existingTarget != null && !thermal && !cunny.completed &&
            displaySource === lastDisplayedSource
        ) {
            drawDisplay(existingTarget, lastPerformance.spatial, hdrMode = hdrMode)
            publishPerformance(
                lastPerformance.copy(
                    itmHdr = itmStatus,
                    itmResolution = itm.activeResolutionLabel,
                ),
                startedNs,
            )
            return
        }
        // 静止画面且开了超分：内容与上一帧一致，复用已有超分结果，不再重算。
        // 没开超分时必须走下面的直通路径，否则新帧永远画不上屏。
        if (newFrame && frameMotion == FrameMotion.STILL && upscaleEnabled &&
            existingTarget != null && !thermal && !cunny.completed
        ) {
            lastDisplayedSource = displaySource
            drawDisplay(existingTarget, lastPerformance.spatial, hdrMode = hdrMode)
            publishPerformance(
                lastPerformance.copy(
                    itmHdr = itmStatus,
                    itmResolution = itm.activeResolutionLabel,
                ),
                startedNs,
            )
            return
        }
        var spatialStatus = when {
            !upscaleEnabled || !config.algorithm.isSpatial -> SpatialStatus.OFF
            thermal -> SpatialStatus.THERMAL
            playbackSpeed > 1f -> SpatialStatus.FAST
            !shouldRunSpatial(displaySource.width, displaySource.height) -> SpatialStatus.DETAIL
            config.algorithm == VideoEnhancementAlgorithm.CUNNY_2X8 -> SpatialStatus.CUNNY
            else -> SpatialStatus.RAVU
        }
        // 基帧没换时（HDR 尚未产出下一帧）不必重复提交空间超分。
        val sourceChanged = displaySource !== lastDisplayedSource
        lastDisplayedSource = displaySource
        val keepFirstFrame = cunny.awaitingFirstOutput
        val enhanced = if (spatialStatus == SpatialStatus.CUNNY && playing &&
            displaySource.width > 0 && displaySource.height > 0
        ) {
            cunny.render(displaySource, newFrame && sourceChanged)
        } else {
            cunny.release()
            null
        }
        val rendered = if (enhanced != null) {
            if (lastPerformance.spatial != SpatialStatus.CUNNY_NPU) spatial.release()
            spatialStatus = SpatialStatus.CUNNY_NPU
            enhanced
        } else if (keepFirstFrame && cunny.awaitingFirstOutput) {
            // 首次推理未完成前保留同一帧的 GPU 结果，避免稍后显示较早的 NPU 帧。
            lastRenderedTarget
        } else if (spatialStatus == SpatialStatus.CUNNY || spatialStatus == SpatialStatus.RAVU) {
            val region = if (frameMotion == FrameMotion.MICRO) dirtyRegion else null
            spatial.render(displaySource, outputWidth, outputHeight, config.algorithm, region)
        } else {
            spatial.resetQueue()
            displaySource
        }
        // 队列满时沿用同模型的最近一次输出。切换模型、跳转和旁路都会清空队列。
        val output = rendered ?: requireNotNull(lastRenderedTarget)
        drawDisplay(output, spatialStatus, hdrMode = hdrMode)
        lastRenderedTarget = output
        publishPerformance(
            EnhancementPerformance(
                spatial = spatialStatus,
                itmHdr = itmStatus,
                itmResolution = itm.activeResolutionLabel,
            ),
            startedNs,
        )
    }

    private fun publishPerformance(performance: EnhancementPerformance, startedNs: Long) {
        if (performance != lastPerformance || startedNs - lastPerformanceUpdateNs >= 1_000_000_000L) {
            if (performance.spatial != lastPerformance.spatial || performance.itmHdr != lastPerformance.itmHdr) {
                Log.i(TAG, "enhancement spatial=${performance.spatial} itmHdr=${performance.itmHdr}")
            }
            if (performance != lastPerformance) onPerformance(performance)
            lastPerformance = performance
            lastPerformanceUpdateNs = startedNs
        }
    }

    private val VideoEnhancementAlgorithm.isSpatial: Boolean
        get() = this == VideoEnhancementAlgorithm.CUNNY_2X8 || this == VideoEnhancementAlgorithm.RAVU_ZOOM_R2

    /** HDR 推理链占用的源帧纹理必须避开 FBO 复用，否则残差图会配错画面。 */
    private fun protectedSourceTextures(): Set<Int> = buildSet {
        cunny.protectedTexture?.let(::add)
        if (itmEnabled) addAll(itm.protectedTextures) else addAll(motionDetector.protectedTextures)
    }

    private fun drawExternal(target: FboTarget) {
        val handles = requireNotNull(externalHandles) { "OES 输入转换尚未初始化" }
        bindTarget(target)
        GLES30.glUseProgram(handles.program)
        bindTexture(
            uniformLocation = handles.textureUniform,
            target = GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            texture = externalTextureId,
            unit = 0,
        )
        setVertexUniforms(handles, textureMatrix, flipHorizontal, flipVertical)
        QuadRenderUtils.draw(handles.positionAttr, handles.texCoordAttr)
    }

    private fun drawDisplay(target: FboTarget, status: SpatialStatus, hdrMode: Int = 0) {
        val handles = requireNotNull(displayHandles) { "最终画面输出尚未初始化" }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, outputWidth, outputHeight)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        GLES30.glUseProgram(handles.program)
        bindTexture(
            uniformLocation = handles.textureUniform,
            target = GLES30.GL_TEXTURE_2D,
            texture = target.texture,
            unit = 0,
        )
        val sharpen = when (status) {
            SpatialStatus.CUNNY, SpatialStatus.CUNNY_NPU, SpatialStatus.RAVU, SpatialStatus.DETAIL -> true
            SpatialStatus.OFF, SpatialStatus.THERMAL, SpatialStatus.FAST -> false
        }
        GLES30.glUniform1i(handles.sharpenUniform, if (sharpen) 1 else 0)
        GLES30.glUniform1i(handles.hdrModeUniform, hdrMode)
        GLES30.glUniform1f(handles.hdrBlendUniform, if (hdrMode == 2) itm.blendAlpha else 0f)
        if (handles.hdrStrengthUniform >= 0) GLES30.glUniform1f(handles.hdrStrengthUniform, itmConfig.strength)
        if (handles.localStrengthUniform >= 0) GLES30.glUniform1f(handles.localStrengthUniform, itmConfig.localStrength)
        if (handles.hdrSaturationUniform >= 0) GLES30.glUniform1f(handles.hdrSaturationUniform, itmConfig.saturation)
        if (handles.highlightBoostUniform >= 0) GLES30.glUniform1f(handles.highlightBoostUniform, itmConfig.highlightBoost)
        if (handles.lut3dUniform >= 0) GLES30.glUniform1i(handles.lut3dUniform, 1)
        if (handles.delta2dUniform >= 0) GLES30.glUniform1i(handles.delta2dUniform, 2)
        if (hdrMode == 2) {
            bindTexture(handles.lut3dUniform, GLES30.GL_TEXTURE_3D, itm.lut3dTexture, 1)
            bindTexture(handles.delta2dUniform, GLES30.GL_TEXTURE_2D, itm.delta2dTexture, 2)
        }
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        val displayTransform = resolveVideoEnhancementDisplayTransform(
            outputWidth = outputWidth,
            outputHeight = outputHeight,
            sourceWidth = inputWidth.takeIf { it > 0 } ?: target.width,
            sourceHeight = inputHeight.takeIf { it > 0 } ?: target.height,
            scaleMode = displayScaleMode,
        )
        setVertexUniforms(
            handles = handles,
            matrix = identityMatrix,
            horizontalFlip = false,
            verticalFlip = false,
            positionScaleX = displayTransform.scaleX,
            positionScaleY = displayTransform.scaleY,
        )
        QuadRenderUtils.draw(handles.positionAttr, handles.texCoordAttr)
    }

    private fun invalidateFboTargets() {
        cunny.release()
        itm.clearFrameRefs()
        motionDetector.clearFrameRefs()
        lastSource = null
        lastRenderedTarget = null
        lastDisplayedSource = null
        spatial.resetQueue()
        fboManager.release()
        skipNextAdpfReport = true
    }

    private fun bindTarget(target: FboTarget) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, target.framebuffer)
        // TBDR 移动 GPU 丢弃旧附件内容，避免全屏覆写前从 DRAM 加载上一帧像素到片上 Tile 缓存。
        GLES30.glInvalidateFramebuffer(GLES30.GL_FRAMEBUFFER, 1, COLOR_ATTACHMENT0_INVALIDATE, 0)
        GLES30.glViewport(0, 0, target.width, target.height)
    }

    private fun bindTexture(
        uniformLocation: Int,
        target: Int,
        texture: Int,
        unit: Int,
    ) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit)
        GLES30.glBindTexture(target, texture)
        GLES30.glUniform1i(uniformLocation, unit)
    }

    private fun setVertexUniforms(
        handles: ProgramHandles,
        matrix: FloatArray,
        horizontalFlip: Boolean,
        verticalFlip: Boolean,
        positionScaleX: Float = 1f,
        positionScaleY: Float = 1f,
    ) {
        setVertexUniforms(
            texMatrixUniform = handles.texMatrixUniform,
            flipUniform = handles.flipUniform,
            positionScaleUniform = handles.positionScaleUniform,
            matrix = matrix,
            horizontalFlip = horizontalFlip,
            verticalFlip = verticalFlip,
            positionScaleX = positionScaleX,
            positionScaleY = positionScaleY,
        )
    }

    private fun setVertexUniforms(
        texMatrixUniform: Int,
        flipUniform: Int,
        positionScaleUniform: Int,
        matrix: FloatArray,
        horizontalFlip: Boolean,
        verticalFlip: Boolean,
        positionScaleX: Float = 1f,
        positionScaleY: Float = 1f,
    ) {
        GLES30.glUniformMatrix4fv(texMatrixUniform, 1, false, matrix, 0)
        GLES30.glUniform2f(
            flipUniform,
            if (horizontalFlip) 1f else 0f,
            if (verticalFlip) 1f else 0f,
        )
        GLES30.glUniform2f(positionScaleUniform, positionScaleX, positionScaleY)
    }

    private fun createProgramHandles(
        fragmentSource: String,
        description: String,
        textureUniformName: String,
    ): ProgramHandles {
        val program = createProgram(fragmentSource, description)
        return ProgramHandles(
            program = program,
            positionAttr = GLES30.glGetAttribLocation(program, "aPosition"),
            texCoordAttr = GLES30.glGetAttribLocation(program, "aTexCoord"),
            texMatrixUniform = GLES30.glGetUniformLocation(program, "uTexMatrix"),
            flipUniform = GLES30.glGetUniformLocation(program, "uFlip"),
            positionScaleUniform = GLES30.glGetUniformLocation(program, "uPositionScale"),
            textureUniform = GLES30.glGetUniformLocation(program, textureUniformName),
            sharpenUniform = GLES30.glGetUniformLocation(program, "uSharpen"),
            hdrModeUniform = GLES30.glGetUniformLocation(program, "uHdrMode"),
            hdrBlendUniform = GLES30.glGetUniformLocation(program, "uHdrBlend"),
            hdrStrengthUniform = GLES30.glGetUniformLocation(program, "uHdrStrength"),
            localStrengthUniform = GLES30.glGetUniformLocation(program, "uLocalStrength"),
            hdrSaturationUniform = GLES30.glGetUniformLocation(program, "uHdrSaturation"),
            highlightBoostUniform = GLES30.glGetUniformLocation(program, "uHighlightBoost"),
            lut3dUniform = GLES30.glGetUniformLocation(program, "uLut3d"),
            delta2dUniform = GLES30.glGetUniformLocation(program, "uDelta2d"),
        )
    }

    private fun createProgram(fragmentSource: String, description: String): Int {
        val cachedProgram = programBinaryCache.tryLoadProgram(VideoEnhancementShaders.VERTEX, fragmentSource)
        if (cachedProgram != 0) return cachedProgram

        val vertex = compileShader(
            type = GLES30.GL_VERTEX_SHADER,
            source = VideoEnhancementShaders.VERTEX,
            description = "$description vertex",
        )
        val fragment = compileShader(
            type = GLES30.GL_FRAGMENT_SHADER,
            source = fragmentSource,
            description = "$description fragment",
        )
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vertex)
        GLES30.glAttachShader(program, fragment)
        if (programBinaryCache.isSupported) {
            GLES30.glProgramParameteri(
                program,
                GLES30.GL_PROGRAM_BINARY_RETRIEVABLE_HINT,
                GLES30.GL_TRUE,
            )
        }
        GLES30.glLinkProgram(program)
        val linked = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, linked, 0)
        GLES30.glDeleteShader(vertex)
        GLES30.glDeleteShader(fragment)
        if (linked[0] != GLES30.GL_TRUE) {
            val log = GLES30.glGetProgramInfoLog(program)
            GLES30.glDeleteProgram(program)
            error("画质增强 program 链接失败（$description）：$log")
        }
        programBinaryCache.saveProgram(program, VideoEnhancementShaders.VERTEX, fragmentSource)
        return program
    }

    private fun compileShader(type: Int, source: String, description: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] != GLES30.GL_TRUE) {
            val log = GLES30.glGetShaderInfoLog(shader)
            GLES30.glDeleteShader(shader)
            error("画质增强 shader 编译失败（$description）：$log")
        }
        return shader
    }

    private fun releaseGlResources(releaseInput: Boolean) {
        spatial.release()
        performanceHintSession.close()
        invalidateFboTargets()
        buildSet {
            externalHandles?.let { add(it.program) }
            displayHandles?.let { add(it.program) }
        }.filter { it != 0 }
            .forEach(GLES30::glDeleteProgram)
        externalHandles = null
        displayHandles = null
        if (releaseInput) releaseInputSurface()
        itm.release(glAlive = false)
        cunny.release(glAlive = false)
    }

    private fun failPipeline(error: Throwable) {
        if (failed) return
        failed = true
        Log.e(TAG, "画质增强渲染失败", error)
        runCatching { releaseInputSurface() }
        onPipelineError(error)
    }

    private fun observeRenderTime(renderNs: Long) {
        renderSampleCount += 1
        accumulatedRenderNs += renderNs
        val renderMs = renderNs / 1_000_000f
        renderTimeEmaMs = if (renderTimeEmaMs <= 0f) renderMs else renderTimeEmaMs * 0.9f + renderMs * 0.1f
        if (renderSampleCount >= PERFORMANCE_LOG_SAMPLE_COUNT) {
            val averageMs = accumulatedRenderNs / renderSampleCount / 1_000_000.0
            Log.d(
                TAG,
                "algorithm=${config.algorithm}, averageSubmitMs=${
                    "%.2f".format(averageMs)
                }"
            )
            renderSampleCount = 0
            accumulatedRenderNs = 0L
        }
    }

    private fun resetPerformanceStats() {
        renderSampleCount = 0
        accumulatedRenderNs = 0L
        renderTimeEmaMs = 0f
    }

    private companion object {
        const val TAG = "VideoEnhancement"
        const val PERFORMANCE_LOG_SAMPLE_COUNT = 120
        // EGL 1.5 / KHR_gl_colorspace 常量，仅用于查询当前窗口表面的真实色彩空间。
        const val EGL_GL_COLORSPACE_KHR = 0x309D
        const val EGL_GL_COLORSPACE_BT2020_PQ_EXT = 0x3340
        val COLOR_ATTACHMENT0_INVALIDATE = intArrayOf(GLES30.GL_COLOR_ATTACHMENT0)
    }
}
