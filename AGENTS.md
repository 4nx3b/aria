# AGENTS.md — Guide for AI Agents Working on Aria

This file gives any AI coding agent (Claude, Gemini, Codex, Cursor, Copilot, etc.) full context on **Aria**, its hard rules, architecture, lineage, and workflows. Read all of it before making edits.

## Hard Rules

1. **NEVER compile or run Gradle or Cargo builds on the user's local PC.**
   - Always push commits to `https://github.com/4nx3b/aria` (`main`) and monitor the GitHub Actions workflow (`gh run list` / `gh run watch` / `gh run view --log-failed`).
   - Do not install local toolchains or start local Gradle daemons unless explicitly instructed by the user.
2. **Preserve the persistent release signing key & in-place upgrades.**
   - Package ID `com.aria.music` MUST NOT change.
   - `versionCode` MUST strictly increase on every release (CI sets `VERSION_CODE=${{ github.run_number }}`).
   - Release builds are signed using repository secrets: `ANDROID_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
   - Never print, log, commit, or leak keystore bytes or passwords.
   - Expected public certificate SHA-256: `23:3D:9E:E3:A3:AE:C6:8A:77:72:C5:6F:EE:9E:6E:F2:C2:B6:5E:C2:2E:77:D4:98:53:E3:5E:3E:E7:EB:49:93`.
3. **Preserve open-source credits & licenses (GPL-3.0).**
   - Aria directly ports YouTube Music InnerTube, streaming resolver, BotGuard PoToken, Cipher/SABR solvers, and WebView login from **[Mochy-Music](https://github.com/realidkroo/Mochy-Music)** (GPL-3.0, pre-BYOS commit `caf8a8ac` + latest `main` login/auth helpers), which builds on **ViviMusic** and **Metrolist** (`:innertube` lineage).
   - UI/UX, motion, and features are inspired by **[Mornye](https://github.com/mornyeapp/Mornye)** (LGPL-3.0), **[ArchiveTune](https://github.com/rukamori/ArchiveTune/tree/dev)** (GPL-3.0), **[4nx3b/ArchiveTune](https://github.com/4nx3b/ArchiveTune)** (GPL-3.0), and **[4nx3b/sora-private](https://github.com/4nx3b/sora-private)** (GPL-3.0).
   - Bundled variable fonts (`google_sans_flex.ttf`, `inter_variable.ttf`, `lexend_variable.ttf`) are SIL OFL 1.1; keep their license files at the repo root.
   - Never remove credits from `README.md`, `NOTICE`, `AGENTS.md`, `AriaApp.kt`, `app/build.gradle.kts`, or the in-app About section.
4. **No paywalls, no ads, no tracking SDKs.**
5. **Keep `WORKLOG.md` updated** with every meaningful change, commit hash, CI run ID, and release tag.

## Architecture Map

```
aria/
├── .github/workflows/build.yml   # Cloud CI: SDK 37, NDK r28c, Rust cargo-ndk (16 KB check), JDK 21, signed APK, Release
├── rust/aria_core/               # Native Rust DSP & palette crate (libaria_core.so, arm64-v8a & armeabi-v7a, 16 KB aligned)
│   ├── Cargo.toml                # opt-level=3, fat LTO, codegen-units=1, panic=abort, strip=true; only dep: jni 0.21
│   ├── .cargo/config.toml        # Explicit -Wl,-z,max-page-size=16384 / common-page-size=16384 flags
│   └── src/                      # lib.rs (JNI), dsp.rs (lock-free RBJ biquad/limiter/FFT), palette.rs (chroma-aware quantizer)
├── innertube/                    # Exact Mochy-Music YouTube InnerTube client (+ authUser/pageId & YouTubeAuthHelpers.kt)
├── app/
│   ├── build.gradle.kts          # compileSdk 37, targetSdk 36, minSdk 24, R8 enabled, CI signing
│   ├── proguard-rules.pro        # Keeps innertube, innertubex, newpipe, nativecore, serialization, @JavascriptInterface, jsoup/re2j
│   └── src/main/
│       ├── assets/po_token.html  # Exact Mochy BotGuard PoToken WebView script
│       ├── res/font/             # Variable OFL fonts: google_sans_flex, inter_variable, lexend_variable
│       └── kotlin/com/aria/music/
│           ├── AriaApp.kt        # @HiltAndroidApp, Coil 3 hardware bitmaps & low-RAM scaling, onTrimMemory cleanup, Rust check
│           ├── MainActivity.kt   # NavHost, floating chrome, NowPlaying overlay, action sheets, SAF backup hooks
│           ├── nativecore/       # RustCore JNI bridge with graceful Kotlin fallback when .so is unavailable
│           ├── constants/        # Enums (AudioQuality, AppFont, PlayerBackdropStyle, etc.) & DataStore keys
│           ├── data/
│           │   ├── db/           # Room v1: songs, playlists, playlist_songs, saved_albums, followed_artists, play_events, search_history, pinned_items
│           │   ├── preferences/  # DataStore Preferences + reactive AriaPreferencesRepository
│           │   └── backup/       # Versioned JSON backup/restore via Android SAF
│           ├── di/               # Hilt SingletonComponent providers (Room, OkHttp, Media3 SimpleCache)
│           ├── extensions/       # Enum parsing, duration formatting, MediaItem <-> MediaMetadata
│           ├── lyrics/           # Multi-provider lyrics (BetterLyrics TTML, LRCLib synced/search, YT Music, YT Captions)
│           ├── models/           # Immutable UI & serialized models
│           ├── playback/         # MusicService (Media3 + RustDspAudioProcessor + low-RAM LoadControl), PlayerController, AudioEffectsManager, PlaybackStateBus, YouTubePlayReporter, OfflineCacheManager
│           ├── youtube/          # Exact Mochy YTPlayerUtils, InnerTubeXStreams, BotDetectionMitigator, SongVersions, cipher/, potoken/, sabr/
│           └── ui/
│               ├── theme/        # MaterialExpressiveTheme, MotionScheme.expressive(), variable font builder, ArtworkPaletteExtractor (Rust-first)
│               ├── components/   # WavySeekBar, MorphingTransport, FloatingNavBar, MiniPlayer, SwipeTrackRow, LiveAudioChainPill, AGSL Mesh, Shimmer
│               ├── viewmodel/    # AriaAppStateViewModel, HomeViewModel, SearchViewModel, DetailViewModel, StatsViewModel
│               └── screens/      # home/, search/, library/, player/, details/, stats/, settings/, auth/
├── AGENTS.md                     # This file
├── RULES.md                      # Coding, UI, CI, and signing conventions
└── WORKLOG.md                    # Chronological engineering log
```

## Key Technical Notes

- **Why `compileSdk = 37`?** `innertubex-android:v0.11.6` and `okhttp-android:5.5.0` both require `android-37` in AAR metadata checks. `gradle.properties` sets `android.suppressUnsupportedCompileSdk=37.0` for AGP 9.0.0.
- **Why preinstalled `sdkmanager` in CI?** `android-actions/setup-android@v3` fails trying to install the removed legacy `tools` package; `ubuntu-latest` already provides `$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager`.
- **Adding a new setting**:
  1. Add DataStore key (and enum if needed) in `constants/AriaConstants.kt`.
  2. Add field with default to `AriaSettings` in `models/AriaModels.kt`.
  3. Map it in `AriaPreferencesRepository.settingsFlow` (`data/preferences/AriaPreferences.kt`).
  4. Expose it in `SettingsScreen.kt` (matching searchable keywords!).
  5. Consume it cleanly in theme/player/service.
- **Monitoring CI**:
  ```powershell
  git push origin main
  $runId = gh run list --repo 4nx3b/aria --limit 1 --json databaseId --jq '.[0].databaseId'
  gh run watch $runId --repo 4nx3b/aria --exit-status
  gh run view $runId --repo 4nx3b/aria --log-failed
  ```
