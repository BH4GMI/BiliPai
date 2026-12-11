package com.android.purebilibili.core.store

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 发送评论与回复的可用性。
 *
 * 关闭时所有评论、回复的发送入口都不再渲染或展开，评论列表保持只读；
 * 键与默认值统一由 [SettingsManager] 提供，界面只消费结果。
 */
@Composable
fun rememberCommentPostingEnabled(): Boolean {
    val context = LocalContext.current.applicationContext
    val enabledFlow = remember(context) { SettingsManager.getCommentPostingEnabled(context) }
    val enabled by enabledFlow.collectAsStateWithLifecycle(initialValue = false)
    return enabled
}
