package com.android.purebilibili

import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.ContentFilterScope
import com.android.purebilibili.core.store.ContentFilterSnapshot
import com.android.purebilibili.data.model.response.ReplyContent
import com.android.purebilibili.data.model.response.ReplyData
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.repository.CommentRepository
import com.android.purebilibili.feature.video.viewmodel.SubReplyUiState
import com.android.purebilibili.feature.video.viewmodel.VideoCommentViewModel
import com.android.purebilibili.feature.video.viewmodel.filteredSubReplies
import io.mockk.unmockkAll
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * 评论投影与仓库夹具的契约。
 *
 * 这些用例覆盖 C1 的负向条件：规则迟到、规则二次到达、根回复保留，
 * 以及"仓库桩按真实签名匹配"——尾参不符必须直接失败，不能静默返回旧数据。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CommentProjectionRulesTest {
    private val dispatcher = StandardTestDispatcher()
    private val root = ReplyItem(rpid = 10L, oid = 1001L, content = ReplyContent(message = "楼层本身"))
    private val leaked = ReplyItem(rpid = 20L, root = 10L, content = ReplyContent(message = "这里包含剧透内容"))
    private val normal = ReplyItem(rpid = 21L, root = 10L, content = ReplyContent(message = "正常回复"))

    @AfterEach
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `rules that arrive late reveal content instead of hiding it`() = runTest(dispatcher) {
        val rules = MutableStateFlow<ContentFilterSnapshot?>(null)
        val state = MutableStateFlow(
            SubReplyUiState(visible = true, rootReply = root, items = listOf(leaked, normal).toImmutable())
        )
        val displayed = state.filteredSubReplies(backgroundScope, rules, dispatcher)

        // 规则尚未装载：按直通显示原始内容，而不是空表。
        assertEquals(listOf(20L, 21L), displayed.value.items.map { it.rpid })
        assertEquals(20L, displayed.value.rootReply?.rpid?.plus(10L))

        rules.value = ContentFilterSnapshot(
            keywords = listOf("剧透"),
            scopes = setOf(ContentFilterScope.COMMENT),
            keywordFilteringEnabled = true,
        )
        dispatcher.scheduler.runCurrent()

        assertEquals(listOf(21L), displayed.value.items.map { it.rpid })
        // 投影是只读视图：原始状态不被改写。
        assertEquals(listOf(20L, 21L), state.value.items.map { it.rpid })
    }

    @Test
    fun `later rules replace the earlier projection result`() = runTest(dispatcher) {
        val rules = MutableStateFlow<ContentFilterSnapshot?>(
            ContentFilterSnapshot(
                keywords = listOf("剧透"),
                scopes = setOf(ContentFilterScope.COMMENT),
                keywordFilteringEnabled = true,
            )
        )
        val state = MutableStateFlow(
            SubReplyUiState(visible = true, rootReply = root, items = listOf(leaked, normal).toImmutable())
        )
        val displayed = state.filteredSubReplies(backgroundScope, rules, dispatcher)
        assertEquals(listOf(21L), displayed.value.items.map { it.rpid })

        rules.value = ContentFilterSnapshot(
            keywords = listOf("正常"),
            scopes = setOf(ContentFilterScope.COMMENT),
            keywordFilteringEnabled = true,
        )
        dispatcher.scheduler.runCurrent()

        assertEquals(listOf(20L), displayed.value.items.map { it.rpid })
    }

    @Test
    fun `thread root survives goods filtering so the floor stays addressable`() = runTest(dispatcher) {
        val goodsRoot = root.copy(content = ReplyContent(message = "商品 https://gaoneng.bilibili.com/tetris/1"))
        val goodsChild = ReplyItem(rpid = 22L, root = 10L, content = ReplyContent(message = "https://gaoneng.bilibili.com/tetris/2"))
        val rules = MutableStateFlow<ContentFilterSnapshot?>(ContentFilterSnapshot(blockGoodsReplies = true))
        val state = MutableStateFlow(
            SubReplyUiState(visible = true, rootReply = goodsRoot, items = listOf(goodsChild, normal).toImmutable())
        )
        val displayed = state.filteredSubReplies(backgroundScope, rules, dispatcher)

        // 楼层根回复豁免带货过滤：否则打开楼中楼会连"这是哪个楼层"都失去依据。
        assertNotNull(displayed.value.rootReply, "楼层根回复必须保留，否则会话失去定位入口")
        assertEquals(10L, displayed.value.rootReply?.rpid)
        // 根回复之外的商品评论仍然被过滤。
        assertEquals(listOf(21L), displayed.value.items.map { it.rpid })
    }

    @Test
    fun `repository stub only matches the real display filter contract`() = runTest(dispatcher) {
        CommentRepositoryFixture.stubCommentRepository(
            mainPage = { _, _, _, _, _, _, _, _ ->
                Result.success(ReplyData(replies = listOf(ReplyItem(rpid = 7_777L))))
            },
        )
        val matched = CommentRepository.getMobileCommentsForSubject(
            oid = 1L, type = 1, page = 1, ps = 20, mode = 3,
            continuation = null, fallbackOnMissingLocation = false, expectedCount = 0,
            applyDisplayFilter = false, continueAfterGoodsFilter = true,
        )
        assertEquals(
            listOf(7_777L),
            matched.getOrThrow().replies?.map { it.rpid },
            "视图层读取契约（仓库不再二次过滤、商品过滤后续页）必须由夹具作答",
        )

        // 仓库自己再过滤一遍（applyDisplayFilter = true）就不是视图层读取了，夹具不能替它作答。
        val undeclared = runCatching {
            CommentRepository.getMobileCommentsForSubject(
                oid = 1L, type = 1, page = 1, ps = 20, mode = 3,
                continuation = null, fallbackOnMissingLocation = false, expectedCount = 0,
                applyDisplayFilter = true, continueAfterGoodsFilter = false,
            )
        }
        // 未声明的参数组合必须立刻失败，不能悄悄落回真实仓库（那会变成网络请求）。
        assertTrue(undeclared.isFailure, "未声明调用必须直接失败；实际为 " + undeclared.getOrNull())
        assertTrue(
            undeclared.exceptionOrNull() is IllegalStateException,
            "应报未声明组合，实际为 " + undeclared.exceptionOrNull(),
        )
    }
}

private fun <T> List<T>.toImmutable(): kotlinx.collections.immutable.ImmutableList<T> =
    kotlinx.collections.immutable.persistentListOf<T>().addAll(this)
