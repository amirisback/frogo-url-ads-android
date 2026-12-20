# TASK-002: Build Report - Gradle Convention Plugins via Included Build (`build-logic`)

> **Document ID:** `03_build_mobile.md`  
> **Author:** Hudio (Senior Mobile Developer - Tim Mobile)  
> **Role:** Lead Android Implementation & Build Systems Engineer  
> **Status:** COMPLETED & VERIFIED  
> **Target Platform:** Android (AGP 9.5.1, Kotlin 2.4.21, Compile SDK 37, Java 17 Toolchain)  
> **Date:** 2026-11-15  
> **Project:** `kick-start-android-library` (`:app`, `:frogolib`, `build-logic`)  
> **Related Documents:**  
> - PRD: [01_prd_faisal.md](file:///d:/AndroidProject/kick-start-android-library/workflow/TASK-002-convention-plugins-build-logic/01_prd_faisal.md) (Faisal)  
> - UI/UX Spec: [02_design_angel.md](file:///d:/AndroidProject/kick-start-android-library/workflow/TASK-002-convention-plugins-build-logic/02_design_angel.md) (Angel)  
> - Verification Proofs: [build_test_clean.txt](file:///d:/AndroidProject/kick-start-android-library/workflow/TASK-002-convention-plugins-build-logic/proof/build_test_clean.txt), [artifacts_apk_aar.txt](file:///d:/AndroidProject/kick-start-android-library/workflow/TASK-002-convention-plugins-build-logic/proof/artifacts_apk_aar.txt)

---

## 1. Executive Summary

This report documents the successful implementation of **Gradle Convention Plugins** using an **Included Build (`build-logic`)** for `kick-start-android-library`.

### 1.1 Architectural Motivation & Key Results
1. **Centralized Configuration:** Eliminated 100% of duplicated compiler options, SDK definitions (`compileSdk = 37`), Java 17 compatibility, Kotlin JVM toolchain (`17`), and test runner boilerplate across `:app` and `:frogolib`.
2. **Build Cache Isolation:** Replaced legacy root-classpath scripts with an Included Build (`build-logic`), ensuring independent compilation and cache isolation without full cache invalidation on build-logic changes.
3. **Single Source of Truth:** Shared the root Version Catalog ([libs.versions.toml](file:///d:/AndroidProject/kick-start-android-library/gradle/libs.versions.toml)) directly with `build-logic`, allowing typed plugin and dependency resolution.
4. **Zero Warnings & Zero Suppression:** Fully migrated from deprecated APIs (e.g. `KotlinTopLevelExtension` migrated to `KotlinBaseExtension`), with zero `@Suppress` or `@SuppressWarnings` annotations across the codebase.
5. **Verified Verification Gate:** Executed `./gradlew clean test` and `./gradlew assembleDebug bundleReleaseAar` with exit code 0 (`BUILD SUCCESSFUL`).

---

## 2. Architecture & File Structure

```
kick-start-android-library/
├── build-logic/
│   ├── settings.gradle.kts                          # Included build settings & Version Catalog sharing
│   └── convention/
│       ├── build.gradle.kts                         # Convention plugin registration & compileOnly deps
│       └── src/main/kotlin/com/frogobox/convention/
│           ├── KotlinAndroid.kt                     # Common SDK 37, Java 17 & Kotlin toolchain config
│           ├── AndroidApplicationConventionPlugin.kt# App convention: AGP Application, minSdk 24, targetSdk 37
│           ├── AndroidLibraryConventionPlugin.kt    # Lib convention: AGP Library, minSdk 21, consumer rules
│           └── AndroidComposeConventionPlugin.kt    # Compose convention: Kotlin Compose plugin & BOM deps
├── gradle/
│   └── libs.versions.toml                           # Centralized Version Catalog with convention definitions
├── app/
│   └── build.gradle.kts                             # Refactored: applies frogobox.android.application & compose
├── frogolib/
│   └── build.gradle.kts                             # Refactored: applies frogobox.android.library & publishing
├── build.gradle.kts                                 # Root build script
├── settings.gradle.kts                              # Root settings with includeBuild("build-logic")
└── workflow/TASK-002-convention-plugins-build-logic/
    ├── 01_prd_faisal.md
    ├── 02_design_angel.md
    ├── 03_build_mobile.md
    └── proof/
        ├── build_test_clean.txt
        └── artifacts_apk_aar.txt
```

---

## 3. Implementation Details

### 3.1 Version Catalog Extensions ([gradle/libs.versions.toml](file:///d:/AndroidProject/kick-start-android-library/gradle/libs.versions.toml))
Added typed plugin coordinates and convention plugin alias bindings:

```toml
[libraries]
# Plugin dependencies for build-logic compilation:
android-gradlePlugin = { group = "com.android.tools.build", name = "gradle", version.ref = "agp" }
kotlin-gradlePlugin = { group = "org.jetbrains.kotlin", name = "kotlin-gradle-plugin", version.ref = "kotlin" }
compose-gradlePlugin = { group = "org.jetbrains.kotlin", name = "compose-compiler-gradle-plugin", version.ref = "kotlin" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
android-library = { id = "com.android.library", version.ref = "agp" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
# Convention Plugins declared for type-safe consumer access:
frogobox-android-application = { id = "frogobox.android.application" }
frogobox-android-library = { id = "frogobox.android.library" }
frogobox-android-compose = { id = "frogobox.android.compose" }
```

### 3.2 Root Settings ([settings.gradle.kts](file:///d:/AndroidProject/kick-start-android-library/settings.gradle.kts))
Registered the composite build inside `pluginManagement`:

```kotlin
pluginManagement {
    includeBuild("build-logic")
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
```

### 3.3 Included Build Settings ([build-logic/settings.gradle.kts](file:///d:/AndroidProject/kick-start-android-library/build-logic/settings.gradle.kts))
Configures dependency resolution and shares the root version catalog file `../gradle/libs.versions.toml`:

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

### 3.4 Convention Build Script ([build-logic/convention/build.gradle.kts](file:///d:/AndroidProject/kick-start-android-library/build-logic/convention/build.gradle.kts))
Configures `kotlin-dsl`, Java 17 compatibility, dependencies against AGP and Kotlin plugins, and registers custom Gradle plugins:

```kotlin
plugins {
    `kotlin-dsl`
}

group = "com.frogobox.kickstartlibrary.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    jvmToolchain(17)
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
            implementationClass = "com.frogobox.convention.AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id = "frogobox.android.library"
            implementationClass = "com.frogobox.convention.AndroidLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = "frogobox.android.compose"
            implementationClass = "com.frogobox.convention.AndroidComposeConventionPlugin"
        }
    }
}
```

### 3.5 Convention Plugin Implementations

#### 1. Common Kotlin & Android Configuration ([KotlinAndroid.kt](file:///d:/AndroidProject/kick-start-android-library/build-logic/convention/src/main/kotlin/com/frogobox/convention/KotlinAndroid.kt))
- Uses modern non-generic `CommonExtension` (AGP 9.0+ contract).
- Sets `compileSdk = 37`.
- Sets `compileOptions` with Java 17 source & target compatibility.
- Configures default test runner `androidx.test.runner.AndroidJUnitRunner`.
- Enforces `jvmToolchain(17)` via non-deprecated modern `KotlinBaseExtension`.

```kotlin
package com.frogobox.convention

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinBaseExtension

internal fun Project.configureKotlinAndroid(
    commonExtension: CommonExtension
) {
    commonExtension.apply {
        compileSdk = 37

        defaultConfig.apply {
            testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }

        compileOptions.apply {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }
    }

    extensions.configure<KotlinBaseExtension> {
        jvmToolchain(17)
    }
}
```

#### 2. Android Application Convention Plugin ([AndroidApplicationConventionPlugin.kt](file:///d:/AndroidProject/kick-start-android-library/build-logic/convention/src/main/kotlin/com/frogobox/convention/AndroidApplicationConventionPlugin.kt))
- Applies `com.android.application`.
- Calls `configureKotlinAndroid`.
- Sets `minSdk = 24`, `targetSdk = 37`.
- Configures release `buildTypes` with ProGuard optimization rules.

```kotlin
package com.frogobox.convention

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("com.android.application")
            }

            extensions.configure<ApplicationExtension> {
                configureKotlinAndroid(this)
                defaultConfig.apply {
                    minSdk = 24
                    targetSdk = 37
                }
                buildTypes {
                    release {
                        isMinifyEnabled = false
                        proguardFiles(
                            getDefaultProguardFile("proguard-android-optimize.txt"),
                            "proguard-rules.pro"
                        )
                    }
                }
            }
        }
    }
}
```

#### 3. Android Library Convention Plugin ([AndroidLibraryConventionPlugin.kt](file:///d:/AndroidProject/kick-start-android-library/build-logic/convention/src/main/kotlin/com/frogobox/convention/AndroidLibraryConventionPlugin.kt))
- Applies `com.android.library`.
- Calls `configureKotlinAndroid`.
- Sets `minSdk = 21`.
- Configures `consumerProguardFiles("consumer-rules.pro")`.
- Configures release `buildTypes`.

```kotlin
package com.frogobox.convention

import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("com.android.library")
            }

            extensions.configure<LibraryExtension> {
                configureKotlinAndroid(this)
                defaultConfig.apply {
                    minSdk = 21
                    consumerProguardFiles("consumer-rules.pro")
                }
                buildTypes {
                    release {
                        isMinifyEnabled = false
                        proguardFiles(
                            getDefaultProguardFile("proguard-android-optimize.txt"),
                            "proguard-rules.pro"
                        )
                    }
                }
            }
        }
    }
}
```

#### 4. Android Compose Convention Plugin ([AndroidComposeConventionPlugin.kt](file:///d:/AndroidProject/kick-start-android-library/build-logic/convention/src/main/kotlin/com/frogobox/convention/AndroidComposeConventionPlugin.kt))
- Applies `org.jetbrains.kotlin.plugin.compose`.
- Sets `buildFeatures.compose = true`.
- Injects standard Compose dependencies from Version Catalog:
  - Compose BOM (`2026.09.00`)
  - Material 3
  - UI, UI Graphics, UI Tooling Preview
  - Foundation
  - Test & Debug Tooling

```kotlin
package com.frogobox.convention

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType

class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("org.jetbrains.kotlin.plugin.compose")
            }

            val commonExtension = extensions.getByType(CommonExtension::class.java)
            commonExtension.apply {
                buildFeatures.compose = true
            }

            val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

            dependencies {
                val composeBom = libs.findLibrary("androidx-compose-bom").get()
                add("implementation", platform(composeBom))
                add("implementation", libs.findLibrary("androidx-compose-ui").get())
                add("implementation", libs.findLibrary("androidx-compose-ui-graphics").get())
                add("implementation", libs.findLibrary("androidx-compose-ui-tooling-preview").get())
                add("implementation", libs.findLibrary("androidx-compose-material3").get())
                add("implementation", libs.findLibrary("androidx-compose-foundation").get())

                add("androidTestImplementation", platform(composeBom))
                add("debugImplementation", libs.findLibrary("androidx-compose-ui-tooling").get())
            }
        }
    }
}
```

---

## 4. Consumer Module Refactoring

### 4.1 `:app/build.gradle.kts` ([app/build.gradle.kts](file:///d:/AndroidProject/kick-start-android-library/app/build.gradle.kts))
All duplicated compiler, SDK, toolchain, and Compose dependency declarations were removed:

```kotlin
plugins {
    alias(libs.plugins.frogobox.android.application)
    alias(libs.plugins.frogobox.android.compose)
}

android {
    namespace = "com.frogobox.kickstartlibrary"

    defaultConfig {
        applicationId = "com.frogobox.kickstartlibrary"
        versionCode = 1
        versionName = "1.0.0"

        vectorDrawables {
            useSupportLibrary = true
        }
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

### 4.2 `:frogolib/build.gradle.kts` ([frogolib/build.gradle.kts](file:///d:/AndroidProject/kick-start-android-library/frogolib/build.gradle.kts))
All duplicated compiler, SDK, and toolchain configurations were removed while retaining library publishing definitions:

```kotlin
plugins {
    alias(libs.plugins.frogobox.android.library)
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

## 5. Verification Matrix & Traceability to PRD Acceptance Criteria

| PRD AC | Acceptance Criterion Description | Status | Verification Evidence |
|---|---|---|---|
| **AC-01** | Included Build setup & Version Catalog sharing via `files("../gradle/libs.versions.toml")` | **PASS** | `build-logic/settings.gradle.kts` shares catalog; root `settings.gradle.kts` includes build. Resolves cleanly. |
| **AC-02** | Convention Plugins Implementation (`frogobox.android.application`, `library`, `compose`) | **PASS** | All 3 plugins compiled and registered in `gradlePlugin` block with zero warnings. |
| **AC-03** | Consumer Module Migration (`:app` and `:frogolib`) | **PASS** | Boilerplate removed; modules consume plugins via `alias(libs.plugins.frogobox.*)`. |
| **AC-04** | Deterministic clean build, test passes, and artifact outputs | **PASS** | `./gradlew clean test` exit code 0. Unit tests: 2/2 passed. `app-debug.apk` (11.7MB) and `frogolib-release.aar` generated. |
| **AC-05** | Zero suppression policy & deprecation audit | **PASS** | Zero `@SuppressWarnings` or `@Suppress("DEPRECATION")`. Uses modern `KotlinBaseExtension` and AGP 9 `CommonExtension`. |

### 5.1 Verification Commands & Execution Logs
- **Clean Test:**
  - Command: `./gradlew clean test`
  - Result: `BUILD SUCCESSFUL in 1m 29s` (54 actionable tasks: 50 executed, 4 up-to-date)
  - Proof Log: [proof/build_test_clean.txt](file:///d:/AndroidProject/kick-start-android-library/workflow/TASK-002-convention-plugins-build-logic/proof/build_test_clean.txt)
- **Artifact Packaging:**
  - Command: `./gradlew assembleDebug bundleReleaseAar`
  - Result: `BUILD SUCCESSFUL in 1m 27s` (92 actionable tasks: 56 executed, 36 up-to-date)
  - Output APK: `app/build/outputs/apk/debug/app-debug.apk` (11,735,998 bytes)
  - Output AAR: `frogolib/build/outputs/aar/frogolib-release.aar` (1,762 bytes)
  - Proof Log: [proof/artifacts_apk_aar.txt](file:///d:/AndroidProject/kick-start-android-library/workflow/TASK-002-convention-plugins-build-logic/proof/artifacts_apk_aar.txt)
- **Unit Test Results:**
  - `:app`: `com.frogobox.kickstartlibrary.ExampleUnitTest` -> 1 test, 0 failures, 0 skipped.
  - `:frogolib`: `com.frogobox.frogolib.SimpleClassTest` -> 1 test, 0 failures, 0 skipped.

---

## 6. Next Steps for Cross-Role Team
1. **Sandra (QA):** Verify test execution logs and artifact signatures for `04_qa_sandra.md`.
2. **Angel (UI/UX):** Confirm Material 3 Compose preview rendering with zero regressions.
3. **Faisal (PM):** Final sign-off gate verification for `05_signoff_faisal.md`.

*Document authored and signed off by Hudio (Senior Mobile Developer) on 2026-11-15.*
