package com.android.purebilibili.feature.video.viewmodel

import com.android.purebilibili.core.filter.contentFilteredState
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.ContentFilterSnapshot
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.repository.AiReplyDetector
import com.android.purebilibili.data.repository.ReplyContentFilter
import com.android.purebilibili.data.repository.RepeatedReplyDetector
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull

internal class ReplyListProjection(private val foldDetectedReplies: Boolean = false) {
    private val detector = AiReplyDetector()
    private val repeatedDetector = RepeatedReplyDetector()

    data class Content(
        val items: List<ReplyItem>,
        val baseItems: List<ReplyItem> = emptyList(),
        val root: ReplyItem? = null,
        val anchor: ReplyItem? = null,
    )

    private class Projection(
        val source: Content,
        val rules: ContentFilterSnapshot,
        val author: Long,
        val viewer: Long,
        val keepsThreadContext: Boolean,
        val output: Content,
    )

    private var cached: Projection? = null

    fun project(
        items: List<ReplyItem>,
        snapshot: ContentFilterSnapshot,
        upMid: Long = 0L,
    ): List<ReplyItem> = project(Content(items), snapshot, upMid).items

    @Synchronized
    fun project(
        content: Content,
        snapshot: ContentFilterSnapshot,
        upMid: Long = 0L,
        currentMid: Long = TokenManager.accountIdentity.value.mid ?: 0L,
        keepThreadContext: Boolean = false,
    ): Content {
        val entry = cached
        val previous = entry?.source
        if (previous != null && previous.items === content.items && previous.baseItems === content.baseItems &&
            previous.root === content.root && previous.anchor === content.anchor &&
            entry.rules == snapshot && entry.author == upMid && entry.viewer == currentMid &&
            entry.keepsThreadContext == keepThreadContext
        ) return entry.output

        val evidence = content.items.asSequence() + content.baseItems.asSequence() +
            sequenceOf(content.root, content.anchor).filterNotNull()
        val filter = ReplyContentFilter(
            snapshot, evidence, upMid, currentMid, foldDetectedReplies, detector, repeatedDetector, recordHits = true,
        )
        val output = Content(
            items = filter.filter(content.items),
            baseItems = filter.filter(content.baseItems),
            root = content.root?.let { filter.filter(it, keepThreadContext, isThreadRoot = keepThreadContext) },
            anchor = content.anchor?.let { filter.filter(it, keepThreadContext) },
        )
        cached = Projection(content, snapshot, upMid, currentMid, keepThreadContext, output)
        return output
    }
}

/**
 * 评论投影。规则流与调度器由 ViewModel 透传进来：
 * 默认取 [ContentFilterRules.current]（生产 DataStore 规则）与 [Dispatchers.Default]；
 * 单测注入确定规则与测试调度器，避免依赖进程级 DataStore。
 */
internal fun StateFlow<CommentUiState>.filteredComments(
    scope: CoroutineScope,
    rules: Flow<ContentFilterSnapshot?> = ContentFilterRules.current,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
): StateFlow<CommentUiState> {
    val replies = ReplyListProjection(foldDetectedReplies = true)
    return contentFilteredState(scope, rules, dispatcher) { state, rules ->
        val content = replies.project(ReplyListProjection.Content(state.replies), rules, state.upMid, state.currentMid)
        state.copy(replies = content.items.toImmutableList())
    }
}

internal fun StateFlow<SubReplyUiState>.filteredSubReplies(
    scope: CoroutineScope,
    rules: Flow<ContentFilterSnapshot?> = ContentFilterRules.current,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
): StateFlow<SubReplyUiState> {
    val replies = ReplyListProjection(foldDetectedReplies = true)
    return contentFilteredState(scope, rules, dispatcher) { state, rules ->
        val content = replies.project(
            ReplyListProjection.Content(state.items, state.baseItems, state.rootReply, state.conversationAnchor),
            rules,
            state.upMid,
            keepThreadContext = true,
        )
        state.copy(
            items = content.items.toImmutableList(),
            baseItems = content.baseItems.toImmutableList(),
            rootReply = content.root,
            conversationAnchor = content.anchor,
        )
    }
}
