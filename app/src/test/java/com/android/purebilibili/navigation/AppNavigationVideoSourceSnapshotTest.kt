package com.android.purebilibili.navigation

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Guards the source handoff across the navigation callbacks, which are local to composition. */
class AppNavigationVideoSourceSnapshotTest {

    private fun navigationSource(): String = SourceTextAssertions.read(APP_NAVIGATION)

    /** 路由入口：解析路由后到公开包装之前的全部逻辑。 */
    private fun routeEntry(): String = SourceTextAssertions.slice(
        navigationSource(),
        "fun navigateToVideoRouteInNavigation3(",
        "fun navigateToVideoInNavigation3Impl(",
    )

    /** bvid 入口：真正执行离线分流、方向分流和提交的实现体。 */
    private fun videoEntry(): String = SourceTextAssertions.slice(
        navigationSource(),
        "fun navigateToVideoInNavigation3Impl(",
        "val latestNavigateToVideo = rememberUpdatedState(",
    )

    @Test
    fun clickSourceIsCapturedBeforeEitherEntryPointCanSuspend() {
        for (entry in listOf(routeEntry(), videoEntry())) {
            val capture = entry.indexOf(
                "val transitionSession = pendingTransitionSession ?: captureVideoCardNavigationSession(",
            )
            assertTrue(capture >= 0, "Each entry must preserve the click-time source")
            assertTrue(capture < entry.indexOf("coroutineScope.launch"))
            assertTrue(capture < entry.indexOf("resolvePortraitStoryNavigationSeed("))
        }
    }

    @Test
    fun directionAndOfflineDelegationsCarryTheSameClickSession() {
        val source = SourceTextAssertions.slice(
            navigationSource(),
            "fun navigateToVideoRouteInNavigation3(",
            "val latestNavigateToVideo = rememberUpdatedState(",
        )
        val delegatedCalls = DELEGATED_VIDEO_ENTRY.findAll(source).map { match ->
            var depth = 1
            var end = match.range.last + 1
            while (depth > 0 && end < source.length) {
                when (source[end++]) {
                    '(' -> depth++
                    ')' -> depth--
                }
            }
            assertEquals(0, depth, "Delegated video call must be a balanced expression")
            source.substring(match.range.first, end)
        }.toList()

        // 方向分流（竖屏故事）、离线重试与路由委托都必须透传点击时冻结的会话，
        // 不再硬编码调用点数量：新增分支也必须携带同一份来源。
        assertTrue(delegatedCalls.isNotEmpty(), "Video navigation must delegate at least once")
        assertTrue(delegatedCalls.any { it.contains("navigateToPortraitStoryInNavigation3(") })
        assertTrue(delegatedCalls.any { it.contains("navigateToVideoRouteInNavigation3(") })
        assertTrue(delegatedCalls.any { it.contains("navigateToVideoInNavigation3Impl(") })
        delegatedCalls.forEach { call ->
            assertTrue(
                call.contains("pendingTransitionSession = transitionSession,"),
                "Every delegated video navigation must carry the frozen click session: $call",
            )
        }
    }

    @Test
    fun committedRouteUsesTheFrozenSourceRatherThanRecapturingThePreviousHomeCard() {
        val commit = routeEntry()
            .substringAfter("if (!fromExternalLink && !canNavigate(false)) return")
        assertFalse(commit.contains("CardPositionManager."))
        assertTrue(commit.contains("session = transitionSession,"))
        assertTrue(commit.contains("sourceRoute = transitionSession.sourceRoute,"))
    }

    private companion object {
        const val APP_NAVIGATION =
            "app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt"

        val DELEGATED_VIDEO_ENTRY = Regex(
            """(?<!fun )(?:navigateToVideoRouteInNavigation3|navigateToVideoInNavigation3Impl|""" +
                """navigateToPortraitStoryInNavigation3)\(""",
        )
    }
}
