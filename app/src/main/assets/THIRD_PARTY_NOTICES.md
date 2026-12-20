# Third-party notices

This application bundles or depends on these open-source components:

- YTDLnis yt-dlp plugins (DeArrow, Lyrics, BurnSubs and the YTDLnis PO Token bridge): GPL-3.0. Original source: https://github.com/deniscerri/ytdlnis
- aria2-next Android package: GPL-3.0. Packaged as `io.github.deniscerri:ytdlnis_packages.aria2c:3.1.0`. Original source: https://github.com/deniscerri/ytdlnis-packages
- yt-dlp: Unlicense. Original source: https://github.com/yt-dlp/yt-dlp
- FFmpegKit-maintained: see the distribution's own license and notices.

The Python files under `app/src/main/assets/yt_dlp_plugins/` are bundled from YTDLnis. The Lyrics plugin was locally adjusted to accept the pipe character as a safe provider-order delimiter, so a list can be passed through yt-dlp's postprocessor argument syntax.
