package com.android.purebilibili.core.util

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GalleryVisualMediaContractsStructureTest {

    @Test
    fun `gallery contract prefers media providers and keeps photo picker fallback`() {
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/core/util/GalleryVisualMediaContracts.kt"
        )

        assertTrue(source.contains("Intent(Intent.ACTION_GET_CONTENT)"))
        assertTrue(source.contains("Intent.EXTRA_ALLOW_MULTIPLE"))
        assertTrue(source.contains("Intent.FLAG_GRANT_READ_URI_PERMISSION"))
        assertTrue(source.contains("ActivityResultContracts.PickVisualMedia()"))
        assertTrue(source.contains("ActivityResultContracts.PickMultipleVisualMedia(maxItems)"))
        assertTrue(source.contains("selectedUris.take(maxItems)"))
    }

    @Test
    fun `all visual media entry points use shared gallery contracts`() {
        // 液态玻璃壁纸选图入口已从 LiquidGlassLivePreview.kt 迁到 AnimationSettingsScreen.kt。
        val singlePickerFiles = listOf(
            "app/src/main/java/com/android/purebilibili/feature/message/ChatScreen.kt",
            "app/src/main/java/com/android/purebilibili/feature/profile/ProfileScreen.kt",
            "app/src/main/java/com/android/purebilibili/feature/profile/SplashWallpaperPickerSheet.kt",
            "app/src/main/java/com/android/purebilibili/feature/settings/screen/AnimationSettingsScreen.kt",
        )
        // 多图上限各页不同：动态用产品常量 MAX_DYNAMIC_IMAGES，评论输入框固定 9 张。
        val multiplePickerFiles = listOf(
            "app/src/main/java/com/android/purebilibili/feature/dynamic/components/DynamicPublishComposer.kt" to
                "MAX_DYNAMIC_IMAGES",
            "app/src/main/java/com/android/purebilibili/feature/video/ui/components/CommentInputDialog.kt" to "9",
        )

        singlePickerFiles.forEach { path ->
            val source = SourceTextAssertions.read(path)
            assertTrue(source.contains("PickGalleryVisualMedia()"), path)
            assertFalse(source.contains("contract = ActivityResultContracts.PickVisualMedia()"), path)
        }
        multiplePickerFiles.forEach { (path, maxItems) ->
            val source = SourceTextAssertions.read(path)
            assertTrue(
                source.contains("PickMultipleGalleryVisualMedia(maxItems = $maxItems)"),
                "$path 必须通过共享多图契约限制为 $maxItems 张",
            )
            assertFalse(source.contains("ActivityResultContracts.PickMultipleVisualMedia("), path)
        }
    }
}
