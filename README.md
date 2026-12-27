# Aria

A **Material 3 Expressive** YouTube Music client for Android, built with Kotlin, Jetpack Compose, Media3 ExoPlayer, and Room.

## Features

- **YouTube Music Streaming & Login (ported directly from Mochy-Music)**
  - Complete InnerTube client (`:innertube`) supporting home feeds, mood chips, explore, charts, search summary, live search suggestions, albums, artists, playlists, library sync, likes, and radio.
  - Exact multi-backend stream resolver (`YTPlayerUtils` + `InnerTubeXStreams` + multi-client fallback chain), BotGuard PoToken WebView generator (`po_token.html`), Cipher deobfuscator, and SABR `n`-parameter solver.
  - Secure WebView Google sign-in (`YouTubeLoginScreen`) extracting `SAPISID` / auth cookies, `VISITOR_DATA`, `DATASYNC_ID`, `DELEGATED_SESSION_ID`, and `SESSION_INDEX` (personal & brand accounts), then purging live cookies from global WebView storage.
  - Guest session rotation (`BotDetectionMitigator`) and authenticated watch-history reporting (`YouTubePlayReporter`).

- **Material 3 Expressive UI & Motion (inspired by Mornye, ArchiveTune & Sora)**
  - `MaterialExpressiveTheme` with `MotionScheme.expressive()` springs, Android 12+ Dynamic Color, curated seed palettes (`materialKolor`), **AMOLED pure black**, **Softer Light** surfaces, and optional frosted floating chrome.
  - **Bundled Selectable Variable Fonts** (SIL OFL 1.1): **Google Sans Flex** (`ROND` 100 display / 45 body), **Inter Variable**, **Lexend Variable**, or System — with tight display tracking & `tnum` tabular numerals.
  - **4 Now Playing Backdrop Styles**: **Dynamic Mesh** (animated radial orbs), **Blurred Cover** (Android 12+ RenderEffect), **Ambient Gradient**, and **OLED Black**.
  - **Rolling Track Transitions**, **Shimmer Skeleton Loading**, **Swipe Track Actions** (right → Play Next, left → Like), **Expressive Wavy Seek Bar**, **Connected Morphing Playback Transport**, **Floating Pill Navigation Bar**, and **Docked Mini Player**.
  - **Grouped Expressive Settings Cards** with **inline Settings search**.

- **Rich Audio, Lyrics & Library Features**
  - **Multi-provider Synced Lyrics** with reorderable & toggleable priority (**BetterLyrics** word-synced TTML, **LRCLib**, **YouTube Music**, **YouTube Captions**), **Sync Offset adjuster** (`-5.0s` to `+5.0s`), **Manual LRCLib Lyrics Search**, **Copy Lyrics**, animated instrumental gap dots, and keep-screen-awake toggle.
  - **Shareable Lyric Cards**: pick up to 5 lyric lines, choose Artwork / Midnight / Paper theme, and export a 1080×1350 PNG via the Android Sharesheet.
  - **Hardware / Native Rust DSP Engine (`libaria_core.so`)**: lock-free, zero-copy **Rust** audio pipeline inside ExoPlayer (`5-band RBJ biquad EQ`, 85 Hz bass boost shelf, Mid/Side spatializer with 180 Hz mono sub-bass crossover, **zero-alloc Schroeder Room Reverb**, smooth loudness normalization ramping, soft-knee `tanh` limiter, live **16-bar radix-2 FFT spectrum visualizer**, and **RMS/Peak VU meter**) with exact cascaded biquad frequency response curve, curated presets, and automatic Android AudioEffect fallback.
  - **Standout Features from Mornye, ArchiveTune & Sora**: **Smooth Crossfade (`0–12s`)**, **SponsorBlock Auto-Skip** (`music_offtopic`, `intro`, `outro`, `selfpromo`, `interaction`), **Local Device Audio Library** (`MediaStore` MP3/FLAC/M4A/OGG with 3-state permission flow), **Local Playlist Reordering & Descriptions**, **Home Screen Music Widget**, **YouTube Music Deep Links** (`music.youtube.com`, `youtube.com/watch`, `youtu.be`), and **Proportional Storage Usage Breakdown**.
  - **Performance & Memory Efficiency**: single-pass GPU **AGSL `RuntimeShader`** dynamic mesh backdrop (API 33+) with `drawWithCache` uniforms and lifecycle/Power Saver animation pausing, `Bitmap.Config.HARDWARE` cover art with `isLowRamDevice` cache scaling, `ProcessLifecycleOwner` `ON_STOP` eviction (defeating foreground-service `UI_HIDDEN` suppression), isolated playback tick leaves, downsampled `96×96` blurred cover backdrop, tuned low-RAM Media3 `DefaultLoadControl` (12 MB cap), `Path.rewind()`, and fast Rust chroma-aware artwork palette quantization.
  - **Live Audio Chain Pill & Signal Path Sheet**: live `SOURCE → STREAM → DSP → OUTPUT` chain (`Speaker` / `Wired` / `Bluetooth` / `USB DAC`), codec, itag, bitrate, sample rate, resolving YouTube client, loudness dB, size, and URL expiry.
  - **Playback & Offline Tools**: **Save for Offline** (downloads straight into Media3 `SimpleCache`), **A–B Section Loop**, sleep timer (minutes or end of track), variable speed & pitch (0.5x–2.0x), skip silence, autoplay radio, persistent queue, and live **Playback Diagnostics Log Viewer**.
  - **Local Library, Backup & Analytics**: Room-backed Liked Songs (with sorting: Recent, Title, Artist, Most Played), Local Playlists, Saved Albums, Followed Artists, Pinned Shortcuts, **Smart Taste Mixes**, **Versioned JSON Backup & Restore** (SAF), and **Stats & Aria Rewind** story recap.

## Agent & Contributor Docs

- [AGENTS.md](AGENTS.md) — Architecture map, hard rules, CI workflow, and lineage notes for AI coding agents.
- [RULES.md](RULES.md) — Engineering, UI, signing, R8, and commit standards.
- [WORKLOG.md](WORKLOG.md) — Chronological engineering log of tasks, commits, CI runs, and releases.

## Project Structure

```
aria/
├── rust/aria_core/ # Native Rust DSP engine & artwork palette quantizer (libaria_core.so, 16 KB aligned)
├── innertube/      # Exact Mochy-Music YouTube InnerTube client (+ auth helpers)
├── app/
│   ├── src/main/assets/po_token.html
│   └── src/main/kotlin/com/aria/music/
│       ├── nativecore/     # JNI bridge to RustCore with graceful Kotlin fallback
│       ├── youtube/        # Exact Mochy YTPlayerUtils, InnerTubeX, cipher, potoken, sabr
│       ├── playback/       # Media3 MusicService, RustDspAudioProcessor, AudioEffectsManager, YouTubePlayReporter
│       ├── lyrics/         # Multi-provider lyrics engine (BetterLyrics, LRCLib, YT, Captions)
│       ├── data/           # Room DB, DAOs, DataStore preferences
│       ├── ui/theme/       # Material 3 Expressive theme, tokens, Rust-first artwork palette
│       ├── ui/components/  # Wavy seek bar, morphing transport, AGSL mesh backdrop, floating nav & mini player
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
