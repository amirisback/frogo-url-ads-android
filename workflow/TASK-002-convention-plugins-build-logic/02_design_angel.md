# TASK-002: UI Architecture, Convention Plugin Alignment & Edge-to-Edge UX Specification

> **Document ID:** `02_design_angel.md`  
> **Author:** Angel (UI/UX Designer - Tim Mobile)  
> **Role:** Lead Mobile UI/UX Designer & Design Systems Architect  
> **Status:** APPROVED & FROZEN  
> **Target Platform:** Android (Jetpack Compose with Material Design 3, Android 15 Ready)  
> **Date:** 2026-11-15  
> **Project:** `kick-start-android-library` (`:app`, `:frogolib`, `build-logic`)  
> **Related Documents:** `01_prd_faisal.md` (Faisal), `03_build_hudio.md` (Hudio), `04_qa_sandra.md` (Sandra)  

---

## 1. Executive Summary & Design System Mandate

In TASK-001, the application UI was elevated from legacy XML ConstraintLayout to modern Jetpack Compose with Material Design 3 (M3), featuring edge-to-edge drawing and dynamic color support. 

TASK-002 introduces **Gradle Convention Plugins** via an Included Build (`build-logic`). From a UI/UX and Design Engineering standpoint, build logic is not merely a backend infrastructure detail—it is the foundational enabler of **design system scalability, developer experience (DX), and UI component standardization**.

The primary mandate of this specification is to:
1. Standardize UI runtime dependencies and compiler settings across current (`:app`) and future UI modules via the `frogobox.android.compose` convention plugin.
2. Ensure strict preservation of Android 15 Edge-to-Edge compliance, system insets consumption, and Material 3 design tokens during the Gradle refactoring.
3. Formulate the Compose Preview and Developer Experience (DX) contract to guarantee rapid, high-fidelity visual iteration.
4. Establish the UI verification checklist traceable to PRD AC-02 and AC-03.

```mermaid
graph TD
    subgraph BuildLogic ["Included Build: build-logic"]
        ComposePlugin["Convention Plugin: frogobox.android.compose"]
        CatalogLink["Root Version Catalog: libs.versions.toml"]
        CatalogLink --> ComposePlugin
    end

    subgraph UIStandardization ["UI Standards Enforced by Convention"]
        KotlinCompose["org.jetbrains.kotlin.plugin.compose"]
        BuildFeatures["buildFeatures.compose = true"]
        ComposeBOM["Compose BOM: 2026.09.00"]
        M3Artifacts["Material 3 & Foundation"]
        ToolingArtifacts["UI Tooling & Tooling Preview"]
    end

    ComposePlugin --> UIStandardization

    subgraph ConsumerModules ["Consumer UI Modules"]
        AppModule[":app (Showcase Application)"]
        FutureModule["Future Feature / UI Showcase Modules"]
    end

    UIStandardization --> AppModule
    UIStandardization --> FutureModule

    subgraph UXRuntime ["Android 15 UX & Runtime Standards"]
        E2E["enableEdgeToEdge() + WindowInsets"]
        Tokens["M3 Color, Typography, Shape Tokens"]
        TouchA11y["48dp Touch Targets & SP Font Scaling"]
        Antislop["Antislop Layout & Content Density"]
    end

    AppModule --> UXRuntime
```

---

## 2. UI Architecture & Convention Plugin Alignment (`frogobox.android.compose`)

### 2.1 The Need for UI Convention Standardization
In modern multi-module Android architectures, UI modules often suffer from configuration drift:
- Mismatched Compose Compiler versions and Kotlin plugin applications.
- Duplicated or conflicting Compose Bill of Materials (BOM) coordinates.
- Fragmented Material 3 or Foundation versions leading to subtle visual regressions or API incompatibilities.
- Leaked debug tooling dependencies (`ui-tooling`) into production release builds.

By introducing the `frogobox.android.compose` convention plugin, the design engineering layer establishes a single source of truth for all UI compilation rules and runtime dependencies.

### 2.2 Convention Plugin Responsibilities for UI
The `frogobox.android.compose` plugin (implemented in `AndroidComposeConventionPlugin.kt` within `build-logic:convention`) automatically executes the following configuration contract:

1. **Applies Compose Compiler Plugin:**
   - Plugin ID: `org.jetbrains.kotlin.plugin.compose` (Kotlin 2.0+ first-class Compose compiler).
