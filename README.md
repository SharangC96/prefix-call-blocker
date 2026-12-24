<p align="center">
  <img src="docs/images/banner.jpg" alt="PrefixGuard — Prefix & Regex Call Blocker for Android" width="100%" />
</p>

<p align="center">
  <a href="https://github.com/SharangC96/prefix-call-blocker/releases/latest">
    <img src="https://img.shields.io/badge/Download-Release%20APK%20(~2.6%20MB)-0F4C5C?style=for-the-badge&logo=android&logoColor=white" alt="Download Release APK" />
  </a>
  <img src="https://img.shields.io/badge/Android-10%2B%20(API%2029%2B)-136F63?style=for-the-badge" alt="Android 10+" />
  <img src="https://img.shields.io/badge/Network-Zero%20%7C%20100%25%20Local-2E4057?style=for-the-badge" alt="100% Local" />
</p>

A lightweight, privacy-first Android app (Android 10+ / API 29+) that blocks incoming spam calls by **number prefix** (such as India's `1600` banking series and `140` telemarketing series) or **regular expression**, while guaranteeing that **saved contacts are never blocked**.

## App Preview

| Rules | Rule Editor & Live Tester | Blocked Log | Statistics |
| :---: | :---: | :---: | :---: |
| <img src="docs/images/rules.jpg" alt="Rules screen" width="210" /> | <img src="docs/images/rule-editor.jpg" alt="Rule Editor dialog with live tester" width="210" /> | <img src="docs/images/blocked-log.jpg" alt="Blocked Log screen" width="210" /> | <img src="docs/images/stats.jpg" alt="Statistics screen" width="210" /> |

<sub>*Conceptual UI preview mockups showcasing PrefixGuard's Material 3 screens.*</sub>

## Key Features

- **Native Call Screening (`CallScreeningService`)** — Uses `ROLE_CALL_SCREENING` so it works on Pixel and other Android 10+ devices **without** replacing your default dialer.
- **Prefix & Regex Rules** — Add simple prefixes (e.g., `1600`) or regex patterns (e.g., `^(1600|140)\d*$`) with instant syntax validation, a built-in **Test a number** preview, and a 50ms timeout guard (`TimeoutCharSequence`) to prevent ReDoS backtracking from stalling call screening.
- **Smart Number Normalization** — Handles carrier formatting variations automatically (`1600123456`, `+91 1600 123 456`, `01600123456`, `911600123456`, `00911600123456`).
- **Strict Saved-Contact Bypass** — Evaluation order guarantees:
  1. Emergency / short codes → Allow
  2. Global protection paused → Allow
  3. Manual Allowlist (exceptions) → Allow
  4. **Saved Contacts (`ContactsContract.PhoneLookup`) → Allow** *(runs before any prefix or regex rule; fails open on error)*
  5. Enabled Prefix & Regex rules → Block
- **System Overall Call Log Integration** — Reject rules respond with `disallowCall = true`, `rejectCall = true`, and `skipCallLog = false`, so blocked calls appear directly in your Pixel Phone app's Recents / call history with the **Blocked** status (no `WRITE_CALL_LOG` permission required).
- **Blocked Log & One-Tap Allowlist** — Review every blocked call alongside the exact rule/pattern that triggered it, search/filter entries, and tap **Allow this number** to whitelist false positives.
- **Stats Tab (Local Timezone)** —
  - KPI cards: **Today**, **This Week**, **This Month**, and **All Time**
  - Interactive **Day / Week / Month** bar chart (built in Jetpack Compose `Canvas`)
  - **Grouped by Rule / Prefix / Regex** counts with timeframe filter chips, percentage share bars, and preserved history for edited/deleted rules (tap any row to open its filtered Blocked Log)
- **Privacy-First & Zero Network** — No `INTERNET`, no `READ_CALL_LOG`, no `WRITE_CALL_LOG`. Optional `READ_CONTACTS` (for saved-contact protection) and optional `POST_NOTIFICATIONS` (for quiet block alerts).
- **Portable JSON Backup** — Export and import rules and allowlist entries via Android's Storage Access Framework.

## Requirements

- Android 10 (API 29) or newer (tested for Pixel 7 / modern Android)
- JDK 17+ / 21
- Android SDK Platform 35

## Build & Test

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build signed release APK (R8-shrunk, ~2.6 MB)
export KEYSTORE_FILE=/path/to/release.jks
export KEYSTORE_PASSWORD=...
export KEY_ALIAS=...
export KEY_PASSWORD=...
./gradlew assembleRelease
```

APKs are generated at:
- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release: `app/build/outputs/apk/release/app-release.apk`

### Signed Release APKs via GitHub Actions

Generate your own keystore (keep it backed up privately — never commit it to Git):

```bash
keytool -genkeypair -v -keystore prefixguard-release.jks -alias prefixguard \
  -keyalg RSA -keysize 2048 -validity 10000
base64 -w 0 prefixguard-release.jks
```

Add these 4 repository secrets under **GitHub → Settings → Secrets and variables → Actions**:
- `ANDROID_KEYSTORE_BASE64` — single-line base64 output from above
- `ANDROID_KEYSTORE_PASSWORD` — keystore password
- `ANDROID_KEY_ALIAS` — e.g., `prefixguard`
- `ANDROID_KEY_PASSWORD` — key password

Once set, every push to `main` (or manual run of **Build & Publish APK**) publishes a signed, R8-shrunk `PrefixGuard-release.apk` to the **Releases** page.

## Setup on Pixel 7

1. Download and install [**`PrefixGuard-release.apk`**](https://github.com/SharangC96/prefix-call-blocker/releases/download/latest/PrefixGuard-release.apk) from the latest GitHub Release.
2. Open **PrefixGuard** and tap **Grant Call Screening Role**.
3. Tap **Allow Contacts Access** so saved contacts are guaranteed to bypass all prefix and regex rules.
4. Tap a quick preset (`1600 Banks` / `140 Promo`) or **Add Rule** to create a custom prefix or regex rule.
5. Blocked calls will automatically appear in both **Pixel Phone → Recents** (status: **Blocked**) and PrefixGuard's **Blocked Log** & **Stats** tabs.

## Architecture

- `domain/` — Pure Kotlin business logic (`PhoneNumberNormalizer`, `SafeRegexMatcher`, `CallDecisionEngine`, `StatsCalculator`, `ContactChecker`).
- `data/` — Local Room database (`block_rules`, `allow_entries`, `blocked_call_logs`), DataStore preferences, and `BackupSerializer`.
- `service/` — `PrefixCallScreeningService` and optional `BlockedNotificationHelper`.
- `ui/` — Material 3 Jetpack Compose screens (`Rules`, `Blocked Log`, `Stats`, `Settings`) with dynamic color support.
