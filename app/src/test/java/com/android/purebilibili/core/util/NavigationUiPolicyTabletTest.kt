package com.android.purebilibili.core.util

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavigationUiPolicyTabletTest {

    @Test
    fun sidebarKeptOnBookPostureBecauseHingeIsVerticalInScreenCenter() {
        // Book 姿态的铰链在屏幕中央竖直方向，侧栏在最左侧拇指区，不受折痕影响；
        // 只有 Tabletop（横向铰链横穿竖栏）才禁用侧栏。
        val windowSizeClass = WindowSizeClass(
            widthSizeClass = WindowWidthSizeClass.Expanded,
            heightSizeClass = WindowHeightSizeClass.Medium,
            widthDp = 900.dp,
            heightDp = 800.dp
        )
        assertTrue(
            shouldUseSidebarNavigationForLayout(
                windowSizeClass = windowSizeClass,
                tabletUseSidebar = true,
                foldPosture = AppFoldPosture.Book
            )
        )
    }

    @Test
    fun sidebarDisabledOnTabletopPosture() {
        val windowSizeClass = WindowSizeClass(
            widthSizeClass = WindowWidthSizeClass.Expanded,
            heightSizeClass = WindowHeightSizeClass.Medium,
            widthDp = 900.dp,
            heightDp = 800.dp
        )
        assertFalse(
            shouldUseSidebarNavigationForLayout(
                windowSizeClass = windowSizeClass,
                tabletUseSidebar = true,
                foldPosture = AppFoldPosture.Tabletop
            )
        )
    }

    @Test
    fun sidebarEnabledOnFlatWhenUserPrefers() {
        val windowSizeClass = WindowSizeClass(
            widthSizeClass = WindowWidthSizeClass.Expanded,
            heightSizeClass = WindowHeightSizeClass.Medium,
            widthDp = 900.dp,
            heightDp = 800.dp
        )
        assertTrue(
            shouldUseSidebarNavigationForLayout(
                windowSizeClass = windowSizeClass,
                tabletUseSidebar = true,
                foldPosture = AppFoldPosture.Flat
            )
        )
    }

    @Test
    fun expandedRailDisabledOnFoldPosture() {
        val windowSizeClass = WindowSizeClass(
            widthSizeClass = WindowWidthSizeClass.Large,
            heightSizeClass = WindowHeightSizeClass.Medium,
            widthDp = 1300.dp,
            heightDp = 800.dp
        )
        assertFalse(
            shouldUseExpandedNavigationRailForLayout(
                windowSizeClass = windowSizeClass,
                foldPosture = AppFoldPosture.Book
            )
        )
    }

    @Test
    fun expandedRailEnabledOnLargeFlat() {
        val windowSizeClass = WindowSizeClass(
            widthSizeClass = WindowWidthSizeClass.Large,
            heightSizeClass = WindowHeightSizeClass.Medium,
            widthDp = 1300.dp,
            heightDp = 800.dp
        )
        assertTrue(
            shouldUseExpandedNavigationRailForLayout(
                windowSizeClass = windowSizeClass,
                foldPosture = AppFoldPosture.Flat
            )
        )
    }
}
