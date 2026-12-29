<div align="center">
  <img src="docs/assets/walkman-banner.svg" alt="Walkman — Retro-Futuristic Audiophile Music Player by FCGRE" width="100%" />

  <h3>Retro-Futuristic Audiophile Music Player for Android</h3>

  <p>
    Custom <strong>32-bit Float DSP</strong> &middot; <strong>8 Live Themes</strong> &middot; <strong>English &amp; فارسی (Pixel Fonts)</strong> &middot; <strong>Tidal / Spotify / iTunes Tag Sync</strong> &middot; Native <strong>FLAC / CUE / M3U8</strong>
  </p>

  <p>
    <img src="https://img.shields.io/badge/v2.0.0-FCEE0A?style=flat-square&label=Release&labelColor=0D111C" alt="Release v2.0.0" />
    <img src="https://img.shields.io/badge/Android%207.0%2B-FF2A3B?style=flat-square&logo=android&logoColor=white" alt="Android 7.0+" />
    <img src="https://img.shields.io/badge/Kotlin%202.5-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.5" />
    <img src="https://img.shields.io/badge/Compose%20M3-00F0FF?style=flat-square&logo=jetpackcompose&logoColor=070910" alt="Jetpack Compose" />
  </p>
  <p>
    <img src="https://img.shields.io/badge/32--Bit%20Float%20DSP-E63946?style=flat-square" alt="32-Bit Float DSP" />
    <img src="https://img.shields.io/badge/8%20Live%20Themes-5CE4FF?style=flat-square&labelColor=03090E" alt="8 Live Themes" />
    <img src="https://img.shields.io/badge/Bilingual%20EN%20%7C%20FA-00F0FF?style=flat-square&labelColor=0D111C" alt="English and Persian" />
    <img src="https://img.shields.io/badge/MIT-2EA043?style=flat-square&label=License" alt="MIT License" />
  </p>

  <p>
    <a href="#-download"><strong>Download</strong></a> &middot;
    <a href="#-themes"><strong>Themes</strong></a> &middot;
    <a href="#-highlights"><strong>Highlights</strong></a> &middot;
    <a href="#-dsp-pipeline"><strong>DSP</strong></a> &middot;
    <a href="#-build--release"><strong>Build</strong></a>
  </p>
</div>

---

## 📦 Download

Signed standalone `.apk` builds are published automatically in **[GitHub Releases](../../releases)**:

| ABI | Package & Recommended Devices |
| :--- | :--- |
| **arm64-v8a** | `Walkman-v*-arm64-release.apk`<br />**Recommended** — Modern 64-bit Android phones & tablets |
| **armeabi-v7a** | `Walkman-v*-armeabi-v7a-release.apk`<br />Legacy 32-bit Android devices |

> Every release embeds the version tag in APK filenames and includes `SHA256SUMS.txt` for checksum verification.

---

## 📸 Screenshots

<div align="center">
  <img src="docs/assets/screenshots-showcase.svg" alt="Walkman Screenshots — Deck Ember, Deck Cyberpunk, 32-Bit DSP Console, and StandBy Desk Mode" width="100%" />
</div>

---

## 🎨 Themes

Every theme dynamically transforms the entire Deck, backdrop gradient, panels, artwork vignette, waveform, visualizers, blurred popups, and navigation bar with WCAG 2.1 (`>= 4.5:1`) contrast guarding:

<div align="center">
  <img src="docs/assets/themes-showcase.svg" alt="Walkman Themes — Replaced Ember, Cyberpunk, Katana Cyan, CRT Phosphor, AMOLED Black, Cover Neon, Classic Silver" width="100%" />
</div>

| Theme | Tag | Visual Style |
| :--- | :---: | :--- |
| **Replaced Ember** | `EMBER` | Signature sodium-vapor orange (`#FF6A00`) & warm amber (`#FFB020`) |
| **Cyberpunk** | `CYBER` | Iconic yellow (`#FCEE0A`) & electric cyan-blue (`#00F0FF`) on deep Night City slate |
| **Katana Cyan** | `KATANA` | Electric cyan (`#00F0FF`) & neon magenta (`#FF2E93`) rain |
| **CRT Phosphor** | `CRT` | Vintage oscilloscope green (`#39FF14`) terminal |
| **AMOLED Black** | `AMOLED` | Pure `#000000` OLED black for maximum contrast & power saving |
| **Classic Silver** | `SILVER` | Brushed titanium/aluminum daytime light theme with adaptive system bars |
| **Cover Neon** | `AUTO` | High-precision 36-hue-bucket palette extracted from cover art (vivid, pastel, jewel, & **Monochrome B&W Noir**) |
| **iDROID MGSV** | `iDROID` | Cool aqua-cyan (`#5CE4FF`) & ice-blue (`#B8F4FF`) wireframe hologram, radar backdrop, L-shaped targeting reticles, `TAPE XX` logs & digital sonar UI beeps |

