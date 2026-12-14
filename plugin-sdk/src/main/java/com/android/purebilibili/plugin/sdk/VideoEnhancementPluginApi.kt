package com.android.purebilibili.plugin.sdk

import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/** Persisted enhancement configuration; the plugin's global switch is managed by the host. */
@Serializable
data class VideoEnhancementConfig(
    val algorithm: VideoEnhancementAlgorithm = VideoEnhancementAlgorithm.CUNNY_2X8,
    val rememberAcrossVideos: Boolean = false,
    val rememberedEnabled: Boolean = false
)

@Serializable
enum class VideoEnhancementAlgorithm {
    CUNNY_2X8,
    RAVU_ZOOM_R2
}

interface VideoEnhancementPluginApi : Plugin {
    val configState: StateFlow<VideoEnhancementConfig>
    fun setAlgorithm(algorithm: VideoEnhancementAlgorithm)
    fun setRememberAcrossVideos(enabled: Boolean, currentVideoEnabled: Boolean)
    fun rememberCurrentVideoEnabled(enabled: Boolean)
}
