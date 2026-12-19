# Android release APK matrix

The release build produces ABI-specific APKs plus one universal APK.

| Variant | Android CPU ABI | Intended devices |
|---|---|---|
| arm64-v8a | 64-bit ARM | Most modern Android phones and tablets |
| armeabi-v7a | 32-bit ARM | Older 32-bit ARM devices |
| x86_64 | 64-bit Intel/AMD | x86_64 Android emulators and devices |
| x86 | 32-bit Intel | Legacy x86 Android devices |
| universal | All packaged ABIs | Fallback when the device ABI is unknown |

The app's minimum Android API is 24 (Android 7.0). That is a single OS compatibility floor, not a separate APK for every Android release. ABI splits are the meaningful installable variants; creating ten differently named copies of the same APK would not add compatibility.

The universal APK is larger because it carries the native libraries for every ABI included in the build. Prefer the matching ABI APK when possible.
