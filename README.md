# Aria

A **Material 3 Expressive** YouTube Music client for Android, built with Kotlin, Jetpack Compose, Media3 ExoPlayer, and Room.

## Features

- **YouTube Music Streaming & Login (ported directly from Mochy-Music)**
  - Complete InnerTube client (`:innertube`) supporting home feeds, mood chips, explore, charts, search summary, live search suggestions, albums, artists, playlists, library sync, likes, and radio.
  - Exact multi-backend stream resolver (`YTPlayerUtils` + `InnerTubeXStreams` + multi-client fallback chain), BotGuard PoToken WebView generator (`po_token.html`), Cipher deobfuscator, and SABR `n`-parameter solver.
  - Secure WebView Google sign-in (`YouTubeLoginScreen`) extracting `SAPISID` / auth cookies, `VISITOR_DATA`, `DATASYNC_ID`, `DELEGATED_SESSION_ID`, and `SESSION_INDEX` (personal & brand accounts), then purging live cookies from global WebView storage.
  - Guest session rotation (`BotDetectionMitigator`) and authenticated watch-history reporting (`YouTubePlayReporter`).

- **Material 3 Expressive UI & Motion (inspired by Mornye, built from scratch in Compose)**
  - `MaterialExpressiveTheme` with `MotionScheme.expressive()` springs, Android 12+ Dynamic Color, curated seed palettes (`materialKolor`), **AMOLED pure black**, **Softer Light** surfaces, and optional frosted floating chrome.
  - **Dynamic Artwork Palette** with near-grayscale detection so black-and-white album art stays tastefully monochrome.
  - **Expressive Wavy Seek Bar**: animated sine-wave active track while playing, smoothly flattens when paused, thickens (`4dp → 9dp`) and expands the pill handle (`24dp → 34dp`) while scrubbing with haptic feedback.
  - **Connected Expressive Playback Transport**: Play/Pause morphs between a pill (paused) and rounded square (playing); pressing any transport button widens it and gently squishes its neighbors.
  - **Floating Pill Navigation Bar & Docked Mini Player** with swipe-to-skip gestures and live edge progress indicator.
  - **Grouped Expressive Settings Cards** (`22dp` outer / `6dp` inner radii).

- **Rich Audio, Lyrics & Library Features**
  - **Multi-provider Synced Lyrics** with reorderable & toggleable priority: **BetterLyrics** (word-by-word TTML sweep), **LRCLib** (synced & plain), **YouTube Music**, and **YouTube Captions**, plus animated instrumental gap dots and keep-screen-awake toggle.
  - **Shareable Lyric Cards**: pick up to 5 lyric lines, choose Artwork / Midnight / Paper theme, and export a 1080×1350 PNG via the Android Sharesheet.
  - **Hardware Equalizer & Audio FX**: interactive Canvas Bézier frequency response curve, 5-band sliders, curated presets, Bass Boost, Virtualizer, and per-track `loudnessDb` normalization.
  - **Audio Signal Path Sheet**: inspect codec, itag, bitrate, sample rate, resolving YouTube client, backend, loudness dB, stream size, and URL expiry.
  - **Playback Tools**: Sleep timer (minutes or end of track), variable speed & pitch (0.5x–2.0x), skip silence, autoplay radio, persistent queue, and live **Playback Diagnostics Log Viewer**.
  - **Local Library & Analytics**: Room-backed Liked Songs, Local Playlists, Saved Albums, Followed Artists, Pinned Home Shortcuts, Listening History, and **Stats & Aria Rewind** story recap (7 days / 30 days / All time).

## Project Structure

```
aria/
├── innertube/    # Exact Mochy-Music YouTube InnerTube client (+ auth helpers)
├── app/
│   ├── src/main/assets/po_token.html
│   └── src/main/kotlin/com/aria/music/
│       ├── youtube/        # Exact Mochy YTPlayerUtils, InnerTubeX, cipher, potoken, sabr
│       ├── playback/       # Media3 MusicService, AudioEffectsManager, YouTubePlayReporter
│       ├── lyrics/         # Multi-provider lyrics engine (BetterLyrics, LRCLib, YT, Captions)
│       ├── data/           # Room DB, DAOs, DataStore preferences
│       ├── ui/theme/       # Material 3 Expressive theme, tokens, artwork palette
│       ├── ui/components/  # Wavy seek bar, morphing transport, floating nav & mini player
│       └── ui/screens/     # Home, Search, Library, Now Playing, Details, Stats, Settings, Auth
└── gradle/libs.versions.toml
```

## Building

Requires JDK 21 and Android SDK (API 36/37).

```bash
./gradlew :app:assembleDebug
```

## Persistent APK Signature

All GitHub Actions release builds are signed with the same persistent 4096-bit RSA key (`com.aria.music`) with auto-incrementing `versionCode` (`github.run_number`), so every update installs cleanly over the previous version:

```text
Package: com.aria.music
SHA-256: 23:3D:9E:E3:A3:AE:C6:8A:77:72:C5:6F:EE:9E:6E:F2:C2:B6:5E:C2:2E:77:D4:98:53:E3:5E:3E:E7:EB:49:93
```

## Credits & License

Aria is licensed under the **GNU General Public License v3.0 (GPL-3.0)**. See [LICENSE](LICENSE) and [NOTICE](NOTICE).

- **YouTube Music InnerTube, streaming & login**: ported from [Mochy-Music](https://github.com/realidkroo/Mochy-Music) (GPL-3.0).
- **UI/UX, motion, and feature inspiration**: [Mornye](https://github.com/mornyeapp/Mornye) (LGPL-3.0).
- **Libraries**: [InnerTubeX](https://github.com/MetrolistGroup/innertubex), [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor), AndroidX Media3, Jetpack Compose Material 3 Expressive, Material Kolor, Coil 3, Room, Hilt, Ktor.

> **Disclaimer**: Unofficial client. Not affiliated with Google or YouTube.
