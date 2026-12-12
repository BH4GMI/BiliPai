package com.android.purebilibili.core.util

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * b23.tv 短链解析的主机白名单守卫。
 *
 * `resolveShortUrl` 第一行就把「非 b23.tv/b23.tv 子域」的输入直接判空（SSRF 防护），因此
 * 重定向跟随本身（绝对 Location、相对 Location 补全、尾斜杠裁剪、浏览器 UA）无法用本地
 * HTTP 替身覆盖：本地替身必然是非白名单主机，函数在发出任何请求前就返回 null。
 *
 * 要恢复那几条重定向用例，需要产品侧把
 * `BilibiliUrlParser.kt` 中「相对 Location 补全 + trimEnd('/')」抽成
 * `internal fun resolveRedirectTarget(current: String, location: String?): String?` 纯函数再断言；
 * 在只允许改测试的批次里不做，因此这里保留本类中真正可观测的契约：白名单短路
 * （不发请求）、不可达短链返回 null。
 */
class BilibiliUrlParserShortLinkTest {

    private suspend fun withRedirectServer(
        respond: (HttpExchange) -> Unit,
        block: suspend (baseUrl: String, requestCount: AtomicInteger) -> Unit
    ) {
        val requestCount = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            requestCount.incrementAndGet()
            respond(exchange)
            exchange.close()
        }
        server.start()
        try {
            block("http://127.0.0.1:${server.address.port}/WKzSIzs", requestCount)
        } finally {
            server.stop(0)
        }
    }

    private fun HttpExchange.redirect(location: String) {
        responseHeaders.add("Location", location)
        sendResponseHeaders(302, -1)
    }

    @Test
    fun `resolveShortUrl refuses non b23 hosts without issuing any request`() = runBlocking {
        withRedirectServer({ it.redirect("https://www.bilibili.com/video/BV1FbKP6aEsY") }) { baseUrl, requestCount ->
            assertNull(
                BilibiliUrlParser.resolveShortUrl(baseUrl),
                "非 b23.tv 主机必须在白名单处直接判空",
            )
            assertEquals(
                0,
                requestCount.get(),
                "非白名单主机不允许发出请求（SSRF 防护）",
            )
        }
    }

    @Test
    fun `resolveShortUrl returns null for unreachable short link`() = runBlocking {
        assertNull(BilibiliUrlParser.resolveShortUrl("http://127.0.0.1:1/closed"))
    }

    @Test
    fun `resolveShortUrl returns null for blank short link`() = runBlocking {
        assertNull(BilibiliUrlParser.resolveShortUrl(""))
    }
}
