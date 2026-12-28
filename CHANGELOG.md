# Changelog

All notable changes to **Walkman** are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project strictly adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html) (`vMAJOR.MINOR.PATCH`, with deterministic Android `versionCode = MAJOR * 10000 + MINOR * 100 + PATCH`).

## [2.0.0] - 2026-12-28

### Added
- **Dedicated Accessible Favorites Tab (`VaultBrowseMode.FAVORITES`, `VaultScreen`):**
  - Promoted Favorites directly to the primary Vault browse strip (`FAV (N)`) right next to `TRACKS`, plus a one-tap glowing heart button in the Vault top bar.
  - Added a dedicated Favorites header with track count, total runtime, **Play All**, **Shuffle**, **Queue All**, welcoming empty state, and integrated fast-scroller.
- **Full DSP Preset JSON Export & Import (`DspPresetCodec`):**
  - Added complete JSON serialization/validation covering 10-band GEQ, 5-band Parametric EQ, preamp, stereo width, L/R balance, Mid/Side balance, Bass Mono, tape warmth, sub-bass exciter, side high-shelf, crossfeed, de-esser, loudness contour, sub-sonic filter, limiter, DRC, and ReplayGain mode.
  - Unified SAF document import accepts both Walkman `.json` presets and AutoEQ `.txt` files.
- **Non-Destructive Parametric EQ Solo / Mute Auditioning (`AudioEngineBus`, `CyberDspAudioProcessor`, `DspExtendedControls`):**
  - Added live per-band `S` (Solo) and `M` (Mute) auditioning bitmasks that never overwrite saved presets, reflected live inside the 5-band PEQ audio processor and band tabs with a one-tap clear action.
- **OLED Burn-In Protection (`DeskStandByOverlay`):**
  - Added periodic 9-point `±6 dp` pixel-shift drift (every 45 s) and an idle dimming toggle with `48.dp` accessible pill controls.
- **Enhanced Listening Telemetry (`ListeningStatsCalculator`, `StatsCardRenderer`, `ListeningStatsOverlay`):**
  - Added `7 DAYS` / `30 DAYS` / `ALL TIME` time-window filters, a **Top Albums** leaderboard, and one-tap `1080×1350` PNG stats card sharing via `FileProvider`.
- **Long-Queue Navigation (`QueueScreen`):**
  - Added inline queue search/filter (`title`, `artist`, `album`), a floating **CURRENT** jump button when the active track scrolls out of view, and a subtle 3-bar drag-handle cue alongside the overflow menu.
- **Version 2.0.0 Infrastructure:**
  - Updated `app/src/main/baseline-prof.txt` with new hot-path DSP/UI classes (`BassMonoAndMidSideStage`, `WaterfallSpectrogramCanvas`, `CyberSettingsButton`, `TrackOverridesManagerDialog`, `DuplicateTrackFinder`, `DspPresetCodec`, `ListeningStatsCalculator`, `StatsCardRenderer`).
  - Migrated remaining Compose unit tests to `androidx.compose.ui.test.junit4.v2.createComposeRule`.

### Fixed
- **Vault Fast-Scroller Rewrite (`VaultFastScroller`):**
  - Added bidirectional `LazyListState` sync so the thumb tracks normal finger scrolling smoothly.
  - Replaced competing tap/drag gesture detectors with a unified `awaitEachGesture` handler, proper thumb-height clamping math, `48.dp` touch target width, idle-fade/active-glow feedback, clamped floating letter bubble, and overflow-aware visibility starting at 10 items.

## [1.9.0] - 2026-12-20

### Added
- **2048-Point Stereo Blackman-Harris FFT Visualizer (`RealTimeFft`, `CyberDspAudioProcessor`):**
  - Doubled FFT resolution from `1024` to `2048` points (`23.4 Hz` bin spacing at `48 kHz`) with a 4-term Blackman-Harris window (`-92 dB` sidelobe rejection) and exact coherent-gain calibration.
  - Switched to single-pass Hermitian complex-packed stereo power-spectrum analysis (`x = L + j·R`) so out-of-phase wide stereo mixes and hard-panned instruments never cancel out.
  - Added parabolic peak interpolation, calibrated `-66 dBFS .. -2 dBFS` RTA scaling, faster transient attack, and gravity-accelerated hardware-style peak-hold decay.
- **Audio DSP Upgrades (`CyberDspAudioProcessor`, `DspConfig`):**
  - Added a psychoacoustic **Sub-Bass Harmonic Exciter** (`< 95 Hz` tap generating soft upper-bass harmonics) and a 64-bit **Mid-Side 6.5 kHz Stereo Air/Presence High-Shelf EQ** acting exclusively on the stereo Side channel.
- **ReplayGain Background Scan Queue (`ReplayGainScanCoordinator`):**
  - Wired `ReplayGainScanner` into a coroutine background scanner persisting loudness gains into Room (`cached_tracks.replayGainDb`) and updating live playback gain + UI state.
