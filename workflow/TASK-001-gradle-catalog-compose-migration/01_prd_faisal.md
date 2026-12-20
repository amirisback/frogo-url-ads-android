# TASK-001: Modernize Gradle, Version Catalog (libs.versions.toml), and Jetpack Compose Migration

> **Author:** Faisal (Product Manager & Business Analyst)  
> **Role:** Tim Mobile Lead PM  
> **Status:** FROZEN  
> **Date:** 2026-11-14  
> **Project:** kick-start-android-library (Root project, `:app`, `:frogolib`)  

---

## 1. Executive Summary & Problem Statement

### 1.1 Executive Summary
The `kick-start-android-library` project serves as an open-source Android library starter template. To align with modern Android development standards, this initiative upgrades the build toolchain to the latest stable versions, migrates dependency and plugin management from legacy `buildSrc` to standard Gradle Version Catalog (`gradle/libs.versions.toml`), and transitions the sample application UI from legacy XML ViewBinding to modern Jetpack Compose with Material 3 and Edge-to-Edge support.

### 1.2 Problem Statement
A thorough codebase analysis reveals technical debt across multiple layers:
1. **Outdated Gradle & Toolchain:**
   - Gradle wrapper uses Gradle 8.0 (configured in `gradle/wrapper/gradle-wrapper.properties`), released in early 2023.
   - Android Gradle Plugin (AGP) is locked to 8.1.1, and Kotlin is pinned to 1.8.20.
   - Target and Compile SDK are set to 33 (Android 13), lagging behind the modern Android 15 (API 35) standard.
2. **Brittle buildSrc Dependency Management:**
   - Dependency versions are pulled through an external artifact dependency in `buildSrc`: `com.github.frogobox:open-build-src:2.1.9`.
   - This prevents standard IDE dependency update detection, breaks caching benefits, and introduces external build-time coupling.
   - The modern standard recognized by Google and Gradle is `gradle/libs.versions.toml`.
3. **Legacy Imperative UI (XML & ViewBinding):**
   - The `:app` showcase module relies on legacy XML layouts (`activity_main.xml`), `AppCompatActivity`, `ConstraintLayout`, and `viewBinding = true`.
   - Consumers seeking to evaluate `:frogolib` in modern Jetpack Compose environments lack a reference showcase implementation.
4. **Clean Code & Deprecation Violations:**
   - Legacy build scripts reference deprecated methods (e.g. `rootProject.buildDir`).
   - Lack of standard Android 15 edge-to-edge enforcement.

---

## 2. Business Objective & Scope

### 2.1 Objectives
- Establish a reproducible, lightning-fast build pipeline powered by Gradle 8.11+ / 8.12 and AGP 8.7+.
- Adopt Kotlin 2.1+ with the first-party Kotlin Compose Compiler plugin (`org.jetbrains.kotlin.plugin.compose`).
- Standardize all dependencies, plugins, and version definitions in `gradle/libs.versions.toml`.
- Provide an edge-to-edge Jetpack Compose sample app demonstrating `:frogolib` integration with zero legacy XML overhead.
- Ensure strict zero-suppression policy: no `@SuppressWarnings`, no compiler deprecation workarounds.

### 2.2 Scope Boundaries

#### In Scope:
- **Build Infrastructure:**
  - Upgrade `gradle-wrapper.properties` to Gradle 8.11.1 (or 8.12).
  - Upgrade AGP to 8.7.3 and Kotlin to 2.1.0.
  - Upgrade Compile SDK and Target SDK to 35 (Android 15), Min SDK maintained at 21.
  - Configure Java 17/21 toolchain across all modules.
- **Gradle Version Catalog:**
  - Create and configure `gradle/libs.versions.toml` with `[versions]`, `[libraries]`, `[plugins]`, and `[bundles]`.
  - Migrate all plugins (`com.android.application`, `com.android.library`, `org.jetbrains.kotlin.android`, `org.jetbrains.kotlin.plugin.compose`) to version catalog aliases.
  - Refactor root `build.gradle.kts`, `settings.gradle.kts`, `app/build.gradle.kts`, and `frogolib/build.gradle.kts` to consume `libs.*`.
  - Decommission `buildSrc` dependency management cleanly.
