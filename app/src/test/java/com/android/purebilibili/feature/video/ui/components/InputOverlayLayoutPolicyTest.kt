package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InputOverlayLayoutPolicyTest {

    @Test
    fun compactWindows_keepFullWidthInputOverlay() {
        assertEquals(390, resolveBottomInputOverlayMaxWidthDp(390))
        assertEquals(599, resolveBottomInputOverlayMaxWidthDp(599))
    }

    @Test
    fun mediumAndAboveWindows_capInputOverlayAt640Dp() {
        assertEquals(640, resolveBottomInputOverlayMaxWidthDp(600))
        assertEquals(640, resolveBottomInputOverlayMaxWidthDp(840))
        assertEquals(640, resolveBottomInputOverlayMaxWidthDp(1280))
        assertEquals(640, resolveBottomInputOverlayMaxWidthDp(1920))
    }

    @Test
    fun commentInputDialogs_routeThroughUnifiedHingeSafeOverlayHost() {
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/video/ui/components/CommentInputDialog.kt"
        )

        assertTrue(source.contains("HingeSafeInputOverlayHost("))
        assertTrue(source.contains("widthIn(max = inputOverlayMaxWidthDp.dp)"))
        assertTrue(source.contains("resolveBottomInputOverlayMaxWidthDp("))
    }

    @Test
    fun danmakuSendDialog_usesCappedBottomSheetWidth() {
        // 弹幕发送弹层已改为 AppModalBottomSheet，宽度上限为 450dp（不再走铰链宿主）。
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/video/ui/components/DanmakuSendDialog.kt"
        )

        assertTrue(source.contains("AppModalBottomSheet("))
        assertTrue(source.contains("widthIn(max = 450.dp)"))
        assertEquals(2, source.split("widthIn(max = 450.dp)").size - 1)
    }

    @Test
    fun fullscreenVideo_keepsPlayerInsideFirstSafePaneUnderHalfOpenPosture() {
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/video/screen/VideoDetailScreenStateHolder.kt"
        )
        // 全屏内容槽改名为局部量 routeSheetMainContent；两个标记缺一即失败。
        val mainContent = SourceTextAssertions.slice(
            source,
            "val routeSheetMainContent:",
            "val routeSheetOverlayContent:",
        )

        // 全屏的两条渲染路径（连续过渡 movable 内容与 VideoPlayerSection）都要在
        // 物理遮挡铰链下收进安全区；软折痕不避让（否则半开下半屏留黑）。
        // MainContent 内 shouldAvoidHinge 仅剩非全屏平板分支 1 处；
        // 全屏路径共用 fullscreenOccludingHingePresent（isOccluding 判定）。
        assertEquals(1, mainContent.split("appWindowAdaptiveInfo.shouldAvoidHinge").size - 1)
        assertEquals(
            1,
            mainContent.split("AppHingePaneLayout(").size - 1,
            "全屏播放器应收进物理遮挡铰链的首个安全 pane",
        )
        assertEquals(
            2,
            mainContent.split("fullscreenOccludingHingePresent").size - 1,
            "全屏分支的判定与使用都应基于物理遮挡铰链",
        )
        assertTrue(
            mainContent.contains("fullscreenOccludingHingePresent"),
            "全屏分支应按物理遮挡铰链而非 shouldAvoidHinge 分 pane"
        )
    }

    @Test
    fun secondBatchPages_wrapContentInHingeSafeContainer() {
        listOf(
            "feature/download/DownloadListScreen.kt",
            "feature/list/CommonListScreen.kt",
            "feature/article/ArticleDetailScreen.kt",
            "feature/space/SpaceScreen.kt",
        ).forEach { path ->
            val source = SourceTextAssertions.read("app/src/main/java/com/android/purebilibili/$path")
            assertTrue(
                source.contains("adaptive.AppHingeSafeContent("),
                "$path 未接入页级铰链安全容器"
            )
        }
    }

    @Test
    fun offlineAndPluginPlayers_keepMediaInsideFirstSafePaneUnderOccludingHingeOnly() {
        // 无二级内容的播放器只在物理遮挡铰链下分 pane；软折痕跨整窗避免半开下半屏留黑。
        // 去除空白后匹配，兼容单行与换行链式两种源码写法。
        listOf(
            "feature/download/OfflineVideoPlayerScreen.kt",
            "feature/plugin/js/ExternalMediaPlayerScreen.kt",
        ).forEach { path ->
            val source = SourceTextAssertions.read("app/src/main/java/com/android/purebilibili/$path")
            val compact = source.replace(Regex("\\s+"), "")
            assertTrue(
                compact.contains("layoutHinges().any{it.isOccluding}") &&
                    compact.contains("AppHingePaneLayout("),
                "$path 未按物理遮挡铰链接入安全 pane 布局"
            )
        }
    }

    @Test
    fun bangumiFullscreen_doesNotSplitPanesOnSoftFold() {
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/bangumi/BangumiPlayerScreen.kt"
        )
        val compact = source.replace(Regex("\\s+"), "")

        assertTrue(
            compact.contains("bangumiSplitPanes") &&
                compact.contains("layoutHinges().any{it.isOccluding}"),
            "番剧全屏应按物理遮挡铰链而非 shouldAvoidHinge 分 pane"
        )
    }
}
