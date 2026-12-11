package com.android.purebilibili.feature.home

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.android.purebilibili.feature.home.policy.resolveHomeHeaderSettleTransition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 顶栏偏移、回弹和回顶锁共用一个所有者；协程由调用页面的生命周期管理。 */
internal class HomeHeaderScrollState(
    private val savedOffset: MutableFloatState,
    private val savedSearchOffset: MutableFloatState,
    private val savedTabsCollapsed: MutableState<Boolean>,
    private val globalScrollOffset: MutableFloatState,
) {
    var offsetPx by savedOffset
        private set

    /**
     * 搜索行收放位移：只由滚动位移累加得到，不经过回弹动画、回顶锁和顶栏隐藏策略。
     * 顶部标签行仍由 [offsetPx] 驱动，二者可独立取值（例如「仅回顶显示」与「即时」模式）。
     */
    var searchOffsetPx by savedSearchOffset
        private set
    var tabsCollapsed by savedTabsCollapsed
    private var headerSettleAnimationJob: Job? by mutableStateOf(null)
    private var headerSettleTargetPx: Float? = null
    var revealLocked by mutableStateOf(false)
        private set
    var returnTabRevealFraction by mutableStateOf<Float?>(null)
        private set
    val offsetProvider: () -> Float = { offsetPx }
    val searchOffsetProvider: () -> Float = { searchOffsetPx }
    val isSettling: Boolean get() = headerSettleAnimationJob != null || revealLocked
    val scrollToTopInProgress: Boolean get() = homeScrollToTopMutex.isLocked

    fun setOffsetImmediately(value: Float) {
        cancelSettle()
        offsetPx = value
    }

    fun setSearchOffsetImmediately(value: Float) {
        searchOffsetPx = value
    }

    /**
     * 手指/惯性位移 1:1 叠加到搜索行收放：向下滚动收缩、向上滚动展开，
     * 任意位置都是唯一中间态；越界后钳制在两端，不做额外判定或插值。
     */
    fun followSearchScroll(deltaPx: Float, collapseDistancePx: Float) {
        if (collapseDistancePx <= 0f) {
            searchOffsetPx = 0f
            return
        }
        // 先归一化到合法区间再叠加，避免外部恢复出的越界值在展开方向上留下死区。
        val currentOffsetPx = searchOffsetPx.coerceIn(-collapseDistancePx, 0f)
        searchOffsetPx = (currentOffsetPx + deltaPx).coerceIn(-collapseDistancePx, 0f)
    }

    private fun cancelSettle() {
        val previousJob = headerSettleAnimationJob
        headerSettleAnimationJob = null
        headerSettleTargetPx = null
        previousJob?.cancel()
    }

    fun reveal() {
        tabsCollapsed = false
        setOffsetImmediately(0f)
        searchOffsetPx = 0f
        globalScrollOffset.floatValue = 0f
    }

    fun animateTo(
        targetValue: Float,
        coroutineScope: CoroutineScope,
        headerSettleMotionSpec: AnimationSpec<Float>,
    ) {
        // 同方向连续拖动复用当前目标，避免即时模式每次回调都重启动画。
        if (headerSettleAnimationJob?.isActive == true && headerSettleTargetPx == targetValue) return
        val transition = resolveHomeHeaderSettleTransition(
            currentHeaderOffsetPx = offsetPx,
            targetHeaderOffsetPx = targetValue
        )
        if (!transition.shouldAnimate) {
            setOffsetImmediately(transition.targetOffsetPx)
            return
        }
        cancelSettle()
        headerSettleTargetPx = transition.targetOffsetPx
        val job = coroutineScope.launch(start = CoroutineStart.LAZY) {
            animate(
                initialValue = offsetPx,
                targetValue = transition.targetOffsetPx,
                animationSpec = headerSettleMotionSpec
            ) { value, _ ->
                offsetPx = value
            }
        }
        headerSettleAnimationJob = job
        job.invokeOnCompletion {
            if (headerSettleAnimationJob === job) {
                headerSettleAnimationJob = null
                headerSettleTargetPx = null
                // 只有当前回弹任务可更新落位状态，取消的旧任务不能覆盖新手势。
                if (!job.isCancelled && targetValue >= -0.5f) {
                    tabsCollapsed = false
                }
            }
        }
        job.start()
    }

    private val homeScrollToTopMutex = Mutex()
    suspend fun withScrollToTopLock(
        requestIsCurrent: () -> Boolean,
        settleMotionSpec: AnimationSpec<Float>? = null,
        block: suspend () -> Boolean,
    ) {
        homeScrollToTopMutex.withLock {
            if (!requestIsCurrent()) return@withLock
            revealLocked = true
            cancelSettle()
            try {
                if (!block() || !requestIsCurrent()) return@withLock
                if (settleMotionSpec != null && (offsetPx < -0.5f || searchOffsetPx < -0.5f)) {
                    coroutineScope {
                        animateTo(0f, this, settleMotionSpec)
                        headerSettleAnimationJob?.join()
                    }
                }
                if (requestIsCurrent()) reveal()
            } finally {
                returnTabRevealFraction = null
                revealLocked = false
            }
        }
    }

    /** The leading card's remaining travel also drives the search and collapsed tab reveal. */
    suspend fun followReturnToTop(
        remainingScrollPx: () -> Int?,
        scroll: suspend () -> Boolean,
    ): Boolean = coroutineScope {
        val startingOffset = offsetPx
        val startingSearchOffset = searchOffsetPx
        val revealTabs = tabsCollapsed
        if (startingOffset >= -0.5f && startingSearchOffset >= -0.5f && !revealTabs) {
            return@coroutineScope scroll()
        }
        val tracking = launch(start = CoroutineStart.UNDISPATCHED) {
            var revealDistancePx: Int? = null
            snapshotFlow(remainingScrollPx).collect { remaining ->
                if (remaining == null) return@collect
                val distance = revealDistancePx ?: remaining.coerceAtLeast(1).also { revealDistancePx = it }
                val progress = (1f - remaining.toFloat() / distance).coerceIn(0f, 1f)
                offsetPx = startingOffset * (1f - progress)
                // 搜索行与列表回顶同步展开，不在回顶终点整段跳回。
                searchOffsetPx = startingSearchOffset * (1f - progress)
                if (revealTabs) returnTabRevealFraction = progress
            }
        }
        try {
            scroll()
        } finally {
            tracking.cancel()
        }
    }
}

@Composable
internal fun rememberHomeHeaderScrollState(globalScrollOffset: MutableFloatState): HomeHeaderScrollState {
    val offset = rememberSaveable { mutableFloatStateOf(0f) }
    val searchOffset = rememberSaveable { mutableFloatStateOf(0f) }
    val tabsCollapsed = rememberSaveable { mutableStateOf(false) }
    return remember(offset, searchOffset, tabsCollapsed, globalScrollOffset) {
        HomeHeaderScrollState(offset, searchOffset, tabsCollapsed, globalScrollOffset)
    }
}