- **Jetpack Compose UI Migration (`:app` module):**
  - Enable `buildFeatures { compose = true }` and apply `org.jetbrains.kotlin.plugin.compose`.
  - Add Activity Compose (`androidx.activity:activity-compose`), Compose BOM, Material 3, Foundation, and Compose UI Tooling.
  - Convert `MainActivity` to `ComponentActivity` using `enableEdgeToEdge()` and `setContent { ... }`.
  - Build modern Material 3 theme (`Theme.kt`, `Color.kt`, `Type.kt`).
  - Create interactive showcase composable demonstrating `:frogolib` usage (e.g., invoking `SimpleClass.TAG` and library utilities).
  - Provide `@Preview` composables for light and dark modes.
  - Remove `activity_main.xml`, `viewBinding = true`, and legacy XML styling artifacts.
- **Library Module (`:frogolib`):**
  - Keep library lightweight and decoupled; ensure it compiles cleanly against Android SDK 35.
  - Retain `maven-publish` capability updated for modern Gradle 8.11+ publishing conventions.

#### Out of Scope (YAGNI / Ponytail):
- Complex navigation architecture (Navigation Compose / Voyager) not required for a single-screen sample library showcase.
- Dependency injection frameworks (Hilt / Koin) rejected as over-engineering for a minimal starter template.
- Additional network / database layers (Retrofit, Room, Ktor) omitted because `:frogolib` core utility is decoupled.
- Multiplatform / KMP migration deferred to subsequent roadmap milestones.

---

## 3. Acceptance Criteria (AC Matrix)

### AC-01: Modern Gradle & Build Toolchain Upgrade
```gherkin
Scenario: Project builds with modern Gradle wrapper and latest AGP/Kotlin
  Given the project repository at root level
  When Gradle build is invoked via gradlew
  Then Gradle wrapper version MUST be 8.11.1 or 8.12
  And Android Gradle Plugin (AGP) MUST be 8.7.3 or higher
  And Kotlin version MUST be 2.1.0 or higher
  And JVM target toolchain MUST be set to Java 17 or Java 21
  And compileSdk and targetSdk MUST be set to 35
```

### AC-02: Version Catalog Migration (`gradle/libs.versions.toml`)
```gherkin
Scenario: Dependencies and plugins resolved via libs.versions.toml
  Given the file gradle/libs.versions.toml is present
  When dependencies are declared in app/build.gradle.kts and frogolib/build.gradle.kts
  Then all plugins MUST use alias(libs.plugins...)
  And all dependencies MUST use libs.* notations
  And buildSrc external dependency com.github.frogobox:open-build-src:2.1.9 MUST be removed
  And build configurations MUST NOT throw unresolved reference errors
```

### AC-03: Complete Jetpack Compose & Edge-to-Edge UI Migration
```gherkin
Scenario: App UI runs entirely on Jetpack Compose with Material 3
  Given the :app module is launched on an Android device or emulator
  When MainActivity is created
  Then it MUST extend androidx.activity.ComponentActivity
  And it MUST invoke enableEdgeToEdge() before setContent
  And the screen MUST render a Material 3 Scaffold with TopAppBar and library showcase content
  And activity_main.xml MUST be deleted from app/src/main/res/layout
  And viewBinding MUST be disabled in app/build.gradle.kts
  And Compose @Preview MUST render correctly in Android Studio
```

### AC-04: Library & App Integration Verification
```gherkin
Scenario: Library module integrates with sample app seamlessly
  Given the :frogolib module provides SimpleClass and core library utilities
  When :app imports project(":frogolib")
  Then the Compose UI MUST display information derived from SimpleClass
  And ./gradlew assembleDebug MUST complete with BUILD SUCCESSFUL
  And ./gradlew test MUST pass all unit tests without failure
```

### AC-05: Antislop & Modern Android Quality Standards
```gherkin
Scenario: Codebase follows zero-suppression and antislop guidelines
  Given any Kotlin or Gradle build script in the repository
  When checked for compiler warnings and suppressions
  Then there MUST be zero @SuppressWarnings, @file:Suppress, or lint suppressions
  And no deprecated Gradle methods (such as rootProject.buildDir) MUST be present
  And code formatting MUST strictly follow official Android Kotlin style
```

---

## 4. Contract Freeze Specifications (Phase 2 Alignment)

### 4.1 Build Version Matrix Contract
| Component | Frozen Version | Target Config Location |
|---|---|---|
| Gradle Wrapper | `8.11.1` | `gradle/wrapper/gradle-wrapper.properties` |
| AGP (`com.android.application` / `library`) | `8.7.3` | `libs.versions.toml` -> `agp = "8.7.3"` |
| Kotlin | `2.1.0` | `libs.versions.toml` -> `kotlin = "2.1.0"` |
| Kotlin Compose Plugin | `2.1.0` | `org.jetbrains.kotlin.plugin.compose` |
| Android Compile SDK | `35` | `libs.versions.toml` -> `compileSdk = "35"` |
| Android Target SDK | `35` | `libs.versions.toml` -> `targetSdk = "35"` |
| Android Min SDK | `21` | `libs.versions.toml` -> `minSdk = "21"` |
| Java JVM Toolchain | `JavaVersion.VERSION_17` (or 21) | `compileOptions` and `kotlin.jvmToolchain` |

