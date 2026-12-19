# Bili & YT Download

An Android video downloader project with two planned engines:

- **BiliEngine** — native Kotlin integration for Bilibili content the user is authorized to access.
- **YtDlpEngine** — yt-dlp-based support for general websites.

The repository is being initialized from an empty state. The current commit establishes the Android/Jetpack Compose foundation; download and authentication features are not yet implemented.

## Project status

| Area | Status |
|---|---|
| Android project / Compose theme | Foundation in progress |
| Bilibili resolver and authentication | Planned |
| yt-dlp integration | Planned |
| Download queue and media processing | Planned |
| Privacy and compliance documentation | Planned |

## Requirements

- Android Studio with JDK 17
- Android SDK 36
- Android 8.0 (API 26) or newer

## Build

Open the repository in Android Studio and sync Gradle, then run the `app` configuration.

## Compliance

Only download content you are authorized to access and preserve. DRM circumvention, paid-content bypass, and platform security-control bypass are out of scope. Third-party components will retain their respective licenses; see the project documentation as integrations are added.

## Privacy

The project is intended to operate without ads, telemetry, or collection of user data. Authentication and credential storage are not implemented in this initial foundation.
