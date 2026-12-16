# SyncWave

SyncWave is a local-first synchronized audio app. A host creates a room over
LAN, internet, or both; listeners open a browser page; the room keeps a
continuous 48 kHz PCM timeline so people can join before the source starts.

- **Version**: `1.1.0+10`
- **Android App ID / Apple bundle ID**: `org.opencodequark.syncwave`
- **Source**: <https://github.com/OpenCodeQuark/syncwave>
- **Default WAN server**: `wss://syncwave.rajujha.dev`

## Features

- Android LAN/WAN hosting with system audio capture on Android 10+.
- Android music player: choose local audio files or play a direct HTTPS audio URL, with play/pause/seek controls.
- Android microphone-only broadcasting and Android 10+ system-audio broadcasting. Combined audio mixing is not yet supported.
- Browser listeners through `/stream/join` with Web Audio synchronization.
- Optional FastAPI WAN relay with listener-only auth support.
- Room PINs for listener joins and Server Connection PINs for host/relay actions.
- LAN JSON/base64 compatibility plus optional binary PCM WebSocket frames.
- Browser QR/link sharing from Lobby and Live Room screens.

## Architecture

```mermaid
flowchart LR
  App["Flutter app"] --> Room["RoomLifecycleManager"]
  Room --> Broadcast["LiveAudioBroadcastService"]
  Broadcast --> Lan["LocalAudioBroadcastServer"]
  Broadcast --> Wan["InternetAudioRelayService"]
  Lan --> LanListener["LAN browser listener"]
  Wan --> FastAPI["FastAPI server"]
  FastAPI --> WanListener["WAN browser listener"]
  Cast["Android system audio / microphone"] --> Broadcast
```

LAN rooms are served directly from the host device. WAN rooms use the FastAPI
server for room metadata, signaling, and PCM relay. Redis is optional status
plumbing only; room and socket state are process-local.

## Setup

### Flutter app

```sh
cd apps
flutter pub get
dart run build_runner build --delete-conflicting-outputs
dart format .
flutter analyze
flutter test
flutter build apk --release
```

Use a physical Android 10+ device for system-audio validation. Emulators do not
represent `AudioPlaybackCapture` behavior reliably.

### WAN server

```sh
cd server
python -m venv .venv
.venv/bin/python -m pip install -r requirements.txt
.venv/bin/python -m uvicorn app.main:app --host 0.0.0.0 --port 8000
```

Main endpoints: `GET /`, `GET /health`, `GET /status`, `POST /rooms`,
`GET /rooms/{room_id}`, `GET /stream/join`, and `WS /ws`.

Docker:

```sh
docker compose up --build signaling-server
docker compose --profile redis up
```

In production, `APP_ENV=production` refuses to start without a strong
`PIN_HASH_SECRET`, an eight-digit Server Connection PIN,
`REQUIRE_SERVER_CONNECTION_PIN=true`, and explicit allowed origins. Terminate TLS
for HTTPS/WSS and use sticky sessions or shared state before scaling beyond
one process.

## Android release builds

`.github/workflows/flutter-release.yml` runs on pushes to `dev` and `main`.
Both branches require the four GitHub Actions secrets: `ANDROID_KEYSTORE_BASE64`,
`ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD`.
Missing or incorrect secrets fail the build; no debug-signed artifact is published.
The workflow builds and verifies both the signed APK and Play Store AAB against
the JKS upload certificate and checks the installed Android package identity.
`dev` uploads test artifacts only; `main` creates a GitHub Release.

Release version: **1.1.0 (versionCode 10)**. The release tag is
`android-v1.1.0-b10` because the original `v1.1.0` tag already exists.
Increment the build number (and preferably the version) before the next release.

The Android/Apple application identifiers changed from `io.github.opencodequark.syncwave`
to `org.opencodequark.syncwave`; Android treats this as a separate app, not
an upgrade of the old package. Keep your original JKS safe offline.

Read [the workflows guide](.github/workflows/README.md) for local and CI builds.

## Platform Notes

- Android is the primary host platform. Test microphone-only, local music and system audio on a physical device.
- Native Android music playback works while the Activity is alive; it is not yet an Android MediaSession foreground playback service. System-audio rebroadcast is subject to Android capture restrictions.
- iOS can host microphone and Music, but not system-wide audio.
- Browser listeners are the production listener path.
- Native in-app PCM listener playback is scaffolded but not enabled.
- WAN transport is still PCM16/base64 JSON; LAN can negotiate binary PCM.
- FastAPI rooms are in-memory per process.

## Changelog

See [CHANGELOG.md](CHANGELOG.md).

## License

[MIT](LICENSE)

See [the production audit](docs/production-audit.md) for implementation limits, remaining media-session/Google Cast gaps, security risks, and merge criteria.
