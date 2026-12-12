package com.android.purebilibili.feature.home

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import com.android.purebilibili.feature.home.policy.HomeFeedScrollAnchor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HomeReturnStateTest {
    /** 与 rememberHomeReturnState 使用同一引用相等策略，等值新对象也必须写入。 */
    private fun testAnchorState() =
        mutableStateOf<HomeFeedScrollAnchor?>(null, referentialEqualityPolicy())

    private fun anchor(index: Int) = HomeFeedScrollAnchor(
        category = HomeCategory.RECOMMEND,
        popularSubCategory = PopularSubCategory.COMPREHENSIVE,
        firstVisibleItemIndex = index,
        firstVisibleItemScrollOffset = 24,
        headerOffsetPx = -64f,
    )

    @Test
    fun repeatedReturnsWithoutDetailNotificationRestoreCardClicks() {
        val state = HomeReturnState(testAnchorState())
        repeat(4) { index ->
            state.beginVideoNavigation(anchor(index))
            assertTrue(state.videoNavigationInProgress)
            state.onHomeVisibilityChanged(false)
            assertTrue(state.videoNavigationInProgress)
            // 其他播放页面返回时没有调用 finishVideoReturn。
            state.onHomeVisibilityChanged(true)
            assertTrue(state.contentInteractionRestored)
        }
    }

    @Test
    fun stillVisibleHomeDoesNotReleaseTheClickGuardBeforeNavigationLeaves() {
        val state = HomeReturnState(testAnchorState())
        state.beginVideoNavigation(anchor(1))
        state.onHomeVisibilityChanged(true)
        assertTrue(state.videoNavigationInProgress)
        state.onHomeVisibilityChanged(false)
        state.onHomeVisibilityChanged(true)
        state.beginVideoNavigation(anchor(2))
        state.onHomeVisibilityChanged(true)
        assertTrue(state.videoNavigationInProgress)
    }

    @Test
    fun hiddenPageDoesNotReplaceTheClickTimeAnchorAndOldRestoreCannotClearTheNextClick() = runTest {
        val state = HomeReturnState(testAnchorState())
        val clickedAnchor = anchor(7)
        state.beginVideoNavigation(clickedAnchor)
        val firstGeneration = state.requestGeneration
        state.freezeAnchorIfMissing(anchor(12))
        assertSame(clickedAnchor, state.pendingAnchor)
        assertTrue(state.finishVideoReturn(0) { })

        // 同一位置再次点击也属于新的恢复请求，不能按数据相等消费旧请求。
        val nextAnchor = clickedAnchor.copy()
        state.beginVideoNavigation(nextAnchor)
        assertEquals(firstGeneration + 1, state.requestGeneration)
        // 旧代号的消费必须被拒绝，否则新点击的锚点会被上一轮恢复清空。
        state.consumeAnchor(clickedAnchor, firstGeneration)
        assertSame(nextAnchor, state.pendingAnchor)
        state.consumeAnchor(nextAnchor, state.requestGeneration)
        assertNull(state.pendingAnchor)
    }

    @Test
    fun repeatedClicksOnTheSameReferenceStillStartANewRequest() {
        val state = HomeReturnState(testAnchorState())
        val clickedAnchor = anchor(3)
        state.beginVideoNavigation(clickedAnchor)
        val firstGeneration = state.requestGeneration
        state.beginVideoNavigation(clickedAnchor)

        assertTrue(state.requestGeneration > firstGeneration)
        state.consumeAnchor(clickedAnchor, firstGeneration)
        assertSame(clickedAnchor, state.pendingAnchor)
        state.consumeAnchor(clickedAnchor, state.requestGeneration)
        assertNull(state.pendingAnchor)
    }

    @Test
    fun aRestoredSessionKeepsCoordinatesButStartsGenerationFromTheNewLifecycle() {
        // 进程重建后坐标来自保存器；运行期代号从 0 重新起算，旧代号不会误消费新锚点。
        val restored = HomeReturnState(testAnchorState().also { it.value = anchor(5) })

        assertEquals(0L, restored.requestGeneration)
        assertEquals(5, restored.pendingAnchor?.firstVisibleItemIndex)
        restored.freezeAnchorIfMissing(anchor(9))
        assertEquals(5, restored.pendingAnchor?.firstVisibleItemIndex)
        restored.beginVideoNavigation(anchor(9))
        assertEquals(1L, restored.requestGeneration)
        assertEquals(9, restored.pendingAnchor?.firstVisibleItemIndex)
    }

    @Test
    fun aNewVideoDuringTheReturnWindowSuppressesOnlyTheOldCompletion() = runTest {
        val state = HomeReturnState(testAnchorState())
        var completions = 0
        state.beginVideoNavigation(anchor(3))
        val oldReturn = async { state.finishVideoReturn(400) { completions++ } }
        runCurrent()
        assertTrue(state.contentInteractionRestored)
        assertFalse(state.videoNavigationInProgress)

        advanceTimeBy(100)
        state.beginVideoNavigation(anchor(9))
        assertFalse(state.contentInteractionRestored)
        assertFalse(oldReturn.await())
        assertEquals(0, completions)
        assertTrue(state.videoNavigationInProgress)

        val nextReturn = async { state.finishVideoReturn(400) { completions++ } }
        runCurrent()
        assertTrue(state.contentInteractionRestored)
        assertTrue(nextReturn.await())
        assertEquals(1, completions)
    }
}