2. **Enables Compose Build Feature:**
   - Sets `buildFeatures.compose = true` on the Android extension (`CommonExtension`).
3. **Injects Standardized Dependency Hierarchy from Version Catalog:**
   The plugin extracts version-catalog references from `libs` and injects the baseline UI artifacts:

| Configuration Scope | Artifact Dependency | Purpose / UX Role |
|---|---|---|
| `implementation(platform(...))` | `libs.androidx.compose.bom` | Centralized Compose Bill of Materials (`2026.09.00`). Eliminates version discrepancies across all Compose libraries. |
| `implementation(...)` | `libs.androidx.compose.ui` | Core Compose UI runtime, layout primitives, and Modifier chains. |
| `implementation(...)` | `libs.androidx.compose.ui.graphics` | Color classes, brush primitives, and graphics rendering pipeline. |
| `implementation(...)` | `libs.androidx.compose.ui.tooling.preview` | Annotation framework for `@Preview` rendering in Android Studio and sidecar tools. |
| `implementation(...)` | `libs.androidx.compose.material3` | Material 3 component catalog (Scaffold, Card, Button, TopAppBar, Text, ColorScheme). |
| `implementation(...)` | `libs.androidx.compose.foundation` | Core layout primitives (Column, Row, Spacer, ScrollState), gestures, and shapes. |
| `debugImplementation(...)` | `libs.androidx.compose.ui.tooling` | Interactive preview inspector, layout inspector, and composable hierarchy inspection. Excluded from release APKs. |
| `androidTestImplementation(platform(...))` | `libs.androidx.compose.bom` | Ensures instrumented UI tests align with the exact same Compose BOM platform version. |

### 2.3 Post-Migration Consumer Declaration (`:app/build.gradle.kts`)
As a result of this design contract, the consumer module (`:app`) eliminates 100% of repetitive Compose dependency declarations and build feature blocks:

```kotlin
// In :app/build.gradle.kts
plugins {
    id("frogobox.android.application")
    id("frogobox.android.compose")
}

android {
    namespace = "com.frogobox.kickstartlibrary"
    // compileSdk, minSdk, targetSdk, Java 17, and Compose buildFeatures 
    // are automatically provided by convention plugins!
}

dependencies {
    implementation(project(":frogolib"))

    // Only activity-level and lifecycle integrations remain in consumer:
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
```

---

## 3. Edge-to-Edge and Android 15 UX Standards

Android 15 (Target SDK 35/37) deprecates legacy system bar styling mechanisms and enforces **Edge-to-Edge by default**. The UI layout must explicitly account for system gestures, display cutouts, and status/navigation bars.

### 3.1 Edge-to-Edge Window Contract
The `:app` module must strictly maintain the edge-to-edge window pipeline:

```kotlin
// In MainActivity.kt
override fun onCreate(savedInstanceState: Bundle?) {
    // 1. Mandatory call before setContent to initiate edge-to-edge window insets
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    setContent {
        KickStartTheme {
            KickStartApp()
        }
    }
}
```

### 3.2 Inset Consumption & Anti-Collision Architecture
To prevent visual collisions between interactive controls and system bars:
1. **Scaffold Window Insets Handling:**
   - The top-level `Scaffold` automatically queries `WindowInsets.systemBars`.
   - The top bar (`CenterAlignedTopAppBar`) consumes the top status bar inset, ensuring title text and action buttons are positioned safely below the camera cutout and status bar icons.
2. **Content Inset Consumption via `innerPadding`:**
   - The root content layout (`Column`) must consume `innerPadding` passed by `Scaffold`:
     ```kotlin
     Scaffold(...) { innerPadding ->
         Column(
             modifier = Modifier
                 .fillMaxSize()
                 .padding(innerPadding)
                 .padding(horizontal = 16.dp)
                 .verticalScroll(rememberScrollState())
         ) { ... }
     }
     ```
   - **Critical Rule:** Never omit or bypass `innerPadding`. Omitting it causes the top content to be occluded by the top bar and the bottom content to be clipped behind the Android system gesture bar.
3. **Scrollable Viewport:**
   - Adding `verticalScroll(rememberScrollState())` guarantees that even on small-screen devices, landscape orientations, or when system keyboards appear, all cards remain fully accessible without overflow clipping.

---

## 4. Material 3 Design Tokens & Antislop Layout System

The interface adheres to the **Antislop Design System**: avoiding generic AI cards, unnatural gradient soup, unnecessary nested borders, or illegible micro-typography. Every element serves an explicit communication purpose.

