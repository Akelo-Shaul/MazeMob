# MazeMob — AdMob Integration & Setup Guide

> Complete reference for the interstitial ad integration, privacy consent (UMP), AdMob console setup, Play Console requirements, and testing.  
> **Branch:** `ads-feature`  
> **Last updated:** July 6, 2026

---

## Table of Contents

1. [Overview](#1-overview)
2. [Production & Test Ad IDs](#2-production--test-ad-ids)
3. [Code Architecture](#3-code-architecture)
4. [Build Configuration](#4-build-configuration)
5. [Ad Trigger Behaviour](#5-ad-trigger-behaviour)
6. [Privacy & Consent (UMP)](#6-privacy--consent-ump)
7. [AdMob Console Setup](#7-admob-console-setup)
8. [Play Console Setup](#8-play-console-setup)
9. [Closed Testing Notes](#9-closed-testing-notes)
10. [Testing Guide](#10-testing-guide)
11. [Troubleshooting](#11-troubleshooting)
12. [Policy & Compliance Checklist](#12-policy--compliance-checklist)
13. [Files Changed Summary](#13-files-changed-summary)

---

## 1. Overview

### What was integrated

| Item | Choice |
|------|--------|
| Ad network | **Google AdMob** |
| Ad format | **Interstitial** (full-screen video/image) |
| Trigger | **Every level completion** — when user taps **Next →** in `WinDialog` |
| Frequency cap | **None** — one ad attempt between every level (Classic and Adventure) |
| Fail behaviour | If ad not loaded → proceed to next level immediately (never block gameplay) |
| Privacy SDK | **Google User Messaging Platform (UMP)** for GDPR + US state regulations |

### User flow

```
App launch
  → UMP consent (if required for user's region)
  → MobileAds.initialize()
  → Preload interstitial in background

Player solves maze
  → WinDialog appears
  → User taps "Next →"
      → If ad cached: show full-screen interstitial
      → On dismiss (or if not loaded): navigate to next level/maze
```

### Package name

All systems must use the same package name:

```
com.shaulakelo.mazemob
```

---

## 2. Production & Test Ad IDs

### Production IDs (release builds)

Used when building a **signed release AAB/APK** for Play Console (closed testing or production).

| Purpose | ID |
|---------|-----|
| **App ID** (AndroidManifest) | `ca-app-pub-5747363774831713~5130602397` |
| **Interstitial ad unit** | `ca-app-pub-5747363774831713/4735850721` |

Created in AdMob on **July 6, 2026** for app **MazeMob (Android)**.

### Google test IDs (debug builds)

Used automatically when running from **Android Studio** (default debug variant). Safe to click — always return labeled test ads.

| Purpose | Test ID |
|---------|---------|
| **App ID** | `ca-app-pub-3940256099942544~3347511713` |
| **Interstitial** | `ca-app-pub-3940256099942544/1033173712` |

Official Google sample IDs: [AdMob test ads](https://developers.google.com/admob/android/test-ads)

### How build type selects IDs

| Build variant | How to run | Ad IDs used |
|---------------|------------|-------------|
| **debug** | Android Studio **Run** button | Google test IDs |
| **release** | Generate Signed Bundle/APK | Your real production IDs |

Configured in `app/build.gradle.kts` via `manifestPlaceholders` (App ID) and `buildConfigField` (interstitial unit ID).

### Where IDs are referenced in code

| File | Role |
|------|------|
| `app/build.gradle.kts` | Defines IDs per `debug` / `release` build type |
| `app/src/main/AndroidManifest.xml` | `${admobAppId}` meta-data placeholder |
| `ads/InterstitialAdManager.kt` | Reads `BuildConfig.INTERSTITIAL_AD_UNIT_ID` at runtime |

---

## 3. Code Architecture

### New files

```
app/src/main/java/com/shaulakelo/mazemob/ads/
├── ConsentManager.kt        — UMP consent on launch + privacy options entry point
└── InterstitialAdManager.kt — Preload, show, reload interstitial ads
```

### ConsentManager.kt

Handles all Google User Messaging Platform (UMP) interactions.

| Method | Purpose |
|--------|---------|
| `gatherConsent(activity, onComplete)` | Called at app launch. Requests consent info update; shows GDPR/US initial consent form if required |
| `isPrivacyOptionsRequired(context)` | Returns `true` when UMP requires an in-app privacy options entry point (GDPR "Manage options" or US states message) |
| `showPrivacyOptionsForm(activity, onDismiss)` | Opens the privacy options form from Settings → **Privacy choices** |

Consent form **content** (text, buttons, targeting) is configured in **AdMob → Privacy & messaging**, not in code.

### InterstitialAdManager.kt

| Method | Purpose |
|--------|---------|
| `loadAd()` | Preloads one interstitial in the background. Skips if already loading or cached |
| `showIfReady(activity, onComplete)` | Shows cached ad if available; calls `onComplete` after dismiss or immediately if not ready |

**Reload behaviour:** After every show, dismiss, or show failure, `loadAd()` is called again to cache the next ad.

**Fail-open:** If no ad is cached when the user taps Next, `onComplete()` runs immediately so gameplay is never blocked.

### MainActivity.kt — initialization order

```kotlin
1. interstitialAdManager = InterstitialAdManager(applicationContext)
2. setContent { MazeApp(interstitialAdManager) }   // UI renders immediately
3. ConsentManager.gatherConsent(this) {
       MobileAds.initialize(this) {
           interstitialAdManager.loadAd()           // Preload first ad
       }
   }
```

Consent runs after UI is shown so the app does not block on a blank screen.

### Screens.kt — ad trigger & settings

**Ad trigger** — `GameScreen` → `WinDialog` → **Next →** button:

```kotlin
onNext = {
    val proceed = { vm.resetSolvedFlag(); onNext() }
    if (activity != null) {
        adManager.showIfReady(activity, proceed)
    } else {
        proceed()
    }
}
```

Applies to both **Classic** (random maze loop) and **Adventure** (next level navigation).

**Not triggered on:** Retry, Home, level select, or app launch.

**Settings dialog** — `SettingsDialog` composable:
- Opened from settings icon on **HomeScreen** and **GameScreen** HUD
- Shows **Privacy choices** button when `ConsentManager.isPrivacyOptionsRequired()` is true
- Required for US state regulations privacy options entry point and GDPR "Manage options"
- Home screen settings icon aligned to **top-right** (was incorrectly centered before this change)

---

## 4. Build Configuration

### Dependencies (`gradle/libs.versions.toml`)

| Library | Version | Purpose |
|---------|---------|---------|
| `com.google.android.gms:play-services-ads` | 24.4.0 | AdMob Mobile Ads SDK |
| `com.google.android.ump:user-messaging-platform` | 3.2.0 | UMP consent SDK |

### AndroidManifest.xml

Inside `<application>`:

```xml
<meta-data
    android:name="com.google.android.gms.ads.APPLICATION_ID"
    android:value="${admobAppId}" />
```

The AdMob SDK merges `INTERNET` and `ACCESS_NETWORK_STATE` automatically. For Android 13+, the SDK declares `com.google.android.gms.permission.AD_ID` for the advertising ID.

### build.gradle.kts highlights

- `buildFeatures { buildConfig = true }` — enables `BuildConfig.INTERSTITIAL_AD_UNIT_ID`
- `debug` build type → Google test IDs
- `release` build type → production IDs

---

## 5. Ad Trigger Behaviour

### Classic mode

Route: `classic_game` → solve maze → WinDialog → **Next →** → ad (if ready) → new random maze on same screen.

### Adventure mode

Route: `adventure_game/{level}` → solve maze → WinDialog → **Next →** → ad (if ready) → navigate to `adventure_game/{level+1}` (or Home after level 20).

### Timing

Interstitials are **preloaded** after SDK initialization. Because ads take time to download, the first ad after a cold start may not be ready — in that case the level advances without delay and the next ad loads in the background.

---

## 6. Privacy & Consent (UMP)

### What UMP handles

| Regulation | AdMob message type | When shown |
|------------|-------------------|------------|
| GDPR (EEA, UK, Switzerland) | European regulations message | First launch; when consent expires |
| US state laws (e.g. CCPA) | US states message | First launch in targeted states; opt-out via Settings |

### In-app entry points

| Entry point | Location | Purpose |
|-------------|----------|---------|
| Initial consent form | Auto on launch via `ConsentManager.gatherConsent()` | First-time consent / opt-out |
| Privacy choices | Settings → **Privacy choices** | Re-open privacy options (required for US states + GDPR manage options) |

The **Privacy choices** button is only visible when UMP reports `PrivacyOptionsRequirementStatus.REQUIRED` for the user's region.

### Privacy policy

`PRIVACY_POLICY.md` was updated to mention:
- Interstitial ads between levels
- UMP consent for EEA/UK users
- Link to [Google ad settings](https://adssettings.google.com/) for personalization opt-out

The hosted privacy policy URL (Play Console) must match what is entered in AdMob consent messages.

---

## 7. AdMob Console Setup

### Registering the app (closed testing)

If the app is in **closed testing**, AdMob's "search Google Play" will **not find it** (no public listing). Instead:

1. AdMob → **Apps** → **Add app**
2. Select **Android**
3. Choose **No** (not listed on Google Play yet) / manual entry
4. Enter app name **MazeMob** and package `com.shaulakelo.mazemob`
5. Create an **Interstitial** ad unit

App status **"Requires review"** is normal for closed testing — ads can still load.

### Link Play Store (after production)

Once the app has a **public** Play Store listing:
- AdMob → MazeMob → **App settings** → link to Google Play listing
- Improves reporting and store association

### European regulations (GDPR) message

**AdMob → Privacy & messaging → European regulations → Create message**

| Setting | Recommended value |
|---------|-------------------|
| Apps | MazeMob |
| Privacy policy URL | Your public Play Console privacy policy URL |
| Default language | English (en) |
| Consent | **On** |
| Manage options | **On** |
| Do not consent | **On** (required for good GDPR UX) |
| Targeting | **Countries subject to GDPR (EEA, UK, and Switzerland)** |
| Action | **Publish** (not just Save draft) |

The preview shows `%%APP_NAME%%` — AdMob replaces this with **MazeMob** when live.

### US states message

**AdMob → Privacy & messaging → US states → Create message**

| Setting | Recommended value |
|---------|-------------------|
| Apps | MazeMob |
| Privacy policy URL | Same public URL as GDPR message |
| Opt out | **On** |
| Targeting | US states (default) |
| Action | **Publish** |

**Entry point requirement:** AdMob shows "You need to implement a privacy options entry point in your app." This is satisfied by **Settings → Privacy choices** in the app code.

The publish dialog says "add the UMP SDK" — this is already done in `ads-feature`.

### Test devices (for release builds)

When testing with **real** ad unit IDs:

1. Run a release build and check Logcat for:
   ```
   Use RequestConfiguration.Builder().setTestDeviceIds(listOf("DEVICE_HASH"))
   ```
2. AdMob → **Settings** → **Test devices** → **Add test device** → paste the hash

Never click your own production ads without registering as a test device.

---

## 8. Play Console Setup

Required before serving ads to real users (completed for MazeMob):

| Item | Location | Value |
|------|----------|-------|
| Privacy policy URL | App content → Privacy policy | Public HTTPS URL hosting your policy |
| Ads declaration | App content → Ads | **Yes, contains ads** |
| Data safety | App content → Data safety | Declare AdMob data (Advertising ID, app interactions, etc.) |
| Target audience | App content → Target audience | Not primarily children under 13 |

### Data safety — typical AdMob declarations

| Data type | Collected | Shared | Purpose |
|-----------|-----------|--------|---------|
| Device or other IDs (Advertising ID) | Yes | Yes (Google) | Advertising |
| App interactions | Yes | Yes | Analytics / advertising |
| Crash logs / diagnostics | Sometimes | Yes | Analytics |

Mark data as encrypted in transit. Align declarations with `PRIVACY_POLICY.md`.

---

## 9. Closed Testing Notes

MazeMob is on **closed testing** (not yet in production). Implications:

| Topic | Closed testing behaviour |
|-------|--------------------------|
| AdMob Play Store search | App not found — register manually in AdMob |
| Ad serving | Works with real IDs in release builds |
| "Requires review" status | Normal — does not block integration |
| Production access | Requires 12 testers for 14 days before applying for production |
| Linking AdMob ↔ Play | Can be done after public production listing |

---

## 10. Testing Guide

### Debug build (Android Studio Run) — test ads

1. Run app with default **debug** variant
2. Dismiss consent form if shown (EU/US VPN users)
3. Play Classic or Adventure
4. Solve maze → tap **Next →**
5. Expect a labeled **test interstitial** ad

Test ads use Google's sample IDs — safe to click.

### Release build — real ads

1. **Build** → **Generate Signed Bundle / APK** → **release**
2. Upload AAB to Play Console closed testing track
3. Install as tester from Play Store
4. Register device as AdMob test device before clicking ads
5. Complete maze → **Next →** → real interstitial

New ad units may take up to **1 hour** before fill stabilizes.

### Testing GDPR consent form (outside EU)

- Use a VPN to an EU country, **or**
- Use [UMP debug geography](https://developers.google.com/admob/android/privacy/debug) in a debug build

### Testing US opt-out form

- Use a VPN to the US, **or**
- UMP debug geography set to US

### Testing Privacy choices in Settings

1. Launch app in a region where UMP requires entry point (or use debug geography)
2. Tap settings icon (home or in-game)
3. Tap **Privacy choices**
4. UMP privacy options form should appear

---

## 11. Troubleshooting

| Symptom | Likely cause | Fix |
|---------|--------------|-----|
| No ad on Next | Ad still loading | Wait a few seconds after launch; try again |
| No ad, level still advances | Fail-open behaviour (ad not cached) | Check Logcat for `Ads` / `AdMob` errors |
| Consent form on every launch (debug) | UMP debug mode or cleared app data | Normal in debug; reset consent via UMP debug tools |
| "Requires review" in AdMob | Closed testing / new app | Expected; ads can still load |
| AdMob can't find app on Play | Closed testing (not public) | Register app manually in AdMob |
| Real ads not filling | New ad unit (< 1 hour) or low tester traffic | Wait; check AdMob dashboard |
| Privacy choices not in Settings | User region doesn't require entry point | Test with VPN or UMP debug geography |
| Emulator issues | No Google Play services | Use emulator with Google Play or a physical device |

### Logcat filters

```
Ads
AdMob
UMP
```

---

## 12. Policy & Compliance Checklist

### Before shipping to testers

- [x] AdMob app registered (MazeMob)
- [x] Interstitial ad unit created
- [x] UMP SDK integrated
- [x] Privacy options entry point in Settings
- [x] Play Console privacy policy URL live
- [x] Play Console ads declaration (contains ads)
- [x] Play Console data safety updated
- [ ] European regulations message **published** in AdMob
- [ ] US states message **published** in AdMob (if targeting US)
- [ ] Bump `versionCode` before uploading new AAB

### Ongoing rules

- Never click your own production ads (use test IDs or register test device)
- Do not incentivize ad clicks
- Do not show ads mid-gameplay — only on WinDialog **Next** (natural break point)
- Monitor AdMob **Policy center** after launch

---

## 13. Files Changed Summary

| File | Change |
|------|--------|
| `gradle/libs.versions.toml` | Added `play-services-ads` and `user-messaging-platform` versions |
| `app/build.gradle.kts` | Ad dependencies, `buildConfig`, debug/release ad IDs |
| `app/src/main/AndroidManifest.xml` | AdMob App ID meta-data |
| `ads/ConsentManager.kt` | **New** — UMP consent + privacy options |
| `ads/InterstitialAdManager.kt` | **New** — interstitial preload/show/reload |
| `MainActivity.kt` | Consent → SDK init → preload; pass manager to `MazeApp` |
| `Screens.kt` | Ad trigger on WinDialog Next; `SettingsDialog` with Privacy choices; home settings icon fix |
| `PRIVACY_POLICY.md` | Interstitials, UMP consent, ad settings link |
| `ADMOB_SETUP.md` | This guide |
| `DOCUMENTATION.md` | Architecture section for ads |
| `CHANGELOG.md` | Session entry for ads feature |

---

## References

- [AdMob Android quick start](https://developers.google.com/admob/android/quick-start)
- [AdMob test ads](https://developers.google.com/admob/android/test-ads)
- [UMP SDK setup](https://developers.google.com/admob/android/privacy)
- [UMP debug settings](https://developers.google.com/admob/android/privacy/debug)
- [Create European regulations message](https://support.google.com/admob/answer/10113207)
- [Privacy & messaging overview](https://support.google.com/admob/answer/10107561)
