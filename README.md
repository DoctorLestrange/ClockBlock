<div align="center">

# ClockBlock

**A serious, minimalist, fast-launching Pomodoro focus timer for Android.**

[![Version](https://img.shields.io/badge/version-v0.1-C98A6B?style=flat-square)](CHANGELOG.md)
[![Platform](https://img.shields.io/badge/Android-7.0%2B%20(API%2024--36)-3A3A3A?style=flat-square)](#requirements)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-3A3A3A?style=flat-square)](#architecture)
[![License](https://img.shields.io/badge/License-MIT-3A3A3A?style=flat-square)](LICENSE)

</div>

---

ClockBlock is built for deep study and distraction-free work. It strips away streaks gimmicks, social feeds, ads, and accounts in favor of precision timekeeping, calm typography, reliable background execution, and clear local focus statistics.

## Highlights

- **Distraction-Free Chronograph UI** — Architectural 60-tick precision dial with zero-jitter tabular monospace numerals (`JetBrains Mono`) and Swiss-style sans typography (`Inter`). Non-essential chrome dims automatically while a session is active, and phase switching locks while running to prevent accidental taps.
- **Customizable Pomodoro Engine** — Configure focus duration (5–120 min), short breaks (1–30 min), long breaks (5–60 min), and sessions per cycle (2–8), or switch immediately between proven presets (`Classic 25/5`, `Deep 50/10`, `Sprint 15/3`).
- **Two Calming Themes** — Built specifically for long study sessions without dynamic wallpaper tinting:
  - **Dark Graphite** (`#141414` / `#1F1F1F`) — pure neutral dark charcoal with zero bluish cast.
  - **Soft Off-White** (`#F6F5F1` / `#EBE8E1`) — warm matte paper tone that avoids harsh pure-white glare.
- **Persistent Background Tracking** — Stays resident while active or paused via an Android `specialUse` foreground service with native system chronometer countdown and direct notification actions (**Pause / Resume**, **Skip**, **Reset**).
- **Drift-Free State Recovery** — Anchors active countdowns against both monotonic `elapsedRealtime` (immune to timezone/NTP shifts) and wall-clock epoch time (survives process death and device reboots), paired with a Doze-safe `AlarmManager` completion wakeup.
- **Local Focus Statistics** — Automatic Room-backed logging for Today, 7-Day total, active day streak, an interactive 7-day bar chart, all-time averages, and recent session history with one-tap Undo deletion.
- **Private & Offline by Design** — Zero network permissions, zero telemetry, zero accounts. All settings and statistics stay strictly on your device.

## Architecture

ClockBlock follows a single-process MVVM architecture with a unified process-wide `TimerController` so the UI, foreground service, and Doze alarm receiver always share one synchronized state machine:

```text
app/src/main/java/com/example/
├── ClockBlockApplication.kt         # Lightweight DI AppContainer & eager state hydration
├── MainActivity.kt                  # Edge-to-edge system bars, keep-screen-on, foreground sync
├── domain/
│   ├── TimerModels.kt               # Immutable TimerState, PomodoroSettings, stats models
│   └── TimeFormatting.kt            # API-24-safe countdown ceiling math, 7-day buckets, streaks
├── data/
│   ├── db/                          # Room database (FocusSessionEntity, FocusSessionDao)
│   ├── prefs/                       # Atomic DataStore Preferences with corruption self-healing
│   └── repository/                  # FocusSessionRepository with midnight-safe clock refresh
├── service/
│   ├── TimerController.kt           # Mutex-guarded state machine & dual-clock anchor math
│   ├── TimerForegroundService.kt    # Play-compliant specialUse FGS with live controls
│   ├── TimerNotificationHelper.kt   # Chronometer ongoing notification & single-chime alerts
│   └── TimerAlarmReceiver.kt        # Doze-safe completion fallback BroadcastReceiver
└── ui/
    ├── ClockBlockApp.kt             # Adaptive NavigationBar / NavigationRail shell & Undo snackbar
    ├── ClockBlockViewModel.kt       # Lifecycle-safe StateFlow facade
    ├── components/ChronographRing.kt# Custom Canvas dial with 60-tick bezel & smooth sweep arc
    ├── screens/                     # TimerScreen, StatisticsScreen, SettingsScreen
    └── theme/                       # Dark Graphite & Soft Off-White themes + bundled fonts
```

## Permissions

ClockBlock requests only the minimum permissions required for reliable background timing:

| Permission | Purpose |
| :--- | :--- |
| `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_SPECIAL_USE` | Keeps active and paused focus sessions resident in memory with a live countdown notification (Android 14–16 compliant). |
| `POST_NOTIFICATIONS` *(runtime, Android 13+)* | Displays the live countdown notification and phase completion alerts. Optional — the timer works even if denied. |
| `VIBRATE` | Provides optional tactile completion alerts when enabled in Settings. |

No `INTERNET`, location, storage, or exact-alarm permissions are requested.

## Requirements

- **Android**: 7.0 Nougat (API 24) or higher (`targetSdk = 36`, `compileSdk = 36.1`)
- **Build Toolchain**: JDK 21, Gradle 9.3.1, Android Gradle Plugin 9.1.1

## Building Locally

1. Clone the repository:
   ```bash
   git clone https://github.com/<your-username>/ClockBlock.git
   cd ClockBlock
   ```

2. Decode the debug keystore (required by `debugConfig` in `app/build.gradle.kts`):
   ```bash
   base64 -d debug.keystore.base64 > debug.keystore
   ```

3. Build, test, and lint with Gradle 9.3.1:
   ```bash
   gradle :app:testDebugUnitTest
   gradle :app:lintDebug
   gradle :app:assembleDebug
   ```

The debug APK is output to `app/build/outputs/apk/debug/app-debug.apk`.

## Publishing Releases on GitHub (`v0.1`)

ClockBlock includes two ready-to-run GitHub Actions workflows:

- **Android CI (`.github/workflows/ci.yml`)** — Runs unit tests, Android Lint, and builds a Debug APK on every push and pull request.
- **Release APK (`.github/workflows/release.yml`)** — Runs the unit test gate, builds a signed Release APK (`ClockBlock-<tag>.apk`) and Android App Bundle (`ClockBlock-<tag>.aab`), computes `SHA256SUMS.txt`, and publishes a GitHub Release.

### Option 1: Trigger `v0.1` via Git Tag
```bash
git tag -a v0.1 -m "Release v0.1"
git push origin v0.1
```

### Option 2: Trigger `v0.1` from the GitHub Actions UI
1. Go to **Actions → Release APK → Run workflow**.
2. Keep the default tag **`v0.1`** and click **Run workflow**.
3. The workflow automatically creates tag `v0.1`, builds `ClockBlock-v0.1.apk`, `ClockBlock-v0.1.aab`, and `SHA256SUMS.txt`, and publishes them under **Releases**.

### Configuring Permanent Release Signing Secrets (Recommended)

For upgrade-compatible APKs across future releases and Google Play distribution, generate an upload keystore with alias `upload` and add three repository secrets under **Settings → Secrets and variables → Actions**:

```bash
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -storetype PKCS12 \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias upload
base64 -w 0 my-upload-key.jks
```

| Secret Name | Value |
| :--- | :--- |
| `RELEASE_KEYSTORE_BASE64` | Base64-encoded contents of `my-upload-key.jks` |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password for alias `upload` |

> If these secrets are not yet configured when you run `v0.1`, the workflow falls back to an ephemeral signing key so your first release still builds and publishes cleanly, with a reminder in the release notes.

## Contributing

Contributions that keep ClockBlock fast, reliable, and distraction-free are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.

## License

ClockBlock is released under the [MIT License](LICENSE).
