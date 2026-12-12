package com.android.purebilibili.core.ui

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppChromeNavigationApiStructureTest {

    @Test
    fun neutralChromeApisDelegateToExistingAdaptiveRenderers() {
        val chrome = SourceTextAssertions.read(
            "design-system/src/main/java/com/android/purebilibili/core/ui/AdaptiveChrome.kt"
        )
        val navigation = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/core/ui/SplitLayout.kt"
        )

        SourceTextAssertions.assertContains(chrome, "fun AppScaffold(")
        SourceTextAssertions.assertContains(chrome, ") = AdaptiveScaffold(")
        SourceTextAssertions.assertContains(chrome, "fun AppTopBar(")
        SourceTextAssertions.assertContains(chrome, ") = AdaptiveTopAppBar(")

        // AppSplitLayout 已从「表达式委托」改为完整实现（内部按 hinge/scene 自行分支），
        // 但仍然复用 AppAdaptiveSplitLayout 作为渲染层；委托关系由 SplitLayout 的行为测试覆盖。
        SourceTextAssertions.assertContains(navigation, "fun AppSplitLayout(")
        SourceTextAssertions.assertContains(navigation, "resolveAppAdaptiveSceneLayout(")
        SourceTextAssertions.assertContains(navigation, "AppAdaptiveSplitLayout(")
    }

    @Test
    fun migratedFeatureCallersDoNotUseLegacyChromeApis() {
        val sourceRoot = SourceTextAssertions.file("app/src/main/java/com/android/purebilibili/feature")
        assertTrue(sourceRoot.isDirectory, "Expected feature source root at ${sourceRoot.absolutePath}")
        val legacyCalls = Regex(
            """\b(AdaptiveScaffold|AdaptiveTopAppBar|AdaptiveSplitLayout)\s*\("""
        )
        val offenders = sourceRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { legacyCalls.containsMatchIn(it.readText()) }
            .toList()

        assertFalse(offenders.isNotEmpty(), "Legacy chrome callers: ${offenders.joinToString { it.path }}")
    }

    @Test
    fun miuixSmallBarsKeepCompactPaddingsAndLargeBarsKeepUpstreamInsets() {
        // Miuix 标题可用宽度 = (总宽 - 导航 - actions) × 0.9 - titlePadding×2，
        // 默认 26dp×2 + 多 actions 会把「历史记录」等标题挤成省略号。
        val chrome = SourceTextAssertions.read(
            "design-system/src/main/java/com/android/purebilibili/core/ui/AdaptiveChrome.kt"
        )

        val miuixBranches = SourceTextAssertions.slice(
            source = chrome,
            startMarker = "if (rememberIsNativeMiuixEnabled()) {",
            endMarker = "val topBarWindowInsets",
        )

        val largeBar = SourceTextAssertions.slice(
            source = miuixBranches,
            startMarker = "AdaptiveTopAppBarStyle.LARGE -> {",
            endMarker = "AdaptiveTopAppBarStyle.SMALL -> {",
        )
        assertFalse(largeBar.contains("titlePadding = 0.dp"), "大标题栏必须保留上游 titlePadding")
        assertFalse(largeBar.contains("navigationIconPadding = 0.dp"), "大标题栏必须保留上游导航内边距")

        assertTrue(miuixBranches.contains("titlePadding = 0.dp"))
        assertTrue(miuixBranches.contains("navigationIconPadding = 0.dp"))
        assertTrue(miuixBranches.contains("actionIconPadding = 0.dp"))

        val smallBar = SourceTextAssertions.slice(
            source = miuixBranches,
            startMarker = "AdaptiveTopAppBarStyle.SMALL -> {",
            endMarker = "AdaptiveTopAppBarStyle.CENTERED -> {",
        )
        // 玻璃/非玻璃两条路径已合并为单一原生分支，小标题栏直接使用原生紧凑内边距，
        // 不再依赖 isMiuixNonGlassEnabled() 二次判断。
        assertTrue(smallBar.contains("MiuixSmallTopAppBar("))
        assertTrue(smallBar.contains("titlePadding = 0.dp"))
        assertTrue(smallBar.contains("navigationIconPadding = 0.dp"))
        assertTrue(smallBar.contains("actionIconPadding = 0.dp"))
        // 不能再嵌套一层裸 TopAppBar（MiuixSmallTopAppBar( 里的 "TopAppBar(" 是子串，
        // 必须用「非字母前导」的正则才能区分）。
        assertFalse(
            Regex("""(?<![A-Za-z])TopAppBar\s*\(""").containsMatchIn(smallBar),
            "小标题栏分支不应再叠加一层裸 TopAppBar",
        )
    }
}
