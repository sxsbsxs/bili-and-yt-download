package com.sxsbsxs.biliandyt.engine
import com.sxsbsxs.biliandyt.data.model.*
import com.sxsbsxs.biliandyt.domain.DownloadRepository
import com.sxsbsxs.biliandyt.security.SafeLog
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.net.URI
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
class DownloadManager(private val repository:DownloadRepository,maxConcurrentDownloads:Int=3) {
 private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
 private val slots=Semaphore(maxConcurrentDownloads.coerceIn(1,8))
 private val engines=ConcurrentHashMap<EngineType,DownloadEngine>()
 private val jobs=ConcurrentHashMap<String,Job>()
 fun registerEngine(engine:DownloadEngine) {
  engines[engine.engineType]=engine
  scope.launch { repository.getQueuedTasks().filter { it.engineType==engine.engineType }.forEach(::dispatch) }
 }
 suspend fun enqueue(url:String):DownloadTask {
  val normalized=url.trim()
  require(normalized.startsWith("https://")||normalized.startsWith("http://")) { "请输入有效的 http/https 视频链接" }
  val host=runCatching { URI(normalized).host.orEmpty().lowercase() }.getOrDefault("")
  val source=when {
   host=="bilibili.com"||host.endsWith(".bilibili.com")||host=="b23.tv"||host=="bili2233.cn" -> SourceType.BILIBILI
   host=="youtube.com"||host.endsWith(".youtube.com")||host=="youtu.be" -> SourceType.YOUTUBE
   else -> SourceType.OTHER
  }
  val now=System.currentTimeMillis()
  val task=DownloadTask(UUID.randomUUID().toString(),normalized,normalized,sourceType=source,
   engineType=if(source==SourceType.BILIBILI) EngineType.BILIBILI_NATIVE else EngineType.YT_DLP,
   status=DownloadStatus.QUEUED,createdAt=now,updatedAt=now)
  repository.create(task)
  dispatch(task)
  return task
 }
 suspend fun pause(id:String) { repository.transition(id,DownloadStatus.PAUSED); jobs.remove(id)?.cancelAndJoin() }
 suspend fun resume(id:String) { repository.transition(id,DownloadStatus.QUEUED); repository.getTask(id)?.let(::dispatch) }
 suspend fun cancel(id:String) { repository.transition(id,DownloadStatus.CANCELLED); jobs.remove(id)?.cancelAndJoin() }
 suspend fun retry(id:String) { repository.transition(id,DownloadStatus.QUEUED); repository.getTask(id)?.let(::dispatch) }
 suspend fun delete(id:String,deleteOutputFile:Boolean) {
  jobs.remove(id)?.cancelAndJoin()
  val task=repository.getTask(id)?:return
  if(deleteOutputFile&&!task.outputPath.isNullOrBlank()) {
   val file=File(task.outputPath).canonicalFile
   if(file.isFile && !file.delete()) throw IllegalStateException("无法删除下载文件")
  }
  repository.delete(id)
 }
 suspend fun recoverAfterProcessStart()=repository.recoverInterruptedTasks()
 private fun dispatch(task:DownloadTask) {
  val engine=engines[task.engineType]?:return
  if(jobs.containsKey(task.id)) return
  val job=scope.launch(start=CoroutineStart.LAZY) {
   slots.withPermit {
    try {
     val latest=repository.getTask(task.id)?:return@withPermit
     if(latest.status!=DownloadStatus.QUEUED) return@withPermit
     repository.transition(task.id,DownloadStatus.DOWNLOADING)
     val result=engine.download(latest) { p -> repository.updateProgress(task.id,p.downloadedBytes,p.totalBytes,p.bytesPerSecond) }
     val current=repository.getTask(task.id)?:return@withPermit
     if(current.status==DownloadStatus.DOWNLOADING) {
      if(result.requiresMerge) repository.transition(task.id,DownloadStatus.MERGING)
      repository.updateOutputPath(task.id,result.outputPath)
      repository.transition(task.id,DownloadStatus.COMPLETED)
     }
    } catch(cancelled:CancellationException) { throw cancelled }
    catch(failure:Exception) {
     val current=repository.getTask(task.id)
     if(current!=null&&current.status in setOf(DownloadStatus.DOWNLOADING,DownloadStatus.MERGING)) {
      SafeLog.e("DownloadManager","Download task failed: "+task.id,failure)
      repository.transition(task.id,DownloadStatus.FAILED,failure.javaClass.simpleName,SafeLog.redact(failure.message?: "下载引擎发生未知错误"))
     }
    } finally { jobs.remove(task.id) }
   }
  }
  if(jobs.putIfAbsent(task.id,job)==null) job.start() else job.cancel()
 }
 fun close() { scope.cancel(); jobs.clear() }
}
