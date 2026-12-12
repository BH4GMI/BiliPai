package com.android.purebilibili.feature.home

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeHeroFlyoutStructureTest {

    @Test
    fun homeScreenNavigatesImmediatelyAndDoesNotRunSourceFlyout() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/feature/home/HomeScreen.kt")
        val clickWrapperSource = com.android.purebilibili.testutil.SourceTextAssertions.slice(
            source,
            "val wrappedOnVideoClick: (HomeVideoClickRequest) -> Unit = remember(",
            "val onTodayWatchVideoClick",
        )

        assertFalse(source.contains("pendingHeroFlyoutRequest"))
        assertFalse(source.contains("shouldRunHomeHeroFlyoutBeforeNavigation(request)"))
        assertFalse(source.contains("resolveHomeHeroFlyoutNavigationDelayMillis()"))
        assertFalse(clickWrapperSource.contains("setBottomBarVisible(false)"))
        assertTrue(source.contains("BottomBarMatchedDockVisibility("))
        assertTrue(source.contains("edge = BottomBarMatchedDockEdge.TOP"))
        assertTrue(source.contains("shouldShowHomeOverlayChromeDuringVideoCardTransition("))
        assertTrue(source.contains("shouldHomeFeedOwnVideoCardTransitionSnapshot("))
        assertTrue(source.contains("videoCardTransitionBackgroundEffect("))
        assertTrue(clickWrapperSource.contains("feedNavigation.onVideoClick(request)"))
    }

    @Test
    fun ordinaryHomeVideoCardDoesNotRunSourceFlyout() {
        val pageSource = loadSource("app/src/main/java/com/android/purebilibili/feature/home/HomeCategoryPage.kt")
        val cardSource = loadSource("app/src/main/java/com/android/purebilibili/feature/home/components/cards/VideoCard.kt")

        assertFalse(pageSource.contains("heroFlyoutBvid"))
        assertFalse(pageSource.contains("heroFlyoutActive"))
        assertFalse(cardSource.contains("heroFlyoutActive"))
        assertFalse(cardSource.contains("resolveHomeHeroFlyoutFrame("))
    }





    @Test
    fun homeHeroCarouselStatsTextUsesValidChineseUnits() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/feature/home/components/HomeHeroCarousel.kt")
        // Banner 把播放/弹幕数交给共享统计行渲染；文案单位由 LocalizedFormatUtils 统一产出，
        // 不再在轮播里手拼「· / 播放 / 弹幕」，这里锁住数字格式化入口并禁止损坏字面量。
        assertTrue(
            source.contains(
                "viewText = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(",
            ),
        )
        assertTrue(
            source.contains(
                "danmakuText = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(",
            ),
        )
        assertFalse(source.contains("??"))
        assertFalse(source.contains("\" \uFFFD \""))
    }

    @Test
    fun homeHeroCarouselOwnsItsGestureBeforeOuterCategoryPager() {
        val carouselSource = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/home/components/HomeHeroCarousel.kt"
        )
        val homeSource = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/home/HomeScreen.kt"
        )
        val gestureSource = loadSource(
            "app/src/main/java/com/android/purebilibili/core/ui/common/VerticalPriorityPagerGesture.kt"
        )

        assertTrue(carouselSource.contains("pointerInput(Unit)"))
        assertTrue(carouselSource.contains("onGestureActiveChangeLatest.value(true)"))
        assertTrue(carouselSource.contains("onGestureActiveChangeLatest.value(false)"))
        assertTrue(carouselSource.contains("userScrollEnabled = videos.size > 1"))
        assertTrue(carouselSource.contains("AppHorizontalPager as HorizontalPager"))
        assertFalse(carouselSource.contains("pointerInput(onGestureActiveChange)"))
        assertFalse(carouselSource.contains("PageSize.Fixed("))
        assertFalse(carouselSource.contains("contentPadding = PaddingValues(horizontal = sidePeek)"))
        assertTrue(homeSource.contains("onHeroCarouselGestureActiveChange = onHeroCarouselGestureActiveChange"))
        assertFalse(homeSource.contains("!isHeroCarouselGestureActive"))
        assertTrue(gestureSource.contains("shouldYield: () -> Boolean = { false }"))
        assertTrue(gestureSource.contains("if (latestShouldYield.value()) return@gesture"))
    }

    @Test
    fun homeHeroCarouselUsesPageDotsInsteadOfNumericBadge() {
        val source = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/home/components/HomeHeroCarousel.kt"
        )
        assertTrue(source.contains("repeat(videos.size)"))
        assertTrue(source.contains("index == pagerState.currentPage"))
        assertFalse(source.contains("\${pagerState.currentPage + 1} / \${videos.size}"))
    }

    @Test
    fun inlinePartitionPageKeepsPartitionVideoSourceInsteadOfHomeFeed() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/feature/home/HomeScreen.kt")
        val partitionPageSource = com.android.purebilibili.testutil.SourceTextAssertions.slice(
            source,
            "HomeTopTabEntry.Partition -> {",
            "is HomeTopTabEntry.Category ->",
        )

        assertTrue(partitionPageSource.contains("LocalVideoCardSharedElementSourceRoute provides partitionVideoSourceRoute"))
        // 分区页仍带着分区来源路由：先记启动选择，再以分区来源回调导航。
        assertTrue(partitionPageSource.contains("onPartitionVideoClick(video)"))
        assertFalse(partitionPageSource.contains("wrappedOnVideoClick("))
    }

    @Test
    fun homeCategoryPageProvidesMatchingSourceRouteForSharedElementsAndNavigation() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/feature/home/HomeCategoryPage.kt")
        val categoryPageSource = source
            .substringAfter("val sourceRoute = remember(category)")
            .substringBefore("// Loading Indicator at bottom")

        assertTrue(categoryPageSource.contains("LocalVideoCardSharedElementSourceRoute provides sourceRoute"))
        assertTrue(categoryPageSource.contains("sourceRoute = sourceRoute"))
        assertTrue(categoryPageSource.contains("HomeHeroCarousel("))
    }

    private fun loadSource(path: String): String {
        val normalizedPath = path.removePrefix("app/")
        val sourceFile = listOf(
            File(path),
            File(normalizedPath)
        ).firstOrNull { it.exists() }
        require(sourceFile != null) { "Cannot locate $path from ${File(".").absolutePath}" }
        return sourceFile.readText()
    }
}
