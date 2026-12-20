# TASK-002: Gradle Convention Plugins via Included Build (build-logic) - Product Requirement Document (PRD)

> **Author:** Faisal (Product Manager & Business Analyst)  
> **Role:** Tim Mobile Lead PM  
> **Status:** FROZEN  
> **Date:** 2026-11-15  
> **Project:** kick-start-android-library (Root project, `:app`, `:frogolib`, `build-logic`)  

---

## 1. Executive Summary & Problem Statement

### 1.1 Executive Summary
The `kick-start-android-library` project currently manages Android configurations individually across modules (`:app` and `:frogolib`). While TASK-001 standardized dependencies into `gradle/libs.versions.toml`, core build configurations (SDK levels, Java compatibility, Kotlin JVM toolchains, ProGuard settings, test runners) remain copied between modules.

This project implements **Gradle Convention Plugins** using an **Included Build (`build-logic`)**. This approach centralizes shared build logic, standardizes project configuration, and maintains strict caching isolation.

### 1.2 Problem Statement
Analysis of `:app/build.gradle.kts` and `:frogolib/build.gradle.kts` reveals three architectural concerns:

1. **Configuration Duplication Across Modules:**
   - Both `:app` and `:frogolib` specify `compileSdk = 37`.
   - Both modules duplicate `compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }`.
   - Both modules duplicate `kotlin { jvmToolchain(17) }`.
   - Both modules duplicate `testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"`.
   - Both modules duplicate default release `buildTypes` and ProGuard file associations.
   - Any future change to the toolchain (e.g. updating target SDK or moving to Java 21) requires multi-file modifications, increasing drift risk.

2. **The `buildSrc` Anti-Pattern (Why `buildSrc` Is Strictly Prohibited):**
   - The user inquired whether `buildSrc` should be used for centralized project settings.
   - **Technical Verdict:** `buildSrc` is prohibited in modern Gradle architecture.
   - **Root Cause:** Gradle treats `buildSrc` as part of the root classpath. Any modification to a file, comment, or dependency within `buildSrc` completely invalidates the build cache and configuration cache for the entire repository. This triggers full project recompilations on every iteration.

3. **Modern Industry Standard: Included Build (`build-logic`):**
   - Recommended by Google (Android Architecture Best Practices / Now in Android) and Gradle.
   - An Included Build (`build-logic`) executes in an isolated build runtime with its own independent build cache.
   - Changes to build logic only recompile the `build-logic` module itself without discarding the application or library build caches.
   - Exposes type-safe, reusable custom plugins (`frogobox.android.application`, `frogobox.android.library`, `frogobox.android.compose`) declared directly in module `plugins { ... }` blocks.
   - Seamlessly shares the root Version Catalog (`gradle/libs.versions.toml`).

---

## 2. Business Objective & Scope Boundaries

### 2.1 Business Objectives
- Eliminate 100% of duplicated compiler, SDK, and JVM toolchain configurations across `:app` and `:frogolib`.
- Provide a single source of truth for build conventions across current and future modules.
- Preserve Gradle build caching and configuration cache efficiency through composite build isolation.
- Simplify consumer `build.gradle.kts` files to declarative, intention-revealing plugin applications.
- Enforce strict zero-suppression policy (`@SuppressWarnings`, compiler warnings suppression).

### 2.2 Scope Boundaries

#### In Scope:
- **Included Build Scaffold (`build-logic`):**
  - Register `build-logic` via `pluginManagement { includeBuild("build-logic") }` in root `settings.gradle.kts`.
  - Create composite build directory structure: `build-logic/settings.gradle.kts`, `build-logic/convention/build.gradle.kts`.
  - Share root `gradle/libs.versions.toml` to `build-logic` via `versionCatalogs { create("libs") { from(files("../gradle/libs.versions.toml")) } }`.
  - Add AGP, Kotlin, and Compose plugin dependencies to `gradle/libs.versions.toml` so `build-logic` can compile against typed extension classes.
- **Convention Plugins Implementation:**
  - `frogobox.android.application`: Configures `com.android.application`, `org.jetbrains.kotlin.android`, `compileSdk = 37`, `minSdk = 24`, `targetSdk = 37`, Java 17 compatibility, Kotlin toolchain 17, default test runner, and release build type.
  - `frogobox.android.library`: Configures `com.android.library`, `org.jetbrains.kotlin.android`, `compileSdk = 37`, `minSdk = 21`, Java 17 compatibility, Kotlin toolchain 17, default test runner, consumer ProGuard rules, and release build type.
  - `frogobox.android.compose`: Configures `org.jetbrains.kotlin.plugin.compose`, sets `buildFeatures.compose = true`, and injects core Compose dependencies (Compose BOM, UI, Material 3, Graphics, Tooling Preview, Debug Tooling).
