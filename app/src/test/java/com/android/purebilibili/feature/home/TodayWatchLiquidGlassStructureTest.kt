package com.android.purebilibili.feature.home

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertTrue

class TodayWatchLiquidGlassStructureTest {

    @Test
    fun `today watch mode control reuses compact bottom-bar liquid glass`() {
        val source = SourceTextAssertions.read(HOME_CATEGORY_PAGE)
        val modeControl = SourceTextAssertions.slice(
            source,
            "private fun TodayWatchModeSegmentedControl(",
            "@OptIn(ExperimentalLayoutApi::class)",
        )

        assertTrue(modeControl.contains("BottomBarLiquidSegmentedControl("))
        assertTrue(modeControl.contains("AppChromeSizeTokens.BottomBarMatchedSegmentedControlHeightDp"))
        assertTrue(modeControl.contains("AppChromeSizeTokens.BottomBarMatchedSegmentedIndicatorHeightDp"))
        assertTrue(modeControl.contains("tapPressRefractionEnabled = true"))
        assertTrue(modeControl.contains("liquidGlassEffectsEnabled = true"))
        assertTrue(modeControl.contains("miuixBackdrop = miuixBackdrop"))
    }

    @Test
    fun `today watch card samples queue content from a sibling backdrop`() {
        val source = SourceTextAssertions.read(HOME_CATEGORY_PAGE)
        val card = SourceTextAssertions.slice(
            source,
            "private fun TodayWatchPlanCard(",
            "@Composable\nprivate fun WaterfallReveal(",
        )

        assertTrue(card.contains("val todayWatchBackdropSource = com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource()"))
        assertTrue(card.contains("val todayWatchBackdrop = todayWatchBackdropSource.backdrop"))
        assertTrue(card.contains("miuixBackdrop = todayWatchBackdrop"))
        assertTrue(card.contains(".then(todayWatchBackdropSource.modifier)"))
    }

    @Test
    fun `plugin settings mode control matches compact bottom-bar liquid glass`() {
        val source = SourceTextAssertions.read(TODAY_WATCH_PLUGIN)

        assertTrue(source.contains("BottomBarLiquidSegmentedControl("))
        assertTrue(source.contains("AppChromeSizeTokens.BottomBarMatchedSegmentedControlHeightDp"))
        assertTrue(source.contains("tapPressRefractionEnabled = true"))
        assertTrue(source.contains("miuixBackdrop = miuixBackdrop"))
        assertTrue(source.contains("val settingsBackdropSource = com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource()"))
        assertTrue(source.contains("val settingsBackdrop = settingsBackdropSource.backdrop"))
        assertTrue(source.contains(".then(settingsBackdropSource.modifier)"))
    }

    private companion object {
        const val HOME_CATEGORY_PAGE =
            "app/src/main/java/com/android/purebilibili/feature/home/HomeCategoryPage.kt"
        const val TODAY_WATCH_PLUGIN =
            "app/src/main/java/com/android/purebilibili/feature/plugin/TodayWatchPlugin.kt"
    }
}
