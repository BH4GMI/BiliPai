package com.android.purebilibili.feature.audio.screen

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ListenVideoLayoutPolicyTest {

    @Test
    fun `compact widths use single column library list`() {
        assertEquals(ListenVideoLayout.COMPACT_LIST, resolveListenVideoLayout(393))
        assertEquals(ListenVideoLayout.COMPACT_LIST, resolveListenVideoLayout(599))
    }

    @Test
    fun `wide widths use adaptive music grid`() {
        assertEquals(ListenVideoLayout.WIDE_GRID, resolveListenVideoLayout(600))
        assertEquals(ListenVideoLayout.WIDE_GRID, resolveListenVideoLayout(1_024))
    }

    @Test
    fun `section tabs reuse the home liquid indicator without local chrome`() {
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/audio/screen/ListenVideoScreen.kt"
        )

        assertTrue(source.contains("BottomBarLiquidSegmentedControl("))
        assertTrue(!source.contains("forceLiquidChrome"))
        assertTrue(source.contains("liquidGlassEffectsEnabled = true"))
        assertTrue(source.contains("AppChromeSizeTokens.BottomBarMatchedSegmentedControlHeightDp"))
        assertTrue(source.contains("rememberChromeBackdropSource()"))
        assertTrue(source.contains("miuixBackdrop = listenBackdrop"))
        assertTrue(source.contains(".then(listenBackdropSource.modifier)"))
        assertTrue(!source.contains("height = 52.dp"))
        assertTrue(!source.contains("indicatorHeight = 46.dp"))
        assertTrue(!source.contains("indicatorIdleSurfaceColorOverride"))
    }
}
