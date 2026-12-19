package com.sxsbsxs.biliandyt.engine.ytdlp

data class ParsedYtDlpProgress(
    val downloadedBytes: Long?,
    val totalBytes: Long?,
    val bytesPerSecond: Long?,
    val etaSeconds: Long?,
    val percent: Float?,
    val merging: Boolean = false
)

/** Parses both common yt-dlp progress layouts and derives bytes from percentage when needed. */
object YtDlpProgressParser {
    private val percentPattern = Regex("""(?i)(\d+(?:\.\d+)?)%""")
    private val speedPattern = Regex("""(?i)([~]?\d+(?:\.\d+)?)\s*(B|KiB|MiB|GiB|KB|MB|GB)/s""")
    private val etaPattern = Regex("""(?i)ETA\s+(\d{1,2}:\d{2}(?::\d{2})?)""")
    private val sizePairPattern = Regex(
        """(?i)[~]?([\d.]+)\s*(B|KiB|MiB|GiB|KB|MB|GB)\s+of\s+[~]?([\d.]+)\s*(B|KiB|MiB|GiB|KB|MB|GB)"""
    )
    private val totalOnlyPattern = Regex(
        """(?i)\bof\s+[~]?([\d.]+)\s*(B|KiB|MiB|GiB|KB|MB|GB)\b"""
    )

    fun parse(line: String): ParsedYtDlpProgress {
        val percent = percentPattern.find(line)?.groupValues?.get(1)
            ?.toFloatOrNull()?.takeIf { it.isFinite() }?.coerceIn(0f, 100f)

        val pair = sizePairPattern.find(line)
        val pairDownloaded = pair?.let { match ->
            byteCount(match.groupValues[1].toDoubleOrNull() ?: return@let null, match.groupValues[2])
        }
        val pairTotal = pair?.let { match ->
            byteCount(match.groupValues[3].toDoubleOrNull() ?: return@let null, match.groupValues[4])
        }
        val totalOnly = if (pair == null) totalOnlyPattern.find(line) else null
        val total = pairTotal ?: totalOnly?.let { match ->
            byteCount(match.groupValues[1].toDoubleOrNull() ?: return@let null, match.groupValues[2])
        }
        val downloaded = pairDownloaded ?: if (total != null && percent != null) {
            (total.toDouble() * percent / 100.0).toLong().coerceAtLeast(0L)
        } else {
            null
        }
        val speed = speedPattern.find(line)?.let { match ->
            byteCount(match.groupValues[1].removePrefix("~").toDoubleOrNull() ?: return@let null, match.groupValues[2])
        }
        val etaSeconds = etaPattern.find(line)?.groupValues?.get(1)
            ?.split(':')?.mapNotNull(String::toLongOrNull)?.let { parts ->
                when (parts.size) {
                    2 -> parts[0] * 60 + parts[1]
                    3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
                    else -> null
                }
            }
        val normalized = line.lowercase()
        val merging = "merger" in normalized ||
            "merging formats" in normalized ||
            "post-process" in normalized ||
            "ffmpeg" in normalized
        return ParsedYtDlpProgress(downloaded, total, speed, etaSeconds, percent, merging)
    }

    private fun byteCount(value: Double, unit: String): Long {
        if (!value.isFinite() || value < 0.0) return 0L
        val normalized = unit.lowercase()
        val base = if (normalized.endsWith("ib")) 1024.0 else 1000.0
        val exponent = when (normalized.firstOrNull()) {
            'k' -> 1
            'm' -> 2
            'g' -> 3
            else -> 0
        }
        return (value * Math.pow(base, exponent.toDouble()))
            .takeIf(Double::isFinite)?.toLong()?.coerceAtLeast(0L) ?: 0L
    }
}