- **Queue Swipe Gestures & Status Badges (`QueueScreen`, `DeckScreen`):**
  - Added smooth horizontal swipe gestures on queue rows (swipe left to remove, swipe right to move to Play Next) with visual reveals and haptic feedback.
  - Added compact `USB BIT` (active USB DAC direct-rate mode) and `RG ±X.X` (scanned ReplayGain) telemetry badges on the **Deck** header.

### Fixed
- **Batch Sync Dialog Buttons & Progress Bar (`BatchMetadataSyncDialog`, `CyberDialog`, `CyberTacticalButton`):**
  - Added optional `contentPadding` support to `CyberTacticalButton`, comfortable footer spacing (`10.dp`), minimum balanced button widths (`104–132.dp`), and single-line text so `CANCEL`, `START SYNC`, `STOP`, and `DONE` never squish or clip.
  - Removed Material 3's stray right-edge progress dot (`gapSize = 0.dp`, `drawStopIndicator = {}`).
- **Lyrics Terminal Header Alignment (`LyricsTerminalSheet`):**
  - Unified `CARD`, `ONLINE`, `.LRC`, and close `X` buttons to identical `34.dp` bordered visual heights inside accessible `48.dp` touch targets.

### Changed
- **Architecture, Performance & Testing:**
  - Wired `WalkmanAppContainer` directly inside `NeoPlayerApplication` and `KuroDeckViewModel` as the central manual DI root.
  - Added `contentType` hints across all remaining **Audio Vault** `LazyColumn` lists, fixed folder play button `48.dp` touch target, and expanded `baseline-prof.txt` with newly added hot-path classes.
  - Eliminated unused `runCatching` warnings across `CyberPlaybackService`, `CyberDspAudioProcessor`, and `WalkmanHttpClient`, migrated deprecated `flush()` calls in tests to `flush(AudioProcessor.StreamMetadata.DEFAULT)`, and added `VisualizerAndMigrationV19Test` covering FFT accuracy, stereo out-of-phase detection, Sub-Bass Exciter, Mid-Side EQ, and Room v1→v3 migration.

## [1.8.0] - 2026-12-20

### Added
- **Real Predictive Back Animations in Compose (`WalkmanPredictiveBackContainer`):**
  - Added hardware-accelerated `PredictiveBackHandler` transitions with GPU-layer scaling, edge-aware horizontal drift, subtle corner rounding, and spring cancellation recovery across all 6 full-screen overlays (**Settings**, **Lyrics**, **Stats**, **CRT Scope**, **Car HUD**, and **Desk StandBy**) and sub-tab navigation back to **Deck**.
- **Shareable "Now Playing" Poster Card (`NowPlayingCardRenderer`):**
  - Added a one-tap **POSTER** action inside the **Deck** utility strip generating a `1080×1350` themed PNG with album artwork, RTL-safe metadata, codec/sample-rate telemetry pills, live momentary LUFS, and the combined `20 Hz–20 kHz` EQ + AutoEQ response curve shared securely via `FileProvider`.
- **Batch Online Cover Art & Tag Sync (`BatchMetadataSyncDialog` & `BatchMetadataSyncCoordinator`):**
  - Added a backdrop-blurred batch sync dialog in **Audio Vault** with source filtering (`ALL` / `TIDAL` / `SPOTIFY` / `ITUNES`), missing-only toggle, live progress counters, and cancellation.
- **Audio Quality & USB DAC Upgrades (`CyberDspAudioProcessor`, `UsbBitPerfectHelper`, `ReplayGainScanner`):**
  - Added a 1st-order `~15 Hz` **DC-offset high-pass blocker** ahead of saturation/limiting to preserve headroom on asymmetric low-end content.
  - Upgraded **Tape Warmth / Tube Saturation** to **2× oversampling** to reduce high-frequency aliasing harmonics.
  - Added **Android 14+ (API 34) USB DAC Bit-Perfect mixer negotiation** (`AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT`) when Pure Direct and USB Direct Rate are enabled.
  - Added lightweight on-device **EBU R128 ReplayGain scanner** (`ReplayGainScanner`) with pure loudness math and windowed `MediaExtractor`/`MediaCodec` sampling.
- **UI Polish & Large-Library Navigation (`VaultFastScroller`, `WalkmanEmptyOnboardingCard`, `QueueScreen`):**
  - Added draggable **Fast Scroller** rail with haptic ticks and floating section-letter bubble for large libraries (20+ tracks).
  - Added first-run / empty-library **Onboarding Card** in **Audio Vault** with quick actions for permission, folder scanning, and importing files.
  - Added long-press **Drag-to-Reorder** in **Queue** with lift scale/shadow, `zIndex`, and haptic ticks.
  - Added smooth **Ambient Palette Crossfade** animations (`animateColorAsState`) on the root backdrop gradient.
- **Architecture, Stability & Tests (`WalkmanAppContainer`, `LibraryRefreshCoordinator`, `WalkmanUpgradesTest`):**
  - Added lightweight manual DI root `WalkmanAppContainer` (zero reflection / Hilt overhead).
  - Added `SavedStateHandle` in `KuroDeckViewModel` and `rememberSaveable` across **Vault** search/filter/sort/browse state.
  - Added `compose_compiler_config.conf` stability configuration and `contentType` keys on `LazyColumn` lists.
  - Added `androidResources { localeFilters += listOf("en", "fa") }` to strip unused third-party locales from release APKs.

