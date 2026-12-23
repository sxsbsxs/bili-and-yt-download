# 媒体下载器

A privacy-focused Android media downloader with a unified task pipeline and independent source resolvers.

- **Bilibili native engine** — Kotlin/OkHttp API resolution, DURL/DASH transfer and FFmpegKit muxing.
- **YouTube and other supported sites** — embedded Android yt-dlp runtime.
- **Shared task layer** — Room persistence, WorkManager execution/recovery, Compose settings and media management.

This repository is an actively developed alpha. Site APIs, account permissions, codecs and device compatibility can change; the status below is deliberately explicit.

## Implemented

| Area | Current implementation |
|---|---|
| Android project | Kotlin, Compose, Material 3, Gradle Version Catalog, minSdk 24 |
| Persistence | Room task entity/DAO/database; task list exposed through Flow |
| Task lifecycle | Validated state machine; persistent queue; WorkManager foreground execution |
| Recovery | Queued work is rescheduled on app start; interrupted work is reclaimed by its persistent worker |
| Security | Bilibili credential vault plus multiple YouTube Cookie profiles encrypted with Android Keystore AES-GCM; backup disabled |
| Logging | SafeLog redacts common Cookie, Authorization, token and password patterns |
| Link intake | Mixed text, multiple adjacent/newline/Markdown links, raw BV/av identifiers and duplicate removal |
| Bilibili URL routing | bilibili.com, b23.tv, bili2233.cn and bili2233.ch |
| Bilibili login | QR generation, scan/confirm polling, live expiry countdown, one automatic QR refresh after expiry and local credential clearing; login success requires the expected session cookies |
| Bilibili media | WBI-signed `/x/player/wbi/playurl`, unauthenticated qn=80 request with `fnval=4048` and `try_look=1`, one bounded qn=64 fallback, live quality list, P-page selection, DURL, DASH and audio-only download |
| Bilibili WBI | In-memory img/sub key cache, fixed-table mixin key, sorted and filtered URL-encoded parameters, MD5 `w_rid`, seconds-based `wts`; qn=80 prefers H.264/codecid=7 and highest-bandwidth audio |
| Bilibili collections | Bounded expansion for uploader seasons/series and favorites, with selectable entries and P-page expansion |
| Media muxing | FFmpegKit muxes Bilibili DASH/DURL into MP4, MKV, FLV, TS, MOV, AVI, M4V, WebM, WMV or MPG; WebM/WMV/MPG use codec conversion when stream-copy is incompatible |
| General sites | Embedded yt-dlp runtime with per-task format selector and output discovery |
| YouTube source formats | Live single-video metadata and available format list; selected format IDs are revalidated before enqueue |
| YouTube playlists | Playlist expansion, item selection and individual format pre-probing for every expanded entry (up to 500 entries per batch) |
| YouTube preferences | Format IDs, codec preferences, separate format sorting, containers, subtitles, chapter splitting, multi-audio, request headers, proxy and independent audio/video output templates |
| YouTube scheduling | Configurable 1–10 active yt-dlp tasks, inter-download spacing and unmetered-network WorkManager constraint |
| YouTube credentials | Google/YouTube WebView login; Chromium Cookie database export with CookieManager fallback; multiple encrypted profiles with import/export and enable/disable controls |
| Cookie integrity | Cookie identity uses domain + path + name when importing from WebView and merging encrypted profiles, preserving same-name cookies scoped to different paths |
| YouTube extraction | URL-matched Player Client profiles, manual GVS/Player/Subs PO Tokens and automatic Web PO Token generation through a local BotGuard WebView provider shared by probing and downloading |
| Progress | yt-dlp percentage/size/speed/ETA parsing; native Bilibili transfer byte counts, speed and merge phase |
| Resume safety | Range/validator handling, task-scoped temporary files and SHA-256 URL fingerprints instead of persisting signed CDN URLs |
| File management | Completed items can be opened in the in-app Media3 player, shared through Android Sharesheet, removed as task-only or deleted from MediaStore/SAF |
| Thumbnails and sidecars | Source thumbnails, info/description files, subtitles and lyrics are published beside completed media in the selected output location |
| Bilibili danmaku | Save original XML or convert to ASS; optional FFmpeg burn-in; subtitle JSON can be kept or converted to SRT/ASS |
| Output storage | Android 10+ defaults to public `Download/BiliAndYtDownload` through MediaStore; SAF can select another public folder; Android 9 and earlier retain app-specific storage |
| UI | Two primary destinations (Home and Downloads); settings opened from the top app bar; compact multi-link intake; recent tasks; separate task/completed views; pause/resume/retry/cancel and completed-file actions |

