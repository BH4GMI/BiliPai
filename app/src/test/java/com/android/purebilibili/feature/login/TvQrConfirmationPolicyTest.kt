package com.android.purebilibili.feature.login

import com.android.purebilibili.core.network.FORCE_COOKIE_HEADER
import com.android.purebilibili.core.network.PassportApi
import com.android.purebilibili.core.network.applyForcedCookieHeader
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.http.Header

class TvQrConfirmationPolicyTest {
    @Test
    fun usesCurrentAccountAndPreservesEncodedSession() {
        assertEquals(
            "SESSDATA=session%2Cvalue; bili_jct=csrf; DedeUserID=42",
            buildTvQrConfirmationCookie("session%2Cvalue", "csrf", 42L)
        )
    }

    @Test
    fun missingMidIsOmittedUntilServerValidation() {
        assertEquals("SESSDATA=session; bili_jct=csrf", buildTvQrConfirmationCookie("session", "csrf", null))
    }

    @Test
    fun buvid3CookieIsAppendedWhenAvailable() {
        assertEquals(
            "SESSDATA=session; bili_jct=csrf; DedeUserID=42; buvid3=buvid-value",
            buildTvQrConfirmationCookie("session", "csrf", 42L, "buvid-value")
        )
        assertEquals(
            "SESSDATA=session; bili_jct=csrf",
            buildTvQrConfirmationCookie("session", "csrf", null, "")
        )
    }

    @Test
    fun missingOrInjectedCredentialsAreRejected() {
        listOf("", " ", "session; DedeUserID=7", "session\r\nX-Test: value", "v1:bad token").forEach {
            assertThrows(IllegalArgumentException::class.java) { buildTvQrConfirmationCookie(it, "csrf", 42L) }
        }
        assertThrows(IllegalArgumentException::class.java) { buildTvQrConfirmationCookie("session", "", 42L) }
    }

    @Test
    fun confirmationOverridesStaleJarAccountAndRemovesInternalHeader() {
        val cookie = buildTvQrConfirmationCookie("current-session", "current-csrf", 42L)
        val applied = applyForcedCookieHeader(
            Request.Builder()
                .url("https://passport.bilibili.com/x/passport-tv-login/h5/qrcode/confirm")
                .header("Cookie", "DedeUserID=7; SESSDATA=old-session")
                .header(FORCE_COOKIE_HEADER, cookie)
                .build()
        )
        assertEquals(cookie, applied.header("Cookie"))
        assertNull(applied.header(FORCE_COOKIE_HEADER))
    }

    @Test
    fun confirmationApiUsesSignedFieldsWithoutForcedCookieHeader() {
        val method = PassportApi::class.java.methods.single { it.name == "confirmTvQrCode" }
        val parameterAnnotations = method.parameterAnnotations.flatten()
        // TV 扫码确认已改为 access_key + appkey/appsec 签名参数，必须携带 @FieldMap。
        assertTrue(
            "confirmTvQrCode must submit signed params via @FieldMap",
            parameterAnnotations.any { it is retrofit2.http.FieldMap },
        )
        // 签名契约下不再注入强制 Cookie 覆盖头。
        assertFalse(
            "confirmTvQrCode must not force a Cookie header override",
            parameterAnnotations.filterIsInstance<Header>().any { it.value == FORCE_COOKIE_HEADER },
        )
    }
}
