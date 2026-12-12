package com.android.purebilibili.feature.dynamic

import java.io.File
import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DynamicFeatureCompletionStructureTest {
    @Test
    fun listAndDetailShareTheManagementDispatcher() {
        val list = source("feature/dynamic/DynamicScreen.kt")
        val detail = source("feature/dynamic/DynamicDetailScreen.kt")

        assertTrue(list.contains("dispatchDynamicManageAction("))
        assertTrue(detail.contains("dispatchDynamicManageAction("))
    }

    @Test
    fun richEditUsesNewFeedProtocolAndKeepsRichControlsVisible() {
        val api = source("core/network/ApiClient.kt")
        val composer = source("feature/dynamic/components/DynamicPublishComposer.kt")
        val repository = source("data/repository/DynamicCreateRepository.kt")

        assertTrue(api.contains("x/dynamic/feed/edit/dyn"))
        assertFalse(api.contains("dynamic_svr/v1/dynamic_svr/modify"))
        // 编辑态只收起「投票 / 更多」入口；表情与 @ 富文本入口始终在 !isEditing 块之外可见。
        val editingOnlyBlock = SourceTextAssertions.slice(
            composer,
            "if (!isEditing) {",
            "if (customPanelVisible)",
        )
        SourceTextAssertions.assertNotContains(editingOnlyBlock, "Icons.Outlined.Mood")
        SourceTextAssertions.assertNotContains(editingOnlyBlock, "Icons.Outlined.AlternateEmail")
        SourceTextAssertions.assertContains(editingOnlyBlock, "showVoteDialog")
        assertTrue(composer.contains("Icons.Outlined.Mood"))
        assertTrue(composer.contains("Icons.Outlined.AlternateEmail"))
        assertTrue(repository.contains("existingImages.firstOrNull"))
        assertTrue(repository.contains("editFeedDynamic(query = query, body = request)"))
    }

    @Test
    fun nativeCardsAndInteractionActionsRemainWired() {
        val card = source("feature/dynamic/components/DynamicCard.kt")
        val share = source("feature/dynamic/components/DynamicShareToMessageDialog.kt")
        val shareSheet = source("feature/share/ContentMessageShareSheet.kt")
        val shareGrpc = source("data/repository/MessageShareGrpcRepository.kt")
        val viewModel = source("feature/dynamic/DynamicViewModel.kt")
        val visibilityCheck = source("feature/dynamic/visibility/DynamicVisibilityCheck.kt")
        val api = source("core/network/ApiClient.kt")
        val navigation = source("navigation/AppNavigation.kt")
        val topic = source("feature/search/TopicDetailScreen.kt")

        assertTrue(card.contains("content?.major?.music"))
        assertTrue(card.contains("content?.major?.medialist"))
        assertTrue(card.contains("content?.major?.courses"))
        assertTrue(card.contains("content?.major?.subscription_new"))
        assertTrue(card.contains("onReserveClick: ((DynamicReserveAction,"))
        assertTrue(card.contains("onReserveClick(reserveUi.action)"))
        assertTrue(card.contains("label = stringResource(R.string.w11_save_share_images)"))
        assertTrue(card.contains("label = stringResource(R.string.w11_share_to_message)"))
        assertTrue(card.contains("label = stringResource(R.string.w11_check_dynamic)"))
        assertTrue(api.contains("x/dynamic/feed/reserve/click"))
        assertTrue(api.contains("val guestDynamicApi: DynamicApi"))
        assertTrue(navigation.contains("onCollectionClick = { mediaId, ownerMid, title, url ->"))
        assertTrue(navigation.contains("type = \"favorite\""))
        assertTrue(topic.contains("onMusicClick = onMusicClick"))
        assertTrue(topic.contains("onCollectionClick = onCollectionClick"))
        assertTrue(topic.contains("onCourseClick = onCourseClick"))
        // 动态分享复用统一的会话分享面板，实际 gRPC 调用在该面板内。
        assertTrue(share.contains("ContentMessageShareSheet("))
        assertTrue(share.contains("buildDynamicContentSharePayload(item)"))
        assertTrue(shareSheet.contains("MessageShareGrpcRepository.sendDynamicShare("))
        assertTrue(shareSheet.contains("MessageShareGrpcRepository.getShareTargets"))
        assertTrue(shareSheet.contains("AppModalBottomSheet"))
        assertTrue(shareGrpc.contains("ImInterface/ShareList"))
        assertTrue(shareGrpc.contains("ImInterface/SendMsg"))
        // 分享消息类型写在 proto 字段 5，由 messageType 参数驱动（默认 7）。
        assertTrue(shareGrpc.contains("ProtoWire.int32(5, messageType)"))
        assertTrue(shareGrpc.contains("messageType: Int = 7"))
        assertTrue(viewModel.contains("KEY_NOT_INTERESTED_DYNAMIC_IDS"))
        assertTrue(viewModel.contains("_likeOverrides.value"))
        assertTrue(visibilityCheck.contains("NetworkModule.guestDynamicApi.getDynamicDetail"))
    }

    private fun source(relativePath: String): String {
        val path = "src/main/java/com/android/purebilibili/$relativePath"
        return listOf(File(path), File("app/$path"), File("../core-data/$path"), File("core-data/$path")).first(File::exists).readText()
    }
}
