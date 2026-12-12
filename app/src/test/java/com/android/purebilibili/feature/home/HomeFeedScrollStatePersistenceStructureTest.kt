package com.android.purebilibili.feature.home

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeFeedScrollStatePersistenceStructureTest {

    @Test
    fun `avatar preference does not change card bounds during predictive return`() {
        val screenSource = SourceTextAssertions.read(HOME_SCREEN)
        val pageSource = SourceTextAssertions.read(HOME_CATEGORY_PAGE)
        val storySource = SourceTextAssertions.read(STORY_CARD)
        val standardCardSource = SourceTextAssertions.read(VIDEO_CARD)

        assertTrue(screenSource.contains("var settledShowHomeUpAvatars by rememberSaveable"))
        assertTrue(screenSource.contains("isReturnGestureInProgressProvider()"))
        // 数据更新许可排除「从视频详情返回」，头像行另由落位手势门控，
        // 两者共同保证预测返回期间作者行高度不变。
        SourceTextAssertions.assertContains(
            screenSource,
            "val homeFeedUpdatesAllowed = homeNavigationReady && !isReturningFromVideoDetail && !deferHomeHeavyWork",
        )
        SourceTextAssertions.assertContains(
            screenSource,
            "if (homeFeedWorkAllowed && !videoCardReturnGestureInProgress) { " +
                "settledShowHomeUpAvatars = homeSettings.showHomeUpAvatars }",
        )
        assertFalse(screenSource.contains("!videoCardReturnGestureInProgress && !isReturningFromVideoDetail"))
        assertTrue(screenSource.contains("showUpAvatars = settledShowHomeUpAvatars"))

        // 关闭后不创建头像节点，也不创建兜底头像节点；Row 的 spacedBy 只作用于实际子项。
        assertTrue(pageSource.contains("if (showUpAvatars && video.owner.face.isNotBlank())"))
        assertFalse(pageSource.contains("} else if (showUpAvatars) {"))
        // 故事卡未显式传入开关时回退到全局头像可见性。
        assertTrue(
            storySource.contains(
                "leadingContent = if ((showUpAvatar ?: " +
                    "com.android.purebilibili.core.ui.LocalUpBadgeVisibility.current.showAvatars) && " +
                    "video.owner.face.isNotEmpty())",
            ),
        )
        assertTrue(standardCardSource.contains("leadingContent = if (showUpAvatar && video.owner.face.isNotEmpty())"))
    }

    @Test
    fun `home skin atmosphere is fixed in header instead of pager backdrop`() {
        val source = SourceTextAssertions.read(HOME_SCREEN)
        val headerCallSource = SourceTextAssertions.slice(
            source,
            "HomeHeader(",
            "HomeSleepReminderHost(",
        )

        assertTrue(source.contains("val uiSkinState by rememberUiSkinState(context)"))
        assertTrue(source.contains("val homeUiSkinDecoration = rememberHomeUiSkinDecoration(uiSkinState)"))
        assertTrue(headerCallSource.contains("uiSkinDecoration = homeUiSkinDecoration"))
        assertFalse(source.contains("import com.android.purebilibili.feature.home.components.HomeSkinAtmosphere"))
        assertFalse(source.contains("HomeSkinAtmosphere(\n                        decoration = homeUiSkinDecoration"))
    }

    @Test
    fun `home feed does not misuse drawer or profile skin backgrounds`() {
        val screenSource = SourceTextAssertions.read(HOME_SCREEN)
        val pageSource = SourceTextAssertions.read(HOME_CATEGORY_PAGE)
        val pageCallSource = SourceTextAssertions.slice(
            screenSource,
            "HomeCategoryPageContent(",
            "firstGridItemModifier =",
        )
        val pageFunctionSource = SourceTextAssertions.slice(
            pageSource,
            "internal fun HomeCategoryPageContent(",
            "@Composable\ninternal fun PopularSubCategorySegmentedControl",
        )
        assertFalse(pageCallSource.contains("uiSkinDecoration = homeUiSkinDecoration"))
        assertFalse(pageFunctionSource.contains("uiSkinDecoration: HomeUiSkinDecoration? = null"))
        assertFalse(pageSource.contains("resolveHomeFeedSkinAtmosphereImagePath"))
        assertFalse(pageSource.contains("sideBackgroundImagePath"))
        assertFalse(pageSource.contains("profileBackgroundImagePath"))
    }

    @Test
    fun `home pager page refresh uses page category instead of stale current state`() {
        val source = SourceTextAssertions.read(HOME_SCREEN)
        val refreshPageSource = SourceTextAssertions.slice(
            source,
            "val refreshPage: () -> Unit = {",
            "HomeFeedPullToRefreshBox(",
        )

        assertTrue(source.contains("onRefresh = refreshPage"))
        assertTrue(refreshPageSource.contains("viewModel.refresh(category, popularSubCategory)"))
        assertTrue(refreshPageSource.contains("recoverHomeInteractionGates()"))
        assertFalse(refreshPageSource.contains("viewModel.refresh()"))
        assertFalse(refreshPageSource.contains("if (category == HomeCategory.FOLLOW)"))
    }

    @Test
    fun `home feed samples scroll state without observing every scroll transition`() {
        val source = SourceTextAssertions.read(HOME_CATEGORY_PAGE)
        val pageFunctionSource = SourceTextAssertions.slice(
            source,
            "internal fun HomeCategoryPageContent(",
            "@Composable\ninternal fun PopularSubCategorySegmentedControl",
        )

        // 滚动位置以普通 lambda 提供者采样（索引 + 偏移），
        // 只替换派生 State，避免每次滚动 transition 都触发整页组合失效。
        SourceTextAssertions.assertContains(
            pageFunctionSource,
            "val homeScrollTickProvider = remember(gridState) { " +
                "{ (gridState.firstVisibleItemIndex shl 16) + gridState.firstVisibleItemScrollOffset } }",
        )
        SourceTextAssertions.assertContains(
            pageFunctionSource,
            "LocalHomeScrollTickProvider provides homeScrollTickProvider",
        )
        assertFalse(pageFunctionSource.contains("Snapshot.withoutReadObservation"))
    }

    @Test
    fun `home pager frame state is read inside isolated motion layer`() {
        val source = SourceTextAssertions.read(TOP_BAR)
        val tabsSource = SourceTextAssertions.slice(
            source,
            "private fun LightweightHomeTopTabs(",
            "internal enum class TopTabLiquidColorMode",
        )
        val motionSource = tabsSource.substringAfter("HomeTopTabMotionLayer {")

        assertTrue(
            tabsSource.contains(
                "val currentPositionProvider = remember(pagerState, selectedIndex, glassTapTarget, " +
                    "isLiquidGlassEnabled, glassTapMotion)",
            ),
        )
        assertTrue(tabsSource.contains("val pagerScrollingProvider = remember(pagerState)"))
        assertTrue(motionSource.contains("val pagerIsScrolling = pagerScrollingProvider()"))
        assertTrue(
            SourceTextAssertions.compact(motionSource)
                .contains("remember(currentPositionProvider) { derivedStateOf { currentPositionProvider() } }"),
        )
    }

    private companion object {
        const val HOME_SCREEN = "app/src/main/java/com/android/purebilibili/feature/home/HomeScreen.kt"
        const val HOME_CATEGORY_PAGE =
            "app/src/main/java/com/android/purebilibili/feature/home/HomeCategoryPage.kt"
        const val STORY_CARD =
            "app/src/main/java/com/android/purebilibili/feature/home/components/cards/StoryVideoCard.kt"
        const val VIDEO_CARD =
            "app/src/main/java/com/android/purebilibili/feature/home/components/cards/VideoCard.kt"
        const val TOP_BAR = "app/src/main/java/com/android/purebilibili/feature/home/components/TopBar.kt"
    }
}
