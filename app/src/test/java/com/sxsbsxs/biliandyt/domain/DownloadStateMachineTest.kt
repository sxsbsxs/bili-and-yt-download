package com.sxsbsxs.biliandyt.domain
import com.sxsbsxs.biliandyt.data.model.DownloadStatus
import org.junit.Assert.*
import org.junit.Test
class DownloadStateMachineTest {
 @Test fun pauseResumePathIsValid() {
  assertTrue(DownloadStateMachine.canTransition(DownloadStatus.DOWNLOADING,DownloadStatus.PAUSED))
  assertTrue(DownloadStateMachine.canTransition(DownloadStatus.PAUSED,DownloadStatus.QUEUED))
  assertTrue(DownloadStateMachine.canTransition(DownloadStatus.QUEUED,DownloadStatus.DOWNLOADING))
 }
 @Test fun mergingCanComplete() {
  assertTrue(DownloadStateMachine.canTransition(DownloadStatus.DOWNLOADING,DownloadStatus.MERGING))
  assertTrue(DownloadStateMachine.canTransition(DownloadStatus.MERGING,DownloadStatus.COMPLETED))
 }
 @Test fun completedIsTerminalAndCancelledCanBeRetried() {
  assertFalse(DownloadStateMachine.canTransition(DownloadStatus.COMPLETED,DownloadStatus.QUEUED))
  assertFalse(DownloadStateMachine.canTransition(DownloadStatus.CANCELLED,DownloadStatus.DOWNLOADING))
  assertTrue(DownloadStateMachine.canTransition(DownloadStatus.CANCELLED,DownloadStatus.QUEUED))
 }
}
