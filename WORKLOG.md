# WORKLOG.md — Aria Engineering Log

Chronological record of work performed, architectural decisions, commits, CI runs, and releases.

---

## Round 1 — Initial Build: Aria v1.0.4 (2026-12-27)

### Goal
Build **Aria**, a Material 3 Expressive YouTube Music client for Android, porting exact YouTube Music login & streaming code from `realidkroo/Mochy-Music` and building UI/motion/features from scratch using `mornyeapp/Mornye` as a reference. Push to `4nx3b/aria` with persistent signing and cloud-only CI builds.

### Key Decisions & Discoveries
- Mochy-Music's `main` branch had moved YouTube Music out to an external `.mochypck` module (BYOS commit `5e33fa3f`). Located pre-BYOS parent commit `caf8a8acd3daed510c31bc992038af4d62263008` containing the full `providers/innertube`, `YTPlayerUtils.kt`, `InnerTubeXStreams.kt`, `BotDetectionMitigator.kt`, `SongVersions.kt`, `cipher/`, `potoken/`, `sabr/`, `po_token.html`, and `YouTubePlayReporter.kt`.
- Combined `caf8a8ac`'s complete InnerTube/streaming engine with `main`'s upgraded `YouTubeLoginScreen.kt` (brand account `pageId`/`authUser`/`dataSyncId` + WebView cookie purge) and added `X-Goog-AuthUser` / `X-Goog-PageId` support + `YouTubeAuthHelpers.kt` to `:innertube`.
- Generated persistent 4096-bit RSA release keystore (10,000-day validity) outside the repo and stored signing secrets on `4nx3b/aria`.
  - Public SHA-256: `23:3D:9E:E3:A3:AE:C6:8A:77:72:C5:6F:EE:9E:6E:F2:C2:B6:5E:C2:2E:77:D4:98:53:E3:5E:3E:E7:EB:49:93`
- Stopped local compilation per user instruction; switched strictly to GitHub Actions builds.

### Commits & CI History
- `72b550f` — Initial Aria codebase, Mochy InnerTube/streaming/login port, M3E UI, Room DB, Media3 service, lyrics engine, EQ, stats/Rewind, signing workflow.
  - Run `52084199501` ❌ Failed in `android-actions/setup-android@v3` (legacy removed `tools` package).
- `658e9c5` — Dropped `setup-android@v3`, used preinstalled `$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager` and `setup-java@v5`.
  - Run `52084308211` ❌ Failed in `:app:checkReleaseAarMetadata` (`innertubex-android:v0.11.6` and `okhttp-android:5.5.0` require `compileSdk = 37`).
- `1f007be` — Restored `compileSdk = 37` and installed `platforms;android-37.0` + `build-tools;37.0.0` in CI.
  - Run `52084642382` ❌ Compiled Kotlin cleanly (0 errors); R8 flagged missing optional `com.google.re2j` referenced by `jsoup`.
- `e28bc5a` — Added R8 keep/`-dontwarn` rules for `com.google.re2j`, `kotlinx.serialization`, and `@JavascriptInterface` WebView bridges.
  - Run `52085134526` ✅ **GREEN** (5m 7s) — Released **`v1.0.4`** (`Aria-v1.0.4.apk`, 5.54 MB, `versionCode=4`, V2 SHA-256 verified).

---

## Round 2 — Feature Expansion, Typography, Icons, Motion & Agent Docs (2026-12-27)

### Goal
Add features and UI/UX polish inspired by **Mochy-Music**, **Mornye**, **rukamori/ArchiveTune (`dev`)**, **4nx3b/ArchiveTune**, and **4nx3b/sora-private**, upgrade fonts/icons/typography/animations, and author `AGENTS.md`, `RULES.md`, and `WORKLOG.md`.

### Planned Changes
- **Fonts & Typography**: Bundled SIL OFL 1.1 variable fonts (`google_sans_flex.ttf`, `inter_variable.ttf`, `lexend_variable.ttf`) with selectable font family in Appearance settings, API 26+ `FontVariation` weights, refined negative tracking, and `tnum` numerals.
- **Icons, Motion & Visual Polish**:
  - Shimmer skeleton loading placeholders on Home and detail screens.
  - Rolling/animated `AnimatedContent` track title/artist transitions on Mini Player and Now Playing.
  - Swipe actions on `TrackRow` (swipe right → Play Next, swipe left → Like with spring reveal & haptics).
  - 4 selectable Now Playing backdrop styles (`Ambient Gradient`, `Blurred Cover`, `Dynamic Mesh`, `OLED Black`).
  - Adaptive landscape/tablet two-pane Now Playing (`BoxWithConstraints` `>= 600dp`).
- **New Features**:
  - **Live Audio Chain Pill** & active output route detector (`Speaker`, `Bluetooth`, `Wired`, `USB DAC`) inside Now Playing & Audio Signal Path sheet (inspired by `4nx3b/ArchiveTune` & Mochy `SignalPath`).
  - **Lyrics Sync Offset adjuster** (`-5.0s` to `+5.0s`, quick step pills, reset) + **Manual Lyrics Search** dialog (search LRCLib interactively) + **Copy Lyrics** button (inspired by ArchiveTune).
  - **A–B Section Loop** inside Now Playing (set A/B loop markers & clear).
  - **Offline Track Cache Downloader** (`OfflineCacheManager` fetching resolved YouTube streams into Media3 `SimpleCache` with live progress & offline badge).
  - **Smart Taste Mixes** on Home (`On Repeat`, `Liked Shuffle`, `Recent Gems` built locally from Room stats).
  - **Library Sorting** (`Recent`, `Title`, `Artist`, `Most Played`).
  - **Versioned JSON Backup & Restore** via Android SAF (`BackupRestoreManager` for likes, local playlists, albums, artists, pinned shortcuts, search history, and settings).
  - **Searchable Settings** inline search filter (inspired by `4nx3b/ArchiveTune`).
  - **Attribution** in `AriaApp.kt`, `app/build.gradle.kts`, `res/values/strings.xml`, `README.md`, `NOTICE`, and `AGENTS.md`.
### Commits & CI History
- `4291330` — Bundled OFL variable fonts, 4 player backdrops, Live Audio Chain Pill & route detector, offline cache downloader, A–B section loop, lyrics sync offset & manual LRCLib search, copy lyrics, swipe track actions, shimmer loading, rolling track transitions, Smart Taste Mixes, Library sorting, SAF JSON backup/restore, searchable Settings, credits, `AGENTS.md`, `RULES.md`, `WORKLOG.md`.
  - Run `52087680869` ❌ Failed in `:app:compileReleaseKotlin` (`OfflineCacheManager.kt:74` passed `null` instead of `FileDataSource()` to `CacheDataSource`).
- `6e7c556` — Passed `androidx.media3.datasource.FileDataSource()` as the cache read source in `OfflineCacheManager.kt`.
  - Run `52088008243` ✅ **GREEN** (3m 53s) — Released **`v1.0.6`** (`Aria-v1.0.6.apk`, 6.01 MB, `versionCode=6`, `versionName=1.0.6`, V2 SHA-256 verified identical to `v1.0.4`: `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`).
- **CI Status**: Green. Update installs cleanly in-place over `v1.0.4`.

---

## Round 3 — Native Rust DSP Core, AGSL Shader & Deep Performance Optimizations (2026-12-27)

### Goal
Offload heavy background audio/DSP/effects and artwork palette processing into a minimal, zero-allocation **Rust** crate (`rust/aria_core` → `libaria_core.so`) while keeping all UI in Kotlin/Jetpack Compose. Optimize RAM, GPU, CPU, and battery without sacrificing visual effects or functionality.

### Changes Implemented
- **Rust Native Core (`rust/aria_core/`)**:
  - `Cargo.toml`: `cdylib` targeting `jni = { version = "0.21", default-features = false }`, release profile with `opt-level = 3`, `lto = "fat"`, `codegen-units = 1`, `panic = "abort"`, `strip = true`.
  - `.cargo/config.toml`: explicit 16 KB ELF page-size linker flags (`-Wl,-z,max-page-size=16384`, `-Wl,-z,common-page-size=16384`) for `aarch64-linux-android` and `armv7-linux-androideabi`.
  - `src/dsp.rs`: lock-free `SharedDspParams` atomics; `AudioDspEngine` with 5-band RBJ biquad EQ (`[60, 230, 910, 3600, 14000 Hz]`, Direct Form II Transposed + denormal flushing), 85 Hz bass boost low-shelf, Mid/Side stereo spatializer with 180 Hz mono sub-bass crossover, smooth loudness normalization gain ramping, soft-knee `tanh` limiter, zero-alloc radix-2 256-pt Hann FFT spectrum analyzer, RMS/peak meters, and exact cascaded biquad frequency response evaluation.
  - `src/palette.rs`: fast chroma-weighted HSV artwork quantizer with grayscale detection (removed unused `hue_val_sum` warning).
  - `src/lib.rs`: JNI bindings for `com.aria.music.nativecore.RustCore` including zero-copy in-place PCM-16 processing over `DirectByteBuffer`.
- **Kotlin/Media3/Compose Integration & Optimizations**:
  - `RustCore.kt` + `RustDspAudioProcessor.kt` (zero-copy `BaseAudioProcessor`) + `AudioEffectsManager.kt` (Rust-first with Android AudioEffect fallback) + ProGuard keep rule.
  - `MusicService.kt`: injects `RustDspAudioProcessor` into `DefaultAudioSink` and uses low-RAM tuned `DefaultLoadControl` (`min=15s`, `max=45s`, `playback=1.5s`, `rebuffer=3s`, `backBuffer=10s`, `targetBufferBytes=12MB`).
  - `AriaApp.kt`: Coil 3 `Bitmap.Config.HARDWARE` (API 26+), `ActivityManager.isLowRamDevice` cache scaling (`12%/160MB` vs `20%/256MB`), `onTrimMemory` cleanup (`YTPlayerUtils.trimMemory()`, `PlaybackLogManager.trimMemory()`, `releaseWebViews()`, Coil trim).
  - `ArtworkPalette.kt`: scales to 64×64 and prefers `RustCore.extractArtworkPalette`, falling back to `androidx.palette`.
  - `AudioEffectsSheet.kt`: exact Rust-evaluated cascaded biquad curve using cached `Path()` instances.
  - `AriaEnhancedComponents.kt`: `LiveAudioChainPill` displays `RUST` DSP node; `DynamicMeshBackdrop` uses single-pass AGSL `RuntimeShader` (`layout(color) uniform half4` + `half()` casts + packed `toArgb()` uniforms) on API 33+, paused when backgrounded or in Power Saver mode.
  - `ExpressiveComponents.kt`: `ExpressiveWavySeekBar` and `NowPlayingBarsGlyph` pause infinite animations when backgrounded/paused/Power Saver; reusable `Path()` in seek bar; `Modifier.graphicsLayer` drag translation in Mini Player.
