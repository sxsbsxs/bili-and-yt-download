# Architecture

This document describes the implementation that exists in the repository. It is not a promise that every source site or device combination is supported.

## Runtime boundaries

The Android application is a single Kotlin/Jetpack Compose module. The source-specific extractors are kept behind a shared download task model:

- `engine/bilibili` resolves Bilibili pages, collections, play URLs, DASH tracks and sidecar data.
- `engine/ytdlp` hosts the embedded yt-dlp runtime, format probing, playlist expansion, progress parsing and JavaScript challenge support.
- `engine/DownloadManager` is the application-facing task facade. It validates inputs, creates persistent tasks and schedules workers; it does not implement site extraction itself.
- `domain` owns repository operations, format selection, retry policy and task-state transitions.
- `data/db` persists tasks with Room. `data/settings` persists preferences with DataStore.
- `worker` executes a task outside the lifetime of a screen.
- `security` owns encrypted credentials, Cookie profile handling and redacted logging.
- `storage` publishes finished media through MediaStore or a user-granted Storage Access Framework tree.
- `ui` contains the Compose navigation shell, screens, shared components and theme.

## Download lifecycle

Room is the source of truth for task state. WorkManager schedules execution and restores queued work after process recreation. UI state is observed from the repository rather than treated as the durable task record.

The lifecycle is validated by `DownloadStateMachine`. The principal states are:

`PENDING → FETCHING_INFO → READY → QUEUED → DOWNLOADING → MERGING → COMPLETED`

Tasks can also enter `PAUSED`, `FAILED` or `CANCELLED`. A retry returns an eligible failed task to the queue; illegal transitions are rejected rather than silently rewritten.

## Source routing

A shared link parser extracts multiple URLs from pasted text and removes duplicates. The engine registry routes Bilibili links to the native Kotlin resolver and other supported HTTP(S) sources to yt-dlp. Format IDs selected during probing are checked again before a task is enqueued so stale or foreign format selections are rejected.

The application does not claim to support every website. yt-dlp support depends on the upstream extractor, runtime version, authentication state, network conditions and each source's current behavior.

## Credential and privacy boundary

Bilibili credentials and YouTube Cookie profiles are stored through Android Keystore-backed encryption. Cookie values must never be written to logs, task error text, analytics or exported diagnostic output. Diagnostic messages are passed through the redaction layer before display or persistence.

The app does not include advertising or telemetry code. Website login is performed in the embedded WebView; the app exports only the required cookie data into the encrypted profile store.

## Build and verification

GitHub Actions builds the pinned QuickJS-NG executable and the pinned yt-dlp Android runtime before running Android checks. The QuickJS build uses Android NDK 27.2.12479018 for the supported ABIs. CI then runs:

- `python3 tools/test-ytdlp-runner-patch.py`
- `:app:lintDebug`
- `:app:testDebugUnitTest`
- `:app:assembleDebug`

The debug APK artifact is uploaded only after all verification tasks succeed. Signed release builds additionally require the repository's signing secrets and validate the keystore alias and key password before assembling release APKs.

## Compatibility constraints

- The application ID remains `com.sxsbsxs.biliandyt` to preserve update compatibility with existing installations.
- The bundled yt-dlp Android runtime currently provides `arm64-v8a` and `x86_64`; the QuickJS runtime is built for the same ABIs.
- Android 10 and newer use MediaStore by default. A SAF folder can be selected when a different output location is required.
- Platform login does not bypass account, membership, regional, copyright or source-side access restrictions.
