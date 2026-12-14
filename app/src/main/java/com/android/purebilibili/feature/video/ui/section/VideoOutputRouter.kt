package com.android.purebilibili.feature.video.ui.section

import android.view.Surface
import android.view.SurfaceView
import android.view.TextureView
import androidx.compose.ui.unit.IntSize
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView

/**
 * 将播放器的唯一视频输出绑定集中到这里。
 * 直出模式保留 PlayerView 原有行为；Enhancement 只在输入 surface 就绪后接管输出。
 */
internal class VideoOutputRouter(
    private val player: Player
) {
    private var directPlayerView: PlayerView? = null
    private var enhancementInputSurface: Surface? = null
    private var boundEnhancementSurface: Surface? = null
    private var shouldBindDirectPlayerView = false
    private var shouldUseEnhancement = false
    private var usingEnhancement = false
    private var released = false

    fun update(
        playerView: PlayerView?,
        inputSurface: Surface?,
        shouldBindDirectPlayerView: Boolean,
        shouldUseEnhancement: Boolean
    ) {
        if (released) return
        directPlayerView = playerView
        enhancementInputSurface = inputSurface
        this.shouldBindDirectPlayerView = shouldBindDirectPlayerView
        this.shouldUseEnhancement = shouldUseEnhancement
        applyRoute()
    }

    fun rebindDirectSurfaceIfNeeded(expectedViewport: IntSize = IntSize.Zero) {
        if (released) return
        if (!usingEnhancement && shouldBindDirectPlayerView) {
            directPlayerView?.let { rebindPlayerSurfaceIfNeeded(it, player, expectedViewport = expectedViewport) }
        }
    }

    /** 恢复外部清除的输出。直接注册视图，Surface 尚未创建时由 Media3 跟踪其生命周期。 */
    fun restoreActiveOutput(): Boolean {
        if (released || !shouldBindDirectPlayerView) return false
        if (shouldUseEnhancement) {
            val input = boundEnhancementSurface?.takeIf { it.isValid } ?: return false
            player.setVideoSurface(input)
            return true
        }
        val view = directPlayerView ?: return false
        if (view.player !== player) {
            view.player = player
        } else {
            when (val surface = view.videoSurfaceView) {
                is SurfaceView -> player.setVideoSurfaceView(surface)
                is TextureView -> player.setVideoTextureView(surface)
                else -> return false
            }
        }
        return true
    }

    fun release() {
        if (released) return
        released = true
        boundEnhancementSurface?.let(player::clearVideoSurface)
        usingEnhancement = false
        enhancementInputSurface = null
        boundEnhancementSurface = null
        directPlayerView = null
    }

    private fun applyRoute() {
        val inputSurface = enhancementInputSurface
        if (shouldUseEnhancement && inputSurface != null) {
            if (usingEnhancement && boundEnhancementSurface === inputSurface) return
            directPlayerView?.takeIf { it.player === player }?.player = null
            boundEnhancementSurface?.let(player::clearVideoSurface)
            player.setVideoSurface(inputSurface)
            usingEnhancement = true
            boundEnhancementSurface = inputSurface
            return
        }

        val wasUsingEnhancement = usingEnhancement
        if (usingEnhancement) {
            boundEnhancementSurface?.let(player::clearVideoSurface)
            usingEnhancement = false
            boundEnhancementSurface = null
        }
        val view = directPlayerView ?: return
        // 普通直出由 AndroidView 同步设置 PlayerView.player，保持 9.9.8.8 的稳定路径。
        // Router 只负责从 Enhancement Surface 切回直出时，补做一次显式 Surface 重绑。
        if (wasUsingEnhancement && shouldBindDirectPlayerView) {
            rebindPlayerSurfaceIfNeeded(view, player)
        }
    }
}
