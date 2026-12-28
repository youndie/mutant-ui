// The sample kit: every component grouped as the design's pages group them, and later the Demo
// page's three screens (B-37). Not published, not a dependency of anything: `./gradlew :sample:run`
// on the desktop, `:sample:wasmJsBrowserDistribution` for the browser.
plugins {
    alias(wip.plugins.kotlinMultiplatform)
    alias(wip.plugins.composeMultiplatform)
    alias(wip.plugins.composeCompiler)
    id("io.github.youndie.sborka.kmp")
    id("io.github.youndie.sborka.lint")
}

kotlin {
    // A sample, not a library: sborka's explicit API mode guards a published surface it does not have.
    explicitApi = org.jetbrains.kotlin.gradle.dsl.ExplicitApiMode.Disabled

    // B-216: the motion bench reaches Compose's internal way from a modifier to its root (`SkikoTouches.kt`), and the
    // compiler warns of every such suppression. Every other warning still fails the build.
    compilerOptions { freeCompilerArgs.add("-Xwarning-level=ERROR_SUPPRESSION:disabled") }

    jvm("desktop")

    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        browser { commonWebpackConfig { outputFileName = "sample.js" } }
        binaries.executable()
    }

    // B-138, B-217: a host for the simulator and one for a phone, with no Xcode project: `scripts/sim-bench.sh` and
    // `scripts/iphone-bench.sh` bundle them.
    listOf(iosSimulatorArm64(), iosArm64()).forEach { target ->
        target.binaries.executable { entryPoint = "io.github.youndie.mutant.sample.main" }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":mutant-core"))
            implementation(wip.compose.runtime)
            implementation(wip.compose.foundation)
            implementation(wip.compose.ui)
        }
        getByName("desktopMain").dependencies {
            implementation(compose.desktop.currentOs)
        }
        getByName("desktopTest").dependencies {
            implementation(kotlin("test"))
            implementation(wip.compose.ui.test)
        }
    }
}

// B-281: skiko asks for a full collection every thirty seconds, and by default the window stands still for 30 to 45 ms of it.
val collectsBeside = "-XX:+ExplicitGCInvokesConcurrent"

compose.desktop.application {
    mainClass = "io.github.youndie.mutant.sample.MainKt"
    jvmArgs += collectsBeside
    nativeDistributions { packageName = "mutant-ui" }
}

// Measurements in a real window, run by hand; not part of check. Both open it on top of the screen for minutes.
// B-72: `./gradlew :sample:frameBench --args="$(git rev-parse --short HEAD) $PWD/logs/b-72/<date>"`, stdout beside
// frames.csv: the sample at rest, per scene.
// B-216: `./gradlew :sample:motionBench --args="$(git rev-parse --short HEAD) $PWD/<frames.csv> [visits]"`: every gesture.
for ((name, measures) in mapOf(
    "frameBench" to "the sample's frame, per scene",
    "motionBench" to "every gesture's frames",
)) {
    tasks.register<JavaExec>(name) {
        group = "verification"
        description = "Measures $measures, in a real window; not part of check."
        mainClass = "io.github.youndie.mutant.sample.bench.${name.replaceFirstChar { it.uppercase() }}Kt"
        val test =
            kotlin.targets
                .getByName("desktop")
                .compilations
                .getByName("test")
        classpath = test.output.allOutputs + test.runtimeDependencyFiles!!
        dependsOn(test.compileAllTaskName)
        notCompatibleWithConfigurationCache("a measurement, run by hand")
        jvmArgs(collectsBeside)
        // `-Pjfr=<file>`: a sampling profile of the run. The recording holds the process's environment, so it stays out of
        // the repository; only the samples' aggregate is kept.
        providers.gradleProperty("jfr").orNull?.let {
            jvmArgs("-XX:StartFlightRecording=filename=$it,settings=profile")
        }
    }
}

// B-283: `./gradlew :sample:demoPictures --args="$PWD/docs/images/demo"`: the demo's screens and what moves in them.
tasks.register<JavaExec>("demoPictures") {
    group = "documentation"
    description = "Makes the demo's pictures for the README and the site."
    mainClass = "io.github.youndie.mutant.sample.bench.DemoPicturesKt"
    val test =
        kotlin.targets
            .getByName("desktop")
            .compilations
            .getByName("test")
    classpath = test.output.allOutputs + test.runtimeDependencyFiles!!
    dependsOn(test.compileAllTaskName)
    notCompatibleWithConfigurationCache("run by hand")
}

// B-71: a test task is never taken from the build cache. Under `allTests` and `check`, Kotlin lets a test task
// with failing tests succeed and fails the aggregate after it, so the failed run is stored like any other; a
// fresh checkout (every CI run) then loads it and the build passes without a single test having run.
tasks.withType<AbstractTestTask>().configureEach {
    outputs.cacheIf("a cached test run replays its failures as a pass (B-71)") { false }
}
