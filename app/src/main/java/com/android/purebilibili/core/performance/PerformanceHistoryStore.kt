package com.android.purebilibili.core.performance

import android.util.AtomicFile
import org.json.JSONObject
import java.io.File
import java.io.IOException
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

/** 调用方在 IO 线程持有报告文件锁；每次采集固定一个文件，检查点只更新本次记录。 */
internal class PerformanceHistoryStore(
    private val directory: File,
    /**
     * 文件替换契约。默认走 Android [AtomicFile]（Linux 上 rename 覆盖是原子的）。
     * JVM 单元测试运行在无法覆盖已存在文件的宿主文件系统（如 Windows）时注入等价实现，
     * 生产路径始终使用默认值；真实替换契约由 androidTest 覆盖。
     */
    private val writeFile: (File, ByteArray) -> Unit = ::writeAtomicFile,
) {
    private val latest = File(directory, "latest.json")
    private val history = File(directory, "history")

    private fun ensureHistory() {
        if (history.exists()) return
        // 首次启用历史时保留升级前的最近报告，不改写其 schema 与测量说明。
        val bytes = if (latest.exists()) AtomicFile(latest).readFully() else null
        val previousId = bytes?.let {
            try {
                performanceHistoryId(JSONObject(it.toString(Charsets.UTF_8)))
            } catch (error: org.json.JSONException) {
                throw IOException(localizedString(R.string.w17_perf_corrupt_kept, "已有性能报告无法解析，未覆盖原数据"), error)
            }
        }
        history.mkdirs()
        if (bytes != null) writeFile(File(history, "$previousId.json"), bytes)
    }

    fun writeCheckpoint(report: JSONObject) {
        ensureHistory()
        val bytes = report.toString(2).toByteArray(Charsets.UTF_8)
        val target = File(history, "${performanceHistoryId(report)}.json")
        writeFile(latest, bytes)
        writeFile(target, bytes)
        val files = historyFiles()
        files.filter { it != target }.sortedBy { it.name }.take((files.size - PERFORMANCE_HISTORY_LIMIT).coerceAtLeast(0))
            .forEach { file ->
                if (!file.delete()) throw IOException(localizedString(R.string.w17_perf_prune_fail_fmt, "无法清理过期性能记录：${file.name}", file.name))
            }
    }

    fun read(): List<PerformanceHistoryEntry> {
        ensureHistory()
        return historyFiles().map { file ->
            parsePerformanceHistory(JSONObject(AtomicFile(file).readFully().toString(Charsets.UTF_8)))
        }.sortedByDescending { it.startedWallMs }
    }

    private fun historyFiles(): List<File> =
        (history.listFiles() ?: throw IOException(localizedString(R.string.w17_perf_dir_unreadable, "无法读取性能历史目录"))).filter { it.extension == "json" }
}

/** [AtomicFile] 的替换语义：写入临时文件后 rename 覆盖目标，失败时回滚到旧备份。 */
private fun writeAtomicFile(file: File, bytes: ByteArray) {
    file.parentFile!!.mkdirs()
    val atomic = AtomicFile(file)
    val stream = atomic.startWrite()
    try {
        stream.write(bytes)
        atomic.finishWrite(stream)
    } catch (error: IOException) {
        atomic.failWrite(stream)
        throw error
    }
}
