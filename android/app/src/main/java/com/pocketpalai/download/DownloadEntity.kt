package com.pocketpal.download

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey
    val id: String,
    val url: String,
    val destination: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val status: DownloadStatus,
    val priority: Int,
    val networkType: NetworkType,
    val createdAt: Long,
    val error: String? = null,
    val authToken: String? = null,
    // 期望字节数（catalog 清单为唯一真源；0 = 未知，跳过完成校验）
    val expectedBytes: Long = 0,
    // 续传一致性：ETag/Last-Modified（If-Range）
    val etag: String? = null
)

enum class DownloadStatus {
    QUEUED, RUNNING, PAUSED, COMPLETED, FAILED, CANCELLED
}

enum class NetworkType {
    ANY, WIFI
} 