### Changed
- **Unified English Typography Inside Persian Mode (`BilingualTypography`):**
  - Aligned `BilingualTypography` 1:1 with `KuroDeckTypography`: `BODY` now uses `TerminalPixelFontFamily` (`VT323`), `BODY_SMALL` uses `RajdhaniFontFamily`, and English letter-spacing and optical sizing match English mode exactly with no artificial shrinking.
- **Upgraded Library Rescan & Live New-Track Detection (`MediaStoreAudioLoader` & `LibraryRefreshCoordinator`):**
  - Triggered `MediaScannerConnection.scanFile(...)` on manual rescans, filtered `IS_PENDING = 0` on Android 10+, registered a debounced `ContentObserver` (`1800 ms`), and extracted deterministic delta diffing + EN/FA banners.
- **Material 3 1.5 Sliders & Warning Cleanup:**
  - Centralized sliders behind `WalkmanSlider` (`SliderState` with `trackRange`), replaced unused `runCatching` blocks in `MainActivity`, `SettingsCards`, and `WalkmanCrashReporter`, updated `README.md` to `OkHttp 5.5.1`, and bumped CI/Release defaults to `v1.8.0` (`versionCode = 10800`).

## [1.7.0] - 2026-12-18

### Added
- **Bluetooth Earbuds Battery Percentage (`OutputDeviceProfiler` & `AudioEngineBus`):**
  - Real-time connected earbuds/headset battery level monitoring via `BLUETOOTH_CONNECT` (Android 12+) / legacy `BLUETOOTH` (≤ Android 11), `ACTION_BATTERY_LEVEL_CHANGED` broadcast updates, and permission-guarded `BluetoothDevice.getBatteryLevel()` lookup.
  - Displayed gracefully across the **Deck** codec header (`BT XX%`), **DSP Core** Live Signal card (`BUDS XX%`), and **Settings** (with a one-tap permission/refresh card; hidden cleanly when unavailable).
- **Persian Font Style Selector with Static Pixel Fonts (`Unixel`, `Sorena Pixel`, `Sahel`):**
  - Added a live **Persian Font Style** selector inside **Settings** supporting **Hybrid (`AUTO`)**, **Pixel (`PIXEL` — Unixel & Sorena Pixel)**, and **Modern (`MODERN` — Sahel & Vazirmatn)** styles backed by verified static non-variable Persian `.ttf` fonts (full ligatures, zero fallback).
  - Completed remaining Persian translations across `values-fa/strings.xml`.
- **On-Device Crash Tombstone Reporter (`WalkmanCrashReporter`):**
  - Zero-permission uncaught exception recorder writing the latest crash summary (`filesDir/walkman_last_crash.txt`) with version, device, ABI, Android version, and stack trace.
  - Inspect, **Copy**, or **Clear** the latest crash report directly inside **Settings**.
- **Settings Live Search Bar:**
  - Added an instant search bar (`settings_search_input`) at the top of **Settings** to quickly filter sections and preferences.
- **DSP Audio Quality Upgrades (`CyberDspAudioProcessor` & `DspResampler`):**
  - **Ratio-Scaled Anti-Aliasing:** Dynamic Blackman-Harris sinc cutoff scaling based on the exact sample-rate ratio during downsampling.
  - **BS2B / Bauer ITD Crossfeed:** Realistic ~260 µs interaural time-delay ring buffer for natural headphone staging.
  - **4× Inter-Sample Peak (ISP) Look-Ahead Limiter:** Tighter true-peak clipping prevention on loud mastered tracks.
  - **2nd-Order Noise-Shaped TPDF Dither:** Lower audible noise floor on `PCM_16BIT` output.
  - **Momentary LUFS Metering:** Live momentary loudness telemetry published via `AudioEngineBus.momentaryLufs` and shown on the DSP Core Live Signal card.

### Changed
- **Custom DSP Restored as Default & Visual Highlight Swapped:**
  - Restored **Custom DSP (`pureDirectBypass = false`)** as the out-of-the-box default in `DspConfig` and `KuroDeckPreferences`.
  - Swapped resting/active visual state across the **Deck** pill and **DSP Core** card: Custom default rests cleanly neutral, while engaging **Pure Direct** illuminates electric cyan.
- **Tag Editor "Write to Audio File" Improvements:**
  - Removed the `(MP3 / FLAC)` format suffix from the label in both English and Persian strings and defaulted the toggle to **ON (`true`)**.
- **Performance, APK Size & Infrastructure:**
  - Eliminated DataStore disk reads during track transitions in `CyberPlaybackService.syncHomeWidget()` using in-memory `AudioEngineBus.cachedFavoriteIds`.
  - Removed `androidx.compose.material:material-icons-core` by migrating all remaining icon usages to lightweight `WalkmanIcons`.
  - Migrated image loading from Coil 2 (`2.7.0`) to **Coil 3 (`3.1.0`)** with `coil-network-okhttp` backed by the shared OkHttp client pool.
  - Upgraded `androidx.appcompat` from `1.7.0` to `1.7.1` (Play policy validated).
  - Updated ART **Baseline Profile** (`baseline-prof.txt`) with `DspResampler`, `OutputDeviceProfiler`, and `WalkmanCrashReporter`, and bumped default CI / Release workflow tags to `v1.7.0`.

