package com.android.purebilibili.core.performance

import android.util.AtomicFile
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * 设备侧覆盖 [PerformanceHistoryStore] 默认写入器依赖的真实替换契约：
 * [AtomicFile] 必须把临时文件 rename 覆盖目标，不能留下 .new、备份或旧内容。
 *
 * JVM 版本只在 Windows 宿主上注入等价写入器（该宿主无法覆盖已存在文件），
 * 因此替换契约不能由 :app:testDebugUnitTest 证明，历史排序与解析仍留在 JVM 用例。
 */
@RunWith(AndroidJUnit4::class)
class PerformanceHistoryStoreAtomicFileTest {
    private lateinit var root: File

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        root = File(context.cacheDir, "performance-atomic-${System.nanoTime()}")
        root.mkdirs()
    }

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun atomicFileReplacesExistingTargetAndLeavesNoTemporaryFiles() {
        val target = File(root, "latest.json")
        target.writeText("FIRST")

        val atomic = AtomicFile(target)
        val stream = atomic.startWrite()
        stream.write("SECOND".toByteArray(Charsets.UTF_8))
        atomic.finishWrite(stream)

        assertEquals("SECOND", target.readText())
        assertEquals("SECOND", String(AtomicFile(target).readFully(), Charsets.UTF_8))
        assertFalse(File(root, "latest.json.new").exists())
        assertFalse(File(root, "latest.json.bak").exists())
    }

    @Test
    fun defaultWriterReplacesLatestAndSameSessionHistoryFile() {
        val store = PerformanceHistoryStore(root)
        val report = JSONObject()
            .put("schema", 5)
            .put("startedWallMs", 2000L)
            .put("startedMonotonicNs", 2_000_000_000L)
            .put("elapsedMs", 5000L)
        store.writeCheckpoint(report)

        assertEquals(5000L, JSONObject(File(root, "latest.json").readText()).getLong("elapsedMs"))
        val historyFile = File(root, "history/${performanceHistoryId(report)}.json")
        assertTrue(historyFile.exists())

        report.put("elapsedMs", 10000L).put("stopReason", "time_limit")
        store.writeCheckpoint(report)

        assertEquals(10000L, JSONObject(File(root, "latest.json").readText()).getLong("elapsedMs"))
        assertEquals(10000L, JSONObject(historyFile.readText()).getLong("elapsedMs"))
        // 同一会话只保留一份历史文件，替换后不残留临时产物。
        assertEquals(1, File(root, "history").listFiles()!!.count { it.extension == "json" })
        assertFalse(File(root, "latest.json.new").exists())
        assertFalse(File(root, "history/${performanceHistoryId(report)}.json.new").exists())
    }
}