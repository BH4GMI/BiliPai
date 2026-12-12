package com.android.purebilibili.feature.login

import com.android.purebilibili.installSettingsStorageForTest
import android.app.Application
import android.content.Context
import com.android.purebilibili.plugin.sdk.PluginCapability
import com.android.purebilibili.core.plugin.js.BiliPaiJsPluginManifest
import com.android.purebilibili.core.plugin.json.JsonPluginManager
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Security
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/**
 * Robolectric 4.17 默认把自带的 Conscrypt 注册为 JCA 首选 provider。JDK 21 在用 Conscrypt
 * 自身的 X509 实现校验该 provider 的签名 jar 时失败（OPENSSL_internal:DIGEST_AND_KEY_TYPE_NOT_SUPPORTED），
 * 所有 javax.crypto 调用都会抛 ExceptionInInitializerError。Android 运行时使用平台内置
 * Conscrypt 且不经过 jar 校验，因此这里按 Robolectric 官方开关关闭 Conscrypt，让 AES/RSA
 * 走 JDK provider；加解密逻辑本身仍按真实实现执行。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE, application = Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class BiliPaiTransferRegressionTest {
    @org.junit.Before
    fun installSettingsStorage() {
        installSettingsStorageForTest()
    }

    @Test
    fun maximumPayload_fitsQrBudget_andDecryptsAfterOutOfOrderScanning() {
        val sender = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val receiver = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val base64 = Base64.getUrlEncoder()
        val request = BiliPaiTransferRequest(
            transferId = UUID.randomUUID().toString(),
            receiverDeviceId = base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(receiver.public.encoded)),
            receiverPublicKey = base64.encodeToString(receiver.public.encoded),
            expiresAt = System.currentTimeMillis() + 600_000,
        )
        val seed = BiliPaiTransferPayload(session = BiliPaiSessionBundle(42L, "session"), settingsJson = "")
        val json = Json { encodeDefaults = true }
        val overhead = json.encodeToString(BiliPaiTransferPayload.serializer(), seed).toByteArray().size
        val payload = seed.copy(settingsJson = "x".repeat(79_000 - overhead))
        val envelope = BiliPaiTransferCrypto.encryptPayload(sender, "sender", request, payload)
        val qrs = BiliPaiTransferCodec.encodeEnvelopeQrs(envelope)
        assertTrue(qrs.size in 2..128)
        // Encode the longest actual chunk, including its URI prefix and metadata.
        QRCodeWriter().encode(qrs.maxBy { it.length }, BarcodeFormat.QR_CODE, 512, 512)
        val buffer = BiliPaiTransferChunkBuffer()
        var joined: String? = null
        qrs.reversed().forEach { joined = buffer.offer(it).getOrThrow() }
        val decoded = BiliPaiTransferCrypto.decryptPayload(
            receiver.private, request, BiliPaiTransferCodec.decodeEnvelope(requireNotNull(joined)))
        assertEquals(payload, decoded)
    }

    @Test
    fun oversizeEnvelope_reportsReductionInsteadOfUnrenderableSingleQr() {
        val envelope = BiliPaiTransferEnvelope(
            transferId = "id", senderDeviceId = "sender", senderPublicKey = "key", wrappedKey = "key",
            iv = "iv", ciphertext = "x".repeat(110_000), signature = "sig", expiresAt = Long.MAX_VALUE,
        )
        val error = assertThrows(IllegalArgumentException::class.java) {
            BiliPaiTransferCodec.encodeEnvelopeQrs(envelope)
        }
        assertTrue(error.message.orEmpty().contains("减少"))
    }

    @Test
    fun duplicateChunks_doNotAdvance_andConflictingOrForeignChunksDoNotOverwrite() {
        val qrs = BiliPaiTransferChunks.split("first", "a".repeat(4_000))
        val buffer = BiliPaiTransferChunkBuffer()
        assertNull(buffer.offer(qrs.first()).getOrThrow())
        assertNull(buffer.offer(qrs.first()).getOrThrow())
        assertEquals(1, buffer.receivedCount())
        assertTrue(buffer.offer(qrs.first().substringBefore("&d=") + "&d=conflict").isFailure)
        assertTrue(buffer.offer(qrs.first().replace("id=first", "id=second")).isFailure)
        var joined: String? = null
        qrs.drop(1).forEach { joined = buffer.offer(it).getOrThrow() }
        assertEquals("a".repeat(4_000), joined)
        buffer.reset()
        assertEquals(0, buffer.receivedCount())
        val next = BiliPaiTransferChunks.split("second", "new transfer").single()
        assertEquals("new transfer", buffer.offer(next).getOrThrow())
    }

    @Test
    fun unapprovedPlugins_areSkipped_withoutWritingScriptsOrPackages() = runTest {
        val context = RuntimeEnvironment.getApplication() as Context
        val payload = BiliPaiTransferPayload(
            session = BiliPaiSessionBundle(42L, "session"),
            jsPlugins = listOf(BiliPaiTransferredJsPlugin(
                BiliPaiJsPluginManifest("transfer.unapproved", "未授权插件", permissions = setOf(PluginCapability.NETWORK)),
                script = "should not be installed", grantedCapabilities = setOf(PluginCapability.NETWORK), enabled = true,
            )),
            kotlinPlugins = listOf(BiliPaiTransferredPackage("未授权包", "invalid package")),
        )
        val report = BiliPaiTransferContent.apply(context, payload)
        assertEquals(2, report.items.size)
        assertTrue(report.items.all { !it.success && it.message == "未授权，已跳过" })
        assertFalse(java.io.File(context.filesDir, "bilipai_js_plugins/packages/transfer.unapproved/plugin.js").exists())
    }

    @Test
    fun missingSelectedPlugin_isAnExportError() = runTest {
        val error = transferCatching {
            BiliPaiTransferContent.collect(
                RuntimeEnvironment.getApplication(),
                BiliPaiTransferContentSelection(jsPluginIds = setOf("missing.plugin")),
                BiliPaiSessionBundle(42L, "session"),
            )
        }.exceptionOrNull()
        assertNotNull(error)
        assertTrue(error!!.message.orEmpty().contains("missing.plugin"))
    }

    @Test
    fun jsonRuleImport_updatesLiveRulesAndCachedPreferences_preservingOtherRules() = runTest {
        val context = RuntimeEnvironment.getApplication() as Context
        // Robolectric 为每个测试类新建 Application，JsonPluginManager 却是进程级单例：
        // 若先跑的测试类已初始化，initialize() 会带着旧环境的 Context 早退，导入结果写进旧环境的
        // SharedPreferences，本测试类的 SharedPreferences 读不到。复位初始化标记后重新绑定当前
        // Application（生产侧没有测试钩子，本任务只允许改测试源码）。
        resetJsonPluginManagerInitialization()
        JsonPluginManager.initialize(context)
        val prefs = context.getSharedPreferences("json_plugins", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("enabled_existing", false).commit()
        val payload = BiliPaiTransferPayload(
            session = BiliPaiSessionBundle(42L, "session"),
            jsonRules = BiliPaiTransferredJsonRules(
                sharedPrefsXml = """<map><boolean name="enabled_transfer_rule" value="false"/></map>""",
                files = listOf(BiliPaiTransferredFile("transfer_rule.json", """
                    {"id":"transfer_rule","name":"传输规则","type":"feed",
                     "rules":[{"field":"title","op":"contains","value":"广告","action":"hide"}]}
                """.trimIndent())),
            ),
        )
        val report = BiliPaiTransferContent.apply(context, payload)
        assertTrue(report.items.single().toString(), report.items.single().success)
        val rule = JsonPluginManager.plugins.value.single { it.plugin.id == "transfer_rule" }
        assertFalse(rule.enabled)
        assertFalse(prefs.getBoolean("enabled_transfer_rule", true))
        assertFalse(prefs.getBoolean("enabled_existing", true))
    }

    @Test
    fun transferErrors_doNotSwallowCoroutineCancellation() {
        assertThrows(CancellationException::class.java) {
            transferCatching<Unit> { throw CancellationException("closed") }
        }
    }

    @Test
    fun chunkBufferReportsMissingIndicesAndCompressesLargeJsonSettings() {
        val qrs = BiliPaiTransferChunks.split("t1", "a".repeat(2_600))
        assertTrue(qrs.size >= 3)
        val buffer = BiliPaiTransferChunkBuffer()
        assertNull(buffer.offer(qrs[0]).getOrThrow())
        assertNull(buffer.offer(qrs[2]).getOrThrow())
        assertTrue(1 in buffer.missingIndices())
        assertFalse(0 in buffer.missingIndices())
        assertFalse(2 in buffer.missingIndices())

        // Large pretty-printed JSON payload compresses well below the 79KB ciphertext cap
        val sender = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val receiver = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val base64 = Base64.getUrlEncoder()
        val request = BiliPaiTransferRequest(
            transferId = UUID.randomUUID().toString(),
            receiverDeviceId = base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(receiver.public.encoded)),
            receiverPublicKey = base64.encodeToString(receiver.public.encoded),
            expiresAt = System.currentTimeMillis() + 600_000,
        )
        val bigSettings = (1..350).joinToString(",", "{", "}") { "\"setting_key_$it\": \"value_text_$it\"" }
        val payload = BiliPaiTransferPayload(
            session = BiliPaiSessionBundle(42L, "session"),
            settingsJson = bigSettings,
        )
        val envelope = BiliPaiTransferCrypto.encryptPayload(sender, "sender", request, payload)
        // GZIP 生效的证据：密文长度必须远小于未压缩的设置 JSON，否则传输体积会随条目线性膨胀。
        assertTrue(
            "Expected GZIP to shrink the payload: ciphertext=${envelope.ciphertext.length} json=${bigSettings.length}",
            envelope.ciphertext.length * 2 < bigSettings.length,
        )
        val encodedQrs = BiliPaiTransferCodec.encodeEnvelopeQrs(envelope)
        val chunkDensity = encodedQrs.first().substringAfter("&d=").length
        // 分块密度由扫码可靠性契约决定：除末块外所有块等长，且落在 760..1500 的密度区间。
        assertTrue("chunk density out of contract: $chunkDensity", chunkDensity in 760..1_500)
        encodedQrs.dropLast(1).forEach { chunk ->
            assertEquals(chunkDensity, chunk.substringAfter("&d=").length)
        }
        assertTrue("chunk count stays bounded for compressed settings", encodedQrs.size <= 16)
        val decrypted = BiliPaiTransferCrypto.decryptPayload(receiver.private, request, envelope)
        assertEquals(payload, decrypted)
    }

    @Test
    fun contentOnlyTransfer_stripsSessionCredentialsAndRejectsEmptySelection() = runTest {
        val context = RuntimeEnvironment.getApplication() as Context
        val emptyError = transferCatching {
            BiliPaiTransferContent.collect(
                context = context,
                selection = BiliPaiTransferContentSelection(),
                session = BiliPaiSessionBundle(mid = 99L, sessData = "secret-cookie"),
                contentOnly = true,
            )
        }.exceptionOrNull()
        assertNotNull(emptyError)

        val payload = BiliPaiTransferContent.collect(
            context = context,
            selection = BiliPaiTransferContentSelection(settings = true),
            session = BiliPaiSessionBundle(mid = 99L, sessData = "secret-cookie"),
            contentOnly = true,
        )
        assertTrue(payload.contentOnly)
        assertEquals(0L, payload.session.mid)
        assertEquals("", payload.session.sessData)
        assertNotNull(payload.settingsJson)
    }

    @Test
    fun tamperedCiphertextAndSignatureAreRejected() {
        val sender = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val receiver = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val base64 = Base64.getUrlEncoder()
        val request = BiliPaiTransferRequest(
            transferId = UUID.randomUUID().toString(),
            receiverDeviceId = base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(receiver.public.encoded)),
            receiverPublicKey = base64.encodeToString(receiver.public.encoded),
            expiresAt = System.currentTimeMillis() + 600_000,
        )
        val payload = BiliPaiTransferPayload(session = BiliPaiSessionBundle(7L, "session"), settingsJson = "{}")
        val envelope = BiliPaiTransferCrypto.encryptPayload(sender, "sender", request, payload)

        val flippedCiphertext = envelope.copy(
            ciphertext = (if (envelope.ciphertext.first() == 'A') "B" else "A") + envelope.ciphertext.drop(1),
        )
        assertThrows(IllegalArgumentException::class.java) {
            BiliPaiTransferCrypto.decryptPayload(receiver.private, request, flippedCiphertext)
        }
        val flippedSignature = envelope.copy(
            signature = (if (envelope.signature.first() == 'A') "B" else "A") + envelope.signature.drop(1),
        )
        assertThrows(IllegalArgumentException::class.java) {
            BiliPaiTransferCrypto.decryptPayload(receiver.private, request, flippedSignature)
        }
        // 未篡改的包仍可解密，证明上面的拒绝来自校验而不是环境错误。
        assertEquals(payload, BiliPaiTransferCrypto.decryptPayload(receiver.private, request, envelope))
    }

    @Test
    fun cryptoRoundTripDoesNotChangeJcaProviderOrder() {
        val before = Security.getProviders().map { it.name }
        val sender = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val receiver = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val request = BiliPaiTransferRequest(
            transferId = "provider-order",
            receiverDeviceId = "receiver",
            receiverPublicKey = Base64.getUrlEncoder().encodeToString(receiver.public.encoded),
            expiresAt = System.currentTimeMillis() + 600_000,
        )
        val payload = BiliPaiTransferPayload(session = BiliPaiSessionBundle(1L, "s"), settingsJson = "{}")
        val envelope = BiliPaiTransferCrypto.encryptPayload(sender, "sender", request, payload)
        assertEquals(payload, BiliPaiTransferCrypto.decryptPayload(receiver.private, request, envelope))
        assertEquals(before, Security.getProviders().map { it.name })
    }

    /**
     * 仅测试隔离用：把 JsonPluginManager 的「已初始化」标记复位，使其 initialize() 重新绑定
     * 当前 Robolectric 环境的 Application。字段改名/移除会让这里立刻抛 NoSuchFieldException
     * 失败，而不是静默退化成写进旧环境、被后续断言误判为通过。
     */
    private fun resetJsonPluginManagerInitialization() {
        val field = JsonPluginManager::class.java.getDeclaredField("isInitialized")
        field.isAccessible = true
        field.setBoolean(JsonPluginManager, false)
    }
}
