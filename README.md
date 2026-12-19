# Bili & YT Download

An Android video downloader built around two independent engines:

- **Bilibili native engine** — Kotlin/OkHttp API resolution and DURL/DASH stream handling.
- **yt-dlp engine** — embedded Android yt-dlp runtime for YouTube and other supported sites.
- **Shared task layer** — Room persistence, task state transitions, WorkManager execution and a Compose interface.

This repository is an actively developed alpha, not a finished production downloader. The implementation status below is intentionally explicit.

## Implemented

| Area | Current implementation |
|---|---|
| Android project | Kotlin, Compose, Material 3, Gradle Version Catalog, minSdk 26 |
| Persistence | Room task entity/DAO/database; task list exposed through Flow |
| Task lifecycle | Validated state machine; persistent queue; WorkManager task execution |
| Recovery | Interrupted task records can be identified and re-queued |
| Security | Separate Android Keystore AES-GCM cookie slots for Bilibili and YouTube |
| Logging | SafeLog redacts common Cookie, Authorization, token and password patterns |
| Link intake | Multi-link extraction from mixed text, newline-separated URLs, Markdown and adjacent URLs; raw BV/av identifiers; duplicate removal |
| Bilibili URL routing | bilibili.com, b23.tv, bili2233.cn and bili2233.ch |
| Bilibili media | Video metadata/CID resolution, requested quality mapping, DURL download and DASH video+audio download |
| Media muxing | FFmpegKit muxes downloaded DASH tracks into MP4; task enters MERGING while muxing |
| General sites | Embedded yt-dlp runtime with format selector, progress callback and output discovery |
| YouTube source formats | Single-video live metadata and format listing via embedded yt-dlp `extract_info(download=false)`; selected format IDs are revalidated and passed to the worker |
| YouTube format probe | Single-video live metadata and source format listing via embedded yt-dlp `extract_info(download=false)`; selected format IDs are passed to the download worker |
| YouTube preferences | Persisted audio/video mode, container, audio codec/bitrate, download-all manual subtitles, proxy and safe-filename settings |
| YouTube scheduling | Configurable 1–8 active yt-dlp task limit and unmetered-network WorkManager constraint |
| YouTube credentials | In-app YouTube WebView Cookie capture, Android Keystore encryption, and Netscape cookies.txt import |\n| Media domain | Shared format/metadata models, DRM-aware format selection and quality-independent media contracts |\n| Bilibili structure | Explicit quality catalog, multi-page selection, collection page models/parser and danmaku cue model/XML parser |\n| yt-dlp utilities | Argument safety policy and progress/format JSON parsers |\n| Storage | Filename template expansion, private-path containment checks and media-size estimation |\n| Post-processing | Subtitle cue model and SRT writer |\n| Diagnostics | Credential redaction helper and Netscape cookie text codec (codec only; vault remains encrypted at rest) |
| Background execution | WorkManager foreground execution with a data-sync notification |
| UI | Home, queue, completed and settings tabs; batch-link count preview and task actions |

## Not implemented yet

- Bilibili QR login, login polling, account profiles and cookie expiry checks.
- YouTube playlist/collection expansion and selectable entries.
- Full playlist/collection selection and expansion. Single YouTube videos now show metadata and the current yt-dlp format list; other sites and multi-link batches still use a quality ceiling rather than per-item format probes.
- Netscape cookies.txt export; WebView login capture and Netscape import are implemented.
- yt-dlp options not mapped by the bundled Android wrapper, including rate limiting, configurable retries, fragment concurrency, automatic subtitles, and arbitrary FFmpeg arguments. These controls are deliberately not exposed as if they worked.
- Collection, playlist, favorite-folder, uploader and multi-page batch expansion.
- Bilibili subtitle/danmaku retrieval, XML-to-ASS conversion and post-processing.
- Generic yt-dlp playlist/thumbnail/metadata options UI; per-language and automatic subtitle selection are not yet wired. The current subtitle switch downloads all available manual subtitles.
- SAF output-directory selection, MediaStore integration, speed limiting and Wi-Fi-only scheduling.
- Full design-system component library, theme selector and the seven detailed screens in the product brief.
- Full instrumentation/Compose UI test matrix and all repository policy documents.

A queued task is not proof that a site is supported or that its media is downloadable. The worker records failures rather than inventing progress. Availability depends on the site response, the account's legitimate access rights, device ABI and network conditions.

## Architecture

- \`data/model\`: Room task entity and source/engine/status enums.
- \`data/db\`: Room database, DAO and enum converters.
- \`domain\`: repository, state machine and Flow observation.
- \`engine\`: shared engine contract, multi-link parser, task manager and registry.
- \`engine/bilibili\`: Bilibili URL parsing and native media resolution/download.
- \`engine/ytdlp\`: yt-dlp runtime adapter.
- \`security\`: per-platform encrypted cookie vault and redacted logging.
- \`worker\`: WorkManager foreground worker.
- \`ui\`: Compose entry, queue, completed and settings surfaces.

## Security

- Cookie values are encrypted with per-platform AES-GCM keys held by Android Keystore.
- Bilibili and YouTube use separate key aliases and preference entries.
- App backup is disabled and cleartext traffic is disabled.
- Never log raw request/response headers, cookies, passwords, tokens or response bodies.
- YouTube authentication is restricted to an in-app WebView cookie flow; QR/TV-device authorization is not part of the design.
- Do not commit real credentials, exported cookie files or signing material.

## Build and verification

Requires JDK 17 and Android SDK 36.

\`\`\`bash
gradle --no-daemon :app:lintDebug :app:testDebugUnitTest :app:assembleDebug
\`\`\`

GitHub Actions runs lint, unit tests and a debug APK build. A downloadable APK is published as an Actions artifact only after the workflow succeeds.

## Compliance

Only download content the user is authorized to access and preserve. DRM circumvention, paid-content bypass and platform security-control bypass are out of scope. Respect platform terms and applicable law. Third-party components retain their respective licenses; review yt-dlp and FFmpeg distribution obligations before redistributing release builds.
\n\n## New domain modules (in active development)\n\nThe codebase now separates reusable media/format models, queue retry policy, Bilibili collection and page models, Bilibili danmaku parsing, yt-dlp format/progress utilities, filename/path policy, subtitle writing, and diagnostic sanitization into dedicated packages. These are concrete parsing and policy utilities with unit tests; they do **not** imply that collection expansion, a format-picker screen, QR login, WebView login, or subtitle/danmaku downloading has already been wired into the end-user flow. The status table above remains the source of truth for integrated features.\n