## [1.6.0] - 2026-12-17

### Added
- **In-File MP3 & FLAC Metadata Tag Writer (`InFileTagWriter`):**
  - Added a **Write to Audio File (MP3 / FLAC)** toggle inside the Track Metadata & Cover Editor so edits to Title, Artist, Album, Album Artist, Genre, Year, Track Number, Composer, Comment, and Cover Art can be embedded directly into MP3 (`ID3v2.3` UTF-16LE + `APIC`) and FLAC (`VORBIS_COMMENT` + `PICTURE`) headers.
  - Compliant with Android Scoped Storage using `MediaStore.createWriteRequest` (Android 11+) and `RecoverableSecurityException` consent sheets (Android 10) with zero broad storage permissions.
- **Native Song Deletion (`TrackDeletionHelper` & `TrackDeletionCoordinator`):**
  - Added **Delete from Device** in the Vault track menu and batch **DEL** in multi-select mode with a backdrop-blurred confirmation modal.
  - Cleanly executes Scoped Storage deletion (`MediaStore.createDeleteRequest` / `RecoverableSecurityException` / SAF `DocumentFile`) and cascades removals across Room FTS4 cache, playlists, bookmarks, tag overrides, favorites, and the active playback queue.
- **Interactive 20 Hz–20 kHz Combined EQ + AutoEQ Response Curve (`EqResponseCurveMath`):**
  - Upgraded the DSP Core equalizer graph into an interactive logarithmic `20 Hz–20 kHz` response curve displaying both the active 10-band Graphic EQ and overlaid dashed 5-band Parametric AutoEQ compensation curve, with touch-drag sculpting and a live active-band HUD pill.
- **Classic Silver Metallic Light Theme & WCAG Contrast Guard (`NeoThemeMode.CLASSIC_SILVER`):**
  - Added a brushed titanium/aluminum **Silver Metallic** daytime theme alongside adaptive light/dark Android system bars (`SystemBarStyle`), plus WCAG 2.1 (`>= 4.5:1`) contrast enforcement in `DynamicPaletteExtractor` and `NeoPalettes` so extracted album cover colors always remain readable.
- **4×2 Expanded Home Screen Widget (`WalkmanExpandedWidgetProvider`):**
  - Added a resizable 4×2 Home Screen controller featuring large cover art, codec telemetry, live synced LRC lyric strip, **Shuffle**, **Previous**, **Play/Pause**, **Next**, **Repeat**, and **Favorite** controls.
- **Adaptive Tablet & Foldable Two-Pane Layouts + Performance Infrastructure:**
  - Added side-by-side two-pane List-Detail browsing in **Audio Vault** (Albums / Artists / Folders / Playlists) and a dual-column dashboard in **DSP Core** for `>= 840dp` screens.
  - Wired Coil's image pipeline to share Walkman's **OkHttp 4** pool (`WalkmanHttpClient`), enabled **Room FTS4** hybrid search inside Audio Vault for large libraries, exported Room schema verification (`exportSchema = true`), bundled real **ART Baseline Profile** rules (`baseline-prof.txt`), and automated `.github/workflows/release-apk.yml` release-note extraction directly from `CHANGELOG.md`.

### Changed
- **Fixed True Persian Fonts & Refined English Typography Scale:**
  - Replaced stub font binaries with verified full-glyph (`32/32` Persian letters + Arabic ligatures) TTF families (**Lalezar**, **Rubik**, and **Vazirmatn** Regular/Medium/Bold) so every Persian label, headline, and badge renders natively in Persian without fallback fonts, and fixed `labelMedium` cursive spacing (`0.sp`) when Persian locale is active.
  - Balanced English typography font sizes across headlines, titles, track metadata, and compact badges for sharper visual hierarchy.
- **Recency-Aware Multi-Attribute Balanced Shuffle (`WalkmanShuffleEngine`):**
  - Upgraded the fixed non-repeating shuffle engine with a 14-track **recency cooldown**, multi-attribute windowed diversity scoring (spacing consecutive artists, albums, and source folders), and a one-tap **Reshuffle** button inside the active Queue screen.

## [1.5.0] - 2026-12-16

### Added
- **Full Persian Localization (`fa`) & Tactical Persian Typography Engine:**
  - Translated all UI strings across Deck, Audio Vault, DSP Core, Lyrics Terminal, Tag Editor, Dialogs, and Settings into natural Persian (`res/values-fa/strings.xml`), plus an instant **Language** switcher in Settings (`AUTO / ENG / فارسی`) powered by AndroidX per-app locales (`AppCompatDelegate`).
  - Integrated local Google Fonts **Lalezar** (bold display headings & hero logo), **Rubik** (geometric tactical labels & badges), and **Vazirmatn** (crisp UI & RTL lyrics readability) with zero-letter-spacing cursive safety so Persian ligatures render unbroken while preserving the English tactical visual rhythm, and locked audio meters/FFT/waveforms to `LTR`.
