package com.android.purebilibili.feature.enhancement.npu

import android.content.Context
import android.os.Build
import androidx.annotation.Keep
import com.android.purebilibili.core.util.Logger
import java.io.File

/**
 * QNN HTP 原生入口。只包含两条链：CuNNy 超分与 HDRTVNet++ SDR 转 HDR。
 * 应用以 extractNativeLibs=false 打包，原生库直接从 APK 加载，能否使用必须由实际装载结果决定。
 */
@Keep
internal object NpuEnhancementNative {
    private const val LIBRARY_NAME = "bilipai_npu"
    private const val MODEL_ASSET_DIR = "npu"
    private const val TAG = "NpuEnhancement"
    private const val SKEL_NAME = "libQnnHtpV81Skel.so"
    private val CUNNY_ASSET_FILES = listOf("cunny.fp16", SKEL_NAME)
    private val ITM_ASSET_FILES = listOf("hdrtvnet.fp16", SKEL_NAME)

    @Volatile
    private var libraryLoaded: Boolean? = null

    fun cunnyAvailable(context: Context): Boolean = supported(context) && hasAssetFiles(context, CUNNY_ASSET_FILES)

    fun itmAvailable(context: Context): Boolean = supported(context) && hasAssetFiles(context, ITM_ASSET_FILES)

    fun anyAvailable(context: Context): Boolean = cunnyAvailable(context) || itmAvailable(context)

    private fun supported(context: Context): Boolean =
        Build.VERSION.SDK_INT >= 31 && Build.SOC_MODEL == "SM8850" && isLibraryLoaded()

    private fun isLibraryLoaded(): Boolean {
        libraryLoaded?.let { return it }
        val loaded = try {
            System.loadLibrary(LIBRARY_NAME)
            true
        } catch (error: UnsatisfiedLinkError) {
            Logger.w(TAG, "NPU 原生库未包含在此安装包中", error)
            false
        }
        libraryLoaded = loaded
        return loaded
    }

    private fun hasAssetFiles(context: Context, required: List<String>): Boolean = try {
        val entries = context.assets.list(MODEL_ASSET_DIR)?.toSet().orEmpty()
        required.all { it in entries }
    } catch (error: java.io.IOException) {
        Logger.e(TAG, "NPU 模型资源不可读", error)
        false
    }

    @Synchronized
    fun createCunny(context: Context, width: Int, height: Int): Long {
        val dir = ensureSkelAndLoadBase(context)
        System.loadLibrary("QnnHtpPrepare")
        val model = context.assets.open("$MODEL_ASSET_DIR/cunny.fp16").use { it.readBytes() }
        return openCunny(dir.absolutePath, model, width, height).also { check(it != 0L) }
    }

    @Synchronized
    fun createItm(context: Context, width: Int, height: Int): Long {
        val dir = ensureSkelAndLoadBase(context)
        System.loadLibrary("QnnHtpPrepare")
        val model = context.assets.open("$MODEL_ASSET_DIR/hdrtvnet.fp16").use { it.readBytes() }
        return openItm(dir.absolutePath, model, width, height).also { check(it != 0L) }
    }

    private fun ensureSkelAndLoadBase(context: Context): File {
        val dir = File(context.codeCacheDir, "npu-v81")
        check(dir.isDirectory || dir.mkdirs())
        val skel = File(dir, SKEL_NAME)
        if (!skel.isFile) {
            val temp = File.createTempFile("skel", ".tmp", dir)
            try {
                context.assets.open("$MODEL_ASSET_DIR/${skel.name}").use { input ->
                    temp.outputStream().use { input.copyTo(it) }
                }
                check(temp.renameTo(skel))
            } finally {
                temp.delete()
            }
        }
        System.loadLibrary("cdsprpc")
        System.loadLibrary("QnnHtpV81Stub")
        System.loadLibrary(LIBRARY_NAME)
        return dir
    }

    private external fun openCunny(directory: String, model: ByteArray, width: Int, height: Int): Long
    private external fun openItm(directory: String, model: ByteArray, width: Int, height: Int): Long
    external fun prepareGl(handle: Long)
    external fun packCunny(handle: Long, sourceTex: Int, packedFbo: Int): Long
    external fun inferCunny(handle: Long): Long
    external fun composeCunny(handle: Long, sourceTex: Int, targetFbo: Int, width: Int, height: Int): Long
    external fun packItm(handle: Long, sourceTex: Int, fbo: Int): Long
    external fun inferItm(handle: Long, force: Boolean): Long
    external fun uploadItm(handle: Long, lut3dTex: Int, delta2dTex: Int): Long
    external fun releaseGl(handle: Long)
    external fun close(handle: Long)
}
