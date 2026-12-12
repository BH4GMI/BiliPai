package com.android.purebilibili.feature.video.player

import com.android.purebilibili.R
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaybackServicePolicyTest {

    @Test
    fun `notification media control should promote foreground before handling playback`() {
        assertTrue(
            shouldRefreshPlaybackServiceForeground(
                action = PlaybackService.ACTION_MEDIA_CONTROL,
                isForegroundStarted = true
            )
        )
    }

    @Test
    fun `foreground service should refresh promotion even when already started`() {
        assertTrue(
            shouldRefreshPlaybackServiceForeground(
                action = PlaybackService.ACTION_START_FOREGROUND,
                isForegroundStarted = true
            )
        )
    }

    @Test
    fun `stop command should not stop service when newer start exists`() {
        assertFalse(
            shouldStopPlaybackServiceForStartId(
                stopActionStartId = 4,
                latestHandledStartId = 5
            )
        )
    }

    @Test
    fun `fallback foreground notification required when primary notification is null`() {
        assertTrue(shouldStartForegroundWithFallback(primaryNotification = null))
    }

    @Test
    fun `fallback foreground notification not required when primary notification exists`() {
        val placeholder = Any()
        assertFalse(shouldStartForegroundWithFallback(primaryNotification = placeholder))
    }

    @Test
    fun `fallback notification icon should follow selected app icon`() {
        // 通知 small icon 必须始终是单色透明底资源（自适应图标会被系统渲染成色块）。
        assertEquals(
            R.drawable.ic_launcher_play_window_monochrome,
            resolvePlaybackServiceFallbackIconRes("icon_3d")
        )
        // R34：未知图标键回落到 DEFAULT_APP_ICON_KEY = "icon_bilipai_white" 对应的单色资源。
        assertEquals(
            R.mipmap.ic_launcher_bilipai_monet_foreground,
            resolvePlaybackServiceFallbackIconRes("unknown")
        )
    }
}