- **Tidal & Spotify Metadata + Cover Art Sync (`OnlineMetadataFetcher`):**
  - Expanded online tag & cover auto-fetch inside the Track Tag Editor with **TIDAL** (`1280×1280` high-res art) and **SPOTIFY** (`640px` official SCdn art) resolution via Songlink/Odesli alongside **iTunes**, **Deezer**, and **MusicBrainz**.
  - Added source filter chips (`ALL / TIDAL / SPOTIFY / ITUNES`) and color-coded provider badges, plus direct Spotify/Tidal/Apple Music track link resolution.
- **Backdrop-Blurred Theme-Matched Popups (`CyberModalDialog`):**
  - Redesigned all popups and dropdown menus (Playback Speed, Sleep Timer, Tag Editor, Bookmarks, AutoEQ Profile Picker, Batch Tag Editor, Playlist Pickers, and Factory Reset) with hardware-accelerated `RenderEffect` background blur (`API 31+` + smooth dimmed scrim fallback) and chamfered cut-corner glass frames tinted by the active theme.
- **Versioned GitHub Release APKs & Performance Infrastructure:**
  - Updated `.github/workflows/release-apk.yml` so built release and debug APK artifacts automatically embed the version tag (e.g., `Walkman-v1.5.0-arm64-release.apk`, `Walkman-v1.5.0-universal-release.apk`).
  - Migrated all network fetches and cover downloads to a shared **OkHttp 4** pool (`WalkmanHttpClient`), upgraded Room database to **v2 with FTS4 full-text track search (`track_fts`)**, added **Baseline Profile Installer** (`androidx.profileinstaller`) for faster cold startup, and replaced `material-icons-extended` with lightweight custom vector definitions (`WalkmanIcons`), trimming release APK size by ~7 MB.

### Changed
- **Pure Direct Audio Default & Visual State Swap:**
  - Set **Pure Direct** bit-transparent bypass (`pureDirectBypass = true`) as the out-of-the-box default so untouched playback preserves native studio dynamics.
  - Swapped the visual identity between Pure Direct and Custom DSP: **PURE DIRECT** now rests in clean matte neutral styling (`PURE DIRECT // REST`), while engaging **CUSTOM DSP** (`EQ + DSP ACTIVE`) illuminates vibrant neon theme accents and active signal indicators across the Deck pill, cassette badge, and DSP Core.
- **High-Precision Multi-Cover Auto Theme (`DynamicPaletteExtractor`):**
  - Upgraded cover extraction to **36-hue-bucket (`10°`) circular smoothing** with dynamic theme-harmonized background slates and broader saturation/luminance classification across **vivid neon**, **pastel soft**, **moody low-key jewel**, and **monochrome B&W noir** album covers.

## [1.4.0] - 2026-12-15

### Added
- **Balanced Non-Repeating Fixed Shuffle Engine (`WalkmanShuffleEngine`):**
  - Replaced random per-skip shuffling with a deterministic, fixed-order shuffled queue combining **Fisher-Yates** unbiased shuffling and **Martin Fiedler's artist-spread algorithm** (the classic Spotify balanced shuffle model).
  - Guarantees every track in the active queue plays **exactly once with zero repeats**, pins the currently playing track at index `0`, spaces out consecutive songs by the same artist, syncs cleanly with the Queue view & notification shade, and restores the exact original linear queue when turned off.
- **Monochrome B&W Noir Auto-Theme & Enhanced Multi-Cover Palette Engine:**
  - Upgraded `DynamicPaletteExtractor` to a 24-hue-bucket, center-weighted analyzer with automatic **Monochrome B&W Noir** detection (`isMonochrome`) for grayscale/black-and-white album art, delivering crisp alabaster white, cool platinum silver, and deep obsidian tones with high legibility across all cover styles.
- **Online Track Metadata & Cover Art Auto-Fetch (`OnlineMetadataFetcher`):**
  - Added one-tap **AUTO-FETCH ONLINE** inside the Track Tag & Cover Editor using the iTunes Search API with automatic MusicBrainz + Cover Art Archive fallback to find and apply track title, artist, album, genre, release year, and high-resolution cover art (saved locally to app storage).
- **Batch Tag & Shared Cover Editor (`BatchTagEditorDialog`):**
  - Added a `TAGS` action to the Vault multi-select toolbar to update Artist, Album, Genre, Year, and shared Cover Art across multiple selected tracks in one step.
- **Custom Named EQ Presets, AutoEQ Text Export & Night Mode DRC:**
  - Save, recall, and delete custom named 10-band EQ presets in DSP Core, export active Parametric AutoEQ settings as shareable `.txt`, and enable **Night Mode // DRC** (gentle 32-bit float RMS dynamic range compression for late-night low-volume listening).
- **Expanded TWS AutoEQ Profiles & Bluetooth Auto-Detection:**
  - Added calibrated 5-band Parametric AutoEQ profiles with automatic Bluetooth detection for **Samsung Galaxy Buds3 Pro**, **Xiaomi Redmi Buds 5 / 6 Pro**, and **Sony WF-1000XM5** alongside existing QCY & reference IEM targets.
