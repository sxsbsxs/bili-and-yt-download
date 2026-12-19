pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven {
            name = "MavenCentralGoogleMirror"
            url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
            content {
                includeGroup("dev.ffmpegkit-maintained")
            }
        }
        mavenCentral()
        // Build a pinned upstream yt-dlp-android revision instead of using
        // the July 2026 Maven AAR, which bundles an older yt-dlp extractor.
        maven {
            url = uri("https://jitpack.io")
            content {
                includeGroup("com.github.ffmpegkit-maintained.yt-dlp-android")
            }
        }
    }
}

rootProject.name = "BiliAndYtDownload"
include(":app")