## Known limitations

- Bilibili QR login and collection endpoints are implemented but still require real-device/account verification against current platform responses.
- Bilibili collection expansion supports the currently mapped season, series and favorite endpoints, with a bounded maximum of 500 expanded tasks per batch; it is not a complete parser for every Bilibili list/share-link type.
- The selected Bilibili quality is limited to formats returned by the account's current playurl response. An unauthenticated qn=80 attempt includes `try_look=1`; the single fallback removes it and requests qn=64 so the flow stays within two playurl requests. It does not bypass login, membership, paid-content or regional permissions.
- YouTube playlist format probing is performed per entry for up to 500 expanded items. A failed/private/unavailable entry falls back to yt-dlp's automatic-best selection; large playlists can take longer to prepare because each entry is independently inspected.
- Automatic Web PO Tokens use YTDLnis's BotGuard WebView/provider flow. The separate BGUtils provider is not included; automatic token generation still depends on YouTube's current challenge format, Android System WebView support and network availability.
- Automatic/manual YouTube subtitle downloads, language selection and subtitle burn-in are wired through yt-dlp and the bundled FFmpeg postprocessor. Subtitle availability still depends on each source video; arbitrary FFmpeg command arguments are not exposed.
- The bundled yt-dlp Android wrapper exposes an audited subset of upstream options. The app maps supported retry, fragment concurrency, timeout, rate-limit, proxy and media-processing options; arbitrary upstream switches are not assumed to work.
- Output storage uses public MediaStore Downloads by default on Android 10+, or a user-granted SAF tree when selected. Sidecar files are also published. Android 9 and earlier retain app-specific output unless a SAF folder is selected; SAF provider behavior still requires device testing.
- The global rate limit is applied by yt-dlp and by the native Bilibili range downloader. The Bilibili rate limiter is shared across parallel range requests within each media transfer.
- Bilibili final output choices include MP4, MKV, FLV, TS, MOV, AVI, M4V, WebM, WMV and MPG. HLV/BLV/M4S are source/segment formats rather than general-purpose final containers; RealMedia RM/RMVB output is not provided, and MPEG-4 is a codec name rather than a standalone muxer format.
- Danmaku ASS conversion uses a simplified layout model; complex collision avoidance and per-user style fidelity are not guaranteed. Burn-in re-encodes video and can substantially increase processing time.
- The reported YouTube video `rrR2t9VhHUM` still needs a real-device test with the user's account/network; CI cannot confirm that this specific source now returns playable formats.
- In-app playback supports formats/codecs provided by the installed Media3 decoder stack; an unsupported codec can still fail to play on a particular device.
- Full instrumentation/Compose UI test coverage is not yet complete.

A queued task is not proof that a site is supported or that its media is downloadable. Availability depends on the source response, the account's legitimate access rights, device ABI, available codecs and network conditions.

## Upstream attribution