- **Retro Cassette Deck View & Deck Cover Gestures:**
  - Added an on-cover `TAPE` / `ART` toggle on the main Deck to switch between Album Art and a live spinning dual-reel retro Cassette Deck, plus cover swipe (Next/Prev), double-tap seek (±step), and vertical fine-volume swipe (`±5%`) with a live floating HUD pill.
- **Cyber Lyrics Card Sharing (`LyricsCardRenderer`):**
  - Select 1–4 lines directly inside the Synced Lyrics Terminal to render and share a styled `1080×1350` PNG Cyber Lyrics Card via Android's share sheet (`FileProvider`).
- **Vault Smart Playlists & Hierarchical Folder Tree Browser:**
  - Added **Recently Added** smart playlist (`RECENTLY ADDED`) alongside Most Played, Lossless/Hi-Res, Recently Played, Forgotten Gems, and Favorites, plus a **FLAT LIST / FOLDER TREE** toggle with nested folder drill-down and interactive breadcrumb navigation.
- **Android System Integrations & Comfort Features:**
  - **OLED Pure Black Mode (`#000000`)** toggle in Settings for zero-glow OLED displays.
  - **Sleep Timer — End of Current Track** mode (`END OF TRACK`) in both the Deck quick dialog and Settings.
  - **Quick Settings Tile (`WalkmanQuickTileService`)** for one-tap Play/Pause directly from the Android notification shade.
  - **Compact 4×1 Home Screen Widget (`WalkmanCompactWidgetProvider`)** featuring album cover artwork, one-tap Favorite toggle, and transport controls.
  - **Volume Button Long-Press Track Skip** (Google Play-compliant via `MainActivity.dispatchKeyEvent`, zero Accessibility permissions): hold Vol+ for Next and Vol- for Previous while short taps adjust volume normally.

## [1.3.0] - 2026-12-15

### Added
- **Dolby Atmos & Android Spatial Audio Support (Bluetooth & Built-in Speakers):**
  - Automatic zero-permission hardware detection for OEM Dolby Atmos / DAX / DAP engines (Samsung One UI, Xiaomi HyperOS/MIUI, and other supported devices) plus Android 12L+ (`API 32+`) `Spatializer` with live state monitoring.
  - Dynamically binds ExoPlayer's active `audioSessionId` and `SPATIALIZATION_BEHAVIOR_AUTO` so system Dolby Atmos engages seamlessly on both Bluetooth headphones/earbuds and built-in stereo speakers (and cleanly bypasses in Pure Direct mode).
  - Includes a persistent **Dolby Atmos / Spatial** toggle and live route badge in Settings, a direct **Open Dolby Atmos / System FX** button on supported devices, live `ATMOS` / `SPATIAL` status badges in Deck & DSP Core, and a `-0.5 dB` Atmos headroom guard to prevent system virtualization clipping.
- **QCY TWS Audio Optimization (QCY T13 Pro First-Class Support):**
  - Added calibrated 5-band 64-bit Parametric AutoEQ profiles for **QCY T13 PRO**, **QCY T13 / ANC**, and **QCY MELOBUDS / HT05** (taming mid-bass boom, lifting recessed vocal clarity, smoothing 6 kHz sibilance, and opening top-end air).
  - Zero-permission automatic Bluetooth headset detection via `AudioDeviceInfo.productName` — surfaces connected QCY earbuds in the Deck HUD & DSP Core, applies a dedicated `-0.8 dB` Bluetooth AAC inter-sample headroom guard, and auto-engages matching QCY AutoEQ + subtle TWS stage crossfeed when Auto Device Profiles are enabled.
- **Samsung One UI & Xiaomi MIUI/HyperOS Performance + Audio Optimizations:**
  - Added automatic OEM hardware profiling (`OemFamily`: `SAMSUNG ONE UI`, `XIAOMI HYPEROS`, `ANDROID NATIVE`) with live status badge and OEM-tailored background battery/autostart guidance in the Hardware Engine card & Diagnostics report.
  - **Samsung Galaxy (One UI / Exynos & Snapdragon):** 160 ms–220 ms PCM AudioTrack buffer floor to eliminate screen-off clicks, `-0.3 dB` UHQ/Dolby Atmos mixer headroom guard, and smart thermal tolerance that prevents premature `THERMAL_STATUS_MODERATE` drops to ECO mode during normal playback.
  - **Xiaomi / Redmi / POCO (MIUI / HyperOS):** 180 ms–240 ms AudioTrack buffer floor + expanded ExoPlayer buffer headroom against aggressive MIUI/HyperOS background scheduler jitter, plus `-0.6 dB` Mi Sound Enhancer headroom guard to eliminate system compressor pumping.
- **Room SQLite Library Index, Multi-Format ReplayGain & Engine Upgrades:**
  - Persistent Room SQLite cache for tracks & lyrics, persistent Shuffle/Repeat state across sessions, multi-format ReplayGain tag parsing (ID3v2, Ogg/Opus R128, MP4/M4A), Float32 / USB DAC direct-rate toggles, and exportable `.txt` Engine Diagnostics.

