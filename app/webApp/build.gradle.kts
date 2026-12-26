plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    // Wasm is the main build; JS is the fallback for browsers without WasmGC.
    js {
        browser()
        binaries.executable()
    }
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        browser()
        binaries.executable()
    }

    sourceSets {
        webMain.dependencies {
            implementation(project(":shared"))
        }
    }
}

// The page tells the app its version.
tasks.withType<ProcessResources>().configureEach {
    val version = providers.gradleProperty("yatzo.versionName").get() // local, for the configuration cache
    inputs.property("version", version)
    filesMatching("index.html") { filter { it.replace("@version@", version) } }
}
