package com.android.purebilibili.feature.video.screen

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PagerIndicatorContinuityStructureTest {

    @Test
    fun `pager-backed liquid tab controls expose continuous indicator position`() {
        val videoSource = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/video/screen/VideoContentSection.kt"
        )
        val bangumiSource = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/bangumi/ui/player/BangumiPlayerContent.kt"
        )
        val liveSource = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/live/LivePlayerScreen.kt"
        )
        // 连续位置已收敛到共享扩展：它读取 currentPageOffsetFraction，供动效/指示条共用。
        val motionSource = loadSource(
            "app/src/main/java/com/android/purebilibili/navigation/PagerSelectionMotion.kt"
        )

        assertTrue(videoSource.contains("currentPageOffsetFraction"))
        assertTrue(bangumiSource.contains("pagerState.tabIndicatorPosition"))
        assertTrue(motionSource.contains("val PagerState.tabIndicatorPosition"))
        assertTrue(motionSource.contains("currentPage + currentPageOffsetFraction"))
        // 直播面板没有独立指示条：选择只在 settledPage 提交，不需要中途位置。
        assertTrue(liveSource.contains("snapshotFlow { pagerState.settledPage }"))
    }

    @Test
    fun `live primary interaction panel keeps one programmatic pager writer`() {
        val source = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/live/LivePlayerScreen.kt"
        )
        val panelSource = SourceTextAssertions.slice(
            source,
            "private fun LivePrimaryInteractionPanel(",
            "private fun LiveDanmakuSettingsDialog(",
        )

        assertEquals(1, Regex("pagerState\\.animateScrollToPage").findAll(panelSource).count())
    }

    private fun loadSource(path: String): String = SourceTextAssertions.read(path)
}
