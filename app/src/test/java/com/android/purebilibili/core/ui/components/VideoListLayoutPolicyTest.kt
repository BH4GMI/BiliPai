package com.android.purebilibili.core.ui.components

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoListLayoutPolicyTest {
    @Test
    fun explicitColumnChoiceWorksOnPhonesAndTabletsWithNarrowWindowFallback() {
        listOf(320f, 360f, 600f, 840f).forEach { width ->
            assertEquals(1, resolveVideoListColumns(true, width))
            assertEquals(2, resolveVideoListColumns(false, width))
        }
        assertEquals(1, resolveVideoListColumns(false, 280f))
    }

    @Test
    fun wideWindowsDeriveThirdColumnFromMinReadableCardWidth() {
        // 每列至少 320dp：960dp 以下保持 2 列；≥960dp 推导第 3 列并封顶。
        assertEquals(2, resolveVideoListColumns(false, 950f))
        assertEquals(3, resolveVideoListColumns(false, 960f))
        assertEquals(3, resolveVideoListColumns(false, 1200f))
        assertEquals(3, resolveVideoListColumns(false, 1920f))
    }

    @Test
    fun videoListLayoutToggleIsRenderedOnlyWhereTheListCanSwitchColumns() {
        // 0.13 合并后只剩「下载」与「个人主页」仍在渲染切换按钮，且状态确实驱动列数推导。
        listOf(
            "feature/download/DownloadListScreen.kt",
            "feature/profile/ProfileScreen.kt",
        ).forEach { path ->
            val source = source(path)
            assertTrue(source.contains("rememberVideoListLayoutControl("), path)
            assertTrue(source.contains("VideoListLayoutToggle("), path)
            assertTrue(source.contains("singleColumn = listLayout.singleColumn"), path)
            assertTrue(source.contains("onClick = listLayout.toggle"), path)
            assertTrue(source.contains("resolveVideoListColumns("), path)
        }

        // 其余视频列表屏共享同一行修饰符，不得再各自造一套布局控制。
        listOf(
            "feature/list/CommonListScreen.kt",
            "feature/watchlater/WatchLaterScreen.kt",
            "feature/search/SearchResultPageContent.kt",
        ).forEach { path ->
            val source = source(path)
            assertTrue(source.contains("videoListItemModifier("), path)
            assertFalse(source.contains("VideoListLayoutToggle("), path)
        }

        // 搜索屏保留布局状态并把它交给结果页消费（不是「读了不用」的死状态）；
        // 现状没有切换入口，属入口缺失待产品确认，已记录在批次报告。
        val search = source("feature/search/SearchScreen.kt")
        assertTrue(search.contains("rememberVideoListLayoutControl("))
        assertTrue(search.contains("singleColumn = listLayout.singleColumn"))

        // 固定卡片布局的页面不得引入切换按钮。
        listOf(
            "feature/home/HomeScreen.kt",
            "feature/partition/PartitionScreen.kt",
            "feature/video/ui/components/RelatedVideoItem.kt",
        ).forEach { path ->
            assertFalse(source(path).contains("VideoListLayoutToggle("), path)
        }
        assertTrue(source("feature/space/SpaceScreen.kt").contains("videoListItemModifier("))
    }

    private fun source(path: String): String = listOf(
        File("app/src/main/java/com/android/purebilibili/$path"),
        File("src/main/java/com/android/purebilibili/$path"),
    ).first(File::exists).readText()
}
