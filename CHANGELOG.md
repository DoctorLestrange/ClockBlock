# Changelog

All notable changes to **ClockBlock** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.1] - 2026-11-29

### Added
- Minimalist, distraction-free Pomodoro chronograph timer with tabular monospace numerals (`JetBrains Mono`) and Swiss-style UI typography (`Inter`).
- Customizable Pomodoro intervals (focus 5–120 min, short break 1–30 min, long break 5–60 min, 2–8 sessions per cycle) plus quick presets (`Classic 25/5`, `Deep 50/10`, `Sprint 15/3`).
- Persistent background timer engine using an Android `specialUse` foreground service with live system chronometer notification controls (Pause, Resume, Skip, Reset), atomic DataStore state persistence, monotonic/wall-clock dual anchoring, and Doze-safe `AlarmManager` completion wakeup.
- Local Room-backed focus statistics: Today, 7-Day total, active day streak, interactive 7-day bar chart, all-time averages, and recent session history with Undo deletion.
- Two distraction-free themes with instant switching and dynamic system bar styling:
  - **Dark Graphite** — neutral dark charcoal grey with zero bluish tint.
  - **Soft Off-White** — warm paper off-white engineered to minimize glare.
- Session flow options: auto-start breaks, auto-start focus, keep screen awake while running, completion chime, and tactile haptic feedback.
- Adaptive layouts supporting compact phones (`NavigationBar`), landscape viewports, and medium/expanded tablets & foldables (`NavigationRail`).
- Custom adaptive launcher icon with Android 13+ monochrome themed icon support.
- GitHub Actions CI (`ci.yml`) and automated Release APK/AAB publishing workflow (`release.yml`).
