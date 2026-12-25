package com.sxsbsxs.biliandyt.data.model
import androidx.room.Entity
import androidx.room.PrimaryKey
enum class SourceType { BILIBILI, YOUTUBE, OTHER }
enum class EngineType { BILIBILI_NATIVE, YT_DLP }
enum class DownloadStatus { PENDING, FETCHING_INFO, READY, QUEUED, DOWNLOADING, PAUSED, MERGING, COMPLETED, FAILED, CANCELLED }
@Entity(tableName = "download_tasks")
data class DownloadTask(
 @PrimaryKey val id:String, val sourceUrl:String, val normalizedUrl:String,
 val title:String?=null, val coverUrl:String?=null, val uploader:String?=null,
 val sourceType:SourceType, val engineType:EngineType, val status:DownloadStatus,
 val progress:Float=0f, val downloadedBytes:Long=0L, val totalBytes:Long?=null,
 val speed:Long=0L, val outputPath:String?=null, val fileName:String?=null,
 val format:String?=null, val quality:String?=null, val codec:String?=null,
 val errorCode:String?=null, val errorMessage:String?=null,
 val createdAt:Long, val updatedAt:Long, val completedAt:Long?=null,
 /** Optional user-scheduled start time in epoch milliseconds. */
 val scheduledAt:Long?=null
)
