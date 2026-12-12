package com.android.purebilibili.core.filter

import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.ContentFilterSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 原始状态保留分页及交互语义；只有数据或规则变化才生成展示状态。 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
internal fun <S> StateFlow<S>.contentFiltered(
    scope: CoroutineScope,
    rules: Flow<ContentFilterSnapshot> = ContentFilterRules.current.filterNotNull(),
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    project: suspend (S, ContentFilterSnapshot) -> S,
): StateFlow<S> = combine(this, rules) { state, rules ->
    state to rules
}.mapLatest { (state, rules) ->
    withContext(dispatcher) {
        project(state, rules).also { currentCoroutineContext().ensureActive() }
    }
}.stateIn(scope, SharingStarted.Eagerly, value)

/**
 * 与 [contentFiltered] 同源的同步投影：状态机的 `.value` 必须立即反映"当前原始状态的过滤结果"。
 *
 * 评论区的展示状态是分页、本地回显、会话覆盖等多次写入累积出来的，读取方（断言、一帧内的读取）
 * 拿不到最新投影就会出现"本地刚发出的回复晚一拍才可见"或"规则未装载时整段内容消失"。
 * 因此 [StateFlow.value] 同步计算（按原始状态与规则实例记忆，重复读取无额外开销），
 * 只有收集路径仍按 [dispatcher] 交给后台线程过滤。
 *
 * 投影函数因此必须是无挂起的纯函数；需要挂起或有序探测的调用方继续用 [contentFiltered]。
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
internal fun <S : Any> StateFlow<S>.contentFilteredState(
    scope: CoroutineScope,
    rules: Flow<ContentFilterSnapshot?>,
    dispatcher: CoroutineDispatcher,
    project: (S, ContentFilterSnapshot) -> S,
): StateFlow<S> = FilteredStateFlow(this, rules, scope, dispatcher, project)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
private class FilteredStateFlow<S : Any>(
    private val raw: StateFlow<S>,
    rules: Flow<ContentFilterSnapshot?>,
    scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher,
    private val project: (S, ContentFilterSnapshot) -> S,
) : StateFlow<S> {

    /** 规则装载前按直通处理：此时没有已知规则，读取方看到原始内容而不是空表。 */
    private val latestRules = MutableStateFlow(ContentFilterSnapshot.PASSTHROUGH)

    init {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            rules.filterNotNull().collect { latestRules.value = it }
        }
    }

    private class Projection<S>(val source: S, val rules: ContentFilterSnapshot, val result: S)

    @Volatile
    private var cached: Projection<S>? = null
    private val projectionLock = Any()

    private fun cachedResult(source: S, rules: ContentFilterSnapshot): S? =
        cached?.takeIf { it.source === source && it.rules === rules }?.result

    private fun projectFor(source: S, rules: ContentFilterSnapshot): S {
        cachedResult(source, rules)?.let { return it }
        return synchronized(projectionLock) {
            cachedResult(source, rules) ?: project(source, rules).also {
                cached = Projection(source, rules, it)
            }
        }
    }

    override val value: S
        get() = projectFor(raw.value, latestRules.value)

    override val replayCache: List<S> get() = listOf(value)

    override suspend fun collect(collector: FlowCollector<S>): Nothing {
        combine(raw, latestRules) { source, snapshot -> source to snapshot }
            .mapLatest { (source, snapshot) ->
                withContext(dispatcher) {
                    projectFor(source, snapshot).also { currentCoroutineContext().ensureActive() }
                }
            }
            .distinctUntilChanged()
            .collect(collector)
        // StateFlow 的契约是永不结束：上游若真的结束，说明使用者把一次性流当成了状态流。
        throw IllegalStateException("StateFlow collect must not complete")
    }
}

/** 每个当前列表只保留一次投影；点赞、加载标志等更新不重新扫描同一份列表。 */
internal class ContentListProjection<T : Any> {
    private var source: List<T>? = null
    private var rules: ContentFilterSnapshot? = null
    private var result: List<T> = emptyList()

    fun filter(items: List<T>, snapshot: ContentFilterSnapshot, keep: (T) -> Boolean): List<T> {
        return project(items, snapshot) { it.takeIf(keep) }
    }

    fun project(items: List<T>, snapshot: ContentFilterSnapshot, transform: (T) -> T?): List<T> {
        if (items === source && snapshot == rules) return result
        val filtered = items.mapNotNull(transform)
        result = if (filtered == items) items else filtered
        source = items
        rules = snapshot
        return result
    }
}