@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.enhancement

import android.app.ActivityManager
import android.content.Context
import androidx.media3.common.C

enum class VideoEnhancementBypassReason {
    NONE,
    DISABLED,
    GL_UNAVAILABLE,
    HDR_OR_DOLBY_VISION,
    PICTURE_IN_PICTURE,
    AUDIO_ONLY,
    HOST_NOT_STARTED
}

data class VideoEnhancementOutputDecision(
    val shouldUsePipeline: Boolean,
    val bypassReason: VideoEnhancementBypassReason
)

fun resolveVideoEnhancementOutputDecision(
    pluginEnabled: Boolean,
    glAvailable: Boolean,
    colorTransfer: Int,
    sampleMimeType: String?,
    isInPipMode: Boolean,
    isAudioOnly: Boolean,
    hostLifecycleStarted: Boolean
): VideoEnhancementOutputDecision {
    val bypassReason = when {
        !pluginEnabled -> VideoEnhancementBypassReason.DISABLED
        !glAvailable -> VideoEnhancementBypassReason.GL_UNAVAILABLE
        isHdrOrDolbyVisionStream(colorTransfer, sampleMimeType) -> VideoEnhancementBypassReason.HDR_OR_DOLBY_VISION
        isInPipMode -> VideoEnhancementBypassReason.PICTURE_IN_PICTURE
        isAudioOnly -> VideoEnhancementBypassReason.AUDIO_ONLY
        !hostLifecycleStarted -> VideoEnhancementBypassReason.HOST_NOT_STARTED
        else -> VideoEnhancementBypassReason.NONE
    }
    return VideoEnhancementOutputDecision(
        shouldUsePipeline = bypassReason == VideoEnhancementBypassReason.NONE,
        bypassReason = bypassReason
    )
}

fun isHdrOrDolbyVisionStream(colorTransfer: Int, sampleMimeType: String?): Boolean {
    return colorTransfer == C.COLOR_TRANSFER_ST2084 ||
        colorTransfer == C.COLOR_TRANSFER_HLG ||
        sampleMimeType.equals("video/dolby-vision", ignoreCase = true)
}

fun isVideoEnhancementGles3Available(context: Context): Boolean {
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    return (activityManager?.deviceConfigurationInfo?.reqGlEsVersion ?: 0) >= 0x30000
}
