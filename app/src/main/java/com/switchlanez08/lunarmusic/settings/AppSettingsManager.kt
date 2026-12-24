package com.switchlanez08.lunarmusic

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

object AppSettingsManager {
    private const val PREFS_NAME = "lunar_music_settings"
    private const val KEY_LOSSLESS_ENABLED = "lossless_audio_enabled"
    private const val KEY_MOBILE_QUALITY = "mobile_data_quality"
    private const val KEY_WIFI_QUALITY = "wifi_streaming_quality"
    private const val KEY_DOWNLOAD_QUALITY = "downloads_quality"
    private const val KEY_CROSSFADE_MODE = "crossfade_mode_v2"
    private const val KEY_CROSSFADE_SECONDS = "crossfade_manual_seconds"
    private const val KEY_SOUND_CHECK = "sound_check"
    private const val KEY_MOBILE_DATA_STREAMING = "mobile_data_streaming"
    private const val KEY_MOBILE_DATA_SAVER = "mobile_data_saver"
    private const val KEY_USE_SD_CARD = "download_use_sd_card"
    private const val KEY_DOWNLOAD_ANIMATED_COVERS = "download_animated_covers"
    private const val KEY_AUTO_DOWNLOAD_FAVORITES = "download_auto_favorites"
    private const val KEY_LIBRARY_FAVORITES_ONLY = "library_favorites_only"
    private const val KEY_SYNC_ARTIST_IMAGES = "sync_artist_images"
    private const val KEY_SYNC_MP4_COVERS = "sync_mp4_covers"
    private const val KEY_SYNC_ON_EVERY_STARTUP = "sync_on_every_startup"
    private const val KEY_PERSISTENT_IMAGE_CACHE = "persistent_image_cache"
    private const val KEY_PLAYBACK_CACHE_MB = "playback_cache_mb"
    private const val KEY_MOBILE_DATA_DOWNLOADS = "mobile_data_downloads"
    private const val KEY_THEME_MODE = "display_theme_mode"
    private const val KEY_ADAPTIVE_BACKGROUND = "display_adaptive_background"
    private const val KEY_ARTIST_LOGOS = "display_artist_logos"
    private const val KEY_ANIMATED_ART = "display_animated_art"
    private const val KEY_REDUCE_NP_MOTION = "display_reduce_np_motion"
    private const val KEY_MINI_PLAYER_SWIPE = "interface_mini_player_swipe"
    private const val KEY_MINI_PLAYER_HIDE_NEXT = "interface_mini_player_hide_next"
    private const val KEY_MINI_PLAYER_HIDE_PREV = "interface_mini_player_hide_prev"
    private const val KEY_NAV_TAB_ORDER = "interface_nav_tab_order"
    private const val KEY_NAV_HIDDEN_TABS = "interface_nav_hidden_tabs"
    private const val KEY_RADIO_TAB_MANUALLY_SET = "interface_radio_tab_manually_set"
    private const val KEY_HAS_RADIO_STATIONS = "interface_has_radio_stations"
    private const val KEY_HIDE_BACK_AND_EDIT_BUTTONS = "interface_hide_back_and_edit_buttons"
    private const val KEY_DISABLE_LANDSCAPE_MODE = "interface_disable_landscape_mode"
    private const val KEY_HIDE_STATUS_BAR = "interface_hide_status_bar"
    private const val KEY_CAMERA_CUTOUT_PADDING = "interface_camera_cutout_padding"

    var themeMode by mutableStateOf(ThemeMode.SYSTEM)
        private set
    var adaptiveBackgroundEnabled by mutableStateOf(true)
        private set
    var artistLogosEnabled by mutableStateOf(true)
        private set
    var animatedArtEnabled by mutableStateOf(true)
        private set
    var reduceNowPlayingMotion by mutableStateOf(false)
        private set
    var miniPlayerSwipeEnabled by mutableStateOf(true)
        private set
    var miniPlayerHideNextButton by mutableStateOf(false)
        private set
    var miniPlayerHidePreviousButton by mutableStateOf(true)
        private set
    var navTabOrder by mutableStateOf(MainNavTab.entries.toList())
        private set
    var hiddenNavTabs by mutableStateOf<Set<MainNavTab>>(emptySet())
        private set
    var radioTabManuallyConfigured by mutableStateOf(false)
        private set
    var hasRadioStations by mutableStateOf(false)
        private set
    var hideBackAndEditButtons by mutableStateOf(false)
        private set
    var disableLandscapeMode by mutableStateOf(false)
        private set
    var hideStatusBar by mutableStateOf(false)
        private set
    var cameraCutoutPadding by mutableStateOf(true)
        private set

