# Notices and third-party attribution

CosBeats is licensed under the GNU General Public License, version 3. See
`LICENSE`.

CosBeats is a fork of [BitChord](https://github.com/kushagrasinghx/BitChord),
Copyright (C) 2026 BitChord Project, by Kushagra Singh and contributors, also
licensed under GPL-3.0. The original copyright and license notices are retained
in the source files. The fork has since been reworked — the interface, playback
pipeline and track matching — and trimmed of features that were not broadly
used; see `README.md` for what changed. The credit to BitChord stands.

## Adapted or vendored code

| Component | Upstream | License | Used for |
|---|---|---|---|
| Mornye | https://github.com/mornyeapp/Mornye — Copyright 2026 zarzet | LGPL-3.0-only | Bit-perfect USB and AAudio exclusive output reference |
| Convx | https://github.com/cosmictaserdev-creator/Convx | GPL-3.0 | iOS-style overscroll |
| Kyant0/backdrop | https://github.com/Kyant0/backdrop — Copyright 2025 Kyant0 | Apache-2.0 | Frosted-glass/backdrop rendering |
| liquid_glass_easy | pub.dev/packages/liquid_glass_easy — Copyright (c) 2025 Ahmed Gamil | MIT | Glass selection-pill motion |
| compose-floating-tab-bar | https://github.com/elyesmansour/compose-floating-tab-bar | Apache-2.0 | Floating tab bar |
| Orchard | https://github.com/SFG5453/Orchard | GPL-3.0 | AudioDecoder reference |
| AndroidX Media3 FFmpeg decoder | Android Open Source Project / AndroidX Media3 | Apache-2.0 | FFmpeg decoder integration |
| NewPipeExtractor | https://github.com/TeamNewPipe/NewPipeExtractor | GPL-3.0 | YouTube stream extraction and signature handling |

Each adapted file keeps its own copyright and license header. The LGPL-3.0
text covering the Mornye-adapted files is in `licenses/LGPL-3.0.txt`. The native
third-party inventory is in `native/third_party/README.md`; the DST decoder
notice and LGPL text are in `app/src/main/cpp/dsd/dst/NOTICE.md` and
`app/src/main/cpp/dsd/dst/COPYING.LGPL-2.1`.

## Native components

| Component | Upstream | License |
|---|---|---|
| Signalsmith Stretch | https://github.com/Signalsmith-Audio/signalsmith-stretch | MIT |
| Signalsmith Linear | https://github.com/Signalsmith-Audio/linear | MIT |
| Oboe | https://github.com/google/oboe | Apache-2.0 |
| libusb | https://github.com/libusb/libusb | LGPL-2.1-or-later |
| librempeg / FFmpeg libraries | https://github.com/librempeg/librempeg | GPL-3.0 (build configuration) |
| DST decoder | Peter Ross / DSD-Nexus, https://github.com/wichers/dsd-nexus | LGPL-2.1-or-later |

## Libraries and fonts

The app also uses AndroidX, Jetpack Compose, Media3, Coil, Haze, Room, Ktor,
kotlinx.serialization, kotlinx.coroutines, OkHttp, jsoup, protobuf-javalite,
Rhino, SMBJ, Bouncy Castle, androidx.security, Palette, WorkManager, Google Cast,
and the Geist, Manrope and Vazirmatn fonts. Those components remain under their
respective licenses; their license texts ship with the artifacts and, where
applicable, in the source-tree headers.

InnerTubeX (https://github.com/MetrolistGroup/innertubex), the InnerTube API
library used for YouTube Music requests, is Copyright MetrolistGroup and
contributors and licensed under GPL-3.0.

Geist (Copyright 2026 The Geist Project Authors; originally Vercel, in
collaboration with basement.studio), Manrope (Copyright 2018 The Manrope
Project Authors) and Vazirmatn (Copyright 2015 The Vazirmatn Project Authors)
are licensed under the SIL Open Font License, version 1.1. The full OFL text
for each font is in `licenses/OFL-Geist.txt`, `licenses/OFL-Manrope.txt` and
`sharedUi/src/commonMain/composeResources/files/OFL-Vazirmatn.txt`.

## Icons

The interface icons are Solar Icons by 480 Design, licensed under Creative
Commons Attribution 4.0 (https://creativecommons.org/licenses/by/4.0/).

## Lyrics sources

Lyrics are fetched at runtime from third-party services, including LRCLIB,
Unison, SimpMusic and BetterLyrics. No lyrics catalog is bundled with the app;
the services' own terms apply to their data.

## Music services

CosBeats does not host or distribute music. YouTube Music and JioSaavn are
accessed as third-party services; their terms apply. CosBeats is not affiliated
with YouTube, Google, JioSaavn, or BitChord.
