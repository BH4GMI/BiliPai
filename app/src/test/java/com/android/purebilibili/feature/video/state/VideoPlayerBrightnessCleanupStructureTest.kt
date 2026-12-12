package com.android.purebilibili.feature.video.state

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertTrue

class VideoPlayerBrightnessCleanupStructureTest {

    @Test
    fun `player disposal reapplies cleared brightness attributes to window`() {
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/video/state/VideoPlayerState.kt"
        )
        // 释放实例的 DisposableEffect 以 player/holder 为 key；两个标记缺一即失败，
        // 不会退化成「整文件包含」的假通过。
        val disposalCleanup = SourceTextAssertions.slice(
            source,
            "DisposableEffect(player, holder) {",
            "//  [后台恢复优化]",
        )

        assertTrue(disposalCleanup.contains("onDispose {"), "清理必须发生在 onDispose 内")
        assertTrue(
            disposalCleanup.contains(
                "layoutParams.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE"
            ),
            "释放播放器时必须清掉窗口亮度覆盖"
        )
        assertTrue(
            disposalCleanup.contains("window.attributes = layoutParams"),
            "必须回写 Window.attributes，否则 WindowManager 不会应用清空后的亮度"
        )
    }
}
