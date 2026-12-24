<div align="center">

# Frogo URL Ads

**Zero-tracking, security-hardened Android Interstitial Ads SDK driven by your own URLs — supporting hardened Web Pages, Direct Images, 15 Native Affiliate Card variants, and TikTok videos in TikTok's official player.**

[![GitHub Pages Docs](https://img.shields.io/badge/Docs-GitHub%20Pages-1D4ED8?style=flat-square&logo=githubpages&logoColor=white)](https://amirisback.github.io/frogo-url-ads-android/)
[![Version](https://img.shields.io/badge/Version-v1.0.0-0F172A?style=flat-square)](https://github.com/amirisback/frogo-url-ads-android/releases)
[![JitPack](https://jitpack.io/v/amirisback/frogo-url-ads-android.svg)](https://jitpack.io/#amirisback/frogo-url-ads-android)
[![Android CI](https://github.com/amirisback/frogo-url-ads-android/actions/workflows/android-ci.yml/badge.svg)](https://github.com/amirisback/frogo-url-ads-android/actions/workflows/android-ci.yml)
[![minSdk](https://img.shields.io/badge/minSdk-24-166534?style=flat-square&logo=android&logoColor=white)](https://amirisback.github.io/frogo-url-ads-android/#installation)
[![Zero Tracking](https://img.shields.io/badge/Privacy-Zero%20Tracking-15803D?style=flat-square)](https://amirisback.github.io/frogo-url-ads-android/#data-safety)

[**Documentation & Interactive API Reference**](https://amirisback.github.io/frogo-url-ads-android/) · [**Live Running Examples**](#live-running-examples) · [**Quick Start**](#quick-start) · [**Best Practices**](#production-best-practices-do--dont) · [**Data Safety**](#google-play-console-data-safety-declaration-template)

</div>

---

> **Full Interactive Documentation Portal:** Browse the searchable API reference, interactive code switchers, 15 native card variant matrix, and full-screen screenshot lightbox at **[https://amirisback.github.io/frogo-url-ads-android/](https://amirisback.github.io/frogo-url-ads-android/)**.

## Live Running Examples

Real running captures from `:app` (**URL Ads Playground**) rendered on Android (`1080×2400`). The dashboard and Tokopedia/TikTok cards below reflect the latest **Request & Show Ad** and official TikTok Embed Player flows; the earlier YouTube capture (`6`) predates the change where YouTube cards show only developer-supplied titles and images.

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/assets/screenshots/01_playground_dashboard.png" width="210" alt="URL Ads Playground Dashboard with Request and Show Ad button and Tokopedia & TikTok preset" /><br />
      <sub><b>1. Playground Dashboard</b><br />Request &amp; Show Ad + 9 QA presets</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/assets/screenshots/02_interstitial_web_page.png" width="210" alt="Web Page Interstitial" /><br />
      <sub><b>2. Web Page Interstitial</b><br />Hardened WebView + 0–5s ring</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/assets/screenshots/03_interstitial_direct_image.png" width="210" alt="Direct Image Creative" /><br />
      <sub><b>3. Direct Image Stage</b><br />Dark #0B0D12 backdrop, zero Glide/Coil</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <img src="docs/assets/screenshots/04_interstitial_shopee_affiliate.png" width="210" alt="Shopee Affiliate Card" /><br />
      <sub><b>4. Shopee Affiliate</b><br />5 native &amp; playable variants + CSV</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/assets/screenshots/05_interstitial_play_store.png" width="210" alt="Google Play Store Promo Card" /><br />
      <sub><b>5. Google Play Store Promo</b><br />5 app-promo variants + OG prefetch</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/assets/screenshots/06_interstitial_social_creator.png" width="210" alt="Social and Creator Promo Card" /><br />
      <sub><b>6. Social &amp; Creator Card</b><br />YouTube, TikTok, IG, X, Lynk.id</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <img src="docs/assets/screenshots/08_interstitial_tokopedia_product.png" width="210" alt="Tokopedia Product Card" /><br />
      <sub><b>7. Tokopedia Product</b><br /><code>AffiliatePlatform.TOKOPEDIA</code></sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/assets/screenshots/09_interstitial_tokopedia_store.png" width="210" alt="Tokopedia Store Card" /><br />
      <sub><b>8. Tokopedia Store</b><br /><code>AffiliatePlatform.TOKOPEDIA_STORE</code></sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/assets/screenshots/10_interstitial_tiktok_profile.png" width="210" alt="TikTok Profile Playable Quiz Poll Card" /><br />
      <sub><b>9. TikTok Profile (Quiz Poll)</b><br /><code>AffiliatePlatform.TIKTOK_ACCOUNT</code></sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <img src="docs/assets/screenshots/11_interstitial_tiktok_product.png" width="210" alt="TikTok Shop Product Card" /><br />
      <sub><b>10. TikTok Shop Product</b><br /><code>AffiliatePlatform.TIKTOK_PRODUCT</code></sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/assets/screenshots/12_interstitial_tiktok_affiliate.png" width="210" alt="TikTok Affiliate Playable Gift Picker Card" /><br />
      <sub><b>11. TikTok Affiliate (Gift Picker)</b><br /><code>AffiliatePlatform.TIKTOK</code> playable</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/assets/screenshots/13_interstitial_tiktok_video.png" width="210" alt="TikTok Official Embed Player Interstitial" /><br />
      <sub><b>12. TikTok Video Embed Player</b><br />Muted official player + Shop CTA</sub>
    </td>
  </tr>
</table>

> See all **13 full-resolution captures** (including **[Security Sanitization & Event Console](docs/assets/screenshots/07_event_console_security.png)**) with interactive zoom lightbox, platform filters, and paired Kotlin snippets on **[Live Running Showcase](https://amirisback.github.io/frogo-url-ads-android/#showcase)**.

---

## Key Features (v1.0.0)

- **Zero Ad-Server Dependency:** Supply URLs from static lists, CSV exports, Firebase Remote Config, Firestore, or your own backend API and swap them atomically at runtime (`UrlAdsSdk.updateSources` / `updateUrls`).
- **AdMob-Like Lifecycle:** Familiar `UrlAdsSdk.initialize(...)` -> `UrlInterstitialAd.load(...)` -> `isReady` -> `show(activity, callback)` -> `destroy()` ergonomics for **Kotlin**, **Jetpack Compose**, and **Java**.
- **Native Affiliate Cards (15 Non-Repeating Variants across 3 Families):**
  - **Shopee, Tokopedia & TikTok Shop (5):** 3 editorial layouts (`FULLBLEED_SCRIM`, `FLOATING_GLASS_CARD`, `SPLIT_DOCK_COMPACT`) + 2 playable mini-games (`PLAYABLE_SCRATCH_REVEAL`, `PLAYABLE_GIFT_PICKER`).
  - **Google Play Store (5):** 3 editorial layouts (`AMBIENT_CENTER_ICON`, `PLAY_STORE_LISTING`, `EMERALD_ACCENT_CARD`) + 2 playable mini-games (`PLAYABLE_TAP_RHYTHM`, `PLAYABLE_TRY_SLIDER`).
  - **Social, Creator & Tokopedia Store (5):** 3 editorial layouts (`SPOTLIGHT_CREATOR_HERO`, `FLOATING_CREATOR_CARD`, `CREATOR_SHOWCASE_SHEET`) + 2 playable mini-games (`PLAYABLE_LIKE_BURST`, `PLAYABLE_QUIZ_POLL`).
- **12 Supported Platforms:** `AffiliatePlatform` (`SHOPEE`, `TIKTOK`, `PLAY_STORE`, `YOUTUBE`, `TIKTOK_ACCOUNT`, `INSTAGRAM`, `X`, `LYNK_ID`, `TOKOPEDIA`, `TOKOPEDIA_STORE`, `TIKTOK_PRODUCT`, `OTHER` + `ALL_DOMAINS`), detected from the link, with automatic `@handle` extraction. `UrlAdItem.fromSharedText(...)` turns text copied from an app's share button into an ad.
- **Artwork & Metadata:** Shopee, Google Play, Instagram, X, and Lynk.id cards fetch OpenGraph details in the background after `load()`. YouTube, Tokopedia, and TikTok pages are never read, so supply `title` and `imageUrl` / `videoUrl` yourself.
- **TikTok Videos:** A full `tiktok.com/@user/video/{id}` link plays muted in TikTok's official Embed Player, next to the title, price, and button.
- **Button-Only Clicks:** Affiliate cards open only from their button, so a tap that misses the close button is not counted as a click. Links inside TikTok's player also open and count as clicks.
- **Zero-Dependency RFC-4180 CSV Import (`AffiliateCsvParser`):** Parses Shopee & TikTok Affiliate CSV exports directly into `UrlAdItem` entries while stripping private `Komisi` / `Commission` columns automatically.
- **Web Page, Direct Image & Video Fallback:** Renders landing pages in a hardened `WebView`, frames `image/*` URLs on a `#0B0D12` dark stage without Glide/Coil, and handles `AdContentType.VIDEO` via WebView fallback in v1.0.0.
- **Delivery Controls & Automatic Fallback:** `SEQUENTIAL`, `RANDOM`, and `WEIGHTED` rotation; HTTP preflight probing, plus a host check for affiliate cards, with `maxFallbackAttempts` (`0..5`); monotonic-clock `cooldownSeconds` and `maxImpressionsPerSession`.
- **Security-First & Tiny Footprint:** Default HTTPS-only (`allowHttp = false`), dot-boundary `allowedDomains` / `blockedDomains`, zero `@JavascriptInterface`, Safe Browsing, strict SSL cancel, `hasGesture()` click gating, `filterTouchesWhenObscured = true`, `minSdk 24`, pure Android View core (`~390 KB` release AAR).

---

## Installation (JitPack)

> **Not released yet:** `1.0.0` has no tag or release on GitHub so far. The dependency below resolves only after it is published on the [releases page](https://github.com/amirisback/frogo-url-ads-android/releases).

### Kotlin DSL (`settings.gradle.kts` & `app/build.gradle.kts`)

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}

// app/build.gradle.kts
dependencies {
    implementation("com.github.amirisback:frogo-url-ads-android:1.0.0")
}
```

<details>
<summary>Groovy DSL (<code>settings.gradle</code> &amp; <code>app/build.gradle</code>)</summary>

```groovy
// settings.gradle
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url 'https://jitpack.io' }
    }
}

// app/build.gradle
dependencies {
    implementation 'com.github.amirisback:frogo-url-ads-android:1.0.0'
}
```

</details>

> **Note:** The Maven/JitPack coordinate is `com.github.amirisback:frogo-url-ads-android:1.0.0`. The Kotlin/Java package namespace remains `com.frogobox.urlads` so existing imports remain 100% compatible.

---

## Quick Start

### Kotlin (Application + Activity)

```kotlin
import com.frogobox.urlads.api.*
import com.frogobox.urlads.model.*

// 1. Initialize once in Application.onCreate()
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
    rotationStrategy = RotationStrategy.WEIGHTED
    clickBehavior = ClickBehavior.EXTERNAL_BROWSER
    defaultCloseDelaySeconds = 3      // Clamped to 0..5s
    loadTimeoutMillis = 10_000L       // Clamped to 3_000..30_000ms
    maxFallbackAttempts = 2           // Clamped to 0..5
    cooldownSeconds = 60
    maxImpressionsPerSession = 5
    allowHttp = false
    allowedDomains = setOf("example.com", "play.google.com")
    enableDebugLogging = BuildConfig.DEBUG
}

// 2. Preload before a natural transition point
val interstitial = UrlInterstitialAd(applicationContext)
interstitial.load(object : UrlInterstitialLoadCallback {
    override fun onAdLoaded(adItem: UrlAdItem) { /* interstitial.isReady == true */ }
    override fun onAdFailedToLoad(error: UrlAdError) { /* Non-blocking fallback */ }
})

// 3. Show at a natural pause & destroy on teardown
if (interstitial.isReady) {
    interstitial.show(activity, object : UrlInterstitialShowCallback {
        override fun onAdShowed(adItem: UrlAdItem) {}
        override fun onAdClicked(adItem: UrlAdItem, targetUrl: String) {}
        override fun onAdDismissed(adItem: UrlAdItem) { continueFlow() }
        override fun onAdError(adItem: UrlAdItem?, error: UrlAdError) { continueFlow() }
    })
}
// In Activity.onDestroy():
interstitial.destroy()
```

<details>
<summary>Jetpack Compose (<code>remember</code> + <code>DisposableEffect</code>)</summary>

```kotlin
@Composable
fun ResultScreen(onContinue: () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val interstitial = remember { UrlInterstitialAd(context.applicationContext) }

    LaunchedEffect(interstitial) { interstitial.load() }
    DisposableEffect(interstitial) {
        onDispose { interstitial.destroy() }
    }

    Button(onClick = {
        if (activity != null && interstitial.isReady) {
            interstitial.show(activity, object : SimpleUrlInterstitialListener() {
                override fun onAdDismissed(adItem: UrlAdItem) = onContinue()
                override fun onAdError(adItem: UrlAdItem?, error: UrlAdError) = onContinue()
            })
        } else {
            onContinue()
        }
    }) { Text("Continue") }
}
```

</details>

<details>
<summary>Java (<code>UrlAdsConfig.Builder</code> + <code>SimpleUrlInterstitialListener</code>)</summary>

```java
UrlAdsConfig config = new UrlAdsConfig.Builder()
    .urls(Arrays.asList("https://promo.example.com/offer-1", "https://promo.example.com/offer-2"))
    .rotationStrategy(RotationStrategy.RANDOM)
    .clickBehavior(ClickBehavior.EXTERNAL_BROWSER)
    .defaultCloseDelaySeconds(3)
    .cooldownSeconds(60)
    .maxImpressionsPerSession(5)
    .allowedDomains(Collections.singleton("example.com"))
    .allowHttp(false)
    .build();

UrlAdsSdk.initialize(getApplicationContext(), config);

UrlInterstitialAd interstitial = new UrlInterstitialAd(getApplicationContext());
interstitial.load(new SimpleUrlInterstitialListener() {
    @Override
    public void onAdLoaded(UrlAdItem adItem) {
        if (interstitial.isReady()) interstitial.show(MainActivity.this, this);
    }
    @Override
    public void onAdDismissed(UrlAdItem adItem) { continueFlow(); }
    @Override
    public void onAdFailedToLoad(UrlAdError error) { continueFlow(); }
});
```

</details>

<details>
<summary>Tokopedia &amp; TikTok Links (Product, Store, Profile, Affiliate)</summary>

```kotlin
// Full links are detected automatically and rendered as native cards
UrlAdsSdk.updateUrls(
    listOf(
        "https://www.tokopedia.com/tokosaya/kaos-polos",      // TOKOPEDIA
        "https://www.tokopedia.com/tokosaya",                 // TOKOPEDIA_STORE
        "https://www.tiktok.com/@tokosaya",                   // TIKTOK_ACCOUNT
        "https://shop-id.tokopedia.com/pdp/kaos-polos/12345", // TIKTOK_PRODUCT
        "https://vt.tiktok.com/ZSxxxx/"                       // TIKTOK (affiliate)
    )
)

// Text copied from an app's share button: the title and link are split for you
UrlAdItem.fromSharedText("Kaos Polos Hitam https://vt.tokopedia.com/t/ZSxxxx/") // TIKTOK_PRODUCT

// Other short links hide their destination, so set the platform yourself when it is not the default
UrlAdItem(
    url = "https://tokopedia.link/xxxx",
    title = "Toko Saya",
    affiliate = AffiliateMetadata(platform = AffiliatePlatform.TOKOPEDIA_STORE)
)
```

#### Photos and videos

The SDK does not read YouTube, Tokopedia or TikTok pages, because their terms prohibit automated access. Set `title` and supply media you have permission to use:

```kotlin
UrlAdItem(
    url = "https://vt.tokopedia.com/t/ZSxxxx/",
    title = "Kaos Polos Hitam",
    affiliate = AffiliateMetadata(
        platform = AffiliatePlatform.TIKTOK_PRODUCT,
        imageUrl = "https://cdn.example.com/kaos.jpg",
        videoUrl = "https://www.tiktok.com/@tokosaya/video/1234567890123456789" // or a direct .mp4 file
    )
)
```

- A full `tiktok.com/@user/video/{id}` link, in `videoUrl` or as the ad `url`, plays muted in TikTok's official [Embed Player](https://developers.tiktok.com/doc/embed-player/).
- Short links such as `vt.tiktok.com` do not contain the video ID. Open the link in a browser and copy the full address.
- When you set `allowedDomains`, include the domains of your media, and `tiktok.com` for TikTok videos.

In CSV imports, the `Platform` column accepts `Tokopedia`, `Toko Tokopedia`, `Akun TikTok`, `Produk TikTok`, and `TikTok`.

</details>

<details>
<summary>Shopee / TikTok Affiliate CSV Import &amp; Dynamic Remote Config</summary>

```kotlin
// Bulk import from Shopee / TikTok CSV export (commission columns auto-stripped)
val affiliateItems = assets.open("shopee_affiliate_sample.csv").use { stream ->
    AffiliateCsvParser.parse(stream, defaultPlatform = AffiliatePlatform.SHOPEE)
}

UrlAdsSdk.initialize(applicationContext) {
    adSources = affiliateItems
    rotationStrategy = RotationStrategy.RANDOM
    allowedDomains = AffiliatePlatform.ALL_DOMAINS
    cooldownSeconds = 60
    maxImpressionsPerSession = 5
}

// Or atomically swap URLs at runtime (e.g., Firebase Remote Config)
UrlAdsSdk.updateUrls(listOf("https://promo.example.com/holiday-campaign"))
UrlAdsSdk.updateSources(remoteStructuredItems)
```

</details>

---

## Load, Show & Click Behavior

| Situation | What the SDK does |
|---|---|
| `load()` is called while another load is running | The call joins the running load, and both callbacks get the same result. |
| A web or image ad fails its network check, or an affiliate link's host cannot be resolved | Tries the next ad, up to `maxFallbackAttempts`, then calls `onAdFailedToLoad`. The code is `NETWORK_UNAVAILABLE` when every attempt failed because of the network. Affiliate cards get only a DNS lookup, so with a cached address a card can still load while the device is offline. |
| Android blocks the ad screen, for example because the app is in the background | `show()` gets no callback. Later `show()` calls return `ALREADY_SHOWING` for up to 60 seconds, then work again. Call `show()` only from a visible screen. |
| The user taps an affiliate card outside its button | Nothing opens and `onAdClicked` is not called. Mini-games still react to taps, and links inside TikTok's player still open and count as clicks. |
| The user taps the button on an affiliate card | Opens the external app or browser, unless the item sets its own `clickBehavior` or the global value is `CALLBACK_ONLY`. A global `IN_APP_WEBVIEW` does not apply to affiliate cards; set it on the item. |

---

## Configuration Summary (`UrlAdsConfig`)

| Option | Default | Range / Behavior |
|---|---|---|
| `adSources` / `urls` | `emptyList()` | Sanitized on ingestion; invalid schemes or disallowed domains are dropped safely. |
| `rotationStrategy` | `SEQUENTIAL` | `SEQUENTIAL`, `RANDOM` (non-repeating when size > 1), `WEIGHTED` (`weight >= 1`). |
| `defaultCloseDelaySeconds` | `3` | Clamped to **`0..5`s** per Better Ads Standards. Error screens unlock at `0s`. |
| `loadTimeoutMillis` | `10_000L` | Clamped to `3_000L..30_000L` ms. |
| `maxFallbackAttempts` | `2` | Clamped to `0..5`. Also applies to affiliate cards whose host cannot be resolved (for example, offline). Never retries an already-failed item in the same load cycle. |
| `cooldownSeconds` | `0` | Coerced `>= 0`. Enforced via monotonic clock (`SystemClock.elapsedRealtime()`). |
| `maxImpressionsPerSession` | `null` | Max impressions per app process session (`null` or `<= 0` = unlimited). |
| `clickBehavior` | `EXTERNAL_BROWSER` | `EXTERNAL_BROWSER`, `IN_APP_WEBVIEW`, or `CALLBACK_ONLY`. Affiliate cards ignore a global `IN_APP_WEBVIEW`; set it per item. |
| `allowHttp` | `false` | Strict HTTPS-only by default. Never enable `true` in production releases. |
| `allowedDomains` | `emptySet()` | Dot-boundary allowlist enforced on initial URLs, redirect hops, and clicks (or use `AffiliatePlatform.ALL_DOMAINS`). |
| `blockedDomains` | `emptySet()` | Denylist always taking precedence over `allowedDomains`. |
| `enableDebugLogging` | `false` | Logs query-redacted URLs to Logcat tag `UrlAdsSdk`. |

> See the full searchable API reference (`UrlAdItem`, `AffiliateMetadata`, all 12 `AffiliatePlatform` entries, all 10 `UrlAdErrorCode` entries, and SDK methods) at **[amirisback.github.io/frogo-url-ads-android/#api-reference](https://amirisback.github.io/frogo-url-ads-android/#api-reference)**.

---

## Production Best Practices (DO / DON'T)

| Area | DO | DON'T |
|---|---|---|
| **Lifecycle & Memory** | Initialize once in `Application.onCreate()` with `applicationContext`; preload before transitions; call `destroy()` in `onDestroy()` / Compose `DisposableEffect`. | Retain `Activity` instances statically, call `show()` on finishing activities, or skip `destroy()`. |
| **Security Hardening** | Keep `allowHttp = false`, pin `allowedDomains` / `AffiliatePlatform.ALL_DOMAINS`, gate logs with `BuildConfig.DEBUG`. | Ship `allowHttp = true` in release, weaken SSL checks, or expose private commission columns. |
| **Google Play Ads Policy** | Show only at natural pauses (level complete, task finish), set `cooldownSeconds >= 60` + `maxImpressionsPerSession`, keep `0–5s` close delay. | Trigger interstitials on cold launch, intercept Back/Exit presses, or ambush active navigation taps. |
| **Fallback Resilience** | Provide multiple ranked URLs (`maxFallbackAttempts = 2..3`) and continue user flow seamlessly on load/show errors. | Block screen navigation waiting on network probes or retry `load()` in a tight error loop. |

> **Google Play Families Policy Notice:** `frogo-url-ads-android` is **not** a Google Play Families Self-Certified Ad SDK. Do not use it to show ads to children, even for your own products: Google Play requires certified ad SDKs for that audience. Full guide: **[Best Practices & Play Policy](https://amirisback.github.io/frogo-url-ads-android/#best-practices)**.

---

## Google Play Console Data Safety Declaration Template

| Play Console Question | Core SDK (`com.github.amirisback:frogo-url-ads-android`) | Host Developer Responsibility |
|---|---|---|
| **Data sent to Frogobox** | **None** (no telemetry endpoints) | None |
| **Data sent to other servers** | The device contacts your ad URLs, image/video hosts, promoted Play Store/marketplace/social pages (not YouTube, Tokopedia or TikTok pages), and TikTok's player for TikTok videos. Each receives the IP address and browser details, as with any web request | Declare data collected by pages you control and by third parties your ads load; do not copy "None" without checking |
| **Advertising ID (`AD_ID`)** | **Not requested / Not accessed** | Declare `"No"` unless another SDK in your app uses `AD_ID` |
| **Permissions merged from AAR** | Only `android.permission.INTERNET` | No extra runtime permissions merged |
| **Cookies in WebView ads** | Third-party cookies disabled; pages can still set their own cookies and local storage | Check what your landing pages store |

---

## Sample App (`:app` — URL Ads Playground)

Run `:app` on a physical device or emulator to test all **9 built-in QA presets** and live controls. **Request & Show Ad** loads and shows an ad in one tap, and the URL field also accepts text copied from an app's share button.

1. **`Shopee CSV (19)`** — Loads 19 real Shopee Affiliate rows via `AffiliateCsvParser` with 5 native & playable card variants.
2. **`Play Store`** — Tests Google Play Store promo cards with live OpenGraph icon, description & screenshot prefetching.
3. **`Social & Creator (6)`** — Cycles YouTube video/channel, TikTok account, Instagram, X, and Lynk.id cards.
4. **`Affiliate Mix`** — Combines Shopee, TikTok Shop, and Google Play Store native cards in one pool.
5. **`Tokopedia & TikTok (6)`** — One card per link type: Tokopedia product, Tokopedia store, TikTok profile, TikTok product, TikTok affiliate, and TikTok video.
6. **`Web Valid (3)`** — Tests hardened `WebView` interstitial rendering across 3 HTTPS pages.
7. **`Hybrid Image`** — Tests direct `AdContentType.IMAGE` dark-stage creative + web companion.
8. **`Fallback 404`** — Verifies automatic HTTP preflight failover from a 404 URL to a healthy fallback page.
9. **`Security Mix`** — Proves automatic sanitization dropping `http://`, `javascript:`, and `file:///` down to `Pool 1/4`.

---

## Privacy Policy, Security & License

- **Documentation Portal:** [https://amirisback.github.io/frogo-url-ads-android/](https://amirisback.github.io/frogo-url-ads-android/)
- **Privacy Policy:** [PRIVACY-POLICY.md](PRIVACY-POLICY.md)
- **Security Policy:** [SECURITY.md](SECURITY.md)
- **License:** [LICENSE](LICENSE)
