# Lunar Music - Native Jellyfin Music Client

<div align="center">
    <img src="screenshots/logo/GithubBanner.png" alt="Lunar Music Banner" width="100%">

[![Latest Release](https://img.shields.io/github/v/release/Switchlanez08/Creed-Music?style=flat-square)](https://github.com/Switchlanez08/Creed-Music/releases)
[![Issues](https://img.shields.io/github/issues/Switchlanez08/Creed-Music?style=flat-square)](https://github.com/Switchlanez08/Creed-Music/issues)
[![License: GPL-3.0](https://img.shields.io/github/license/Switchlanez08/Creed-Music?style=flat-square)](LICENSE)

[Overview](#overview) • [What’s New](#whats-new-in-v130) • [Previews](#previews) • [Smart Playlists](#smart-playlists--playlist-studio) • [Server Plugin](#works-with) • [Download](#installation) • [Tech Stack](#technical-stack) • [Support](#support-the-project)

</div>

## Overview

**Lunar Music** is an open-source, native Android music and music-video client for **Jellyfin**. Built from the ground up with Jetpack Compose and Material 3, it brings modern streaming visuals to your self-hosted library—featuring **H.264 MP4 animated album covers**, **word-by-word TTML karaoke lyrics**, **integrated music video playback**, **TV/PC casting** (including **UPnP/DLNA** and **Jellyfin remote casting**), and **installable APK icon packs**, **rule-based smart playlists**, and a **dedicated landscape layout**.

Core library browsing, standard LRC lyrics, music videos, and offline downloads work out of the box with Jellyfin, while animated MP4 covers, TTML lyrics, Essential album tagging, and real-world popularity rankings are powered by the companion open-source **[Lunar Music Server Plugin](https://github.com/Switchlanez08/Creed-Music-Server-Plugin)**.

> [!IMPORTANT]
> **Built and tested on Jellyfin 12.4 and Android 9+.** Requires a running Jellyfin server.

---

## What’s New in v1.3.1

- **Rebrand to Lunar Music:** Renamed package ID to `com.switchlanez08.lunarmusic` with updated app labels, local preferences, and notification channels (keeping compatibility fallbacks for legacy icon pack intents and smart playlist markers).
- **Android Auto:** Three-tab car browsing across **Home**, **Library**, and **Downloads**, with **Track Mix** and **Album Mix** shortcuts, **Recently Played** albums and playlists, inline **Radios** and **Moods** grids, offline download browsing, and custom **Favourite**, **Autoplay**, **Shuffle**, and **Repeat** Now Playing controls.
- **Animated covers fix:** Fixed a thin line that could appear below the artist header while an animated cover was playing.
- **Replay & Listen Back checks:** Listening recap cards, Highlight Reel banners, Replay shelves, and Listen Back now stay hidden when the companion server plugin isn't installed or a period has no listening data.

---

## Join the Google Play Closed Test

Help **Lunar Music** reach Google Play by opting in for **14 consecutive days** (aiming for 12+ active testers):

1. **Send your Play Store Gmail address:** Email [`tabanacasanova@gmail.com`](mailto:tabanacasanova@gmail.com) so I can add you to the tester list.
2. **Opt in on Google Play:** Once I confirm you're added, open the opt-in link I send back and tap **Download it on Google Play**.
3. **Keep it installed for 14 days:** Open it occasionally and stream a track or test Android Auto.

Spot a bug during testing? Open an **[Issue](https://github.com/Switchlanez08/Lunar-Music/issues)** with your Android version and Jellyfin server version.

---

## Previews

### Now Playing, Karaoke Lyrics & Video 🔌

Follow every syllable in real time with **TTML timed-text lyrics** powered by the [Lunar Music Server Plugin](https://github.com/Switchlanez08/Creed-Music-Server-Plugin) (plus **Enhanced LRC**, standard **LRC**, and plain lyrics out of the box), watch **Music Videos** right inside the player, and enjoy **looping H.264 MP4 motion artwork** paired with an **Artwork Color Engine** that adapts gradients across the UI while preserving pure dark tones for monochrome or black artwork.

> [!TIP]
> **Seamless Transitions:** Provide **both** a static cover and an H.264 MP4 cover for your artists and albums. For the smoothest visual transition when playback loads, make sure the **static cover is identical to the first frame of the MP4 file**.

<p align="center">
  <img src="screenshots/banners/01-animated-covers.jpg" width="100%" alt="Animated album covers">
</p>

<p align="center">
  <img src="screenshots/banners/02-lyrics.jpg" width="100%" alt="Word-by-word lyrics and play queue">
</p>

<p align="center">
  <img src="screenshots/banners/03-music-videos.jpg" width="100%" alt="Music videos">
</p>

### Home, New Releases, Live Radio & Search

Discover fresh releases and popular tracks in **New**, curated picks and stations on **Home**, tagged streams in **Live Radio**, and instant filtering across your library with **Search**.

<p align="center">
  <img src="screenshots/banners/04-discover.jpg" width="100%" alt="Home, new releases and genres">
</p>

### Full Library & Offline Downloads

Browse your **Music Videos**, **Playlists**, **Artists**, and **Songs**, or download tracks, albums, playlists, and videos for seamless offline listening.

<p align="center">
  <img src="screenshots/banners/05-library.jpg" width="100%" alt="Library, songs and favourites">
</p>

<p align="center">
  <img src="screenshots/banners/10-downloads.jpg" width="100%" alt="Download quality and auto-download settings">
</p>

### Smart Playlists & Playlist Studio

Build playlists that fill themselves. The **Playlist Studio** lets you set a custom cover, a name and description, and choose where a playlist appears (**Top Picks**, **Mood**, **Stations**, **Artist Page**, or a **Genre** such as Pop, Hip-Hop, R&B, Rock, and more). Flip on **Smart Playlist** to create **All / Any match rules** (for example *Popular is Yes*, *Genre is Pop*, *Release Date newer than 1 year*), add **rule groups**, set a **song limit**, and choose how songs are **selected** (such as Random). A live preview shows how many songs currently match.

<p align="center">
  <img src="screenshots/banners/07-smart-playlists.jpg" width="100%" alt="Smart playlists">
</p>

### Landscape Layout

Lunar Music adapts to wide screens with side-by-side layouts: **Album pages** with the Lossless badge, bio, and track list, **Artist pages** with cover art, play button, and latest release, **Now Playing** with full controls and stream quality, **synced Lyrics beside the cover**, and the **Queue** with shuffle, repeat, and Continue Playing, plus options to save or clear it.

<p align="center">
  <img src="screenshots/banners/11-landscape.jpg" width="100%" alt="Landscape mode">
</p>

### Audio Quality, Crossfade & Customization

Choose separate **Wi-Fi** and **Mobile Data** streaming tiers (**High Efficiency AAC**, **High Quality AAC 256 kbps**, **Lossless**, and **Hi-Res Lossless** up to 24-bit/192 kHz) along with matching **download quality** tiers, each with data and storage estimates. Configure **Automatic, Manual, or Off Crossfade**, toggle **Sound Check** volume normalization, shape your sound with the **Equaliser** (**AutoEq** headphone profiles or the system equaliser), and switch between **Light, Dark, System themes, and custom APK Icon Packs**.

Customize the **Interface** with mini player gestures (**swipe to skip tracks**, hide the next/previous buttons) and a reorderable **navigation bar**, enable **Animated Art** for album, artist, and playlist artwork (with an option to **reduce Now Playing motion**), turn on **Adaptive Backgrounds** that match the artwork, and show custom **Artist Logos** on artist pages.

<p align="center">
  <img src="screenshots/banners/08-autoeq-audio.jpg" width="100%" alt="AutoEq equaliser and lossless audio">
</p>

<p align="center">
  <img src="screenshots/banners/09-customise.jpg" width="100%" alt="Interface and motion settings">
</p>

---

### Wrapped

Look back at your listening by month, year or all time.

<p align="center">
  <img src="screenshots/banners/06-wrapped.jpg" width="100%" alt="Wrapped listening stats">
</p>

---

## Works With

* **[Jellyfin Server](https://jellyfin.org) (12.4+):** Required for core library browsing, audio streaming, music videos, playlists, LRC lyrics, and offline downloads.
* **[Lunar Music Server Plugin](https://github.com/Switchlanez08/Creed-Music-Server-Plugin)** *(Open Source)*: Companion Jellyfin server plugin required for **H.264 MP4 animated album covers**, **word-by-word TTML lyrics**, **album & artist descriptions and bios** (including artist *From* origin and *Born* dates fetched from Apple Music with fallback to MusicBrainz), automatic **Essential album tagging**, **explicit content rating detection** (scanning iTunes advisory tags to set track ratings to `explicit` and album ratings to `R`), and **Last.fm popularity rankings**.
* **[Music Tags Plugin](https://github.com/jyourstone/jellyfin-musictags-plugin)** *(Recommended Jellyfin Plugin)*: Extracts embedded `COPYRIGHT`, `GENRE`, and `RELEASETYPE` tags directly from your audio files—required for properly categorizing releases (Albums, EPs, Singles, etc.) on the **Artist Detail** screen, as well as cleaner album copyright info and genre sorting.
* **[Last.fm API](https://last.fm)** *(Optional, via Server Plugin)*: Powers real-world listener rankings for **Top Songs** on Artist pages, **Popular New Songs** on the New tab, and **popular track indicator dots** on Album pages.

> [!NOTE]
> **Last.fm API Notice:** Generating or using a Last.fm API key for these popularity features currently requires an active Last.fm subscription. **Local play-count fallbacks** are currently in development so these sections will automatically fall back to your own Jellyfin listening stats when no Last.fm API key is configured.

---

## Installation

<p align="center">
  <a href="https://github.com/Switchlanez08/Creed-Music"><img src="https://img.shields.io/badge/GitHub-Release-blue?logo=github&style=for-the-badge" alt="Get it on GitHub"></a>
</p>

1. Download the latest `.apk` from the **[Releases](https://github.com/Switchlanez08/Creed-Music/releases)** page (or add this repository to **Obtainium** for automatic updates).
2. *(Recommended)* Install the open-source **[Lunar Music Server Plugin](https://github.com/Switchlanez08/Creed-Music-Server-Plugin)** (to unlock **H.264 MP4 animated covers**, **TTML word-by-word lyrics**, automatic **Essential album tagging**, and **Last.fm popularity rankings**) along with the **[Music Tags](https://github.com/jyourstone/jellyfin-musictags-plugin)** Jellyfin plugin for `COPYRIGHT`, `GENRE`, and `RELEASETYPE` tag extraction (needed to categorize releases properly on Artist pages).
3. *(Optional)* Tag your playlists (`TPFY`, `SARS`, `MOOD`, `ARTIST: <Name>`) and radio streams (`RADIO`) in Jellyfin to populate the curated Home sections, Artist pages, and Radio tab (untagged playlists will appear in **Recommended Playlists**). You can also set where a playlist shows up directly in the app with the **Playlist Studio**.
4. *(Optional)* Install a standalone **Icon Pack APK** or build your own using the **[Icon Pack Template](https://github.com/Switchlanez08/Creed-Music-Icon-Template)**.
5. Open the downloaded `.apk` on your Android device and allow installation from your browser/file manager if prompted.
6. Launch **Lunar Music**, select your auto-discovered Jellyfin server (or enter your server URL), and sign in.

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
- **No external telemetry:** Lunar Music communicates **only** with the Jellyfin server you connect to, plus any device you choose to cast to.
- Your server address, credentials, cache, and downloaded music stay strictly on your own device.
- The source code is completely open for full transparency.

---

## Technical Stack

<div align="center">

![Android 9+](https://img.shields.io/badge/Android-9%2B-green?logo=android&style=flat-square)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-purple?logo=kotlin&style=flat-square)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-2026.11.01-blue?logo=jetpackcompose&style=flat-square)
![Jellyfin 12.4+](https://img.shields.io/badge/Jellyfin-12.4%2B-purple?logo=jellyfin&style=flat-square)

</div>

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3
- **Playback:** AndroidX Media3 (ExoPlayer & MediaSession) with FFmpeg audio decoding
- **Storage & Caching:** AndroidX Room & local snapshot caching
- **Visuals:** AndroidX Palette

---

## Maintenance & Contributions

The source code is publicly available for transparency and personal builds, but **this repository is solo-maintained and does not accept external Pull Requests**.

If you spot a bug or have a feature idea, feel free to open an **[Issue](https://github.com/Switchlanez08/Creed-Music/issues)**—I review feedback and ship updates on my own schedule.

---

## Disclaimer

**Lunar Music does not support or condone piracy.** This application is a media player client designed solely for streaming music and videos from your own self-hosted Jellyfin server that you personally own or have legal rights to access. Lunar Music includes no media content whatsoever.

## License

This project is open-source under the **GPL-3.0 License**. See the [LICENSE](LICENSE) file for details.

---

## Support the Project

Lunar Music is an independent passion project built and maintained in my free time. It is completely free and open-source with no paywalls or subscriptions. If it improves your daily listening experience, you can support future development:

### Community Support

* **Star the repositories:** Give the Android client, the [Lunar Music Server Plugin](https://github.com/Switchlanez08/Creed-Music-Server-Plugin), and the [Icon Pack Template](https://github.com/Switchlanez08/Creed-Music-Icon-Template) a ⭐ on GitHub to help other Jellyfin users discover them.
* **Share feedback:** Bug reports and feature suggestions are welcome via GitHub Issues.

**Made with ❤️ for the Jellyfin community**

*Lunar Music is an independent project and is not affiliated with Jellyfin or Last.fm. Jellyfin is a trademark of the Jellyfin project.*

---

**[Back to Top](#lunar-music---native-jellyfin-music-client)**
