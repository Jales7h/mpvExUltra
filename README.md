<div align="center">

<img src="screenshots/app_icon.jpg" alt="mpvExUltra Logo" width="120" style="border-radius: 24px;" />

# mpvExUltra

**A modern, streaming-style local media player for Android — powered by mpv.**

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Jalesh7Dh-dev/mpvExUltra/releases)
[![Built With](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Engine](https://img.shields.io/badge/Engine-mpvEx%20%2F%20libmpv-000000?style=for-the-badge)](https://github.com/Jalesh7Dh-dev/mpvExUltra)
[![Release](https://img.shields.io/github/v/release/Jalesh7Dh-dev/mpvExUltra?style=for-the-badge&color=8A2BE2)](https://github.com/Jalesh7Dh-dev/mpvExUltra/releases)

> **Important:** **mpvExUltra is strictly a local, offline media player.** It does **not** stream, host, or provide any movies, TV shows, or copyrighted content. It only organizes and plays the video files already stored on your device.

</div>

---

## ✨ Screenshots

### 🎬 Movie Details & Adaptive Glowing UI
| Movie Details (Blade Runner 2049) | Home Hero Banner (Jujutsu Kaisen) | Series Seasons & Episodes (Loki) |
| :---: | :---: | :---: |
| <img src="screenshots/detail_movie.jpg" alt="Movie Details - Blade Runner 2049" width="240" /> | <img src="screenshots/home_hero.jpg" alt="Home Hero Banner - Jujutsu Kaisen" width="240" /> | <img src="screenshots/series_seasons.jpg" alt="Series Seasons & Episodes - Loki" width="240" /> |

### 📚 Movies & Shows Library
| Movies Grid | Shows Grid |
| :---: | :---: |
| <img src="screenshots/movies_grid.jpg" alt="Movies Grid" width="240" /> | <img src="screenshots/shows_grid.jpg" alt="Shows Grid" width="240" /> |

### ▶️ Built-in mpv Video Player
<p align="center">
  <img src="screenshots/player_landscape.jpg" alt="Landscape Video Player" width="90%" />
</p>

---

## 🚀 Features

### 🎨 Streaming-Style Local UI
- **AMOLED Black & Adaptive Glow:** Switch between pure `#000000` AMOLED Black mode and poster-driven ambient neon glow.
- **0%–100% Continuous Glow Slider:** Fine-tune background glow strength smoothly across Home, Detail, and Settings screens.
- **Seamless Hero Banner Blending:** Dynamic featured local media with quick **Play** and **Info** actions and smooth offscreen alpha blending.
- **Dedicated Movies & Shows Views:** Automatically separates movies and multi-season series with clean poster grids, ratings, and release years.
- **Season & Episode Navigation:** Organized season selectors and cached episode thumbnails for series.

### 🧠 Smart Metadata & Offline Caching
- **TMDB Metadata Fetching:** Fetches posters, backdrops, ratings, runtime, genres, and episode details for your *local* files (optional internet needed only once for metadata).
- **Manual Match / Data Selection:** Easily fix mismatched titles using the three-dot menu.
- **Fast Local Caching:** Posters and episode thumbnails are cached locally for instant, stutter-free loading.

### 🎞️ Powerful Playback (Powered by mpvEx / libmpv)
- **Hardware Acceleration (`HW+`)** for smooth playback across high-bitrate formats (`.mkv`, `.mp4`, etc.).
- **Full Playback Controls:** Audio track switching, subtitle selection, playback speed, aspect ratio, zoom, screen lock, loop/shuffle, and PiP support.
- **Resume Playback & Auto-Next:** Pick up right where you left off with thin progress indicators and seamless episode transitions.
- **Watched Status Toggle:** Quickly mark movies or episodes as watched/unwatched.

### 📂 Local Library Management & Updates
- **Deep Recursive Scanning & Folder Control:** Add missing folders manually or hide unwanted ones using **Excluded folders**.
- **Quick File Actions:** Rename, Share, and Delete local videos directly from the app.
- **Built-in GitHub Update Checker:** Auto-popup on launch with **Download**, **Deny**, and **Don't show again** options, plus manual check in Settings.

---

## 📥 Installation

1. Go to the [Releases](https://github.com/Jalesh7Dh-dev/mpvExUltra/releases) page.
2. Download the latest signed `.apk` file.
3. Install it on your Android device (enable *Install from unknown sources* if prompted).
4. Grant storage permission so mpvExUltra can detect and play your local videos.

---

## 🛠️ Tech Stack

- **Language:** Kotlin
- **UI Framework:** Jetpack Compose (Material 3)
- **Playback Engine:** `libmpv` (based on [mpvEx](https://github.com/marlboro-advance/mpvEx))
- **Metadata API:** TMDB (The Movie Database)
- **CI/CD:** GitHub Actions (automated builds & signed APK releases)

---

## ⚠️ Disclaimer

This application is an **open-source local video player**. It does not include, host, or link to any media content. Users are solely responsible for the local files stored on their devices. Metadata and artwork are retrieved from TMDB for personal library organization only.

---

## 🙏 Credits

- Built on top of **mpvEx** and **libmpv**.
- Metadata powered by **The Movie Database (TMDB)**.

<div align="center">
  Made with ❤️ by <a href="https://github.com/Jalesh7Dh-dev">Jalesh7Dh-dev</a>
</div>
