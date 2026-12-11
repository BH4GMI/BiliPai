package com.android.purebilibili.feature.home

import androidx.compose.runtime.*
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** 返回交互立即恢复；仅保留现有的卡片进场保护窗和结束通知。 */
@Composable
internal fun HomeVideoReturnEffects(
    state: HomeReturnState,
    pageOnScreen: Boolean,
    isReturningFromVideoDetail: Boolean,
    returnAnimationSuppressionDurationMs: Long,
    onReturnAnimationConsumed: () -> Unit,
) {
    val latestOnConsumed by rememberUpdatedState(onReturnAnimationConsumed)
    val windowLifecycle = (LocalActivity.current as? LifecycleOwner)?.lifecycle
        ?: LocalLifecycleOwner.current.lifecycle
    val lifecycleState by windowLifecycle.currentStateAsState()
    val sourceVisible = pageOnScreen && lifecycleState.isAtLeast(Lifecycle.State.RESUMED) &&
        LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(state, sourceVisible) {
        state.onHomeVisibilityChanged(sourceVisible)
    }
    // 连续打开独立播放窗口时，返回标记可能一直为 true；重新曝光后必须重启完成通知。
    LaunchedEffect(state, sourceVisible, isReturningFromVideoDetail, returnAnimationSuppressionDurationMs) {
        if (!sourceVisible || !isReturningFromVideoDetail) return@LaunchedEffect
        state.finishVideoReturn(returnAnimationSuppressionDurationMs) {
            latestOnConsumed()
        }
    }
}

/** 生命周期只恢复非视频入口的底栏，不再维护已取消的顶栏延迟任务。 */
@Composable
internal fun HomeReturnLifecycleEffect(
    state: HomeReturnState,
    useSideNavigation: Boolean,
    bottomBarVisible: Boolean,
    onBottomBarVisibleChange: (Boolean) -> Unit,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val visible by rememberUpdatedState(bottomBarVisible)
    val setVisible by rememberUpdatedState(onBottomBarVisibleChange)
    DisposableEffect(lifecycle, state, useSideNavigation) {
        if (useSideNavigation) return@DisposableEffect onDispose { }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START && !visible && !state.videoNavigationInProgress) {
                setVisible(true)
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
}
