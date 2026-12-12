package com.android.purebilibili.testutil

import java.io.File
import kotlin.test.assertTrue

/**
 * Shared helpers for tests that inspect production source text.
 *
 * Source-text assertions are intentionally a last resort: prefer a pure policy function.
 * When a structural text assertion is unavoidable, use these helpers so that:
 *  - the workspace is located once instead of every test re-implementing it;
 *  - Windows line endings and whitespace formatting never fail an assertion;
 *  - a missing start/end marker fails loudly instead of silently slicing the whole file.
 */
object SourceTextAssertions {

    private val repoRoot: File by lazy { locateRepoRoot() }

    private fun locateRepoRoot(): File {
        var candidate = File("").absoluteFile
        while (true) {
            if (File(candidate, "settings.gradle.kts").isFile && File(candidate, "app").isDirectory) {
                return candidate
            }
            candidate = candidate.parentFile ?: return File("").absoluteFile
        }
    }

    /** Resolve a path relative to the repository root, never to the Gradle module directory. */
    fun file(relativePath: String): File = File(repoRoot, relativePath)

    fun exists(relativePath: String): Boolean = file(relativePath).isFile

    /** Read UTF-8 source with normalized line endings. */
    fun read(relativePath: String): String {
        val target = file(relativePath)
        assertTrue(target.isFile, "Expected source file at ${target.absolutePath}")
        return target.readText().replace("\r\n", "\n")
    }

    /** Collapse all whitespace so formatting-only refactors do not break assertions. */
    fun compact(text: String): String = text.replace(Regex("\\s+"), " ").trim()

    fun assertContains(source: String, literal: String, message: String? = null) {
        assertTrue(
            compact(source).contains(compact(literal)),
            message ?: "Expected source to contain: $literal",
        )
    }

    fun assertNotContains(source: String, literal: String, message: String? = null) {
        assertTrue(
            !compact(source).contains(compact(literal)),
            message ?: "Expected source not to contain: $literal",
        )
    }

    /**
     * Slice between two markers and fail if either marker is missing (or out of order).
     *
     * Returning the whole file when a marker disappears produces false positives/negatives;
     * this helper makes that class of test bug impossible.
     */
    fun slice(source: String, startMarker: String, endMarker: String): String {
        val start = source.indexOf(startMarker)
        assertTrue(start >= 0, "Start marker not found: $startMarker")
        val afterStart = start + startMarker.length
        val end = source.indexOf(endMarker, afterStart)
        assertTrue(end >= 0, "End marker not found after start marker: $endMarker")
        return source.substring(afterStart, end)
    }

    /** Slice with markers included on both sides. */
    fun sliceInclusive(source: String, startMarker: String, endMarker: String): String {
        val start = source.indexOf(startMarker)
        assertTrue(start >= 0, "Start marker not found: $startMarker")
        val end = source.indexOf(endMarker, start + startMarker.length)
        assertTrue(end >= 0, "End marker not found after start marker: $endMarker")
        return source.substring(start, end + endMarker.length)
    }

    /** Optional slice: returns null when either marker is absent, for genuinely optional code. */
    fun optionalSlice(source: String, startMarker: String, endMarker: String): String? {
        val start = source.indexOf(startMarker)
        if (start < 0) return null
        val end = source.indexOf(endMarker, start + startMarker.length)
        if (end < 0) return null
        return source.substring(start + startMarker.length, end)
    }

    /** Fail if a marker no longer exists; useful before any source-derived numeric assertion. */
    fun requireMarker(source: String, marker: String) {
        assertTrue(source.contains(marker), "Required source marker is missing: $marker")
    }
}
