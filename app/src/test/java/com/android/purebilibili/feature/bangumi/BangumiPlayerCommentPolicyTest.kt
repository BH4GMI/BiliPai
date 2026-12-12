package com.android.purebilibili.feature.bangumi

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.assertFalse

class BangumiPlayerCommentPolicyTest {

    @Test
    fun `bangumi player content exposes intro and comment as first level tabs`() {
        val source = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/bangumi/ui/player/BangumiPlayerContent.kt"
        )

        // 简介标签走三语资源 w12_intro，注释分支只保留评论页；两者仍是一级标签。
        assertTrue(source.contains("val introLabel = stringResource(R.string.w12_intro)"))
        assertTrue(source.contains("else listOf(introLabel, commentTabTitle)"))
        assertTrue(source.contains("if (commentsOnly) listOf(commentTabTitle)"))
        assertTrue(source.contains("HorizontalPager("))
        assertTrue(source.contains("VideoContentTabBar("))
        assertTrue(source.contains("BangumiCommentPanel("))
        assertTrue(source.contains("key(currentEpisode.id)"))
        assertTrue(source.contains("getShowVideoDetailCommentCount(context)"))
        assertTrue(source.contains("listState = commentListState"))
        assertFalse(source.contains("VideoCommentMainList("))

        val panel = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/bangumi/ui/player/BangumiCommentPanel.kt"
        )
        assertTrue(panel.contains("VideoCommentTab("))
        assertTrue(panel.contains("VideoCommentFloatingHeader("))
        // 悬浮头高度改为实测的 visibleHeaderHeight（0.13 起按滚动收起量裁剪，不再用固定 provider）。
        assertTrue(panel.contains("floatingHeaderContentPaddingPx = visibleHeaderHeight"))
        assertTrue(panel.contains("commentHeaderHeightPx.floatValue = size.height.toFloat()"))
        assertTrue(panel.contains("BottomInputBar("))
        // 底部操作按钮由调用方决定，课程（PUGV）隐藏；面板只负责把开关透传给输入栏。
        assertTrue(panel.contains("showActionButtons = showActionButtons"))
        assertTrue(source.contains("showActionButtons = !isCourse"))
        assertTrue(panel.contains("onCheckCommentFraud = viewModel::checkCommentFraud"))
        assertFalse(panel.contains("直接评论 UP 主和大家"))
    }

    @Test
    fun `bangumi player screen initializes comments for current episode aid`() {
        val source = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/bangumi/BangumiPlayerScreen.kt"
        )

        assertTrue(source.contains("commentViewModel.init("))
        assertTrue(source.contains("aid = targetOid"))
        assertTrue(source.contains("val targetType = if (isPugv) 33 else 1"))
        assertTrue(source.contains("commentType = targetType"))
        assertTrue(source.contains("expectedReplyCount = successState?.seasonDetail?.stat?.reply?.toInt() ?: 0"))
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
}
