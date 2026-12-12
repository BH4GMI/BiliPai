package com.android.purebilibili.feature.dynamic

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DynamicNeutralUiStructureTest {

    private val sourceRoot = File("src/main/java/com/android/purebilibili/feature/dynamic")

    @Test
    fun `dynamic feature does not read legacy style state`() {
        val source = sourceRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .joinToString("\n") { it.readText() }

        assertFalse(source.contains("UiPreset"))
        assertFalse(source.contains("AndroidNativeVariant"))
        assertFalse(source.contains("LocalUiPreset"))
        assertFalse(source.contains("LocalAndroidNativeVariant"))
        assertFalse(source.contains("LocalUiStyle"))
    }

    @Test
    fun `dynamic cards consume neutral surface values without vendor branching`() {
        val source = File(sourceRoot, "components/DynamicComponents.kt").readText()

        assertTrue(source.contains("rememberContentCardSurfaceSpec()"))
        assertTrue(source.contains("AppSurfaceTokens.surfaceContainer()"))
        assertTrue(source.contains("AppSurfaceTokens.surface()"))
        assertTrue(source.contains("AppSurfaceTokens.divider()"))
        assertFalse(source.contains("useMiuixTokens"))
    }

    @Test
    fun `dynamic overlays use neutral dialog and sheet entry points`() {
        val cardSource = File(sourceRoot, "components/DynamicCard.kt").readText()
        val commentSource = File(sourceRoot, "components/DynamicCommentSheet.kt").readText()
        val commentInputHostSource = File(sourceRoot, "components/DynamicCommentInputHost.kt").readText()
        val commentInputDialogSource = File(
            "src/main/java/com/android/purebilibili/feature/video/ui/components/CommentInputDialog.kt"
        ).readText()

        assertTrue(cardSource.contains("AppAlertDialog("))
        assertFalse(Regex("(?m)^\\s*AlertDialog\\(").containsMatchIn(cardSource))
        assertTrue(commentSource.contains("AppModalBottomSheet("))
        assertFalse(commentSource.contains("IOSModalBottomSheet("))
        // 评论输入已抽成独立宿主：sheet 只保留入口条，真正的输入走统一的 CommentInputDialog。
        assertTrue(commentSource.contains("DynamicCommentEntryBar("))
        assertTrue(commentSource.contains("DynamicCommentInputHost("))
        assertTrue(commentInputHostSource.contains("CommentInputDialog("))
        // 输入容器与圆角仍由中性设计令牌决定，不按厂商分支。
        assertTrue(commentInputDialogSource.contains("AppPopupSurfaceType.SHEET"))
        assertTrue(commentInputDialogSource.contains("CommentEmoteTextField("))
        assertTrue(commentInputDialogSource.contains("shape = AppShapes.container(ContainerLevel.Sheet)"))
        assertTrue(commentInputDialogSource.contains("AppShapes.container(ContainerLevel.Chip)"))
    }

    @Test
    fun `dynamic empty state does not use the telegram mascot animation`() {
        val source = File(sourceRoot, "DynamicScreen.kt").readText()

        assertTrue(source.contains("DynamicEmptyState("))
        assertFalse(source.contains("com.android.purebilibili.core.ui.EmptyState"))
        assertFalse(Regex("(?m)^\\s*EmptyState\\(").containsMatchIn(source))
    }

    @Test
    fun `dynamic primary actions resolve semantic icons inside the component`() {
        val actionSource = File(sourceRoot, "components/ActionButton.kt").readText()
        val cardSource = File(sourceRoot, "components/DynamicCard.kt").readText()

        // 分享/评论图标由组件内部解析语义图标（不要求调用方传入），点赞使用应用统一图标。
        assertTrue(actionSource.contains("Icons.Outlined.IosShare"))
        assertTrue(actionSource.contains("ImageVector.vectorResource(R.drawable.ic_dynamic_comment_bubble_24)"))
        assertTrue(actionSource.contains("rememberAppLikeIcon()"))
        assertTrue(actionSource.contains("rememberAppLikeFilledIcon()"))
        assertTrue(cardSource.contains("rememberAppShareIcon()"))
        assertTrue(cardSource.contains("rememberAppCommentIcon()"))
        assertFalse(cardSource.contains("icon = io.github.alexzhirkevich.cupertino"))
    }

    @Test
    fun `dynamic native action buttons reserve width for complete labels`() {
        val actionSource = File(sourceRoot, "components/ActionButton.kt").readText()

        assertTrue(actionSource.contains("insideMargin = PaddingValues("))
        assertTrue(actionSource.contains("horizontal = AppSpacingTokens.Small"))
        assertTrue(actionSource.contains("useFilledShell = !isComment && LocalAppUiStyle.current != AppUiStyle.MATERIAL3"))
        // 原生壳分支按风格切换（Miuix / Material3 各一条），不再附带转发语义条件。
        assertTrue(actionSource.contains("if (LocalAppUiStyle.current == AppUiStyle.MIUIX)"))
        assertTrue(actionSource.contains("if (LocalAppUiStyle.current == AppUiStyle.MATERIAL3)"))
        assertFalse(actionSource.contains("FilledTonalButton("))
        assertFalse(actionSource.contains("shape = AppShapes.container(ContainerLevel.Card)"))
    }

    @Test
    fun `dynamic card overflow uses the miuix window action menu`() {
        val cardSource = File(sourceRoot, "components/DynamicCard.kt").readText()

        assertTrue(cardSource.contains("AppWindowActionMenu("))
        assertTrue(cardSource.contains("label = stringResource(R.string.w11_copy_link)"))
        assertTrue(cardSource.contains("label = stringResource(R.string.w11_share_dynamic)"))
        assertTrue(cardSource.contains("label = stringResource(R.string.w11_block_this_up)"))
        assertFalse(cardSource.contains("AppDropdownMenu("))
        assertFalse(cardSource.contains("AppDropdownMenuItem("))
    }

}
