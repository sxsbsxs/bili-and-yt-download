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
        // CI and the documented local build script install a newer, pinned
        // yt-dlp-android AAR here before compiling the app. If it is absent,
        // Gradle falls back to the published Maven Central artifact.
        mavenLocal()
        maven {
            name = "MavenCentralGoogleMirror"
            url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
            content {
                includeGroup("dev.ffmpegkit-maintained")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "BiliAndYtDownload"
include(":app")
