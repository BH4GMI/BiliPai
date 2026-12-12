package com.android.purebilibili.feature.video.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 视口尺寸策略的 JVM 部分：分屏 → 全屏 → 返回时容器与画面的尺寸解析。
 *
 * 真实 [androidx.media3.ui.PlayerView] 的测量/布局需要 exo 布局资源，属于设备侧契约，
 * 由 app/src/androidTest 下同名测试用 instrumentation 覆盖；这里只验证不依赖 View 的策略。
 */
class PlayerViewViewportResizeTest {
    @Test
    fun sameResizeModeFollowsSplitFullscreenAndReturnViewport() {
        // FIT 模式跟随容器：分屏 1034×618 → 全屏 2000×1200 → 返回分屏，不得保留旧视口。
        val viewports = listOf(1034 to 618, 2000 to 1200, 1034 to 618).map { (width, height) ->
            resolveVideoViewportLayout(
                containerWidth = width,
                containerHeight = height,
                aspectRatio = VideoAspectRatio.FIT,
            )
        }

        assertEquals(listOf(1034 to 618, 2000 to 1200, 1034 to 618), viewports.map { it.width to it.height })
    }

    @Test
    fun fixedRatioViewportIsRecomputedForEachContainerInsteadOfReusingTheLastOne() {
        val split = resolveVideoViewportLayout(1034, 618, VideoAspectRatio.RATIO_16_9)
        val fullscreen = resolveVideoViewportLayout(2000, 1200, VideoAspectRatio.RATIO_16_9)
        val returned = resolveVideoViewportLayout(1034, 618, VideoAspectRatio.RATIO_16_9)

        // 宽容器按宽度铺满，高容器按高度收缩，返回分屏后与首次一致。
        assertEquals(1034, split.width)
        assertEquals(582, split.height)
        assertEquals(2000, fullscreen.width)
        assertEquals(1125, fullscreen.height)
        assertEquals(split, returned)
        assertTrue(split.height < split.width)
    }

    @Test
    fun measuredViewportRefreshOnlySkipsWhenTheViewAlreadyMatches() {
        assertTrue(shouldRefreshMeasuredPlayerViewport(2000, 1200, 1034, 618))
        assertTrue(shouldRefreshMeasuredPlayerViewport(1034, 618, 2000, 1200))
        assertFalse(shouldRefreshMeasuredPlayerViewport(1034, 618, 1034, 618))
        // 未提供期望尺寸时必须重新测量，不能把旧的 0 尺寸当成已匹配。
        assertTrue(shouldRefreshMeasuredPlayerViewport(0, 0, 1034, 618))
        assertTrue(shouldRefreshMeasuredPlayerViewport(1034, 0, 1034, 618))
    }

    @Test
    fun fillAndStretchKeepTheContainerWhileSourceRatiosScaleInsideIt() {
        val container = 1000 to 600
        val fill = resolveVideoViewportLayout(container.first, container.second, VideoAspectRatio.FILL)
        val stretch = resolveVideoViewportLayout(container.first, container.second, VideoAspectRatio.STRETCH)
        val fitWidth = resolveVideoViewportLayout(
            containerWidth = container.first,
            containerHeight = container.second,
            aspectRatio = VideoAspectRatio.FIT_WIDTH,
            videoWidth = 1920,
            videoHeight = 1080,
        )

        assertEquals(container, fill.width to fill.height)
        assertEquals(container, stretch.width to stretch.height)
        assertEquals(1000, fitWidth.width)
        assertEquals(563, fitWidth.height)
    }
}