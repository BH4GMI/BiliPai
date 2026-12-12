package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RelatedVideoGridPerformancePolicyTest {

    @Test
    fun relatedCard_defersBoundsCalculationAndKeepsCoverRequestStableWhileScrolling() {
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/video/ui/components/RelatedVideoItem.kt"
        )

        assertTrue(source.contains("var value: LayoutCoordinates? = null"))
        assertTrue(source.contains("?.videoCardSourceBoundsInRoot()"))
        assertTrue(source.contains("cardCoordinatesRef.value = coordinates"))
        assertTrue(source.contains("coverCoordinatesRef.value = coordinates"))
        assertFalse(source.contains("cardBoundsRef.value = coordinates.boundsInRoot()"))
        // cover 请求以 context + 稳定 URL 为 key，滚动重组时不会重建 ImageRequest。
        assertTrue(source.contains("val coverRequest = remember(context, stationaryCoverUrl)"))
        // 两种布局各有一份快照构建：叠放用 STACKED，横排用 SIDE_BY_SIDE。
        assertEquals(2, Regex("sourceLayout = if \\(stacked\\) \\{").findAll(source).count())
        assertEquals(2, Regex("VideoCardSourceLayout\\.SIDE_BY_SIDE").findAll(source).count())
        assertEquals(2, Regex("VideoCardSourceLayout\\.STACKED").findAll(source).count())
        assertTrue(source.contains("sourceChromeSnapshot = VideoCardSourceChromeSnapshot("))
        assertTrue(source.contains(".withMeasuredCoverDecodeSize(sourceCoverBounds)"))
        assertTrue(source.contains("coverOverlayModifier = nativeCardSnapshot.coverOverlayModifier"))
        assertTrue(source.contains("showDurationOnCover = true"))
    }
}
