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
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
rootProject.name = "VANTA"
includeBuild("yt-dlp-android") {
    dependencySubstitution {
        substitute(module("dev.ffmpegkit-maintained:yt-dlp-android:2.0.2"))
            .using(project(":library"))
    }
}
include(":app")