    fun isNavTabVisible(tab: MainNavTab): Boolean {
        if (!tab.canHide) return true
        if (tab == MainNavTab.RADIO && !radioTabManuallyConfigured) {
            return hasRadioStations
        }
        return tab !in hiddenNavTabs
    }

    val visibleNavTabs: List<MainNavTab>
        get() = navTabOrder.filter { isNavTabVisible(it) }

    var mobileDataDownloadsEnabled by mutableStateOf(true)
        private set
    var playbackCacheMb by mutableIntStateOf(200)
        private set
    var losslessEnabled by mutableStateOf(true)
        private set
    var mobileDataQuality by mutableStateOf(AudioQualityTier.HIGH_QUALITY)
        private set
    var wifiStreamingQuality by mutableStateOf(AudioQualityTier.HI_RES_LOSSLESS)
        private set
    var downloadQuality by mutableStateOf(AudioQualityTier.HI_RES_LOSSLESS)
        private set
    var crossfadeMode by mutableStateOf(CrossfadeMode.AUTOMATIC)
        private set
    var crossfadeManualSeconds by mutableIntStateOf(6)
        private set
    var soundCheckEnabled by mutableStateOf(true)
        private set
    var mobileDataEnabled by mutableStateOf(true)
        private set
    var mobileDataSaverEnabled by mutableStateOf(false)
        private set
    var useSdCardStorage by mutableStateOf(false)
        private set
    var downloadAnimatedCovers by mutableStateOf(true)
        private set
    var autoDownloadFavorites by mutableStateOf(false)
        private set
    var libraryFavoritesOnly by mutableStateOf(false)
        private set
    var syncArtistImages by mutableStateOf(true)
        private set
    var syncMp4Covers by mutableStateOf(false)
        private set
    var syncOnEveryStartup by mutableStateOf(true)
        private set
    var persistentImageCache by mutableStateOf(true)
        private set

    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val rawTheme = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        val wasLegacyAdaptive = rawTheme == "ADAPTIVE"
        themeMode = runCatching {
            ThemeMode.valueOf(rawTheme!!)
        }.getOrDefault(ThemeMode.SYSTEM)

        adaptiveBackgroundEnabled = prefs.getBoolean(KEY_ADAPTIVE_BACKGROUND, wasLegacyAdaptive || true)
        artistLogosEnabled = prefs.getBoolean(KEY_ARTIST_LOGOS, true)
        playbackCacheMb = prefs.getInt(KEY_PLAYBACK_CACHE_MB, 200)
        animatedArtEnabled = prefs.getBoolean(KEY_ANIMATED_ART, true)
        reduceNowPlayingMotion = prefs.getBoolean(KEY_REDUCE_NP_MOTION, false)
        miniPlayerSwipeEnabled = prefs.getBoolean(KEY_MINI_PLAYER_SWIPE, true)
        miniPlayerHideNextButton = prefs.getBoolean(KEY_MINI_PLAYER_HIDE_NEXT, false)
        miniPlayerHidePreviousButton = prefs.getBoolean(KEY_MINI_PLAYER_HIDE_PREV, true)

        val savedOrder = prefs.getString(KEY_NAV_TAB_ORDER, null)
            ?.split(",")
            ?.mapNotNull { name -> runCatching { MainNavTab.valueOf(name) }.getOrNull() }
            .orEmpty()
        val missingTabs = MainNavTab.entries.filter { it !in savedOrder }
        navTabOrder = (savedOrder + missingTabs).distinct()