---

## ⚡ Highlights

### 🎛️ 32-Bit Float / 64-Bit Double DSP Core
- **Custom DSP Default + Pure Direct Toggle:** Launches with Walkman's **Custom DSP** engine engaged by default (neutral resting badge); toggle **Pure Direct** anytime for bit-transparent bypass (highlighted in glowing cyan).
- **Interactive 20 Hz–20 kHz Response Curve:** Combined logarithmic graph showing the **10-band Biquad Graphic EQ** alongside the overlaid **5-band Parametric AutoEQ** compensation curve with touch-drag sculpting and custom named presets.
- **Mastering-Grade Audio Processing:**
  - Ratio-scaled **Blackman-Harris polyphase sinc** anti-aliasing (`DspResampler`).
  - **BS2B / Bauer ITD (~260 µs)** headphone crossfeed for natural speaker-like stereo imaging.
  - **4× Inter-Sample Peak (ISP) look-ahead limiter**, Night Mode RMS DRC, tape saturation, stereo width, balance, and mono downmix.
  - **2nd-order noise-shaped TPDF dither** for clean `PCM_16BIT` output, plus live **Momentary LUFS** metering in the DSP Core Live Signal card.
- **Dolby Atmos, Spatial Audio & TWS AutoEQ:** Automatic zero-permission route profiling for Samsung One UI, Xiaomi HyperOS/MIUI, and Android 12L+ `Spatializer`, plus calibrated AutoEQ profiles for **QCY T13 Pro**, **Galaxy Buds3 Pro**, **Redmi Buds 5/6 Pro**, and **Sony WF-1000XM5**.

### 🎧 Bluetooth Earbuds Battery %
- Real-time connected earbuds/headset battery level (`ACTION_BATTERY_LEVEL_CHANGED` + permission-guarded `BLUETOOTH_CONNECT` lookup) displayed on the **Deck codec header**, **DSP Core Live Signal card**, and **Settings** (gracefully hidden when unavailable or denied).

### 🌐 Full Persian (`fa`) Localization & Font Style Engine
- Complete **English / فارسی (RTL)** localization with instant per-app locale switching (`AUTO / ENG / فارسی`) and `LTR`-locked waveforms, FFT, and meters.
- Built-in **Persian Font Style** selector in Settings powered by verified static non-variable `.ttf` fonts (full Persian ligatures, zero fallback):
  - **Hybrid (`AUTO`):** `Lalezar` + `Vazirmatn`
  - **Pixel (`PIXEL`):** `Unixel` + `Sorena Pixel`
  - **Modern (`MODERN`):** `Sahel Bold` + `Vazirmatn`

### 🏷️ Metadata, Online Tag Sync & Native File Management
- **Tidal / Spotify / iTunes Auto-Fetch:** One-tap online metadata and high-resolution cover art sync (`OnlineMetadataFetcher`) with Songlink/Odesli resolution for **Tidal** (`1280×1280`), **Spotify** (`640px`), **iTunes**, **Deezer**, and **MusicBrainz**.
- **In-File Tag Writer (`ID3v2.3` & `FLAC`):** The **Write to audio file** toggle defaults **ON** inside the Tag Editor, embedding edits and cover art directly into MP3/FLAC headers via Scoped Storage (`MediaStore.createWriteRequest`).
- **Batch Tag Editor & Native Deletion:** Multi-select batch editing of shared tags/covers, plus Scoped Storage **Delete from Device** cascading cleanly across Room FTS4, playlists, favorites, bookmarks, and the active queue.

### 🔀 Balanced Shuffle, Deck Kinetics & Widgets
- **Recency-Aware Balanced Shuffle (`WalkmanShuffleEngine`):** Deterministic non-repeating queue using Fisher-Yates + artist-spread scoring with a 14-track recency cooldown, multi-attribute diversity (artist/album/folder), and one-tap Queue **Reshuffle**.
- **Interactive Deck & StandBy Mode:** Cover `ART / TAPE` flip, swipe/double-tap gestures, header A-B Loop, Chronos tempo (`0.25x–2.50x`) & pitch (`0.50x–2.00x`), CRT Oscilloscope, Car HUD, Listening Stats, and **4×1 / 4×2 Home Screen Widgets** + **Quick Settings Tile**.
- **LRCLIB Synced Lyrics & Sharing:** Online `.LRC` fetch, persistent per-track timing offset, and shareable `1080×1350` PNG **Cyber Lyrics Cards**.
- **Blurred Popups & Adaptive Tablets:** Hardware-blurred (`RenderEffect`) chamfered popups across all dialogs, side-by-side two-pane List-Detail Vault and dual-column DSP Core on `>= 840dp` screens.

