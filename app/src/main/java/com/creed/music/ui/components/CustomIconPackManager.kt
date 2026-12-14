package com.creed.music

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap

data class InstalledIconPack(
    val packageName: String,
    val label: String
)

/**
 * Discovers installed Creed Music Icon Pack APKs (advertising action "com.creedmusic.ICON_PACK")
 * via PackageManager and loads their vector/raster drawables on demand.
 */
object CustomIconPackManager {
    private const val PREFS_NAME = "creed_icon_pack_prefs"
    private const val KEY_SELECTED_PKG = "selected_icon_pack_pkg"
    const val ACTION_ICON_PACK = "com.creedmusic.ICON_PACK"

    private val KEY_TO_DRAWABLE_NAMES: Map<String, List<String>> = mapOf(
        "nav_home" to listOf("ic_creed_nav_home"),
        "nav_new" to listOf("ic_creed_nav_new"),
        "nav_radio" to listOf("ic_creed_nav_radio"),
        "nav_library" to listOf("ic_creed_nav_library"),
        "nav_search" to listOf("ic_creed_nav_search"),
        "playback_play" to listOf("ic_creed_playback_play"),
        "playback_pause" to listOf("ic_creed_playback_pause"),
        "playback_next" to listOf("ic_creed_playback_next"),
        "playback_prev" to listOf("ic_creed_playback_previous"),
        "playback_shuffle" to listOf("ic_creed_playback_shuffle"),
        "playback_repeat" to listOf("ic_creed_playback_repeat"),
        "playback_repeat_one" to listOf("ic_creed_playback_repeat_one"),
        "playback_lyrics" to listOf("ic_creed_playback_lyrics"),
        "playback_lyrics_filled" to listOf("ic_creed_playback_lyrics_filled", "ic_creed_playback_lyrics"),
        "playback_queue" to listOf("ic_creed_playback_queue"),
        "playback_queue_active" to listOf("ic_creed_playback_queue_active", "ic_creed_playback_queue"),
        "output_cast" to listOf("ic_creed_output_cast"),
        "rating_star" to listOf("ic_creed_rating_star"),
        "rating_star_filled" to listOf("ic_creed_rating_star_filled", "ic_creed_rating_star"),
        "action_more" to listOf("ic_creed_action_more"),
        "action_info" to listOf("ic_creed_action_info"),
        "action_shuffle" to listOf("ic_creed_action_shuffle"),
        "action_download" to listOf("ic_creed_action_download"),
        "action_delete" to listOf("ic_creed_action_delete"),
        "interface_overscan" to listOf("ic_creed_interface_overscan"),
        "lib_playlists" to listOf("ic_creed_lib_playlists"),
        "lib_artists" to listOf("ic_creed_lib_artists"),
        "lib_albums" to listOf("ic_creed_lib_albums"),
        "lib_songs" to listOf("ic_creed_lib_songs"),
        "lib_music_videos" to listOf("ic_creed_lib_music_videos"),
        "lib_downloaded" to listOf("ic_creed_lib_downloaded"),
        "spatial_audio" to listOf("ic_creed_badge_spatial"),
        "lossless" to listOf("ic_creed_badge_lossless"),
        "hires_lossless" to listOf("ic_creed_badge_hires_lossless", "ic_creed_badge_lossless")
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

        val intent = Intent(ACTION_ICON_PACK)
        val resolved = runCatching {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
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
        val candidates = KEY_TO_DRAWABLE_NAMES[iconKey] ?: listOf("ic_creed_$iconKey")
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
        val targetPx = with(density) { 48.dp.roundToPx() }.coerceAtLeast(48)
        runCatching {
            drawable.toBitmap(width = targetPx, height = targetPx).asImageBitmap()
        }.getOrNull()
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            colorFilter = if (tint != Color.Unspecified) ColorFilter.tint(tint) else null,
            modifier = modifier
        )
    } else if (fallbackVector != null) {
        Icon(
            imageVector = fallbackVector,
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier
        )
    }
}
