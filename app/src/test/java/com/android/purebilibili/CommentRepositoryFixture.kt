package com.android.purebilibili

import com.android.purebilibili.core.store.ContentFilterSnapshot
import com.android.purebilibili.data.model.response.CommentMainListContinuation
import com.android.purebilibili.data.model.response.ReplyData
import com.android.purebilibili.data.repository.CommentRepository
import io.mockk.coEvery
import io.mockk.mockkObject
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 评论相关测试共用的仓库夹具。
 *
 * 三条读取路径在视图层都显式传 `applyDisplayFilter = false`（展示过滤统一由
 * `CommentContentProjection` 做），主楼分页还显式要求 `continueAfterGoodsFilter = true`
 * 才能在被商品评论截断后继续续页。夹具按真实签名完整匹配这些尾参：
 * 参数组合一旦被改回默认值，这里会立刻抛错，而不是悄悄走真实仓库。
 *
 * 注意 `mockkObject` 是 spy 语义：没有命中任何桩的调用会落到真实实现并发起网络请求。
 * 所以每类读取都先注册一个"兜底拒绝"桩，任何未声明的参数组合都直接失败。
 *
 * 桩只把调用方真正需要的字段交给 lambda；需要别的字段时改对应 lambda 即可。
 */
internal object CommentRepositoryFixture {

    /** 主楼分页：oid、type、page、ps、mode、continuation、fallbackOnMissingLocation、expectedCount。 */
    typealias MainPageStub =
        suspend (Long, Int, Int, Int, Int, CommentMainListContinuation?, Boolean, Int) -> Result<ReplyData>

    /** 楼中楼分页：oid、type、rootId、mode、paginationOffset、targetReplyId、supplementLocations。 */
    typealias ThreadPageStub =
        suspend (Long, Int, Long, Int, String?, Long, Boolean) -> Result<ReplyData>

    /** 对话分页：oid、type、rootId、dialogId、page、paginationOffset。 */
    typealias DialogPageStub = suspend (Long, Int, Long, Long, Int, String?) -> Result<ReplyData>

    fun stubCommentRepository(
        mainPage: MainPageStub = { _, _, _, _, _, _, _, _ ->
            Result.success(ReplyData(replies = emptyList()))
        },
        /** 评论搜索（`fullSearchReplies`）走 `continueAfterGoodsFilter = false` 的第一页读取。 */
        searchPage: MainPageStub = mainPage,
        threadPage: ThreadPageStub = { _, _, _, _, _, _, _ ->
            Result.success(ReplyData(replies = emptyList()))
        },
        dialogPage: DialogPageStub = { _, _, _, _, _, _ ->
            Result.success(ReplyData(replies = emptyList()))
        },
    ) {
        mockkObject(CommentRepository)
        stubUndeclaredFallbacks()
        coEvery {
            CommentRepository.getMobileCommentsForSubject(
                any(), any(), any(), any(), any(), any(), any(), any(), false, true,
            )
        } coAnswers {
            mainPage(arg(0), arg(1), arg(2), arg(3), arg(4), arg(5), arg(6), arg(7))
        }
        coEvery {
            CommentRepository.getMobileCommentsForSubject(
                any(), any(), any(), any(), any(), any(), any(), any(), false, false,
            )
        } coAnswers {
            searchPage(arg(0), arg(1), arg(2), arg(3), arg(4), arg(5), arg(6), arg(7))
        }
        coEvery {
            CommentRepository.getMobileSortedSubCommentsForSubject(
                any(), any(), any(), any(), any(), any(), any(), false,
            )
        } coAnswers {
            threadPage(arg(0), arg(1), arg(2), arg(3), arg(4), arg(5), arg(6))
        }
        coEvery {
            CommentRepository.getDialogCommentsForSubject(
                any(), any(), any(), any(), any(), any(), false,
            )
        } coAnswers {
            dialogPage(arg(0), arg(1), arg(2), arg(3), arg(4), arg(5))
        }
    }

    /**
     * 兜底拒绝桩：必须比具体桩先注册（MockK 以最后注册的匹配桩为准）。
     * 少了它，默认实参调用会绕过 mock 直接访问 B 站接口，单测变成网络测试。
     */
    private fun stubUndeclaredFallbacks() {
        coEvery {
            CommentRepository.getMobileCommentsForSubject(
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
            )
        } coAnswers {
            undeclared("getMobileCommentsForSubject", "applyDisplayFilter=${arg<Boolean>(8)}, continueAfterGoodsFilter=${arg<Boolean>(9)}")
        }
        coEvery {
            CommentRepository.getMobileSortedSubCommentsForSubject(
                any(), any(), any(), any(), any(), any(), any(), any(),
            )
        } coAnswers {
            undeclared("getMobileSortedSubCommentsForSubject", "applyDisplayFilter=${arg<Boolean>(7)}")
        }
        coEvery {
            CommentRepository.getDialogCommentsForSubject(
                any(), any(), any(), any(), any(), any(), any(),
            )
        } coAnswers {
            undeclared("getDialogCommentsForSubject", "applyDisplayFilter=${arg<Boolean>(6)}")
        }
    }

    private fun undeclared(name: String, detail: String): Nothing =
        throw IllegalStateException("未声明的评论读取参数组合：$name($detail)")

    /**
     * 单测里的规则流：先给一份"不启用关键词过滤"的合法快照。
     * 进程级 `ContentFilterRules.current` 在单测里没有任何生产者，永远为 null；
     * 若投影只订阅它，评论就会一直停在初始空表。
     */
    fun neutralFilterRules(): MutableStateFlow<ContentFilterSnapshot?> =
        MutableStateFlow(ContentFilterSnapshot())
}