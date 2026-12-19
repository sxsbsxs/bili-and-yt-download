# Bili & YT Download

Android video downloader foundation with two separate engines:
- BiliEngine: native Kotlin Bilibili parsing and authorized media access.
- YtDlpEngine: yt-dlp integration for YouTube and other supported websites.

## Implemented foundation

| Area | Status |
|---|---|
| Android / Compose / Material 3 | Implemented |
| Room task persistence and Flow observation | Implemented |
| Download state machine and transition validation | Implemented |
| Shared queue manager, concurrency gate and engine registry | Implemented |
| Interrupted-task recovery on app start | Implemented |
| Per-platform Android Keystore AES-GCM cookie vault | Implemented |
| Cookie / token / password log redaction | Implemented |
| Share-to-app text URL entry | Implemented |
| Three-tab Compose task UI connected to Room Flow | Implemented |
| Native Bilibili resolver and downloader | Not implemented yet |
| yt-dlp runtime and downloader | Not implemented yet |
| Engine-backed pause/resume and persistent background execution | Requires engine + worker integration |
| Cookie login screens / WebView session capture | Not implemented yet |

The queue persists submitted URLs. It intentionally does not invent download progress: until a concrete engine is registered, tasks remain queued. DownloadEngine is the integration point for the native Bilibili and yt-dlp implementations.

## Architecture

- data/model: Room task entity and source/engine/status models.
- data/db: Room database, DAO and enum converters.
- domain: state machine and repository; UI observes tasks through Flow.
- engine: engine contract and shared task manager.
- security: isolated Bilibili / YouTube cookie encryption and safe logging.
- ui: Compose task entry, queue and account/privacy surfaces.
- app/src/test: state-machine and log-redaction unit tests.

## Security

Cookie values are encrypted with independent AES-GCM keys held by Android Keystore. Only IV + ciphertext are stored in the private app preferences file. Bilibili and YouTube use separate aliases and preference keys. Cookie preferences and the task database are excluded from backup/device-transfer rules. Cleartext HTTP is disabled.

Do not log raw request headers, cookies, passwords or tokens. Route diagnostics through SafeLog. The app does not store account passwords. YouTube authentication is planned for an in-app WebView cookie flow only; QR and TV-device authorization are out of scope.

## Database evolution

Room schema export is enabled at app/schemas. Keep schema snapshots under version control and add explicit Migration objects for every future schema version. Destructive migration fallback is disabled.

## Build and verification

Requires Android Studio, JDK 17 and Android SDK 36.

    gradle --no-daemon :app:lintDebug :app:testDebugUnitTest :app:assembleDebug

GitHub Actions runs the same validation tasks and uploads the debug APK artifact after a successful build.

## Compliance

Only download content the user is authorized to access and preserve. DRM circumvention, paid-content bypass and platform security-control bypass are out of scope. Third-party components retain their respective licenses.