### 4.2 Version Catalog Schema (`gradle/libs.versions.toml`)
```toml
[versions]
agp = "8.7.3"
kotlin = "2.1.0"
coreKtx = "1.15.0"
lifecycleRuntimeKtx = "2.8.7"
activityCompose = "1.9.3"
composeBom = "2024.11.00"
material3 = "1.3.1"
junit = "4.13.2"
extJunit = "1.2.1"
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
junit = { group = "junit", name = "junit", version.ref = "junit" }
androidx-junit = { group = "androidx.test.ext", name = "junit", version.ref = "extJunit" }
androidx-espresso-core = { group = "androidx.test.espresso", name = "espresso-core", version.ref = "espressoCore" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
android-library = { id = "com.android.library", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
```

### 4.3 UI Showcase & Design System Contract
- **Root Screen:** `MainScreen` composed of `Scaffold`, `TopAppBar` with title `"KickStart Android Library"`.
- **Theme:** `KickStartTheme` wrapping Material 3 color schemes (Light and Dark schemes with dynamic color on Android 12+).
- **Insets:** Handled via `Modifier.padding(innerPadding)` and `WindowInsets.safeDrawing`.
- **Showcase Cards:**
  1. **Library Status Card:** Demonstrates calling `SimpleClass.TAG` and status indicator.
  2. **Toolchain Info Card:** Highlights Gradle 8.11+, AGP 8.7+, Kotlin 2.1+, Compose Material 3.
  3. **Action Button:** Interactive counter or toast trigger proving Compose state reactivity.

---

## 5. Cross-Role Alignment Meeting Log

**Meeting Session:** TASK-001 Cross-Role Architecture & Alignment  
**Moderator:** Faisal (PM)  
**Participants:**
- Angel (UI/UX Designer)
- Hudio (Mobile Developer)
- Sandra (QA Tester)
- Faisal (Product Manager)

### Alignment Minutes:

1. **Faisal (PM):**
   > "Team, our mandate is modernizing `kick-start-android-library`. We are ditching Gradle 8.0, AGP 8.1.1, Kotlin 1.8.20, and `buildSrc/open-build-src` in favor of Gradle 8.11+, AGP 8.7.3, Kotlin 2.1.0, and `libs.versions.toml`. Additionally, the sample app must be converted 100% to Jetpack Compose with Material 3 and Edge-to-Edge. Angel, what is your design and token contract?"

