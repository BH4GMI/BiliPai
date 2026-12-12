package com.android.purebilibili.core.util

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PermissionHelperStructureTest {

    @Test
    fun permissionDialogsUseAppAlertChromeAndThemePrimary() {
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/core/util/PermissionHelper.kt"
        )
        assertTrue(source.contains("AppAlertDialog("))
        assertTrue(source.contains("AppButton("))
        assertTrue(source.contains("AppTextButton("))
        assertTrue(source.contains("MaterialTheme.colorScheme.primary"))
        assertFalse(source.contains("BiliPink"))
        // 只禁止裸 AlertDialog( 调用：AppAlertDialog( 本身包含 "AlertDialog(" 子串，
        // 用子串判断会与上面的断言互斥。
        assertFalse(
            Regex("""(?<![A-Za-z])AlertDialog\s*\(""").containsMatchIn(source),
            "权限弹窗必须走 AppAlertDialog，不能直接调用裸 AlertDialog",
        )
    }
}
