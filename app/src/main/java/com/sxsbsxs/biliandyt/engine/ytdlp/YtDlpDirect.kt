package com.sxsbsxs.biliandyt.engine.ytdlp

import com.chaquo.python.PyException
import com.chaquo.python.PyObject
import com.chaquo.python.Python
import dev.ffmpegkit_maintained.ytdlp.DownloadProgressCallback
import dev.ffmpegkit_maintained.ytdlp.LogCallback
import dev.ffmpegkit_maintained.ytdlp.YtDlpException
import dev.ffmpegkit_maintained.ytdlp.YtDlpRequest
import dev.ffmpegkit_maintained.ytdlp.YtDlpResponse
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future

/**
 * Executes yt-dlp through its own option parser instead of the library's
 * `ytdlp_runner` whitelist. The whitelist silently drops everything it does not
 * know (--ffmpeg-location, --js-runtimes, --plugin-dirs, --retries,
 * --socket-timeout, --concurrent-fragments, --use-postprocessor, ...), which made
 * FFmpeg-based merging fail with "ffmpeg is not installed" even though the
 * binaries are bundled in the APK.
 */
object YtDlpDirect {
    private const val MODULE_NAME = "biliandyt_ytdlp"

    private val executor: ExecutorService = Executors.newCachedThreadPool { runnable ->
        Thread(runnable, "ytdlp-direct").apply { isDaemon = true }
    }

    @Volatile
    private var moduleHandle: PyObject? = null

    fun execute(request: YtDlpRequest, progress: DownloadProgressCallback): YtDlpResponse {
        val code = invoke("execute", request, progress, null)
        return YtDlpResponse(code, "", "")
    }

    fun executeDebug(
        request: YtDlpRequest,
        log: LogCallback,
        progress: DownloadProgressCallback
    ): YtDlpResponse {
        val code = invoke("execute_debug", request, progress, log)
        return YtDlpResponse(code, "", "")
    }

    fun executeAsync(request: YtDlpRequest, progress: DownloadProgressCallback): Future<YtDlpResponse> =
        executor.submit(Callable { execute(request, progress) })

    fun executeDebugAsync(
        request: YtDlpRequest,
        log: LogCallback,
        progress: DownloadProgressCallback
    ): Future<YtDlpResponse> = executor.submit(Callable { executeDebug(request, log, progress) })

    private fun invoke(
        function: String,
        request: YtDlpRequest,
        progress: DownloadProgressCallback,
        log: LogCallback?
    ): Int {
        val module = module()
        val flags = ArrayList(request.options)
        val template = request.outputTemplate.orEmpty()
        val result = try {
            if (log == null) {
                module.callAttr(function, request.url, template, flags, progress)
            } else {
                module.callAttr(function, request.url, template, flags, log, progress)
            }
        } catch (failure: PyException) {
            throw YtDlpException(failure.message ?: "yt-dlp 执行失败", failure)
        }
        return result.toJava(Int::class.javaObjectType).toInt()
    }

    private fun module(): PyObject {
        moduleHandle?.let { return it }
        synchronized(this) {
            moduleHandle?.let { return it }
            val created = createModule()
            moduleHandle = created
            return created
        }
    }

    private fun createModule(): PyObject {
        if (!Python.isStarted()) {
            throw YtDlpException("yt-dlp Python 运行时尚未启动，请检查应用安装包后重试。")
        }
        val python = Python.getInstance()
        val module = python.getModule("types").callAttr("ModuleType", MODULE_NAME)
        val moduleRegistry = python.getModule("sys").get("modules")
            ?: throw YtDlpException("Python sys.modules 不可用。")
        moduleRegistry.callAttr("__setitem__", MODULE_NAME, module)
        python.getModule("builtins").callAttr("exec", PYTHON_SOURCE, module.get("__dict__"))
        return module
    }

    private val PYTHON_SOURCE = """
import yt_dlp
from yt_dlp.options import parseOpts


def _to_params(cli_flags, output_template):
    flags = [str(flag) for flag in list(cli_flags or []) if str(flag)]
    _, parsed, _ = parseOpts(flags, ignore_config_files=True)
    params = dict(parsed) if isinstance(parsed, dict) else dict(vars(parsed))
    if output_template:
        params['outtmpl'] = {'default': str(output_template)}
    return params


def _progress_line(data):
    parts = []
    percent = str(data.get('_percent_str') or '').strip()
    if percent:
        parts.append(percent)
    total = data.get('_total_bytes_str') or data.get('_total_bytes_estimate_str')
    if total:
        parts.append('of ' + str(total).strip())
    speed = data.get('_speed_str')
    if speed:
        parts.append('at ' + str(speed).strip())
    eta = data.get('_eta_str')
    if eta:
        parts.append('ETA ' + str(eta).strip())
    return '[download] ' + ' '.join(parts)


def _run(url, output_template, cli_flags, progress_callback, log_callback):
    params = _to_params(cli_flags, output_template)
    state = {'percent': 0.0}

    def emit(text, percent=None):
        if progress_callback is None:
            return
        value = state['percent'] if percent is None else percent
        progress_callback.onProgressUpdate(float(value), -1, str(text))

    class _Logger:
        def debug(self, msg):
            text = str(msg)
            if not text:
                return
            if log_callback is not None:
                log_callback.onLog('debug', text)
            elif not text.startswith('['):
                emit(text)

        def info(self, msg):
            self.debug(msg)

        def warning(self, msg):
            text = str(msg)
            if log_callback is not None:
                log_callback.onLog('warning', text)
            else:
                emit(text)

        def error(self, msg):
            text = str(msg)
            if log_callback is not None:
                log_callback.onLog('error', text)
            else:
                emit(text)

    params.setdefault('logger', _Logger())

    def hook(data):
        status = data.get('status')
        if status == 'finished':
            state['percent'] = 100.0
            emit('[download] 100%', 100.0)
        elif status == 'downloading':
            percent = state['percent']
            try:
                percent = float(str(data.get('_percent_str') or '0').strip().rstrip('%'))
            except Exception:
                percent = state['percent']
            state['percent'] = percent
            emit(_progress_line(data), percent)

    hooks = list(params.get('progress_hooks') or [])
    hooks.append(hook)
    params['progress_hooks'] = hooks

    with yt_dlp.YoutubeDL(params) as ydl:
        return int(ydl.download([str(url)]) or 0)


def execute(url, output_template, cli_flags, progress_callback):
    return _run(url, output_template, cli_flags, progress_callback, None)


def execute_debug(url, output_template, cli_flags, log_callback, progress_callback):
    return _run(url, output_template, cli_flags, progress_callback, log_callback)
""".trimIndent()
}
