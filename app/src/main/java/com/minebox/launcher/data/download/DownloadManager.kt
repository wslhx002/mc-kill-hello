package com.minebox.launcher.data.download

import com.minebox.launcher.data.remote.Http
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID

enum class DownloadStatus { QUEUED, RUNNING, DONE, FAILED }

data class DownloadTask(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val speed: Long = 0L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val error: String? = null
) {
    val progress: Float
        get() = if (totalBytes > 0) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else 0f
}

class DownloadManager(private val client: okhttp3.OkHttpClient) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    fun enqueue(
        title: String,
        url: String,
        dest: File,
        sha1: String? = null,
        expectedSize: Long = -1L,
        subtitle: String = ""
    ): Deferred<File> {
        val id = UUID.randomUUID().toString()
        _tasks.update {
            it + DownloadTask(
                id = id,
                title = title,
                subtitle = subtitle.ifBlank { dest.name },
                totalBytes = expectedSize
            )
        }
        return scope.async {
            runCatching { transfer(id, url, dest, sha1, expectedSize, null) }
                .onFailure { error ->
                    update(id) {
                        it.copy(
                            status = DownloadStatus.FAILED,
                            error = error.message ?: error.javaClass.simpleName,
                            speed = 0
                        )
                    }
                }
                .getOrThrow()
        }
    }

    suspend fun downloadDirect(
        url: String,
        dest: File,
        sha1: String? = null,
        expectedSize: Long = -1L
    ): File = withContext(Dispatchers.IO) {
        transfer(null, url, dest, sha1, expectedSize, null)
    }

    fun clearFinished() {
        _tasks.update { list ->
            list.filterNot { it.status == DownloadStatus.DONE || it.status == DownloadStatus.FAILED }
        }
    }

    private fun transfer(
        id: String?,
        url: String,
        dest: File,
        sha1: String?,
        expectedSize: Long,
        onProgress: ((Long, Long) -> Unit)?
    ): File {
        dest.parentFile?.mkdirs()

        if (dest.exists()) {
            val lengthOk = expectedSize <= 0 || dest.length() == expectedSize
            val hashOk = sha1.isNullOrBlank() || sha1.equals(dest.sha1(), ignoreCase = true)
            if (lengthOk && hashOk) {
                markDone(id, dest)
                return dest
            }
        }

        val part = File(dest.parentFile, dest.name + ".part")
        var downloaded = if (part.exists()) part.length() else 0L
        val requestBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", Http.USER_AGENT)
        if (downloaded > 0) requestBuilder.header("Range", "bytes=$downloaded-")

        client.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} $url")
            val body = response.body ?: throw IOException("下载响应为空: $url")
            val append = response.code == 206
            if (!append) downloaded = 0L
            val contentLength = body.contentLength()
            val total = when {
                contentLength > 0 -> downloaded + contentLength
                expectedSize > 0 -> expectedSize
                else -> -1L
            }
            update(id) {
                it.copy(status = DownloadStatus.RUNNING, totalBytes = total, downloadedBytes = downloaded)
            }

            body.byteStream().use { input ->
                FileOutputStream(part, append).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var lastTick = System.currentTimeMillis()
                    var lastBytes = downloaded
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastTick >= 250) {
                            val speed = ((downloaded - lastBytes) * 1000L / (now - lastTick).coerceAtLeast(1))
                            update(id) {
                                it.copy(downloadedBytes = downloaded, speed = speed)
                            }
                            onProgress?.invoke(downloaded, total)
                            lastTick = now
                            lastBytes = downloaded
                        }
                    }
                    output.flush()
                }
            }
            update(id) { it.copy(downloadedBytes = downloaded) }
            onProgress?.invoke(downloaded, total)
        }

        if (!sha1.isNullOrBlank() && !sha1.equals(part.sha1(), ignoreCase = true)) {
            part.delete()
            throw IOException("SHA1 校验失败: ${dest.name}")
        }
        dest.delete()
        if (!part.renameTo(dest)) {
            part.copyTo(dest, overwrite = true)
            part.delete()
        }
        markDone(id, dest)
        return dest
    }

    private fun markDone(id: String?, dest: File) {
        update(id) {
            it.copy(
                status = DownloadStatus.DONE,
                downloadedBytes = dest.length(),
                totalBytes = dest.length().coerceAtLeast(it.totalBytes),
                speed = 0
            )
        }
    }

    private fun update(id: String?, block: (DownloadTask) -> DownloadTask) {
        if (id == null) return
        _tasks.update { list ->
            list.map { task -> if (task.id == id) block(task) else task }
        }
    }
}

fun File.sha1(): String {
    if (!exists()) return ""
    val digest = MessageDigest.getInstance("SHA-1")
    inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
