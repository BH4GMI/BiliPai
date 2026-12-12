package com.android.purebilibili.feature.settings

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class MiuixThemeFacadeStructureTest {

    @Test
    fun featureLayer_avoidsUnguardedMiuixThemeColorSchemeReads() {
        val paths = listOf(
            "app/src/main/java/com/android/purebilibili/feature/search/SearchScreen.kt",
            "app/src/main/java/com/android/purebilibili/feature/home/components/TopBar.kt",
            "app/src/main/java/com/android/purebilibili/feature/home/components/BottomBar.kt",
            "app/src/main/java/com/android/purebilibili/feature/message/InboxScreen.kt",
            "app/src/main/java/com/android/purebilibili/feature/message/feed/MessageFeedCommon.kt",
            "app/src/main/java/com/android/purebilibili/feature/video/ui/section/AiSummarySection.kt",
            "app/src/main/java/com/android/purebilibili/feature/video/ui/section/VideoNoteSection.kt",
            "app/src/main/java/com/android/purebilibili/feature/video/ui/components/VideoSettingsPanel.kt",
            "app/src/main/java/com/android/purebilibili/feature/settings/AppSegmentedControl.kt",
            "app/src/main/java/com/android/purebilibili/navigation3/BiliPaiNavDisplayHost.kt",
        )
        val offenders = mutableListOf<String>()
        paths.forEach { path ->
            val source = loadSource(path)
            var index = source.indexOf(MIUIX_COLOR_SCHEME)
            while (index >= 0) {
                // 唯一允许的直读：非玻璃 Miuix 在 AppInteractionColors 无原生色时的兜底。
                val guardedWindow = source.substring((index - 1200).coerceAtLeast(0), index)
                if (!guardedWindow.contains(MIUIX_NON_GLASS_GUARD)) {
                    val line = source.substring(0, index).count { it == '\n' } + 1
                    offenders += "$path:$line"
                }
                index = source.indexOf(MIUIX_COLOR_SCHEME, index + MIUIX_COLOR_SCHEME.length)
            }
        }
        assertTrue(
            offenders.isEmpty(),
            "Unguarded MiuixTheme.colorScheme reads must route through AppSurfaceTokens " +
                "(only $MIUIX_NON_GLASS_GUARD fallbacks are allowed):\n" +
                offenders.joinToString("\n"),
        )
    }

    private fun loadSource(path: String): String {
        val normalizedPath = path.removePrefix("app/")
        val sourceFile = listOf(
            File(path),
            File("../$path"),
            File(normalizedPath)
        ).firstOrNull { it.exists() }
        require(sourceFile != null) { "Cannot locate $path from ${File(".").absolutePath}" }
        return sourceFile.readText()
    }

    private companion object {
        const val MIUIX_COLOR_SCHEME = "MiuixTheme.colorScheme"
        const val MIUIX_NON_GLASS_GUARD = "isMiuixNonGlassEnabled()"
    }
}
