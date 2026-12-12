package com.android.purebilibili.core.network

import okhttp3.OkHttpClient
import okhttp3.Protocol
import java.net.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class NetworkClientPolicyTest {

    @Test
    fun sharedClient_allowsHttpTwoForMultiplexing() {
        assertTrue(
            NetworkModule.okHttpClient.protocols.contains(Protocol.HTTP_2),
            "Expected shared client to support HTTP/2, actual=${NetworkModule.okHttpClient.protocols}"
        )
    }

    @Test
    fun sharedClient_expandsHttpCacheBudget() {
        assertEquals(
            32L * 1024 * 1024,
            NetworkModule.resolveApiHttpCacheBudgetBytes(),
            "API HTTP 缓存预算必须保持 32MB",
        )

        // 磁盘缓存只在 appContext 就绪时挂载（见 ApiClient.resolveHttpCacheDirectory）；
        // 纯 JVM 用例没有 Android context，因此挂载与否都不算失败，但只要挂载了
        // 上限就必须等于预算。
        NetworkModule.okHttpClient.cache?.let { cache ->
            assertEquals(NetworkModule.resolveApiHttpCacheBudgetBytes(), cache.maxSize())
        }
    }

    @Test
    fun playbackClient_bypassesSystemProxyButKeepsProtocols() {
        val sharedClient = OkHttpClient.Builder()
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .build()

        val playbackClient = NetworkModule.buildPlaybackOkHttpClient(sharedClient)

        // 播放客户端用 proxySelector 表达「绕过系统代理」：未配置媒体代理时一律直连，
        // OkHttpClient.proxy 按设计保持 null。
        assertNull(playbackClient.proxy)
        assertEquals(
            listOf<Proxy>(Proxy.NO_PROXY),
            playbackClient.proxySelector.select(java.net.URI("https://upos-sz-mirror.bilivideo.com/x.m4s")),
            "未配置应用代理时播放请求必须直连",
        )
        assertEquals(sharedClient.protocols, playbackClient.protocols)
    }

    @Test
    fun guestClient_allowsHttpTwoForFallbackRequests() {
        assertEquals(
            listOf(Protocol.HTTP_2, Protocol.HTTP_1_1),
            NetworkModule.guestOkHttpClient.protocols
        )
    }

    @Test
    fun sharedProtocolPolicy_keepsHttpTwoWithHttpOneFallback() {
        assertEquals(
            listOf(Protocol.HTTP_2, Protocol.HTTP_1_1),
            NetworkModule.resolveSharedNetworkProtocols()
        )
    }

    @Test
    fun androidHdLoginEndpoints_useAndroidHdAppKeyHeader() {
        assertEquals(
            "android_hd",
            NetworkModule.resolveAndroidHdLoginAppKeyHeader("/x/passport-login/sms/send")
        )
        assertEquals(
            "android_hd",
            NetworkModule.resolveAndroidHdLoginAppKeyHeader("/x/passport-login/login/sms")
        )
        assertEquals(
            "android_hd",
            NetworkModule.resolveAndroidHdLoginAppKeyHeader("/x/passport-login/oauth2/login")
        )
        assertEquals(
            "android_hd",
            NetworkModule.resolveAndroidHdLoginAppKeyHeader("/x/safecenter/common/sms/send")
        )
        assertEquals(
            "android_hd",
            NetworkModule.resolveAndroidHdLoginAppKeyHeader("/x/safecenter/login/tel/verify")
        )
        assertNull(NetworkModule.resolveAndroidHdLoginAppKeyHeader("/x/web-interface/nav"))
    }

    @Test
    fun forcedCookieHeaderReplacesJarCookieAfterBridge() {
        val request = okhttp3.Request.Builder()
            .url("https://api.bilibili.com/x/web-interface/nav")
            .header("Cookie", "buvid3=from-jar")
            .header(FORCE_COOKIE_HEADER, "SESSDATA=imported; bili_jct=csrf")
            .build()

        val applied = applyForcedCookieHeader(request)
        assertEquals("SESSDATA=imported; bili_jct=csrf", applied.header("Cookie"))
        assertNull(applied.header(FORCE_COOKIE_HEADER))

        // 没有 Force 头时是恒等变换：不做任何改写（原 Cookie 不被覆盖）。
        val plain = okhttp3.Request.Builder()
            .url("https://api.bilibili.com/x/web-interface/nav")
            .header("Cookie", "buvid3=from-jar")
            .build()
        val untouched = applyForcedCookieHeader(plain)
        assertEquals("buvid3=from-jar", untouched.header("Cookie"))
        assertSame(plain, untouched, "无 Force 头时必须原样返回，避免无谓重建请求")
    }
}
