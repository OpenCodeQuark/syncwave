# SyncWave Android release operations

## Signing secrets

Set these as organization-level GitHub Actions secrets accessible to the
`OpenCodeQuark/syncwave` repository (or add repository-level secrets with
identical names if required):

- `ANDROID_KEYSTORE_BASE64`: the same Base64-encoded release JKS used locally.
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

The JKS and credentials must never be committed. Base64 is encoding,
**not encryption**. Organization settings → Secrets and variables → Actions.
Use the same JKS for local and CI builds, and verify the upload certificate
against the Google Play Console upload certificate before the first upload.

To generate and check the encoding on Linux (without printing it):

```sh
base64 -w0 /secure/path/release-key.jks > /secure/path/release-key.jks.base64
base64 --decode /secure/path/release-key.jks.base64 | cmp - /secure/path/release-key.jks
```

## Branch policy

- Work and test on `dev`; CI runs Flutter and Python checks.
- Signed Android verification on `dev` generates an APK and an AAB as Actions artifacts.
- Merge `dev` to `main` after checks and device smoke testing; only a main push
  publishes a new release under `android-v1.1.0-b10`.
- The original GitHub `v1.1.0` release exists, so the build-specific tag avoids
  overwriting it. Reusing the same tag is blocked; bump build/version next time.
- Each Android Play update requires a strictly higher versionCode and the same
  registered application ID/upload certificate. Renaming the package to
  `org.opencodequark.syncwave` creates a **new Android app identity**.

## Local signing

Keep your JKS outside this repository. Copy `apps/android/key.properties.example`
to `apps/android/key.properties` and provide the absolute JKS location and
passwords. This file is ignored by Git. Then:

```sh
cd apps
flutter pub get
dart run build_runner build --delete-conflicting-outputs
flutter analyze
flutter test
flutter build apk --release --build-name=1.1.0 --build-number=10
flutter build appbundle --release --build-name=1.1.0 --build-number=10
```

Output APK: `apps/build/app/outputs/flutter-apk/app-release.apk`.
Output AAB: `apps/build/app/outputs/bundle/release/app-release.aab`.

Android's built-in capture restrictions mean that protected audio from other
apps may not be broadcast. A microphone room and a system-audio room are
independent choices; combined mic+system mixing is not enabled.

This workflow does not automatically upload to Google Play. For production,
test on real Android 10+ hardware, Wi-Fi/hotspot, WAN, microphone permission,
screen capture consent, background behavior, listener synchronization and
signed Play Console acceptance.
