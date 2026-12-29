pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        // Google's copy of Maven Central. Asked first, because Maven Central limits requests per network (HTTP 429).
        maven("https://maven-central-eu.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Google's copy of Maven Central, which itself limits requests per network (HTTP 429).
        maven("https://maven-central-eu.storage-download.googleapis.com/maven2/")
        // The official watch face validator and its one dependency from JitPack: no other
        // repository is asked for them.
        exclusiveContent {
            forRepository { google() }
            filter { includeGroup("com.google.android.wearable.watchface.validator") }
        }
        exclusiveContent {
            forRepository { maven("https://jitpack.io") }
            filter { includeGroup("com.github.xgouchet") }
        }
    }
}

rootProject.name = "Watch Mixer"
include(":app")
include(":wear")
include(":watchface")