- **CI Pipeline (`.github/workflows/build.yml`)**:
  - Installs `ndk;28.2.13676358`, `dtolnay/rust-toolchain@stable` (`aarch64-linux-android`, `armv7-linux-androideabi`), `Swatinem/rust-cache@v2`, and `taiki-e/install-action@v2` (`cargo-ndk`).
  - Compiles `libaria_core.so` for `arm64-v8a` & `armeabi-v7a` (`--platform 24 --release`), enforces `align 2**14` via `llvm-objdump`, and verifies both `.so` files are bundled in the signed APK.

### Commits & CI History
- `203d598` — Added `rust/aria_core/`, `RustCore.kt`, `RustDspAudioProcessor.kt`, updated `AudioEffectsManager.kt`, `MusicService.kt`, `AriaApp.kt`, `ArtworkPalette.kt`, `AudioEffectsSheet.kt`, `AriaEnhancedComponents.kt` (AGSL `layout(color)` shader + packed `toArgb()` uniforms + lifecycle/Power Saver gating), `ExpressiveComponents.kt` (lifecycle/Power Saver gating on wavy seek bar & EQ glyph, reusable `Path()`, `graphicsLayer` drag), ProGuard keep rule, CI NDK r28c + `cargo-ndk` workflow, and updated `AGENTS.md`, `RULES.md`, `README.md`.
  - Run `52089217840` ❌ Failed in 45s (`cargo-ndk` looks up `Cargo.toml` from CWD instead of `--manifest-path`).
- `031f4b7` — Invoked `cargo ndk` from inside `rust/aria_core` so Cargo metadata and `.cargo/config.toml` load cleanly.
  - Run `52089397984` ✅ **GREEN** (6m 51s) — Released **`v1.0.8`** (`Aria-v1.0.8.apk`, 6,529,096 bytes, `versionCode=8`, `versionName=1.0.8`, V2 SHA-256 verified identical: `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`).
  - Native Rust libs verified in APK with zero warnings and **all 4 `LOAD` segments 16 KB aligned (`align 2**14`)**:
    - `lib/arm64-v8a/libaria_core.so` — 291,928 bytes (286 KB)
    - `lib/armeabi-v7a/libaria_core.so` — 218,488 bytes (214 KB)
- **CI Status**: Green. Update installs cleanly in-place over `v1.0.6` and `v1.0.4`.
- **Release URL**: https://github.com/4nx3b/aria/releases/tag/v1.0.8

---

## Round 4 — Minimal Butter-Smooth Player Redesign, Full Playlist Pagination & Controls, Micro-Transitions (2026-12-27)

### Goal
Applied the newly installed `ui-android-studio` suite (`material-3-expressive-ui`, `jetpack-compose-performance`, `ui-ux-pro-max`) to:
1. Fix remote playlists > 100 songs by paginating every `songsContinuation` token cleanly.
2. Add full sorting, inline search/filter, batch queue/offline actions, share, rename, remove track, and delete confirmation to playlist pages.
3. Redesign Now Playing into a calm, minimal, spacious Material 3 Expressive player and eliminate playback-tick/GPU stuttering.
4. Add crisp spring/fade/morph micro-transitions across navigation, mini player, nav pill, chips, buttons, and lists.

### Changes Implemented
- **Full Playlist Pagination (`DetailAndStatsViewModels.kt`)**:
  - `loadPlaylist()` cancels previous jobs, immediately displays the first ~100 tracks, then loops `YouTube.playlistContinuation(token)` with cycle detection, deduplication (`setVideoId ?: id`), safety caps (50 pages / 5,000 tracks), and `playlistLoadingMore` indicator.
