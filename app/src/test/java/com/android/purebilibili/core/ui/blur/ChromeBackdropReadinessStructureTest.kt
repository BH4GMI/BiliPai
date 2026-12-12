package com.android.purebilibili.core.ui.blur

import com.android.purebilibili.testutil.SourceTextAssertions
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChromeBackdropReadinessStructureTest {
    @Test
    fun scaffoldWarmsDuringSkeletonsWithoutExposingAnUnrecordedSource() {
        val source = source("core/ui/ImmersiveAppScaffold.kt")
        // progressive 分支在骨架期就创建并保持录制（外部注入的源优先）；
        // 只有内容就绪且源已录到首帧时才发布 backdrop。
        assertTrue(source.contains("chromeBackdropSource ?: if (progressive) {"))
        assertTrue(source.contains("rememberChromeBackdropSource()"))
        assertTrue(source.contains("source?.takeIf { blurContentReady && it.isReady }?.backdrop"))
        // 透明底只在 progressive/fade 生效时使用，其余回落到实色 chrome。
        assertTrue(source.contains("Modifier.background(Color.Transparent)"))
        assertTrue(source.contains("Modifier.background(chromeSurfaceColor)"))
        // 源 modifier 必须挂在容器背景之前，否则背景会先画出实色盖住采样内容。
        assertTrue(
            source.indexOf("source?.modifier ?: Modifier") <
                source.indexOf(".globalWallpaperAwareBackground(containerColor)"),
        )
    }

    @Test
    fun readinessComesFromRecordingRatherThanAnAssumedFrameDelay() {
        val source = source("core/ui/blur/ChromeBackdropSource.kt")
        assertTrue(source.contains("firstRecording.await()"))
        val drawCallback = SourceTextAssertions.slice(
            source = source,
            startMarker = "rememberLayerBackdrop(onDraw = {",
            endMarker = "})",
        )
        assertTrue(drawCallback.contains("drawLayer(contentLayer)"))
        assertTrue(drawCallback.contains("firstRecording.complete(Unit)"))
        assertFalse(drawCallback.contains("recorded.value ="))
        assertFalse(source.contains("withFrameNanos"))
    }

    @Test
    fun inboxAndEveryMessageFeedSuspendCaptureDuringSkeletonLoading() {
        listOf("InboxScreen", "feed/AtMeScreen", "feed/LikeMeScreen", "feed/ReplyMeScreen", "feed/SystemNoticeScreen")
            .forEach { screen ->
                assertTrue(screen, source("feature/message/$screen.kt").contains("blurContentReady = !uiState.isLoading"))
            }
    }

    /**
     * ChromeBackdropSource 已迁到 design-system 模块：候选路径必须覆盖两个模块，
     * 否则 source 解析失败会把整类测试变成 NoSuchElementException。
     */
    private fun source(path: String): String {
        val candidates = listOf(
            "app/src/main/java/com/android/purebilibili/$path",
            "src/main/java/com/android/purebilibili/$path",
            "design-system/src/main/java/com/android/purebilibili/$path",
        )
        val resolved = candidates.firstOrNull { SourceTextAssertions.exists(it) }
            ?: error("Cannot locate $path; tried $candidates")
        return SourceTextAssertions.read(resolved)
    }
}
