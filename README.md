<div align="center">

# Tally

**A calm, offline-first Android spend tracker built around one question: *"How much have I spent?"***

[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%E2%80%9336)-196B40?style=flat-square&logo=android&logoColor=white)](https://github.com/revi97/tally)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-55534E?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-1E1E1C?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Storage](https://img.shields.io/badge/Storage-Room%20SQLite%202.7.2-34495E?style=flat-square&logo=sqlite&logoColor=white)](https://developer.android.com/training/data-storage/room)
[![License](https://img.shields.io/badge/License-MIT-55534E?style=flat-square)](LICENSE)
[![Android CI](https://github.com/revi97/tally/actions/workflows/android-ci.yml/badge.svg)](https://github.com/revi97/tally/actions/workflows/android-ci.yml)
[![Download APK](https://img.shields.io/badge/Download-Signed%20Universal%20APK-196B40?style=flat-square)](https://github.com/revi97/tally/releases/latest)

No bank logins, no ads, no accounts, and no visual noise. Log a spend in seconds, see your month at a glance, and keep everything locally on your phone.

</div>

---

## Screenshots

<table>
  <tr>
    <td align="center">
      <img src="docs/screenshots/02-home-dark.png" width="210" alt="Home Dark Mode" /><br/>
      <sub><b>Home (Dark)</b></sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/03-home-light.png" width="210" alt="Home Light Mode" /><br/>
      <sub><b>Home (Light)</b></sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/04-add-spend.png" width="210" alt="Add Spend" /><br/>
      <sub><b>Add Spend</b></sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/01-welcome.png" width="210" alt="Onboarding" /><br/>
      <sub><b>First-Launch Setup</b></sub>
    </td>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/screenshots/05-history.png" width="210" alt="History" /><br/>
      <sub><b>History &amp; Filters</b></sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/06-spend-graph.png" width="210" alt="Spend Graph" /><br/>
      <sub><b>Spend Graph</b></sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/07-settings.png" width="210" alt="Settings" /><br/>
      <sub><b>Settings</b></sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/08-auto-capture.png" width="210" alt="Offline Auto-Capture" /><br/>
      <sub><b>Auto-Capture Drafts</b></sub>
    </td>
  </tr>
</table>

<p align="center"><sub>Screenshots captured directly from Tally running on Pixel 8 (API 37).</sub></p>

---

## Features

- **One-Glance Home, Smart Pace & Widget**
  - Shows **Spent this month**, **Today**, and **Balance · Added** (when you add funds via **+ Add money**), plus a persistent Light / Dark mode toggle.
  - **Smart Pace Guardrail:** Displays daily burn pace, month-end projected spend, consecutive zero-spend days, and an optional monthly cap guardrail (tap the pace pill on Home or set it in Settings).
  - Includes a monochrome Home Screen widget displaying monthly spend, today's total, cap guardrail pace, and a direct **+ Spend** shortcut.
- **Fast Logging Under 5 Seconds**
  - Custom numeric keypad with decimal `.` support and long-press clear.
  - Quick payment chips (**UPI**, **Cash**, **Debit card**, **Credit card**), optional **Paid for** note, and a 5-second **Undo** bar after saving.
- **Opt-In Offline Auto-Capture**
  - Optional Android Notification Access reader that parses incoming UPI, bank SMS, and card payment alerts **100% locally on-device** (zero network upload).
  - Deduplicates repeated alerts and stages pending drafts directly on **Home** for 1-tap **Confirm**, **Edit** (opens pre-filled entry without altering your adding currency), or **Dismiss** (plus **All (N)** batch drawer when multiple wait).
- **Two Clear Currencies**
  - **Local currency (Home)**: Used for Home totals, History, Spend graph, and the Home Screen widget. Changing it never modifies previously saved entries.
  - **Adding currency**: Used strictly on **Add spend** and **Add money** with a quick top-bar switcher and live converted preview before saving.
  - **Live FX Cache**: Checks rates on app launch and stores them locally in SQLite for offline conversions.
- **History, Symbol Filters & Spend Graph**
  - Search by note, payment method, or currency.
  - Symbol-only controls for **Date filter** (`All dates`, `Today`, `Yesterday`, `Last 7 days`, `This month`, `Last 30 days`, or custom calendar range picker), **Payment filter**, and **Sort** (`Newest`, `Oldest`, `Highest amount`, `Lowest amount`).
  - Interactive 14-day and 6-month **Spend graph** line chart.
- **Excel-Ready CSV Export & Import**
  - One-tap **Export** directly to `Documents/Tally/tally-spends-YYYY-MM-DD.csv` containing both local and entry currencies alongside exchange rate, payment type, and **Paid for** note.
  - **Share** via Android's share sheet, or **Import** from Tally and legacy/Excel CSV files with automatic duplicate protection.
- **Quiet Reminders, Local Security & Opt-In Updates**
  - Configurable **Daily check-in** reminder (`WorkManager` + `AlarmManager`) with automatic recovery when Android notification permissions or channels are re-enabled.
  - Optional 4-digit PIN lock (salted SHA-256) and Android biometric fingerprint unlock.
  - Optional **App updates** checker in Settings (`Check on open` daily toggle + release notes & direct GitHub APK link).
- **Minimal First-Launch Walkthrough**
  - 3-step onboarding with **Skip**, initial currency selection, and runtime notification permission prompt.

---

## Install

Download the signed universal APK (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`) from the [**Latest GitHub Release**](https://github.com/revi97/tally/releases/latest) and install it on Android 8.0 (API 26) or newer.

---

## Tech Stack & Project Structure

| Layer | Implementation |
| --- | --- |
| **UI** | Kotlin (`2.2.10`), Jetpack Compose (BOM `2025.02.00`), Material 3 |
| **Database** | Room SQLite (`2.7.2`, schema v6 with migrations `1→2→3→4→5→6` & indexed queries) |
| **Background & Alerts** | `WorkManager` (`2.10.0`) + `AlarmManager` + `NotificationListenerService` + `NotificationCompat` |
| **Security** | Salted SHA-256 PIN verification + Android `BiometricPrompt` (`1.1.0`) |
| **Testing** | JUnit 4, Kotlin Coroutines Test, Robolectric (`4.18.1`), Compose UI Test (`67` tests) |

```text
app/src/main/java/com/rev/onenumber/
├── MainActivity.kt                  # App root, lifecycle FX/update refresh, lock & onboarding routing
├── OneNumberApp.kt                  # Lazy DB, repositories, FX/update services, widget refresh hooks
├── capture/
│   ├── PaymentNotificationParser.kt # Offline UPI/SMS/card alert parser + SHA-256 dedup key
│   ├── PaymentNotificationListenerService.kt # Opt-in local NotificationListenerService
│   └── NotificationAccessHelper.kt  # Android Notification Access check & settings launcher
├── data/
│   ├── SpendDatabase.kt             # Room v6 database and migrations 1..6
│   ├── SpendDao.kt / SpendEntity.kt # Indexed spend & add-money persistence + snapshots
│   ├── CapturedDraftEntity.kt       # Staged auto-capture drafts + deduplication index
│   ├── CapturedDraftRepository.kt   # Confirm-to-ledger, dismiss, and 30-day pruning
│   ├── SettingsRepository.kt        # Distinct settings flows persisted in SQLite
│   ├── ExchangeRateService.kt       # Live USD FX fetcher with cached offline fallback
│   └── AppUpdateService.kt          # Opt-in GitHub Releases version checker & APK asset parser
├── ui/
│   ├── home/HomeScreen.kt           # Monthly view, Smart Pace pill, captured draft card & sheet
│   ├── add/AddSpendScreen.kt        # Decimal keypad, currency pill, prefill edit & Paid for
│   ├── history/HistoryScreen.kt     # Grouped list, symbol filters, custom range, line graph
│   ├── settings/SettingsScreen.kt   # Reminders, Auto-capture, Currencies, Smart pace, CSV, Lock, Updates
│   ├── components/                  # Reusable CurrencyPickerSheet & MonthlyCapDialog
│   ├── welcome/WelcomeScreen.kt     # Minimal 3-step onboarding with Skip
│   ├── lock/LockScreen.kt           # PIN keypad & biometric prompt
│   └── theme/Theme.kt               # Calm Material 3 light & dark color schemes
├── reminder/                        # Daily check-in scheduling, boot/alarm receivers, channel checks
├── widget/                          # RemoteViews monochrome Home Screen widget + cap pace guardrail
└── util/                            # SmartPaceCalculator, HttpJsonClient, CSV export/import, FX, charts
```

---

## Build From Source

### Prerequisites
- Android Studio / JDK 17+ and Android SDK (`compileSdk = 36`, `minSdk = 26`).

### Run Unit & Compose UI Tests
```bash
./gradlew clean testDebugUnitTest
```

### Build Signed Release APK / AAB
Copy `keystore.properties.example` to `keystore.properties` and fill in your signing keystore details (already ignored by `.gitignore`):
```bash
cp keystore.properties.example keystore.properties
./gradlew lintRelease assembleRelease bundleRelease
```

---

<div align="center">

*Made by a person with ADHD.*

</div>
