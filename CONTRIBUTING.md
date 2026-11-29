# Contributing to ClockBlock

Thank you for your interest in contributing to **ClockBlock**. The project prioritizes speed, reliability, battery efficiency, and a calm, distraction-free interface.

## Guiding Principles

- **Minimalism first** — Avoid feature bloat, gamification, decorative clutter, or unnecessary permissions.
- **Proven reliability** — Prefer standard Android APIs that behave predictably across API 24–36, Doze mode, and process death.
- **Theme integrity** — Respect both built-in palettes: pure neutral **Dark Graphite** (zero bluish tint) and warm **Soft Off-White**. Use semantic `MaterialTheme.colorScheme` tokens rather than hardcoded colors in composables.
- **Accessibility** — Keep interactive touch targets at least `48.dp` and provide meaningful `contentDescription` labels.

## Local Development Setup

1. Install **JDK 21**, **Gradle 9.3.1**, and the **Android SDK** (API 36).
2. Decode the debug keystore in the repository root:
   ```bash
   base64 -d debug.keystore.base64 > debug.keystore
   ```
3. Verify your environment before making changes:
   ```bash
   gradle :app:testDebugUnitTest
   gradle :app:lintDebug
   gradle :app:assembleDebug
   ```

## Submitting a Pull Request

1. Fork the repository and create a descriptive branch (`fix/timer-midnight-rollover`, `feat/keyboard-shortcuts`).
2. Keep changes focused and well-tested; add or update unit tests in `app/src/test/java/com/example/` for domain or state-machine changes.
3. Ensure `gradle :app:testDebugUnitTest` and `gradle :app:lintDebug` pass with zero errors.
4. Open a Pull Request using the repository PR template and describe the problem and verification steps clearly.
