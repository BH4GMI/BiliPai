package com.android.purebilibili.feature.home

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal data class HomeTopSearchRowMetrics(
    val height: Dp,
    val tabsSpacing: Dp,
)

/** Resolve reserved search-row space from the same visibility rules used by HomeHeader. */
internal fun resolveHomeTopSearchRowMetrics(
    configuredHeight: Dp,
    configuredTabsSpacing: Dp,
    bottomBarSearchEnabled: Boolean,
    hideTopTabs: Boolean,
    keepTopSearch: Boolean = false,
): HomeTopSearchRowMetrics {
    // Hiding the search pill must not remove avatar/settings when there is no tab row
    // to host them. Both native and glass chrome reserve the same controls-only row.
    val searchLivesInTopChrome = !bottomBarSearchEnabled || keepTopSearch
    return if (searchLivesInTopChrome) {
        HomeTopSearchRowMetrics(configuredHeight, configuredTabsSpacing)
    } else if (hideTopTabs) {
        HomeTopSearchRowMetrics(configuredHeight, 0.dp)
    } else {
        HomeTopSearchRowMetrics(0.dp, 0.dp)
    }
}

/** 首页与顶栏共用实际搜索行的收起距离，隐藏分类或迁移到底栏后不预留不存在的间距。 */
internal fun resolveHomeTopSearchScrollDistance(
    searchBarHeight: Dp,
    searchToTabsSpacing: Dp,
    extraSpacing: Dp,
    hideTopTabs: Boolean,
): Dp = if (searchBarHeight > 0.dp) {
    searchBarHeight + (if (hideTopTabs) 0.dp else searchToTabsSpacing) + extraSpacing
} else {
    0.dp
}

/**
 * 搜索行 1:1 收放距离：只统计真正消失的高度（搜索行 + 与标签行的间距）。
 *
 * 收起距离必须与实际消失的顶栏高度一致，否则滚动位移与收起高度不成正比，
 * 会在展开/收起的末端留下手指已移动、顶栏却不再变化的死区。
 */
internal fun resolveHomeTopSearchRevealDistance(
    searchBarHeight: Dp,
    searchToTabsSpacing: Dp,
    hideTopTabs: Boolean,
): Dp = if (searchBarHeight > 0.dp) {
    searchBarHeight + (if (hideTopTabs) 0.dp else searchToTabsSpacing)
} else {
    0.dp
}