- **Module Refactoring:**
  - Refactor `:app/build.gradle.kts` to apply `frogobox.android.application` and `frogobox.android.compose`. Strip all duplicated Android block boilerplate.
  - Refactor `:frogolib/build.gradle.kts` to apply `frogobox.android.library`. Strip all duplicated Android block boilerplate while preserving `publishing` configurations.
- **Verification & Documentation:**
  - Verify clean execution: `./gradlew clean build test`.
  - Verify test suites and artifact outputs (`.aar` and `.apk`).
  - Capture terminal outputs in `workflow/TASK-002-convention-plugins-build-logic/proof/`.

#### Out of Scope (YAGNI / Ponytail):
- Creating specialized database/network convention plugins (Room, Retrofit, Ktor), as neither module uses them.
- Creating dependency injection convention plugins (Hilt/Koin), avoiding unnecessary complexity for a starter template.
- Publishing `build-logic` plugins to external Maven repositories (plugins remain internal to this project).
- Multiplatform / KMP convention plugins (pure Android project).

---

## 3. Acceptance Criteria (AC Matrix)

### AC-01: Included Build Setup and Version Catalog Sharing
```gherkin
Scenario: build-logic composite build initializes and shares root Version Catalog
  Given the root project settings.gradle.kts
  When Gradle initializes the build execution
  Then pluginManagement MUST include build-logic via includeBuild("build-logic")
  And build-logic/settings.gradle.kts MUST configure dependencyResolutionManagement
  And build-logic MUST share root gradle/libs.versions.toml via versionCatalogs create("libs")
  And build-logic:convention subproject MUST apply kotlin-dsl plugin
```

### AC-02: Convention Plugins Implementation
```gherkin
Scenario: Convention plugins compile and expose standardized Android configurations
  Given the build-logic:convention subproject source code
  When the build-logic plugins are compiled
  Then frogobox.android.application MUST configure AGP Application, compileSdk 37, Java 17, Kotlin toolchain 17
  And frogobox.android.library MUST configure AGP Library, compileSdk 37, minSdk 21, Java 17, Kotlin toolchain 17
  And frogobox.android.compose MUST apply org.jetbrains.kotlin.plugin.compose, enable buildFeatures.compose, and configure Compose BOM
  And all convention plugins MUST be registered in gradlePlugin { plugins { ... } } block
```

### AC-03: Consumer Module Migration (`:app` and `:frogolib`)
```gherkin
Scenario: Modules adopt convention plugins with zero configuration redundancy
  Given app/build.gradle.kts and frogolib/build.gradle.kts
  When convention plugins are applied in plugins { ... }
  Then :app MUST apply frogobox.android.application and frogobox.android.compose
  And :frogolib MUST apply frogobox.android.library
  And compileSdk, compileOptions, and kotlin.jvmToolchain blocks MUST be removed from app and frogolib build files
  And module-specific configurations (namespace, applicationId, publishing) MUST remain functional
```

### AC-04: Deterministic Clean, Build, and Test Execution
```gherkin
Scenario: Entire project builds and passes tests under convention plugins
  Given the migrated build configuration
  When ./gradlew clean build test --no-daemon is executed
  Then Gradle build MUST finish with exit code 0 (BUILD SUCCESSFUL)
  And all unit tests in :app and :frogolib MUST pass with zero failures
  And assembleDebug MUST produce valid APK in app/build/outputs/apk/debug/
  And bundleReleaseAar MUST produce valid AAR in frogolib/build/outputs/aar/
```

### AC-05: Zero Suppression, Antislop, and YAGNI Governance
```gherkin
Scenario: Build scripts and plugins comply with strict quality standards
  Given all Gradle build files and Kotlin convention plugin sources
  When inspected for code quality and deprecations
  Then there MUST be zero @SuppressWarnings or compiler warning suppression annotations
  And there MUST be zero deprecated Gradle APIs (such as buildDir references)
  And build-logic MUST contain zero unused speculative plugins or abstractions
```

---

## 4. Technical Architecture & Contract Freeze Specifications

