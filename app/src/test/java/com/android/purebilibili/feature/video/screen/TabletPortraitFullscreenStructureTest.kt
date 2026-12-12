package com.android.purebilibili.feature.video.screen

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TabletPortraitFullscreenStructureTest {
    @Test
    fun `tablet players dispatch portrait fullscreen to the screen presentation state`() {
        val largeScreen = File(
            "src/main/java/com/android/purebilibili/feature/video/screen/LargeScreenVideoLayout.kt"
        ).readText()
        val foldable = File(
            "src/main/java/com/android/purebilibili/feature/video/screen/TabletVideoLayout.kt"
        ).readText()
        val screen = File(
            "src/main/java/com/android/purebilibili/feature/video/screen/VideoDetailScreenStateHolder.kt"
        ).readText()

        listOf(largeScreen, foldable).forEach { source ->
            assertTrue(source.contains("onPortraitFullscreen: () -> Unit"))
            assertTrue(source.contains("onPortraitFullscreen = onPortraitFullscreen"))
            assertFalse(source.contains("onPortraitFullscreen = { playerState.setPortraitFullscreen(true) }"))
        }
        // 每个竖屏全屏出口都必须经 enterPortraitFullscreen() 走 presentation state，
        // 而不是直接把 playerState 置为竖屏全屏。
        val dispatchSites = screen.split("onPortraitFullscreen =").drop(1)
        assertTrue(dispatchSites.size >= 2, "expected the phone/large-screen and tablet entries")
        dispatchSites.forEach { site ->
            assertTrue(
                site.take(400).contains("enterPortraitFullscreen()"),
                "every onPortraitFullscreen entry must dispatch through enterPortraitFullscreen()",
            )
        }
        assertFalse(screen.contains("playerState.setPortraitFullscreen(true)"))
    }
}
