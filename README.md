<div align="center">
  <h1>mpvExUltra</h1>
  <p>A fast, adaptive video player fork of <b>mpvExtended</b> (built on <b>libmpv</b>) with a glowing dynamic UI and instant image loading.</p>

  <p>
    <a href="https://github.com/jodex0edit-ctrl/mpvExUltra/releases/latest">
      <img src="https://img.shields.io/github/v/release/jodex0edit-ctrl/mpvExUltra?style=flat-square&label=Release" alt="Latest Release">
    </a>
    <a href="https://github.com/jodex0edit-ctrl/mpvExUltra/releases">
      <img src="https://img.shields.io/github/downloads/jodex0edit-ctrl/mpvExUltra/total?style=flat-square&label=Downloads" alt="Downloads">
    </a>
    <a href="https://github.com/jodex0edit-ctrl/mpvExUltra/blob/master/LICENSE">
      <img src="https://img.shields.io/github/license/jodex0edit-ctrl/mpvExUltra?style=flat-square&label=License" alt="License">
    </a>
  </p>
</div>

---

## ✨ What Makes mpvExUltra Different

- **Adaptive Glowing UI** — Dynamic color extraction (`HeroColorExtractor`) with a custom theme palette that adapts to your media.
- **Ultra-Fast Image Loading** — Multi-stage prefetching (Wave 1: RAM/Disk for posters, Wave 2: Disk for backdrops) with an ordered fallback chain so hero banners never stay blank.
- **Clean Experience** — Upstream auto-update checks and donation links removed.
- **Minimalist Adaptive Icon** — Clean dark charcoal adaptive icon with monochrome support for Android 13+.
- **Data Continuity** — Retains `app.marlboroadvance.mpvex.ultra` package ID for smooth updates over existing installs.

## 🎬 Core Features

- High-quality video & audio playback powered by `libmpv`
- Material 3 expressive design with AMOLED Dark mode
- Hardware decoding, `gpu-next`, Vulkan, and Anime4K upscaling support
- Picture-in-Picture (PiP) & Background playback
- Gestures (brightness, volume, horizontal swipe to seek, pinch to zoom, hold for multi-speed)
- External subtitle & audio track support with full ASS/SSA styling
- SMB / FTP / WebDAV network streaming and M3U playlist management
- Custom Lua scripts & player button layout customization

## 📥 Installation

1. Go to the **[Releases](https://github.com/jodex0edit-ctrl/mpvExUltra/releases/latest)** page.
2. Download the signed APK for your device:
   - **`mpvExUltra-arm64-v8a-v1.3.2.apk`** — Recommended for most modern Android phones.
   - **`mpvExUltra-universal-v1.3.2.apk`** — Works on all architectures if you're unsure.
3. Install the APK on your device.

> All release APKs are signed and include SHA-256 checksums on the release page.

## Credits

Based on [mpvExtended](https://github.com/marlboro-advance/mpvEx) and [mpv-android](https://github.com/mpv-android/mpv-android).