        hiddenNavTabs = prefs.getStringSet(KEY_NAV_HIDDEN_TABS, emptySet())
            .orEmpty()
            .mapNotNull { name -> runCatching { MainNavTab.valueOf(name) }.getOrNull() }
            .filter { it.canHide }
            .toSet()
        radioTabManuallyConfigured = prefs.getBoolean(KEY_RADIO_TAB_MANUALLY_SET, false)
        hasRadioStations = prefs.getBoolean(KEY_HAS_RADIO_STATIONS, false)
        hideBackAndEditButtons = prefs.getBoolean(KEY_HIDE_BACK_AND_EDIT_BUTTONS, false)
        disableLandscapeMode = prefs.getBoolean(KEY_DISABLE_LANDSCAPE_MODE, false)
        hideStatusBar = prefs.getBoolean(KEY_HIDE_STATUS_BAR, false)
        cameraCutoutPadding = prefs.getBoolean(KEY_CAMERA_CUTOUT_PADDING, true)
        mobileDataDownloadsEnabled = prefs.getBoolean(KEY_MOBILE_DATA_DOWNLOADS, true)
        losslessEnabled = prefs.getBoolean(KEY_LOSSLESS_ENABLED, true)

        mobileDataQuality = runCatching {
            AudioQualityTier.valueOf(prefs.getString(KEY_MOBILE_QUALITY, AudioQualityTier.HIGH_QUALITY.name)!!)
        }.getOrDefault(AudioQualityTier.HIGH_QUALITY)

        wifiStreamingQuality = runCatching {
            AudioQualityTier.valueOf(prefs.getString(KEY_WIFI_QUALITY, AudioQualityTier.HI_RES_LOSSLESS.name)!!)
        }.getOrDefault(AudioQualityTier.HI_RES_LOSSLESS)

        downloadQuality = runCatching {
            AudioQualityTier.valueOf(prefs.getString(KEY_DOWNLOAD_QUALITY, AudioQualityTier.HI_RES_LOSSLESS.name)!!)
        }.getOrDefault(AudioQualityTier.HI_RES_LOSSLESS)

        crossfadeMode = runCatching {
            CrossfadeMode.valueOf(prefs.getString(KEY_CROSSFADE_MODE, CrossfadeMode.AUTOMATIC.name)!!)
        }.getOrDefault(CrossfadeMode.AUTOMATIC)

