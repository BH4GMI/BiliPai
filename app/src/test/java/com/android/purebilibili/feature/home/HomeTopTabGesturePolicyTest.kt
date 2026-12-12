package com.android.purebilibili.feature.home

import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeTopTabGesturePolicyTest {

    @Test
    fun topTabDragUsesSharedHorizontalDominanceGuard() {
        val source = listOf(
            File("app/src/main/java/com/android/purebilibili/feature/home/components/TopBar.kt"),
            File("src/main/java/com/android/purebilibili/feature/home/components/TopBar.kt"),
        ).first { it.exists() }.readText()

        // 顶栏指示器改由 Orientation.Horizontal 的 draggable 独占横滑起手；
        // 手势仲裁由 Compose 的 draggable 方向锁完成，不再复用列表侧的 shouldEngageHorizontalDrag。
        assertTrue(
            source.contains("Modifier.draggable("),
            "顶栏指示器必须使用方向锁定的 draggable 承担横滑起手判定",
        )
        assertTrue(
            source.contains("orientation = Orientation.Horizontal"),
            "顶栏指示器 draggable 必须锁定横向，避免抢走首页纵向滚动",
        )
        assertTrue(source.contains("resolveScrollableTabIndicatorFollowDeltaPx("))
        assertTrue(source.contains("listState.dispatchRawDelta("))
    }

    @Test
    fun dragDown_collapsesExpandedTabs() {
        assertEquals(
            HomeTopTabGestureAction.COLLAPSE,
            resolveHomeTopTabGestureAction(
                dragDeltaPx = 60f,
                isCollapsed = false,
                thresholdPx = 40f
            )
        )
    }

    @Test
    fun dragUp_expandsCollapsedTabs() {
        assertEquals(
            HomeTopTabGestureAction.EXPAND,
            resolveHomeTopTabGestureAction(
                dragDeltaPx = -60f,
                isCollapsed = true,
                thresholdPx = 40f
            )
        )
    }

    @Test
    fun smallDrag_keepsCurrentState() {
        assertEquals(
            HomeTopTabGestureAction.NONE,
            resolveHomeTopTabGestureAction(
                dragDeltaPx = 16f,
                isCollapsed = false,
                thresholdPx = 40f
            )
        )
    }

    @Test
    fun collapsedTabs_useSlimHandleHeight() {
        assertEquals(
            12.dp,
            resolveHomeTopTabPresentationHeight(
                expandedHeight = 48.dp,
                isCollapsed = true
            )
        )
    }

    @Test
    fun autoCollapsedTabs_canHideCompletelyWithoutHandle() {
        assertEquals(
            0.dp,
            resolveHomeTopTabPresentationHeight(
                expandedHeight = 48.dp,
                isCollapsed = true,
                collapsedHandleHeight = 0.dp
            )
        )
    }

    @Test
    fun headerOffsetBelowThreshold_autoCollapsesTabs() {
        assertTrue(
            resolveHomeTopTabsAutoCollapsed(
                currentHeaderOffsetPx = -1f,
                isTopTabAutoCollapseEnabled = true
            )
        )
        assertFalse(
            resolveHomeTopTabsAutoCollapsed(
                currentHeaderOffsetPx = 0f,
                isTopTabAutoCollapseEnabled = true
            )
        )
    }

    @Test
    fun reverseScroll_expandsTabsImmediatelyEvenWhenSearchIsStillCollapsed() {
        assertFalse(
            reduceHomeTopTabsAutoCollapseState(
                isCollapsed = true,
                scrollDeltaY = 8f,
                isTopTabAutoCollapseEnabled = true,
            )
        )
    }

    @Test
    fun forwardScroll_collapsesTabs() {
        assertTrue(
            reduceHomeTopTabsAutoCollapseState(
                isCollapsed = false,
                scrollDeltaY = -8f,
                isTopTabAutoCollapseEnabled = true,
            )
        )
    }
}