2. **Angel (UI/UX):**
   > "I fully support the Compose migration. For modern Android 15, edge-to-edge is mandatory by default. We will implement:
   > - Dynamic color support (`dynamicLightColorScheme` / `dynamicDarkColorScheme`) for Android 12+ devices, with fallback to custom Frogo Brand primary colors (#1976D2 blue palette).
   > - Standard typography tokens using M3 `Typography`.
   > - Safe insets consumption in `Scaffold` so content doesn't collide with status or navigation bars.
   > - A clean two-card layout showcase: Header banner and Library Feature Showcase.
   > - Full `@Preview` support for both Light and Dark themes. I will specify this in detail in `02_design_angel.md`."

3. **Hudio (Mobile Dev):**
   > "From the engineering implementation perspective:
   > - On Kotlin 2.0+, we no longer use `kotlin-gradle-plugin` compiler extensions. Instead, we use the official JetBrains Compose Compiler plugin: `org.jetbrains.kotlin.plugin.compose` version `2.1.0`.
   > - We will retire the `buildSrc` dependency on `frogobox:open-build-src:2.1.9` and migrate all versions to `gradle/libs.versions.toml`.
   > - We can replace `ProjectSetting.kt` constants or keep minimal clean properties in `ProjectSetting` / `libs.versions.toml`.
   > - In `:app`, we enable `buildFeatures { compose = true }` and disable `viewBinding`.
   > - In `:frogolib`, we keep the build lightweight, update `maven-publish` to modern Gradle standards, and ensure it cleanly compiles for SDK 35.
   > - I will execute all scripts and Compose migration in `03_build_hudio.md`."

4. **Sandra (QA):**
   > "From QA and testing standards:
   > - We require zero compiler warning suppressions (`@SuppressWarnings`, `@file:Suppress`).
   > - Target SDK 35 introduces strict edge-to-edge enforcement; we must verify no UI clipping under system gestures or cutout areas.
   > - Both `:app` and `:frogolib` must pass `./gradlew assembleDebug` and `./gradlew test`.
   > - We must ensure backward compatibility down to `minSdk = 21`.
   > - I will define test test harnesses and execute the validation matrix in `04_qa_sandra.md`."

5. **Faisal (PM Decision & Freeze):**
   > "Agreement reached across all domains. All specifications are frozen:
   > - Gradle 8.11.1 / 8.12 + AGP 8.7.3 + Kotlin 2.1.0 + Kotlin Compose Plugin.
   > - Catalog: `gradle/libs.versions.toml`.
   > - UI: Material 3 Jetpack Compose + Edge-to-Edge.
   > - XML Layouts completely eradicated from `:app`.
   > Requirements are officially FROZEN."

### Alignment Decision Matrix:
| Role | Item / Concern | Frozen Decision |
|---|---|---|
| **Angel (UI/UX)** | Material 3 & Inset Handling | Use `Scaffold` innerPadding with `WindowInsets.safeDrawing`. Provide Light/Dark previews. |
| **Hudio (Mobile)** | Compose Compiler Plugin | Use `org.jetbrains.kotlin.plugin.compose` 2.1.0 without `composeOptions.kotlinCompilerExtensionVersion`. |
| **Hudio (Mobile)** | buildSrc Dependency | Deprecate `com.github.frogobox:open-build-src`, move all dependencies to `libs.versions.toml`. |
| **Sandra (QA)** | SDK 35 Compatibility | Set `compileSdk = 35`, `targetSdk = 35`, `minSdk = 21`. Zero deprecation warnings. |
| **Faisal (PM)** | Scope Governance | Strictly sample app showcase and library modernization. No external DB/networking overhead. |

---

## 6. Execution Tracks (Fork-Join Concurrency)

Following Phase 2 Contract Freeze, execution proceeds autonomously across parallel tracks:

```mermaid
graph TD
    PM[Phase 1 & 2: PRD & Alignment Freeze - Faisal] --> TrackA[Track A: UI/UX & Compose Spec - Angel]
    PM --> TrackB[Track B: Gradle & Codebase Migration - Hudio]
    PM --> TrackC[Track C: QA Test Matrix Prep - Sandra]
    TrackA --> Sync[Consolidation & Verification]
    TrackB --> Sync
    TrackC --> Sync
    Sync --> Signoff[Phase 5: Delivery Sign-off - Faisal]
```

- **Track A (UI/UX - Angel):** Deliver UI components, edge-to-edge tokens, and preview definitions in `workflow/TASK-001-gradle-catalog-compose-migration/02_design_angel.md`.
- **Track B (Engineering - Hudio):** Update wrapper, write `libs.versions.toml`, rewrite build scripts, delete legacy XML, implement Compose UI in `workflow/TASK-001-gradle-catalog-compose-migration/03_build_hudio.md`.
- **Track C (QA & Security - Sandra):** Build validation matrix, execute clean builds, check Android 15 compatibility, and generate test reports in `workflow/TASK-001-gradle-catalog-compose-migration/04_qa_sandra.md`.
- **Track D (Signoff Gate - Faisal):** Review proof artifacts, verify AC-01 through AC-05, and issue final acceptance in `workflow/TASK-001-gradle-catalog-compose-migration/05_signoff_faisal.md`.

---

## 7. Signoff Gate Criteria (Definition of Done)
Prior to final signoff in `05_signoff_faisal.md`, all the following must be verified:
1. `gradle/wrapper/gradle-wrapper.properties` distributionUrl points to Gradle 8.11+ / 8.12.
2. `gradle/libs.versions.toml` exists and manages 100% of external libraries and plugins.
3. No legacy `com.github.frogobox:open-build-src` dependency present in `buildSrc`.
4. `app/src/main/res/layout/activity_main.xml` is removed.
5. `app/build.gradle.kts` has `buildFeatures { compose = true }` and `viewBinding = false`.
6. `MainActivity.kt` uses Jetpack Compose with `enableEdgeToEdge()`, Material 3 theme, and `@Preview`.
7. `./gradlew assembleDebug` finishes with `BUILD SUCCESSFUL`.
8. Zero `@SuppressWarnings` or suppression workarounds.
9. Proof terminal logs stored in `workflow/TASK-001-gradle-catalog-compose-migration/proof/`.