### 4.1 Directory Structure Layout
```
kick-start-android-library/
├── build-logic/
│   ├── settings.gradle.kts
│   └── convention/
│       ├── build.gradle.kts
│       └── src/main/kotlin/
│           ├── AndroidApplicationConventionPlugin.kt
│           ├── AndroidLibraryConventionPlugin.kt
│           ├── AndroidComposeConventionPlugin.kt
│           └── com/frogobox/convention/
│               ├── AndroidCommonConfig.kt
│               └── ComposeCommonConfig.kt
├── gradle/
│   └── libs.versions.toml
├── app/
│   └── build.gradle.kts
├── frogolib/
│   └── build.gradle.kts
├── build.gradle.kts
└── settings.gradle.kts
```

### 4.2 Version Catalog Additions (`gradle/libs.versions.toml`)
To allow `build-logic` to declare typed dependencies on AGP and Kotlin plugins, the catalog is extended with build-logic plugin coordinates:

```toml
[libraries]
# Existing libraries retained...
# Build-logic plugin dependencies:
android-gradlePlugin = { group = "com.android.tools.build", name = "gradle", version.ref = "agp" }
kotlin-gradlePlugin = { group = "org.jetbrains.kotlin", name = "kotlin-gradle-plugin", version.ref = "kotlin" }
compose-gradlePlugin = { group = "org.jetbrains.kotlin", name = "compose-compiler-gradle-plugin", version.ref = "kotlin" }
```

### 4.3 `build-logic` Configuration Contracts

#### 4.3.1 `build-logic/settings.gradle.kts`
```kotlin
dependencyResolutionManagement {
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
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "build-logic"
include(":convention")
```

#### 4.3.2 `build-logic/convention/build.gradle.kts`
```kotlin
plugins {
    `kotlin-dsl`
}

group = "com.frogobox.kickstartlibrary.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.compose.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = "frogobox.android.application"
            implementationClass = "AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id = "frogobox.android.library"
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = "frogobox.android.compose"
            implementationClass = "AndroidComposeConventionPlugin"
        }
    }
}
```

### 4.4 Convention Plugins Contract & Responsibilities

| Plugin ID | Implementation Class | Target Consumers | Managed Configurations |
|---|---|---|---|
| `frogobox.android.application` | `AndroidApplicationConventionPlugin` | `:app` | `com.android.application`, `org.jetbrains.kotlin.android`, `compileSdk = 37`, `minSdk = 24`, `targetSdk = 37`, `JavaVersion.VERSION_17`, `jvmToolchain(17)`, `AndroidJUnitRunner`, release `buildTypes` |
| `frogobox.android.library` | `AndroidLibraryConventionPlugin` | `:frogolib` | `com.android.library`, `org.jetbrains.kotlin.android`, `compileSdk = 37`, `minSdk = 21`, `JavaVersion.VERSION_17`, `jvmToolchain(17)`, `AndroidJUnitRunner`, `consumer-rules.pro`, release `buildTypes` |
| `frogobox.android.compose` | `AndroidComposeConventionPlugin` | `:app` | `org.jetbrains.kotlin.plugin.compose`, `buildFeatures { compose = true }`, Compose BOM, `androidx.compose.ui`, `androidx.compose.material3`, `androidx.compose.ui.tooling.preview`, `androidx.compose.foundation`, debug tooling |

### 4.5 Target Consumer Module Contracts

#### 4.5.1 `:app/build.gradle.kts` (Post-Migration Target State)
```kotlin
plugins {
    id("frogobox.android.application")
    id("frogobox.android.compose")
}

android {
    namespace = "com.frogobox.kickstartlibrary"

    defaultConfig {
        applicationId = "com.frogobox.kickstartlibrary"
        versionCode = 1
        versionName = "1.0.0"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(project(":frogolib"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
```

#### 4.5.2 `:frogolib/build.gradle.kts` (Post-Migration Target State)
```kotlin
plugins {
    id("frogobox.android.library")
    `maven-publish`
}

android {
    namespace = "com.frogobox.frogolib"

    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    testImplementation(libs.junit)
}

publishing {
    publications {
        register<MavenPublication>("release") {
            groupId = "com.github.frogobox"
            artifactId = "kick-start-library"
            version = "0.0.1"

            afterEvaluate {
                from(components["release"])
            }
        }
    }
}
```

---

## 5. Cross-Role Alignment Meeting Log

**Meeting Session:** TASK-002 Cross-Role Architecture & Alignment  
**Moderator:** Faisal (Product Manager & Business Analyst)  
**Participants:**
- Faisal (Product Manager)
- Hudio (Mobile Developer)
- Sandra (QA Tester)
- Angel (UI/UX Designer)

### Alignment Minutes:

