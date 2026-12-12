package com.android.purebilibili.core.performance

import android.app.Application
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * 这些用例覆盖 [PerformanceHistoryStore] 的历史排序、迁移、裁剪与检查点语义。
 *
 * 宿主机（Windows）无法把临时文件 rename 到已存在的目标文件，[android.util.AtomicFile]
 * 会静默保留旧内容，因此这里注入与原子替换等价的直接写入实现，只验证存储语义。
 * 真实的 AtomicFile 替换契约（含 .new/备份清理与 readFully）由
 * app/src/androidTest 下的 PerformanceHistoryStoreAtomicFileTest 在设备上验证。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE, application = Application::class)
class PerformanceHistoryStoreTest {
    @get:Rule val temporary = TemporaryFolder()

    private fun storeIn(root: File, writeFile: ((File, ByteArray) -> Unit)? = null): PerformanceHistoryStore {
        val directWrite: (File, ByteArray) -> Unit = { file, bytes ->
            file.parentFile?.mkdirs()
            file.writeBytes(bytes)
        }
        return if (writeFile == null) {
            PerformanceHistoryStore(root, directWrite)
        } else {
            PerformanceHistoryStore(root, writeFile)
        }
    }

    @Test
    fun `migration retains old provenance and checkpoints update one session`() {
        val root = temporary.newFolder("performance")
        val legacy = historyReportFixture(schema = 4)
        File(root, "latest.json").writeText(legacy.toString())
        val store = storeIn(root)
        val current = historyReportFixture(2000)
        store.writeCheckpoint(current)
        current.put("elapsedMs", 10000).put("stopReason", "time_limit")
        store.writeCheckpoint(current)

        val entries = store.read()
        assertEquals(2, entries.size)
        assertEquals(10000L, entries.first().elapsedMs)
        assertEquals(4, entries.last().conditions.schema)
        val savedLegacy = JSONObject(File(root, "history/${performanceHistoryId(legacy)}.json").readText())
        assertEquals("采集时的原始说明", savedLegacy.getString("measurementNotes"))
        assertEquals(4, savedLegacy.getInt("schema"))
        // 同一会话的检查点只更新一条记录，不会产生第二份文件。
        assertEquals(
            2,
            File(root, "history").listFiles()!!.count { it.extension == "json" },
        )
    }

    @Test
    fun `retention keeps thirty sessions and latest remains the current report`() {
        val root = temporary.newFolder("performance")
        val store = storeIn(root)
        repeat(33) { store.writeCheckpoint(historyReportFixture(1000L + it)) }

        val entries = store.read()
        assertEquals(PERFORMANCE_HISTORY_LIMIT, entries.size)
        assertEquals(1032L, entries.first().startedWallMs)
        assertTrue(entries.none { it.startedWallMs < 1003 })
        assertEquals(1032L, JSONObject(File(root, "latest.json").readText()).getLong("startedWallMs"))
    }

    @Test
    fun `interrupted write keeps the previous report readable`() {
        val root = temporary.newFolder("performance")
        var failNext = false
        val store = storeIn(root) { file, bytes ->
            if (failNext) throw IOException("disk full")
            file.parentFile?.mkdirs()
            file.writeBytes(bytes)
        }
        store.writeCheckpoint(historyReportFixture(1000))
        assertEquals(1000L, store.read().single().startedWallMs)

        failNext = true
        assertFailsWith<IOException> { store.writeCheckpoint(historyReportFixture(2000)) }

        // 写入失败后旧检查点仍可读取，latest 也没有被半截内容污染。
        assertEquals(listOf(1000L), store.read().map { it.startedWallMs })
        assertEquals(1000L, JSONObject(File(root, "latest.json").readText()).getLong("startedWallMs"))
    }
}