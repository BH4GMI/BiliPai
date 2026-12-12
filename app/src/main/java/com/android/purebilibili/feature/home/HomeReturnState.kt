package com.android.purebilibili.feature.home

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.android.purebilibili.feature.home.policy.HomeFeedScrollAnchor
import com.android.purebilibili.feature.home.policy.HomeFeedScrollAnchorSaver
import kotlinx.coroutines.delay

/** 首页只保留自己的视口和交互状态，详情返回会话仍由导航层通知。 */
internal class HomeReturnState(private val anchorState: MutableState<HomeFeedScrollAnchor?>) {
    var pendingAnchor by anchorState
        private set
    var videoNavigationInProgress by mutableStateOf(false)
        private set

    /**
     * 每个恢复请求的运行期代号。每次有效点击（包括坐标完全相同的新点击）都会递增，
     * 用于拒绝过期消费：等值的新锚点不能被旧请求的 consume/scroll 清掉。
     */
    var requestGeneration: Long = 0L
        private set
    private var navigationGeneration = 0L
    private var leftHomeDuringVideoNavigation = false
    val contentInteractionRestored: Boolean get() = !videoNavigationInProgress

    fun freezeAnchorIfMissing(anchor: HomeFeedScrollAnchor) {
        if (pendingAnchor == null) pendingAnchor = anchor
    }

    fun beginVideoNavigation(anchor: HomeFeedScrollAnchor? = null) {
        requestGeneration++
        if (anchor != null) pendingAnchor = anchor
        navigationGeneration++
        leftHomeDuringVideoNavigation = false
        videoNavigationInProgress = true
    }

    /** 视频入口可能转向其他播放页面；恢复点击不能只依赖详情页返回通知。 */
    fun onHomeVisibilityChanged(visible: Boolean) {
        if (!visible && videoNavigationInProgress) {
            leftHomeDuringVideoNavigation = true
        } else if (visible && leftHomeDuringVideoNavigation) {
            videoNavigationInProgress = false
            leftHomeDuringVideoNavigation = false
        }
    }

    /** 保护窗不阻塞交互；期间再次打开视频会使旧结束通知失效。 */
    suspend fun finishVideoReturn(protectionDurationMs: Long, onConsumed: () -> Unit): Boolean {
        videoNavigationInProgress = false
        val generation = navigationGeneration
        delay(protectionDurationMs)
        if (generation != navigationGeneration || videoNavigationInProgress) return false
        onConsumed()
        return true
    }

    /** 只消费当前代号对应的锚点；过期请求（含等值新点击）不得清空新请求。 */
    fun consumeAnchor(anchor: HomeFeedScrollAnchor, generation: Long) {
        if (generation != requestGeneration) return
        if (pendingAnchor === anchor) pendingAnchor = null
    }
}

@Composable
internal fun rememberHomeReturnState(): HomeReturnState {
    // 引用相等策略：坐标相同的新点击必须写入新引用，否则等值旧锚点会被误当成同一个恢复请求。
    val anchor = rememberSaveable(
        stateSaver = HomeFeedScrollAnchorSaver,
        init = { mutableStateOf<HomeFeedScrollAnchor?>(null, referentialEqualityPolicy()) },
    )
    return remember(anchor) { HomeReturnState(anchor) }
}
