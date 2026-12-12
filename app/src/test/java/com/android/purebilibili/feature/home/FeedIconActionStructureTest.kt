package com.android.purebilibili.feature.home

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class FeedIconActionStructureTest {
    private data class ExpectedIconAction(
        val path: String,
        val semanticMarkers: List<String>,
        val minimumTouchTargetCount: Int,
    )

    @Test
    fun compactCardActions_useNamed48DpTouchTargetsAndLabels() {
        val files = listOf(
            ExpectedIconAction(
                "src/main/java/com/android/purebilibili/feature/home/components/cards/HomeStyleSingleColumnVideoCard.kt",
                // 文案已改用资源 id；29dp 热区低于 48dp 约定，触控 token 断言保留为产品缺陷门禁。
                semanticMarkers = listOf("stringResource(R.string.w8h_more_actions)"),
                minimumTouchTargetCount = 1,
            ),
            ExpectedIconAction(
                "src/main/java/com/android/purebilibili/feature/home/components/cards/VideoCard.kt",
                semanticMarkers = listOf(
                    "stringResource(R.string.w8h_remove_from_favorites_desc)",
                    "stringResource(R.string.w8h_more_actions)",
                ),
                minimumTouchTargetCount = 2,
            ),
            ExpectedIconAction(
                "src/main/java/com/android/purebilibili/feature/watchlater/WatchLaterScreen.kt",
                semanticMarkers = listOf("stringResource(R.string.w13_wl_remove_item_cd)"),
                minimumTouchTargetCount = 1,
            ),
            ExpectedIconAction(
                "src/main/java/com/android/purebilibili/feature/home/components/TopBar.kt",
                semanticMarkers = listOf(
                    "stringResource(R.string.bottom_nav_profile_desc)",
                    "stringResource(R.string.bottom_nav_settings)",
                ),
                minimumTouchTargetCount = 2,
            ),
            ExpectedIconAction(
                "src/main/java/com/android/purebilibili/feature/dynamic/components/DynamicTopBar.kt",
                semanticMarkers = listOf("stringResource(if (actionDockCollapsed) R.string.w11_expand_dyn_actions else R.string.w11_collapse_dyn_actions)"),
                minimumTouchTargetCount = 1,
            ),
            ExpectedIconAction(
                "src/main/java/com/android/purebilibili/feature/dynamic/components/DynamicSidebar.kt",
                semanticMarkers = listOf("stringResource(if (showHiddenUsers) R.string.w11_hide_hidden_users else R.string.w11_show_hidden_users)"),
                minimumTouchTargetCount = 1,
            ),
            ExpectedIconAction(
                "src/main/java/com/android/purebilibili/feature/dynamic/components/DynamicCard.kt",
                semanticMarkers = listOf("stringResource(R.string.w11_view_profile_cd_fmt, author.name)"),
                minimumTouchTargetCount = 2,
            ),
            ExpectedIconAction(
                "src/main/java/com/android/purebilibili/feature/dynamic/components/ActionButton.kt",
                semanticMarkers = listOf("contentDescription = label"),
                minimumTouchTargetCount = 1,
            ),
            ExpectedIconAction(
                "src/main/java/com/android/purebilibili/feature/home/components/BottomBar.kt",
                semanticMarkers = listOf("stringResource(R.string.common_search)"),
                minimumTouchTargetCount = 1,
            ),
        )

        files.forEach { expected ->
            val source = locate(expected.path).readText()
            val touchTargetCount = Regex(Regex.escape("AppChromeSizeTokens.MinimumTouchTarget"))
                .findAll(source)
                .count()
            assertTrue(
                touchTargetCount >= expected.minimumTouchTargetCount,
                "${expected.path} 的紧凑图标操作没有逐个使用 48dp 外层触控 token",
            )
            expected.semanticMarkers.forEach { marker ->
                assertTrue(
                    source.contains(marker),
                    "${expected.path} 的图标操作缺少可读名称标记 $marker",
                )
            }
        }
    }

    private fun locate(path: String): File = listOf(File(path), File("app/$path"))
        .firstOrNull(File::exists) ?: error("Cannot locate $path")
}
