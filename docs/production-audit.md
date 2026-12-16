# SyncWave production audit — 16 December 2026

## What was reviewed
Repository tree and representative Flutter/Dart UI, native Kotlin capture, iOS/Web/Desktop configurations, FastAPI routes, signaling/auth, tests, signing workflows and current releases. The project is Flutter, not React Native.

## Critical and high-priority findings
- Release workflow previously allowed debug-signed APK publication when signing secrets were absent. Updated GitHub Actions now requires all four JKS secrets, and verifies APK/AAB certificates.
- Version mismatch: pubspec 1.1.5+5 and displayed fallback 1.1.4+4. Target is Android version 1.1.0+10; display the installed version dynamically.
- Renaming Android and Apple bundle IDs from io.github.opencodequark.syncwave to org.opencodequark.syncwave makes new application identities; these do not update the old installed app or existing store listing.
- The native microphone-only capture path existed but the Flutter host screen disabled it; enabled a separate microphone source and added a regression test.
- No direct music file/HTTPS stream player existed; added an Android player, while retaining the existing browser-based LAN/WAN broadcast.
- FastAPI accepted default PIN hashing secret in production; production now fails fast without a strong secret, required host PIN and explicit allowed origins.
- The app had a light-only theme and an ungrounded always-ready LAN label; now follows system light/dark mode and uses neutral wording.
- Flutter 3.50 deprecated in-framework Material imports. Legacy third-party widgets can break when mixed with material_ui; a narrow analyzer exemption is temporary pending coordinated library migration and real-device testing.

## Limitations and next release gates
- The new Android music player is Activity-based, not a full MediaSessionService with lock-screen controls and guaranteed background survival.
- LAN/WAN browser streaming is not the Google Cast SDK / Chromecast receiver protocol; do not claim native Chromecast support.
- Protected media cannot necessarily be captured. Capturing locally played music through Android's MediaProjection must be validated on a real Android 10+ device.
- Microphone and system capture are mutually exclusive; no mixed-source/echo-cancelled pipeline exists yet.
- iOS host and native listener support are incomplete; browser listeners are the existing supported model.
- WAN room and websocket state are process-local. Multi-worker deployment requires shared coordination and state.
- Required merge gate: latest dev SHA must pass Dart formatting, analysis, Flutter tests, backend ruff+pytest, Android build, JKS signature verification and APK version/package assertions.
- Required manual QA: icon, microphone and projection prompts, direct music/HTTPS URL, LAN/WAN listener and PIN, audio continuity, background behavior, display themes and Google Play Console acceptance.

All code changes go to dev; main stays untouched until the owner reviews and merges.

- Updated obsolete phosphor_flutter 2.x to Dart 3-compatible phosphoricons_flutter; newer Flutter marks IconData final and the legacy package fails at runtime compilation.

- Flutter 3.50 requires AGP 9.1.1+, Gradle 9.3.1+, and KGP 2.4.10+ when applied. Upgraded to AGP 9.3.1, Gradle 9.5.0 and KGP 2.4.20 using legacy Kotlin/DSL compatibility flags until plugins migrate.
