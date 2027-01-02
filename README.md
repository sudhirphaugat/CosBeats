<p align="center">
  <img src="media/banner.png" alt="CosBeats — a design-first Android music player" width="100%" />
</p>

<h1 align="center">CosBeats</h1>

<p align="center">
  A design-first Android music player — stream, organise and play your music.
</p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-blue.svg" alt="License: GPL-3.0" /></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.0+" />
  <a href="https://github.com/sudhirphaugat/CosBeats/actions/workflows/android.yml"><img src="https://github.com/sudhirphaugat/CosBeats/actions/workflows/android.yml/badge.svg" alt="Android CI" /></a>
  <a href="https://github.com/sudhirphaugat/CosBeats/releases"><img src="https://img.shields.io/github/v/tag/sudhirphaugat/CosBeats?label=release&color=blue" alt="Latest release" /></a>
</p>

<p align="center">
  <img src="media/screenshot_01_home.png" width="22%" alt="Home" />
  <img src="media/screenshot_02_now_playing.png" width="22%" alt="Now playing" />
  <img src="media/screenshot_03_lyrics.png" width="22%" alt="Synced lyrics" />
  <img src="media/screenshot_04_equalizer.png" width="22%" alt="Equalizer" />
</p>

CosBeats is a standalone Android music player: stream from online catalogues,
play your own library, import playlists and albums from Spotify and YouTube
Music, and keep your listening data on your phone. It is free software under
the GNU General Public License v3.0 ([LICENSE](LICENSE)) — no accounts, no
analytics.

## Features

- Streaming from online catalogues, quality-ranked across the sources you enable
- Import playlists and albums from Spotify and YouTube Music exports or links
- Local music library, playlists, WebDAV and SMB folders
- Synced lyrics and lyric translation
- Equaliser, crossfade/Automix, spatial audio, bit-perfect USB / DAP output
- Listening statistics, Replay, history and ListenBrainz scrobbling
- Android Auto, home-screen widgets and Cast handoff
- On-device settings backup and restore

## What CosBeats focuses on

- **Design-first interface.** A redesigned home, library, player and settings,
  with custom iconography, frosted-glass bars, player themes, an app-icon picker,
  Manrope and Geist typography, and translations into more than twenty
  languages.
- **Playback.** A rebuilt playback pipeline with crossfade and Automix, smart
  audio/video version alignment, spatial widening, a built-in equaliser,
  bit-perfect USB and DAP output, and FFmpeg decoding for formats phones do not
  decode themselves (AC-4, E-AC-3, TrueHD, DTS, ALAC and more).
- **Matching.** Track, artist and release matching across sources, with
  reviewable matches for imported playlists and albums.
- **Lean scope.** Features and dependencies that were not broadly used were
  removed so the app stays focused and the maintenance surface stays small.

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
runs in CI on code changes):

```sh
./gradlew :app:testProdDebugUnitTest :app:lintProdRelease \
    :app:assembleProdDebug :app:assembleDevDebugAndroidTest
```

## Release

- Package: `com.cosbeats.music` — dev package: `com.cosbeats.music.dev`
- Version: `1.3.0` (`versionCode` 9)
- Phone release only; there are no TV or Wear OS modules.
- Closed testing builds are signed APKs/AABs. An install from Google Play
  carries Google's app-signing signature and cannot be upgraded in place over a
  locally signed build.

## Known limitations

- USB DAC and Cast hardware QA is deferred to closed testing.
- The "playing" header can show the declared source bitrate while a
  lower-bitrate fallback is actually playing; this is cosmetic telemetry.
- Cached-track completeness/read-ahead contention is still being observed.
  Playback cache, offline/seek behavior and the silent-pipeline recovery are
  covered by the 1.0.0 diagnostics.
- Spatial audio is the app's own stereo widening/cross-feed effect, not
  object-based rendering. It leaves mono and multichannel streams untouched.

## Privacy

There is no CosBeats account and no analytics service. See the privacy policy
at <https://cosbeats-privacy.vercel.app/>.

## License and credits

CosBeats is distributed under the GNU General Public License, version 3
([LICENSE](LICENSE)). It is a fork of
[BitChord](https://github.com/kushagrasinghx/BitChord) by Kushagra Singh and
contributors; the original copyright and licence notices are retained.
Third-party attribution and licence texts are in [NOTICE.md](NOTICE.md) and
[`licenses/`](licenses/). Not affiliated with, or endorsed by, any music
service or project named in those notices.

Public releases are source snapshots: one commit per release, tagged with the
version it corresponds to. The source for every published build lives in this
repository.

## Issues

Bug reports and feature requests are welcome via the issue tracker. Since
CosBeats depends on third-party services, please include the app version and
the steps to reproduce.