### 4.1 Color System Tokens (`Color.kt` & `Theme.kt`)

The color architecture utilizes a purposeful Emerald / Slate palette with dynamic fallback:
- **Light Theme:** Optimized for outdoor legibility with crisp contrast ratios exceeding WCAG AA (4.5:1 for body, 3:1 for large text).
- **Dark Theme:** True dark surface (`#101412`) avoiding pure OLED black smearing, paired with desaturated mint accents (`#73DAA4`) for visual comfort.
- **Dynamic Color (Android 12+ / API 31+):** Automatically derives harmonious tonal palettes from user wallpaper when available.

```mermaid
classDiagram
    class KickStartColorScheme {
        +Color primary
        +Color onPrimary
        +Color primaryContainer
        +Color onPrimaryContainer
        +Color secondary
        +Color onSecondary
        +Color surface
        +Color onSurface
        +Color surfaceVariant
        +Color onSurfaceVariant
        +Color outline
    }
    class LightTokens {
        primary: #006D44 (Emerald)
        onPrimary: #FFFFFF
        primaryContainer: #90F7BE
        surface: #FBFDF8
        surfaceVariant: #DCE5DC
    }
    class DarkTokens {
        primary: #73DAA4 (Mint)
        onPrimary: #003920
        primaryContainer: #005232
        surface: #101412
        surfaceVariant: #404943
    }
    KickStartColorScheme <|-- LightTokens
    KickStartColorScheme <|-- DarkTokens
```

#### Color Token Specifications:
| Token Name | Light Scheme Value | Dark Scheme Value | Semantic Role in UI |
|---|---|---|---|
| `primary` | `#006D44` | `#73DAA4` | Key interactive elements (Increment Button, Monospace highlight). |
| `onPrimary` | `#FFFFFF` | `#003920` | Content rendered on top of `primary` elements. |
| `primaryContainer` | `#90F7BE` | `#005232` | Container background for Hero Status Banner. |
| `onPrimaryContainer`| `#002111` | `#90F7BE` | High-contrast text on Hero Status Banner. |
| `surface` | `#FBFDF8` | `#101412` | Base screen background, TopAppBar background, inner code badge surface. |
| `onSurface` | `#191C1A` | `#E1E3DF` | High-emphasis body and header typography. |
| `surfaceVariant` | `#DCE5DC` | `#404943` | Container background for Secondary Cards (Showcase, Reactive, Specs). |
| `onSurfaceVariant` | `#404943` | `#C0C9C0` | Medium-emphasis labels and metadata keys in SpecRow. |
| `outline` | `#717972` | `#8A938B` | Subtle dividers and component boundaries. |

### 4.2 Typography Hierarchy Tokens (`Type.kt`)
All text sizes strictly utilize Scale-Independent Pixels (`sp`) to respect user system accessibility font scale settings (100% to 200%):

| Token Style | Size | Line Height | Weight | Letter Spacing | Applied Elements |
|---|---|---|---|---|---|
| `headlineSmall` | `24.sp` | `32.sp` | SemiBold | `0.sp` | TopAppBar Screen Title ("KickStart Library") |
| `titleMedium` | `16.sp` | `24.sp` | SemiBold / Medium | `0.15.sp` | Card Headers ("Modern Android", "Library Showcase") |
| `bodyMedium` | `14.sp` | `20.sp` | Normal / Medium | `0.25.sp` | Body descriptions, SpecRow labels & values |
| `labelMedium` | `12.sp` | `16.sp` | Medium | `0.5.sp` | Badges, captions, and secondary tags |
| `bodyMedium` (Monospace)| `14.sp`| `20.sp` | Bold | `0.sp` | `SimpleClass.TAG` library output badge |

### 4.3 Spacing, Elevation & Touch Targets (Antislop Ergonomics)
- **Grid Baseline:** Standard 4dp / 8dp grid spacing (`4.dp`, `8.dp`, `12.dp`, `16.dp`, `24.dp`).
- **Touch Target Rule (WCAG 2.5.5 / Android Accessibility):**
  - All interactive clickable components (e.g., the "Increment" counter button) must maintain a minimum height and width of **48dp** (`modifier = Modifier.height(48.dp)`).
