package com.sxsbsxs.biliandyt.engine.bilibili

import android.util.Xml
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.Locale
import kotlin.math.floor

/** Converts Bilibili's JSON subtitle and XML danmaku sidecars into portable text formats. */
object BiliSidecarConverter {
    private data class Cue(val start: Double, val end: Double, val text: String)

    fun subtitleJsonToSrt(source: String): String = subtitleCues(source).mapIndexed { index, cue ->
        "${index + 1}\n${srtTime(cue.start)} --> ${srtTime(cue.end)}\n${cue.text}\n"
    }.joinToString("\n")

    fun subtitleJsonToAss(source: String): String = buildString {
        append(assHeader("字幕"))
        subtitleCues(source).forEach { cue ->
            append("Dialogue: 0,${assTime(cue.start)},${assTime(cue.end)},Default,,0,0,0,,${assText(cue.text)}\n")
        }
    }

    fun danmakuXmlToAss(source: String): String {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        runCatching {
            parser.setFeature("http://xmlpull.org/v1/doc/features.html#process-docdecl", false)
        }
        parser.setInput(StringReader(source))
        val events = mutableListOf<String>()
        var index = 0
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "d") {
                val metadata = parser.getAttributeValue(null, "p").orEmpty()
                val text = runCatching { parser.nextText() }.getOrDefault("")
                parseDanmaku(metadata, text, index++)?.let(events::add)
                require(index <= MAX_DANMAKU) { "弹幕数量超过转换上限。" }
            }
            event = parser.next()
        }
        return buildString {
            append(assHeader("Bilibili 弹幕"))
            events.forEach { append(it).append('\n') }
        }
    }

    private fun subtitleCues(source: String): List<Cue> {
        val body = JSONObject(source).optJSONArray("body")
            ?: throw IllegalArgumentException("B站字幕数据缺少 body 字段。")
        return (0 until body.length()).mapNotNull { index ->
            val item = body.optJSONObject(index) ?: return@mapNotNull null
            val start = item.optDouble("from", Double.NaN)
            val end = item.optDouble("to", Double.NaN)
            val text = item.optString("content").trim()
            if (!start.isFinite() || !end.isFinite() || start < 0 || end <= start || text.isBlank()) {
                null
            } else {
                Cue(start, end, text)
            }
        }
    }

    private fun parseDanmaku(metadata: String, rawText: String, index: Int): String? {
        val fields = metadata.split(',')
        if (fields.size < 4 || rawText.isBlank()) return null
        val start = fields[0].toDoubleOrNull()?.takeIf { it >= 0 } ?: return null
        val mode = fields[1].toIntOrNull() ?: 1
        val fontSize = fields[2].toIntOrNull()?.coerceIn(12, 64) ?: 25
        val rgb = fields[3].toLongOrNull()?.and(0xFFFFFFL) ?: 0xFFFFFFL
        val color = String.format(Locale.US, "&H00%02X%02X%02X", rgb and 0xFF, (rgb shr 8) and 0xFF, (rgb shr 16) and 0xFF)
        val duration = if (mode in 1..3) 8.0 else 5.0
        val end = start + duration
        val y = 40 + (index % 18) * 52
        val position = when (mode) {
            1, 2, 3 -> "{\\\\move(1980,$y,-600,$y)}"
            5 -> "{\\\\an8\\\\pos(960,$y)}"
            4 -> "{\\\\an2\\\\pos(960,${1080 - y})}"
            else -> "{\\\\pos(960,$y)}"
        }
        val style = "Default,,0,0,0,,"
        return "Dialogue: 0,${assTime(start)},${assTime(end)},$style{\\\\c$color\\\\fs$fontSize}$position${assText(rawText)}"
    }

    private fun assHeader(title: String) = """
[Script Info]
Title: $title
ScriptType: v4.00+
WrapStyle: 2
ScaledBorderAndShadow: yes
PlayResX: 1920
PlayResY: 1080

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Default,Arial,38,&H00FFFFFF,&H000000FF,&H00000000,&H64000000,0,0,1,2,0,2,24,24,24,1

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
""".trimIndent() + "\n"

    private fun assText(value: String): String = value
        .replace("\\", "\\\\")
        .replace("{", "\\{")
        .replace("}", "\\}")
        .replace("\r", "")
        .replace("\n", "\\N")

    private fun srtTime(seconds: Double): String {
        val millis = (seconds * 1000.0).toLong().coerceAtLeast(0L)
        val hours = millis / 3_600_000L
        val minutes = (millis / 60_000L) % 60
        val secs = (millis / 1_000L) % 60
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, secs, millis % 1000L)
    }

    private fun assTime(seconds: Double): String {
        val centiseconds = floor(seconds.coerceAtLeast(0.0) * 100.0).toLong()
        val hours = centiseconds / 360_000L
        val minutes = (centiseconds / 6_000L) % 60
        val secs = (centiseconds / 100L) % 60
        return String.format(Locale.US, "%d:%02d:%02d.%02d", hours, minutes, secs, centiseconds % 100L)
    }

    private const val MAX_DANMAKU = 20_000
}
