package com.pocketpal.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.pocketpal.BuildConfig
import androidx.work.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import okhttp3.*
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

/**
 * 大文件下载 Worker（WorkManager + OkHttp）。
 *
 * 2026-12-02 断流修复（用户反馈 stream was reset: CANCEL 后整次失败）：
 * - IOException/5xx/416/完成字节不符 → 有界自动重试（DownloadPolicy，最多 6 次），
 *   保留半截文件走 Range 续传；重试期间状态保持 RUNNING，不向 UI 误报失败。
 * - 续传带 If-Range（ETag/Last-Modified），源文件变更时由服务端回 200 触发整下。
 * - 完成前按 catalog 的期望字节数硬校验，截断文件不得标记 COMPLETED。
 * - 取消（用户/WorkManager 停止）不覆盖 CANCELLED、不删半截文件。
 */
class DownloadWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    private val downloadDao = DownloadDatabase.getInstance(context).downloadDao()
    private var lastProgressUpdate = 0L
    private var currentCall: Call? = null

    init {
        Log.d(TAG, "Initializing DownloadWorker")
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        // WorkManager 取消/停止时协程被取消 → 顺带取消阻塞中的网络调用
        coroutineContext.job.invokeOnCompletion {
            Log.d(TAG, "Worker completing/stopping, cancelling any ongoing network request")
            currentCall?.cancel()
        }

        val downloadId = inputData.getString(KEY_DOWNLOAD_ID)
            ?: return@withContext Result.failure()
        val download = downloadDao.getDownload(downloadId)
            ?: return@withContext Result.failure()

        Log.d(
            TAG,
            "Starting download work for ID: $downloadId " +
                "(attempt ${runAttemptCount + 1}/${DownloadPolicy.MAX_ATTEMPTS})",
        )

        if (download.status == DownloadStatus.PAUSED) {
            Log.d(TAG, "Download is paused, returning retry for ID: $downloadId")
            return@withContext Result.retry()
        }
        if (isStopped) {
            Log.d(TAG, "Worker stopped before starting; preserving state for resume: $downloadId")
            return@withContext Result.failure()
        }

        // 多 GB 下载提升为前台服务（dataSync）：防 Doze/OEM 后台限流杀进程
        try {
            setForeground(createForegroundInfo(downloadId, -1))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Foreground promotion failed; continuing in background", e)
        }

        val progressInterval = inputData.getLong(
            KEY_PROGRESS_INTERVAL,
            DEFAULT_PROGRESS_INTERVAL,
        )
        // A/B 开关：默认保持协议协商；真机日志证明 h2 重置占主导后才建议开启
        val forceHttp1 = inputData.getBoolean(KEY_FORCE_HTTP1, false)
        val file = File(download.destination)
        val expectedBytes = download.expectedBytes

        // 进程被杀后文件系统与数据库可能失配：以文件实际长度为准
        if (file.exists() && file.length() > 0 && file.length() != download.downloadedBytes) {
            Log.d(
                TAG,
                "File size (${file.length()}) != DB (${download.downloadedBytes}); syncing DB",
            )
            downloadDao.updateProgress(
                downloadId,
                file.length(),
                download.totalBytes,
                download.status,
            )
        }

        var existingBytes = if (file.exists()) file.length() else 0L
        Log.d(TAG, "Resume state: existing=$existingBytes expected=$expectedBytes for ID: $downloadId")

        // 已完成：上次进程在 COMPLETED 落库前被杀 / JS 重试了已完整的文件。
        // 不得再发 Range（bytes=total- 会得到 416，旧逻辑会误删完整文件）。
        if (expectedBytes > 0 && existingBytes == expectedBytes) {
            Log.d(TAG, "File already complete; skipping network for ID: $downloadId")
            downloadDao.updateProgress(
                downloadId,
                existingBytes,
                expectedBytes,
                DownloadStatus.COMPLETED,
            )
            return@withContext Result.success()
        }

        // 本地半截文件比期望还大 = 脏数据，先清掉再请求（否则 Range 偏移必然错）
        if (existingBytes > 0 && expectedBytes > 0 && existingBytes > expectedBytes) {
            Log.w(TAG, "Partial file exceeds expected size; deleting: ${file.absolutePath}")
            file.delete()
            downloadDao.updateEtag(downloadId, null)
            downloadDao.updateProgress(downloadId, 0, expectedBytes, DownloadStatus.RUNNING)
            existingBytes = 0
        }

        // 无校验器（v2.0.2 之前留下的半截文件）无法保证本地前缀 = 远端当前版本，
        // 拼上去可能得到同尺寸的损坏文件；宁可从头下，也不做未校验拼接。
        if (existingBytes > 0 && download.etag == null) {
            Log.w(
                TAG,
                "No validator for existing partial; restarting instead of unverified resume",
            )
            file.delete()
            downloadDao.updateEtag(downloadId, null)
            downloadDao.updateProgress(
                downloadId,
                0,
                expectedBytes.coerceAtLeast(download.totalBytes),
                DownloadStatus.RUNNING,
            )
            existingBytes = 0
        }

        val request = Request.Builder()
            .url(download.url)
            .header("User-Agent", "PocketPal/${BuildConfig.VERSION_NAME} (ai.pocketpal)")
            // 原生字节直传：禁止透明 gzip（否则 Range 按解压后偏移续传会错位）
            .header("Accept-Encoding", "identity")
            .apply {
                if (existingBytes > 0) {
                    addHeader("Range", "bytes=$existingBytes-")
                    download.etag?.let { addHeader("If-Range", it) }
                }
                download.authToken?.let { addHeader("Authorization", "Bearer $it") }
            }
            .build()

        val runningRows = downloadDao.updateStatusUnlessCancelled(
            downloadId,
            DownloadStatus.RUNNING,
            null,
        )
        if (runningRows == 0) {
            Log.d(TAG, "Download was cancelled before request; aborting: $downloadId")
            return@withContext Result.failure()
        }

        try {
            val client = buildClient(forceHttp1)
            val response = suspendCoroutine<Response> { continuation ->
                val call = client.newCall(request)
                currentCall = call
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (call.isCanceled()) {
                            Log.d(TAG, "Network request cancelled for ID: $downloadId")
                        } else {
                            Log.e(
                                TAG,
                                "Network request failed for ID: $downloadId: " +
                                    "${e.javaClass.simpleName}: ${e.message}",
                                e,
                            )
                        }
                        continuation.resumeWithException(e)
                    }

                    override fun onResponse(call: Call, response: Response) {
                        continuation.resume(response)
                    }
                })
            }
            currentCall = null

            response.use { resp ->
                Log.d(
                    TAG,
                    "Response for ID $downloadId: code=${resp.code} " +
                        "protocol=${resp.protocol} host=${request.url.host}",
                )

                if (!resp.isSuccessful) {
                    val kind = DownloadPolicy.classifyHttpStatus(resp.code)
                    Log.e(TAG, "HTTP failure for ID $downloadId: HTTP ${resp.code} ($kind)")
                    if (kind == DownloadFailureKind.RANGE_INVALID && file.exists()) {
                        Log.w(TAG, "Range rejected; deleting stale partial file")
                        file.delete()
                        downloadDao.updateEtag(downloadId, null)
                        downloadDao.updateProgress(
                            downloadId,
                            0,
                            expectedBytes.coerceAtLeast(download.totalBytes),
                            DownloadStatus.RUNNING,
                        )
                    }
                    return@withContext retryOrFail(downloadId, kind, "HTTP ${resp.code}")
                }

                // 没发 Range 却收到 206：服务端/代理异常，正文不是完整文件，不能落盘
                if (resp.code == 206 && existingBytes <= 0) {
                    return@withContext retryOrFail(
                        downloadId,
                        DownloadFailureKind.NETWORK,
                        "Server returned 206 without a range request",
                    )
                }

                // 续传对齐：206 必须从本地已有字节数开始，否则拼接会错位
                if (resp.code == 206) {
                    val contentRange = resp.header("Content-Range")
                    val rangeStart = DownloadPolicy.parseContentRangeStart(contentRange)
                    if (rangeStart == null || rangeStart != existingBytes) {
                        Log.e(
                            TAG,
                            "Content-Range start mismatch: header=$contentRange requested=$existingBytes",
                        )
                        file.delete()
                        downloadDao.updateEtag(downloadId, null)
                        downloadDao.updateProgress(
                            downloadId,
                            0,
                            expectedBytes.coerceAtLeast(download.totalBytes),
                            DownloadStatus.RUNNING,
                        )
                        return@withContext retryOrFail(
                            downloadId,
                            DownloadFailureKind.RANGE_INVALID,
                            "Content-Range start mismatch: $contentRange",
                        )
                    }
                    val remoteTotal = DownloadPolicy.parseContentRangeTotal(contentRange)
                    if (expectedBytes > 0 && remoteTotal != null && remoteTotal != expectedBytes) {
                        Log.e(
                            TAG,
                            "Remote size changed: $remoteTotal != expected $expectedBytes",
                        )
                        file.delete()
                        downloadDao.updateEtag(downloadId, null)
                        downloadDao.updateProgress(
                            downloadId,
                            0,
                            remoteTotal,
                            DownloadStatus.RUNNING,
                        )
                        return@withContext retryOrFail(
                            downloadId,
                            DownloadFailureKind.OTHER,
                            "Remote size $remoteTotal != expected $expectedBytes",
                        )
                    }
                }

                val action = DownloadPolicy.decideStart(existingBytes, expectedBytes, resp.code)
                if (action == StartAction.RESTART && file.exists()) {
                    Log.w(TAG, "Restarting download from scratch: ${file.absolutePath}")
                    file.delete()
                    downloadDao.updateProgress(
                        downloadId,
                        0,
                        expectedBytes.coerceAtLeast(download.totalBytes),
                        DownloadStatus.RUNNING,
                    )
                }

                // 记录 ETag/Last-Modified 供下一次 If-Range 校验（200/206 都适用）
                val etag = resp.header("ETag") ?: resp.header("Last-Modified")
                if (etag != null && etag != download.etag) {
                    downloadDao.updateEtag(downloadId, etag)
                } else if (etag == null && download.etag != null) {
                    downloadDao.updateEtag(downloadId, null)
                }

                val body = resp.body
                if (body == null) {
                    return@withContext retryOrFail(
                        downloadId,
                        DownloadFailureKind.NETWORK,
                        "Empty response body",
                    )
                }

                val contentLength = body.contentLength()
                // 全量 200：远端大小与清单不符 = 源文件已变更，重试无意义，直接失败
                if (resp.code == 200 &&
                    expectedBytes > 0 &&
                    contentLength > 0 &&
                    contentLength != expectedBytes
                ) {
                    Log.e(
                        TAG,
                        "Remote size mismatch: $contentLength != expected $expectedBytes",
                    )
                    return@withContext retryOrFail(
                        downloadId,
                        DownloadFailureKind.OTHER,
                        "Remote size $contentLength != expected $expectedBytes",
                    )
                }
                val bytesOnDisk = if (file.exists()) file.length() else 0L
                val totalBytes = when {
                    expectedBytes > 0 -> expectedBytes
                    resp.code == 206 && contentLength > 0 -> bytesOnDisk + contentLength
                    contentLength > 0 -> contentLength
                    else -> maxOf(download.totalBytes, bytesOnDisk)
                }
                Log.d(
                    TAG,
                    "Writing ID $downloadId: action=$action bytesOnDisk=$bytesOnDisk total=$totalBytes",
                )

                var bytesWritten = bytesOnDisk
                var lastNotificationPercent = -1
                val appendMode = action == StartAction.APPEND
                FileOutputStream(file, appendMode).buffered().use { output ->
                    body.byteStream().buffered().use { input ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var bytes = input.read(buffer)

                        while (bytes >= 0) {
                            if (isStopped) {
                                Log.d(
                                    TAG,
                                    "Worker stopped during transfer; leaving partial for resume: $downloadId",
                                )
                                return@withContext Result.failure()
                            }

                            val currentDownload = downloadDao.getDownload(downloadId)
                            if (currentDownload?.status == DownloadStatus.PAUSED) {
                                Log.d(TAG, "Download paused during transfer for ID: $downloadId")
                                return@withContext Result.retry()
                            }

                            output.write(buffer, 0, bytes)
                            bytesWritten += bytes

                            val currentTime = System.currentTimeMillis()
                            if (currentTime - lastProgressUpdate >= progressInterval) {
                                val progress = workDataOf(
                                    KEY_PROGRESS to bytesWritten,
                                    KEY_TOTAL to totalBytes,
                                )
                                setProgress(progress)
                                downloadDao.updateProgress(
                                    downloadId,
                                    bytesWritten,
                                    totalBytes,
                                    DownloadStatus.RUNNING,
                                )
                                lastProgressUpdate = currentTime

                                if (totalBytes > 0) {
                                    val percent =
                                        ((bytesWritten * 100) / totalBytes).toInt().coerceIn(0, 100)
                                    if (percent != lastNotificationPercent) {
                                        lastNotificationPercent = percent
                                        try {
                                            setForeground(createForegroundInfo(downloadId, percent))
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            Log.w(TAG, "Foreground progress update failed", e)
                                        }
                                    }
                                }
                            }

                            bytes = input.read(buffer)
                        }
                    }
                }

                if (!DownloadPolicy.isComplete(bytesWritten, expectedBytes)) {
                    val finalSize = if (file.exists()) file.length() else bytesWritten
                    Log.e(
                        TAG,
                        "Size check failed for ID $downloadId: " +
                            "wrote=$bytesWritten onDisk=$finalSize expected=$expectedBytes",
                    )
                    // 超出期望 = 脏拼接，删掉重来；不足 = 保留半截继续续传
                    if (expectedBytes > 0 && finalSize > expectedBytes && file.exists()) {
                        file.delete()
                        downloadDao.updateEtag(downloadId, null)
                    }
                    return@withContext retryOrFail(
                        downloadId,
                        DownloadFailureKind.SIZE_MISMATCH,
                        "Size mismatch: got $finalSize expected $expectedBytes",
                    )
                }

                Log.d(TAG, "Download completed for ID $downloadId: $bytesWritten bytes")
                downloadDao.updateProgress(
                    downloadId,
                    bytesWritten,
                    totalBytes,
                    DownloadStatus.COMPLETED,
                )
                Result.success()
            }
        } catch (e: CancellationException) {
            // 结构化并发：取消异常必须原样抛回 WorkManager
            throw e
        } catch (e: Exception) {
            val currentDownload = downloadDao.getDownload(downloadId)
            if (currentDownload?.status == DownloadStatus.CANCELLED) {
                Log.d(TAG, "Download was cancelled; keeping CANCELLED status for ID: $downloadId")
                return@withContext Result.failure()
            }
            if (isStopped) {
                Log.d(TAG, "Worker stopped; preserving DB status for resume: $downloadId")
                return@withContext Result.failure()
            }
            val kind = DownloadPolicy.classifyException(e)
            Log.e(
                TAG,
                "Download failed for ID $downloadId ($kind): " +
                    "${e.javaClass.simpleName}: ${e.message}",
                e,
            )
            retryOrFail(downloadId, kind, e.message ?: e.javaClass.simpleName)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return
        }
        val manager =
            applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "模型下载",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "模型文件下载进度"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun notificationIdFor(downloadId: String): Int =
        NOTIFICATION_ID_BASE + (downloadId.hashCode() and 0x7FFFFFFF) % 1000

    private fun buildNotification(downloadId: String, percent: Int): Notification {
        ensureNotificationChannel()
        val launchIntent = applicationContext.packageManager
            .getLaunchIntentForPackage(applicationContext.packageName)
        val contentIntent = launchIntent?.let {
            PendingIntent.getActivity(
                applicationContext,
                0,
                it,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
        return NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("小黄鸡 · 模型下载")
            .setContentText(
                if (percent >= 0) "正在下载模型… $percent%" else "正在下载模型…",
            )
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .apply {
                if (percent >= 0) {
                    setProgress(100, percent, false)
                } else {
                    setProgress(0, 0, true)
                }
            }
            .apply {
                if (contentIntent != null) {
                    setContentIntent(contentIntent)
                }
            }
            .build()
    }

    private fun createForegroundInfo(downloadId: String, percent: Int): ForegroundInfo {
        val notification = buildNotification(downloadId, percent)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationIdFor(downloadId),
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            ForegroundInfo(notificationIdFor(downloadId), notification)
        }
    }

    private fun buildClient(forceHttp1: Boolean): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .apply {
                if (forceHttp1) {
                    protocols(listOf(Protocol.HTTP_1_1))
                }
            }
            .addInterceptor(ProgressInterceptor())
            .build()

    private suspend fun retryOrFail(
        downloadId: String,
        kind: DownloadFailureKind,
        message: String,
    ): Result {
        return if (DownloadPolicy.shouldRetry(kind, runAttemptCount)) {
            Log.w(
                TAG,
                "Retrying download $downloadId after $kind " +
                    "(attempt ${runAttemptCount + 1}/${DownloadPolicy.MAX_ATTEMPTS}): $message",
            )
            val updated = downloadDao.updateStatusUnlessCancelled(
                downloadId,
                DownloadStatus.RUNNING,
                null,
            )
            if (updated == 0) {
                Log.d(TAG, "Download was cancelled; not scheduling retry: $downloadId")
                Result.failure()
            } else {
                Result.retry()
            }
        } else {
            Log.e(TAG, "Giving up on download $downloadId after $kind: $message")
            downloadDao.updateStatusUnlessCancelled(
                downloadId,
                DownloadStatus.FAILED,
                message,
            )
            Result.failure()
        }
    }

    companion object {
        private const val TAG = "DownloadWorker"
        const val KEY_DOWNLOAD_ID = "download_id"
        const val KEY_PROGRESS = "progress"
        const val KEY_TOTAL = "total"
        const val KEY_PROGRESS_INTERVAL = "progress_interval"
        const val KEY_FORCE_HTTP1 = "force_http1"
        const val DEFAULT_PROGRESS_INTERVAL = 1000L // 1 second default
        private const val CHANNEL_ID = "model_download_channel"
        private const val NOTIFICATION_ID_BASE = 7100

        fun createWorkRequest(
            downloadId: String,
            progressInterval: Long = DEFAULT_PROGRESS_INTERVAL,
            forceHttp1: Boolean = false,
        ): OneTimeWorkRequest {
            Log.d(TAG, "Creating work request for download ID: $downloadId with progress interval: $progressInterval ms")
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                .build()

            return OneTimeWorkRequestBuilder<DownloadWorker>()
                .setConstraints(constraints)
                .setInputData(
                    workDataOf(
                        KEY_DOWNLOAD_ID to downloadId,
                        KEY_PROGRESS_INTERVAL to progressInterval,
                        // A/B 实验开关：仅首次入队生效（重试/恢复不持久化该标志）
                        KEY_FORCE_HTTP1 to forceHttp1,
                    ),
                )
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    WorkRequest.MIN_BACKOFF_MILLIS,
                    java.util.concurrent.TimeUnit.MILLISECONDS,
                )
                .build()
        }
    }
}

class ProgressInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalResponse = chain.proceed(chain.request())
        val originalBody = originalResponse.body

        return originalResponse.newBuilder()
            .body(if (originalBody != null) ProgressResponseBody(originalBody) else null)
            .build()
    }
}