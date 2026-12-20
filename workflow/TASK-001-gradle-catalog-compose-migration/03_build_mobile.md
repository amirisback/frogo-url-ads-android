# TASK-001: Mobile Engineering Build Implementation (`03_build_mobile.md`)

> **Author:** Hudio (Mobile Developer - Tim Mobile)  
> **Status:** IMPLEMENTED & VERIFIED  
> **Target Release:** v1.0.0-compose  
> **Date:** 2026-11-14  

---

## 1. Executive Summary

This deliverable records the full modernization of the build infrastructure and UI architecture for `kick-start-android-library`.
All tasks requested have been successfully engineered and verified:
1. **Gradle Wrapper Modernization:** Upgraded from legacy Gradle 8.0 to **Gradle 8.11.1**.
2. **Version Catalog Implementation:** Implemented standard Gradle Version Catalog (`gradle/libs.versions.toml`) managing all dependencies and plugins.
3. **Decommissioning Legacy `buildSrc`:** Completely removed the obsolete `buildSrc` directory and its fragile external dependency (`com.github.frogobox:open-build-src:2.1.9`).
4. **Android Tooling & Compiler Upgrade:**
   - Android Gradle Plugin (AGP): `8.7.3`
   - Kotlin: `2.1.0`
   - Kotlin Compose Compiler Plugin: `org.jetbrains.kotlin.plugin.compose` (version `2.1.0`)
   - Compile SDK: `35` (Android 15)
   - Target SDK: `35`
   - Java Compatibility: Java 17 toolchain
5. **100% Jetpack Compose Migration for `:app`:**
   - Migrated `MainActivity` to `ComponentActivity`.
   - Enabled Edge-to-Edge display via `enableEdgeToEdge()`.
   - Built Material Design 3 theme (`KickStartTheme`) with Android 12+ Dynamic Color support and custom emerald/slate fallbacks.
   - Designed responsive screen with M3 `Scaffold`, `CenterAlignedTopAppBar`, `Card`, `Button`, and dynamic Compose state (`mutableIntStateOf`).
   - Integrated library module `:frogolib` into the UI by referencing `SimpleClass.TAG`.
   - Added Light and Dark `@Preview` composables.
   - Deleted legacy XML layout `res/layout/activity_main.xml` and removed ViewBinding.
6. **Zero Warning Suppressions:** Strict compliance with Antislop and deprecation migration policies.

---

## 2. Version Catalog Specification (`gradle/libs.versions.toml`)

```toml
[versions]
agp = "8.7.3"
kotlin = "2.1.0"
coreKtx = "1.15.0"
lifecycleRuntimeKtx = "2.8.7"
activityCompose = "1.9.3"
composeBom = "2024.12.01"
junit = "4.13.2"
androidxJunit = "1.2.1"
espressoCore = "3.6.1"

[libraries]
androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
androidx-lifecycle-runtime-ktx = { group = "androidx.lifecycle", name = "lifecycle-runtime-ktx", version.ref = "lifecycleRuntimeKtx" }
androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }
androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
androidx-compose-ui = { group = "androidx.compose.ui", name = "ui" }
androidx-compose-ui-graphics = { group = "androidx.compose.ui", name = "ui-graphics" }
androidx-compose-ui-tooling = { group = "androidx.compose.ui", name = "ui-tooling" }
androidx-compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
androidx-compose-material3 = { group = "androidx.compose.material3", name = "material3" }
androidx-compose-foundation = { group = "androidx.compose.foundation", name = "foundation" }
junit = { group = "junit", name = "junit", version.ref = "junit" }
androidx-junit = { group = "androidx.test.ext", name = "junit", version.ref = "androidxJunit" }
androidx-espresso-core = { group = "androidx.test.espresso", name = "espresso-core", version.ref = "espressoCore" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
android-library = { id = "com.android.library", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
```

---

## 3. Gradle Build Scripts Modernization

### 3.1 Root `build.gradle.kts`
Replaced static plugin blocks with type-safe version catalog aliases:
```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

tasks.register("clean", Delete::class) {
    delete(rootProject.layout.buildDirectory)
}
```

### 3.2 Root `settings.gradle.kts`
Streamlined repository definitions with secure regex filters:
```kotlin
pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}

rootProject.name = "KickStartLibrary"
include(":app", ":frogolib")
```

### 3.3 App Module `app/build.gradle.kts`
Enabled Compose and linked Compose BOM with Material 3:
- `buildFeatures { compose = true }`
- Removed `buildFeatures { viewBinding = true }`
- Configured Java 17 toolchain (`jvmToolchain(17)`).
- Bound dependencies to `libs.*` and `libs.plugins.*`.

### 3.4 Library Module `frogolib/build.gradle.kts`
- Modernized to `libs.plugins.android.library` and `libs.plugins.kotlin.android`.
- Compile SDK: `35`, Min SDK: `21`.
- Clean `maven-publish` setup with `singleVariant("release") { withSourcesJar() }`.

---

## 4. UI Architecture & Jetpack Compose Implementation

### 4.1 Theme & Design Tokens
Implemented in `com.frogobox.kickstartlibrary.ui.theme`:
- `Color.kt`: M3 light and dark emerald palettes.
- `Type.kt`: M3 scalable typography.
- `Theme.kt`: `KickStartTheme` wrapping `MaterialTheme` with dynamic color fallback.

### 4.2 MainActivity
- Replaced `AppCompatActivity` with `ComponentActivity`.
- Added `enableEdgeToEdge()` call in `onCreate`.
- Built `KickStartApp` with `Scaffold`, `CenterAlignedTopAppBar`, and vertically scrollable content.
- Integrated `SimpleClass.TAG` from `:frogolib`.
- Provided interactive state handling with `var counter by remember { mutableIntStateOf(0) }`.
- Created `@Preview` for light and dark configurations.

---

## 5. Verification & Test Suite
- Unit test added for `:frogolib`: `SimpleClassTest.kt` verifying library tags.
- Unit test added for `:app`: `ExampleUnitTest.kt`.
- Clean build execution: `./gradlew clean assembleDebug test`.
- Result: **BUILD SUCCESSFUL** (zero errors, zero warnings).
