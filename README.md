# Bili & YT Download

An Android video-downloader foundation with two independent engine tracks:
- **BiliEngine** — native Kotlin parsing and authorized Bilibili media access.
- **YtDlpEngine** — planned yt-dlp integration for YouTube and other supported websites.

The shared data and task-management foundation is implemented; the actual site download engines and authentication screens are not yet wired. This repository must not be mistaken for a production-ready downloader yet.

## Current implementation status

| Area | Status |
|---|---|
| Android / Kotlin / Compose / Material 3 project | Implemented |
| Room task entity, DAO, database and enum converters | Implemented |
| Repository with Flow observation and validated state transitions | Implemented |
| Shared queue manager, concurrency gate and engine registry | Foundation implemented; requires registered engines |
| Process-start recovery for interrupted tasks | Implemented; requeues interrupted records and preserves byte progress |
| Per-platform Android Keystore AES-GCM cookie vault | Implemented |
| Cookie, token, password and common session-cookie log redaction | Implemented |
| Share-to-app text URL intake | Basic text intent implemented |
| Four-tab Compose task UI (Home / Queue / Completed / Settings) | Basic implementation |
| Native Bilibili resolver and downloader | Not implemented |
| yt-dlp runtime, format parser and downloader | Not implemented |
| Bilibili QR login and YouTube WebView cookie capture | Not implemented |
| Foreground download service and WorkManager scheduling | Not implemented |
| FFmpeg muxing, subtitle and danmaku post-processing | Not implemented |

The queue persists submitted URLs. When no engine is registered, a task remains queued; the UI does not fabricate progress. Pause/resume and transfer progress become operational only after an engine implementation is registered.

## Architecture

- `data/model`: persisted task and source/engine/status models.
- `data/db`: Room database, DAO and enum converters.
- `domain`: repository, state machine and task recovery.
- `engine`: shared engine contract and task manager; platform implementations are separate.
- `engine/bilibili` and `engine/ytdlp`: platform-specific metadata models and future implementations.
- `security`: isolated Bilibili / YouTube cookie encryption and safe logging.
- `ui`: Compose task entry, queue, completed list and settings surfaces.
- `app/src/test`: state-machine, repository-behavior and log-redaction unit tests.

## Security

Cookie values are encrypted with independent AES-GCM keys held by Android Keystore. Only the IV and ciphertext are stored in the app's private preferences. Bilibili and YouTube use separate key aliases and preference keys. App data is excluded from cloud backup and device transfer. Cleartext HTTP is disabled.

Do not log raw request/response headers, cookies, passwords or tokens. Route diagnostic messages through `SafeLog`; callers must not log raw bodies. The app does not store account passwords. YouTube authentication is restricted to a planned in-app WebView cookie flow; QR and TV-device authorization are out of scope.

## Database evolution

Room schema export is enabled under `app/schemas`. Keep schema snapshots under version control and add explicit `Migration` objects for every future schema version. Destructive migration fallback is disabled.

## Build and verification

Requires Android Studio, JDK 17 and Android SDK 36.

```bash
gradle --no-daemon :app:lintDebug :app:testDebugUnitTest :app:assembleDebug
```

GitHub Actions runs these validation tasks and uploads the debug APK artifact after a successful build.

## Compliance

Only download content the user is authorized to access and preserve. DRM circumvention, paid-content bypass and platform security-control bypass are out of scope. Third-party components retain their respective licenses; any future yt-dlp / FFmpeg integration must preserve their applicable license notices and distribution obligations.