The YouTube Cookie/profile and Web PO Token flows adapt the GPL-3.0-compatible implementation patterns from [YTDLnis](https://github.com/deniscerri/ytdlnis). The embedded yt-dlp plugin provider and BotGuard WebView assets are ported with the app's loopback bridge and Android Keystore storage. YTDLnis's separate BGUtils service provider is not included.

## Architecture

- `data/model`: Room task entity and source/engine/status enums.
- `data/db`: Room database, DAO and enum converters.
- `domain`: repository and download state machine.
- `engine`: shared engine contract, multi-link parser, download manager and registry.
- `engine/bilibili`: Bilibili URL parsing, metadata/collection probes, pure Kotlin WBI signing, DASH track selection and native DURL/DASH engine.
- `engine/ytdlp`: embedded yt-dlp runtime adapter and format/progress parsers.
- `security`: per-platform encrypted cookie vault, QR authorization and redacted logging.
- `worker`: WorkManager foreground worker.
- `ui`: Compose screens, in-app Media3 player, queue and file actions.

## Security

- Bilibili cookies and each YouTube Cookie profile are encrypted with AES-GCM keys held by Android Keystore; profile metadata is separate from encrypted Cookie contents.
- Bilibili and YouTube use separate key aliases; YouTube profile values are never stored as plaintext preferences.
- App backup is disabled and cleartext HTTP is blocked except for the temporary PO Token bridge bound exclusively to 127.0.0.1.
- Never log raw request/response headers, cookies, passwords, tokens or response bodies.
- YouTube authentication uses an in-app WebView cookie flow. The BotGuard WebView is separate from the signed-in browser and does not read or export the user's login Cookie values.
- Signed media CDN URLs are not persisted in resume metadata; only a SHA-256 URL fingerprint and HTTP validators are stored.
- Do not commit real credentials, exported cookie files or signing material.

## Android compatibility and APK variants

- **Minimum OS:** Android 7.0 (API 24) and newer. This is the app's minimum API level; it does not mean a separate APK is built for every Android release.
- **CPU ABI variants:** `arm64-v8a` (64-bit ARM) and `x86_64` (64-bit Intel/AMD). The current QuickJS runtime build and yt-dlp Android AAR do not include 32-bit ABIs.
- **Universal APK:** an additional APK containing the native libraries for all ABIs packaged by the build. It is larger than an ABI-specific APK.
- **Device selection:** install the ABI-specific APK matching the device when available; use the universal APK as the fallback.
- **Compatibility caveat:** an ABI split is useful only when every bundled native dependency provides that ABI. The CI/release build must validate the actual native-library contents before declaring an ABI supported.

The current release workflow is tag-driven (`v*`) and runs only after lint, unit tests and the debug build pass. Signed release APKs use the four repository secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`. A successful release should contain the ABI APKs and universal APK; no release is considered available until the workflow and uploaded files are verified.

## Build and verification

Requires JDK 17, Python 3.13, Git, CMake, Android SDK 36 and Android NDK 27.2.12479018.

The app builds two native/runtime components from pinned source revisions before Gradle:

1. QuickJS-NG is cross-compiled for `arm64-v8a` and `x86_64`, then packaged into the APK's native library directory. yt-dlp uses this executable for YouTube's EJS JavaScript challenge solver.
2. The yt-dlp Android AAR is rebuilt from a pinned upstream revision with yt-dlp 2026.12.12 and its matching `yt-dlp-ejs==0.9.0` package, then installed into Maven Local.

Run:

```bash
bash tools/prepare-quickjs-runtime.sh
bash tools/prepare-ytdlp-runtime.sh
gradle --no-daemon :app:lintDebug :app:testDebugUnitTest :app:assembleDebug
```

GitHub Actions installs the required NDK and performs both preparation steps automatically for verification and release builds. The repository stores the source/build scripts, not precompiled QuickJS binaries or the rebuilt AAR.

GitHub Actions runs lint, unit tests and a debug APK build as independent steps so one failure does not suppress the remaining diagnostics or a usable debug artifact. The release workflow additionally runs release lint and creates signed ABI-specific and universal APKs when a `v*` tag is pushed. A downloadable APK should be treated as valid only after its workflow completes successfully.

## Compliance

Only download content the user is authorized to access and preserve. DRM circumvention, paid-content bypass and platform security-control bypass are out of scope. Respect platform terms and applicable law. Third-party components retain their respective licenses; review yt-dlp and FFmpeg distribution obligations before redistributing release builds.
