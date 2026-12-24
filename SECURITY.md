# Security Policy

## Supported Versions

Security updates are provided only for the current `1.0.x` line of **Frogo URL Ads Android** (`frogo-url-ads-android`).

| Version | Supported |
| ------- | --------- |
| `1.0.x` (`master` / upcoming `v1.0.0`) | :white_check_mark: |
| `< 1.0.0` | :x: |

> **Note:** `v1.0.0` does not have a published GitHub release tag yet. Security fixes land on the default branch prior to release and in subsequent `1.0.x` patches once published.

## Security Boundaries of `:url-ads-sdk`

The SDK is designed for zero tracking and hardened URL-driven ad rendering (`minSdk 24`):

- HTTPS-only by default (`allowHttp = false`) with dot-boundary `allowedDomains` / `blockedDomains` enforcement
- Hardened `WebView` with zero `@JavascriptInterface`, `allowFileAccess = false`, `MIXED_CONTENT_NEVER_ALLOW`, Google Safe Browsing, and strict SSL error cancellation
- Click/tapjacking protection via `hasGesture()` click gating, button-only clicks on affiliate cards, and `filterTouchesWhenObscured = true`
- `AffiliateCsvParser` strips private `Komisi` / `Commission` columns when importing affiliate CSV exports
- OpenGraph metadata fetching excludes YouTube, Tokopedia, and TikTok pages
- No analytics, telemetry, advertising ID access, or extra permissions beyond `INTERNET`

## Reporting a Vulnerability

Do **not** open a public GitHub issue for security vulnerabilities.

Instead, report vulnerabilities privately via one of these channels:

1. **GitHub Security Advisories** (preferred): open a private report on [amirisback/frogo-url-ads-android/security/advisories](https://github.com/amirisback/frogo-url-ads-android/security/advisories/new)
2. **Email**: send details to **frogoboxmedia@gmail.com** with subject `[SECURITY] frogo-url-ads-android: <short summary>`

Please include:

- Affected version or commit SHA
- Minimal reproduction steps or proof of concept (test URL, sample CSV, or snippet)
- Impact assessment (e.g., WebView bypass, domain-filter bypass, tapjacking, intent redirection, data leak)
- Any suggested remediation, if known

## Response Process

- **Acknowledgment**: within 7 days of receiving your report
- **Assessment & updates**: maintainers verify reproducibility against `:url-ads-sdk` and provide status updates as investigation progresses
- **If accepted**: a fix is prepared privately, verified with unit tests and CI checks, and released before public advisory disclosure
- **If declined**: maintainers reply privately explaining why the report is out of scope or not reproducible

Please allow reasonable time for remediation before disclosing vulnerability details publicly.

## Out of Scope

- Vulnerabilities introduced by host apps overriding safe defaults (for example enabling `allowHttp = true` or supplying untrusted/malicious URLs)
- Vulnerabilities, outages, or tracking behavior in third-party websites, marketplaces, or TikTok's official Embed Player outside `:url-ads-sdk`
- Issues in the sample playground app (`:app`) that do not affect the `:url-ads-sdk` library unless they demonstrate an exploitable library bug
- Google Play Families policy misuse (as noted in [PRIVACY-POLICY.md](PRIVACY-POLICY.md), this SDK is not certified for serving ads to children)

There is currently no paid bug bounty program for this repository.