- **Elevation vs. Tonal Containers:**
  - In alignment with Material 3 guidelines, physical drop shadows (elevations) are avoided in favor of **tonal surface containers** (`primaryContainer`, `surfaceVariant`). This guarantees clean rendering across dark mode without muddy grey shadow artifacts.
- **Card Corner Radius:** Uniform `RoundedCornerShape(16.dp)` provides a cohesive modern silhouette.

---

## 5. Compose Preview & Developer Experience (DX) Contract

To ensure UI developers can iterate rapidly without running full emulator builds, the project maintains a strict Compose Preview contract.

### 5.1 Dual-Theme Preview Standard
Every screen-level composable must declare dual `@Preview` functions supporting both Light and Dark themes:

```kotlin
@Preview(
    name = "Light Mode", 
    showBackground = true, 
    backgroundColor = 0xFFFBFDF8
)
@Composable
private fun KickStartAppLightPreview() {
    KickStartTheme(darkTheme = false) {
        KickStartApp()
    }
}

@Preview(
    name = "Dark Mode", 
    uiMode = Configuration.UI_MODE_NIGHT_YES, 
    showBackground = true, 
    backgroundColor = 0xFF101412
)
@Composable
private fun KickStartAppDarkPreview() {
    KickStartTheme(darkTheme = true) {
        KickStartApp()
    }
}
```

### 5.2 Packaging & Resources Contract
When compiling Compose and AndroidX dependencies, redundant license files from open-source libraries can trigger Gradle packaging collision errors.
The convention plugin or consumer build script must enforce:

```kotlin
packaging {
    resources {
        excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}
```
This guarantees deterministic, collision-free APK assembly across debug and release build variants.

---

## 6. Traceability to PRD Acceptance Criteria

This UI specification directly operationalizes the user experience aspects of the frozen PRD:

| PRD AC | Requirement Summary | UI/UX Design Contract Fulfillment |
|---|---|---|
| **AC-02** | Convention Plugins Implementation (`frogobox.android.compose`) | Convention plugin injects `org.jetbrains.kotlin.plugin.compose`, sets `buildFeatures.compose = true`, and resolves Compose BOM `2026.09.00` with Material 3, Foundation, UI, and Tooling Preview. |
| **AC-03** | Consumer Module Migration (`:app`) | `:app` removes manual Compose dependency boilerplate while retaining 100% visual and interactive parity (Scaffold, TopAppBar, Cards, Dynamic Theme). |
| **AC-04** | Clean Build and Test Execution | Ensures Compose previews and UI rendering code compile without errors during `./gradlew clean build test`. |
| **AC-05** | Zero Suppression & Antislop Governance | Prohibits `@SuppressWarnings` or hacky UI workarounds. Enforces 48dp minimum touch targets, proper contrast, and valid semantic M3 components. |

---

## 7. UI Verification Checklist (Design Quality Gate)

Prior to Phase 5 Sign-off, the following UI and Design criteria must be verified:

- [ ] **Convention Dependency Injection:**
  - `:app` compiles with `id("frogobox.android.compose")` without requiring individual Compose BOM or Material 3 declarations.
- [ ] **Compose Compiler Plugin:**
  - Kotlin 2.0+ Compose compiler plugin (`org.jetbrains.kotlin.plugin.compose`) correctly processes composable metrics and generates valid code.
- [ ] **Visual Layout Integrity:**
  - Hero Status Card displays headline and subtitle with correct container colors (`primaryContainer`).
  - Library Showcase Card correctly renders `SimpleClass.TAG` from `:frogolib` in monospace bold text.
  - Interactive Counter Card responds to taps and increments state correctly.
  - Build Architecture Specifications Card lists catalog versions and edge-to-edge status cleanly.
- [ ] **Edge-to-Edge System Bars:**
  - `enableEdgeToEdge()` executes without crash or layout jitter.
  - TopAppBar renders below the system status bar and camera cutout.
  - Bottom scrollable content does not get hidden behind the 3-button or gesture navigation bar.
- [ ] **Accessibility & Antislop:**
  - "Increment" button height is >= 48dp.
  - All typography tokens use `sp` units and scale gracefully under large system font settings.
  - Text-to-background contrast conforms to WCAG AA guidelines in both light and dark themes.
- [ ] **Compose Preview DX:**
  - Both `KickStartAppLightPreview` and `KickStartAppDarkPreview` render in Android Studio Compose preview without compile errors or missing theme definitions.

---
*Signed off by Angel (UI/UX Designer, Tim Mobile) on 2026-11-15.*
