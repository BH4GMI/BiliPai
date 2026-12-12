package com.android.purebilibili.feature.list

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class CommonListHistoryUpNavigationStructureTest {

    @Test
    fun `video card exposes optional up click callback`() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/feature/home/components/cards/VideoCard.kt")

        assertTrue(source.contains("onUpClick: ((Long) -> Unit)? = null"))
    }

    @Test
    fun `common list passes optional up click callback into video cards`() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/feature/list/CommonListScreen.kt")

        assertTrue(source.contains("onUpClick: ((Long) -> Unit)? = null"))
        assertTrue(source.contains("onUpClick = onUpClick"))
    }

    @Test
    fun `history route connects up click to space screen`() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt")

        assertTrue(source.contains("onUpClick = { mid -> pushNavigation3Target(BiliPaiNavKey.Space(mid)) }"))
    }

    @Test
    fun `favorite and season series routes connect up click to space screen`() {
        val navigationSource = loadSource("app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt")
        val listSource = loadSource("app/src/main/java/com/android/purebilibili/feature/list/CommonListScreen.kt")

        val favoriteBranch = com.android.purebilibili.testutil.SourceTextAssertions.slice(
            navigationSource,
            "BiliPaiNavEntryContentRole.FAVORITE",
            "BiliPaiNavEntryContentRole.LIKED_VIDEOS",
        )
        val seasonBranch = com.android.purebilibili.testutil.SourceTextAssertions.slice(
            navigationSource,
            "BiliPaiNavEntryContentRole.SEASON_SERIES_DETAIL",
            "BiliPaiNavEntryContentRole.BANGUMI",
        )

        // 角色分支只负责委派给各自的渲染函数，UP 主回调在渲染函数内接线。
        assertTrue(favoriteBranch.contains("RenderFavoriteEntryContent("))
        assertTrue(seasonBranch.contains("RenderSeasonSeriesDetailEntryContent("))

        val favoriteRender = com.android.purebilibili.testutil.SourceTextAssertions.slice(
            navigationSource,
            "fun RenderFavoriteEntryContent(",
            "fun RenderLikedVideosEntryContent(",
        )
        val seasonRender = com.android.purebilibili.testutil.SourceTextAssertions.slice(
            navigationSource,
            "fun RenderSeasonSeriesDetailEntryContent(",
            "fun RenderNativeMusicEntryContent(",
        )

        assertTrue(favoriteRender.contains("onUpClick = { mid ->"))
        assertTrue(favoriteRender.contains("BiliPaiNavKey.Space(mid)"))
        assertTrue(seasonRender.contains("onUpClick = { mid ->"))
        assertTrue(seasonRender.contains("BiliPaiNavKey.Space(mid)"))
        assertTrue(listSource.contains("onUpClick = if (!isHistoryBatchMode)"))
    }

    private fun loadSource(path: String): String {
        val candidates = listOf(
            File(path),
            File("../$path")
        )
        return candidates.first { it.exists() }.readText()
    }
}
