package com.android.purebilibili

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * `collectAsState` 的调用约定守护。
 *
 * 历史要求是「命名参数 + 显式非空 context」（见 CHANGELOG 的 Compose 状态采集稳定性条目），
 * 用于避免不同 Compose 版本的重载解析差异。当前依赖版本的默认值已是 `EmptyCoroutineContext`，
 * 因此这里锁定仍然有效的两条：不使用位置参数、不传 null context（两者才是崩溃与解析风险的来源）。
 */
class ComposeCollectAsStateUsageTest {

    @Test
    fun `collectAsState calls use named arguments and a non-null context`() {
        val offenders = kotlinSourceFiles()
            .flatMap { file ->
                collectAsStateCalls(file)
            }
            .toList()

        assertTrue(
            offenders.isEmpty(),
            "Use named arguments with collectAsState(...) and never pass a null context, " +
                "for example collectAsState(initial = value) or " +
                "collectAsState(initial = value, context = EmptyCoroutineContext):\n" +
                offenders.joinToString(separator = "\n")
        )
    }

    private fun kotlinSourceFiles(): Sequence<File> {
        return productionSourceRoots()
            .asSequence()
            .filter { it.exists() }
            .flatMap { root ->
                root.walkTopDown()
                    .filter { it.isFile && it.extension == "kt" }
            }
    }

    private fun productionSourceRoots(): List<File> {
        return listOf(
            File("app/src/main/java"),
            File("src/main/java"),
        ).flatMap { root ->
            listOf(
                File(root, "com/android/purebilibili/feature/video"),
                File(root, "com/android/purebilibili/feature/home"),
                File(root, "com/android/purebilibili/feature/watchlater"),
                File(root, "com/android/purebilibili/feature/list"),
                File(root, "com/android/purebilibili/feature/profile"),
                File(root, "com/android/purebilibili/navigation")
            )
        }
    }

    private fun collectAsStateCalls(file: File): Sequence<String> = sequence {
        val source = file.readText()
        var searchStart = 0

        while (true) {
            val callStart = source.indexOf(".collectAsState(", startIndex = searchStart)
            if (callStart == -1) break

            val argsStart = callStart + ".collectAsState(".length
            val argsEnd = findMatchingParenthesis(source, argsStart - 1)
            if (argsEnd == -1) {
                searchStart = argsStart
                continue
            }

            val args = source.substring(argsStart, argsEnd).trim()
            if (firstArgumentIsPositional(args) || passesNullContext(args)) {
                val lineNumber = source.take(callStart).count { it == '\n' } + 1
                yield("${file.path}:$lineNumber")
            }
            searchStart = argsEnd + 1
        }
    }

    private fun findMatchingParenthesis(source: String, openIndex: Int): Int {
        var depth = 0
        var index = openIndex
        while (index < source.length) {
            when (source[index]) {
                '(' -> depth++
                ')' -> {
                    depth--
                    if (depth == 0) return index
                }
            }
            index++
        }
        return -1
    }

    private fun firstArgumentIsPositional(args: String): Boolean {
        var depth = 0
        args.forEach { char ->
            when (char) {
                '(', '[', '{' -> depth++
                ')', ']', '}' -> depth--
                '=' -> if (depth == 0) return false
                ',' -> if (depth == 0) return true
            }
        }
        return args.isNotEmpty()
    }

    private fun passesNullContext(args: String): Boolean {
        var depth = 0
        var tokenStart = 0
        var index = 0
        while (index <= args.length) {
            val char = args.getOrNull(index)
            when (char) {
                '(', '[', '{' -> depth++
                ')', ']', '}' -> depth--
                ',', null -> {
                    if (depth == 0) {
                        val token = args.substring(tokenStart, index).trim()
                        if (token.startsWith("context =") && token.endsWith("null")) return true
                        tokenStart = index + 1
                    }
                }
            }
            index++
        }
        return false
    }
}
