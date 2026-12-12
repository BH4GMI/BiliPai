package com.android.purebilibili.core.ui

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertTrue

class AdaptivePullToRefreshIntegrationTest {

    @Test
    fun `adaptive pull to refresh box applies indicator top inset for miuix and default indicator`() {
        val source = SourceTextAssertions.read(
            "design-system/src/main/java/com/android/purebilibili/core/ui/AdaptivePullToRefreshBox.kt"
        )
        assertTrue(source.contains("indicatorTopInset"))
        assertTrue(source.contains("mergedContentPadding"))
        assertTrue(source.contains("padding(top = indicatorTopInset)"))
        assertTrue(source.contains("AdaptivePullToRefreshDefaultIndicator("))
        assertTrue(source.contains("PullToRefreshDefaults.Indicator("))
        assertTrue(source.contains("PresetPrimitiveRenderer.MATERIAL3"))
    }

    @Test
    fun `home material default pull refresh uses adaptive indicator`() {
        val home = SourceTextAssertions.read("app/src/main/java/com/android/purebilibili/feature/home/HomeScreen.kt")
        assertTrue(home.contains("AppPullRefreshLoadingIndicator("))
        assertTrue(home.contains("AppPullRefreshIndicatorStyle.MATERIAL_DEFAULT"))
    }

    @Test
    fun `overlay screens pass non zero indicator top inset`() {
        val home = SourceTextAssertions.read("app/src/main/java/com/android/purebilibili/feature/home/HomeScreen.kt")
        val dynamic = SourceTextAssertions.read("app/src/main/java/com/android/purebilibili/feature/dynamic/DynamicScreen.kt")
        val partition = SourceTextAssertions.read("app/src/main/java/com/android/purebilibili/feature/partition/PartitionScreen.kt")

        // 首页的悬浮顶栏（状态栏 + 搜索 + 标签）偏移由 rememberHomeEmbeddedPageTopPadding 统一发布，
        // 参数已从 homeRefreshIndicatorTopInset 改名为 embeddedPageTopPadding。
        assertTrue(home.contains("indicatorTopInset = embeddedPageTopPadding"))
        assertTrue(
            home.contains("rememberHomeEmbeddedPageTopPadding("),
            "首页 indicatorTopInset 必须来自统一的顶栏偏移来源",
        )
        assertTrue(dynamic.contains("indicatorTopInset = dynamicRefreshIndicatorTopInset"))
        assertTrue(partition.contains("indicatorTopInset = partitionRefreshIndicatorTopInset"))
    }

    @Test
    fun `scaffolded screens derive indicator top inset from scaffold padding exactly once`() {
        val screens = listOf(
            "app/src/main/java/com/android/purebilibili/feature/message/InboxScreen.kt",
            "app/src/main/java/com/android/purebilibili/feature/message/feed/LikeMeScreen.kt",
            "app/src/main/java/com/android/purebilibili/feature/message/feed/AtMeScreen.kt",
            "app/src/main/java/com/android/purebilibili/feature/message/feed/ReplyMeScreen.kt",
            "app/src/main/java/com/android/purebilibili/feature/message/feed/SystemNoticeScreen.kt",
            "app/src/main/java/com/android/purebilibili/feature/category/CategoryScreen.kt",
            "app/src/main/java/com/android/purebilibili/feature/search/SearchTrendingScreen.kt",
            "app/src/main/java/com/android/purebilibili/feature/following/FollowingListScreen.kt",
        )
        // indicatorTopInset 的语义是「从刷新盒顶部到内容的距离」：内容盒已经被
        // Scaffold 顶部 padding 下推时传 0.dp，否则传 Scaffold 的顶部 padding。
        // 两种写法都可以，但必须显式给出，且 0.dp 只允许出现在内容盒自己应用了
        // Scaffold padding 的页面（否则指示器会压在标题栏下面）。
        val zeroInset = Regex("""indicatorTopInset\s*=\s*(0\.dp|AppSpacingTokens\.None)""")
        val scaffoldTopInset = Regex(
            """indicatorTopInset\s*=\s*[A-Za-z_][\w.]*\.calculateTopPadding\(\)"""
        )
        val scaffoldPaddingApplied = Regex("""\.padding\(\s*(paddingValues|padding|innerPadding|contentPadding)\s*\)""")

        screens.forEach { path ->
            val source = SourceTextAssertions.read(path)
            val pinsZero = zeroInset.containsMatchIn(source)
            val usesScaffoldTopPadding = scaffoldTopInset.containsMatchIn(source)

            assertTrue(
                pinsZero || usesScaffoldTopPadding,
                "$path 必须显式给出 indicatorTopInset（0.dp 或 Scaffold 顶部 padding）",
            )
            if (pinsZero) {
                assertTrue(
                    scaffoldPaddingApplied.containsMatchIn(source),
                    "$path 传 0.dp 时内容盒必须自己应用 Scaffold padding，避免指示器位置错误",
                )
            }
        }
    }
}
