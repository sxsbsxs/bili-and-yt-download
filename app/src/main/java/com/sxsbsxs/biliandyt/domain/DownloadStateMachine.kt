package com.sxsbsxs.biliandyt.domain
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
class InvalidDownloadTransition(val from:DownloadStatus,val to:DownloadStatus):IllegalStateException("Illegal download transition: $from -> $to")
object DownloadStateMachine {
 private val allowed=mapOf(
  DownloadStatus.PENDING to setOf(DownloadStatus.FETCHING_INFO,DownloadStatus.QUEUED,DownloadStatus.CANCELLED,DownloadStatus.FAILED),
  DownloadStatus.FETCHING_INFO to setOf(DownloadStatus.READY,DownloadStatus.QUEUED,DownloadStatus.FAILED,DownloadStatus.CANCELLED),
  DownloadStatus.READY to setOf(DownloadStatus.QUEUED,DownloadStatus.CANCELLED),
  DownloadStatus.QUEUED to setOf(DownloadStatus.DOWNLOADING,DownloadStatus.PAUSED,DownloadStatus.FAILED,DownloadStatus.CANCELLED),
  DownloadStatus.DOWNLOADING to setOf(DownloadStatus.PAUSED,DownloadStatus.QUEUED,DownloadStatus.MERGING,DownloadStatus.COMPLETED,DownloadStatus.FAILED,DownloadStatus.CANCELLED),
  DownloadStatus.PAUSED to setOf(DownloadStatus.QUEUED,DownloadStatus.CANCELLED,DownloadStatus.FAILED),
  DownloadStatus.MERGING to setOf(DownloadStatus.COMPLETED,DownloadStatus.FAILED,DownloadStatus.CANCELLED,DownloadStatus.QUEUED),
  DownloadStatus.FAILED to setOf(DownloadStatus.QUEUED,DownloadStatus.CANCELLED),
  DownloadStatus.COMPLETED to emptySet(),DownloadStatus.CANCELLED to setOf(DownloadStatus.QUEUED)
 )
 fun canTransition(from:DownloadStatus,to:DownloadStatus)=to in allowed[from].orEmpty()
 fun transition(from:DownloadStatus,to:DownloadStatus) { if(!canTransition(from,to)) throw InvalidDownloadTransition(from,to) }
}
