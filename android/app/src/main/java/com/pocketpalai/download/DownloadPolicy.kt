package com.pocketpal.download

import java.io.IOException

/**
 * 下载重试/续传的纯决策逻辑（与 IO 解耦，便于单测）。
 *
 * 失败分类决定是否重试；重试次数有上限，耗尽后由 Worker 落 FAILED。
 * 续传模式由「本地已有字节数 + 期望字节数 + 响应码」共同决定：
 * - 206 且本地有合法半截文件 → APPEND
 * - 200 且本地有半截文件 → RESTART（服务端忽略了 Range，必须整下）
 * - 416 / 本地字节数超过期望 → RESTART（删脏文件，下一次从头）
 */
internal enum class DownloadFailureKind {
    NETWORK,
    SERVER,
    RANGE_INVALID,
    SIZE_MISMATCH,
    CANCELLED,
    OTHER,
}

internal enum class StartAction {
    START_FRESH,
    APPEND,
    RESTART,
}

internal object DownloadPolicy {
    const val MAX_ATTEMPTS = 6

    fun shouldRetry(kind: DownloadFailureKind, runAttemptCount: Int): Boolean {
        val retryable = when (kind) {
            DownloadFailureKind.NETWORK,
            DownloadFailureKind.SERVER,
            DownloadFailureKind.RANGE_INVALID,
            DownloadFailureKind.SIZE_MISMATCH -> true

            DownloadFailureKind.CANCELLED,
            DownloadFailureKind.OTHER -> false
        }
        return retryable && runAttemptCount + 1 < MAX_ATTEMPTS
    }

    fun classifyHttpStatus(code: Int): DownloadFailureKind = when {
        code == 416 -> DownloadFailureKind.RANGE_INVALID
        code in 500..599 -> DownloadFailureKind.SERVER
        else -> DownloadFailureKind.OTHER
    }

    fun classifyException(error: Throwable): DownloadFailureKind = when (error) {
        // 本地文件系统错误不是网络瞬断：重试 6 次只会拖 5 分钟
        is java.io.FileNotFoundException -> DownloadFailureKind.OTHER
        is SecurityException -> DownloadFailureKind.OTHER
        is IOException -> DownloadFailureKind.NETWORK
        else -> DownloadFailureKind.OTHER
    }

    fun decideStart(
        existingBytes: Long,
        expectedBytes: Long,
        responseCode: Int,
    ): StartAction = when (responseCode) {
        416 -> StartAction.RESTART
        206 -> {
            val usablePartial =
                existingBytes > 0 &&
                    (expectedBytes <= 0 || existingBytes <= expectedBytes)
            if (usablePartial) {
                StartAction.APPEND
            } else {
                StartAction.RESTART
            }
        }
        200 -> if (existingBytes > 0) {
            StartAction.RESTART
        } else {
            StartAction.START_FRESH
        }
        else -> StartAction.START_FRESH
    }

    /** 期望字节数未知（<=0）时不预支校验成本，信任传输层；已知时必须精确相等。 */
    fun isComplete(bytesWritten: Long, expectedBytes: Long): Boolean =
        expectedBytes <= 0 || bytesWritten == expectedBytes

    private val CONTENT_RANGE_REGEX =
        Regex("""bytes\s+(\d+)-(\d+)/(\d+|\*)""", RegexOption.IGNORE_CASE)

    /** `Content-Range: bytes START-END/TOTAL` 的 START；缺失/非法返回 null。 */
    fun parseContentRangeStart(header: String?): Long? {
        val match = CONTENT_RANGE_REGEX.matchEntire(header?.trim() ?: return null)
            ?: return null
        return match.groupValues[1].toLongOrNull()
    }

    /** `Content-Range: bytes START-END/TOTAL` 的 TOTAL；`*` 或缺失返回 null。 */
    fun parseContentRangeTotal(header: String?): Long? {
        val match = CONTENT_RANGE_REGEX.matchEntire(header?.trim() ?: return null)
            ?: return null
        return match.groupValues[3].toLongOrNull()
    }
}