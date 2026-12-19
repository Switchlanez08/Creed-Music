package com.creed.music

import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.key
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import com.creed.music.ui.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.model.UUID
import java.util.Locale
import kotlin.math.roundToInt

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

private enum class SettingsSubPage {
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

object AppSettingsManager {
    private const val PREFS_NAME = "creed_music_settings"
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
private val ScreenBg: Color
    @Composable get() = AppTheme.colors.background
private val GroupCardBg: Color
    @Composable get() = AppTheme.colors.surfaceCard
private val CardBorder: Color
    @Composable get() = AppTheme.colors.border
private val InkColor: Color
    @Composable get() = AppTheme.colors.ink
private val SubInkColor: Color
    @Composable get() = AppTheme.colors.softInk
private val DividerInk: Color
    @Composable get() = AppTheme.colors.divider
private val AccentBlue: Color
    @Composable get() = AppTheme.colors.accent
private val AccentRed: Color
    @Composable get() = AppTheme.colors.accent

private fun formatStorageSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.getDefault(), "%.2f GB", gb)
        mb >= 0.1 -> String.format(Locale.getDefault(), "%.2f MB", mb)
        else -> String.format(Locale.getDefault(), "%.0f KB", kb.coerceAtLeast(1.0))
    }
}
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@OptIn(ExperimentalCoilApi::class)
@Composable
fun SettingsScreen(
    onBackClick: () -> Unit,
    onOpenDownloadedMusic: () -> Unit = {},
    onLoggedOut: () -> Unit = {},
    startOnAudioQuality: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    AppSettingsManager.init(context)
    var subPage by remember {
        mutableStateOf(if (startOnAudioQuality) SettingsSubPage.AUDIO_QUALITY else SettingsSubPage.MAIN)
    }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var isRefreshingImages by remember { mutableStateOf(false) }
    var showUpdateImagesDialog by remember { mutableStateOf(false) }
    var imagesToUpdateCount by remember { mutableIntStateOf(0) }
    val handleBack: () -> Unit = {
        when (subPage) {
            SettingsSubPage.MAIN -> onBackClick()
            SettingsSubPage.AUDIO_QUALITY -> {
                if (startOnAudioQuality) onBackClick() else subPage = SettingsSubPage.MAIN
            }
            SettingsSubPage.CROSSFADE,
            SettingsSubPage.EQUALIZER,
            SettingsSubPage.DOWNLOAD_STORAGE,
            SettingsSubPage.DOWNLOADED_MANAGER,
            SettingsSubPage.MOBILE_DATA,
            SettingsSubPage.PLAYBACK_CACHE,
            SettingsSubPage.THEME,
            SettingsSubPage.MOTION,
            SettingsSubPage.INTERFACE -> subPage = SettingsSubPage.MAIN
            SettingsSubPage.MOBILE_STREAMING,
            SettingsSubPage.WIFI_STREAMING,
            SettingsSubPage.DOWNLOAD_QUALITY -> subPage = SettingsSubPage.AUDIO_QUALITY
        }
    }
    BackHandler(onBack = handleBack)
    when (subPage) {
        SettingsSubPage.DOWNLOAD_STORAGE -> {
            DownloadStorageLocationScreen(onBackClick = handleBack)
            return
        }
        SettingsSubPage.DOWNLOADED_MANAGER -> {
            DownloadedStorageManagerScreen(onBackClick = handleBack)
            return
        }
        SettingsSubPage.CROSSFADE -> {
            CrossfadeScreen(onBackClick = handleBack)
            return
        }
        SettingsSubPage.EQUALIZER -> {
            EqualizerSubScreen(onBackClick = handleBack)
            return
        }
        SettingsSubPage.AUDIO_QUALITY -> {
            AudioQualityScreen(
                onBackClick = handleBack,
                onOpenMobileStreaming = { subPage = SettingsSubPage.MOBILE_STREAMING },
                onOpenWifiStreaming = { subPage = SettingsSubPage.WIFI_STREAMING },
                onOpenDownloadQuality = { subPage = SettingsSubPage.DOWNLOAD_QUALITY }
            )
            return
        }
        SettingsSubPage.THEME -> {
            ThemeSubScreen(onBackClick = handleBack)
            return
        }
        SettingsSubPage.MOTION -> {
            MotionSubScreen(onBackClick = handleBack)
            return
        }
        SettingsSubPage.INTERFACE -> {
            InterfaceSubScreen(onBackClick = handleBack)
            return
        }
        SettingsSubPage.MOBILE_DATA -> {
            MobileDataSubScreen(onBackClick = handleBack)
            return
        }
        SettingsSubPage.MOBILE_STREAMING -> {
            QualityPickerSubScreen(
                title = "Mobile Data Streaming",
                options = listOf(
                    AudioQualityTier.HIGH_EFFICIENCY,
                    AudioQualityTier.HIGH_QUALITY,
                    AudioQualityTier.LOSSLESS,
                    AudioQualityTier.HI_RES_LOSSLESS
                ),
                selectedOption = AppSettingsManager.mobileDataQuality,
                isDownloadPicker = false,
                warnOnMobileData = true,
                onSelect = { AppSettingsManager.updateMobileDataQuality(context, it) },
                onBackClick = handleBack
            )
            return
        }
        SettingsSubPage.PLAYBACK_CACHE -> {
            PlaybackCacheSubScreen(onBackClick = handleBack)
            return
        }
        SettingsSubPage.WIFI_STREAMING -> {
            QualityPickerSubScreen(
                title = "Wi-Fi Streaming",
                options = listOf(
                    AudioQualityTier.HIGH_QUALITY,
                    AudioQualityTier.LOSSLESS,
                    AudioQualityTier.HI_RES_LOSSLESS
                ),
                selectedOption = AppSettingsManager.wifiStreamingQuality,
                isDownloadPicker = false,
                warnOnMobileData = false,
                onSelect = { AppSettingsManager.updateWifiStreamingQuality(context, it) },
                onBackClick = handleBack
            )
            return
        }
        SettingsSubPage.DOWNLOAD_QUALITY -> {
            QualityPickerSubScreen(
                title = "Downloads",
                options = listOf(
                    AudioQualityTier.HIGH_QUALITY,
                    AudioQualityTier.LOSSLESS,
                    AudioQualityTier.HI_RES_LOSSLESS
                ),
                selectedOption = AppSettingsManager.downloadQuality,
                isDownloadPicker = true,
                warnOnMobileData = AppSettingsManager.mobileDataEnabled && AppSettingsManager.mobileDataDownloadsEnabled,
                onSelect = { AppSettingsManager.updateDownloadQuality(context, it) },
                onBackClick = handleBack
            )
            return
        }
        SettingsSubPage.MAIN -> Unit
    }
    val crossfadeSummary = when (AppSettingsManager.crossfadeMode) {
        CrossfadeMode.AUTOMATIC -> "Automatic"
        CrossfadeMode.MANUAL -> {
            val s = AppSettingsManager.crossfadeManualSeconds
            if (s == 1) "1 Second" else "$s Seconds"
        }
        CrossfadeMode.OFF -> "Off"
    }
    val storageSummary = if (AppSettingsManager.useSdCardStorage && DownloadManager.getSdCardStorageDir(context) != null) {
        "SD Card"
    } else {
        "Device Storage"
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
// Top Bar
        val hideBackButton = AppSettingsManager.hideBackAndEditButtons
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (hideBackButton) 16.dp else 10.dp)
        ) {
            if (!hideBackButton) {
                IconButton(
                    onClick = handleBack,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = InkColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = "Settings",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = InkColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 170.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxSize()
        ) {
// ── 1. AUDIO ──
            item(key = "sec_audio") {
                SettingsSection(header = "AUDIO") {
                    SettingsNavRow(
                        title = "Audio Quality",
                        onClick = { subPage = SettingsSubPage.AUDIO_QUALITY }
                    )
                    SettingsRowDivider()
                    SettingsNavRow(
                        title = "Crossfade",
                        subtitle = crossfadeSummary,
                        onClick = { subPage = SettingsSubPage.CROSSFADE }
                    )
                    SettingsRowDivider()
                    val eqSubtitle = when {
                        com.creed.music.playback.equalizer.AutoEqManager.engine ==
                                com.creed.music.playback.equalizer.EqualizerEngine.SYSTEM -> "System Equaliser"
                        com.creed.music.playback.equalizer.AutoEqManager.enabled ->
                            com.creed.music.playback.equalizer.AutoEqManager.activeProfileName
                        else -> "Off"
                    }
                    SettingsNavRow(
                        title = "Equaliser",
                        subtitle = eqSubtitle,
                        onClick = { subPage = SettingsSubPage.EQUALIZER }
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        title = "Sound Check",
                        subtitle = "Automatically adjusts song playback volume to the same level.",
                        checked = AppSettingsManager.soundCheckEnabled,
                        onCheckedChange = { AppSettingsManager.updateSoundCheck(context, it) }
                    )
                }
            }
// ── 2. DOWNLOAD OPTIONS ──
            item(key = "sec_downloads") {
                SettingsSection(header = "DOWNLOAD OPTIONS") {
                    SettingsNavRow(
                        title = "Downloads",
                        subtitle = storageSummary,
                        showChevron = false,
                        onClick = { subPage = SettingsSubPage.DOWNLOAD_STORAGE }
                    )
                    SettingsRowDivider()
                    SettingsNavRow(
                        title = "Downloaded Music",
                        showChevron = false,
                        onClick = { subPage = SettingsSubPage.DOWNLOADED_MANAGER }
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        title = "Download Animated Covers",
                        subtitle = "Save animated album covers for offline playback when downloading songs.",
                        checked = AppSettingsManager.downloadAnimatedCovers,
                        onCheckedChange = { AppSettingsManager.updateDownloadAnimatedCovers(context, it) }
                    )
                    SettingsRowDivider()
                    SettingsNavRow(
                        title = if (isRefreshingImages) "Updating Images…" else "Update Images",
                        showChevron = false,
                        onClick = {
                            if (!isRefreshingImages) {
                                scope.launch {
                                    val count = withContext(Dispatchers.IO) {
                                        if (LibrarySyncManager.isReady()) {
                                            val dao = LibrarySyncManager.dao()
                                            dao.getAllAlbumsOnce()
                                                .count { !it.imageUrl.isNullOrBlank() } +
                                                    dao.getAllArtistsOnce()
                                                        .count { !it.imageUrl.isNullOrBlank() } +
                                                    dao.getAllPlaylistsOnce()
                                                        .count { !it.imageUrl.isNullOrBlank() }
                                        } else {
                                            0
                                        }
                                    }
                                    imagesToUpdateCount = count.coerceAtLeast(1)
                                    showUpdateImagesDialog = true
                                }
                            }
                        }
                    )
                }
            }
// ── 3. DATA ──
            item(key = "sec_data") {
                SettingsSection(header = "DATA") {
                    SettingsNavRow(
                        title = "Mobile Data",
                        subtitle = "Manage the use of mobile data for updating your library and loading artwork.",
                        showChevron = false,
                        onClick = { subPage = SettingsSubPage.MOBILE_DATA }
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        title = "Mobile Data Saver",
                        subtitle = "Sets your music and images quality to low and disables downloads.",
                        checked = AppSettingsManager.mobileDataSaverEnabled,
                        onCheckedChange = { AppSettingsManager.updateMobileDataSaver(context, it) }
                    )
                    SettingsRowDivider()
                    SettingsNavRow(
                        title = "Playback Cache",
                        subtitle = "Temporarily stores music on this device while you're listening to provide smoother playback and reduced data usage. Currently ${
                            formatPlaybackCacheLabel(
                                AppSettingsManager.playbackCacheMb
                            )
                        }.",
                        showChevron = false,
                        onClick = { subPage = SettingsSubPage.PLAYBACK_CACHE }
                    )
                }
            }
// ── 4. DISPLAY OPTIONS ──
            item(key = "sec_display") {
                SettingsSection(header = "DISPLAY OPTIONS") {
                    SettingsNavRow(
                        title = "Theme",
                        subtitle = AppSettingsManager.themeMode.title,
                        showChevron = false,
                        onClick = { subPage = SettingsSubPage.THEME }
                    )
                    SettingsRowDivider()
                    SettingsNavRow(
                        title = "Interface",
                        subtitle = "Customize navigation, mini player gestures, and layout.",
                        showChevron = false,
                        onClick = { subPage = SettingsSubPage.INTERFACE }
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        title = "Adaptive Background",
                        subtitle = "Match album, artist, playlist, and Now Playing backgrounds to the artwork.",
                        checked = AppSettingsManager.adaptiveBackgroundEnabled,
                        onCheckedChange = {
                            AppSettingsManager.updateAdaptiveBackgroundEnabled(
                                context,
                                it
                            )
                        }
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        title = "Artist Logos",
                        subtitle = "Display custom artist logos on artist pages instead of text titles.",
                        checked = AppSettingsManager.artistLogosEnabled,
                        onCheckedChange = {
                            AppSettingsManager.updateArtistLogosEnabled(context, it)
                        }
                    )
                    SettingsRowDivider()
                    SettingsNavRow(
                        title = "Motion",
                        subtitle = "Manage how animations are displayed.",
                        showChevron = false,
                        onClick = { subPage = SettingsSubPage.MOTION }
                    )
                }
            }
        }
    }
