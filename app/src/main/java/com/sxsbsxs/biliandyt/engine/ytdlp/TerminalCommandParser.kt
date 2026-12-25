package com.sxsbsxs.biliandyt.engine.ytdlp

/** Parses a single-line terminal input into a target URL plus validated yt-dlp flags. */
object TerminalCommandParser {
    data class ParsedCommand(
        val url: String?,
        val options: List<String>,
        val versionOnly: Boolean = false
    )

    fun tokenize(input: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var quote: Char? = null
        var hasToken = false
        for (ch in input.trim()) {
            when {
                quote != null && ch == quote -> quote = null
                quote == null && (ch == '\'' || ch == '"') -> {
                    quote = ch
                    hasToken = true
                }
                quote == null && ch.isWhitespace() -> {
                    if (current.isNotEmpty() || hasToken) {
                        result.add(current.toString())
                        current.setLength(0)
                        hasToken = false
                    }
                }
                else -> {
                    current.append(ch)
                    hasToken = true
                }
            }
        }
        require(quote == null) { "引号未闭合，请检查输入的命令。" }
        if (current.isNotEmpty() || hasToken) result.add(current.toString())
        return result
    }

    fun parse(input: String): ParsedCommand {
        val tokens = tokenize(input)
        require(tokens.isNotEmpty()) { "请输入视频链接，例如：-F https://…" }
        if (tokens.size == 1 && (tokens[0] == "--version" || tokens[0] == "version")) {
            return ParsedCommand(url = null, options = listOf("--version"), versionOnly = true)
        }
        val url = tokens.firstOrNull { it.startsWith("https://") || it.startsWith("http://") }
            ?: throw IllegalArgumentException("请提供以 http:// 或 https:// 开头的视频链接。")
        val options = tokens.filterNot { it == url }
        require(options.none {
            val name = it.substringBefore('=')
            name == "--config-location" || name == "--cookies-from-browser" || name == "--paths"
        }) { "终端中不允许覆盖配置目录、浏览器 Cookie 或输出目录参数。" }
        YtDlpArgumentPolicy.validate(options)
        return ParsedCommand(url = url, options = options)
    }
}
