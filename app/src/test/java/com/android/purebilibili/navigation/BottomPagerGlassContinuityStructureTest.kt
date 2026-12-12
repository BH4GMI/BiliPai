package com.android.purebilibili.navigation

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 底栏 chrome（含液态玻璃预算与指示器跟随）已从 AppNavigation.kt 抽到
 * AppNavigationBottomChrome.kt；断言直接读该文件，不再依赖调用点的行内片段。
 */
class BottomPagerGlassContinuityStructureTest {
    private fun bottomChromeSource(): String = SourceTextAssertions.read(
        "app/src/main/java/com/android/purebilibili/navigation/AppNavigationBottomChrome.kt",
    )

    @Test
    fun bottomBar_keepsLiquidGlassMountedDuringPageSwitch() {
        val source = bottomChromeSource()

        assertTrue(source.contains("forceLowBlurBudget = false"))
        assertFalse(
            source.contains(
                "forceLowBlurBudget = bottomPagerRenderBudget.forceLowBlurBudget"
            )
        )
    }

    @Test
    fun bottomBarIndicator_followsPagerPositionDuringUserDrag() {
        val source = bottomChromeSource()

        assertTrue(
            source.contains(
                "mainBottomPagerState.indicatorPositionProvider"
            )
        )
        assertTrue(
            source.contains(
                "mainBottomPagerState.scrollInProgressProvider"
            )
        )
        assertFalse(source.contains("bottomPagerState.currentPageOffsetFraction"))
    }
}
