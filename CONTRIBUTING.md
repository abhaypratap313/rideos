# Contributing

Open an issue to describe a bug or proposal, then send a focused pull request. Include screenshots or a short video for UI changes, using synthetic data and removing private information.

Run `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` with JDK 17 and Android SDK 35. Keep the dashboard lightweight: avoid network work on the main thread, stop animations when hidden, retain large accessible touch targets and respect Android animation preferences.

Power and recording changes need tests for missing/stale GPS, reconnects, manual standby, interrupted recording and data preservation. Test device interactions while parked. Never commit generated APKs, signing keys, local SDK paths, credentials or real ride tracks. Dependencies and imported artwork need source and licence notices.

By submitting a contribution, you agree it may be distributed under this project's MIT licence, while separately licensed third-party material retains its notices.
