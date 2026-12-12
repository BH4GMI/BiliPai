package com.android.purebilibili.feature.partition

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import com.android.purebilibili.core.ui.AppSemanticIconFamily
import com.android.purebilibili.core.util.resolveReplaceRefreshPage
import com.android.purebilibili.data.model.response.BangumiType
import com.android.purebilibili.testutil.SourceTextAssertions
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PartitionScreenStructureTest {

    @Test
    fun `ranking tabs preserve category order and every season target`() {
        assertEquals(
            listOf("全站", "番剧", "国创", "动画", "音乐", "舞蹈", "游戏", "知识", "科技", "运动", "汽车",
                "美食", "动物", "鬼畜", "时尚", "娱乐", "影视", "记录", "电影", "剧集", "综艺"),
            partitionTabs.map { it.name },
        )
        assertEquals(listOf(1, 4, 3, 2, 5, 7), partitionTabs.mapNotNull { resolvePartitionBangumiType(it.id) })
        assertEquals(partitionTabs.size, partitionTabs.map { it.id }.distinct().size)
    }

    @Test
    fun `partition page uses side rail and feed list layout`() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/feature/partition/PartitionScreen.kt")

        assertTrue(source.contains("PartitionSideRail("))
        assertTrue(source.contains("PartitionVideoList("))
        assertTrue(source.contains("HomeStyleSingleColumnVideoCard("))
        assertTrue(source.contains("items = state.videos"))
        assertFalse(source.contains("state.videos.chunked(2)"))
        // 卡片布局（含封面比例）由 HomeStyleSingleColumnVideoCard 内部按统一常量决定，
        // 列表侧不再解析首页卡片样式；骨架与真实卡片共用同一封面比例常量。
        assertTrue(source.contains("mediaRowCoverAspectRatio = HORIZONTAL_VIDEO_CARD_COVER_ASPECT_RATIO"))
        assertTrue(source.contains("modifier = Modifier.fillMaxWidth()"))
        assertTrue(source.contains("SettingsManager.getHomeSettings(context)"))
        // UP 主标识沿用既有「卡片显示 UP 主标识」设置。
        assertTrue(source.contains(".getHomeUpBadgesVisible(context)"))
        assertTrue(source.contains("showUpBadge = showUpBadges"))
        assertTrue(source.contains("rememberAppChromeLiquidGlassEnabled("))
        assertFalse(source.contains("resolveSharedLiquidGlassChromeEnabled("))
        assertTrue(source.contains("BottomBarMatchedLiquidIndicator("))
        assertTrue(source.contains("DampedDragAnimation("))
        // 0.13 起拖动修饰符统一为 verticalModifier（同时承载拖动与点击）。
        assertTrue(source.contains("dampedDragAnimation.verticalModifier"))
        assertFalse(source.contains("rememberBottomBarMatchedLiquidChromeState("))
        assertTrue(source.contains("liquidGlassIndicatorEnabled = liquidGlassIndicatorEnabled"))
        // 页面 / 内容两层 chrome 回采改由 rememberChromeBackdropSource 提供，再合并成指示器衬底。
        assertTrue(source.contains("rememberChromeBackdropSource(drawContentToScreen = false)"))
        assertTrue(source.contains("val sampledPageBackdrop = wallpaperBackdrop ?: glassPageSource?.backdrop"))
        assertTrue(source.contains("val sampledContentBackdrop = glassContentSource?.backdrop"))
        assertTrue(source.contains("rememberCombinedBackdrop(sampledPageBackdrop, sampledContentBackdrop)"))
        assertTrue(source.contains(".bottomBarMatchedCaptureOverflow(captureSafeInset)"))
        assertTrue(source.contains("shouldUseBottomBarCombinedIndicatorBackdrop(liquidGlassPreset)"))
        assertTrue(source.contains("contentBackdrop = combinedBackdrop"))
        assertTrue(source.contains("backdrop = sampledPageBackdrop"))
        assertFalse(source.contains("forceUnselectedColor"))
        assertFalse(source.contains("partitionSideRailSweepSelection("))
        assertFalse(source.contains("PartitionVideoRow("))
        assertFalse(source.contains("videoTitleSharedElementKey("))
        assertTrue(source.contains("sourceRoute = sharedElementSourceRoute"))
        assertTrue(source.contains("LocalVideoCardSharedElementSourceRoute.current"))
        // 分区页列表改为拉取「分区榜单」：PUGV 走赛季榜单，其余按 rid 走排行榜。
        assertTrue(source.contains("PartitionRankingRepository.getSeasonRanking(seasonType)"))
        assertTrue(source.contains("VideoCatalogRepository.resolveRegionRankingRid(partition.id)"))
        assertTrue(source.contains("VideoRepository.getRankingVideos(rid = rid)"))
        assertTrue(source.contains("resolvePartitionBangumiType(partition.id)"))
        assertFalse(source.contains("onBangumiClick(bangumiType)"))
        assertTrue(source.contains("onPartitionSelected = viewModel::selectPartition"))
        assertTrue(source.contains("onBangumiSeasonClick(video.id)"))
        assertFalse(source.contains("LazyVerticalGrid("))
        assertTrue(source.contains("AdaptivePullToRefreshBox("))
        assertTrue(source.contains("onRefresh = viewModel::refresh"))
        assertTrue(source.contains("fun refresh()"))
        assertTrue(source.contains("resolveReplaceRefreshPage("))
    }

    @Test
    fun `partition refresh advances page to surface other videos`() {
        assertEquals(2, resolveReplaceRefreshPage(nextLoadPage = 2, hasMore = true))
        assertEquals(1, resolveReplaceRefreshPage(nextLoadPage = 5, hasMore = false))
        assertEquals(1, resolveReplaceRefreshPage(nextLoadPage = 0, hasMore = true))
    }

    @Test
    fun `side rail drag starts only from current indicator bounds`() {
        assertTrue(
            shouldStartPartitionSideRailIndicatorDrag(
                pointerY = 64f,
                indicatorTopPx = 60f,
                indicatorHeightPx = 48f
            )
        )
        assertFalse(
            shouldStartPartitionSideRailIndicatorDrag(
                pointerY = 40f,
                indicatorTopPx = 60f,
                indicatorHeightPx = 48f
            )
        )
        assertFalse(
            shouldStartPartitionSideRailIndicatorDrag(
                pointerY = 64f,
                indicatorTopPx = 60f,
                indicatorHeightPx = 0f
            )
        )
    }

    @Test
    fun `side rail indicator offset tracks lazy list scroll`() {
        assertTrue(
            resolvePartitionSideRailIndicatorOffsetPx(
                indicatorPosition = 10f,
                firstVisibleItemIndex = 8,
                firstVisibleItemScrollOffsetPx = 12,
                contentTopPaddingPx = 16f,
                itemSlotHeightPx = 52f
            ) == 108f
        )
    }

    @Test
    fun `side rail indicator uses the same horizontal padding as items`() {
        val ltrPadding = resolvePartitionSideRailIndicatorHorizontalPadding(
            contentPadding = PaddingValues(start = 16.dp, end = 4.dp),
            layoutDirection = LayoutDirection.Ltr
        )
        val rtlPadding = resolvePartitionSideRailIndicatorHorizontalPadding(
            contentPadding = PaddingValues(start = 16.dp, end = 4.dp),
            layoutDirection = LayoutDirection.Rtl
        )

        assertTrue(ltrPadding.start == 16.dp)
        assertTrue(ltrPadding.end == 4.dp)
        assertTrue(rtlPadding.start == 16.dp)
        assertTrue(rtlPadding.end == 4.dp)
    }

    @Test
    fun `side rail indicator uses layout offset without extra vertical drift`() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/feature/partition/PartitionScreen.kt")
        val indicatorSource = SourceTextAssertions.slice(
            source,
            "private fun PartitionSideRailMovingIndicator(",
            "private fun PartitionSideRailItem(",
        )

        assertTrue(indicatorSource.contains("indicatorOffsetPxProvider: () -> Float"))
        // 指示器通过 graphicsLayer 位移，且只叠加「条目/指示器高度差」的居中量，不再另加漂移。
        assertTrue(indicatorSource.contains("translationY = indicatorOffsetPxProvider() + centeringOffsetPx"))
        assertTrue(indicatorSource.contains("val centeringOffsetPx = ((itemHeightPx - indicatorHeightPx) / 2f).coerceAtLeast(0f)"))
        assertTrue(indicatorSource.contains("indicatorTranslationXPx = with(density) { horizontalPadding.start.toPx() }"))
        assertTrue(indicatorSource.contains("orientation = BottomBarLiquidOrientation.VERTICAL"))
        assertTrue(indicatorSource.contains("indicatorAlignment = Alignment.TopStart"))
        assertFalse(source.contains("centerLayerOnIndicatorY"))
        assertFalse(source.contains("translationY = panelOffsetPx"))
        assertFalse(source.contains("val panelOffsetPx"))
    }

    @Test
    fun `side rail drag highlight follows the indicator on the vertical axis`() {
        val highlight = resolvePartitionSideRailInteractiveHighlightPosition(
            railWidthPx = 80f,
            indicatorOffsetPx = 120f,
            itemHeightPx = 48f,
        )

        assertTrue(highlight.x == 40f)
        assertTrue(highlight.y == 144f)
    }

    @Test
    fun `side rail item color follows moving indicator position`() {
        assertTrue(resolvePartitionSideRailItemSelectionProgress(itemIndex = 3, indicatorPosition = 3f) == 1f)
        assertTrue(resolvePartitionSideRailItemSelectionProgress(itemIndex = 3, indicatorPosition = 3.5f) == 0.5f)
        assertTrue(resolvePartitionSideRailItemSelectionProgress(itemIndex = 3, indicatorPosition = 4.2f) == 0f)
    }

    @Test
    fun `pgc partitions map to bangumi page types`() {
        assertEquals(BangumiType.ANIME.value, resolvePartitionBangumiType(13))
        assertEquals(BangumiType.GUOCHUANG.value, resolvePartitionBangumiType(167))
        assertEquals(BangumiType.MOVIE.value, resolvePartitionBangumiType(23))
        assertEquals(BangumiType.TV_SHOW.value, resolvePartitionBangumiType(11))
        assertEquals(BangumiType.DOCUMENTARY.value, resolvePartitionBangumiType(177))
        assertNull(resolvePartitionBangumiType(3))
    }

    @Test
    fun `side rail label mode follows top tab display modes`() {
        assertTrue(shouldShowPartitionSideRailIcon(labelMode = 0))
        assertTrue(shouldShowPartitionSideRailText(labelMode = 0))
        assertTrue(shouldShowPartitionSideRailIcon(labelMode = 1))
        assertFalse(shouldShowPartitionSideRailText(labelMode = 1))
        assertFalse(shouldShowPartitionSideRailIcon(labelMode = 2))
        assertTrue(shouldShowPartitionSideRailText(labelMode = 2))
    }

    @Test
    fun `side rail icons follow the active top chrome icon family`() {
        assertSameVectorAsset(
            Icons.Outlined.SportsEsports,
            resolvePartitionSideRailIcon(4, AppSemanticIconFamily.MATERIAL, selected = false)
        )
        assertSameVectorAsset(
            Icons.Filled.SmartToy,
            resolvePartitionSideRailIcon(188, AppSemanticIconFamily.MATERIAL, selected = true)
        )
    }

    @Test
    fun `side rail item content is centered without manual left spacer`() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/feature/partition/PartitionScreen.kt")
        val itemSource = SourceTextAssertions.slice(
            source,
            "private fun PartitionSideRailItem(",
            "internal fun shouldStartPartitionSideRailIndicatorDrag(",
        )

        assertTrue(itemSource.contains("horizontalAlignment = Alignment.CenterHorizontally"))
        assertTrue(itemSource.contains("textAlign = TextAlign.Center"))
        assertFalse(itemSource.contains("Spacer(modifier = Modifier.width(14.dp))"))
    }

    @Test
    fun `partition video card obeys global shared transition switch`() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/feature/partition/PartitionScreen.kt")
        val listSource = SourceTextAssertions.slice(
            source,
            "private fun PartitionVideoList(",
            "internal fun PartitionSeasonRankCard(",
        )

        assertTrue(listSource.contains("val sharedTransitionEnabled = LocalSharedTransitionEnabled.current"))
        assertTrue(listSource.contains("transitionEnabled = sharedTransitionEnabled"))
        assertTrue(listSource.contains("HomeStyleSingleColumnVideoCard("))
        // 分区列表不再强制隐藏 UP 主标识，跟随既有「显示 UP 主标识」设置。
        assertTrue(listSource.contains("showUpBadge = showUpBadges"))
        assertTrue(listSource.contains(".getHomeUpBadgesVisible(context)"))
        assertFalse(listSource.contains("showUpBadge = false"))
        assertFalse(listSource.contains("spring(dampingRatio = 0.8f, stiffness = 200f)"))
        assertFalse(listSource.contains("transitionEnabled = true"))
    }

    @Test
    fun `video list push follows long press drag then can return to rest`() {
        assertTrue(
            resolvePartitionVideoListPushPx(
                pressProgress = 1f,
                dragOffsetPx = 0f,
                itemSlotHeightPx = 52f,
                maxPushPx = 20f
            ) == 20f
        )
        assertTrue(
            resolvePartitionVideoListPushPx(
                pressProgress = 0f,
                dragOffsetPx = 52f,
                itemSlotHeightPx = 52f,
                maxPushPx = 20f
            ) > 16f
        )
        assertTrue(
            resolvePartitionVideoListPushPx(
                pressProgress = 0f,
                dragOffsetPx = 0f,
                itemSlotHeightPx = 52f,
                maxPushPx = 20f
            ) == 0f
        )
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

    private fun assertSameVectorAsset(expected: ImageVector, actual: ImageVector) {
        assertEquals(expected.name, actual.name)
        assertEquals(expected.defaultWidth, actual.defaultWidth)
        assertEquals(expected.defaultHeight, actual.defaultHeight)
        assertEquals(expected.viewportWidth, actual.viewportWidth)
        assertEquals(expected.viewportHeight, actual.viewportHeight)
    }
}
