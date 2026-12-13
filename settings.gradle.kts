pluginManagement {
    repositories {
        // First, and filtered: an error from any repository in front of it (Central answers GitHub
        // runners 429) fails the plugin lookup as "was not found", with no status code, though the
        // plugin is right here. See sborka's docs/migration.md.
        // The build conventions are not on the plugin portal. Spelled out by hand because
        // `pluginManagement` is evaluated before any settings plugin — including sborka's own — applies.
        maven("https://reposilite.kotlin.website/snapshots") {
            content { includeGroupAndSubgroups("io.github.youndie") }
        }
        // AGP is published only here. Filtered, like every third-party repository in this file: an
        // unfiltered one takes part in resolving every plugin, and the day its host is unreachable
        // Gradle disables it and fails plugins that live elsewhere.
        google {
            content {
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
                includeGroupAndSubgroups("androidx")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    // Repositories with their filters, the `wip` catalog (the compiler, AGP and Compose
    // Multiplatform come from it, so a compiler bump is a sborka bump), and the `.editorconfig` check.
    id("io.github.youndie.sborka.settings") version "0.5.0.142"
}

rootProject.name = "mutant-ui"

include(":mutant-core")
include(":sample")
// B-49: the frame benchmark on the owner's phone. A harness, never published.
include(":bench-android")