1. **Faisal (PM):**
   > "Team, the user asked whether `buildSrc` should be used to centralize project settings. We advised against `buildSrc` because it invalidates the entire Gradle build cache upon any edit. The modern standard endorsed by Google and Gradle is Convention Plugins via an Included Build (`build-logic`). The user has given full approval to proceed.
   > Our objective is to centralize SDK versions, Java 17 toolchain, and Compose configurations without breaking existing app or library behavior.
   > Hudio, what is your engineering plan for `build-logic`?"

2. **Hudio (Mobile Dev):**
   > "Using `build-logic` as an Included Build is the exact industry best practice.
   > Here is the architecture:
   > 1. In `settings.gradle.kts`, we register `pluginManagement { includeBuild("build-logic") }`.
   > 2. In `build-logic/settings.gradle.kts`, we bind `files("../gradle/libs.versions.toml")` to share the root version catalog directly.
   > 3. In `build-logic/convention/build.gradle.kts`, we apply `kotlin-dsl` and compile against AGP and Kotlin Gradle plugins.
   > 4. We will create three plugins:
   >    - `frogobox.android.application`: Configures AGP Application, compileSdk 37, minSdk 24, targetSdk 37, Java 17, and Kotlin toolchain 17.
   >    - `frogobox.android.library`: Configures AGP Library, compileSdk 37, minSdk 21, Java 17, and Kotlin toolchain 17.
   >    - `frogobox.android.compose`: Injects `org.jetbrains.kotlin.plugin.compose`, sets `buildFeatures.compose = true`, and dependencies for Compose BOM, UI, and Material 3.
   > 5. Then we clean up `:app/build.gradle.kts` and `:frogolib/build.gradle.kts`. All duplicated blocks disappear.
   > Build cache remains completely isolated."

3. **Sandra (QA):**
   > "From the testing perspective, our quality gates are:
   > 1. `./gradlew clean build test` must complete with zero errors.
   > 2. No regression on `:app` debug APK generation and `:frogolib` release AAR generation.
   > 3. Zero warning suppressions in the Kotlin convention plugin sources.
   > 4. Verified test execution: all unit tests must pass.
   > I will document the test evidence in `04_qa_sandra.md` and store logs in `proof/`."

4. **Angel (UI/UX):**
   > "From the UI perspective, the convention plugin `frogobox.android.compose` will automatically bind the Compose BOM and Material 3 dependencies that were established in TASK-001.
   > As long as `:app` continues rendering the Material 3 Edge-to-Edge interface with its current themes and preview composables, there are no visual disruptions. I will verify that UI composables compile and preview cleanly."

5. **Faisal (PM Decision & Freeze):**
   > "Consensus reached. Architectural decisions are frozen:
   > - Strictly use `build-logic` as an Included Build. `buildSrc` remains prohibited.
   > - Root Version Catalog `gradle/libs.versions.toml` is the single source of truth.
   > - Three convention plugins: `frogobox.android.application`, `frogobox.android.library`, `frogobox.android.compose`.
   > - Zero compiler warnings or suppression tags.
   > Contract is officially FROZEN. Proceed to Track execution."

### Alignment Decision Matrix:

| Role | Topic / Concern | Frozen Decision |
|---|---|---|
| **Faisal (PM)** | `buildSrc` vs `build-logic` | Strictly use `build-logic` (Included Build). Prohibit `buildSrc` to preserve build cache. |
| **Hudio (Mobile)** | Catalog Sharing | Share root `gradle/libs.versions.toml` via `versionCatalogs { create("libs") { from(files(...)) } }`. |
| **Hudio (Mobile)** | Plugin Identifiers | Register plugins with IDs `frogobox.android.application`, `frogobox.android.library`, and `frogobox.android.compose`. |
| **Sandra (QA)** | Verification Gates | Require `./gradlew clean build test` exit code 0, APK/AAR validation, zero `@SuppressWarnings`. |
| **Angel (UI/UX)** | Compose Dependencies | Move baseline Compose dependencies to `frogobox.android.compose` without modifying UI logic. |

---

## 5. Execution Tracks (Fork-Join Concurrency)

Following Phase 2 Contract Freeze, execution proceeds autonomously:

```mermaid
graph TD
    PM[Phase 1 & 2: PRD & Alignment Freeze - Faisal] --> TrackA[Track A: build-logic Scaffold & Catalog Link - Hudio]
    PM --> TrackB[Track B: QA Test & Build Cache Matrix - Sandra]
    PM --> TrackC[Track C: UI & Compose Dependency Check - Angel]
    TrackA --> TrackD[Track D: Convention Plugins & Module Migration - Hudio]
    TrackD --> Sync[Consolidation & Verification Gate]
    TrackB --> Sync
    TrackC --> Sync
    Sync --> Signoff[Phase 5: Delivery Sign-off - Faisal]
```