// Sign Out Confirmation
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = GroupCardBg,
            title = { Text("Sign Out?", fontWeight = FontWeight.Bold, color = InkColor) },
            text = { Text("You will need to enter your Jellyfin server URL and credentials again.", color = SubInkColor) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        JellyfinManager.logout()
                        onLoggedOut()
                    }
                ) {
                    Text("Sign Out", color = AccentRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel", color = AccentBlue)
                }
            }
        )
    }
// Update Images Confirmation Dialog
    if (showUpdateImagesDialog) {
        AlertDialog(
            onDismissRequest = { showUpdateImagesDialog = false },
            containerColor = GroupCardBg,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = "Update Images",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkColor
                )
            },
            text = {
                Text(
                    text = "Creed Music needs to update $imagesToUpdateCount ${if (imagesToUpdateCount == 1) "image" else "images"} in your library.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = SubInkColor
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUpdateImagesDialog = false
                        isRefreshingImages = true
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                Coil.imageLoader(context).diskCache?.clear()
                                Coil.imageLoader(context).memoryCache?.clear()
                            }
                            isRefreshingImages = false
                            Toast.makeText(context, "Images updated", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("OK", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showUpdateImagesDialog = false }) {
                    Text("LATER", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}
/* ───────────────────── Downloads Storage Location Subpage ───────────────────── */
@Composable
private fun DownloadStorageLocationScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val hasSdCard = remember { DownloadManager.getSdCardStorageDir(context) != null }
    val useSdCard = AppSettingsManager.useSdCardStorage && hasSdCard
    val freeBytes = remember(useSdCard) {
        DownloadManager.getAvailableFreeBytes(useSdCard, context)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        val hideBackButton = AppSettingsManager.hideBackAndEditButtons
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (hideBackButton) 16.dp else 10.dp)
        ) {
            if (!hideBackButton) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = InkColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = "Downloads",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = InkColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(GroupCardBg)
        ) {
// Device Storage
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { AppSettingsManager.updateUseSdCardStorage(context, false) }
                    .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
            ) {
                Text(
                    text = "Device Storage",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = InkColor,
                    modifier = Modifier.weight(1f)
                )
                RadioButton(
                    selected = !useSdCard,
                    onClick = { AppSettingsManager.updateUseSdCardStorage(context, false) },
                    colors = RadioButtonDefaults.colors(
                        selectedColor = AccentBlue,
                        unselectedColor = AppTheme.colors.faintInk
                    )
                )
            }
            SettingsRowDivider()
// SD Card
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = hasSdCard) {
                        AppSettingsManager.updateUseSdCardStorage(context, true)
                    }
                    .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
            ) {
                Text(
                    text = "SD Card",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (hasSdCard) InkColor else AppTheme.colors.faintInk,
                    modifier = Modifier.weight(1f)
                )
                RadioButton(
                    selected = useSdCard,
                    enabled = hasSdCard,
                    onClick = { AppSettingsManager.updateUseSdCardStorage(context, true) },
                    colors = RadioButtonDefaults.colors(
                        selectedColor = AccentBlue,
                        unselectedColor = AppTheme.colors.faintInk,
                        disabledUnselectedColor = AppTheme.colors.faintInk
                    )
                )
            }
        }
        Text(
            text = "${formatStorageSize(freeBytes)} Free.",
            fontSize = 13.sp,
            color = SubInkColor,
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 6.dp)
        )
    }
}
/* ───────────────────────── Mobile Data Subpage ───────────────────────── */
@Composable
private fun MobileDataSubScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val useMobileData = AppSettingsManager.mobileDataEnabled
    val streamingOn = useMobileData
    val downloadsOn = useMobileData && AppSettingsManager.mobileDataDownloadsEnabled
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        val hideBackButton = AppSettingsManager.hideBackAndEditButtons
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (hideBackButton) 16.dp else 10.dp)
        ) {
            if (!hideBackButton) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = InkColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = "Mobile Data",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = InkColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(GroupCardBg)
        ) {
            SettingsToggleRow(
                title = "Use Mobile Data",
                checked = useMobileData,
                onCheckedChange = { AppSettingsManager.updateMobileData(context, it) }
            )
            SettingsRowDivider()
            MobileDataChildToggleRow(
                title = "Streaming",
                checked = streamingOn,
                enabled = useMobileData,
                onCheckedChange = { AppSettingsManager.updateMobileData(context, it) }
            )
            SettingsRowDivider()
            MobileDataChildToggleRow(
                title = "Downloads",
                checked = downloadsOn,
                enabled = useMobileData,
                onCheckedChange = { AppSettingsManager.updateMobileDataDownloads(context, it) }
            )
        }
    }
}
/* ───────────────────────── Playback Cache Subpage ───────────────────────── */
private fun formatPlaybackCacheLabel(mb: Int): String = when (mb) {
    1000 -> "1 GB"
    2000 -> "2 GB"
    5000 -> "5 GB"
    else -> "$mb MB"
}
@Composable
private fun PlaybackCacheSubScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val selectedMb = AppSettingsManager.playbackCacheMb
    val options = listOf(0, 200, 500, 1000, 2000, 5000)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        val hideBackButton = AppSettingsManager.hideBackAndEditButtons
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (hideBackButton) 16.dp else 10.dp)
        ) {
            if (!hideBackButton) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = InkColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = "Playback Cache",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = InkColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(GroupCardBg)
        ) {
            options.forEachIndexed { index, mb ->
                if (index > 0) SettingsRowDivider()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { AppSettingsManager.updatePlaybackCacheMb(context, mb) }
                        .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
                ) {
                    Text(
                        text = formatPlaybackCacheLabel(mb),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = InkColor,
                        modifier = Modifier.weight(1f)
                    )
                    RadioButton(
                        selected = selectedMb == mb,
                        onClick = { AppSettingsManager.updatePlaybackCacheMb(context, mb) },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = AccentBlue,
                            unselectedColor = AppTheme.colors.faintInk
                        )
                    )
                }
            }
        }
    }
}
@Composable
private fun MobileDataChildToggleRow(
    title: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
            color = if (enabled) InkColor else AppTheme.colors.faintInk,
            modifier = Modifier.weight(1f).padding(end = 16.dp)
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AppTheme.colors.onAccent,
                checkedTrackColor = AccentBlue,
                uncheckedThumbColor = InkColor,
                uncheckedTrackColor = AppTheme.colors.pillFill,
                uncheckedBorderColor = Color.Transparent,
                disabledCheckedThumbColor = AppTheme.colors.onAccent,
                disabledCheckedTrackColor = AppTheme.colors.faintInk,
                disabledUncheckedThumbColor = AppTheme.colors.faintInk,
                disabledUncheckedTrackColor = AppTheme.colors.pillFill,
                disabledUncheckedBorderColor = Color.Transparent
            )
        )
    }
}
/* ───────────────────── Downloaded Music Storage Manager Subpage ───────────────────── */
private data class DownloadedSongEntry(
    val id: UUID,
    val title: String,
    val artist: String,
    val albumTitle: String,
    val imageUrl: String?,
    val sizeBytes: Long
)
private data class DownloadedAlbumEntry(
    val title: String,
    val artist: String,
    val imageUrl: String?,
    val songs: List<DownloadedSongEntry>,
    val totalBytes: Long
)
private data class DownloadedArtistEntry(
    val name: String,
    val imageUrl: String?,
    val albums: List<DownloadedAlbumEntry>,
    val totalSongs: Int,
    val totalBytes: Long
)
@Composable
private fun DownloadedStorageManagerScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    var allSongs by remember { mutableStateOf<List<DownloadedSongEntry>>(emptyList()) }
    var artistAvatars by remember { mutableStateOf<Map<String, String?>>(emptyMap()) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var selectedArtistName by remember { mutableStateOf<String?>(null) }
    var selectedAlbumTitle by remember { mutableStateOf<String?>(null) }
    var isEditing by remember { mutableStateOf(false) }
    val selectedTrackIds = remember { mutableStateListOf<UUID>() }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    LaunchedEffect(refreshTrigger) {
        val loaded = withContext(Dispatchers.IO) {
            val downloadedIds = DownloadManager.getDownloadedTrackIds()
            val dao = if (LibrarySyncManager.isReady()) LibrarySyncManager.dao() else null
            val cachedTracksById = dao?.getAllTracksOnce()?.associateBy { it.id }.orEmpty()
            val cachedArtists = dao?.getAllArtistsOnce().orEmpty()
            val avatarMap = cachedArtists.associate { it.name.lowercase().trim() to it.imageUrl }
            val entries = downloadedIds.mapNotNull { id ->
                val size = DownloadManager.getDownloadedFileSize(id)
                if (size <= 0L) return@mapNotNull null
                val entity = cachedTracksById[id.toString()]
                DownloadedSongEntry(
                    id = id,
                    title = entity?.title ?: "Track $id",
                    artist = entity?.artist?.ifBlank { "Unknown Artist" } ?: "Unknown Artist",
                    albumTitle = entity?.albumTitle?.ifBlank { "Unknown Album" } ?: "Unknown Album",
                    imageUrl = entity?.imageUrl,
                    sizeBytes = size
                )
            }
            entries to avatarMap
        }
        allSongs = loaded.first
        artistAvatars = loaded.second
    }
    val groupedArtists = remember(allSongs, artistAvatars) {
        allSongs
            .groupBy { it.artist }
            .map { (artistName, songs) ->
                val albums = songs
                    .groupBy { it.albumTitle }
                    .map { (albumTitle, albumSongs) ->
                        DownloadedAlbumEntry(
                            title = albumTitle,
                            artist = artistName,
                            imageUrl = albumSongs.firstNotNullOfOrNull { it.imageUrl },
                            songs = albumSongs.sortedBy { it.title.lowercase() },
                            totalBytes = albumSongs.sumOf { it.sizeBytes }
                        )
                    }
                    .sortedByDescending { it.totalBytes }
                val directAvatar = artistAvatars[artistName.lowercase().trim()]
                    ?: artistName.split("&", ",").firstNotNullOfOrNull { part ->
                        artistAvatars[part.lowercase().trim()]
                    }
                    ?: albums.firstNotNullOfOrNull { it.imageUrl }
                DownloadedArtistEntry(
                    name = artistName,
                    imageUrl = directAvatar,
                    albums = albums,
                    totalSongs = songs.size,
                    totalBytes = songs.sumOf { it.sizeBytes }
                )
            }
            .sortedByDescending { it.totalBytes }
    }
    val currentArtist = groupedArtists.find { it.name == selectedArtistName }
    val currentAlbum = currentArtist?.albums?.find { it.title == selectedAlbumTitle }
    val handleLevelBack: () -> Unit = {
        if (isEditing) {
            isEditing = false
            selectedTrackIds.clear()
        } else if (selectedAlbumTitle != null) {
            selectedAlbumTitle = null
        } else if (selectedArtistName != null) {
            selectedArtistName = null
        } else {
            onBackClick()
        }
    }
    BackHandler(onBack = handleLevelBack)
    val topTitle = when {
        currentAlbum != null -> currentAlbum.title
        currentArtist != null -> currentArtist.name
        else -> "Downloaded"
    }
    fun toggleTrackSelection(ids: List<UUID>) {
        val allSelected = ids.isNotEmpty() && ids.all { it in selectedTrackIds }
        if (allSelected) {
            selectedTrackIds.removeAll(ids)
        } else {
            ids.forEach { if (it !in selectedTrackIds) selectedTrackIds.add(it) }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        val hideBackButton = AppSettingsManager.hideBackAndEditButtons
        val hasTrailingAction = isEditing || allSongs.isNotEmpty()
        val hasHeaderButtons = !hideBackButton || hasTrailingAction
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (hasHeaderButtons) 10.dp else 16.dp)
        ) {
            if (!hideBackButton) {
                IconButton(
                    onClick = handleLevelBack,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = InkColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = topTitle,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = InkColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 96.dp)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                if (isEditing) {
                    if (selectedTrackIds.isNotEmpty()) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(GroupCardBg)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete selected",
                                tint = InkColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            isEditing = false
                            selectedTrackIds.clear()
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(AccentBlue)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Done",
                            tint = AppTheme.colors.onAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else if (allSongs.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            selectedTrackIds.clear()
                            isEditing = true
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(GroupCardBg)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit Downloads",
                            tint = InkColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        if (allSongs.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = "No Downloaded Music",
                    fontSize = 16.sp,
                    color = SubInkColor
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 170.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                when {
// ── LEVEL 3: SONGS IN ALBUM ──
                    currentAlbum != null -> {
                        item(key = "album_songs") {
                            SettingsSection(header = "SONGS") {
                                currentAlbum.songs.forEachIndexed { index, song ->
                                    if (index > 0) SettingsRowDivider()
                                    val checked = song.id in selectedTrackIds
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = isEditing) {
                                                toggleTrackSelection(listOf(song.id))
                                            }
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(AppTheme.colors.pillFill)
                                        ) {
                                            if (song.imageUrl != null) {
                                                StaticOriginalImage(
                                                    imageUrl = song.imageUrl,
                                                    contentDescription = song.title,
                                                    contentScale = ContentScale.Crop,
                                                    maxSizePx = 150,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Filled.MusicNote,
                                                    contentDescription = null,
                                                    tint = SubInkColor
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Text(
                                            text = song.title,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = InkColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 10.dp)
                                        )
                                        Text(
                                            text = formatStorageSize(song.sizeBytes),
                                            fontSize = 15.sp,
                                            color = SubInkColor
                                        )
                                        if (isEditing) {
                                            Spacer(modifier = Modifier.width(12.dp))
                                            CreedSquareCheckbox(checked = checked)
                                        }
                                    }
                                }
                            }
                        }
                    }
// ── LEVEL 2: ALBUMS BY ARTIST ──
                    currentArtist != null -> {
                        item(key = "artist_albums") {
                            SettingsSection(header = "ALBUMS") {
                                currentArtist.albums.forEachIndexed { index, album ->
                                    if (index > 0) SettingsRowDivider()
                                    val albumIds = album.songs.map { it.id }
                                    val checked = albumIds.isNotEmpty() && albumIds.all { it in selectedTrackIds }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (isEditing) {
                                                    toggleTrackSelection(albumIds)
                                                } else {
                                                    selectedAlbumTitle = album.title
                                                }
                                            }
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(AppTheme.colors.pillFill)
                                        ) {
                                            if (album.imageUrl != null) {
                                                StaticOriginalImage(
                                                    imageUrl = album.imageUrl,
                                                    contentDescription = album.title,
                                                    contentScale = ContentScale.Crop,
                                                    maxSizePx = 150,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Filled.MusicNote,
                                                    contentDescription = null,
                                                    tint = SubInkColor
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                            Text(
                                                text = album.title,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = InkColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${album.songs.size} ${if (album.songs.size == 1) "song" else "songs"}",
                                                fontSize = 13.sp,
                                                color = SubInkColor
                                            )
                                        }
                                        Text(
                                            text = formatStorageSize(album.totalBytes),
                                            fontSize = 15.sp,
                                            color = SubInkColor
                                        )
                                        if (isEditing) {
                                            Spacer(modifier = Modifier.width(12.dp))
                                            CreedSquareCheckbox(checked = checked)
                                        }
                                    }
                                }
                            }
                        }
                    }
// ── LEVEL 1: ALL DOWNLOADS + ARTISTS ──
                    else -> {
                        item(key = "music_summary") {
                            val totalBytes = allSongs.sumOf { it.sizeBytes }
                            val allIds = allSongs.map { it.id }
                            val allChecked = allIds.isNotEmpty() && allIds.all { it in selectedTrackIds }
                            SettingsSection(header = "MUSIC") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = isEditing) {
                                            toggleTrackSelection(allIds)
                                        }
                                        .padding(horizontal = 18.dp, vertical = 16.dp)
                                ) {
                                    Text(
                                        text = "All Downloads",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = InkColor,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = formatStorageSize(totalBytes),
                                        fontSize = 15.sp,
                                        color = SubInkColor
                                    )
                                    if (isEditing) {
                                        Spacer(modifier = Modifier.width(12.dp))
                                        CreedSquareCheckbox(checked = allChecked)
                                    }
                                }
                            }
                        }
                        item(key = "artists_breakdown") {
                            SettingsSection(header = "ARTISTS") {
                                groupedArtists.forEachIndexed { index, artist ->
                                    if (index > 0) SettingsRowDivider()
                                    val artistTrackIds = artist.albums.flatMap { alb -> alb.songs.map { it.id } }
                                    val checked = artistTrackIds.isNotEmpty() && artistTrackIds.all { it in selectedTrackIds }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (isEditing) {
                                                    toggleTrackSelection(artistTrackIds)
                                                } else {
                                                    selectedArtistName = artist.name
                                                }
                                            }
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(CircleShape)
                                                .background(AppTheme.colors.pillFill)
                                        ) {
                                            if (artist.imageUrl != null) {
                                                StaticOriginalImage(
                                                    imageUrl = artist.imageUrl,
                                                    contentDescription = artist.name,
                                                    contentScale = ContentScale.Crop,
                                                    maxSizePx = 150,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Filled.Person,
                                                    contentDescription = null,
                                                    tint = SubInkColor
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                            Text(
                                                text = artist.name,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = InkColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${artist.totalSongs} ${if (artist.totalSongs == 1) "song" else "songs"}",
                                                fontSize = 13.sp,
                                                color = SubInkColor
                                            )
                                        }
                                        Text(
                                            text = formatStorageSize(artist.totalBytes),
                                            fontSize = 15.sp,
                                            color = SubInkColor
                                        )
                                        if (isEditing) {
                                            Spacer(modifier = Modifier.width(12.dp))
                                            CreedSquareCheckbox(checked = checked)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showDeleteConfirm) {
        val count = selectedTrackIds.size
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = GroupCardBg,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = if (count == 1) "Remove Download?" else "Remove $count Downloads?",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkColor
                )
            },
            text = {
                Text(
                    text = "These downloaded files will be deleted from your device storage.",
                    fontSize = 14.sp,
                    color = SubInkColor
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        DownloadManager.deleteDownloads(selectedTrackIds.toList())
                        selectedTrackIds.clear()
                        isEditing = false
                        showDeleteConfirm = false
                        refreshTrigger++
                        Toast.makeText(context, "Downloads removed", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Remove", color = AccentRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}
@Composable
private fun CreedSquareCheckbox(checked: Boolean) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(if (checked) InkColor else Color.Transparent)
            .border(
                width = 1.5.dp,
                color = if (checked) InkColor else CardBorder,
                shape = RoundedCornerShape(5.dp)
            )
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = ScreenBg,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
/* ───────────────────────────── Crossfade Subpage ───────────────────────────── */
@Composable
private fun CrossfadeScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val selectedMode = AppSettingsManager.crossfadeMode
    val manualSeconds = AppSettingsManager.crossfadeManualSeconds
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        val hideBackButton = AppSettingsManager.hideBackAndEditButtons
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (hideBackButton) 16.dp else 10.dp)
        ) {
            if (!hideBackButton) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = InkColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = "Crossfade",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = InkColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(GroupCardBg)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { AppSettingsManager.updateCrossfadeMode(context, CrossfadeMode.AUTOMATIC) }
                    .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Automatic",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = InkColor
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Set crossfade length automatically based on what's playing",
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        color = SubInkColor
                    )
                }
                RadioButton(
                    selected = selectedMode == CrossfadeMode.AUTOMATIC,
                    onClick = { AppSettingsManager.updateCrossfadeMode(context, CrossfadeMode.AUTOMATIC) },
                    colors = RadioButtonDefaults.colors(
                        selectedColor = AccentBlue,
                        unselectedColor = AppTheme.colors.faintInk
                    )
                )
            }
            SettingsRowDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { AppSettingsManager.updateCrossfadeMode(context, CrossfadeMode.MANUAL) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Manual",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            color = InkColor
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val manualSub = if (selectedMode == CrossfadeMode.MANUAL) {
                            if (manualSeconds == 1) "1 Second" else "$manualSeconds Seconds"
                        } else {
                            "Set the same crossfade length for all songs"
                        }
                        Text(
                            text = manualSub,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            color = SubInkColor
                        )
                    }
                    RadioButton(
                        selected = selectedMode == CrossfadeMode.MANUAL,
                        onClick = { AppSettingsManager.updateCrossfadeMode(context, CrossfadeMode.MANUAL) },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = AccentBlue,
                            unselectedColor = AppTheme.colors.faintInk
                        )
                    )
                }
                AnimatedVisibility(
                    visible = selectedMode == CrossfadeMode.MANUAL,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp)
                    ) {
                        Text(
                            text = "1s",
                            fontSize = 13.sp,
                            color = SubInkColor
                        )
                        CrossfadeSlider(
                            value = manualSeconds,
                            onValueChange = { AppSettingsManager.updateCrossfadeManualSeconds(context, it) },
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "12s",
                            fontSize = 13.sp,
                            color = SubInkColor
                        )
                    }
                }
            }
            SettingsRowDivider()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { AppSettingsManager.updateCrossfadeMode(context, CrossfadeMode.OFF) }
                    .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
            ) {
                Text(
                    text = "Off",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = InkColor,
                    modifier = Modifier.weight(1f)
                )
                RadioButton(
                    selected = selectedMode == CrossfadeMode.OFF,
                    onClick = { AppSettingsManager.updateCrossfadeMode(context, CrossfadeMode.OFF) },
                    colors = RadioButtonDefaults.colors(
                        selectedColor = AccentBlue,
                        unselectedColor = AppTheme.colors.faintInk
                    )
                )
            }
        }
    }
}
@Composable
private fun CrossfadeSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val thumbSizeDp = 18.dp
    val thumbSizePx = with(density) { thumbSizeDp.toPx() }
    var widthPx by remember { mutableIntStateOf(0) }

    val fraction = ((value - 1).coerceIn(0, 11)) / 11f
    val usableWidthPx = (widthPx - thumbSizePx).coerceAtLeast(1f)

    fun offsetToValue(xPx: Float): Int {
        val clamped = (xPx - thumbSizePx / 2f).coerceIn(0f, usableWidthPx)
        val pct = clamped / usableWidthPx
        return (1 + (pct * 11f).roundToInt()).coerceIn(1, 12)
    }

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .height(28.dp)
            .onSizeChanged { widthPx = it.width }
            .pointerInput(widthPx) {
                detectTapGestures { offset ->
                    onValueChange(offsetToValue(offset.x))
                }
            }
            .pointerInput(widthPx) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onValueChange(offsetToValue(change.position.x))
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape)
                .background(AppTheme.colors.pillFill)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(AccentBlue)
            )
        }

        Box(
            modifier = Modifier
                .offset { IntOffset((fraction * usableWidthPx).roundToInt(), 0) }
                .size(thumbSizeDp)
                .clip(CircleShape)
                .background(AccentBlue)
        )
    }
}

