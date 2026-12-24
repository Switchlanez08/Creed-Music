package com.switchlanez08.lunarmusic

enum class AudioQualityTier(
    val title: String,
    val subtitle: String,
    val maxBitrate: Int?
) {
    HIGH_EFFICIENCY("High Efficiency", "HE-AAC 64 kbps with low data usage", 64_000),
    HIGH_QUALITY("High Quality", "AAC 256 kbps", 256_000),
    LOSSLESS("Lossless", "FLAC/ALAC up to 24-bit/48 kHz", null),
    HI_RES_LOSSLESS("Hi-Res Lossless", "FLAC/ALAC above 48 kHz up to 24-bit/192 kHz", null)
}

enum class CrossfadeMode(val title: String) {
    AUTOMATIC("Automatic"),
    MANUAL("Manual"),
    OFF("Off")
}

enum class ThemeMode(val title: String) {
    SYSTEM("System Theme"),
    DARK("Dark"),
    LIGHT("Light")
}

enum class MainNavTab(val index: Int, val label: String, val iconKey: String, val canHide: Boolean) {
    HOME(0, "Home", "nav_home", canHide = false),
    NEW(1, "New", "nav_new", canHide = true),
    RADIO(2, "Radio", "nav_radio", canHide = true),
    LIBRARY(3, "Library", "nav_library", canHide = true),
    SEARCH(4, "Search", "nav_search", canHide = true)
}

internal enum class SettingsSubPage {
    MAIN,
    AUDIO_QUALITY,
    MOBILE_STREAMING,
    WIFI_STREAMING,
    DOWNLOAD_QUALITY,
    CROSSFADE,
    EQUALIZER,
    DOWNLOAD_STORAGE,
    DOWNLOADED_MANAGER,
    MOBILE_DATA,
    PLAYBACK_CACHE,
    THEME,
    MOTION,
    INTERFACE
}
