package com.android.purebilibili.feature.home.components

import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProgressiveTopChromePolicyTest {
    @Test
    fun opaqueBackgroundProtectsChromeWithoutAnActiveBlur() {
        assertTrue(shouldUseOpaqueTopChromeBackground(false, false))
        assertFalse(shouldUseOpaqueTopChromeBackground(true, false))
        assertFalse(shouldUseOpaqueTopChromeBackground(false, true))
        assertFalse(shouldUseOpaqueTopChromeBackground(true, true))
        assertFalse(shouldUseOpaqueTopChromeBackground(false, false, liquidGlassActive = true))

        val source = loadSource("feature/home/components/ProgressiveTopChrome.kt")
        assertTrue(source.contains("MaterialTheme.colorScheme.background.copy(alpha = 1f)"))
        assertTrue(source.contains(".then(modifier)"))
    }

    @Test
    fun sharedProgressiveBlurUsesTheSoftTopEdgePreset() {
        assertEquals(10f, BILIPAI_PROGRESSIVE_TOP_BLUR_RADIUS_DP)
        assertEquals(0f, BILIPAI_PROGRESSIVE_TOP_BLUR_START_FRACTION)
        assertEquals(1.25f, BILIPAI_PROGRESSIVE_TOP_BLUR_FALLOFF_CURVE)
        assertEquals(0f, BILIPAI_PROGRESSIVE_TOP_BLUR_DEFAULT_GRADIENT.startFraction)
        assertEquals(1.25f, BILIPAI_PROGRESSIVE_TOP_BLUR_DEFAULT_GRADIENT.curve)
        val source = loadSource("feature/home/components/ProgressiveTopChrome.kt")
        assertTrue(source.contains("gradient = ProgressiveBlur.Top"))
        assertTrue(source.contains("bottomStart = 28.dp"))
        assertTrue(source.contains("bottomEnd = 28.dp"))
    }

    @Test
    fun progressiveBlurRequiresEnabledBackdropAndAndroid13() {
        assertTrue(shouldUseBiliPaiProgressiveTopBlur(true, true, sdkInt = 33))
        assertFalse(shouldUseBiliPaiProgressiveTopBlur(false, true, sdkInt = 33))
        assertFalse(shouldUseBiliPaiProgressiveTopBlur(true, false, sdkInt = 33))
        assertFalse(shouldUseBiliPaiProgressiveTopBlur(true, true, sdkInt = 32))
    }

    @Test
    fun progressiveBlurDoesNotNeedSamplingWithoutAValidRadius() {
        for (radius in listOf(0f, -1f, 0.001f, Float.NaN, Float.POSITIVE_INFINITY)) {
            assertFalse(
                shouldUseBiliPaiProgressiveTopBlur(true, true, sdkInt = 33, blurRadiusDp = radius),
                "Invalid radius must not request a backdrop: $radius",
            )
        }
        assertTrue(shouldUseBiliPaiProgressiveTopBlur(true, true, sdkInt = 33, blurRadiusDp = 0.01f))
        assertTrue(shouldUseBiliPaiProgressiveTopBlur(true, true, sdkInt = 33, blurRadiusDp = 40f))
    }

    @Test
    fun progressiveBlurExtendsBelowTheTopDock() {
        assertEquals(20.dp, resolveProgressiveTopBlurBottomExtension(true, 0f))
        assertEquals(41.dp, resolveProgressiveTopBlurBottomExtension(true, 0.75f))
        assertEquals(48.dp, resolveProgressiveTopBlurBottomExtension(true, 1f))
        assertEquals(0.dp, resolveProgressiveTopBlurBottomExtension(false, 1f))
    }

    @Test
    fun homeDynamicAndCommonListReuseTheSharedProgressiveTopBlur() {
        val homeHeader = loadSource("feature/home/components/HomeHeader.kt")
        val dynamicTopBar = loadSource("feature/dynamic/components/DynamicTopBar.kt")
        val commonList = loadSource("feature/list/CommonListScreen.kt")

        assertTrue(homeHeader.contains("Modifier.biliPaiProgressiveTopBlur("))
        // R16：首页顶栏改为单层实色底，不再向共享顶栏请求渐进模糊/渐隐。
        assertFalse(homeHeader.contains("useProgressiveTopBlur = true"))
        assertFalse(homeHeader.contains("useProgressiveTopFade = true"))
        assertTrue(homeHeader.contains("homeTopChromeSurface("))
        assertTrue(dynamicTopBar.contains("BiliPaiImmersiveTopBar("))
        assertTrue(dynamicTopBar.contains("enabled = isProgressiveBlurActive"))
        assertTrue(dynamicTopBar.contains("fadeEnabled = isProgressiveFadeActive"))
        assertTrue(commonList.contains("BiliPaiImmersiveTopBar("))
        assertTrue(commonList.contains("enabled = isProgressiveTopBlurEnabled && !isHeaderBlurEnabled"))
        val bangumiHub = loadSource("feature/bangumi/BangumiScreen.kt")
        val bangumiDetail = loadSource("feature/bangumi/BangumiDetailScreen.kt")
        val bangumiReview = loadSource("feature/bangumi/BangumiReviewScreen.kt")
        // 0.13：番剧首页改用共享 AppScaffold + BiliPaiImmersiveTopBar，由 chromeSource 注入采样层；
        // listTopPadding 仍是 chrome 激活时让位、否则回到 contentPadding 的同一套内边距契约。
        assertTrue(bangumiHub.contains("import com.android.purebilibili.core.ui.AppScaffold"))
        assertTrue(bangumiHub.contains("val listTopPadding = contentPadding.calculateTopPadding()"))
        assertTrue(bangumiHub.contains("listTopPadding = if (chromeActive) listTopPadding else 0.dp"))
        assertTrue(bangumiDetail.contains("ImmersiveAppScaffold as AppScaffold"))
        assertTrue(bangumiReview.contains("ImmersiveAppScaffold as AppScaffold"))
        val profile = loadSource("feature/profile/ProfileScreen.kt")
        val favoriteCategory = loadSource("feature/list/FavoriteCategoryScreen.kt")
        assertTrue(profile.contains("BiliPaiImmersiveTopBar("))
        assertTrue(profile.contains("rememberProfileProgressiveTopChrome()"))
        assertTrue(commonList.contains("captureScrollableContent = progressiveHeaderRequested"))
        assertTrue(favoriteCategory.contains("topPadding = headerInset"))
        val space = loadSource("feature/space/SpaceScreen.kt")
        val settingsTablet = loadSource("feature/settings/screen/SettingsTabletShell.kt")
        assertTrue(space.contains("BiliPaiImmersiveTopBar("))
        assertTrue(space.contains("spaceChromeSource?.modifier"))
        assertTrue(space.contains("globalWallpaperAwareBackground(MaterialTheme.colorScheme.surface)"))
        assertTrue(space.contains("top = chromeTopInset"))
        assertFalse(space.contains("onPinnedChromeHeightChanged"))
        assertFalse(space.contains("val tabPinned = gridState.firstVisibleItemIndex > 0"))
        assertTrue(profile.contains("captureBackground()"))
        assertTrue(profile.contains("profileProgressiveBackdrop(progressiveTopChrome)"))
        assertTrue(profile.contains("globalWallpaperAwareBackground(MaterialTheme.colorScheme.surface)"))
        assertTrue(bangumiHub.contains("BiliPaiImmersiveTopBar("))
        assertTrue(bangumiHub.contains(".then(chromeSource?.modifier ?: Modifier)"))
        assertTrue(bangumiHub.contains("globalWallpaperAwareBackground(MaterialTheme.colorScheme.background)"))
        assertTrue(bangumiHub.contains("showFollowStatusTabs = false"))
        assertTrue(settingsTablet.contains("BiliPaiImmersiveTopBar("))
    }

    @Test
    fun independentVideoActivityProvidesGlobalFadeAndCardEffectSettings() {
        val videoActivity = loadSource("feature/video/VideoActivity.kt")

        assertTrue(videoActivity.contains("SettingsManager.getAppThemeConfig(this@VideoActivity)"))
        assertTrue(videoActivity.contains("ProvideAppThemeConfig(config = appThemeConfig)"))
        assertTrue(videoActivity.contains("getHomeCardDynamicTintEnabled(this@VideoActivity)"))
        assertTrue(videoActivity.contains("LocalHomeCardDynamicTintEnabled provides"))
    }

    @Test
    fun progressiveBlurContainersIncludeTheStatusBarBand() {
        val homeHeader = loadSource("feature/home/components/HomeHeader.kt")
        val dynamicTopBar = loadSource("feature/dynamic/components/DynamicTopBar.kt")
        val commonList = loadSource("feature/list/CommonListScreen.kt")

        // R16：首页顶栏为实色单层，不再把顶栏 dock 纳入渐进模糊容器。
        assertFalse(homeHeader.contains("floatingTabBackdropOverlap + progressiveBlurBottomExtension"))
        assertFalse(homeHeader.contains("floatingDockBlurEnabled = isHeaderBlurEnabled"))
        assertFalse(homeHeader.contains("floatingDockContainerVisible = !isHeaderBlurEnabled"))
        // 其余页面仍由共享沉浸顶栏把状态栏带计入模糊容器。
        assertTrue(dynamicTopBar.contains("Spacer(modifier = Modifier.height(statusBarHeight))"))
        assertTrue(commonList.contains(".then(topBarBackgroundModifier)"))
    }

    @Test
    fun includedTabRowDoesNotLeaveProgressiveBlurExtensionBelowDock() {
        assertFalse(
            shouldExtendProgressiveTopBlurBelowTabs(
                progressiveBlurEnabled = true,
                tabRowIncludedInBlur = true,
            )
        )
        assertTrue(
            shouldExtendProgressiveTopBlurBelowTabs(
                progressiveBlurEnabled = true,
                tabRowIncludedInBlur = false,
            )
        )
    }

    @Test
    fun immersiveLayerExtendsItsDrawingWithoutIncreasingHeaderLayoutHeight() {
        val source = loadSource("feature/home/components/ProgressiveTopChrome.kt")
        assertTrue(source.contains(".matchParentSize()"))
        assertTrue(source.contains("minHeight = constraints.minHeight + extension"))
        assertTrue(source.contains("LocalImmersiveTopChromeActive provides"))
        assertTrue(source.contains("(active || headerBlurActive)"))
    }

    @Test
    fun searchAndWatchLaterCaptureScrollableContentInsteadOfAnEmptyHeader() {
        val search = loadSource("feature/search/SearchScreen.kt")
        val watchLater = loadSource("feature/watchlater/WatchLaterScreen.kt")
        assertTrue(search.contains("if (!state.showResults)"))
        // 搜索页沿用共享沉浸顶栏（渐进模糊/渐隐由同一入口统一驱动）。
        assertTrue(search.contains("BiliPaiImmersiveTopBar("))
        assertTrue(search.contains("enabled = immersiveSearchChrome"))
        assertTrue(search.contains("iconSurfaceColor = if (immersiveSearchChrome || searchFadeActive) Color.Transparent"))
        assertTrue(search.contains("searchTopBarHeaderColor"))
        assertTrue(watchLater.contains("watchLaterChromeSource?.modifier"))
        assertTrue(watchLater.contains("globalWallpaperAwareBackground(AppSurfaceTokens.groupedListContainer())"))
        assertFalse(watchLater.contains(".matchParentSize()"))
        val immersiveScaffold = loadSource("core/ui/ImmersiveAppScaffold.kt")
        assertTrue(immersiveScaffold.contains(".globalWallpaperAwareBackground(containerColor)"))
        val topicDetail = loadSource("feature/search/TopicDetailScreen.kt")
        val topicBackdropIndex = topicDetail.indexOf(".then(topicBackdropSource?.modifier ?: Modifier)")
        val topicFillIndex = topicDetail.indexOf(".globalWallpaperAwareBackground()")
        assertTrue(topicBackdropIndex >= 0)
        // 采样层先挂在内容上，再铺主题底色：底色是被采样内容的一部分，不会盖在采样之上。
        assertTrue(topicFillIndex > topicBackdropIndex)
    }

    private fun loadSource(relativePath: String): String {
        return listOf(
            File("app/src/main/java/com/android/purebilibili/$relativePath"),
            File("src/main/java/com/android/purebilibili/$relativePath"),
        ).first { it.exists() }.readText()
    }
}
