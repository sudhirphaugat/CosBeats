# CosBeats

CosBeats is a standalone Android music client: stream from YouTube Music and
JioSaavn, play your own library, import playlists from Spotify and YouTube, and
keep your listening data on your phone. It is free software under the
GNU General Public License v3.0 (`LICENSE`) — no accounts, no analytics.

## Origins and credit

CosBeats is a fork of [BitChord](https://github.com/kushagrasinghx/BitChord) by
Kushagra Singh and contributors. The idea for CosBeats came from BitChord, and
so did the starting codebase — the credit stands, without qualification.
[NOTICE.md](NOTICE.md) records the upstream attribution and every third-party
component.

Since the fork, CosBeats has been substantially reworked:

- **New interface.** A redesigned home, library, player and settings, with
  custom iconography, frosted-glass bars, player themes, an app-icon picker,
  Manrope and Geist typography, and translations into more than twenty
  languages.
- **Reworked playback.** A rebuilt playback pipeline with crossfade and Automix,
  smart audio/video version alignment, spatial widening, a built-in equaliser,
  bit-perfect USB and DAP output, and FFmpeg decoding for formats phones do not
  decode themselves (AC-4, E-AC-3, TrueHD, DTS, ALAC and more).
- **Reworked matching.** Better matching of tracks, artists and releases across
  sources, including the new Spotify and YouTube playlist, album and
  liked-songs import with reviewable matches.
- **Leaner.** Features and dependencies that were not broadly used were removed
  so the app stays focused and the maintenance surface stays small.

CosBeats is not affiliated with, endorsed by, or connected to YouTube, Google,
Spotify, JioSaavn, or BitChord.

## Features

- YouTube Music and JioSaavn playback
- Local music library, playlists, WebDAV and SMB folders
- Spotify and YouTube playlist, album and liked-songs import
- Synced lyrics and lyric translation
- Equaliser, crossfade/Automix, spatial audio, bit-perfect USB / DAP output
- Listening statistics, Replay, history and ListenBrainz scrobbling
- Android Auto, home-screen widgets and Cast handoff
- On-device settings backup and restore

## Requirements

- JDK 21
- Android SDK 37 (`compileSdk` 37, `targetSdk` 36) — plus Android NDK r27 and
  CMake 3.22.1 for the native build
- Android 8.0 (API 26) or newer on the device

## Build

Debug build:

```sh
JAVA_HOME="$(brew --prefix openjdk@21)" \
ANDROID_HOME="$HOME/Library/Android/sdk" \
./gradlew :app:assembleDevDebug
```

Any machine with JDK 21 and the Android SDK works; point `ANDROID_HOME` or
`sdk.dir` in `local.properties` at the SDK.

Release builds are signed from a local `keystore.properties` and JKS file
(see `keystore.properties.example`). Generate your own key — never reuse ours.
Both files are gitignored:

```properties
storeFile=/Users/you/.android-keystores/cosbeats-release.jks
storePassword=...
keyAlias=cosbeats
keyPassword=...
```

```sh
./gradlew :app:assembleProdRelease   # APK → app/build/outputs/apk/prod/release/
./gradlew :app:bundleProdRelease     # AAB → app/build/outputs/bundle/prodRelease/
```

Tests and lint (the same checks [.github/workflows/android.yml](.github/workflows/android.yml)
runs on every push):

```sh
./gradlew :app:testProdDebugUnitTest :app:lintProdRelease \
    :app:assembleProdDebug :app:assembleDevDebugAndroidTest
```

## Release

- Package: `com.cosbeats.music` — dev package: `com.cosbeats.music.dev`
- Version: `1.0.4` (`versionCode` 5)
- Phone release only; there are no TV or Wear OS modules.
- Closed testing builds are signed APKs/AABs. An install from Google Play
  carries Google's app-signing signature and cannot be upgraded in place over a
  locally signed build.

## Known limitations

- USB DAC and Cast hardware QA is deferred to closed testing.
- The "playing" header can show the declared Jio bitrate while a YouTube Opus
  fallback is actually playing; this is cosmetic telemetry.
- Cached-track completeness/read-ahead contention is still being observed.
  Playback cache, offline/seek behavior and the silent-pipeline recovery are
  covered by the 1.0.0 diagnostics.
- Spatial audio is the app's own stereo widening/cross-feed effect, not
  object-based rendering. It leaves mono and multichannel streams untouched.

## Privacy

There is no CosBeats account and no analytics service. See the privacy policy
at <https://cosbeats-privacy.vercel.app/>.

## Links

- Source code: <https://github.com/sudhirphaugat/CosBeats>
- Privacy policy: <https://cosbeats-privacy.vercel.app/>

## License and source

CosBeats is distributed under the GNU General Public License, version 3
([LICENSE](LICENSE)). Third-party attribution and license texts are in
[NOTICE.md](NOTICE.md) and [`licenses/`](licenses/).

Public releases are source snapshots: one commit per release, tagged with the
version it corresponds to. The source for every published build lives in this
repository.

## Issues

Bug reports and feature requests are welcome via the issue tracker. Since
CosBeats depends on third-party services, please include the app version and
the steps to reproduce.
