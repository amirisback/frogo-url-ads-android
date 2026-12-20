# TASK-001: Mobile UI/UX Design & Edge-to-Edge Specification (`02_design_angel.md`)

> **Author:** Angel (UI/UX Designer - Tim Mobile)  
> **Status:** APPROVED & FROZEN  
> **Target Platform:** Android (Jetpack Compose with Material Design 3)  
> **Date:** 2026-11-14  

---

## 1. Design Overview & Philosophy

The objective is to replace the legacy XML ConstraintLayout `activity_main.xml` with a modern, responsive, and edge-to-edge Jetpack Compose screen in Material Design 3 (M3).
The interface acts as a clean showcase for the `kick-start-android-library` project and demonstrates proper usage of the `:frogolib` library module.

### Core Design Tenets
1. **Edge-to-Edge First (Android 15 / API 35 Ready):**
   - Drawing behind status bars and navigation bars using `enableEdgeToEdge()`.
   - Scaffold padding consumption (`Modifier.padding(innerPadding)`) to guarantee zero content overlap with system bars or display cutouts.
2. **Material 3 Token Harmony:**
   - Use standard M3 color roles (`primary`, `onPrimary`, `surface`, `onSurface`, `surfaceVariant`, `outline`).
   - Dynamic Color support on Android 12+ (API 31+) with fallback to custom tailored brand colors (Frogobox Emerald / Slate palette).
3. **Ergonomic Accessibility & Touch Targets:**
   - Minimum interactive tap targets of 48dp.
   - High contrast text conforming to WCAG AA standards.
4. **Antislop Aesthetic:**
   - Purposeful layout hierarchy without decorative noise or pseudo-cards.
   - Clean information density, subtle elevations, and clear visual grouping.

---

## 2. Design Tokens

### 2.1 Color Palette

#### Light Color Scheme:
- **Primary:** `Color(0xFF006D44)` (Emerald Green)
- **OnPrimary:** `Color(0xFFFFFFFF)`
- **PrimaryContainer:** `Color(0xFF90F7BE)`
- **OnPrimaryContainer:** `Color(0xFF002111)`
- **Secondary:** `Color(0xFF4E6354)`
- **OnSecondary:** `Color(0xFFFFFFFF)`
- **Background:** `Color(0xFFFBFDF8)`
- **OnBackground:** `Color(0xFF191C1A)`
- **Surface:** `Color(0xFFFBFDF8)`
- **OnSurface:** `Color(0xFF191C1A)`
- **SurfaceVariant:** `Color(0xFFDCE5DC)`
- **OnSurfaceVariant:** `Color(0xFF404943)`
- **Outline:** `Color(0xFF717972)`

#### Dark Color Scheme:
- **Primary:** `Color(0xFF73DAA4)`
- **OnPrimary:** `Color(0xFF003920)`
- **PrimaryContainer:** `Color(0xFF005232)`
- **OnPrimaryContainer:** `Color(0xFF90F7BE)`
- **Secondary:** `Color(0xFFB5CCB9)`
- **OnSecondary:** `Color(0xFF203527)`
- **Background:** `Color(0xFF101412)`
- **OnBackground:** `Color(0xFFE1E3DF)`
- **Surface:** `Color(0xFF101412)`
- **OnSurface:** `Color(0xFFE1E3DF)`
- **SurfaceVariant:** `Color(0xFF404943)`
- **OnSurfaceVariant:** `Color(0xFFC0C9C0)`
- **Outline:** `Color(0xFF8A938B)`

### 2.2 Typography Hierarchy (Material 3 Typography)
- **TopAppBar Title:** `headlineSmall` (24sp, SemiBold)
- **Section Headers:** `titleMedium` (16sp, Medium)
- **Card Body / Values:** `bodyMedium` (14sp, Normal)
- **Badges & Labels:** `labelMedium` (12sp, Medium)
- **Code / Monospace Snippets:** Monospace `bodySmall` (12sp)

### 2.3 Spacing & Shape Tokens
- `spacing.xs`: `4.dp`
- `spacing.s`: `8.dp`
- `spacing.m`: `16.dp`
- `spacing.l`: `24.dp`
- `spacing.xl`: `32.dp`
- **Card Corner Radius:** `16.dp` (`RoundedCornerShape(16.dp)`)
- **Button / Chip Radius:** `12.dp` (`RoundedCornerShape(12.dp)`)

---

## 3. Screen Structure & Layout Hierarchy

```text
+-------------------------------------------------------------+
| [Status Bar - Transparent, Edge-to-Edge]                    |
+-------------------------------------------------------------+
| TopAppBar (MediumTopAppBar or TopAppBar)                    |
| - Title: "KickStart Library"                                |
| - Actions: Info / Version Badge ("v0.0.1")                  |
+-------------------------------------------------------------+
| LazyColumn / Column (with innerPadding & verticalScroll)    |
|                                                             |
| +---------------------------------------------------------+ |
| | Hero / Status Banner Card                               | |
| | - Title: "Modern Android & Compose Ready"               | |
| | - Badge: "Gradle 8.11+ • Kotlin 2.1+ • Material 3"      | |
| +---------------------------------------------------------+ |
|                                                             |
| +---------------------------------------------------------+ |
| | Library Showcase Card (:frogolib)                       | |
| | - Subtitle: "Integrated Library Module"                 | |
| | - Content: Calls SimpleClass.TAG                        | |
| | - Tag Display: "Tag: SimpleClass"                       | |
| | - Status Indicator: "Library linked successfully"       | |
| +---------------------------------------------------------+ |
|                                                             |
| +---------------------------------------------------------+ |
| | Reactive State Showcase Card                            | |
| | - Title: "Compose State & Interactivity"                | |
| | - Counter Display: "Clicks: {count}"                    | |
| | - Interactive Button: "Increment Counter" (min 48dp)    | |
| +---------------------------------------------------------+ |
|                                                             |
| +---------------------------------------------------------+ |
| | Build Infrastructure Specs Card                         | |
| | - Gradle Version Catalog (libs.versions.toml)           | |
| | - Android Gradle Plugin (AGP) 8.7+                      | |
| | - Android SDK: Compile 35, Target 35, Min 24            | |
| +---------------------------------------------------------+ |
|                                                             |
+-------------------------------------------------------------+
| [Navigation Bar - Transparent, Edge-to-Edge]                |
+-------------------------------------------------------------+
```

---

## 4. Compose Component Specifications

### 4.1 Root Activity & Theme
```kotlin
@Composable
fun KickStartTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
```

### 4.2 MainActivity Layout
- Inherits `ComponentActivity`.
- In `onCreate`:
  ```kotlin
  enableEdgeToEdge()
  super.onCreate(savedInstanceState)
  setContent {
      KickStartTheme {
          Scaffold(
              modifier = Modifier.fillMaxSize(),
              topBar = { KickStartTopBar() }
          ) { innerPadding ->
              MainContent(modifier = Modifier.padding(innerPadding))
          }
      }
  }
  ```

### 4.3 Previews
Must provide:
- `@Preview(name = "Light Mode", showBackground = true)`
- `@Preview(name = "Dark Mode", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)`

---

## 5. Antislop & Modern UX Checklist
- [x] Zero hardcoded dimens without token scaling.
- [x] Zero non-touch-target interactive components (< 48dp).
- [x] All system bars transparent with content drawing underneath cleanly.
- [x] Proper content scrolling when keyboard or multi-window resizing occurs.
- [x] Material 3 components exclusively (`Card`, `Button`, `TopAppBar`, `Text`).