- **Playlist Controls & Options (`AriaConstants.kt`, `DetailScreens.kt`, `PlayerController.kt`, `OfflineCacheManager.kt`, `AriaAppStateViewModel.kt`)**:
  - Added `PlaylistSort` (`Original`, `Title`, `Artist`, `Shortest`, `Longest`, `Reversed`) with spring-morphing sort chips.
  - Added collapsible inline playlist search filter, total duration summary, `Loading full playlist` pill, swipe track actions, `contentType` + `animateItem()` list animations.
  - Added grouped options bottom sheet: Play next, Add all to queue, Save all offline (sequential `cacheTrackSync` so large playlists don't flood connections), Pin/Unpin, Share link (remote), Rename/edit description dialog + remove track button + delete confirmation dialog (local).
- **Minimal Player Redesign & Stutter Elimination (`NowPlayingSheet.kt`, `AriaEnhancedComponents.kt`, `ExpressiveComponents.kt`, `MainActivity.kt`)**:
  - **Zero root tick recomposition**: removed `positionMs` / `durationMs` collection from `AriaRoot` and root `NowPlayingScreen`; isolated them inside `MiniPlayerProgressBar` (using `graphicsLayer { scaleX }`), `PlayerSeekSection`, and `LyricsStage`.
  - **GPU & Compose performance**: `DynamicMeshBackdrop` moved size & color uniforms into `drawWithCache` (only `uTime` updates per frame); `BlurredCoverBackdrop` downsamples cover art to `96×96` before `blur(26.dp)`; `ExpressiveWavySeekBar` switched to `Path.rewind()` with 48dp touch height; `ArtworkStage` uses single `graphicsLayer` (no dynamic shadow re-rasterization during spring animations!); `LyricsStage` and `QueueStage` add `key`, `contentType`, `graphicsLayer`, and `animateItem()`.
  - **Calm minimal hierarchy**: collapse chevron | quiet album/quality label | single `⋯` More button (grouped M3E sheet holding Playlist, Radio, Offline, Share, EQ/Rust DSP, Signal Path, Sleep timer, Speed/Pitch, A–B loop) → generous rounded artwork (swipe next/prev with tilt + double-tap heart burst!) → title/artist + morphing Like heart → isolated wavy seek bar + `tnum` timestamps → airy Shuffle / morphing Transport / Repeat → quiet 3-slot bottom bar (`Lyrics` | Output/Timer/DSP pill | `Queue`).
  - **Adaptive two-pane** layout for wide/landscape screens (`maxWidth >= 600dp`).
- **Micro-Transitions Everywhere**:
  - `NavHost` directional slide+fade transitions honoring `expressiveMotion`, spring+scale Now Playing sheet transition, `ExpressiveFloatingNavBar` expanding label & icon bounce, `ExpressiveMiniPlayer` artwork crossfade / morphing play-pause / drag tilt, spring press-scale on buttons/rows/chips, and active Shuffle/Repeat indicator dots.

### Commits & CI History
- `76bb91c` — Paginated remote playlists > 100 songs via `YouTube.playlistContinuation`, added `PlaylistSort` + inline filter + grouped options sheet + rename/remove/delete + sequential offline playlist caching, redesigned `NowPlayingScreen` (minimal layout, isolated tick leaves, `drawWithCache` AGSL uniforms, 96×96 blurred cover, `Path.rewind()`, zero dynamic artwork shadow, adaptive two-pane), and added micro-transitions across `NavHost`, mini player, nav pill, chips, buttons, and lists.
  - Run `52094502429` ❌ Failed in `:app:compileReleaseKotlin` (2 typos: `album.name` → `album.title`).
- `f5fae01` — Fixed `MediaMetadata.Album.title` references in `DetailScreens.kt` and `NowPlayingSheet.kt`.
  - Run `52094872239` ✅ **GREEN** — Released **`v1.0.10`** (`Aria-v1.0.10.apk`, 6,578,248 bytes, `versionCode=10`, `versionName=1.0.10`, V2 SHA-256 verified identical: `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`, both 16 KB aligned `libaria_core.so` libs bundled).
- **CI Status**: Green. Update installs cleanly in-place over `v1.0.8`, `v1.0.6`, and `v1.0.4`.
- **Release URL**: https://github.com/4nx3b/aria/releases/tag/v1.0.10

---

## Round 5 — Ported Features from Mornye, 4nx3b/ArchiveTune & Sora + Full Skill Audit (2026-12-27)

### Goal
Survey `mornyeapp/Mornye`, `4nx3b/sora-private`, and `4nx3b/ArchiveTune` (respecting `.NO_AI` on `rukamori/ArchiveTune` `dev` by not copying code from it), port concrete standout features cleanly into Aria, and apply audits from all installed `ui-android-studio` skills (`adaptive`, `edge-to-edge`, `jetpack-compose-performance`, `bitmap-memory-analyzer`, `android-permissions-security`, `android-jni-security`, `anr-audit-and-fix`, `r8-analyzer`, `material-3-expressive-ui`, `ui-ux-pro-max`).

### Changes Implemented
- **Rust DSP Schroeder Room Reverb** (`rust/aria_core/src/dsp.rs`, `lib.rs`, `RustCore.kt`, `AudioEffectsManager.kt`): 4 damped parallel comb + 2 all-pass filters per channel stored statically in `.bss` (~56 KB, zero heap allocs, denormal flushing, `nativeSetReverb` clamped `0..1000`).
- **Live Rust FFT Spectrum Visualizer & RMS/Peak VU Meter** (`AudioEffectsSheet.kt`): 16-bar animated spectrum + live RMS/Peak meter with clipping dot using `RustCore.computeSpectrum()` / `getRms()` / `getPeak()`, gated on `isPlaying && motion && !powerSave && RESUMED` (~25 fps, zero GC).
- **Smooth Crossfade (`0–12s`)** (`MusicService.kt`, `SettingsScreen.kt`): single-decoder click-free ramp near track boundaries with zero extra decoder RAM overhead.
- **SponsorBlock Auto-Skip** (`SponsorBlockClient.kt`, `MusicService.kt`, `PlaybackStateBus.kt`): fail-silent LRU-cached skip of `music_offtopic`, `intro`, `outro`, `selfpromo`, and `interaction` segments with subtle snackbar notices.
- **Local Device Audio Library** (`LocalMusicScanner.kt`, `EnumExt.kt`, `MusicService.kt`, `LibraryScreen.kt`, `AndroidManifest.xml`): `MediaStore.Audio.Media` scan on `Dispatchers.IO`, direct `content://` playback through ExoPlayer + Rust DSP, and exact 3-state runtime permission flow (`android-permissions-security` skill: check → rationale dialog → request → App Settings redirect on permanent denial).
- **Home Screen Music Widget** (`widget/AriaMusicWidget.kt`, `res/layout/widget_aria_player.xml`, `res/drawable/widget_bg.xml`, `res/xml/aria_widget_info.xml`): rounded dark Material card with Prev / Play-Pause / Next wired to `MusicService` foreground intents.
- **YouTube Music Deep Links** (`MainActivity.kt`): handles `music.youtube.com`, `youtube.com/watch?v=...`, `youtu.be/...`, `playlist?list=...`, and `/browse/...` in both `onCreate` and `onNewIntent`.
- **Local Playlist Reordering & Descriptions** (`AriaDao.kt`, `DetailScreens.kt`): persisted `updatePlaylistOrder` transaction + Move Up/Down buttons in Original sort mode + playlist description display.
- **Storage Usage Breakdown** (`AriaAppStateViewModel.kt`, `SettingsScreen.kt`): proportional tonal bar splitting Audio cache vs Artwork cache + total MB.
- **Skill Audit Upgrades**:
  - `bitmap-memory-analyzer`: added `ProcessLifecycleOwner` `ON_STOP` observer in `AriaApp.kt` (defeating foreground-service `TRIM_MEMORY_UI_HIDDEN` suppression).
  - `edge-to-edge`: set `window.isNavigationBarContrastEnforced = false` on API 29+ in `MainActivity.kt`, plus `imePadding()` on `SearchScreen.kt` and `SettingsScreen.kt`.
  - `jetpack-compose-performance`: replaced `O(N²)` `sortedLiked.indexOf(song)` with `itemsIndexed`, added `contentType` & `animateItem()` in `LibraryScreen.kt`, `rememberSaveable` for Library tab/sort.

### Commits & CI History
- `d586b7e` — Ported standout features from Mornye, `4nx3b/ArchiveTune`, and `4nx3b/sora-private` (respecting `.NO_AI` on `rukamori/ArchiveTune` `dev`) + applied `ui-android-studio` skill audits: Rust Schroeder Room Reverb (`dsp.rs`), live 16-bar Rust FFT spectrum visualizer & RMS/Peak VU meter (`AudioEffectsSheet.kt`), single-decoder Crossfade (`0–12s`), SponsorBlock auto-skip (`SponsorBlockClient.kt`), Local Device Audio Library with 3-state permission flow (`LocalMusicScanner.kt`, `LibraryScreen.kt`), Home Screen Music Widget (`AriaMusicWidget.kt`), YouTube Music deep links (`MainActivity.kt`), local playlist reordering & descriptions (`AriaDao.kt`, `DetailScreens.kt`), proportional Storage Usage breakdown (`SettingsScreen.kt`), `ProcessLifecycleOwner` `ON_STOP` memory eviction (`AriaApp.kt`), `isNavigationBarContrastEnforced = false` + `imePadding()`, and `itemsIndexed` / `contentType` / `animateItem()` perf upgrades.
  - Run `52096219523` ✅ **GREEN** (first shot!) — Released **`v1.0.11`** (`Aria-v1.0.11.apk`, 6,695,264 bytes, `versionCode=11`, `versionName=1.0.11`, V2 SHA-256 verified identical: `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`).
  - Native Rust libs verified with all 4 `LOAD` segments 16 KB aligned (`align 2**14`):
    - `lib/arm64-v8a/libaria_core.so` — 341,784 bytes (334 KB)
    - `lib/armeabi-v7a/libaria_core.so` — 267,888 bytes (262 KB)
- **CI Status**: Green. Update installs cleanly in-place over `v1.0.10`, `v1.0.8`, `v1.0.6`, and `v1.0.4`.
- **Release URL**: https://github.com/4nx3b/aria/releases/tag/v1.0.11

---

## Round 6 — ArchiveTune Port Wave 1: Audiophile, Acoustics & Rust DSP Powerhouse (2026-12-27)

### Goal
Execute Wave 1 (Items #1–#7) of the complete `4nx3b/ArchiveTune` porting roadmap: BS.2B Bauer Crossfeed, Bit-Perfect Mode + bidirectional conflict matrix, Spek-style Acoustic Quality Audit (1024-pt Rust FFT spectrogram), 10-band parametric EQ upgrade + JSON copy/import/reset, AutoMix transition modes, local ReplayGain/R128 tag support, and enhanced stream stats with nominal PCM bitrate math.

### Changes Implemented
- **Rust Native DSP (`rust/aria_core/src/dsp.rs`, `lib.rs`, `RustCore.kt`)**:
  - Added lock-free `bit_perfect`, `band_count` (5 or 10), `crossfeed_mode` (`0..4`), `crossfeed_angle_deg` (`30..180`), and `automix_lpf_hz` atomics.
  - Added zero-alloc `.bss` **BS.2B Bauer Crossfeed** stereo delay ring (`MAX_CROSSFEED_DELAY = 96`, exact `SPEAKER` angle, `BS2B` 700 Hz/-4.5 dB/260 µs, `CMOY` 700 Hz/-6.0 dB/260 µs, `JMEIER` 650 Hz/-9.5 dB/280 µs presets).
  - Upgraded EQ engine to support both 5-band (`Q=1.15`) and 10-band (`31..16000 Hz`, `Q=1.41`) while keeping legacy `nativeSetDspParams` / `nativeEvaluateEqCurve` compatibility.
  - Added **AutoMix** one-pole stereo low-pass filter sweep (`150..19500 Hz`) and **Bit-Perfect bypass** (zero sample modification, read-only metering).
  - Extracted shared `fft_in_place` and added zero-alloc **1024-pt Hann radix-2 FFT spectrogram column** (`nativeComputeSpectrogramColumn` with strict JNI length checks).
- **Acoustic Quality Audit (`playback/AcousticAuditor.kt`, `ui/screens/player/AcousticAuditDialog.kt`)**:
  - Bounded 20-second `MediaExtractor` + `MediaCodec` PCM decode strictly on `Dispatchers.IO` (cancellable via `ensureActive()`, always releases codec/extractor, recycles bitmap on dialog dispose).
  - Estimates cutoff kHz (85th-percentile floor walkdown), crest factor dB, and honest verdict (`True Lossless`, `High Quality Lossy`, `Suspected Upscaled`, `Low-Cutoff / Transcoded`).
  - Animated Inferno spectrogram reveal with Y-axis frequency ticks, dashed cutoff line, and metric breakdown — reachable from Signal Path sheet, Player More sheet, and Track Action Sheet.
- **Bit-Perfect Conflict Matrix, AutoMix, ReplayGain & Stream Stats**:
  - `AriaConstants.kt`, `AriaModels.kt`, `AriaPreferences.kt`, `AriaAppStateViewModel.kt`, `AudioEffectsManager.kt`, `MusicService.kt`: atomic bidirectional DataStore conflict matrix, `AutoMixMode` (`Off` / `Crossfade` / `Soft Mix`), bounded 64 KB header scan for `REPLAYGAIN_TRACK_GAIN` / `R128_TRACK_GAIN` in `LocalMusicScanner.kt`, local `MediaExtractor` stream stats probe, `bitDepth`/`channelCount`/`nominalPcmKbps`/`qualityTierBadge`.
  - Updated `AudioEffectsSheet.kt` (Bit-Perfect notice, 5/10-Band toggle, Copy/Import JSON/Reset, BS.2B Crossfeed selector + Speaker Angle slider), `NowPlayingSheet.kt`, `LiveAudioChainPill`, and `SettingsScreen.kt`.

### Commits & CI History
- `0b0ee4a` — Ported ArchiveTune Wave 1 (Items #1–#7).
  - Run `52103072204` ✅ **GREEN** (first shot, ~4m 22s!) — Released **`v1.0.12`** (`Aria-v1.0.12.apk`, 6,744,416 bytes, `versionCode=12`, `versionName=1.0.12`, V2 SHA-256 verified identical: `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`).
  - Native Rust libs verified with all 4 `LOAD` segments 16 KB aligned (`align 2**14`):
    - `lib/arm64-v8a/libaria_core.so` — 352,112 bytes (344 KB)
    - `lib/armeabi-v7a/libaria_core.so` — 272,472 bytes (267 KB)
- **CI Status**: Green. Update installs cleanly in-place over `v1.0.11`..`v1.0.4`.
- **Release URL**: https://github.com/4nx3b/aria/releases/tag/v1.0.12

---

## Round 7 — ArchiveTune Port Wave 2: Lyrics Ecosystem, Translation, Romanization & Export (2026-12-27)

### Goal
Execute Wave 2 (Items #8–#16) of the `4nx3b/ArchiveTune` porting roadmap: expand to 10 lyrics providers, add parallel provider probing UI, 100% offline script romanization, AI/public translation with track-swap discard guard, and SAF `.lrc`/`.txt` export.

### Changes Implemented
- **Shared Parser & Extra Providers (`lyrics/AriaLyricsRepository.kt`, `lyrics/ExtraLyricsProviders.kt`)**:
  - Extracted `AriaLyricsParsers` (`parseLrc`, `parseTtml`, `unescapeXml`).
  - Added **SimpMusic** (`api-lyrics.simpmusic.org/v1/{videoId}`), **YouLyPlus / LyricsPlus**, **KuGou** (search + Base64 LRC), **Unison / PaxSenix** (strict XML prefix guard rejecting HTML/error pages), **Deezer** (optional user ARL cookie), and **Musixmatch** (experimental with anonymous token refresh or user token).
- **Lyrics Provider Probe (`ui/screens/settings/LyricsTestDialog.kt`)**: tests all 10 providers in parallel (8s timeout each) reporting latency ms, line count, sync tier, and config hints.
- **Offline Romanization (`lyrics/LyricsTransliterator.kt`)**: zero-dependency transliteration for Japanese (Hiragana/Katakana + digraphs/sokuon/long vowel), Korean (Hangul decomposition), Cyrillic, Greek, and Devanagari.
- **Translation + Discard Guard (`lyrics/LyricsTranslator.kt`, `AriaAppStateViewModel.kt`, `NowPlayingSheet.kt`)**: supports OpenAI-compatible AI endpoint (user key/model) or public translation fallback; cancels prior job & verifies `lastLyricsVideoId == expectedId` before applying; renders romanized/translated sub-lines neatly inside `LyricsStage`.
- **Export (`.lrc` & `.txt`)**: SAF `CreateDocument` launchers wired in `MainActivity.kt` and `LyricsStage` menu with clean timestamp stripping for `.txt`.
- **Settings (`SettingsScreen.kt`)**: added Offline Romanization toggle, Provider Probe launcher, and Translation / Provider Tokens dialog.

### Commits & CI History
- `f0eeb47` — Ported ArchiveTune Wave 2 (Items #8–#16).
  - Run `52104124340` ✅ **GREEN** (first shot!) — Released **`v1.0.13`** (`Aria-v1.0.13.apk`, 6,777,184 bytes, `versionCode=13`, `versionName=1.0.13`, V2 SHA-256 verified identical: `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`, both `.so` libs bundled).
- **CI Status**: Green. Update installs cleanly in-place over `v1.0.12`..`v1.0.4`.
- **Release URL**: https://github.com/4nx3b/aria/releases/tag/v1.0.13

---

## Round 8 — ArchiveTune Port Wave 3: Library, Discovery, Playlists, Voice & Onboarding (2026-12-27)

### Goal
Execute Wave 3 (Items #17–#25) of the `4nx3b/ArchiveTune` porting roadmap: playlist export (`.m3u8`/`.json`/`.csv`), cross-service URL import, Room v2 playlist tags & filtering, on-device recommendation mixes, voice search, podcasts browse, AI/low-effort content filter, first-run onboarding flow, and dedicated offline downloads manager screen.

### Changes Implemented
- **Playlist Export (`data/backup/PlaylistExportManager.kt`)**: `.m3u8`, `.json`, and RFC-escaped `.csv` exports via SAF for both local and remote playlists.
- **Cross-Service Playlist Importer (`data/importer/PlaylistImporter.kt`)**: parses YouTube Music, Deezer API, Spotify public embed (`__NEXT_DATA__`), Apple Music, Tidal, and Qobuz metadata, matching tracks onto YouTube Music into a new local playlist with live progress updates.
- **Playlist Tags & Room v2 Migration (`AriaEntities.kt`, `AriaDatabase.kt`, `AriaDao.kt`, `AppModule.kt`)**: added `tag` column with explicit non-destructive `MIGRATION_1_2` (`ALTER TABLE playlists ADD COLUMN tag TEXT NOT NULL DEFAULT ''`), tag chip filtering in `LibraryScreen.kt`, and preset/custom tag editor in `DetailScreens.kt`.
- **On-Device Recommendations & AI Filter (`data/recommendation/RecommendationEngine.kt`, `HomeScreen.kt`, `SearchScreen.kt`)**: recency-weighted Heavy Rotation, Forgotten Favorites, and Top Artist Essentials mixes generated strictly on-device from Room history/likes, plus toggleable low-effort filter (`sped up`, `slowed + reverb`, `nightcore`, `karaoke`, `8D`, `AI cover`, etc.).
- **Voice Search & Podcasts (`SearchScreen.kt`)**: `RecognizerIntent` mic button inside the search pill (with graceful fallback when unavailable) and `FEmusic_podcasts` browse shortcut card.
- **Onboarding & Downloads (`OnboardingScreen.kt`, `DownloadsScreen.kt`, `MainActivity.kt`)**: 3-step M3E onboarding (replayable from Settings → About) and searchable offline Downloads Manager with live progress bars, Play All, remove single, and clear all.

### Commits & CI History
- `a4e4a8d` — Wave 3 implementation (also staged standalone Wave 4 helpers `AriaCrashHandler.kt`, `CanvasMotionArtwork.kt`, `AodPlayerOverlay.kt`).
  - Run `52105077716` ❌ Failed in 49s (`remember(...)` inside `LazyListScope` in `LibraryScreen.kt`).
- `cd93e35` — Hoisted `distinctTags` and `visiblePlaylists` `remember(...)` calls out of `LazyListScope` in `LibraryScreen.kt`.
  - Run `52105561067` ✅ **GREEN** — Released **`v1.0.15`** (`Aria-v1.0.15.apk`, 6,809,952 bytes, `versionCode=15`, `versionName=1.0.15`, V2 SHA-256 verified identical: `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`, both `.so` libs bundled).
- **CI Status**: Green. Update installs cleanly in-place over `v1.0.13`..`v1.0.4`.
- **Release URL**: https://github.com/4nx3b/aria/releases/tag/v1.0.15

---

## Round 9 — ArchiveTune Port Wave 4: Player Styles, Backdrops, Canvas, AOD, Icons & Diagnostics (2026-12-27)

### Goal
Execute Wave 4 (Items #26–#33): 7 selectable artwork styles, 8 backdrops, Canvas-style motion artwork, burn-in-safe AOD OLED mode, double-tap gesture customizer, UI scale & tablet two-pane override, `activity-alias` app icon switcher, uncaught exception crash/diagnostics bundle export, and 4×2 wide home screen widget.

### Changes Implemented
- **7 Player Styles & 8 Backdrops (`PlayerStyles.kt`, `NowPlayingSheet.kt`)**: `Aria Minimal`, `Flamingo`, `BitChord`, `Vinyl Turntable` (grooves + spinning spindle gated on playback/motion/Power Saver/RESUMED), `SimpMusic`, `Spatial`, `Vertical Card`; backdrops: `Ambient`, `Dynamic Mesh`, `Blurred Cover`, `OLED Black`, `Album Aurora`, `Monochrome`, `Static Tint`, `Apple Gradient`.
- **Canvas Motion & AOD (`CanvasMotionArtwork.kt`, `AodPlayerOverlay.kt`)**: GPU-only Ken Burns drift (zero extra decoder RAM) and pure `#000000` AOD overlay with 30s anti-burn-in pixel shift & double-tap exit.
- **Gestures, UI Scale & Tablet Override (`SettingsScreen.kt`, `MainActivity.kt`)**: configurable double-tap gesture (`Like`/`Lyrics`/`AOD`/`Skip next`/`Off`), `Density` UI scale (`0.85x–1.25x`), and Force two-pane override.
- **Alt App Icons & Wide Widget (`AppIconManager.kt`, `AriaWideWidget.kt`, `AndroidManifest.xml`)**: 4 `<activity-alias>` launcher entries + 4×2 wide AppWidget updated alongside compact widget in `MusicService.kt`.
- **Crash / Diagnostics Bundle (`AriaCrashHandler.kt`, `AriaApp.kt`)**: installs uncaught exception trap writing `aria_crashes/latest_crash.txt` and exports device/ABI/Rust/crash/playback-log bundle via SAF.

### Commits & CI History
- `b55de3c` — Wave 4 implementation.
  - Run `52106652846` ❌ Failed (`CanvasMotionArtwork.kt:64` `Shape` vs `RoundedCornerShape`).
- `7aebb46` — Updated `CanvasMotionArtwork.shape` to `RoundedCornerShape`.
  - Run `52108903270` ✅ **GREEN** — Released **`v1.0.17`** (`Aria-v1.0.17.apk`, 6,828,556 bytes, `versionCode=17`, `versionName=1.0.17`, V2 SHA-256 verified identical: `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`).
- **CI Status**: Green. Update installs cleanly in-place over `v1.0.15`..`v1.0.4`.
- **Release URL**: https://github.com/4nx3b/aria/releases/tag/v1.0.17

---

## Round 10 — ArchiveTune Port Waves 5 & 6: Social, Cloud Sync, Listen Together, Recognition, Multi-Source Router & Platform Integrations (2026-12-27)

### Goal
Complete the final items (#34–#49) of the 49-item `4nx3b/ArchiveTune` porting roadmap: Last.fm, ListenBrainz, Discord RPC, Cloud SAF/WebDAV Sync, Listen Together WebSocket rooms, Music Recognition, Multi-Source Router & connectors, Android Auto browse tree, Cast helper, and Multi-Account Quick Switcher.

### Changes Implemented
- **Scrobbling & Discord (`integrations/LastFmClient.kt`, `ListenBrainzClient.kt`, `DiscordRpcClient.kt`, `MusicService.kt`, `IntegrationsDialog.kt`)**: MD5 `api_sig` Last.fm auth/scrobble/stats dashboard, ListenBrainz `playing_now`/`single` submission, Discord Gateway `wss://gateway.discord.gg` presence updater (user-configured tokens, zero hardcoded secrets).
- **Cloud Backup Sync (`data/backup/CloudBackupManager.kt`, `BackupRestoreManager.kt`)**: zero-dependency Android SDK `DocumentsContract` SAF folder auto-sync (Drive/Dropbox/OneDrive/Nextcloud) + authenticated WebDAV PUT/GET upload & restore.
- **Listen Together (`listentogether/ListenTogetherManager.kt`, `ui/screens/listentogether/ListenTogetherScreen.kt`)**: WebSocket room join/create, live playback sync broadcast/receive, chat edit/delete/pin, and kick moderation compatible with `4nx3b/ArchiveTune/listentogether-server`.
- **Music Recognition (`recognition/MusicRecognizer.kt`, `ui/screens/recognition/MusicRecognitionDialog.kt`, `AndroidManifest.xml`)**: 5s PCM16 mic capture behind exact 3-state `RECORD_AUDIO` flow (`android-permissions-security` skill) + configurable AudD/ACRCloud endpoint lookup.
- **Multi-Source Router (`sources/AudioSourceRouter.kt`, `ui/screens/settings/SourcesDialog.kt`)**: reorderable priority list, per-track pinning, JioSaavn, Deezer anonymous catalog, SoundCloud v2, Qobuz/Tidal live instance health tester (`ONLINE` / `DEPRECATED` / `FAILED`), Spotify Web API metadata connector (no DRM spoofing), and Telegram Bot API audio updates helper (TDLib `.so` documented as external optional).
- **Android Auto, Cast & Multi-Account (`MusicService.kt`, `CastHelper.kt`, `AriaPreferences.kt`, `SettingsScreen.kt`)**: `MediaLibraryService.onGetLibraryRoot`/`onGetChildren` browse tree (`Liked Songs`, `Recently Played`, `Playlists`), native Cast settings launcher, and DataStore multi-session quick switcher (`SavedYouTubeSlot`, up to 6 slots).

### Commits & CI History
- `72f4769` — Completed ArchiveTune Waves 5 & 6 (22 files, +2,196 lines).
  - Run `52109804436` ✅ **GREEN** (first shot!) — Released **`v1.0.18`** (`Aria-v1.0.18.apk`, 6,877,724 bytes, `versionCode=18`, `versionName=1.0.18`, V2 SHA-256 verified identical: `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`).
- **Roadmap Status**: **49 / 49** portable features shipped across `v1.0.12` → `v1.0.18`. External hardware/binary extensions (`decent-usb-audio-driver`, `media3-decoder-ffmpeg`, TDLib `.so`, `yt-dlp`, Widevine L1) remain cleanly documented as optional.
- **Release URL**: https://github.com/4nx3b/aria/releases/tag/v1.0.18

---

## Round 11 — Launch Crash Hotfix & Automatic Crash-Log Saver (`v1.0.19`, 2026-12-27)

- **Root Cause**: `HomeScreen.kt` declared duplicate `LazyColumn` key `"smart_mixes"` at lines 329 and 385, crashing instantly on launch for any user with ≥3 recently played songs. Renamed the second section to `"taste_shortcuts"` and converted `chips`, `sections`, and `section.items` to `itemsIndexed` with index-salted keys. Added `-keepclassmembers enum com.aria.music.**` in `proguard-rules.pro`.
- **Auto Crash-Log Saver**: Upgraded `AriaCrashHandler.kt` to mirror settings into lightweight `SharedPreferences` (`aria_crash_prefs`) and automatically write timestamped `aria-crash-<ts>.txt` logs to `Downloads/Aria/` (`MediaStore.Downloads` API 29+ / legacy `Downloads` API 24–28), or a custom persisted SAF folder picked in Settings (plus Reset and Test Save controls). Added `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion="28"`).
- **Commit / CI / Release**: `9c8cea6` → Run `52111981026` ✅ **GREEN** → **`v1.0.19`** (`Aria-v1.0.19.apk`, `6,894,144` B, V2 SHA-256 `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`).

---

## Round 12 — Sora Port Wave 1: Flagship Player Modes & Studio (`v1.0.22`, 2026-12-27)

- **Items Shipped (#1–#6)**:
  - **iPod Classic Click-Wheel** (`IpodPlayerOverlay.kt`): atan2 circular gesture wheel, haptic detents, `Now Playing` / `Up Next` / `Cover Flow`, 4 metal finishes.
  - **Bedside Nightstand Clock** (`BedsideClockOverlay.kt`): adaptive OLED clock with burn-in drift, brightness dimmer, keep-screen-on, sleep timer chips.
  - **Widgets Pack** (`AriaExtraWidgets.kt`, `AriaWideWidget.kt`): 2×2 Turntable & 4×2 Synced Lyrics widgets + API 26+ `PendingIntent.getForegroundService` fix on Wide widget.
  - **5-Template Lyric Poster Maker** (`LyricsShareDialog.kt`): `Artwork`, `Poster`, `Receipt`, `Midnight`, `Paper`, center/watermark toggles, Save to `Pictures/Aria` + Share PNG.
  - **Inline Music Video Mode** (`VideoModePane.kt`): muted video stream frame-synced to Aria's Rust-processed audio pipeline.
  - **Player Layout Studio** (`PlayerStudioSheet.kt`, `ExpressiveComponents.kt`): `SeekBarStyle` (`WAVY`/`FLAT`/`PILL`/`THICK`), artwork radius slider (`8..40dp`), bottom route pill toggle.
- **Commits / CI / Release**: `0da6864` (nested `/*` KDoc error in CI `52113200488`) → `fc84934` (`screenMode` capture order in CI `52113817984`) → `27c33ab` → Run `52114598484` ✅ **GREEN** → **`v1.0.22`** (`Aria-v1.0.22.apk`, V2 SHA-256 verified below).

---

## Round 13 — Sora Port Wave 2: Pro Audio Lab & Rust DSP (`v1.0.23`, 2026-12-27)

- **Items Shipped (#7–#12)**:
  - **Rust Parametric EQ / AutoEQ** (`rust/aria_core/src/dsp.rs`, `lib.rs`, `ParametricEqParser.kt`): parses AutoEQ/SquigLink/APO `Preamp` + up to 10 `PK`/`LSC`/`HSC` bands; executes zero-alloc RBJ biquads in series.
  - **Rust Pro FX Rack**: lock-free 8D Orbit LFO binaural panner, Mid/Side Stereo Stage Width (`0–200%`), DC-blocked Tube Warmth saturation, gentle feed-forward RMS Bus Compressor, and stereo L/R RMS/Peak atomic meters (`nativeGetStereoMeters`).
  - **Per-Device Audio Profiles** (`DeviceAudioProfiles.kt`, `MusicService.kt`): saves/applies DSP profiles per output class (`Speaker`, `Wired`, `Bluetooth`, `USB DAC`) with optional auto-switch on track transitions.
  - **Audio Lab Hub** (`AudioLabScreen.kt`): live L/R meters + approx LUFS + 16-bar FFT spectrum, Pro FX sliders, AutoEQ importer + 3 built-in presets, Per-Device Profiles, linked from Settings → Playback.
- **Commit / CI / Release**: `6d1930c` → Run `52115496663` ✅ **GREEN** (first shot!) → **`v1.0.23`** (`Aria-v1.0.23.apk`, `7,289,370+` B, 16 KB `align 2**14`, V2 SHA-256 `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`).

---

## Round 14 — Sora Port Waves 3 & 4: Lyrics, Overlay, Library Tools & Multi-Profile (`v1.0.25`, 2026-12-27)

- **Wave 3 Items Shipped (#13–#17)**: NetEase Cloud Music & LrcRed providers (**12 total**), `LocalLyricsLoader` (`.lrc` sidecar + bounded 256 KB ID3v2 `USLT` / Vorbis `LYRICS=` scanner), Tap-to-Sync offset inside `LyricsSyncOffsetDialog`, lightweight opt-in `FloatingLyricsService` (`WindowManager` pill guarded by `Settings.canDrawOverlays`), and Lyrics Customizer (center-align, API 31+ inactive GPU blur, line spacing).
- **Wave 4 Items Shipped (#18–#23)**: `SongOverrideStore` (non-destructive title/artist/album/cover/custom-lyrics JSON store), `PlaylistCoverGenerator` (2×2 mosaic + gradient monogram PNGs), `MixItEngine` smart DJ queue builder with artist-spread pass, `ProfileSpaceManager` local spaces with salted SHA-256 PIN lock, `CacheExporter` (granular inspection + export to `Downloads/AriaMusic/`), and `CsvAndSoundCloudImporter` (Spotify/Exportify CSV + SoundCloud link metadata + non-music filter).
- **Commits / CI / Release**: `a207b49` (`floatingActive` `remember` inside `LazyListScope` caught in CI `52116575272`) → `82c8ef0` → Run `52117353256` ✅ **GREEN** → **`v1.0.25`** (`Aria-v1.0.25.apk`, verified persistent V2 SHA-256 `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`).

---

## Round 15 — Sora Port Waves 5 & 6: Recap, CrossMix, LAN Remote, FOSS DLNA, Auto Search, DevSpace & Preset Packs (`v1.0.26`, 2026-12-27)

- **Wave 5 Items Shipped (#24–#28)**:
  - **Aria Rewrap Story Recap** (`ui/screens/recap/RewrapStoryScreen.kt`): 5-slide animated recap deck built locally from Room play history + thermal receipt PNG exporter.
  - **CrossMix Planner** (`crossmix/CrossmixPlanner.kt`): transition mode & duration hint inside Now Playing Signal Path sheet.
  - **Gesture Studio** (`ui/screens/gesture/GestureStudioDialog.kt`): live haptic double-tap test card + swipe track actions toggle.
  - **GitHub Release Updater & Changelog** (`core/updater/AriaUpdater.kt`): checks `4nx3b/aria` releases, compares versions, shows changelog, opens browser download safely.
  - **Voice Play Activity** (`playback/voice/VoicePlayActivity.kt`, `AndroidManifest.xml`): handles `MEDIA_PLAY_FROM_SEARCH` assistant commands.
- **Wave 6 Items Shipped (#29–#34)**:
  - **LAN Remote Control Server** (`link/LanRemoteServer.kt`): opt-in PIN-protected local Wi-Fi HTTP controller (`/` mobile remote, `/api/status`, `/api/playpause`, `/api/next`, `/api/prev`).
  - **FOSS SSDP/DLNA Discovery** (`cast/SsdpDiscovery.kt`): pure-Kotlin UDP multicast `M-SEARCH` scanner (zero GMS required).
  - **Extended Android Auto** (`playback/MusicService.kt`): added `Saved Albums`, `Followed Artists`, and `onSearch` / `onGetSearchResult`.
  - **Developer Space** (`ui/screens/devspace/DevSpaceScreen.kt`): live JVM/native heap, CPU cores, Rust status, crash log viewer, and InnerTube reachability probe.
  - **TV Focus Mode** (`TvFocusModeKey`): wide two-pane layout toggle for Android TV boxes/tablets.
  - **Safe Preset Packs** (`modules/SafePresetPack.kt`): zero-execution JSON export/import replacing arbitrary dynamic DEX `modules/` and external proprietary `muzo/` server.
- **Commit / CI / Release**: `5ff7e80` → Run `52118378708` ✅ **GREEN** (first shot!) → **`v1.0.26`** (`Aria-v1.0.26.apk`, V2 SHA-256 `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`).
- **Roadmap Status**: **34 / 34** Sora features shipped across `v1.0.22` → `v1.0.26` (plus `v1.0.19` launch-crash fix & auto crash-log saver).

---

## Round 16 — Original Aria Kinetic FX System, Pervasive Animations & UI Rebrand (`v1.0.27`, 2026-12-27)

### Goal
Add pervasive 60/120 fps transitions, animations, and visual effects across every screen and interaction, and replace all borrowed third-party UI chrome/labels with **100% original Aria** frosted-glass, light, and tonal design while preserving all ported features and DataStore enum compatibility.

### Changes Implemented
- **New Original Kinetic FX Engine (`ui/motion/AriaMotionFx.kt`)**:
  - `rememberShouldAnimateFx(active)` gating continuous FX on `LocalExpressiveMotionEnabled && !isPowerSaveMode && Lifecycle.State.RESUMED`.
  - `Modifier.ariaEntrance(index)` upgraded to a zero-subcomposition `Modifier.Node` (`LayoutModifierNode` + `CompositionLocalConsumerModifierNode` + `placeWithLayer` + persistent `Animatable`s).
  - `AriaAmbientHeaderAura` (breathing dual radial light wash drawn in `drawBehind`), `AriaAudioAuraRing` (live Rust-RMS reactive halo at ~25 fps draw-phase only), `AriaSheenBorder` (moving specular sweep in `drawWithCache`), `AriaSparkBurst` (8-particle radial burst on Like/Double-Tap), `AriaRollingText` (vertical spring `AnimatedContent` swaps), `AriaPulseDot` (live pulsing clip/active halo), and `AriaLiquidRibbonBackdrop` (single-pass AGSL `RuntimeShader` on API 33+ with reusable `Path.rewind()` flowing ribbons on API 24–32).
- **100% Original Aria UI & Rebrand** (enum IDs kept intact for safe DataStore migration):
  - `IpodPlayerOverlay.kt`: replaced retro hardware shell with futuristic frosted-glass **Aria Rotary Deck** (`Deck` / `Queue` / `Orbit` modes, orbital progress arc, luminous rotating tick marks, `AriaLiquidRibbonBackdrop`, `AriaAudioAuraRing`, `AriaSheenBorder`).
  - `AriaConstants.kt`: rebranded `PlayerBackdropStyle` (`Fluid Mesh`, `Soft Bokeh`, `Monolith`, `Velvet Aurora`, `Graphite`, `Tonal Mist`, `Liquid Ribbon`) and `PlayerStyle` (`Aria Signature`, `Prism Glass`, `Kinetic Halo`, `Obsidian Disc`, `Atelier Frame`, `Aurora Stage`, `Editorial`).
  - `PlayerStyles.kt`: `APPLE_GRADIENT` now renders `AriaLiquidRibbonBackdrop`; `StyledArtworkFrame` integrates `AriaAudioAuraRing` and `AriaSheenBorder`.
  - Scrubbed remaining borrowed UI strings in `NowPlayingSheet.kt` (`"Aria Rotary Deck"`), `SettingsScreen.kt` (`"Playback & Audio DSP"`, `"Social, Sync, Cast & Tools"`, `"Connected to YouTube Music"`), and `ListenTogetherScreen.kt` (while preserving honest OSS attribution in `About Aria` / `strings.xml` / `README.md` and actual API name `SimpMusic`).
- **Pervasive Motion & Visual Polish Across Every Screen**:
  - `ExpressiveComponents.kt`, `AriaEnhancedComponents.kt`: `AriaSheenBorder` on Mini Player, Floating Nav Pill, and `LiveAudioChainPill` (`matchParentSize()`); morphing `TrackRow` selection corners; animated `AriaBrandEmblem(breathing = true)`; spring press-scale on section header pills.
  - `NowPlayingSheet.kt`, `BedsideClockOverlay.kt`: `AriaSparkBurst` on Like & double-tap heart burst, `AriaRollingText` header badges, `AriaPulseDot` DSP indicator, `AriaSheenBorder` status pill, pulsing bedside colon + subtle ambient OLED aura + sheen tile.
  - `HomeScreen.kt`, `SearchScreen.kt`, `LibraryScreen.kt`, `DetailScreens.kt`: `AriaAmbientHeaderAura` headers, staggered `ariaEntrance` reveals, focus sheen on Search pill, `itemsIndexed` + salted `key` + `contentType` hardening on Search results, `AriaRollingText` Liked count, scroll-driven `graphicsLayer` parallax artwork on Album/Artist/Playlist headers, and spring corner-morphing filter/tab chips.
  - `AudioLabScreen.kt`, `AudioEffectsSheet.kt`, `SettingsScreen.kt`, `MainActivity.kt`: `AriaAmbientHeaderAura`, `AriaSheenBorder` on live meter cards & Settings search bar, `AriaPulseDot` clip indicators, soft glowing stroke under the EQ curve, `expressivePressScale` on Settings rows, and scale+slide+fade `NavHost` transitions.

### Commit, CI & Release
- `351f00b` → Run `52119961118` ✅ **GREEN** (first shot!) → **`v1.0.27`** (`Aria-v1.0.27.apk`, `7,420,606` B, `versionCode=27`, `versionName=1.0.27`).
- Persistent V2 Signer SHA-256 verified identical: `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`.
- Bundled Rust DSP libs: `lib/arm64-v8a/libaria_core.so` (`364,944` B), `lib/armeabi-v7a/libaria_core.so` (`277,488` B).
- Release URL: https://github.com/4nx3b/aria/releases/tag/v1.0.27

---

## Round 17 — UI Preset System, Sheen/Gradient Removal, Artwork Sizing & Lyrics Redesign (`v1.0.28`, 2026-12-27)

### Goal
Introduce an extensible UI Preset selector in Settings (starting with **Material 3 Expressive** locking Google Sans Flex, Expressive motion & springs ON, and dynamic wallpaper color ON by default), remove all animating border lines (`AriaSheenBorder`) and the Settings background aura, add Now Playing artwork thumbnail sizing, redesign the player lyrics screen for minimal M3E clarity, and fix grouped card indices in Settings.

### Changes Implemented
- **Extensible UI Preset Architecture (`AriaConstants.kt`, `AriaModels.kt`, `AriaPreferences.kt`, `AriaTokens.kt`, `AriaTheme.kt`, `MainActivity.kt`)**:
  - Added `AriaUiPreset` enum (`MATERIAL_3_EXPRESSIVE` with `lockedFont = AppFont.GOOGLE_SANS_FLEX`, `lockedExpressiveMotion = true`, `defaultDynamicColor = true`, `defaultFloatingBlur = true`, `defaultArtworkScalePct = 100`), `UiPresetKey`, and `LocalAriaUiPreset`.
  - Enforced effective preset rules inside `AriaPreferencesRepository`, `AriaTheme`, and `MainActivity` `NavHost` transitions so upgrading users immediately receive M3E defaults regardless of legacy DataStore flags.
  - Added **Design Preset** picker group in `SettingsScreen.kt` and hid `Font family` and `Expressive motion & springs` rows when locked by the active preset.
- **Removed Animating Borders & Settings Gradient**:
  - Removed `AriaSheenBorder` definition from `AriaMotionFx.kt` and removed all 10 call sites (`AriaEnhancedComponents.kt`, `ExpressiveComponents.kt`, `AudioLabScreen.kt`, `AudioEffectsSheet.kt`, `BedsideClockOverlay.kt`, `IpodPlayerOverlay.kt`, `NowPlayingSheet.kt`, `PlayerStyles.kt`, `SearchScreen.kt`, `SettingsScreen.kt`).
  - Removed `AriaAmbientHeaderAura` from `SettingsScreen.kt` for a clean solid M3E tonal background.
- **Artwork Thumbnail Size Customization (`ArtworkScalePctKey`, `PlayerStyles.kt`, `PlayerStudioSheet.kt`, `NowPlayingSheet.kt`, `SettingsScreen.kt`)**:
  - Added `artworkScalePct` (`65%–110%`, default `100%`) with spring-animated width reflow inside `StyledArtworkFrame` and sliders + Reset buttons in both Player Studio and Settings → Appearance.
- **Redesigned Lyrics Stage (`NowPlayingSheet.kt`)**:
  - Replaced the 3-icon toolbar and cramped `DropdownMenu` with a minimal tappable provider pill + single `MoreHoriz` trigger opening a grouped M3E `ModalBottomSheet`.
  - Added `CompositingStrategy.Offscreen` + `BlendMode.DstIn` top/bottom vertical fade mask, generous vertical padding (`top = 56.dp, bottom = 72.dp`), `27.sp * fontScale` active typography with distance-based opacity falloff (`1.0 / 0.48 / 0.30 / 0.18`), and a floating **Sync to current line** recenter pill driven by `derivedStateOf`.
  - Fixed smart-cast safety (`val nonNullLyrics = lyrics?.takeIf { it.lines.isNotEmpty() }`) and exact `groupedItemShape` indices/counts across Appearance and Playback in `SettingsScreen.kt`.

### Commit, CI & Release
- `58e7132` → Run `52139838224` ✅ **GREEN** (first shot!) → **`v1.0.28`** (`Aria-v1.0.28.apk`, `7,128,374` B, `versionCode=28`, `versionName=1.0.28`).
- Persistent V2 Signer SHA-256 verified identical: `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`.
- APK File SHA-256: `7b22ec925d8c319b3fb881afad5c701fc0a1e309564ab48fefcc190b6bc3955a`.
- Bundled Rust DSP libs (all 8 `LOAD` segments 16 KB aligned `align 2**14`): `lib/arm64-v8a/libaria_core.so` (`364,944` B), `lib/armeabi-v7a/libaria_core.so` (`277,488` B).
- Release URL: https://github.com/4nx3b/aria/releases/tag/v1.0.28

---

## Round 18 — Material 3 Expressive 2.0 Overhaul (`v1.0.30`, 2026-12-29)

### Goal
Research official **Material 3 Expressive** Jetpack Compose `1.5.0-alpha18` APIs and open-source M3E music clients (e.g., PixelPlayerOSS, Rhythm, Lune, NomaTune) and perform a massive, cohesive Material 3 Expressive overhaul across the entire app strictly inside the `MATERIAL_3_EXPRESSIVE` preset.

### Changes Implemented
- **New Official M3E Component Kit (`ui/components/M3ExpressiveKit.kt`)**:
  - `M3EShapes`: `@Composable` lazy-backed organic shape getters using official `MaterialShapes.*.toShape()` (`Cookie9Sided`, `Cookie6Sided`, `Cookie4Sided`, `Clover4Leaf`, `SoftBurst`, `VerySunny`, `Sunny`, `Flower`, `Heart`, `Arch`, `Pill`, `Oval`) + deterministic `decorativeFor(index)`.
  - `M3EConnectedChoiceGroup`: official `ToggleButton` + `ButtonGroupDefaults.connected*ButtonShapes()` + `ConnectedSpaceBetween`.
  - `M3ESplitPlayButton`: official `SplitButtonLayout` + `SplitButtonDefaults.LeadingButton` / `TrailingButton` with spring-rotating chevron and dropdown menu.
  - `M3EBadgeIconTile`, `M3EWavyProgressBar` (`LinearWavyProgressIndicator`), and `M3EKpiCard` (oversized `tnum` metric + organic corner silhouette).
- **Editorial Typography & Core Chrome (`AriaTheme.kt`, `ExpressiveComponents.kt`, `MainActivity.kt`)**:
  - Increased editorial display contrast (`displayLarge` `52sp/-1.6sp`, `displayMedium` `38sp/-1.1sp`, `headlineLarge` `32sp/-0.8sp`, `headlineMedium` `26sp/-0.55sp`).
  - Widened `ArtImage(shape: Shape)` so any `MaterialShapes.*.toShape()` drops directly in.
  - Upgraded `ExpressiveMiniPlayer` (`28dp` pill, morphing artwork corners, official `LinearWavyProgressIndicator` at bottom edge while playing — zero `AriaSheenBorder`), bumped `ExpressiveFloatingNavBar` to `68dp` toolbar proportions, and adjusted `floatingPadding` (`168.dp`/`94.dp`).
- **Screen-by-Screen Overhaul (15 files, +970 / −453 lines)**:
  - `HomeScreen.kt`: `Cookie9Sided` account avatar, `VerySunny` guest banner tile, official **`HorizontalCenteredHeroCarousel`** (`Made for you` Smart Mixes) + **`HorizontalMultiBrowseCarousel`** (`Jump back in`) using `maskClip`, `SoftBurst`/`Clover4Leaf` taste bento cards, and `Cookie9Sided` artist masks.
  - `SearchScreen.kt`: `displayLarge` header, `58dp` pill search bar, `VerySunny` Podcasts tile, dynamic **M3 palette tonal color-block** mood/genre bento grid with rotated `MaterialShapes` silhouettes (zero hardcoded neon gradients), and `Cookie9Sided` artist results.
  - `LibraryScreen.kt`: `Heart`-masked Liked Music hero card + `M3ESplitPlayButton`, `M3EConnectedChoiceGroup` sort bar on Liked tab, grouped tonal playlist cards with `Cookie4Sided` icon tiles, and `Cookie9Sided` followed artists.
  - `DetailScreens.kt`: `M3ESplitPlayButton` on Album & Playlist heroes, grouped tonal track containers (`groupedItemShape`) inside Album detail.
  - `NowPlayingSheet.kt`, `AudioEffectsSheet.kt`, `AudioLabScreen.kt`: `Cookie4Sided` active pane toggle morph, `M3EConnectedChoiceGroup` for `5-Band`/`10-Band` EQ, and `SoftBurst`/`Clover4Leaf` section badges in Audio Lab.
  - `StatsAndRewindScreen.kt`, `DownloadsScreen.kt`, `OnboardingScreen.kt`, `SettingsScreen.kt`: `M3EConnectedChoiceGroup` on Stats period / Theme mode / Audio quality / Stream backend / AutoMix, `M3EKpiCard` bento metrics, `Cookie9Sided` top artists & preset checkmark, official `LinearWavyProgressIndicator` for active downloads, grouped tonal lists, preset-aware Onboarding (`Cookie9Sided`/`SoftBurst`/`VerySunny` hero badges, hiding locked font picker), and `Cookie4Sided` icon tiles across clean solid Settings rows.

### Commits, CI & Release
- `f1a1a3b` → CI `52488777445` ❌ (`MaterialShapes.*.toShape()` requires `@Composable` context in `M3EShapes`).
- `4d125cc` → CI `52489667704` ✅ **GREEN** → **`v1.0.30`** (`Aria-v1.0.30.apk`, `7,161,142` B, `versionCode=30`, `versionName=1.0.30`).
- Persistent V2 Signer SHA-256 verified identical: `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`.
- APK File SHA-256: `d22abb0b376b61b06586bcdf6b70e5d88ab5a626114e5896afa55374b49bd6b0`.
- Bundled Rust DSP libs (all 8 `LOAD` segments 16 KB aligned `align 2**14`): `lib/arm64-v8a/libaria_core.so` (`364,944` B), `lib/armeabi-v7a/libaria_core.so` (`277,488` B).
- Release URL: https://github.com/4nx3b/aria/releases/tag/v1.0.30

---

## Round 19 — Reactive M3E Motion Engine & Micro-Interactions Overhaul (`v1.0.31`, 2026-12-29)

### Goal
Add smooth transitions, spring physics, micro-interactions, and live audio-reactive Material 3 Expressive elements across every major screen and control — keeping strict zero-subcomposition `Modifier.Node` / draw-phase performance, zero `AriaSheenBorder` lines, clean solid Settings surface, and `MATERIAL_3_EXPRESSIVE` preset locks intact.

### Changes Implemented
- **New Reactive Motion Engine (`ui/motion/M3EReactiveMotion.kt`)**:
  - `Modifier.m3ePressSquish(interactionSource, pressedScale)`: zero-subcomposition `ModifierNodeElement` + `LayoutModifierNode` + `CompositionLocalConsumerModifierNode` applying tactile squash-and-stretch springs strictly in `placeWithLayer`.
  - `rememberLiveRustRms(active)`: non-delegated ~25 fps smoothed Rust RMS `State<Float>` gated on `rememberShouldAnimateFx` (playing + motion enabled + battery saver off + lifecycle `RESUMED`).
  - `M3EAudioReactiveBars`: live multi-band FFT equalizer strip driven directly by `RustCore.computeSpectrum(...)` in the Draw phase (zero recomposition per audio frame).
  - `M3EAudioReactivePolygonHalo`: rotating/breathing `MaterialShapes` polygon backdrop reactive to live Rust RMS.
  - `M3EReactivePlaybackRipple`: concentric tonal pulse waves radiating behind focal transport buttons on live Rust RMS peaks.
  - `M3EInteractiveMorphChip`: corner-morphing filter/sort/tab pill (`22dp` ↔ `12dp`) with selection bounce pop, `m3ePressSquish`, damped color shift, and `TextHandleMove` haptic detent.
  - `M3ELikedHeartBurst`: Like heart with spring pop, playful `-14° → +10° → 0°` tilt wiggle, radial ring ripple, 8-particle `AriaSparkBurst`, and haptic feedback.
  - `M3EAnimatedCounter`: rolling tabular-numeral (`tnum`) `AnimatedContent` readout.
  - `Modifier.m3eFloatIdle(...)`: calm vertical breathing float for hero emblems, empty states, and onboarding badges.
- **Core Chrome & Navigation (`MainActivity.kt`, `ExpressiveComponents.kt`, `M3ExpressiveKit.kt`)**:
  - Underlying `Scaffold` depth-scales (`0.94f`) and dims (`0.62f`) smoothly when Now Playing expands; `FloatingBottomScrim` slides cleanly via spring `AnimatedVisibility`.
  - `NowPlayingBarsGlyph` upgraded to live `M3EAudioReactiveBars`.
  - `ExpressiveMiniPlayer`: `m3ePressSquish`, live haptic swipe threshold snap crossing `±115f` before release, and expanding live `M3EAudioReactiveBars` beside Play when active.
  - `ExpressiveFloatingNavBar`: `m3ePressSquish`, spring icon scale (`1.12f`/`0.94f`), tilt (`-6°`/`0°`), lift (`-1dp`), and haptic detent.
  - `TrackRow`: `m3ePressSquish` + animated left-edge accent bar pill on the current track.
  - `M3EKpiCard`: rolling `M3EAnimatedCounter` numeric display.
- **Screen-by-Screen Reactive Upgrades (14 files, +1,087 / −305 lines)**:
  - `HomeScreen.kt`: scroll-coupled greeting depth fade/lift, press-reactive rotating/scaling `SoftBurst`/`Clover4Leaf` taste cards (`InteractiveTasteCard`), `M3EInteractiveMorphChip` mood pills.
  - `LibraryScreen.kt`: `M3EInteractiveMorphChip` tabs, floating `Heart` badge (`m3eFloatIdle`), rolling `M3EAnimatedCounter` saved-song count.
  - `SearchScreen.kt`: focus-lifting search pill (`1.016f`) with tilted search icon (`-12°`), `M3EInteractiveMorphChip` filters, `m3ePressSquish` Podcasts banner, mood/genre bento cards with press-rotating/scaling `MaterialShapes` silhouettes (`+28°`).
  - `NowPlayingSheet.kt`: `M3ELikedHeartBurst`, `M3EReactivePlaybackRipple` around Play/Pause, spring spin pops on Shuffle (`+180°`) and Repeat (`+360°`), live Rust RMS bass-breath scale (`1.0f..1.032f`) + haptic detent on artwork swipe, `m3ePressSquish` + icon tilt/scale pop on pane toggles.
  - `DetailScreens.kt`: collapsible `StickyDetailTopBar` (`derivedStateOf` scroll trigger) on Album, Remote Playlist, and Local Playlist; `M3EInteractiveMorphChip` sort chips; `PushPin` `45° → 0°` rotation lock-in across Artist/Album/Playlist; `m3ePressSquish` on option rows.
  - `StatsAndRewindScreen.kt`: spring-animated daily bar chart growing smoothly from `0f` to `1f` on period change/open (draw-phase read), `animateDpAsState` width-morphing Rewind story dots.
  - `AudioLabScreen.kt`: live `M3EAudioReactivePolygonHalo` (`SoftBurst`) behind Live Signal Meters icon, `m3ePressSquish` on AutoEQ import and device profile Save/Apply actions.
  - `DownloadsScreen.kt`: `m3eFloatIdle` empty-state `Cookie4Sided` badge, `m3ePressSquish` Play All button.
  - `OnboardingScreen.kt`: `m3eFloatIdle` on Steps 1–3 hero badges, `animateDpAsState` step indicator width morph.
  - `SettingsScreen.kt`: `AnimatedContent` checkmark pop on selected preset card, `m3ePressSquish` across switch & action rows (zero sheen borders, clean solid surface preserved).

### Commits, CI & Release
- `b6ce03a` → CI `52491980716` ✅ **GREEN** (first shot!) → **`v1.0.31`** (`Aria-v1.0.31.apk`, `7,177,526` B, `versionCode=31`, `versionName=1.0.31`).
- Persistent V2 Signer SHA-256 verified identical: `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`.
- APK File SHA-256: `c524efa150af38008a99d7f86f07cd800654eee5233764a8a4d292220cd95ccf`.
- All 8 ELF `LOAD` segments verified 16 KB aligned (`align 2**14`).
- Release URL: https://github.com/4nx3b/aria/releases/tag/v1.0.31

---

## Round 20 — Preset-Scoped M3E Player/Queue/Lyrics Redesign, 2026-Style Video Rewind & Daily Listening Contrast Fix (`v1.0.33`, 2026-12-29)

### Goal
Completely redesign the **Now Playing Player, Queue page, and Lyrics page** strictly for `AriaUiPreset.MATERIAL_3_EXPRESSIVE` with rich animations, transitions, icons, and live audio-reactive elements; rebuild **Rewind** in Listening Stats as a cinematic **2026 YouTube Music Recap-style video story**; and fix the **Daily listening** text visibility issue.

### Changes Implemented
- **New Preset-Scoped M3E Player Suite (`ui/screens/player/M3EPlayerRedesign.kt`, wired in `NowPlayingSheet.kt` strictly when `settings.uiPreset == AriaUiPreset.MATERIAL_3_EXPRESSIVE` across phone and wide/tablet layouts)**:
  - `M3EReactiveBackdropOrbs`: smooth live Rust RMS-breathing ambient color clouds in draw phase.
  - `M3EPlayerTopChrome`: breathing handle pill, circular tonal Collapse & spinning More (`90°`) buttons, and interactive context/quality pill with live 3-band `M3EAudioReactiveBars`.
  - `M3EArtworkStage`: rotating/breathing `Cookie9Sided` + `SoftBurst` halos respecting `artworkScalePct` (`65%–110%`), swipe parallax + live haptic detent (`±140f`) + directional skip-chevron cue pills, live Rust RMS bass-breath scale, double-tap spark burst + `MaterialShapes.Heart` bloom.
  - `M3EMetadataDeck`: editorial title marquee, artist/album links, `M3ELikedHeartBurst` inside tonal pill, and subtle 14-bar live Rust FFT ribbon hovering above the seek bar while playing.
  - `M3EConnectedTransportDeck`: official M3E connected weight-shifting Prev/Play/Next (`CircleShape` ↔ `16dp` / `24dp` morph), concentric `M3EReactivePlaybackRipple` waves behind Play/Pause, flanking Shuffle (`+180°`) and Repeat (`+360°`, `RepeatOne` pop) tonal `Cookie4Sided` active chips.
  - `M3EBottomDock`: floating tonal pill housing Lyrics, dynamic Output/Timer/Speed pill with Rust DSP dot, and Queue with unread dot badge + `Cookie4Sided` active morph.
  - `M3ELyricsStage`: airy uncluttered redesign with source pill + pulse dot, single `MoreHoriz` grouped options sheet, slim `2.5dp` lyric progress hairline, active left accent rail + live RMS horizontal glow, word-by-word karaoke sweep, `Flower` + 5-bar live instrumental break visualizer, spring tap-to-seek haptics, `BlendMode.DstIn` edge fade, and `MyLocation` floating recenter pill.
  - `M3EQueueStage`: editorial header with rolling `M3EAnimatedCounter` + remaining duration (`tnum`) + Clear pill, highlighted `NOW PLAYING` hero card with `Cookie9Sided` accent wash & live 4-band FFT bars, separated `UP NEXT` and dimmed `PREVIOUSLY PLAYED` grouped tonal cards (`groupedItemShape`, `animateItem()`), spring reorder/remove controls, and floating `Cookie4Sided` empty state.
- **2026 YouTube Music Recap-Style Video Story (`ui/screens/stats/Rewind2026Story.kt`)**:
  - Auto-advancing 6.2s story reel with multi-segment animated top progress bars, tap left/right navigation, press-and-hold pause (`0.975f` scale), play/pause & close controls, and signed parallax `HorizontalPager` tilt/scale/fade transitions.
  - `RewindKineticVideoBackdrop`: smooth drifting dual-orb mesh + floating bokeh particle dust + color transitions per chapter.
  - 7 keepsake chapters: **Opening Title (`26` badge)**, **Digital Ticket Stub** (perforated dashed tear line + animated minute counter), **#1 Track** (Ken Burns slow zoom + `SoftBurst` badge + play count stamp), **#1 Artist** (`Cookie9Sided` mask + spinning `VerySunny` ring + `TOP FAN` stamp + share `%`), **Interactive Scratch-Off / Tap-to-Reveal Trivia** (shimmering foil drag/tap reveal with haptics + `AriaSparkBurst`), **Top 5 Countdown** (staggered spring proportional bars), and **Shareable 2026 Recap Poster** with mini daily sparkline and `1080×1920` PNG exporter via `FileProvider` (`cacheDir/rewind_cards/`).
- **Daily Listening & KPI Contrast Fix (`StatsAndRewindScreen.kt`, `M3ExpressiveKit.kt`)**:
  - Fixed `M3EKpiCard` label color from `onSurfaceVariant` to `accentColor.copy(alpha = 0.84f)` so contrast stays crisp on `primaryContainer`/`secondaryContainer`/`tertiaryContainer` dynamic palettes.
  - Wrapped `StatsAndRewindScreen` in explicit `MaterialTheme.colorScheme.background`, set explicit `color`/`contentColor = MaterialTheme.colorScheme.onSurface` on all cards & headings, added peak/avg pill (`onPrimaryContainer` on `primaryContainer`), full-height capsule tracks behind bars, auto-strided X-axis day numbers, and interactive bar tap readout with `M3EAnimatedCounter`.

### Commits, CI & Release
- `484ec18` → CI `52493958474` ❌ (`M3EPlayerRedesign.kt:1429` implicit `ColumnScope.AnimatedVisibility` receiver inside nested `Box`).
- `d0c6943` → CI `52494875233` ✅ **GREEN** → **`v1.0.33`** (`Aria-v1.0.33.apk`, `7,243,062` B, `versionCode=33`, `versionName=1.0.33`).
- Persistent V2 Signer SHA-256 verified identical: `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`.
- APK File SHA-256: `28db392db222922d95b70bbeec3ade3551fa79cb66ba75490592e235ed05937e`.
- All 8 ELF `LOAD` segments verified 16 KB aligned (`align 2**14`).
- Release URL: https://github.com/4nx3b/aria/releases/tag/v1.0.33

---

## Round 21 — Clean M3E Player Redesign, Ultra-Minimal Lyrics/Queue, 4 Zero-Blur Backdrops, Artwork Style Removal, 3-Style Nav Bar & Live Settings Preview Studio (`v1.0.34`, 2026-12-29)

### Goal
Perform a clean, architectural second redesign of the **Now Playing player** in `AriaUiPreset.MATERIAL_3_EXPRESSIVE`, make **Lyrics** and **Queue** ultra-minimal so ~2× more lines/tracks fit simultaneously, limit M3E backdrops to **4 zero-blur modes** (`Ambient`, `Gradient`, `Follow theme`, `Solid`), **completely remove** the Now Playing artwork style feature and code, add **3 Navigation Bar styles** (`Adaptive`, `Expanded`, `Compact`) with **zero idle button rotation**, and add **real-time Navigation Bar & Mini Player customization with live interactive previews** inside Settings.

### Changes Implemented
- **Removed Artwork Styles & Added Live Chrome Preferences (`AriaConstants.kt`, `AriaModels.kt`, `AriaPreferences.kt`, `SafePresetPack.kt`)**:
  - Completely removed `PlayerStyle`, `PlayerStyleKey`, `AriaSettings.playerStyle`, `SafePresetPack.playerStyle`, and `StyledArtworkFrame` (vinyl/glass/bitchord/simp/spatial/vertical frames).
  - Replaced `PlayerBackdropStyle` with strictly 4 crisp zero-blur modes: `AMBIENT`, `GRADIENT`, `FOLLOW_THEME`, `SOLID` (old saved keys safely fall back to `AMBIENT`).
  - Added `NavBarStyle` (`ADAPTIVE`, `EXPANDED`, `COMPACT`) and 14 live DataStore prefs (`navBarHeightDp`, `navBarCornerPct`, `navBarHorizontalPaddingDp`, `navBarBottomMarginDp`, `miniPlayerHeightDp`, `miniPlayerCornerDp`, `miniPlayerArtCornerDp`, `miniPlayerHorizontalPaddingDp`, `miniPlayerGapDp`, `miniPlayerShowProgress`, `miniPlayerWavyProgress`, `miniPlayerShowPrevNext`, `miniPlayerShowLiveBars`).
- **Clean Backdrop Engine & Single Artwork Frame (`PlayerStyles.kt`)**:
  - `PlayerBackdropLayer` renders strictly the 4 zero-blur backdrops with `isPlayerBackdropLight` driving seamless light/dark ink contrast across Follow Theme and Solid surfaces.
  - `PlayerArtworkFrame` renders one crisp customizable-radius, customizable-scale (`65%–110%`) frame with GPU Ken Burns drift and smooth crossfade/scale track swaps.
- **Architectural M3E Player + Ultra-Minimal Lyrics & Queue (`M3EPlayerRedesign.kt`, `NowPlayingSheet.kt`, `PlayerStudioSheet.kt`)**:
  - Removed floating artwork polygon halos and reactive backdrop orbs for a serene, modern editorial layout adapting seamlessly to light/dark `inkColor` and `onAccentColor` (including `PlayerSeekSection`).
  - `M3ELyricsStage`: compact `18.5sp / 23.5sp` typography, `10dp` vertical gap, `36dp` single-line header, `1.5dp` hairline progress bar, crisp left `3dp` active rail, word-by-word sweep, 4-bar instrumental break glyph, `BlendMode.DstIn` edge fade, and compact `"Sync"` recenter pill — fits ~2× more lyrics simultaneously.
  - `M3EQueueStage`: slim `36dp` header, compact `34dp` Now Playing strip, high-density upcoming/played rows (`2dp` gap, compact `28dp` reorder/remove buttons) — fits ~2× more tracks simultaneously.
  - `PlayerStudioSheet`: removed Artwork Frame picker and narrowed backdrop selector to the 4 `M3EConnectedChoiceGroup` modes.
- **3-Style Upright Navigation Bar & Customizable Mini Player (`ExpressiveComponents.kt`, `MainActivity.kt`)**:
  - `ExpressiveFloatingNavBar`: supports `ADAPTIVE` (active tab expands), `EXPANDED` (all labels visible), and `COMPACT` (icon-only), with live height/corner roundness and **zero idle icon rotation** (`rotationZ` completely removed).
  - `ExpressiveMiniPlayer`: live height, card corner, artwork corner, progress visibility/wavy toggle, optional Previous button, and live FFT bars toggle.
  - `MainActivity.kt`: computes dynamic `floatingPadding` directly from live chrome dimensions so lists never clip.
- **Live Interactive Settings Studio (`ui/screens/settings/SettingsChromeStudio.kt`, `SettingsScreen.kt`)**:
  - Clean solid tonal Settings section with clickable Home/Search/Library preview tabs, live Play/Pause preview toggle, Reset button, Navigation Bar style selector + sliders, and Mini Player sliders + switches updating both preview and real bottom chrome instantaneously.
  - Removed `"Now Playing artwork style"` card and switched `"Now Playing backdrop"` to the 4 zero-blur modes (`M3EConnectedChoiceGroup`).

### Commits, CI & Release
- `bb7fc16` → CI `52501541061` ✅ **GREEN** (first shot!) → **`v1.0.34`** (`Aria-v1.0.34.apk`, `7,226,678` B, `versionCode=34`, `versionName=1.0.34`).
- Persistent V2 Signer SHA-256 verified identical: `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993`.
- APK File SHA-256: `f0fabe257965876484aaf3733d2c37bd58e533d7ed3b0616b266bba6fa3a8f96`.
- All 8 ELF `LOAD` segments verified 16 KB aligned (`align 2**14`).
- Release URL: https://github.com/4nx3b/aria/releases/tag/v1.0.34
