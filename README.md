# Creed Music - Native Jellyfin Music Client

<div align="center">
    <img src="screenshots/logo/GithubBanner.png" alt="Creed Music Banner" width="100%">

[![Latest Release](https://img.shields.io/github/v/release/Switchlanez08/Creed-Music?color=blue)](https://github.com/Switchlanez08/Creed-Music/releases)
[![Issues](https://img.shields.io/github/issues/Switchlanez08/Creed-Music)](https://github.com/Switchlanez08/Creed-Music/issues)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)

[Download](#installation) • [Previews](#previews) • [Server Plugin](#works-with) • [Jellyfin Tags](#jellyfin-metadata-tags) • [Icon Packs](#custom-icon-packs) • [All Features](#all-features) • [Support](#support-the-project)

</div>

## Overview

**Creed Music** is an open-source, native Android music and music-video client for **Jellyfin**. Built from the ground up with Jetpack Compose and Material 3, it brings modern streaming visuals to your self-hosted library—featuring **H.264 MP4 animated album covers**, **word-by-word TTML karaoke lyrics**, **integrated music video playback**, and **installable APK icon packs**.

Core library browsing, standard LRC lyrics, music videos, and offline downloads work out of the box with Jellyfin, while animated MP4 covers, TTML lyrics, Essential album tagging, and real-world popularity rankings are powered by the companion open-source **[Creed Music Server Plugin](https://github.com/Switchlanez08/Creed-Music-Server-Plugin)**.

> [!IMPORTANT]
> **Built and tested on Jellyfin 12.4 and Android 13+.** Requires a running Jellyfin server.

---

## Previews

### Animated H.264 MP4 Album Covers 🔌

Bring your Now Playing screen, artist headers, and album pages to life with **looping H.264 MP4 motion artwork** served directly from your Jellyfin server via the [Creed Music Server Plugin](https://github.com/Switchlanez08/Creed-Music-Server-Plugin). Paired with an **Artwork Color Engine**, the player dynamically extracts color palettes to create smooth, adaptive background gradients.

> [!TIP]
> **Seamless Transitions:** Provide **both** a static cover and an H.264 MP4 cover for your artists and albums. For the smoothest visual transition when playback loads, make sure the **static cover is identical to the first frame of the MP4 file**.

<p align="center">
  <img src="screenshots/HomeScreen.jpg" width="30%" alt="Home screen">
  &nbsp;
  <img src="screenshots/NowPlayingScreen.webp" width="30%" alt="Now Playing with H.264 MP4 animated cover">
  &nbsp;
  <img src="screenshots/AlbumDetailScreen.webp" width="30%" alt="Album detail with motion cover">
</p>

### Word-by-Word TTML Karaoke Lyrics 🔌

Follow every syllable in real time with **TTML timed-text lyrics** powered by the [Creed Music Server Plugin](https://github.com/Switchlanez08/Creed-Music-Server-Plugin), complete with smooth scrolling, vocal alignment, and instant tap-to-seek. Standard **LRC** and plain lyrics are also supported out of the box without the plugin.

<p align="center">
  <img src="screenshots/LyricsNowPlayingScreen.webp" width="30%" alt="Word-by-word TTML synced lyrics">
  &nbsp;
  <img src="screenshots/ArtistDetailScreen.webp" width="30%" alt="Artist detail screen">
  &nbsp;
  <img src="screenshots/LibraryHubScreen.jpg" width="30%" alt="Library screen">
</p>

### Integrated Music Videos

Watch your Jellyfin **Music Videos** directly inside the Now Playing screen with scrub controls or expand into a dedicated fullscreen video player—complete with artist and album page integration, offline downloads, and local desktop casting *(Beta)* over Wi-Fi.

<p align="center">
  <img src="screenshots/MusicVideoLibraryScreen.jpg" width="30%" alt="Music videos library">
  &nbsp;
  <img src="screenshots/MusicVideoNowPlayingScreen.jpg" width="30%" alt="Fullscreen music video player">
  &nbsp;
  <img src="screenshots/DownloadedLibraryHubScreen.jpg" width="30%" alt="Offline downloads manager">
</p>

### New Releases, Live Radio & Instant Search

Explore fresh additions and popular tracks in the **New** tab, tune into your tagged streams in the **Radio** tab, and find songs, albums, artists, or playlists instantly with **Search**.

<p align="center">
  <img src="screenshots/NewMusicScreen.jpg" width="30%" alt="New music tab">
  &nbsp;
  <img src="screenshots/RadioScreen.jpg" width="30%" alt="Radio tab">
  &nbsp;
  <img src="screenshots/SearchScreen.jpg" width="30%" alt="Search tab">
</p>

---

## Works With

* **[Jellyfin Server](https://jellyfin.org) (12.4+):** Required for core library browsing, audio streaming, music videos, playlists, LRC lyrics, and offline downloads.
* **[Creed Music Server Plugin](https://github.com/Switchlanez08/Creed-Music-Server-Plugin)** *(Open Source)*: Companion Jellyfin server plugin required for **H.264 MP4 animated album covers**, **word-by-word TTML lyrics**, **album & artist descriptions and bios** (including artist *From* origin and *Born* dates fetched from Apple Music with fallback to MusicBrainz), automatic **Essential album tagging**, **explicit content rating detection** (scanning iTunes advisory tags to set track ratings to `explicit` and album ratings to `R`), and **Last.fm popularity rankings**.
* **[Music Tags Plugin](https://github.com/jyourstone/jellyfin-musictags-plugin)** *(Recommended Jellyfin Plugin)*: Extracts embedded `COPYRIGHT`, `GENRE`, and `RELEASETYPE` tags directly from your audio files—required for properly categorizing releases (Albums, EPs, Singles, etc.) on the **Artist Detail** screen, as well as cleaner album copyright info and genre sorting.
* **[Last.fm API](https://last.fm)** *(Optional, via Server Plugin)*: Powers real-world listener rankings for **Top Songs** on Artist pages, **Popular New Songs** on the New tab, and **popular track indicator dots** on Album pages.

> [!NOTE]
> **Last.fm API Notice:** Generating or using a Last.fm API key for these popularity features currently requires an active Last.fm subscription. **Local play-count fallbacks** are currently in development so these sections will automatically fall back to your own Jellyfin listening stats when no Last.fm API key is configured.

---

## Jellyfin Metadata Tags

Certain curated Home, Genre, Artist, and Radio sections rely on specific Jellyfin tags (**Edit Metadata > Tags**). Most tags are applied manually, while the `Essential` album tag is added automatically by the Creed Music Server Plugin.

> [!WARNING]
> **All tags are strictly case-sensitive.** Make sure the casing matches the table below exactly.

| App Section | Media Type | Required Tag | How It Works |
| :--- | :--- | :---: | :--- |
| **Essential Albums** *(Home, Genre & Artist screens)* | Album | `Essential` | Automatically tagged by the **Creed Music Server Plugin** using Apple Music metadata (can also be tagged manually). |
| **Top Picks for You** | Playlist | `TPFY` | Displays your tagged featured playlists in the Home *Top Picks for You* carousel. |
| **Stations for You** | Playlist | `SARS` | Populates the *Stations for You* radio/station playlists row. |
| **Find Your Mood** | Playlist | `MOOD` | Displays mood-based playlists in the *Find Your Mood* section. |
| **Artist Playlists** | Playlist | `ARTIST: <Name>` | Displays playlists tagged with the artist's name (e.g., `ARTIST: Kendrick Lamar`) on their Artist page. |
| **Radio Tab** | Radio / Stream | `RADIO` | Items must include the `RADIO` tag to appear in the **Radio** tab (hidden from the regular Playlists tab). |
| **Recommended Playlists** | Playlist | *(None)* | Automatically displays a random selection of playlists that do **not** contain any tags. |

---

## Custom Icon Packs

Creed Music supports modular **icon pack APKs** so you can customize the app's UI icons without modifying the core app:

* **Easy Installation:** Install any compatible icon pack APK on your device and select it inside **Settings > Theme & Appearance** (detected automatically via `CustomIconPackManager`).
* **Build Your Own:** Want to create and share your own icon pack? Use the official **[Creed Music Icon Pack Template](https://github.com/Switchlanez08/Creed-Music-Icon-Pack-Template)** to package your custom vector icons into an installable APK in minutes.

---

## All Features

Tap a section to expand it. *(Features marked with **🔌 Plugin** require the open-source Creed Music Jellyfin server plugin, and **🎧 Last.fm** requires a Last.fm API key configured in the plugin.)*

### Playback & Audio

<details>
<summary><b>Animated Covers, Lyrics & Video</b></summary>

- **H.264 MP4 Animated Covers:** Smooth looping motion artwork on Now Playing and detail pages—toggleable on or off in **Settings** (**🔌 Plugin**)
- **TTML Word-by-Word Lyrics:** Syllable-level karaoke timing with alignment and tap-to-seek (**🔌 Plugin**)
- **LRC & Plain Lyrics:** Built-in support for standard synced `.lrc` and unsynced lyrics out of the box
- **Music Videos:** Dedicated Music Videos tab, linked videos on Artist/Album pages, and Now Playing / fullscreen playback
- **Artwork Color Engine:** Dynamic background gradients and adaptive screen themes extracted from album art
- **External APK Icon Packs:** Install standalone icon pack APKs to customize app glyphs, plus Light, Dark, and System themes

</details>

<details>
<summary><b>Audio Engine & Queue</b></summary>

- Powered by **AndroidX Media3 (ExoPlayer)** with background playback and media notification controls
- Configurable **audio quality tiers** for streaming
- Smooth **crossfade** transitions between tracks
- Automatic **track loudness normalization**
- Full queue management, shuffle, repeat modes, and playback history

</details>

### Library & Sync

<details>
<summary><b>Browsing & Discovery</b></summary>

- **Automatic local server discovery** on your Wi-Fi network, plus manual server login
- **Curated & Smart Home feeds:** Tag-driven **Essential Albums** (`Essential`), **Top Picks for You** (`TPFY`), **Stations for You** (`SARS`), **Find Your Mood** (`MOOD`), and **Artist Playlists** (`ARTIST: <Name>`) rows, **Recommended Playlists** (untagged playlists), Recently Played, New Releases, Genre & Decade spotlights, and *More Like This* recommendations
- **Rich Artist & Album Metadata:** Displays artist logos in place of plain-text titles on Artist pages when available (toggleable in **Settings**), alongside album descriptions, artist bios, **From** (origin), and **Born** details fetched from Apple Music with automatic fallback to MusicBrainz (**🔌 Plugin**)
- **Explicit Content Badges:** Displays the **Explicit** symbol on tracks rated `explicit` and albums rated `R` (automatically detected from iTunes advisory tags via **🔌 Plugin**, or set manually in Jellyfin metadata)
- **Real-world Popularity Rankings:** Artist **Top Songs**, **Popular New Songs**, and album **popular track dots** (**🔌 Plugin** + **🎧 Last.fm**; *local play-count fallback coming soon*)
- Browse by **Albums, Artists, Songs, Playlists, Genres, Radio Stations, and Music Videos**
- Create and manage Jellyfin playlists directly from any track or album menu
- Instant search across songs, albums, artists, and playlists with recent search history

</details>

<details>
<summary><b>Offline Mode & Caching</b></summary>

- Background **Download Manager** with queue status indicators (`Queued`, `Downloading`, `Downloaded`)
- Dedicated **Downloaded** library tab and storage manager to inspect or clear offline files
- Local **Room** database and fast snapshot caching with smart delta syncing for instant app startup

</details>

### Casting

<details>
<summary><b>PC Cast Receiver (Beta)</b></summary>

- *(Beta)* Auto-discover PC receivers on your local network
- *(Beta)* Stream audio, animated MP4 covers, and live synced lyrics directly to your desktop over WebSocket

</details>

---

## Installation

<p align="center">
  <a href="https://github.com/Switchlanez08/Creed-Music/releases"><img src="https://img.shields.io/badge/Get%20it%20on-GitHub-181717?style=for-the-badge&logo=github&logoColor=white" alt="Get it on GitHub"></a>&nbsp;<a href="https://apps.obtainium.imranr.dev"><img src="https://img.shields.io/badge/Add%20to-Obtainium-008080?style=for-the-badge&logo=android&logoColor=white" alt="Get it on Obtainium"></a>
</p>

1. Download the latest `.apk` from the **[Releases](https://github.com/Switchlanez08/Creed-Music/releases)** page (or add this repository to **Obtainium** for automatic updates).
2. *(Recommended)* Install the open-source **[Creed Music Server Plugin](https://github.com)** (to unlock **H.264 MP4 animated covers**, **TTML word-by-word lyrics**, automatic **Essential album tagging**, and **Last.fm popularity rankings**) along with the **Music Tags** Jellyfin plugin for `COPYRIGHT`, `GENRE`, and `RELEASETYPE` tag extraction (needed to categorize releases properly on Artist pages).
3. *(Optional)* Tag your playlists (`TPFY`, `SARS`, `MOOD`, `ARTIST: <Name>`) and radio streams (`RADIO`) in Jellyfin to populate the curated Home sections, Artist pages, and Radio tab (untagged playlists will appear in **Recommended Playlists**).
4. *(Optional)* Install a standalone **Icon Pack APK** or build your own using the **[Icon Pack Template](https://github.com/Switchlanez08/Creed-Music-Icon-Pack-Template)**.
5. Open the downloaded `.apk` on your Android device and allow installation from your browser/file manager if prompted.
6. Launch **Creed Music**, select your auto-discovered Jellyfin server (or enter your server URL), and sign in.

### Build from Source

```bash
git clone https://github.com/Switchlanez08/Creed-Music.git
cd Creed-Music
./gradlew assembleRelease
```

*(Note: Self-built release APKs will use your own signing key, so uninstall any official GitHub Release APK before installing a self-compiled build.)*

---

## Privacy

- **Zero tracking, ads, or analytics.**
- **No external telemetry:** Creed Music communicates **only** with the Jellyfin server (and optional local PC Cast receiver) that you connect to.
- Your server address, credentials, cache, and downloaded music stay strictly on your own device.
- The source code is completely open for full transparency.

---

## Technical Stack

<div align="center">

![Android 13+](https://img.shields.io/badge/Android-13%2B-3DDC84?style=flat&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-1.9%2B-7F52FF?style=flat&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat&logo=jetpackcompose&logoColor=white)
![Jellyfin 12.4+](https://img.shields.io/badge/Jellyfin-12.4%2B-00A4DC?style=flat&logo=jellyfin&logoColor=white)

</div>

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3
- **Playback:** AndroidX Media3 (ExoPlayer & MediaSession) with FFmpeg audio decoding
- **Storage & Caching:** AndroidX Room & local snapshot caching
- **Visuals:** AndroidX Palette

---

## Maintenance & Contributions

The source code is publicly available for transparency and personal builds, but **this repository is solo-maintained and does not accept external Pull Requests**.

If you spot a bug or have a feature idea, feel free to open an **[Issue](https://github.com/Switchlanez08/Creed-Music/issues)**—I review feedback and ship updates on My own schedule.

---

## Disclaimer

**Creed Music does not support or condone piracy.** This application is a media player client designed solely for streaming music and videos from your own self-hosted Jellyfin server that you personally own or have legal rights to access. Creed Music includes no media content whatsoever.

## License

This project is open-source under the **GPL-3.0 License**. See the [LICENSE](LICENSE) file for details.

---

## Support the Project

Creed Music is an independent passion project built and maintained in my free time. It is completely free and open-source with no paywalls or subscriptions. If it improves your daily listening experience, you can support future development:

### Community Support

* **Star the repositories:** Give the Android client, the [Creed Music Server Plugin](https://github.com/Switchlanez08/Creed-Music-Server-Plugin), and the [Icon Pack Template](https://github.com/Switchlanez08/Creed-Music-Icon-Pack-Template) a ⭐ on GitHub to help other Jellyfin users discover them.
* **Share feedback:** Bug reports and feature suggestions are welcome via GitHub Issues.

**Made with ❤️ for the Jellyfin community**

*Creed Music is an independent project and is not affiliated with Jellyfin, Apple Music, or Last.fm. Jellyfin is a trademark of the Jellyfin project.*

---

**[Back to Top](#creed-music---native-jellyfin-music-client)**
