package com.android.purebilibili.feature.video.screen

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoContentSectionPerformanceStructureTest {

    @Test
    fun videoContentSection_usesDerivedStateForMotionBudgetAndCommentLiteMode() {
        val source = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/video/screen/VideoContentSection.kt"
        )

        assertTrue(source.contains("val isIntroListScrolling by remember"))
        assertTrue(source.contains("val isCommentListScrolling by remember"))
        assertTrue(source.contains("val videoDetailMotionBudget by remember"))
        assertTrue(source.contains("val lightweightCommentRendering by remember"))
        assertTrue(source.contains("isCommentListScrolling = isCommentListScrolling"))
    }

    @Test
    fun videoContentSection_commentLoadMore_isHoistedOutsideLazyItem() {
        val source = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/video/screen/VideoContentSection.kt"
        )
        val commentTabSource = SourceTextAssertions.slice(
            source,
            "internal fun VideoCommentTab(",
            "internal fun LandscapeCommentPanel(",
        )

        assertTrue(commentTabSource.contains("val shouldLoadMore by remember("))
        assertTrue(commentTabSource.contains("LaunchedEffect(shouldLoadMore, isRepliesRefreshing, repliesError, paginationPage)"))
        assertFalse(
            commentTabSource.contains(
                "item {\n                    val shouldLoadMore by remember("
            )
        )
    }

    @Test
    fun videoContentSection_collapsesIntroCommentTabBarWithInterruptibleNestedScroll() {
        val source = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/video/screen/VideoContentSection.kt"
        )

        // Real-time finger follow via NestedScrollConnection, not AnimatedVisibility snap.
        assertTrue(source.contains("reduceVideoContentTabBarCollapseOnPreScroll("))
        assertTrue(source.contains("reduceVideoContentTabBarCollapseOnPostScroll("))
        assertTrue(source.contains("nestedScroll(tabBarCollapseConnection)"))
        // 折叠高度委托给 remember 出来的 mutable float state（排序栏随滚动收缩）。
        assertTrue(source.contains("val commentHeaderCollapseState = remember(commentListState)"))
        assertTrue(source.contains("var commentHeaderCollapsePx by commentHeaderCollapseState"))
        assertTrue(source.contains("resolveVideoContentTabBarCollapseProgress("))
        assertTrue(source.contains("enabled = commentHeaderCollapseEnabled"))
        assertFalse(source.contains("visible = !collapseTabBarForCommentScroll"))
        // Sort filter bar lives in the top chrome beside the comment tab.
        // Essential comment controls stay available independently of tab collapse.
        val sharedHeader = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/video/ui/components/VideoCommentFloatingHeader.kt"
        )
        assertTrue(source.contains("VideoCommentFloatingHeader("))
        assertFalse(sharedHeader.contains("AnimatedVisibility"))
        assertFalse(sharedHeader.contains("listAtTop"))
        assertFalse(sharedHeader.contains("showNativeTitle"))
        assertTrue(source.contains("val commentListAtTop by remember(commentListState)"))
        // 折叠开关同时依赖浮层 header 与顶栏滚动隐藏两个设置，并随分页状态重算。
        assertTrue(
            source.contains(
                "val commentHeaderCollapseEnabled by remember(pagerState, showFloatingCommentHeader, tabBarScrollHideEnabled)"
            )
        )
        assertTrue(source.contains("showHeader = !showFloatingCommentHeader"))
        assertTrue(source.contains("showHeader = false"))
        assertTrue(source.contains("floatingHeaderContentPaddingPx = if (showFloatingCommentHeader) {"))
        assertTrue(source.contains("tabBarVisibleHeightPx() + commentHeaderVisibleHeightPx() * commentFraction"))
        assertTrue(source.contains(".videoContentHeight {"))
        assertTrue(source.contains("commentHeaderVisibleHeightPx"))
        assertFalse(source.contains("tabBarVisibleHeightPx() + commentHeaderHeightProvider() * commentFraction"))
        assertTrue(source.contains("CommentSortFilterBar("))
        assertTrue(sharedHeader.contains("liquidGlassEffectsEnabled = liquidGlassEnabled"))
        assertTrue(sharedHeader.contains("FlowRow("))
        assertTrue(sharedHeader.contains("Modifier.offset(y = (-nativeSortDockLiftDp).dp)"))
        assertFalse(source.contains("(!tabBarCollapseEnabled || commentListAtTop)"))
        assertTrue(source.contains("顶部标签与评论标题/排序共用同一张渐进模糊材质"))
        assertTrue(source.contains("resolveVideoContentCommentChromeHeightFraction("))
        assertFalse(source.contains("pagerState.currentPage == 1 || pagerState.isScrollInProgress"))
        assertTrue(source.contains("progressiveTopFadeEnabled"))
        assertTrue(source.contains(".topSolidProgressiveFade("))
        // 浮层 header 只在玻璃或沉浸式 chrome 开启时接管；普通模式仍由列表内标题承担。
        assertTrue(source.contains("val showFloatingCommentHeader = liquidGlassEnabled || immersiveVideoContentChromeEnabled"))
        assertTrue(source.contains("showDanmakuActions && shouldShowVideoContentTabBarDanmakuActions(selectedTabIndex)"))
    }

    private fun loadSource(path: String): String = SourceTextAssertions.read(path)
}
