package com.switchlanez08.lunarmusic

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap

data class InstalledIconPack(
    val packageName: String,
    val label: String
)

/**
 * Discovers installed Lunar Music Icon Pack APKs (advertising action "com.lunarmusic.ICON_PACK")
 * via PackageManager and loads their vector/raster drawables on demand.
 */
object CustomIconPackManager {
    private const val PREFS_NAME = "lunar_icon_pack_prefs"
    private const val KEY_SELECTED_PKG = "selected_icon_pack_pkg"
    const val ACTION_ICON_PACK = "com.lunarmusic.ICON_PACK"

    private val KEY_TO_DRAWABLE_NAMES: Map<String, List<String>> = mapOf(
        "nav_home" to listOf("ic_lunar_nav_home"),
        "nav_new" to listOf("ic_lunar_nav_new"),
        "nav_radio" to listOf("ic_lunar_nav_radio"),
        "nav_library" to listOf("ic_lunar_nav_library"),
        "nav_search" to listOf("ic_lunar_nav_search"),
        "nav_back" to listOf("ic_lunar_nav_back"),
        "nav_chevron_right" to listOf("ic_lunar_nav_chevron_right"),
        "nav_chevron_left" to listOf("ic_lunar_nav_chevron_left"),
        "nav_chevron_down" to listOf("ic_lunar_nav_chevron_down"),
        "nav_close" to listOf("ic_lunar_nav_close"),
        "nav_settings" to listOf("ic_lunar_nav_settings"),
        "nav_account" to listOf("ic_lunar_nav_account"),
        "playback_play" to listOf("ic_lunar_playback_play"),
        "playback_pause" to listOf("ic_lunar_playback_pause"),
        "playback_next" to listOf("ic_lunar_playback_next"),
        "playback_prev" to listOf("ic_lunar_playback_previous"),
        "playback_shuffle" to listOf("ic_lunar_playback_shuffle"),
        "playback_repeat" to listOf("ic_lunar_playback_repeat"),
        "playback_repeat_one" to listOf("ic_lunar_playback_repeat_one"),
        "playback_lyrics" to listOf("ic_lunar_playback_lyrics"),
        "playback_lyrics_filled" to listOf("ic_lunar_playback_lyrics_filled", "ic_lunar_playback_lyrics"),
        "playback_queue" to listOf("ic_lunar_playback_queue"),
        "playback_queue_active" to listOf("ic_lunar_playback_queue_active", "ic_lunar_playback_queue"),
        "playback_autoplay" to listOf("ic_lunar_playback_autoplay"),
        "playback_replay10" to listOf("ic_lunar_playback_replay10"),
        "playback_forward10" to listOf("ic_lunar_playback_forward10"),
        "playback_equalizer" to listOf("ic_lunar_playback_equalizer"),
        "playback_volume" to listOf("ic_lunar_playback_volume"),
        "playback_radio" to listOf("ic_lunar_playback_radio"),
        "playback_essential" to listOf("ic_lunar_playback_essential"),
        "output_cast" to listOf("ic_lunar_output_cast"),
        "rating_star" to listOf("ic_lunar_rating_star"),
        "rating_star_filled" to listOf("ic_lunar_rating_star_filled", "ic_lunar_rating_star"),
        "action_more" to listOf("ic_lunar_action_more"),
        "action_info" to listOf("ic_lunar_action_info"),
        "action_shuffle" to listOf("ic_lunar_action_shuffle"),
        "action_download" to listOf("ic_lunar_action_download"),
        "action_delete" to listOf("ic_lunar_action_delete"),
        "action_edit" to listOf("ic_lunar_action_edit"),
        "action_share" to listOf("ic_lunar_action_share"),
        "action_add" to listOf("ic_lunar_action_add"),
        "action_remove" to listOf("ic_lunar_action_remove"),
        "action_check" to listOf("ic_lunar_action_check"),
        "action_drag" to listOf("ic_lunar_action_drag"),
        "action_refresh" to listOf("ic_lunar_action_refresh"),
        "action_camera" to listOf("ic_lunar_action_camera"),
        "action_image" to listOf("ic_lunar_action_image"),
        "action_link" to listOf("ic_lunar_action_link"),
        "action_thumb_down" to listOf("ic_lunar_action_thumb_down"),
        "interface_overscan" to listOf("ic_lunar_interface_overscan"),
        "lib_playlists" to listOf("ic_lunar_lib_playlists"),
        "lib_artists" to listOf("ic_lunar_lib_artists"),
        "lib_albums" to listOf("ic_lunar_lib_albums"),
        "lib_songs" to listOf("ic_lunar_lib_songs"),
        "lib_music_videos" to listOf("ic_lunar_lib_music_videos"),
        "lib_downloaded" to listOf("ic_lunar_lib_downloaded"),
        "spatial_audio" to listOf("ic_lunar_badge_spatial"),
        "lossless" to listOf("ic_lunar_badge_lossless"),
        "hires_lossless" to listOf("ic_lunar_badge_hires_lossless", "ic_lunar_badge_lossless"),
        "auth_server" to listOf("ic_lunar_auth_server"),
        "auth_lock" to listOf("ic_lunar_auth_lock"),
        "auth_visibility" to listOf("ic_lunar_auth_visibility"),
        "auth_visibility_off" to listOf("ic_lunar_auth_visibility_off")
    )