        crossfadeManualSeconds = prefs.getInt(KEY_CROSSFADE_SECONDS, 6).coerceIn(1, 12)
        soundCheckEnabled = prefs.getBoolean(KEY_SOUND_CHECK, true)
        mobileDataEnabled = prefs.getBoolean(KEY_MOBILE_DATA_STREAMING, true)
        mobileDataSaverEnabled = prefs.getBoolean(KEY_MOBILE_DATA_SAVER, false)
        useSdCardStorage = prefs.getBoolean(KEY_USE_SD_CARD, false)
        downloadAnimatedCovers = prefs.getBoolean(KEY_DOWNLOAD_ANIMATED_COVERS, true)
        autoDownloadFavorites = prefs.getBoolean(KEY_AUTO_DOWNLOAD_FAVORITES, false)
        libraryFavoritesOnly = prefs.getBoolean(KEY_LIBRARY_FAVORITES_ONLY, false)
        syncArtistImages = prefs.getBoolean(KEY_SYNC_ARTIST_IMAGES, true)
        syncMp4Covers = prefs.getBoolean(KEY_SYNC_MP4_COVERS, false)
        syncOnEveryStartup = prefs.getBoolean(KEY_SYNC_ON_EVERY_STARTUP, true)
        persistentImageCache = prefs.getBoolean(KEY_PERSISTENT_IMAGE_CACHE, true)
        initialized = true
    }

    fun updateAdaptiveBackgroundEnabled(context: Context, enabled: Boolean) {
        adaptiveBackgroundEnabled = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_ADAPTIVE_BACKGROUND, enabled) }
    }

    fun updateArtistLogosEnabled(context: Context, enabled: Boolean) {
        artistLogosEnabled = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_ARTIST_LOGOS, enabled) }
    }

    fun updatePlaybackCacheMb(context: Context, mb: Int) {
        playbackCacheMb = mb
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putInt(KEY_PLAYBACK_CACHE_MB, mb) }
        PlayerManager.reconfigurePlaybackCache(context)
    }

    fun updateLosslessEnabled(context: Context, enabled: Boolean) {
        losslessEnabled = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_LOSSLESS_ENABLED, enabled) }
    }

    fun updateMobileDataQuality(context: Context, tier: AudioQualityTier) {
        mobileDataQuality = tier
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putString(KEY_MOBILE_QUALITY, tier.name) }
    }

    fun updateWifiStreamingQuality(context: Context, tier: AudioQualityTier) {
        wifiStreamingQuality = tier
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putString(KEY_WIFI_QUALITY, tier.name) }
    }

    fun updateDownloadQuality(context: Context, tier: AudioQualityTier) {
        downloadQuality = tier
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putString(KEY_DOWNLOAD_QUALITY, tier.name) }
    }

    fun updateCrossfadeMode(context: Context, mode: CrossfadeMode) {
        crossfadeMode = mode
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putString(KEY_CROSSFADE_MODE, mode.name) }
    }

    fun updateCrossfadeManualSeconds(context: Context, seconds: Int) {
        val clamped = seconds.coerceIn(1, 12)
        crossfadeManualSeconds = clamped
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putInt(KEY_CROSSFADE_SECONDS, clamped) }
    }

    fun updateSoundCheck(context: Context, enabled: Boolean) {
        soundCheckEnabled = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_SOUND_CHECK, enabled) }
        PlayerManager.applySoundCheckSetting()
    }

    fun updateMobileData(context: Context, enabled: Boolean) {
        mobileDataEnabled = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_MOBILE_DATA_STREAMING, enabled) }
    }

    fun updateMobileDataDownloads(context: Context, enabled: Boolean) {
        mobileDataDownloadsEnabled = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_MOBILE_DATA_DOWNLOADS, enabled) }
    }

    fun updateMobileDataSaver(context: Context, enabled: Boolean) {
        mobileDataSaverEnabled = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_MOBILE_DATA_SAVER, enabled) }
    }

    fun updateThemeMode(context: Context, mode: ThemeMode) {
        themeMode = mode
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putString(KEY_THEME_MODE, mode.name) }
    }

    fun updateAnimatedArtEnabled(context: Context, enabled: Boolean) {
        animatedArtEnabled = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_ANIMATED_ART, enabled) }
    }

    fun updateReduceNowPlayingMotion(context: Context, enabled: Boolean) {
        reduceNowPlayingMotion = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_REDUCE_NP_MOTION, enabled) }
    }

    fun updateMiniPlayerSwipeEnabled(context: Context, enabled: Boolean) {
        miniPlayerSwipeEnabled = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_MINI_PLAYER_SWIPE, enabled) }
    }

    fun updateMiniPlayerHideNextButton(context: Context, hide: Boolean) {
        miniPlayerHideNextButton = hide
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_MINI_PLAYER_HIDE_NEXT, hide) }
    }

    fun updateMiniPlayerHidePreviousButton(context: Context, hide: Boolean) {
        miniPlayerHidePreviousButton = hide
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_MINI_PLAYER_HIDE_PREV, hide) }
    }

    fun updateHideBackAndEditButtons(context: Context, hide: Boolean) {
        hideBackAndEditButtons = hide
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_HIDE_BACK_AND_EDIT_BUTTONS, hide) }
    }

    fun updateDisableLandscapeMode(context: Context, disabled: Boolean) {
        disableLandscapeMode = disabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_DISABLE_LANDSCAPE_MODE, disabled) }
    }

    fun updateHideStatusBar(context: Context, hide: Boolean) {
        hideStatusBar = hide
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_HIDE_STATUS_BAR, hide) }
    }

    fun updateCameraCutoutPadding(context: Context, enabled: Boolean) {
        cameraCutoutPadding = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_CAMERA_CUTOUT_PADDING, enabled) }
    }

    fun setNavTabVisible(context: Context, tab: MainNavTab, visible: Boolean) {
        if (!tab.canHide) return
        val updated = if (visible) hiddenNavTabs - tab else hiddenNavTabs + tab
        hiddenNavTabs = updated
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            putStringSet(KEY_NAV_HIDDEN_TABS, updated.map { it.name }.toSet())
            if (tab == MainNavTab.RADIO) {
                radioTabManuallyConfigured = true
                putBoolean(KEY_RADIO_TAB_MANUALLY_SET, true)
            }
        }
    }

    fun updateHasRadioStations(context: Context, hasStations: Boolean) {
        if (hasRadioStations == hasStations) return
        hasRadioStations = hasStations
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_HAS_RADIO_STATIONS, hasStations) }
    }

    fun moveNavTab(context: Context, fromIndex: Int, toIndex: Int) {
        if (fromIndex !in navTabOrder.indices || toIndex !in navTabOrder.indices || fromIndex == toIndex) return
        val mutable = navTabOrder.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        navTabOrder = mutable
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putString(KEY_NAV_TAB_ORDER, mutable.joinToString(",") { it.name }) }
    }

    fun resetNavTabs(context: Context) {
        val defaults = MainNavTab.entries.toList()
        navTabOrder = defaults
        hiddenNavTabs = emptySet()
        radioTabManuallyConfigured = false
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                remove(KEY_NAV_TAB_ORDER)
                remove(KEY_NAV_HIDDEN_TABS)
                remove(KEY_RADIO_TAB_MANUALLY_SET)
            }
    }

    fun updateUseSdCardStorage(context: Context, useSdCard: Boolean) {
        useSdCardStorage = useSdCard
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_USE_SD_CARD, useSdCard) }
    }

    fun updateDownloadAnimatedCovers(context: Context, enabled: Boolean) {
        downloadAnimatedCovers = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_DOWNLOAD_ANIMATED_COVERS, enabled) }
    }

    fun updateAutoDownloadFavorites(context: Context, enabled: Boolean) {
        autoDownloadFavorites = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_AUTO_DOWNLOAD_FAVORITES, enabled) }
    }

    fun updateLibraryFavoritesOnly(context: Context, enabled: Boolean) {
        libraryFavoritesOnly = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_LIBRARY_FAVORITES_ONLY, enabled) }
    }

    fun updateSyncArtistImages(context: Context, enabled: Boolean) {
        syncArtistImages = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_SYNC_ARTIST_IMAGES, enabled) }
    }

    fun updateSyncMp4Covers(context: Context, enabled: Boolean) {
        syncMp4Covers = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_SYNC_MP4_COVERS, enabled) }
    }

    fun updateSyncOnEveryStartup(context: Context, enabled: Boolean) {
        syncOnEveryStartup = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_SYNC_ON_EVERY_STARTUP, enabled) }
    }

    fun updatePersistentImageCache(context: Context, enabled: Boolean) {
        persistentImageCache = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_PERSISTENT_IMAGE_CACHE, enabled) }
    }

    fun resolveActiveStreamBitrate(context: Context?): Int? {
        if (mobileDataSaverEnabled) return AudioQualityTier.HIGH_EFFICIENCY.maxBitrate
        val isWifi = context?.let { ctx ->
            runCatching {
                val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                val caps = cm.getNetworkCapabilities(cm.activeNetwork)
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
                        caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
            }.getOrDefault(true)
        } ?: true
        val activeTier = if (isWifi) wifiStreamingQuality else mobileDataQuality
        if (!losslessEnabled && (activeTier == AudioQualityTier.LOSSLESS || activeTier == AudioQualityTier.HI_RES_LOSSLESS)) {
            return AudioQualityTier.HIGH_QUALITY.maxBitrate
        }
        return activeTier.maxBitrate
    }

    fun resolveDownloadBitrate(): Int? {
        if (!losslessEnabled && (downloadQuality == AudioQualityTier.LOSSLESS || downloadQuality == AudioQualityTier.HI_RES_LOSSLESS)) {
            return AudioQualityTier.HIGH_QUALITY.maxBitrate
        }
        return downloadQuality.maxBitrate
    }

    fun isOnCellularWithoutWifi(context: Context?): Boolean {
        val ctx = context ?: return false
        return runCatching {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true &&
                    !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                    !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        }.getOrDefault(false)
    }

    fun isStreamingAllowed(context: Context?): Boolean {
        if (isOnCellularWithoutWifi(context) && !mobileDataEnabled) {
            return false
        }
        return true
    }

    fun shouldRestrictBackgroundData(context: Context?): Boolean {
        if (mobileDataSaverEnabled) return true
        if (isOnCellularWithoutWifi(context) && !mobileDataEnabled) return true
        return false
    }
}