### Changed
- **Creative Cyber-Tape Deck Music Timeline Redesign:** Rebuilt the Deck waveform scrubber into a recessed cyber-tape rail featuring a live floating scrub HUD bubble (`MM:SS.d · %`), theme-reactive played waveform gradient, magnetic playhead magnification wave, bottom studio micro-ruler calibration ticks, luminous laser playhead reticle, and live telemetry footer (`TAPE // %`, `SEEK // %`, `A⇄B LOOP // %`).
- **Cleaner Visualizer Panel:** Removed the redundant `SCOPE` button from inside the Deck visualizer header for an uncluttered spectrum view (CRT Oscilloscope remains accessible from the Deck tools bar), and added a subtle live `ATMOS` / `SPATIAL` pill when spatial audio is active.
- **Subtle Non-Intrusive CRT Scanline Redesign:** Refined `CrtScanlineOverlay` with ultra-fine hairline scanlines, softer opacity, and a whisper-soft ambient phosphor glide (~24 s cadence) that adds retro depth without distracting from artwork or typography.
- **Header-Integrated A-B Loop Control:** Removed the A-B button from beside the Deck timeline for a cleaner full-width waveform scrubber, and moved one-tap A-B Loop (`A-B -> SET B -> A↔B` + quick clear `×`) directly into its dedicated `A-B | BM` module in the Deck header utility strip.

### Fixed
- **Live Spectrum Visualizer & CRT Oscilloscope Signal Pipeline:**
  - Introduced `WalkmanAudioProcessorChain` so all Media3 audio streams (MP3, AAC, Opus, OGG, 16-bit & 24-bit Hi-Res FLAC) feed `CyberDspAudioProcessor` reliably, restoring responsive 32-band FFT spectrum animation (LED, Bars, Wave, Mirror) and real-time CRT Oscilloscope / Lissajous vectorscope traces.
- **Eliminated Audio Crackling & Static on Affected Tracks:**
  - Fixed unaligned partial-frame byte carryover in 24-bit and mono/multi-channel PCM decoding paths, tightened headroom protection against stacked EQ + AutoEQ + OEM mixer overload, and switched default output to clean 16-bit TPDF-dithered PCM (with 32-bit Float remaining available as an opt-in setting).
- **Desk StandBy Clock Seconds Display:** Fixed the `:ss` seconds indicator wrapping onto two vertical lines by redesigning `DeskClockBlock` with responsive width-scaled `HH:MM`, a crisp single-line recessed neon seconds badge, and exact second-boundary ticker alignment.
- **Zero-Lag Deck Prev/Next Skip Button & Track Transition:**
  - Rebuilt `CyberTransportSkipButton` into a zero-recomposition, single-coroutine GPU kinetic spring with zero per-frame `Path` tessellation.
  - Added optimistic Frame-0 track switching via Media3's live `Timeline` (accurate even with Shuffle enabled), matched `memoryCacheKey` prewarming for instant Coil RAM blitting, deferred heavy asset extraction by 240 ms, and removed per-frame color/flash recompositions during artwork slides.

## [1.2.0] - 2026-12-14

### Added
- **Cyberpunk Yellow-Cyan Theme (`CYBER`):** Iconic Night City yellow (`#FCEE0A`) and electric cyan-blue (`#00F0FF`) theme palette across Deck, Vault, DSP, Visualizer, and navigation bar.
- **Online Synced Lyrics (LRCLIB) & Timing Calibration:** Fetch synchronized `.LRC` (and plain fallback) lyrics directly from LRCLIB inside the Lyrics Terminal, with persistent per-track timing offset (`±0.2s` / `±0.5s`) and reset controls.
- **One-Tap A-B Loop on Deck:** Quick `A-B` / `SET B` / `A↔B` toggle and active range indicator directly on the Deck waveform scrubber.
- **Full-Screen Desk / StandBy Tape Mode (`DESK`):** Keep-screen-on bedside clock and animated dual-reel retro cassette deck with live VU/FFT telemetry in portrait and landscape.
- **M3U8 Playlists & Full JSON Backup / Restore:** Import/export `.m3u8` playlists in Vault and export/restore full app backups (DSP/EQ, theme, playlists, favorites, bookmarks, tag overrides, and folder filters) as `.json` in Settings.
- **Pro Library Management:** Folder blacklist, minimum track duration filter (`OFF / 15s / 30s / 60s`), and Vault multi-select batch toolbar (Queue, Add to Playlist, Favorite).
- **Interactive `WALKMAN` Deck Header:** Tap-reactive chromatic glitch animation, haptic feedback, PCB signal rail, and rotating micro-taglines.

### Changed
- **Background CRT Scanline Pass:** Moved the retro CRT monitor sweep behind album artwork, panels, and buttons, and tuned it for a slower, calmer, less frequent cycle.
- **Silky Track Skipping & Transitions:** Rebuilt skip button animations with zero-recomposition GPU rendering, 512px Coil artwork loading, adjacent cover prewarming, and deferred waveform/palette extraction.

