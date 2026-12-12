package com.android.purebilibili.feature.settings

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 设置行图标覆盖约束：所有偏好行（开关、滑杆、通用行、网格项、单选）调用点必须传语义图标。
 * 图标槽位是可选参数，历史上一度出现"开关行有图标、单选行没有"的同页断层；该测试防止回归。
 *
 * 组件自身的声明不是调用点：声明里只有形参 `icon: ImageVector? = null`，
 * 它是否把图标转交给下层由各组件自己的结构测试负责。
 */
class SettingsIconCoverageTest {

    private val componentNames = listOf(
        "AppSwitchPreference",
        "AppSliderPreference",
        "AppPreference",
        "AppPreferenceGridItem",
        "SettingsSingleChoicePreference",
    )

    @Test
    fun settingsPreferenceRows_alwaysPassSemanticIcon() {
        val sourceRoot = listOf(
            File("app/src/main/java/com/android/purebilibili"),
            File("src/main/java/com/android/purebilibili"),
            File("../app/src/main/java/com/android/purebilibili"),
        ).firstOrNull(File::isDirectory)
            ?: error("Cannot locate production sources from ${File(".").absolutePath}")

        val offenders = collectMissingIconCalls(sourceRoot)
        assertTrue(
            offenders.isEmpty(),
            "以下偏好行没有语义图标（${offenders.size} 处）：\n" + offenders.joinToString("\n"),
        )
    }

    /** 负例：合成源里缺图标的调用必须被报出，且带上文件与行号，避免"汇总为空"式的假绿。 */
    @Test
    fun missingIconCallIsReportedWithFileAndLine() {
        val root = java.nio.file.Files.createTempDirectory("settings-icon-coverage").toFile()
        try {
            File(root, "Sample.kt").writeText(
                """
                fun Sample() {
                    AppPreference(title = "a", onClick = {})
                    AppSwitchPreference(title = "b", icon = rememberSettingsSemanticIcon(SettingsIconRole.TIPS), checked = true)
                }
                """.trimIndent()
            )
            val offenders = collectMissingIconCalls(root)
            assertEquals(1, offenders.size, offenders.joinToString("\n"))
            assertTrue(offenders.single().contains("Sample.kt:2"), offenders.single())
            assertTrue(offenders.single().contains("AppPreference"), offenders.single())
        } finally {
            root.deleteRecursively()
        }
    }

    private fun collectMissingIconCalls(sourceRoot: File): List<String> {
        val callPattern = Regex(componentNames.joinToString("|") { """\b$it\s*\(""" })
        val offenders = mutableListOf<String>()
        sourceRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val source = file.readText().replace("\r\n", "\n")
                callPattern.findAll(source).forEach { match ->
                    // 形如 `fun SettingsSingleChoicePreference(` / `internal fun <T> X(` 的是声明。
                    val lineStart = source.lastIndexOf('\n', (match.range.first - 1).coerceAtLeast(0)) + 1
                    val prefix = source.substring(lineStart, match.range.first)
                    if (Regex("""\bfun\s+(<[^>]*>\s+)?$""").containsMatchIn(prefix)) return@forEach
                    val body = balancedBody(source, match.range.first + match.value.length - 1)
                    if (!body.contains(Regex("""\bicon\s*="""))) {
                        val line = source.substring(0, match.range.first).count { it == '\n' } + 1
                        offenders += file.relativeTo(sourceRoot).path + ":" + line + " " +
                            match.value.trimEnd('(').trim() + " -> " +
                            source.substring(match.range).lineSequence().firstOrNull().orEmpty().trim()
                    }
                }
            }
        return offenders
    }

    /** 从左括号下标开始返回括号配对的完整实参文本；括号不平衡时返回原文截断。 */
    private fun balancedBody(source: String, openParenIndex: Int): String {
        var depth = 0
        var inString = false
        var escaped = false
        var i = openParenIndex
        while (i < source.length) {
            val c = source[i]
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
            } else {
                when (c) {
                    '"' -> inString = true
                    '(' -> depth++
                    ')' -> {
                        depth--
                        if (depth == 0) return source.substring(openParenIndex, i + 1)
                    }
                }
            }
            i++
        }
        return source.substring(openParenIndex, minOf(source.length, openParenIndex + 2000))
    }
}