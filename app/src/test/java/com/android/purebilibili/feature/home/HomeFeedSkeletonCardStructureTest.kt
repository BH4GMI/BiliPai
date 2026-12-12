package com.android.purebilibili.feature.home

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeFeedSkeletonCardStructureTest {

    @Test
    fun homeLoadingGridUsesFeatureSkeletonInsteadOfCoreShimmerSkeleton() {
        val source = SourceTextAssertions.read(HOME_SCREEN)
        val skeletonBuilder = SourceTextAssertions.slice(
            source,
            "private fun rememberHomeInitialSkeletonContent(",
            "@Composable\nprivate fun BoxScope.HomeChromeOverlayHost",
        )

        // 脉动状态在 builder 内按 animated 门控创建，骨架直接铺进内容网格。
        assertTrue(skeletonBuilder.contains("rememberHomeFeedSkeletonPulseState(animated = animated)"))
        assertTrue(skeletonBuilder.contains("pulse = { skeletonPulseState.value }"))
        assertTrue(skeletonBuilder.contains("HomeFeedSkeletonCard("))
        assertTrue(skeletonBuilder.contains("contentType = { \"home_feed_skeleton_card\" }"))
        // 骨架不再自建独立网格：改为交给内容网格，在同一 LazyLayout 内原地铺占位卡，
        // 数据到达时是 item 原地替换而不是整屏重建。
        assertTrue(source.contains("initialSkeletonContent = initialSkeletonContent"))
        assertFalse(skeletonBuilder.contains("LazyVerticalStaggeredGrid("))
        assertFalse(skeletonBuilder.contains("VideoCardSkeleton("))
        assertFalse(skeletonBuilder.contains("index % 10"))
    }

    @Test
    fun featureSkeletonUsesSharedHomeGeometryAndDrawSweep() {
        val source = SourceTextAssertions.read(HOME_FEED_SKELETON_CARD)

        // 扫光状态由 core 骨架组件提供，动画开关由首页显式传入。
        assertTrue(
            source.contains("rememberSkeletonSweepState(animated = animated)"),
            "骨架扫光必须复用 core 的 rememberSkeletonSweepState 并透传 animated",
        )
        assertTrue(source.contains("skeletonBackground(homeFeedSkeletonFill("))
        assertTrue(source.contains("videoCardCoverAspectRatio()"))
        // 骨架几何与真实视频卡共享 Card 语义，且卡片自身不再叠加底部 padding
        //（间距统一由网格 verticalItemSpacingDp 决定）。
        assertTrue(source.contains("cardCornerRadius = AppShapes.containerCornerDp(cardLevel)"))
        assertTrue(source.contains("cardShape = AppShapes.container(cardLevel)"))
        assertFalse(source.contains(".padding(bottom = AppSpacingTokens.Medium)"))
        assertTrue(source.contains("ContentSkeletonText("))
        // 信息区起始内边距：故事卡贴边、Miuix 用共享间距、原生卡 10dp。
        assertTrue(source.contains("start = horizontalPadding"))
        assertTrue(source.contains("storyStyle -> 0.dp"))
        assertTrue(source.contains("nativeMiuix -> AppSpacingTokens.Small"))
        assertTrue(source.contains("else -> 10.dp"))
        assertTrue(source.contains("compactStatsOnCover"))
    }

    private companion object {
        const val HOME_SCREEN = "app/src/main/java/com/android/purebilibili/feature/home/HomeScreen.kt"
        const val HOME_FEED_SKELETON_CARD =
            "app/src/main/java/com/android/purebilibili/feature/home/HomeFeedSkeletonCard.kt"
    }
}