/* ─────────────────────────── Audio Quality Main Screen ─────────────────────────── */
@Composable
private fun AudioQualityScreen(
    onBackClick: () -> Unit,
    onOpenMobileStreaming: () -> Unit,
    onOpenWifiStreaming: () -> Unit,
    onOpenDownloadQuality: () -> Unit
) {
    val context = LocalContext.current
    val losslessOn = AppSettingsManager.losslessEnabled
    fun displayTierLabel(tier: AudioQualityTier): String {
        return if (!losslessOn && (tier == AudioQualityTier.LOSSLESS || tier == AudioQualityTier.HI_RES_LOSSLESS)) {
            AudioQualityTier.HIGH_QUALITY.title
        } else {
            tier.title
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        val hideBackButton = AppSettingsManager.hideBackAndEditButtons
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (hideBackButton) 16.dp else 10.dp)
        ) {
            if (!hideBackButton) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = InkColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = "Audio Quality",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = InkColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(GroupCardBg)
        ) {
            SettingsToggleRow(
                title = "Lossless Audio",
                subtitle = "Lossless files preserve every detail of the original audio. Turning this on will consume significantly more data.",
                checked = losslessOn,
                onCheckedChange = { AppSettingsManager.updateLosslessEnabled(context, it) }
            )
            SettingsRowDivider()
            SettingsNavRow(
                title = "Mobile Data Streaming",
                subtitle = displayTierLabel(AppSettingsManager.mobileDataQuality),
                showChevron = false,
                onClick = onOpenMobileStreaming
            )
            SettingsRowDivider()
            SettingsNavRow(
                title = "Wi-Fi Streaming",
                subtitle = displayTierLabel(AppSettingsManager.wifiStreamingQuality),
                showChevron = false,
                onClick = onOpenWifiStreaming
            )
            SettingsRowDivider()
            SettingsNavRow(
                title = "Downloads",
                subtitle = displayTierLabel(AppSettingsManager.downloadQuality),
                showChevron = false,
                onClick = onOpenDownloadQuality
            )
        }
    }
}

