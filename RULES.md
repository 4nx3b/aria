# RULES.md — Engineering & Design Rules for Aria

## Build, CI & Signing
- **Cloud-only builds**: Never run `./gradlew` or `cargo` builds locally on the user's PC. Push to `main` and monitor GitHub Actions.
- **Persistent signing**: Never alter `applicationId` (`com.aria.music`), never commit `.jks`/`.keystore`/`.pass` files, and never disable CI signing enforcement.
- **R8 hygiene**: Keep `isMinifyEnabled = true`. When adding libraries using reflection, JNI, `@JavascriptInterface`, or `kotlinx.serialization`, add explicit rules in `app/proguard-rules.pro`.
- **Always verify**: After every CI green build, confirm `apksigner verify --print-certs` reports SHA-256 `233d9ee3a3aec68a7772c56fee9e6ef2c2b65ec22e77d49853e35e3ee7eb4993` and a higher `versionCode`.

## YouTube Music Core (Mochy Fidelity)
- Keep `:innertube` (`com.music.innertube.*`) and `app/src/main/kotlin/com/aria/music/youtube/` aligned with Mochy-Music's proven streaming & auth behavior.
- Never log cookies, `SAPISID`, `poToken`, or full signed stream URLs to diagnostics or Logcat.
- Always clear live Google cookies from global `CookieManager` after saving a WebView login session into DataStore (`YouTubeLoginScreen.kt`).

## Native Rust Core & Performance
- Keep UI in Kotlin/Jetpack Compose; move heavy real-time audio DSP, FFT spectrum analysis, and palette extraction into `rust/aria_core/` (`libaria_core.so`).
- Real-time audio callbacks MUST remain lock-free (`Atomic*` parameters, `try_lock`) and zero-allocation over `DirectByteBuffer` memory. Always flush denormals inside biquad filters.
- All Android `.so` binaries MUST be 16 KB ELF page-size aligned (`-Wl,-z,max-page-size=16384`, verified by `llvm-objdump` showing `align 2**14` in CI).
- Preserve Kotlin fallback paths (`RustCore.isAvailable`) so unsupported ABIs (e.g., emulators) keep working smoothly.
- Keep `com.aria.music.nativecore.**` in `app/proguard-rules.pro`.

## Material 3 Expressive UI & Motion
- Prefer GPU-friendly draw-phase transforms (`Modifier.graphicsLayer`), reusable `Path()` instances, single-pass AGSL `RuntimeShader` (`layout(color) uniform half4` on API 33+), and gate infinite animations on `Lifecycle.State.RESUMED` and `!isPowerSaveMode`.
- Keep Coil 3 cover art on `Bitmap.Config.HARDWARE` (API 26+) with `isLowRamDevice` cache scaling and `onTrimMemory` cleanup.
- Use `MaterialExpressiveTheme` with `MotionScheme.expressive()` and our shared `AriaMotion` spring presets (`spatialFast`, `spatialDefault`, `spatialSlow`, `effects`).
- Respect `LocalExpressiveMotionEnabled` so users can disable heavy motion cleanly.
- Use bundled variable OFL typography (`Google Sans Flex`, `Inter`, `Lexend`) with `tnum` tabular numerals on all durations, counters, track numbers, and chart labels.
- Keep grouped settings cards on the M3E outer `22dp` / inner `6dp` corner radius system (`groupedItemShape(index, count)`).
- Never drop raw placeholder screens or dead buttons — every visible control must perform a real action.
- Prefer filled icons for active/selected states and rounded outlined icons for unselected states.
- Support both compact phone widths and wider tablet/landscape layouts (`maxWidth >= 600dp` two-pane Now Playing).

## Data, Lyrics & Backup
- Keep Room entities backwards-compatible; bump DB version with proper migration if changing existing columns/tables.
- Backup JSON exports MUST carry a `schemaVersion` field and fail gracefully on malformed input without wiping existing local data.
- Keep `AriaLyricsRepository` resilient: network/parse failures in one provider must silently fall through to the next enabled provider.

## Documentation & Commits
- Commit messages follow conventional prefixes: `feat:`, `fix:`, `ui:`, `build:`, `ci:`, `docs:`.
- Update `WORKLOG.md` at the end of every significant change round with exact commit SHA, CI status, and notable decisions.
