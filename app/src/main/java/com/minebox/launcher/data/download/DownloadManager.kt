package com.minebox.launcher.data.download

import com.minebox.launcher.data.remote.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest

enum class DownloadStatus { QUEUED, DOWNLOADING, VERIFYING, DONE, FAILED }

data class DownloadTask(
    val id: String,
    val name: String,
    val url: String,
    val target: File,
    val expectedSha1: String?,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val speedBps: Long,
    val status: DownloadStatus,
    val error: String? = null
)

class DownloadManager {
    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    private fun update(id: String, transform: (DownloadTask) -> DownloadTask) {
        _tasks.value = _tasks.value.map { if (it.id == id) transform(it) else it }
    }

    private fun add(task: DownloadTask) {
        if (_tasks.value.none { it.id == task.id }) {
            _tasks.value = _tasks.value + task
        }
    }

    suspend fun download(
        url: String,
        target: File,
        expectedSha1: String? = null,
        displayName: String = target.name
    ): File = withContext(Dispatchers.IO) {
        val id = target.path
        target.parentFile?.mkdirs()

        if (target.exists() &&
            (expectedSha1 == null || target.sha1().equals(expectedSha1, ignoreCase = true))
        ) {
            add(
                DownloadTask(
                    id, displayName, url, target, expectedSha1,
                    target.length(), target.length(), 0, DownloadStatus.DONE
                )
            )
            return@withContext target
        }

        val part = File(target.path + ".part")
        var downloaded = if (part.exists()) part.length() else 0L
        add(
            DownloadTask(
                id, displayName, url, target, expectedSha1,
                0, downloaded, 0, DownloadStatus.QUEUED
            )
        )
        try {
            val builder = Request.Builder().url(url)
            if (downloaded > 0) builder.header("Range", "bytes=$downloaded-")

            Http.client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful && response.code != 206) error("HTTP ${response.code}")
                val body = response.body ?: error("空响应体")
                val contentLength = body.contentLength()
                val total: Long
                if (response.code == 206) {
                    total = downloaded + contentLength
                } else {
                    if (part.exists()) part.delete()
                    downloaded = 0
                    total = contentLength
                }
                update(id) {
                    it.copy(
                        totalBytes = total,
                        downloadedBytes = downloaded,
                        status = DownloadStatus.DOWNLOADING
                    )
                }
                RandomAccessFile(part, "rw").use { raf ->
                    if (response.code == 206) raf.seek(downloaded) else raf.setLength(0)
                    val input = body.byteStream()
                    val buf = ByteArray(8192)
                    var lastTime = System.currentTimeMillis()
                    var lastBytes = downloaded
                    while (true) {
                        val n = input.read(buf)
                        if (n == -1) break
                        raf.write(buf, 0, n)
                        downloaded += n
                        val now = System.currentTimeMillis()
                        if (now - lastTime >= 250) {
                            val elapsed = (now - lastTime) / 1000.0
                            val speed = if (elapsed > 0) ((downloaded - lastBytes) / elapsed).toLong() else 0
                            lastBytes = downloaded
                            lastTime = now
                            update(id) { it.copy(downloadedBytes = downloaded, speedBps = speed) }
                        }
                    }
                }
            }

            update(id) { it.copy(status = DownloadStatus.VERIFYING) }
            if (expectedSha1 != null) {
                val actual = part.sha1()
                if (!actual.equals(expectedSha1, ignoreCase = true)) {
                    part.delete()
                    error("SHA1 校验失败: 期望 $expectedSha1 / 实际 $actual")
                }
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) error("重命名失败: ${part.name}")
            update(id) {
                it.copy(
                    downloadedBytes = target.length(),
                    totalBytes = target.length(),
                    speedBps = 0,
                    status = DownloadStatus.DONE
                )
            }
            target
        } catch (e: Exception) {
            update(id) { it.copy(status = DownloadStatus.FAILED, error = e.message) }
            throw e
        }
    }

    /** Silent bulk download for asset objects — does not surface in the UI task list. */
    suspend fun downloadDirect(
        url: String,
        target: File,
        expectedSha1: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            target.parentFile?.mkdirs()
            if (target.exists() &&
                (expectedSha1 == null || target.sha1().equals(expectedSha1, ignoreCase = true))
            ) return@withContext true
            val part = File(target.path + ".part")
            val downloaded = if (part.exists()) part.length() else 0L
            val builder = Request.Builder().url(url)
            if (downloaded > 0) builder.header("Range", "bytes=$downloaded-")
            Http.client.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 206) return@use false
                val body = resp.body ?: return@use false
                FileOutputStream(part, resp.code == 206).use { out -> body.byteStream().copyTo(out) }
            }
            if (expectedSha1 != null && !part.sha1().equals(expectedSha1, ignoreCase = true)) {
                part.delete()
                return@withContext false
            }
            if (target.exists()) target.delete()
            part.renameTo(target)
        } catch (e: Exception) {
            return@withContext false
        }
        true
    }

    fun remove(id: String) {
        _tasks.value = _tasks.value.filterNot { it.id == id }
    }

    fun clearFinished() {
        _tasks.value = _tasks.value.filterNot {
            it.status == DownloadStatus.DONE || it.status == DownloadStatus.FAILED
        }
    }
}

fun File.sha1(): String {
    val md = MessageDigest.getInstance("SHA-1")
    inputStream().use { input ->
        val buf = ByteArray(8192)
        while (true) {
            val n = input.read(buf)
            if (n == -1) break
            md.update(buf, 0, n)
        }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
}
