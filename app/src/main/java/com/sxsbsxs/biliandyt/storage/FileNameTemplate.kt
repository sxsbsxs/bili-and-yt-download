package com.sxsbsxs.biliandyt.storage

data class FileNameContext(
    val title: String,
    val uploader: String? = null,
    val part: String? = null,
    val quality: String? = null,
    val date: String? = null,
    val id: String? = null,
    val index: String? = null
)

/**
 * One filename-token renderer shared by Bilibili and yt-dlp integrations.
 * Chinese legacy tokens remain supported so existing user settings are not broken.
 */
object FileNameTemplate {
    private val token = Regex(
        """\{(title|uploader|part|quality|date|id|index|视频标题|分P标题|UP主|质量|日期|视频ID)\}"""
    )

    fun render(template: String, context: FileNameContext, extension: String): String {
        val values = mapOf(
            "title" to context.title,
            "视频标题" to context.title,
            "uploader" to context.uploader.orEmpty(),
            "UP主" to context.uploader.orEmpty(),
            "part" to context.part.orEmpty(),
            "分P标题" to context.part.orEmpty(),
            "quality" to context.quality.orEmpty(),
            "质量" to context.quality.orEmpty(),
            "date" to context.date.orEmpty(),
            "日期" to context.date.orEmpty(),
            "id" to context.id.orEmpty(),
            "index" to context.index.orEmpty(),
            "视频ID" to context.id.orEmpty()
        )
        val rendered = token.replace(template) { values[it.groupValues[1]].orEmpty() }
        val safe = sanitize(rendered).trim().trim('.', ' ')
        val ext = extension.trim().removePrefix(".")
            .filter(Char::isLetterOrDigit).take(8).ifBlank { "mp4" }
        return (safe.ifBlank { "video" }.take(160) + "." + ext).take(180)
    }

    /** Converts common legacy yt-dlp fields back to the shared user-facing token vocabulary. */
    fun fromYtDlpTemplate(template: String): String {
        val fields = listOf(
            "playlist_title" to "part",
            "playlist_index" to "index",
            "upload_date" to "date",
            "uploader" to "uploader",
            "title" to "title",
            "height" to "quality",
            "id" to "id"
        )
        return fields.fold(template) { result, (field, token) ->
            val format = when (field) {
                "playlist_index" -> """(?:0?\d*d)?"""
                "height" -> """s?p?"""
                "upload_date", "id" -> """s"""
                else -> """(?:\.\d+B)?"""
            }
            Regex("""%\($field\)$format""").replace(result, "{$token}")
        }
    }

    /** Chooses one shared template when migrating the previous per-site editors. */
    fun unifiedUserTemplate(
        bilibiliTemplate: String,
        youtubeTemplate: String,
        bilibiliMixedTemplate: String = ""
    ): String {
        val bili = bilibiliTemplate.trim()
        val mixed = bilibiliMixedTemplate.trim()
        // Both the pre-migration and current normalized forms have been used
        // as the app's implicit default. Neither should override an imported
        // YouTube filename template.
        val legacyYtDlpDefaults = setOf(
            "%(uploader).30B_%(title).120B",
            "%(uploader).80B_%(title).150B"
        )
        val biliDefaults = setOf("", "{title}", "视频-{视频标题}-{分P标题}") + legacyYtDlpDefaults
        val mixedDefaults = setOf("", "{title}", "{视频标题}-{分P标题}") + legacyYtDlpDefaults

        // The current app initializes both site-specific editors to {title}.
        // Treat that value as a default, not as a deliberate Bilibili override,
        // otherwise a customized YouTube template is silently discarded.
        if (bili !in biliDefaults) return bili
        if (mixed !in mixedDefaults) return mixed

        val youtube = fromYtDlpTemplate(youtubeTemplate.trim())
        return youtube.takeIf { it.isNotBlank() } ?: "{title}"
    }

    /** Converts the same user-facing token vocabulary to yt-dlp's output-template syntax. */
    fun toYtDlpTemplate(template: String): String {
        val aliases = mapOf(
            "title" to "%(title).150B",
            "视频标题" to "%(title).150B",
            "uploader" to "%(uploader).80B",
            "UP主" to "%(uploader).80B",
            "part" to "%(playlist_title).100B",
            "index" to "%(playlist_index)02d",
            "分P标题" to "%(playlist_title).100B",
            "quality" to "%(height)sp",
            "质量" to "%(height)sp",
            "date" to "%(upload_date)s",
            "日期" to "%(upload_date)s",
            "id" to "%(id)s",
            "视频ID" to "%(id)s"
        )
        val placeholders = Regex("""\{(title|uploader|part|index|quality|date|id|视频标题|分P标题|UP主|质量|日期|视频ID)\}""")
        return placeholders.replace(template) { aliases[it.groupValues[1]].orEmpty() }
    }

    fun sanitize(value: String): String =
        value.replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), "_")
            .replace(Regex("""\s+"""), " ")
}