### Fixed
- **Theme Color Propagation:** Resolved cached gradient brushes and hardcoded orange tints in the root backdrop, Deck panels, artwork vignette, Settings backdrop, and navigation bar so all 6 themes apply cleanly everywhere.
- **GitHub Actions Release Signing:** Improved keystore validation and release workflow stability for `v1.2.0`.

## [1.1.0] - 2026-12-13

### Added
- **User-Selectable Playback Speed & Pitch Picker (`0.25x` – `2.50x`):**
  - Replaced the fixed `CHRONOS` toggle with a dedicated **SPEED** control on the Deck and DSP Core opening a precision speed picker dialog (`PlaybackSpeedDialog`).
  - Supports quick preset chips (`0.50x` – `2.00x`), `±0.05x` fine steppers, continuous precision slider, direct exact numeric entry, pitch-shift control (`0.50x` – `2.00x`), one-tap `1.00x` reset, and DataStore persistence across sessions.
- **Instant Cold-Start Library Cache & Silent Background Auto-Rescan:**
  - Hydrates the previously scanned track library immediately on launch from the local binary index cache so tracks are ready to play without waiting.
  - Automatically runs a silent background delta re-scan for newly added or removed audio files without interrupting active playback or flashing blocking scan banners.
- **Expanded Song Metadata & Persistent Cover Art Editor:**
  - Accessible directly from the main **Deck** (`EDIT TAGS` utility chip), **Audio Vault**, and **Signal Queue**.
  - Edit track **Title**, **Artist**, **Album**, pick custom cover art via the zero-permission Android Photo Picker (`PickVisualMedia`), or switch back to Walkman's bespoke cassette cover (`USE WALKMAN COVER`).
  - Locally copies and downscales custom covers into persistent app storage and refreshes Deck, Vault, Queue, Home Widget, and System Media Notification metadata immediately without stopping playback.
- **Strict Semantic Versioning Convention:**
  - Established `MAJOR.MINOR.PATCH` versioning (`v1.1.0`, `versionCode = 10100`).

### Fixed
- **Play Button & MediaSession Reconnection Reliability:**
  - Added automatic `MediaController` disconnect detection, on-demand reconnection, and pending Play/Track/Skip action queuing so tapping Play works reliably on cold start, after background service teardown, at `STATE_ENDED`, or after playback errors.
  - Prevented background library scans from resetting or pausing active playback.
  - Fixed `embedded_art://` URI resolution in `WalkmanBitmapLoader` for system media notifications and lockscreen artwork.

## [1.0.0] - 2026-12-13

### Added
- **32-Bit Float DSP Audio Core (`CyberDspAudioProcessor`):**
  - 10-band parametric biquad equalizer matrix (`BiquadFilter`).
  - Pure Direct bit-exact bypass mode, Pre-Amp Gain staging, Stereo Field Width, Analog Tape Saturation, Headphone Crossfeed, and Soft-Clip Limiter.
  - Chronos time-dilation engine (independent playback speed and pitch shift).
  - MP3 Inter-Sample Peak (ISP) Guard and 4-point Hermite precision interpolation.
- **Retro-Futuristic HUD & Overlays:**
  - Crimson & amber Jetpack Compose Material 3 Deck with pixel typography, custom animated heart control, real PCM waveform scrubber, and live FFT spectrum analyzer (`RealTimeFft`) with Peak Hold and tunable sensitivity.
  - Dedicated CRT Oscilloscope overlay, minimalist Car HUD, Listening Stats overlay, Synced `.lrc` Lyrics Terminal, Tag Editor, and Bookmarks.
  - Mechanical Cassette Home Screen Widget (`widget/`), rich system media notification controls (Shuffle & Repeat), and bespoke multi-resolution fallback cover artwork across Deck, Notification, Lockscreen, Vault, Queue, Mini-Player, and Tag Editor.
- **Audiophile Vault & Parsers:**
  - Native FLAC header parser & metadata cache (`FlacHeaderParser`, `FlacMetadataCache`).
  - `.cue` sheet parser (`CueSheetParser`), `.lrc` lyrics parser (`LrcLyricsParser`), and real PCM waveform extractor (`RealWaveformExtractor`).
  - Local library scanner, codec filtering, instant search, and optional short-clip filter (`<30s`).
- **System Config, Hardware Tiers & Pro Haptics:**
  - Frosted-glass GPU backdrop blur (`Modifier.blur` on API 31+) Settings panel with **FCGRE** PCB creator plate footer.
  - Adaptive and manual Hardware Performance Tiers (`ULTRA`, `BALANCED`, `ECO`) via `HardwareProfile`.
  - Pro Haptic Feedback Engine (`CyberHaptics`) with 4 intensity levels and tactile test pads.
  - CRT scanlines toggle, Keep Screen On, headset auto-pause/auto-resume, double-tap quick seek step, hardware offload toggle, cache purge, and factory reset.
- **GitHub Packaging & Automation:**
  - Opt-in `arm64-v8a` (V8A) & `armeabi-v7a` (V7A) split APK support via `-PenableAbiSplits=true`.
  - GitHub Actions CI (`ci.yml`) and Automated Release Pipeline (`release-apk.yml`) with SHA-256 checksums (`SHA256SUMS.txt`).