    private var appContext: Context? = null
    private var packResources: Resources? = null

    val installedPacks = mutableStateListOf<InstalledIconPack>()

    var selectedPackageName by mutableStateOf<String?>(null)
        private set

    var selectedPackLabel by mutableStateOf("Default")
        private set

    var version by mutableIntStateOf(0)
        private set

    fun init(context: Context) {
        appContext = context.applicationContext
        refreshInstalledPacks()
        val savedPkg = appContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.getString(KEY_SELECTED_PKG, null)
        selectPack(savedPkg, persist = false)
    }

    fun refreshInstalledPacks() {
        val ctx = appContext ?: return
        val pm = ctx.packageManager
        val found = linkedMapOf<String, InstalledIconPack>()

        val resolved = runCatching {
            val i1 = pm.queryIntentActivities(Intent("com.lunarmusic.ICON_PACK"), PackageManager.ResolveInfoFlags.of(0L))
            val i2 = pm.queryIntentActivities(Intent("com.creedmusic.ICON_PACK"), PackageManager.ResolveInfoFlags.of(0L))
            (i1 + i2).distinctBy { it.activityInfo?.packageName }
        }.getOrDefault(emptyList())

        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == ctx.packageName || found.containsKey(pkg)) continue
            val appLabel = runCatching {
                val appInfo = pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                pm.getApplicationLabel(appInfo).toString()
            }.getOrElse {
                info.loadLabel(pm).toString()
            }
            found[pkg] = InstalledIconPack(packageName = pkg, label = appLabel)
        }

        installedPacks.clear()
        installedPacks.addAll(found.values.sortedBy { it.label.lowercase() })
    }

    fun selectPack(packageName: String?, persist: Boolean = true) {
        val ctx = appContext ?: return
        if (packageName.isNullOrBlank()) {
            selectedPackageName = null
            selectedPackLabel = "Default"
            packResources = null
        } else {
            val res = runCatching {
                ctx.packageManager.getResourcesForApplication(packageName)
            }.getOrNull()

            if (res != null) {
                selectedPackageName = packageName
                packResources = res
                selectedPackLabel = installedPacks.firstOrNull { it.packageName == packageName }?.label
                    ?: runCatching {
                        val pm = ctx.packageManager
                        val info = pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
                        pm.getApplicationLabel(info).toString()
                    }.getOrDefault(packageName)
            } else {
                selectedPackageName = null
                selectedPackLabel = "Default"
                packResources = null
            }
        }

        if (persist) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SELECTED_PKG, selectedPackageName)
                .apply()
        }
        version++
    }

    fun getLabel(key: String, defaultLabel: String): String {
        val pkg = selectedPackageName ?: return defaultLabel
        val res = packResources ?: return defaultLabel
        val labelResId = res.getIdentifier("label_$key", "string", pkg)
        if (labelResId != 0) {
            val custom = runCatching { res.getString(labelResId) }.getOrNull()
            if (!custom.isNullOrBlank()) return custom
        }
        return defaultLabel
    }

    fun loadExternalDrawable(iconKey: String): Drawable? {
        val pkg = selectedPackageName ?: return null
        val res = packResources ?: return null
        val candidates = KEY_TO_DRAWABLE_NAMES[iconKey] ?: listOf("ic_lunar_$iconKey")
        for (resName in candidates) {
            val id = res.getIdentifier(resName, "drawable", pkg)
            if (id != 0) {
                val drawable = runCatching {
                    ResourcesCompat.getDrawable(res, id, null)
                }.getOrNull()
                if (drawable != null) return drawable
            }
        }
        return null
    }
}

@Composable
fun PackableIcon(
    iconKey: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
    fallbackVector: ImageVector? = null
) {
    val packVersion = CustomIconPackManager.version
    val density = LocalDensity.current
    val bitmap = remember(iconKey, packVersion, density) {
        val drawable = CustomIconPackManager.loadExternalDrawable(iconKey) ?: return@remember null
        val targetPx = with(density) { 128.dp.roundToPx() }.coerceAtLeast(48)
        runCatching {
            drawable.toBitmap(width = targetPx, height = targetPx).asImageBitmap()
        }.getOrNull()
    }

    val effectiveTint = if (tint != Color.Unspecified) tint else LocalContentColor.current

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            colorFilter = if (effectiveTint != Color.Unspecified) ColorFilter.tint(effectiveTint) else null,
            modifier = modifier.layout { measurable, constraints ->
                val defaultPx = 24.dp.roundToPx()
                val resolved = if (!constraints.hasFixedWidth && !constraints.hasFixedHeight) {
                    Constraints.fixed(
                        width = defaultPx.coerceIn(constraints.minWidth, constraints.maxWidth),
                        height = defaultPx.coerceIn(constraints.minHeight, constraints.maxHeight)
                    )
                } else {
                    constraints
                }
                val placeable = measurable.measure(resolved)
                layout(placeable.width, placeable.height) {
                    placeable.placeRelative(0, 0)
                }
            }
        )
    } else if (fallbackVector != null) {
        Icon(
            imageVector = fallbackVector,
            contentDescription = contentDescription,
            tint = effectiveTint,
            modifier = modifier
        )
    }
}
