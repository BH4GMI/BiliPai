package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.data.model.response.Owner
import com.android.purebilibili.data.model.response.RelatedVideo
import com.android.purebilibili.data.model.response.Stat
import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RelatedVideoItemPolicyTest {

    @Test
    fun `shared transition mode keeps related card scale stable`() {
        assertEquals(
            1f,
            resolveRelatedVideoCardPressScaleTarget(
                isPressed = true,
                transitionEnabled = true
            )
        )
    }

    @Test
    fun `normal mode also keeps related card scale stable`() {
        assertEquals(
            1f,
            resolveRelatedVideoCardPressScaleTarget(
                isPressed = true,
                transitionEnabled = false
            )
        )
        assertEquals(
            1f,
            resolveRelatedVideoCardPressScaleTarget(
                isPressed = false,
                transitionEnabled = false
            )
        )
    }

    @Test
    fun `cover crossfade is disabled in all modes for list stability`() {
        assertFalse(shouldEnableRelatedVideoCoverCrossfade(transitionEnabled = true))
        assertFalse(shouldEnableRelatedVideoCoverCrossfade(transitionEnabled = false))
    }

    @Test
    fun `related cards preserve the parent detail route for nested navigation`() {
        assertEquals("video", resolveRelatedVideoSharedElementSourceRoute(null))
        assertEquals("video", resolveRelatedVideoSharedElementSourceRoute(""))
        assertEquals("video/BV1", resolveRelatedVideoSharedElementSourceRoute("video/BV1?from=related"))
        assertEquals("home", resolveRelatedVideoSharedElementSourceRoute("home"))
        // Source sessions remain host route + target bvid so nested return can restore history.
        assertEquals("video/BV_ENTRY", resolveRelatedVideoCardHostRoute("video/BV_ENTRY?cid=4", "BV_CHANGED"))
        assertEquals("video/BV_ENTRY", resolveRelatedVideoCardHostRoute("video/BV_ENTRY", "BV_CHANGED_AGAIN"))
        assertEquals("video/BV_CHANGED", resolveRelatedVideoCardHostRoute(null, "BV_CHANGED"))
    }



    @Test
    fun `related videos chunk into single column rows`() {
        val videos = (1..5).map { index ->
            RelatedVideo(
                aid = index.toLong(),
                bvid = "BV$index",
                title = "t$index",
                owner = Owner(),
                stat = Stat(),
            )
        }
        val rows = chunkRelatedVideosForHomeStyleGrid(videos)
        assertEquals(5, rows.size)
        assertTrue(rows.all { it.size == 1 })
        assertEquals("BV5", rows.last().single().bvid)
    }

    @Test
    fun `related skeleton mirrors the single column transition geometry`() {
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/video/ui/components/SkeletonComponents.kt"
        )
        val relatedSkeleton = SourceTextAssertions.slice(
            source,
            "private fun RelatedVideoGridRowSkeleton()",
            "private fun RelatedVideoItemSkeleton(",
        )

        assertTrue(relatedSkeleton.contains("coverAspectRatio = cardLayout.coverAspectRatio"))
        assertTrue(relatedSkeleton.contains("RelatedVideoItemSkeleton("))
        assertFalse(relatedSkeleton.contains("repeat(2)"))
    }

    @Test
    fun `related video cover uses shared CDN sizing policy`() {
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/video/ui/components/RelatedVideoItem.kt"
        )

        assertTrue(source.contains("FormatUtils.resolveVideoCoverUrl(video.pic, useLowQuality = false)"))
        assertFalse(source.contains("FormatUtils.fixImageUrl(video.pic)"))
    }

    @Test
    fun `related video return media keeps the rounded cover clip through handoff`() {
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/video/screen/VideoDetailReturnMediaLayout.kt"
        )
        // 圆角由几何层 returnMediaClipCornerDp（AppShapes.mediaCoverCornerDp）统一驱动，
        // 再传进封面/返回帧的裁切形状；整条链路保持一致，不再使用已删除的 returnMediaClipShape。
        assertTrue(source.contains("val returnMediaClipCornerDp = "))
        assertTrue(source.contains("AppShapes.mediaCoverCornerDp()"))
        assertTrue(source.contains("clipCornerDp = phoneReturnGeometry.returnMediaClipCornerDp"))
        assertTrue(source.contains("shape = RoundedCornerShape(clipCornerDp * progress)"))
        assertTrue(source.contains("phoneReturnGeometry.returnMediaClipCornerDp.toPx() * handoffProgress"))
    }

    @Test
    fun `press haptic is disabled for related cards`() {
        assertFalse(
            shouldTriggerRelatedVideoPressHaptic(
                isPressed = true,
                transitionEnabled = true
            )
        )
        assertFalse(
            shouldTriggerRelatedVideoPressHaptic(
                isPressed = true,
                transitionEnabled = false
            )
        )
    }

    @Test
    fun `related cards expose more menu entry`() {
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/video/ui/components/RelatedVideoItem.kt"
        )
        assertTrue(source.contains("onMoreClick: (() -> Unit)? = null"))
        assertTrue(source.contains("AppDropdownMenu("))
        assertFalse(source.contains("RelatedVideoActionSheet("))
    }
}
