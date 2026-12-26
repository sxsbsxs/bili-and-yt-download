package com.sxsbsxs.biliandyt.engine.ytdlp

/**
 * Validates user-supplied yt-dlp options before they are appended to an app-built request.
 * The app itself may use these options internally; this boundary applies only to user input.
 */
object YtDlpArgumentPolicy {
    private val blockedLongOptions = setOf(
        "--exec",
        "--exec-before-download",
        "--config",
        "--config-location",
        "--config-locations",
        "--plugin-dirs",
        "--paths",
        "--output",
        "--output-na-placeholder",
        "--downloader",
        "--downloader-args",
        "--external-downloader",
        "--external-downloader-args",
        "--use-postprocessor",
        "--postprocessor-args",
        "--ppa",
        "--ffmpeg-location",
        "--js-runtimes",
        "--remote-components",
        "--cookies",
        "--cookies-from-browser",
        "--no-cookies",
        "--netrc",
        "--netrc-location",
        "--netrc-cmd",
        "--username",
        "--password",
        "--video-password",
        "--add-header",
        "--add-headers",
        "--referer",
        "--user-agent",
        "--proxy",
        "--batch-file",
        "--load-info-json",
        "--print-to-file",
        "--client-certificate",
        "--client-certificate-key",
        "--client-certificate-password",
        "--ap-mso",
        "--ap-username",
        "--ap-password",
        "--download-archive"
    )

    private val blockedShortOptions = setOf("-o", "-P", "-a", "-u", "-p")

    fun validate(args: List<String>): List<String> {
        require(args.size <= 64) { "自定义参数过多" }
        args.forEach { argument ->
            require(argument.length <= 512 && argument.none { it < ' ' || it == '\u007f' }) {
                "自定义参数包含非法字符"
            }
            require(!argument.startsWith("@")) { "禁止使用参数文件：$argument" }
            val lower = argument.lowercase()
            if (lower.startsWith("--")) {
                val name = lower.substringBefore('=')
                require(name !in blockedLongOptions) { "禁止自定义参数：$name" }
            } else if (argument.startsWith("-") && argument.length >= 2) {
                val short = lower.substring(0, 2)
                require(lower !in blockedShortOptions && short !in blockedShortOptions) {
                    "禁止自定义参数：$short"
                }
            }
        }
        return args.toList()
    }
}