### 🛠️ Reliability, Search & Performance
- **Settings Live Search:** Instantly filter Settings sections and options.
- **Room SQLite + FTS4 Search:** Fast full-text library search, schema exports, self-healing migrations, and instant cold-start playback.
- **On-Device Crash Tombstone (`WalkmanCrashReporter`):** Captures uncaught exception details locally (`filesDir/walkman_last_crash.txt`) with **Copy** and **Clear** controls directly in Settings.
- **Lean APK & Fast Runtime:** Shared **OkHttp 5.5.1** pool, custom lightweight `WalkmanIcons` (no `material-icons-core` or `material-icons-extended`), in-memory favorite cache for zero-disk-read widget syncs, and ART **Baseline Profile**.

---

## 🔊 DSP Pipeline

<div align="center">
  <img src="docs/assets/dsp-pipeline.svg" alt="Walkman 32-Bit Float Audio DSP Signal Pipeline" width="100%" />
</div>

---

## 🛠️ Build & Release

<details>
<summary><strong>📌 Versioning Policy (SemVer)</strong></summary>
<br />

Walkman follows `vMAJOR.MINOR.PATCH` with deterministic Android `versionCode` mapping:

```text
versionName = MAJOR.MINOR.PATCH
versionCode = MAJOR * 10000 + MINOR * 100 + PATCH
# Example: v1.7.0 -> versionCode 10700
```

See [CHANGELOG.md](CHANGELOG.md) for full release notes.

</details>

<details>
<summary><strong>💻 Local Gradle Commands (JDK 21 · SDK 37 · Gradle 9.9.4)</strong></summary>
<br />

```bash
# Debug build
./gradlew :app:assembleDebug

# Standalone arm64-v8a & armeabi-v7a Release APKs
./gradlew :app:assembleRelease -PenableAbiSplits=true

# Unit & Robolectric tests
./gradlew :app:testDebugUnitTest
```

</details>

<details>
<summary><strong>🚀 Automated GitHub Actions & Signing Secrets</strong></summary>
<br />

- **CI (`.github/workflows/ci.yml`):** Runs JVM & Robolectric unit tests and uploads `arm64-v8a` & `armeabi-v7a` debug builds on every push/PR.
- **Release (`.github/workflows/release-apk.yml`):** Publishes versioned, signed `arm64-v8a` & `armeabi-v7a` APKs + `SHA256SUMS.txt` on `v*` tags or manual trigger, extracting notes automatically from `CHANGELOG.md`.

Optional persistent release signing secrets (**Settings → Secrets → Actions**):

| Secret | Purpose |
| :--- | :--- |
| `RELEASE_KEYSTORE_BASE64` | Base64-encoded `.jks` / `.p12` keystore (`upload` alias) |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password for `upload` |

</details>

<details>
<summary><strong>🗂️ Project Architecture & Stack</strong></summary>
<br />

```text
com.example/
├── audio/      32-bit DSP, Biquad EQ, DspResampler, BS2B ITD, LUFS, OutputDeviceProfiler, Media3 Service
├── data/       Room + FTS4 DB, FLAC/CUE/LRC parsers, Tidal/Spotify/iTunes & LRCLIB Fetchers, InFileTagWriter, DataStore
├── model/      Track, Metadata Override, DSP Config, Presets, 8 Theme Modes
├── ui/
│   ├── components/  CyberModalDialog (blurred), Transport & Chronos FX, Lyrics Terminal, HUD
│   ├── icons/       Custom lightweight WalkmanIcons vector set
│   ├── screens/     Deck, Vault (FTS4/Tree/Multi-Select), DSP Console, StandBy Desk, Settings (Search), Scope, Car HUD
│   └── theme/       8-Palette WCAG Theme Engine, Static EN & FA (Hybrid / Pixel / Modern) Fonts
├── util/       HardwareProfile (ULTRA / BALANCED / ECO), WalkmanCrashReporter
├── viewmodel/  StateFlow Deck, WalkmanShuffleEngine, TrackDeletionCoordinator
└── widget/     4×1 Compact & 4×2 Expanded AppWidgets + Quick Settings Tile
```

**Core Stack:** Kotlin 2.5 · Jetpack Compose (Material 3) · AndroidX Media3 · Room + FTS4 · DataStore · OkHttp 5.5.1 · Coil 3 · AppCompat 1.7.1 · Robolectric

</details>

---

<div align="center">
  <p>
    <a href="CONTRIBUTING.md">Contributing</a> &middot;
    <a href="CHANGELOG.md">Changelog</a> &middot;
    <a href="SECURITY.md">Security</a> &middot;
    <a href="LICENSE">MIT License</a>
  </p>
  <sub><strong>WALKMAN</strong> // Engineered by <strong>FCGRE</strong></sub>
</div>
