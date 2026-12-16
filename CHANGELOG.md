# Changelog

## Android 1.1.0+10 - Music, microphone and production CI

- Android package renamed to org.opencodequark.syncwave (new app identity).
- Direct microphone-only broadcast; system capture still available on Android 10+.
- Local file and HTTPS audio streaming music player on Android.
- System light/dark mode and real installed version shown in About.
- Fail-closed signed APK and AAB GitHub CI, both signatures verified.
- Production FastAPI rejects insecure default PIN configuration.
- Unique release tag android-v1.1.0-b10 preserves historical v1.1.0.


## 1.1.5 - Production Readiness

- Refined the room lifecycle around Home, Cast, Music, and Settings with browser-first listener links.
- Improved synchronized playback with `playAt` scheduling, shared LAN/WAN listener assets, and LAN binary PCM negotiation.
- Hardened WAN relay behavior, listener cleanup, release workflows, and F-Droid unsigned artifact generation.
- Updated app/server version metadata to `1.1.5` with Android `versionCode` `5`.

## 1.1.4 - Release and Listener Polish

- Fixed GitHub Release permissions and APK artifact paths.
- Improved browser listener buffering, retry cleanup, and late-listener metadata.
- Separated Room PINs from Server Connection PINs for protected WAN deployments.
- Shortened public documentation and release notes.

## 1.1.0 - Broadcast Control Refresh

- Added explicit LAN, Internet, and LAN + Internet room selection.
- Added active broadcast persistence with return and stop actions.
- Improved WAN browser listener compatibility and server PIN relay startup.
- Bumped app and server metadata to `1.1.0`.
