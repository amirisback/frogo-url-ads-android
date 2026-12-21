# Mobile Ads SDK — URL Base (`mobile-ads-sdk-url-base`)

[![Android CI](https://github.com/frogobox/mobile-ads-sdk-url-base/actions/workflows/android-ci.yml/badge.svg)](https://github.com/frogobox/mobile-ads-sdk-url-base/actions/workflows/android-ci.yml)
[![JitPack](https://jitpack.io/v/frogobox/mobile-ads-sdk-url-base.svg)](https://jitpack.io/#frogobox/mobile-ads-sdk-url-base)

Lightweight, security-hardened Android Interstitial Ads SDK powered directly by **developer-supplied URLs** (landing pages, direct sponsor promos, cross-promotion links, or direct image creatives) — with zero third-party ad-server dependency, zero tracking, and an AdMob-like `initialize -> load -> isReady -> show` API.

## Key Features (v1.0.0)

- **Zero Ad-Server Dependency:** Supply URLs from hardcoded lists, Firebase Remote Config, Firestore, or your own backend API and swap them dynamically at runtime.
- **AdMob-Like Lifecycle:** Familiar `UrlAdsSdk.initialize(...)`, `UrlInterstitialAd.load(...)`, `isReady`, and `show(activity, callback)` ergonomics for both **Kotlin (Jetpack Compose & XML)** and **Java**.
- **Web Page & Direct Image Creatives:** Renders interactive landing pages in a hardened `WebView` and automatically wraps direct image URLs (`AdContentType.IMAGE` or detected `image/*` / `.png/.jpg/.webp/.gif`) in a dark-backdrop (`#0B0D12`) aspect-fit stage — without pulling Glide or Coil.
- **Delivery Controls Built-In:**
  - **Rotation Strategies:** `SEQUENTIAL`, `RANDOM` (non-repeating), and `WEIGHTED`.
  - **Automatic Fallback:** Preflight HTTP probing detects dead links (`4xx`/`5xx`), SSL errors, blocked redirects, and timeouts before showing, automatically retrying up to `maxFallbackAttempts`.
  - **In-Memory Frequency Capping & Cooldown:** Enforces `cooldownSeconds` and `maxImpressionsPerSession` using a monotonic clock (`SystemClock.elapsedRealtime()`).
- **Security-First & Play Store Compliant:**
  - Default **HTTPS-only** (`allowHttp = false`) with optional `allowedDomains` & `blockedDomains` enforced on initial URLs, every redirect hop, and every ad click.
  - Hardened `WebView`: zero `@JavascriptInterface`, `allowFileAccess = false`, `allowContentAccess = false`, `MIXED_CONTENT_NEVER_ALLOW`, Google Safe Browsing enabled, third-party cookies disabled, strict SSL cancellation (`handler.cancel()`), blocked JS alert/prompt/permission dialogs, blocked auto-downloads, and `hasGesture()` click enforcement.
  - Edge-to-edge `UrlInterstitialActivity` (`android:exported="false"`) respecting display cutouts & system bar insets, transparent `"Ad"` badge, `0–5s` Better Ads countdown ring transitioning in-place into a `48dp × 48dp` Close button (`filterTouchesWhenObscured = true`).
- **Tiny Footprint:** Pure Android View core library (`minSdk 24`, `compileSdk 37`) depending only on `androidx.core:core-ktx`, `androidx.activity:activity`, and `androidx.webkit:webkit` — zero Compose, AppCompat, Material, OkHttp, or image-loader bloat.

---

## Installation (JitPack)

### Step 1. Add JitPack Repository

#### Kotlin DSL (`settings.gradle.kts`)
```kotlin
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}
```

#### Groovy (`settings.gradle`)
```groovy
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url 'https://jitpack.io' }
    }
}
```

### Step 2. Add the SDK Dependency

#### Kotlin DSL (`app/build.gradle.kts`)
```kotlin
dependencies {
    implementation("com.github.frogobox:mobile-ads-sdk-url-base:1.0.0")
}
```

#### Groovy (`app/build.gradle`)
```groovy
dependencies {
    implementation 'com.github.frogobox:mobile-ads-sdk-url-base:1.0.0'
}
```

---

## Quick Start

### Kotlin (Jetpack Compose / Modern Android)

```kotlin
import com.frogobox.urlads.api.UrlAdsSdk
import com.frogobox.urlads.api.UrlInterstitialAd
import com.frogobox.urlads.api.UrlInterstitialLoadCallback
import com.frogobox.urlads.api.UrlInterstitialShowCallback
import com.frogobox.urlads.model.AdContentType
import com.frogobox.urlads.model.ClickBehavior
import com.frogobox.urlads.model.RotationStrategy
import com.frogobox.urlads.model.UrlAdError
import com.frogobox.urlads.model.UrlAdItem

// 1. Initialize once (e.g., Application.onCreate)
UrlAdsSdk.initialize(applicationContext) {
    adSources = listOf(
        UrlAdItem(
            id = "promo-app-b",
            url = "https://promo.example.com/app-b",
            title = "Try App B",
            ctaText = "Install Now",
            clickUrl = "https://play.google.com/store/apps/details?id=com.example.appb",
            durationSeconds = 3,
            weight = 3
        ),
        UrlAdItem(
            id = "banner-image",
            url = "https://cdn.example.com/creative.webp",
            title = "Partner Deal",
            ctaText = "Learn More",
            clickUrl = "https://promo.example.com/deal",
            contentType = AdContentType.IMAGE,
            weight = 1
        )
    )
    // Or use simple URL strings:
    // urls = listOf("https://promo.example.com/a", "https://promo.example.com/b")

    rotationStrategy = RotationStrategy.WEIGHTED
    clickBehavior = ClickBehavior.EXTERNAL_BROWSER
    defaultCloseDelaySeconds = 3      // Clamped to 0..5s (Play Store Better Ads)
    loadTimeoutMillis = 10_000L       // Clamped to 3_000..30_000ms
    maxFallbackAttempts = 2           // Clamped to 0..5
    cooldownSeconds = 60
    maxImpressionsPerSession = 5
    allowHttp = false                 // HTTPS-only by default
    allowedDomains = setOf("example.com", "play.google.com")
    blockedDomains = emptySet()
    enableDebugLogging = BuildConfig.DEBUG
}

// 2. Preload before a natural transition point
val interstitial = UrlInterstitialAd(this)
interstitial.load(object : UrlInterstitialLoadCallback {
    override fun onAdLoaded(adItem: UrlAdItem) {
        // interstitial.isReady == true
    }

    override fun onAdFailedToLoad(error: UrlAdError) {
        // Handle error.code (FREQUENCY_CAPPED, ALL_FALLBACKS_FAILED, NETWORK_UNAVAILABLE, etc.)
    }
})

// 3. Show at a natural screen transition
if (interstitial.isReady) {
    interstitial.show(activity, object : UrlInterstitialShowCallback {
        override fun onAdShowed(adItem: UrlAdItem) {}
        override fun onAdClicked(adItem: UrlAdItem, targetUrl: String) {}
        override fun onAdDismissed(adItem: UrlAdItem) {}
        override fun onAdError(adItem: UrlAdItem?, error: UrlAdError) {}
    })
}

// 4. Clean up when owner is destroyed
interstitial.destroy()
```

### Java (XML View / Legacy Android)

```java
import com.frogobox.urlads.api.SimpleUrlInterstitialListener;
import com.frogobox.urlads.api.UrlAdsSdk;
import com.frogobox.urlads.api.UrlInterstitialAd;
import com.frogobox.urlads.model.ClickBehavior;
import com.frogobox.urlads.model.RotationStrategy;
import com.frogobox.urlads.model.UrlAdError;
import com.frogobox.urlads.model.UrlAdItem;
import com.frogobox.urlads.model.UrlAdsConfig;

import java.util.Arrays;
import java.util.Collections;

// 1. Initialize via Builder
UrlAdsConfig config = new UrlAdsConfig.Builder()
    .urls(Arrays.asList(
        "https://promo.example.com/offer-1",
        "https://promo.example.com/offer-2"
    ))
    .rotationStrategy(RotationStrategy.RANDOM)
    .clickBehavior(ClickBehavior.EXTERNAL_BROWSER)
    .defaultCloseDelaySeconds(3)
    .cooldownSeconds(60)
    .maxImpressionsPerSession(5)
    .allowedDomains(Collections.singleton("example.com"))
    .allowHttp(false)
    .build();

UrlAdsSdk.initialize(getApplicationContext(), config);

// 2. Preload and show with SimpleUrlInterstitialListener
UrlInterstitialAd interstitial = new UrlInterstitialAd(this);
interstitial.load(new SimpleUrlInterstitialListener() {
    @Override
    public void onAdLoaded(UrlAdItem adItem) {
        if (interstitial.isReady()) {
            interstitial.show(MainActivity.this, this);
        }
    }

    @Override
    public void onAdDismissed(UrlAdItem adItem) {
        // Continue app flow
    }

    @Override
    public void onAdFailedToLoad(UrlAdError error) {
        // Proceed without blocking user
    }
});
```

### Updating Sources Dynamically (e.g., Firebase Remote Config)

```kotlin
UrlAdsSdk.updateUrls(listOf("https://promo.example.com/holiday-campaign"))
// Or structured items:
UrlAdsSdk.updateSources(remoteItems)
```

---

## Configuration Reference (`UrlAdsConfig`)

| Option | Default | Range / Behavior |
|---|---|---|
| `adSources` / `urls` | `emptyList()` | Sanitized on ingestion; invalid schemes or disallowed domains are dropped safely without throwing. |
| `rotationStrategy` | `SEQUENTIAL` | `SEQUENTIAL`, `RANDOM` (avoids consecutive duplicates when `size > 1`), `WEIGHTED` (proportional to `weight >= 1`). |
| `defaultCloseDelaySeconds` | `3` | Clamped to **`0..5` seconds** per Google Play Better Ads Standards. Error screens always unlock Close at `0` seconds. |
| `loadTimeoutMillis` | `10_000L` | Clamped to `3_000L..30_000L` ms. |
| `maxFallbackAttempts` | `2` | Clamped to `0..5`. Never repeats an already-failed item within the same load cycle. |
| `cooldownSeconds` | `0` | Minimum seconds after `onAdDismissed` before next load/show (`>= 0`). |
| `maxImpressionsPerSession` | `null` | Max impressions per app process session (`null` or `<= 0` means unlimited). |
| `clickBehavior` | `EXTERNAL_BROWSER` | `EXTERNAL_BROWSER` (safe `ACTION_VIEW` with `FLAG_ACTIVITY_NEW_TASK`), `IN_APP_WEBVIEW`, or `CALLBACK_ONLY`. |
| `allowHttp` | `false` | **Strict HTTPS-only by default.** Enable `true` ONLY for internal staging/testing — never in production builds. |
| `allowedDomains` | `emptySet()` | Optional allowlist with strict subdomain boundaries (`example.com` matches `ads.example.com`, rejects `evil-example.com`). Applied to initial URLs, every redirect hop, and clicks. |
| `blockedDomains` | `emptySet()` | Optional denylist that always takes precedence over `allowedDomains`. |
| `enableDebugLogging` | `false` | Logs redacted URLs (query strings stripped) to Logcat tag `UrlAdsSdk`. |

---

## Google Play Ads Policy & Better Ads Compliance Guide

To avoid Google Play Store rejection or suspension under the **Google Play Ads Policy** and **Better Ads Standards**, host developers MUST follow these rules:

1. **Respect Natural Transition Points:**
   - **DO** call `show()` at natural pauses (e.g., between game levels, after completing a task, or transitioning between sections).
   - **DO NOT** display interstitials immediately on **app launch** before your main content renders, or on **app exit**.
   - **DO NOT** show unexpected interstitials interrupting active user interaction (such as tapping routine navigation buttons).
2. **Use Sensible Frequency Capping:**
   - Always configure `cooldownSeconds` (recommended `>= 60` seconds) and `maxImpressionsPerSession` to prevent repetitive disruptive ads.
3. **Close Delay Compliance (`0–5` Seconds):**
   - The SDK enforces a hard upper bound of **`5` seconds** for close delays and immediately unlocks the Close button (`0s`) if a page fails to load.
4. **Keep `allowHttp = false` in Production:**
   - Never ship cleartext HTTP ad URLs in production releases. Always serve ad creatives over valid HTTPS certificates and configure `allowedDomains` whenever your sponsor domains are known.
5. **Google Play Families Policy Notice:**
   - `mobile-ads-sdk-url-base` is **not** a Google Play Families Self-Certified Ad SDK. If your app targets children or families, you must only serve your own child-safe house-ad URLs containing zero third-party behavioral trackers and comply fully with the Google Play Families Policy.

---

## Google Play Console Data Safety Declaration Template

When completing **Google Play Console -> App content -> Data safety**, use this reference:

- **Core SDK (`com.github.frogobox:mobile-ads-sdk-url-base`):**
  - **Data collected by SDK:** **None**
  - **Data shared by SDK:** **None**
  - **Advertising ID (`AD_ID`):** **Not requested and not accessed.** The library manifest declares **only** `android.permission.INTERNET` and an unexported `UrlInterstitialActivity`.
  - **Third-Party Cookies & Tracking:** Disabled by default (`setAcceptThirdPartyCookies(webView, false)`), no device fingerprinting, and no telemetry endpoints.
- **Host Developer Responsibility (External Ad URLs):**
  - Because the SDK renders URLs supplied by the host app inside `WebView`, **any data collected by the destination web pages themselves** (such as server IP logs, web analytics, or form inputs on sponsor landing pages) must be reviewed and declared by the host developer in Play Console according to those websites' privacy policies.

---

## Sample App (`:app`)

Open the project and run `:app` (**URL Ads Playground**) to test:
- Live SDK state transitions (`IDLE`, `LOADING`, `READY`, `CAPPED`, `ERROR`)
- Quick QA presets (`Web Valid (3)`, `Direct Image`, `Fallback 500→Valid`, `Security Mix`)
- `SEQUENTIAL`, `RANDOM`, and `WEIGHTED` rotation
- `EXTERNAL_BROWSER`, `IN_APP_WEBVIEW`, and `CALLBACK_ONLY` click behaviors
- `0–5s` Better Ads close delay, cooldown, session cap, `allowedDomains`, and `allowHttp`
- Real-time callback event log console

---

## Privacy Policy & License

- **Privacy Policy:** [PRIVACY-POLICY.md](PRIVACY-POLICY.md)
- **Security Policy:** [SECURITY.md](SECURITY.md)
- **License:** [LICENSE](LICENSE)
