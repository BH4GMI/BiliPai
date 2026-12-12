package com.android.purebilibili.feature.video.ui.components

import android.view.View
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 设备侧验证真实 [PlayerView] 的视口交接：同一 resizeMode 在分屏 → 全屏 → 返回时
 * 必须按当前容器重新测量，画面内容框不得停留在旧视口。
 *
 * JVM 侧同名测试覆盖可独立验证的尺寸策略；这里需要 exo 布局资源与真实测量，
 * 因此放在 instrumentation。
 */
@RunWith(AndroidJUnit4::class)
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class PlayerViewViewportResizeTest {
    @Test
    fun sameResizeModeFollowsSplitFullscreenAndReturnViewport() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var view: PlayerView? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            view = PlayerView(context).apply {
                measure(
                    View.MeasureSpec.makeMeasureSpec(1034, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(618, View.MeasureSpec.EXACTLY),
                )
                layout(0, 0, 1034, 618)
            }
        }
        val playerView = requireNotNull(view)

        // 验证原生 View 树尺寸交接；不模拟解码或断言设备 Surface 已正确显示。
        for ((width, height) in listOf(2000 to 1200, 1034 to 618)) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                applyPlayerViewResizeMode(
                    playerView = playerView,
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT,
                    forceRelayout = true,
                    expectedWidth = width,
                    expectedHeight = height,
                )
            }
            assertEquals(width, playerView.width)
            assertEquals(height, playerView.height)
            val content = playerView.findViewById<View>(androidx.media3.ui.R.id.exo_content_frame)
            assertEquals(width, content.width)
            assertEquals(height, content.height)
        }
    }
}