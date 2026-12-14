package com.android.purebilibili.feature.enhancement.gl

import android.content.Context
import android.graphics.PixelFormat
import android.opengl.EGL14
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import android.util.Log
import android.view.Surface
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.egl.EGLSurface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.android.purebilibili.feature.enhancement.npu.NpuEnhancementNative
import com.android.purebilibili.plugin.sdk.VideoEnhancementConfig

/** 画质增强的可见输出 SurfaceView，解码器输入 Surface 由 renderer 异步提供。 */
class VideoEnhancementGLSurfaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    initialConfig: VideoEnhancementConfig = VideoEnhancementConfig(),
    hdrOutput: Boolean = false,
) : GLSurfaceView(context, attrs) {

    private val useHdrSurface = hdrOutput || NpuEnhancementNative.itmAvailable(context)

    var onInputSurfaceChanged: (Surface?) -> Unit = {}
    var onFirstFrameRendered: () -> Unit = {}
    var onPipelineError: (Throwable) -> Unit = {}

    private val performanceState = MutableStateFlow(EnhancementPerformance())
    internal val performance = performanceState.asStateFlow()

    internal fun updatePlaybackEffects(
        sourceFps: Float,
        playing: Boolean,
        speed: Float,
        upscale: Boolean,
        itmHdr: Boolean = false,
    ) {
        queueEvent {
            pipelineRenderer.setPlaybackEffects(sourceFps, playing, speed, upscale, itmHdr)
            requestRender()
        }
    }

    internal fun npuPercent() = pipelineRenderer.npu.percent()

    private val pipelineRenderer = VideoEnhancementPipelineRenderer(
        context = context,
        initialConfig = initialConfig,
        onFrameAvailable = { requestRender() },
        onPerformance = { performanceState.value = it },
        onInputSurfaceChanged = { surface -> post { onInputSurfaceChanged(surface) } },
        onFirstFrameRendered = { post { onFirstFrameRendered() } },
        onPipelineError = { error -> post { onPipelineError(error) } }
    )

    internal fun updateItmHdrConfig(config: ItmHdrConfig) {
        queueEvent { pipelineRenderer.setItmHdrConfig(config) }
        // 暂停时没有新解码帧触发绘制，这里主动唤醒 GL 线程，拖动滑杆即可实时预览。
        requestRender()
    }

    init {
        setEGLContextClientVersion(3)
        if (useHdrSurface) {
            setEGLConfigChooser(HdrEglConfigChooser())
            setEGLWindowSurfaceFactory(HdrWindowSurfaceFactory { active ->
                pipelineRenderer.hdrSurfaceActive = active
            })
            holder.setFormat(PixelFormat.RGBA_1010102)
        } else {
            setEGLConfigChooser(8, 8, 8, 8, 0, 0)
            holder.setFormat(PixelFormat.TRANSLUCENT)
        }
        setZOrderMediaOverlay(true)
        setPreserveEGLContextOnPause(true)
        setRenderer(pipelineRenderer)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    fun updateConfig(config: VideoEnhancementConfig) {
        queueEvent {
            pipelineRenderer.setConfig(config)
            // 切换算法或模型完成后再请求绘制，避免旧请求先被消费后画面停在透明帧。
            requestRender()
        }
    }

    fun updateInputSize(width: Int, height: Int) {
        queueEvent { pipelineRenderer.setInputSize(width, height) }
    }

    fun updateFlip(horizontal: Boolean, vertical: Boolean) {
        queueEvent { pipelineRenderer.setFlip(horizontal, vertical) }
        requestRender()
    }

    fun updateDisplayScaleMode(scaleMode: VideoEnhancementDisplayScaleMode) {
        queueEvent { pipelineRenderer.setDisplayScaleMode(scaleMode) }
        requestRender()
    }

    fun updateTargetFrameRateHz(frameRateHz: Float) {
        queueEvent { pipelineRenderer.setTargetFrameRateHz(frameRateHz) }
    }

    override fun onResume() {
        super.onResume()
        queueEvent { pipelineRenderer.ensureInputSurface() }
    }

    override fun onPause() {
        queueEvent { pipelineRenderer.onHostPaused() }
        super.onPause()
    }

    override fun onDetachedFromWindow() {
        queueEvent { pipelineRenderer.release() }
        super.onDetachedFromWindow()
        // GLSurfaceView 会先处理退出标记，队列里的 release 未必执行。
        // super 已等待 GL 线程退出，EGL 资源由其销毁；独立输入资源在这里兜底归还。
        pipelineRenderer.releaseInputAfterThreadExit()
    }

    private class HdrEglConfigChooser : EGLConfigChooser {
        override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
            val preferred = chooseMatchingConfig(egl, display, red = 10, green = 10, blue = 10, alpha = 2)
            if (preferred != null) return preferred
            Log.w(TAG, "10-bit EGLConfig unavailable, falling back to 8-bit")
            return requireNotNull(chooseMatchingConfig(egl, display, red = 8, green = 8, blue = 8, alpha = 8)) {
                "No suitable EGLConfig found"
            }
        }

        private fun chooseMatchingConfig(
            egl: EGL10,
            display: EGLDisplay,
            red: Int,
            green: Int,
            blue: Int,
            alpha: Int,
        ): EGLConfig? {
            val attrs = intArrayOf(
                EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
                EGL14.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
                EGL10.EGL_RED_SIZE, red,
                EGL10.EGL_GREEN_SIZE, green,
                EGL10.EGL_BLUE_SIZE, blue,
                EGL10.EGL_ALPHA_SIZE, alpha,
                EGL10.EGL_NONE,
            )
            val count = IntArray(1)
            if (!egl.eglChooseConfig(display, attrs, null, 0, count) || count[0] <= 0) return null
            val configs = arrayOfNulls<EGLConfig>(count[0])
            if (!egl.eglChooseConfig(display, attrs, configs, count[0], count)) return null
            return configs.firstOrNull { config ->
                config != null &&
                    attr(egl, display, config, EGL10.EGL_RED_SIZE) == red &&
                    attr(egl, display, config, EGL10.EGL_GREEN_SIZE) == green &&
                    attr(egl, display, config, EGL10.EGL_BLUE_SIZE) == blue
            } ?: configs.firstOrNull()
        }

        private fun attr(egl: EGL10, display: EGLDisplay, config: EGLConfig, attribute: Int): Int {
            val value = IntArray(1)
            return if (egl.eglGetConfigAttrib(display, config, attribute, value)) value[0] else 0
        }
    }

    private class HdrWindowSurfaceFactory(
        private val onHdrSurfaceActive: (Boolean) -> Unit,
    ) : EGLWindowSurfaceFactory {
        // 只跟踪当前真正生效的 PQ 表面：旧表面可能在新表面之后才销毁，
        // 若不校验实例就会把新表面的 HDR 标志误清，导致画面发灰。
        private var activeHdrSurface: EGLSurface? = null

        override fun createWindowSurface(
            egl: EGL10,
            display: EGLDisplay,
            config: EGLConfig,
            nativeWindow: Any,
        ): EGLSurface? {
            val extensions = egl.eglQueryString(display, EGL10.EGL_EXTENSIONS).orEmpty()
            if (extensions.contains(BT2020_PQ_EXTENSION)) {
                val attrs = intArrayOf(EGL_GL_COLORSPACE_KHR, EGL_GL_COLORSPACE_BT2020_PQ_EXT, EGL10.EGL_NONE)
                val surface = egl.eglCreateWindowSurface(display, config, nativeWindow, attrs)
                if (surface != null && surface != EGL10.EGL_NO_SURFACE) {
                    activeHdrSurface = surface
                    onHdrSurfaceActive(true)
                    return surface
                }
                Log.w(TAG, "BT.2020 PQ EGLSurface creation failed, falling back to default")
            } else {
                Log.w(TAG, "$BT2020_PQ_EXTENSION unsupported on display")
            }
            activeHdrSurface = null
            onHdrSurfaceActive(false)
            return egl.eglCreateWindowSurface(display, config, nativeWindow, null)
        }

        override fun destroySurface(egl: EGL10, display: EGLDisplay, surface: EGLSurface) {
            if (surface === activeHdrSurface) {
                activeHdrSurface = null
                onHdrSurfaceActive(false)
            }
            egl.eglDestroySurface(display, surface)
        }
    }

    private companion object {
        const val TAG = "VideoEnhancementSurface"
        const val EGL_OPENGL_ES3_BIT = 0x0040
        const val EGL_GL_COLORSPACE_KHR = 0x309D
        const val EGL_GL_COLORSPACE_BT2020_PQ_EXT = 0x3340
        const val BT2020_PQ_EXTENSION = "EGL_EXT_gl_colorspace_bt2020_pq"
    }
}
