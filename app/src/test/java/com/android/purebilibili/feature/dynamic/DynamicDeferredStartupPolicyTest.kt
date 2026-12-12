package com.android.purebilibili.feature.dynamic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DynamicDeferredStartupPolicyTest {
    @Test
    fun coldStartShowsLoadingInsteadOfEmptyFeedBeforeActivation() {
        val state = createDynamicStartupUiState()
        val presentation = resolveDynamicPagePresentation(state, 0, null)

        assertEquals("all", state.timelineRequestType)
        assertTrue(state.isLoading)
        assertTrue(presentation.items.isEmpty())
        assertTrue(presentation.isLoading)
        assertNull(presentation.error)
    }

    @Test
    fun restoredTimelineTabStartsLoadingBeforeActivation() {
        for (selectedTab in 1..3) {
            val state = createDynamicStartupUiState(selectedTab)
            val presentation = resolveDynamicPagePresentation(state, selectedTab, null)

            assertEquals(resolveDynamicFeedRequestType(selectedTab), state.timelineRequestType)
            assertTrue(state.isLoading)
            assertTrue(presentation.items.isEmpty())
            assertTrue(presentation.isLoading)
            assertNull(presentation.error)
        }
    }

    @Test
    fun userSelectionFeedShowsUserLoadingInsteadOfTimelineLoading() {
        // 动态分类只有 0..3（全部/投稿/番剧/专栏），旧的 4 号「UP/关注」tab 已由作者选择流取代：
        // 选中作者后页面读取 userIsLoading，不再展示时间线 loading。
        for (selectedTab in listOf(0, 1, 3)) {
            val state = createDynamicStartupUiState(selectedTab)
            val presentation = resolveDynamicPagePresentation(state, selectedTab, selectedUserId = 42L)

            assertTrue(presentation.isSelectedUserFeed, "tab $selectedTab should use the author feed")
            assertFalse(presentation.isLoading, "tab $selectedTab must not show timeline loading")
            assertTrue(state.isLoading, "timeline loading is still set until the author feed reports")
        }

        // 番剧 tab 不进入作者流，仍走时间线 presentation。
        val pgc = resolveDynamicPagePresentation(createDynamicStartupUiState(2), 2, selectedUserId = 42L)
        assertFalse(pgc.isSelectedUserFeed)
    }

    @Test
    fun successfulEmptyResponseEndsStartupLoading() {
        val initialState = createDynamicStartupUiState()
        val state = updateDynamicTimelinePage(initialState, "all") { page ->
            resolveDynamicTimelinePageAfterSuccess(
                currentPage = page,
                incomingItems = emptyList(),
                isRefresh = true,
                incrementalRefreshEnabled = false,
                hasMore = false,
            )
        }
        val presentation = resolveDynamicPagePresentation(state, 0, null)

        assertTrue(presentation.items.isEmpty())
        assertFalse(presentation.isLoading)
        assertFalse(presentation.hasMore)
        assertNull(presentation.error)
    }

    @Test
    fun failedInitialRequestEndsStartupLoadingAndShowsError() {
        val initialState = createDynamicStartupUiState(1)
        val state = updateDynamicTimelinePage(initialState, "video") { page ->
            resolveDynamicTimelinePageAfterFailure(
                currentPage = page,
                errorMessage = "network unavailable",
                refresh = true,
            )
        }
        val presentation = resolveDynamicPagePresentation(state, 1, null)

        assertFalse(presentation.isLoading)
        assertEquals("network unavailable", presentation.error)
        assertEquals(DynamicFeedErrorSource.INITIAL_LOAD, state.errorSource)
    }

    @Test
    fun sameAccountWithNoRequestCanUseCachePlaceholder() {
        assertTrue(shouldApplyDeferredDynamicCache(true, null, null, false))
    }

    @Test
    fun switchingAccountsDuringCacheReadRejectsOldCache() {
        assertFalse(shouldApplyDeferredDynamicCache(false, null, null, false))
    }

    @Test
    fun newerTimelineRequestRejectsCacheEvenBeforeItReturnsItems() {
        assertFalse(shouldApplyDeferredDynamicCache(true, null, 1L, false))
        assertFalse(shouldApplyDeferredDynamicCache(true, 1L, 2L, false))
    }

    @Test
    fun requestAlreadyStartedBeforeCacheReadKeepsItsLoadingState() {
        assertFalse(shouldApplyDeferredDynamicCache(true, 1L, 1L, false))
    }

    @Test
    fun existingTimelineItemsCannotBeOverwrittenByStartupCache() {
        assertFalse(shouldApplyDeferredDynamicCache(true, null, null, true))
    }
}
