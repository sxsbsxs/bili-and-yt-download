package com.sxsbsxs.biliandyt.engine.ytdlp

import android.content.Context
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.data.model.EngineType
import com.sxsbsxs.biliandyt.engine.DownloadEngine
import com.sxsbsxs.biliandyt.engine.EngineProgress
import com.sxsbsxs.biliandyt.engine.EngineResult
import com.sxsbsxs.biliandyt.security.CookieAccount
import com.sxsbsxs.biliandyt.security.CookieVault
import dev.ffmpegkit_maintained.ytdlp.DownloadProgressCallback
import dev.ffmpegkit_maintained.ytdlp.YtDlp
import dev.ffmpegkit_maintained.ytdlp.YtDlpRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ExecutionException

/** Executes yt-dlp inside the app's embedded Python runtime. */
class YtDlpDownloadEngine(
    context: Context,
    private val cookieVault: CookieVault
) : DownloadEngine {
    private val appContext = context.applicationContext
    override val engineType = EngineType.YT_DLP

    override suspend fun download(
        task: DownloadTask,
        onProgress: suspend (EngineProgress) -> Unit
    ): EngineResult = withContext(Dispatchers.IO) {
        val directory = File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, "downloads")
            .apply { check(isDirectory || mkdirs()) { "无法创建下载目录" } }
        val outputTemplate = File(directory, "${task.id}.%(ext)s").absolutePath
        val request = YtDlpRequest(task.sourceUrl)
            .setOutputTemplate(outputTemplate)
            .addOption("--no-playlist")
            .addOption("--newline")
            .addOption("--no-warnings")
            .addOption("-f", formatSelector(task.quality))

        cookieVault.read(CookieAccount.YOUTUBE)?.takeIf { it.isNotBlank() }?.let {
            request.addOption("--add-header", "Cookie: $it")
        }

        val callback = DownloadProgressCallback { progress, _, _ ->
            val percent = progress.takeIf { it.isFinite() }?.coerceIn(0f, 100f) ?: 0f
            runBlocking {
                onProgress(
                    EngineProgress(
                        downloadedBytes = 0L,
                        totalBytes = null,
                        bytesPerSecond = 0L,
                        progressPercent = percent
                    )
                )
            }
        }

        val response = try {
            YtDlp.executeAsync(request, callback).get()
        } catch (failure: ExecutionException) {
            throw (failure.cause ?: failure)
        }
        if (!response.isSuccess) {
            throw IllegalStateException("yt-dlp 下载失败，退出码：${response.exitCode}")
        }

        val output = directory.listFiles()
            ?.filter { it.isFile && it.name.startsWith(task.id) && !it.name.endsWith(".part") }
            ?.maxByOrNull { it.lastModified() }
            ?: throw IllegalStateException("yt-dlp 已结束，但没有找到输出文件")
        if (output.length() <= 0L) throw IllegalStateException("yt-dlp 输出文件为空")
        onProgress(EngineProgress(0L, null, 0L, 100f))
        EngineResult(output.absolutePath)
    }

    private fun formatSelector(quality: String?): String {
        val height = quality?.filter { it.isDigit() }?.toIntOrNull()
        return if (height != null && height in 144..4320) {
            "best[height<=$height]/best"
        } else {
            "best"
        }
    }
}