- **Track A & D (Engineering - Hudio):**
  - Implement `build-logic` directory, settings, and convention build scripts.
  - Implement Kotlin convention plugins (`AndroidApplicationConventionPlugin`, `AndroidLibraryConventionPlugin`, `AndroidComposeConventionPlugin`).
  - Migrate `:app/build.gradle.kts` and `:frogolib/build.gradle.kts`.
  - Document implementation in `workflow/TASK-002-convention-plugins-build-logic/03_build_hudio.md`.
- **Track B (QA & Security - Sandra):**
  - Execute clean builds, test passes, and verify APK/AAR outputs.
  - Verify zero suppression and build cache isolation.
  - Document verification in `workflow/TASK-002-convention-plugins-build-logic/04_qa_sandra.md` with logs in `proof/`.
- **Track C (Design / UI Validation - Angel):**
  - Verify Jetpack Compose UI compilation and `@Preview` compatibility under the new convention plugin.
  - Document UI validation in `workflow/TASK-002-convention-plugins-build-logic/02_design_angel.md`.
- **Track E (PM Signoff Gate - Faisal):**
  - Audit AC-01 through AC-05 against terminal proofs and sign off in `workflow/TASK-002-convention-plugins-build-logic/05_signoff_faisal.md`.

---

## 6. Risk Assessment & Mitigation Plan

| Risk | Likelihood | Impact | Mitigation Strategy |
|---|---|---|---|
| **Version Catalog Path Mismatch:** `build-logic` cannot resolve `../gradle/libs.versions.toml` | Low | High | Use relative path `from(files("../gradle/libs.versions.toml"))` in `build-logic/settings.gradle.kts` and verify with immediate Gradle sync. |
| **AGP API DSL Evolution:** AGP 9.5 changes `CommonExtension` or `ApplicationExtension` package locations | Medium | Medium | Import modern DSL interfaces (`com.android.build.api.dsl.ApplicationExtension`, `LibraryExtension`, `CommonExtension`) supported in AGP 8.x/9.x. |
| **Plugin ID Collision:** Custom plugin IDs conflict with standard Gradle or community plugins | Low | Low | Namespace all convention plugin IDs with `frogobox.android.*`. |
| **Circular Dependency in Composite Build:** Main build and `build-logic` create a dependency cycle | Low | High | Keep `build-logic` strictly focused on build infrastructure with zero dependencies on application code. |

---

## 7. Rollback Plan & Recovery Strategies

If the composite build encounters unresolvable configuration failures:
1. **Git Working Tree Recovery:**
   - Commit baseline before changes.
   - If composite build resolution fails, revert root `settings.gradle.kts` to remove `includeBuild("build-logic")`.
2. **Fallback Isolation:**
   - Temporarily comment out plugin application in `:app` and `:frogolib` to isolate issues to `build-logic` compilation vs consumer module consumption.
3. **Cache Invalidation Command:**
   - If Gradle daemon state becomes corrupted during composite build bootstrapping, run `./gradlew --stop` followed by `./gradlew clean --refresh-dependencies`.

---

## 8. Signoff Gate Criteria (Definition of Done)

Prior to final sign-off in `05_signoff_faisal.md`, all of the following verification criteria must be met:

1. [ ] `root/settings.gradle.kts` contains `pluginManagement { includeBuild("build-logic") }`.
2. [ ] `build-logic/settings.gradle.kts` properly imports root `gradle/libs.versions.toml`.
3. [ ] `build-logic/convention/build.gradle.kts` compiles cleanly with `kotlin-dsl`.
4. [ ] Three convention plugins (`frogobox.android.application`, `frogobox.android.library`, `frogobox.android.compose`) are compiled and registered.
5. [ ] `:app/build.gradle.kts` and `:frogolib/build.gradle.kts` are refactored to consume convention plugins with zero duplicated SDK/toolchain blocks.
6. [ ] `./gradlew clean build test --no-daemon` exits with code 0 (`BUILD SUCCESSFUL`).
7. [ ] All unit tests pass in both modules.
8. [ ] Zero `@SuppressWarnings` or warning suppression annotations exist across all build files and convention sources.
9. [ ] Verification terminal logs are stored in `workflow/TASK-002-convention-plugins-build-logic/proof/`.