/* ───────────────────── Mobile / Wi-Fi / Downloads Quality Subpage ───────────────────── */
@Composable
private fun QualityPickerSubScreen(
    title: String,
    options: List<AudioQualityTier>,
    selectedOption: AudioQualityTier,
    isDownloadPicker: Boolean,
    warnOnMobileData: Boolean,
    onSelect: (AudioQualityTier) -> Unit,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    var pendingDataWarningTier by remember { mutableStateOf<AudioQualityTier?>(null) }
    var pendingDacWarningTier by remember { mutableStateOf<AudioQualityTier?>(null) }
    var showAboutLosslessDialog by remember { mutableStateOf(false) }
    fun handleTierTap(tier: AudioQualityTier) {
        if (tier == selectedOption) return
        if ((tier == AudioQualityTier.LOSSLESS || tier == AudioQualityTier.HI_RES_LOSSLESS) &&
            !AppSettingsManager.losslessEnabled
        ) {
            AppSettingsManager.updateLosslessEnabled(context, true)
        }
        val needsDataWarning = warnOnMobileData &&
                (tier == AudioQualityTier.LOSSLESS || tier == AudioQualityTier.HI_RES_LOSSLESS)
        if (needsDataWarning) {
            pendingDataWarningTier = tier
        } else if (tier == AudioQualityTier.HI_RES_LOSSLESS) {
            pendingDacWarningTier = tier
        } else {
            onSelect(tier)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        val hideBackButton = AppSettingsManager.hideBackAndEditButtons
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (hideBackButton) 16.dp else 10.dp)
        ) {
            if (!hideBackButton) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = InkColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = InkColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 170.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GroupCardBg)
                ) {
                    options.forEachIndexed { index, option ->
                        if (index > 0) SettingsRowDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { handleTierTap(option) }
                                .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = option.title,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = InkColor
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = option.subtitle,
                                    fontSize = 14.sp,
                                    color = SubInkColor
                                )
                            }
                            RadioButton(
                                selected = selectedOption == option,
                                onClick = { handleTierTap(option) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = AccentBlue,
                                    unselectedColor = AppTheme.colors.faintInk
                                )
                            )
                        }
                    }
                }
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    if (isDownloadPicker) {
                        Text(
                            text = "Lossless files will use significantly more space on your device.",
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = SubInkColor
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "10 GB of space could store approximately:\n" +
                                    "- 3,000 songs at High Quality\n" +
                                    "- 1,000 songs with Lossless\n" +
                                    "- 200 songs with Hi-Res Lossless",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = SubInkColor
                        )
                    } else {
                        Text(
                            text = "Lossless streaming will consume significantly more data.",
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = SubInkColor
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        val estimates = buildString {
                            append("A 3-minute song will be approximately:\n")
                            if (AudioQualityTier.HIGH_EFFICIENCY in options) {
                                append("- 1.5 MB with High Efficiency\n")
                            }
                            append("- 6 MB with High Quality at 256 kbps\n")
                            append("- 36 MB with Lossless at 24-bit/48 kHz\n")
                            append("- 145 MB with Hi-Res Lossless at 24-bit/192 kHz")
                        }
                        Text(
                            text = estimates,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = SubInkColor
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Support varies and depends on song availability, network conditions, and connected speaker or headphone capability.",
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = SubInkColor
                        )
                    }
                }
            }
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GroupCardBg)
                        .clickable { showAboutLosslessDialog = true }
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Text(
                        text = "About Lossless Audio",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = InkColor,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "↗",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AccentBlue
                    )
                }
            }
        }
    }
    val dataTier = pendingDataWarningTier
    if (dataTier != null) {
        val isHiRes = dataTier == AudioQualityTier.HI_RES_LOSSLESS
        val dialogTitle = when {
            isDownloadPicker -> "Confirm Hi-Res Downloads"
            isHiRes -> "Confirm Hi-Res Lossless Streaming"
            else -> "Confirm Lossless Streaming"
        }
        val dialogBody = when {
            isDownloadPicker ->
                "Mobile Data Downloads are turned on. Hi-Res Lossless files are very large and will consume significantly more data. It's not recommended to download Hi-Res Lossless using a mobile data connection."
            isHiRes ->
                "Hi-Res Lossless streaming will consume significantly more data than High Quality and is not recommended for mobile data connections."
            else ->
                "Lossless streaming will consume significantly more data than High Quality and is not recommended for mobile data connections."
        }
        val confirmText = when {
            isDownloadPicker -> "Turn on Hi-Res Downloads"
            isHiRes -> "Stream Hi-Res Lossless"
            else -> "Stream Lossless"
        }
        AlertDialog(
            onDismissRequest = { pendingDataWarningTier = null },
            containerColor = GroupCardBg,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = dialogTitle,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkColor
                )
            },
            text = {
                Text(
                    text = dialogBody,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = SubInkColor
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDataWarningTier = null
                        if (isHiRes && !isDownloadPicker) {
                            pendingDacWarningTier = dataTier
                        } else {
                            onSelect(dataTier)
                        }
                    }
                ) {
                    Text(confirmText, color = AccentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDataWarningTier = null }) {
                    Text("Cancel", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
    val dacTier = pendingDacWarningTier
    if (dacTier != null) {
        AlertDialog(
            onDismissRequest = { pendingDacWarningTier = null },
            containerColor = GroupCardBg,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = "External Hardware Suggested",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkColor
                )
            },
            text = {
                Text(
                    text = "To play content in Hi-Res Lossless at full resolution, you will need an external digital-to-analog converter.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = SubInkColor
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDacWarningTier = null
                        onSelect(dacTier)
                    }
                ) {
                    Text("OK", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDacWarningTier = null }) {
                    Text("Cancel", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
    if (showAboutLosslessDialog) {
        AlertDialog(
            onDismissRequest = { showAboutLosslessDialog = false },
            containerColor = GroupCardBg,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text("About Lossless Audio", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = InkColor)
            },
            text = {
                Text(
                    text = "Lossless audio streams the original uncompressed/lossless files (such as FLAC or ALAC) directly from your Jellyfin server without transcoding. High Quality and High Efficiency transcode audio to AAC to save bandwidth.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = SubInkColor
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutLosslessDialog = false }) {
                    Text("OK", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}
/* ───────────────────────────── Shared Settings Rows ───────────────────────────── */
@Composable
private fun SettingsSection(
    header: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = header,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
            color = SubInkColor,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(GroupCardBg),
            content = content
        )
    }
}
@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        thickness = 0.7.dp,
        color = DividerInk,
        modifier = Modifier.padding(start = 18.dp)
    )
}
@Composable
private fun SettingsNavRow(
    title: String,
    subtitle: String? = null,
    showChevron: Boolean = true,
    enabled: Boolean = true,
    onLockedClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled || onLockedClick != null) {
                if (enabled) onClick() else onLockedClick?.invoke()
            }
            .padding(horizontal = 18.dp, vertical = 15.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
        Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) InkColor else AppTheme.colors.faintInk
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    color = if (enabled) SubInkColor else AppTheme.colors.faintInk.copy(alpha = 0.75f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = AppTheme.colors.faintInk,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onLockedClick: (() -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled || onLockedClick != null,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (enabled) onCheckedChange(!checked) else onLockedClick?.invoke()
            }
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {


        Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) InkColor else AppTheme.colors.faintInk
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    color = if (enabled) SubInkColor else AppTheme.colors.faintInk.copy(alpha = 0.75f)
                )
            }
        }
        Switch(
            checked = if (enabled) checked else false,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AppTheme.colors.onAccent,
                checkedTrackColor = AccentBlue,
                uncheckedThumbColor = InkColor,
                uncheckedTrackColor = AppTheme.colors.pillFill,
                uncheckedBorderColor = Color.Transparent,
                disabledUncheckedThumbColor = AppTheme.colors.faintInk,
                disabledUncheckedTrackColor = AppTheme.colors.pillFill,
                disabledUncheckedBorderColor = Color.Transparent
            )
        )
    }
}
/* ───────────────────────── Theme Subpage ───────────────────────── */
@Composable
private fun ThemeSubScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val selectedTheme = AppSettingsManager.themeMode
    val selectedPackPkg = CustomIconPackManager.selectedPackageName

    LaunchedEffect(Unit) {
        CustomIconPackManager.init(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        val hideBackButton = AppSettingsManager.hideBackAndEditButtons
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (hideBackButton) 16.dp else 10.dp)
        ) {
            if (!hideBackButton) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = InkColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = "Theme",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = InkColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 170.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "theme_appearance") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsSection(header = "APPEARANCE") {
                        ThemeMode.entries.forEachIndexed { index, mode ->
                            if (index > 0) SettingsRowDivider()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { AppSettingsManager.updateThemeMode(context, mode) }
                                    .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
                            ) {
                                Text(
                                    text = mode.title,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = InkColor,
                                    modifier = Modifier.weight(1f)
                                )
                                RadioButton(
                                    selected = selectedTheme == mode,
                                    onClick = { AppSettingsManager.updateThemeMode(context, mode) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = AccentBlue,
                                        unselectedColor = AppTheme.colors.faintInk
                                    )
                                )
                            }
                        }
                    }
                    Text(
                        text = "Choose Light or Dark, or follow the System Appearance.",
                        fontSize = 13.sp,
                        color = SubInkColor,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            item(key = "theme_icon_pack") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsSection(header = "ICON PACK") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { CustomIconPackManager.selectPack(null) }
                                .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
                        ) {
                            Text(
                                text = "Default",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium,
                                color = InkColor,
                                modifier = Modifier.weight(1f)
                            )
                            RadioButton(
                                selected = selectedPackPkg == null,
                                onClick = { CustomIconPackManager.selectPack(null) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = AccentBlue,
                                    unselectedColor = AppTheme.colors.faintInk
                                )
                            )
                        }

                        CustomIconPackManager.installedPacks.forEach { pack ->
                            SettingsRowDivider()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { CustomIconPackManager.selectPack(pack.packageName) }
                                    .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
                            ) {
                                Text(
                                    text = pack.label,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = InkColor,
                                    modifier = Modifier.weight(1f)
                                )
                                RadioButton(
                                    selected = selectedPackPkg == pack.packageName,
                                    onClick = { CustomIconPackManager.selectPack(pack.packageName) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = AccentBlue,
                                        unselectedColor = AppTheme.colors.faintInk
                                    )
                                )
                            }
                        }
                    }
                    Text(
                        text = if (CustomIconPackManager.installedPacks.isEmpty()) {
                            "Install any compatible Creed Music icon pack APK on your device to customize app icons."
                        } else {
                            "Select an installed icon pack to replace default navigation, playback, and audio badge icons."
                        },
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = SubInkColor,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}
/* ───────────────────────── Motion Subpage ───────────────────────── */
@Composable
private fun MotionSubScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        val hideBackButton = AppSettingsManager.hideBackAndEditButtons
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (hideBackButton) 16.dp else 10.dp)
        ) {
            if (!hideBackButton) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = InkColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = "Motion",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = InkColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(GroupCardBg)
        ) {
            SettingsToggleRow(
                title = "Animated Art",
                subtitle = "Playlist, album, artist pages and other artwork will automatically play.",
                checked = AppSettingsManager.animatedArtEnabled,
                onCheckedChange = { AppSettingsManager.updateAnimatedArtEnabled(context, it) }
            )
            SettingsRowDivider()
            SettingsToggleRow(
                title = "Reduce Now Playing Motion",
                subtitle = "Slow down the animated backdrop in Now Playing.",
                checked = AppSettingsManager.reduceNowPlayingMotion,
                onCheckedChange = { AppSettingsManager.updateReduceNowPlayingMotion(context, it) }
            )
        }
    }
}
/* ───────────────────────── Interface Subpage ───────────────────────── */
@Composable
private fun InterfaceSubScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        val hideBackButton = AppSettingsManager.hideBackAndEditButtons
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (hideBackButton) 16.dp else 10.dp)
        ) {
            if (!hideBackButton) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = InkColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = "Interface",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = InkColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 170.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "interface_mini_player") {
                SettingsSection(header = "MINI PLAYER") {
                    SettingsToggleRow(
                        title = "Swipe to Skip Tracks",
                        subtitle = "Swipe left or right on the mini player to change tracks.",
                        checked = AppSettingsManager.miniPlayerSwipeEnabled,
                        onCheckedChange = { AppSettingsManager.updateMiniPlayerSwipeEnabled(context, it) }
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        title = "Hide Next Button",
                        subtitle = "Remove the skip next button from the mini player.",
                        checked = AppSettingsManager.miniPlayerHideNextButton,
                        onCheckedChange = { AppSettingsManager.updateMiniPlayerHideNextButton(context, it) }
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        title = "Hide Previous Button",
                        subtitle = "Remove the previous track button from the mini player.",
                        checked = AppSettingsManager.miniPlayerHidePreviousButton,
                        onCheckedChange = { AppSettingsManager.updateMiniPlayerHidePreviousButton(context, it) }
                    )
                }
            }
            item(key = "interface_nav_bar") {
                val orderedTabs = AppSettingsManager.navTabOrder
                val hiddenTabs = AppSettingsManager.hiddenNavTabs
                val haptics = LocalHapticFeedback.current
                val scope = rememberCoroutineScope()
                val density = LocalDensity.current
                val dividerHeightPx = with(density) { 0.7.dp.toPx() }
                var rowHeightPx by remember { mutableFloatStateOf(with(density) { 58.dp.toPx() }) }
                val slotPitchPx = rowHeightPx + dividerHeightPx
                var draggedTab by remember { mutableStateOf<MainNavTab?>(null) }
                var draggedFromIndex by remember { mutableIntStateOf(-1) }
                var targetIndex by remember { mutableIntStateOf(-1) }
                val dragOffsetY = remember { Animatable(0f) }

                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsSection(header = "NAVIGATION BAR") {
                        orderedTabs.forEachIndexed { index, tab ->
                            key(tab) {
                                if (index > 0) SettingsRowDivider()
                                val isVisible = AppSettingsManager.isNavTabVisible(tab)
                                val isDragging = draggedTab == tab

                                val shiftSlots = when {
                                    draggedTab == null || isDragging -> 0
                                    draggedFromIndex < targetIndex && index in (draggedFromIndex + 1)..targetIndex -> -1
                                    draggedFromIndex > targetIndex && index in targetIndex until draggedFromIndex -> 1
                                    else -> 0
                                }

                                val animatedShiftY by animateFloatAsState(
                                    targetValue = if (draggedTab != null) shiftSlots * slotPitchPx else 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    label = "nav_tab_shift"
                                )

                                val animatedElevationScale by animateFloatAsState(
                                    targetValue = if (isDragging) 1.02f else 1f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "nav_tab_scale"
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onSizeChanged { size ->
                                            if (size.height > 0) {
                                                rowHeightPx = size.height.toFloat()
                                            }
                                        }
                                        .zIndex(if (isDragging) 2f else 0f)
                                        .graphicsLayer {
                                            translationY = when {
                                                isDragging -> dragOffsetY.value
                                                draggedTab != null -> animatedShiftY
                                                else -> 0f
                                            }
                                            scaleX = animatedElevationScale
                                            scaleY = animatedElevationScale
                                        }
                                        .padding(start = 14.dp, end = 16.dp, top = 10.dp, bottom = 10.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .pointerInput(tab) {
                                                detectVerticalDragGestures(
                                                    onDragStart = {
                                                        val startIdx = AppSettingsManager.navTabOrder.indexOf(tab)
                                                        if (startIdx != -1) {
                                                            scope.launch { dragOffsetY.snapTo(0f) }
                                                            draggedFromIndex = startIdx
                                                            targetIndex = startIdx
                                                            draggedTab = tab
                                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        }
                                                    },
                                                    onVerticalDrag = { change, dragAmount ->
                                                        change.consume()
                                                        if (draggedTab == tab) {
                                                            val maxDown = (AppSettingsManager.navTabOrder.lastIndex - draggedFromIndex) * slotPitchPx
                                                            val maxUp = -draggedFromIndex * slotPitchPx
                                                            val nextY = (dragOffsetY.value + dragAmount).coerceIn(maxUp, maxDown)
                                                            scope.launch { dragOffsetY.snapTo(nextY) }

                                                            val deltaSlots = (nextY / slotPitchPx).roundToInt()
                                                            val nextTarget = (draggedFromIndex + deltaSlots)
                                                                .coerceIn(0, AppSettingsManager.navTabOrder.lastIndex)
                                                            if (nextTarget != targetIndex) {
                                                                targetIndex = nextTarget
                                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            }
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        val from = draggedFromIndex
                                                        val to = targetIndex
                                                        val currentDragY = dragOffsetY.value
                                                        val residualOffset = currentDragY - ((to - from) * slotPitchPx)
                                                        if (from != -1 && to != -1 && from != to) {
                                                            AppSettingsManager.moveNavTab(context, from, to)
                                                        }
                                                        draggedFromIndex = -1
                                                        targetIndex = -1
                                                        scope.launch {
                                                            dragOffsetY.snapTo(residualOffset)
                                                            dragOffsetY.animateTo(
                                                                targetValue = 0f,
                                                                animationSpec = spring(
                                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                                    stiffness = Spring.StiffnessMedium
                                                                )
                                                            )
                                                            draggedTab = null
                                                        }
                                                    },
                                                    onDragCancel = {
                                                        draggedFromIndex = -1
                                                        targetIndex = -1
                                                        scope.launch {
                                                            dragOffsetY.animateTo(0f)
                                                            draggedTab = null
                                                        }
                                                    }
                                                )
                                            }
                                    ) {
                                    Icon(
                                            imageVector = Icons.Filled.DragHandle,
                                            contentDescription = "Reorder ${tab.label}",
                                            tint = if (isDragging) InkColor else SubInkColor,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = tab.label,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (isVisible) InkColor else AppTheme.colors.faintInk,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = isVisible,
                                        enabled = tab.canHide,
                                        onCheckedChange = { AppSettingsManager.setNavTabVisible(context, tab, it) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = AppTheme.colors.onAccent,
                                            checkedTrackColor = AccentBlue,
                                            uncheckedThumbColor = InkColor,
                                            uncheckedTrackColor = AppTheme.colors.pillFill,
                                            uncheckedBorderColor = Color.Transparent,
                                            disabledCheckedThumbColor = AppTheme.colors.onAccent,
                                            disabledCheckedTrackColor = AppTheme.colors.faintInk,
                                            disabledUncheckedThumbColor = AppTheme.colors.faintInk,
                                            disabledUncheckedTrackColor = AppTheme.colors.pillFill,
                                            disabledUncheckedBorderColor = Color.Transparent
                                        )
                                    )
                                }
                            }
                        }
                        SettingsRowDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { AppSettingsManager.resetNavTabs(context) }
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                        ) {
                            Text(
                                text = "Reset Navigation Bar",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = AccentBlue
                            )
                        }
                    }
                    Text(
                        text = "Drag handles to reorder or toggle switches to show and hide tabs. Home is always visible.",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = SubInkColor,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
            item(key = "interface_header_controls") {
                SettingsSection(header = "HEADER & CONTROLS") {
                    SettingsToggleRow(
                        title = "Hide Back & Edit Buttons",
                        subtitle = "Hide top back buttons across screens and the edit button on playlists.",
                        checked = AppSettingsManager.hideBackAndEditButtons,
                        onCheckedChange = {
                            AppSettingsManager.updateHideBackAndEditButtons(context, it)
                        }
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        title = "Disable Landscape Mode",
                        subtitle = "Lock the app interface to portrait orientation.",
                        checked = AppSettingsManager.disableLandscapeMode,
                        onCheckedChange = {
                            AppSettingsManager.updateDisableLandscapeMode(context, it)
                        }
                    )
                }
            }
        }
    }
}