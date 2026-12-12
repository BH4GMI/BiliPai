package com.android.purebilibili

import com.android.purebilibili.testutil.SourceTextAssertions
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AndroidApiCompatibilityPolicyTest {

    /**
     * 守护 minSdk 26 的运行时安全：`List.removeFirst()` 是 API 35 的 `SequencedCollection` 方法，
     * 在旧设备上会 `NoSuchMethodError`。
     *
     * 旧规则把所有 `.removeFirst(` 都判为违规，但接收者是 `kotlin.collections.ArrayDeque` 或
     * `java.util.ArrayDeque` 时命中的是 stdlib/平台队列 API（API 1 起可用），属误报。这里解析接收者
     * 在本文件内的声明：确认是队列才放行；**解析不到的接收者一律报错**，避免规则悄悄失效。
     */
    @Test
    fun `production sources avoid API 35 list removeFirst calls`() {
        val sourceRoot = SourceTextAssertions.file("app/src/main/java")
        assertTrue(sourceRoot.isDirectory, "Cannot locate production source root: $sourceRoot")

        val kotlinFiles = sourceRoot
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .toList()
        assertTrue(kotlinFiles.size > 100, "Production source scan must not silently degrade")

        val offendingLines = kotlinFiles.flatMap { file -> unsafeRemoveFirstCalls(sourceRoot, file) }

        assertTrue(
            offendingLines.isEmpty(),
            "Use removeAt(0) or a queue type (ArrayDeque) instead of List.removeFirst():\n" +
                offendingLines.joinToString(separator = "\n")
        )
    }

    /** 找出接收者不是队列（`ArrayDeque` / `java.util.ArrayDeque`）的 `.removeFirst(` 调用。 */
    private fun unsafeRemoveFirstCalls(sourceRoot: File, file: File): List<String> {
        val source = file.readText()
        val queueReceivers = queueTypedReceivers(source)
        val relativePath = file.relativeTo(sourceRoot)

        return removeFirstReceiverNames(source).mapNotNull { (offset, receiver) ->
            if (receiver != null && receiver in queueReceivers) return@mapNotNull null
            val lineNumber = source.take(offset).count { it == '\n' } + 1
            val line = source.lineSequence().elementAtOrNull(lineNumber - 1)?.trim().orEmpty()
            "$relativePath:$lineNumber: $line (receiver: ${receiver ?: "unresolved"})"
        }
    }

    /** 每个 `.removeFirst(` 调用的偏移量与接收者标识符（无法解析时为 null）。 */
    private fun removeFirstReceiverNames(source: String): List<Pair<Int, String?>> {
        val calls = mutableListOf<Pair<Int, String?>>()
        var searchStart = 0
        while (true) {
            val call = source.indexOf(REMOVE_FIRST_CALL, searchStart)
            if (call < 0) return calls
            searchStart = call + 1
            calls += call to receiverBefore(source, call)
        }
    }

    /** `.removeFirst(` 点号左侧的接收者：取链尾标识符（`a.b.removeFirst()` → `b`）。 */
    private fun receiverBefore(source: String, dotIndex: Int): String? {
        var index = dotIndex - 1
        while (index >= 0 && source[index].isWhitespace()) index--
        // 允许安全调用与断言操作符：`queue?.removeFirst()` / `queue!!.removeFirst()`。
        while (index >= 0 && (source[index] == '?' || source[index] == '!')) {
            index--
            while (index >= 0 && source[index].isWhitespace()) index--
        }
        val end = index + 1
        while (index >= 0 && (source[index].isLetterOrDigit() || source[index] == '_' || source[index] == '.')) {
            index--
        }
        val chain = source.substring(index + 1, end)
        if (chain.isEmpty() || !(chain.first().isLetter() || chain.first() == '_')) return null
        return chain.substringAfterLast('.')
    }

    /** 本文件内已确认是队列的标识符：直接声明为 ArrayDeque，或遍历这种集合的循环变量。 */
    private fun queueTypedReceivers(source: String): Set<String> {
        val declared = linkedSetOf<String>()
        QUEUE_DECLARATIONS.forEach { pattern ->
            pattern.findAll(source).mapTo(declared) { match -> match.groupValues[1] }
        }
        var expanded = true
        while (expanded) {
            expanded = false
            FOR_EACH_QUEUE.findAll(source).forEach { match ->
                val loopVariable = match.groupValues[1]
                if (match.groupValues[2] in declared && declared.add(loopVariable)) expanded = true
            }
        }
        return declared
    }

    @Test
    fun `manifest enables system predictive back callback`() {
        val manifest = listOf(
            File("app/src/main/AndroidManifest.xml"),
            File("src/main/AndroidManifest.xml")
        ).firstOrNull { it.exists() } ?: error("Cannot locate AndroidManifest.xml")

        val source = manifest.readText()

        assertTrue(
            source.contains("""android:enableOnBackInvokedCallback="true""""),
            "预测性返回已接入 Navigation3，manifest 必须启用系统返回预览回调。"
        )
        assertFalse(
            source.contains("""android:enableOnBackInvokedCallback="false""""),
            "预测性返回已恢复，不能再全局禁用系统返回预览。"
        )
    }

    private companion object {
        const val REMOVE_FIRST_CALL = ".removeFirst("

        /** `val x = ArrayDeque…` / `val x = remember { ArrayDeque… }` 等直接声明。 */
        val QUEUE_DECLARATIONS = listOf(
            Regex("""\b(?:val|var)\s+([A-Za-z_]\w*)[^\n]*=[^\n]*?(?:java\.util\.)?ArrayDeque"""),
            Regex("""([A-Za-z_]\w*)\s*:\s*(?:java\.util\.)?ArrayDeque"""),
        )

        /** `for (item in collection)`：collection 是队列时，item 也是队列。 */
        val FOR_EACH_QUEUE = Regex("""for\s*\(\s*([A-Za-z_]\w*)\s+in\s+([A-Za-z_]\w*)\s*\)""")
    }
}
