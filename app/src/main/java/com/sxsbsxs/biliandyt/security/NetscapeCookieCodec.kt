package com.sxsbsxs.biliandyt.security

/** One Netscape-format browser cookie. */
data class NetscapeCookie(
    val domain: String,
    val includeSubdomains: Boolean,
    val path: String,
    val secure: Boolean,
    val expiresEpochSeconds: Long,
    val name: String,
    val value: String,
    val httpOnly: Boolean = false
)

object NetscapeCookieCodec {
    fun parse(text: String): List<NetscapeCookie> = text.lineSequence().mapNotNull { raw ->
        val line = raw.trimEnd('\r')
        if (line.isBlank()) return@mapNotNull null
        val httpOnly = line.startsWith("#HttpOnly_")
        if (line.startsWith("#") && !httpOnly) return@mapNotNull null
        val fields = line.removePrefix("#HttpOnly_").split('\t', limit = 8)
        if (fields.size != 7) return@mapNotNull null
        val expiry = fields[4].toLongOrNull() ?: return@mapNotNull null
        val domain = fields[0].trim()
        val name = fields[5].trim()
        if (domain.isBlank() || name.isBlank() || fields[2].isBlank()) return@mapNotNull null
        NetscapeCookie(
            domain = domain,
            includeSubdomains = fields[1].equals("TRUE", ignoreCase = true),
            path = fields[2],
            secure = fields[3].equals("TRUE", ignoreCase = true),
            expiresEpochSeconds = expiry,
            name = name,
            value = fields[6],
            httpOnly = httpOnly
        )
    }.toList()

    fun serialize(cookies: List<NetscapeCookie>): String {
        val rows = cookies.joinToString("\n") { cookie ->
            require(cookie.domain.none { it == '\t' || it == '\n' } &&
                cookie.path.none { it == '\t' || it == '\n' } &&
                cookie.name.none { it == '\t' || it == '\n' } &&
                cookie.value.none { it == '\t' || it == '\n' }) {
                "Cookie contains a tab or newline"
            }
            val domain = if (cookie.httpOnly) "#HttpOnly_${cookie.domain}" else cookie.domain
            listOf(
                domain,
                if (cookie.includeSubdomains) "TRUE" else "FALSE",
                cookie.path,
                if (cookie.secure) "TRUE" else "FALSE",
                cookie.expiresEpochSeconds.toString(),
                cookie.name,
                cookie.value
            ).joinToString("\t")
        }
        return if (rows.isEmpty()) {
            "# Netscape HTTP Cookie File\n"
        } else {
            "# Netscape HTTP Cookie File\n$rows\n"
        }
    }
}
