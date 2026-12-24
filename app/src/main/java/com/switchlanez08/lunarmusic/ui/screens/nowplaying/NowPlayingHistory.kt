package com.switchlanez08.lunarmusic.ui.screens.nowplaying

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject

/** Lightweight row model used by History / Autoplay lists. */
data class NowPlayingListItem(
    val id: String,
    val title: String,
    val artist: String,
    val imageUrl: String? = null,
    val isExplicit: Boolean = false
)

/** Play history shown in the queue view. Lives outside the composable so it survives closing the screen. */
object NowPlayingHistory {
    private const val PREFS_NAME = "now_playing_history_prefs"
    private const val KEY_ITEMS = "history_items_json"
    private var appContext: Context? = null
    private var loaded = false

    val items = mutableStateListOf<NowPlayingListItem>()

    fun init(context: Context) {
        appContext = context.applicationContext
        if (loaded) return
        loaded = true
        val raw = appContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.getString(KEY_ITEMS, null) ?: return

        runCatching {
            val arr = JSONArray(raw)
            items.clear()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                items.add(
                    NowPlayingListItem(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        artist = obj.getString("artist"),
                        imageUrl = obj.optString("imageUrl").takeIf { it.isNotEmpty() },
                        isExplicit = obj.optBoolean("isExplicit", false)
                    )
                )
            }
        }
    }

    private fun save() {
        val ctx = appContext ?: return
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("artist", item.artist)
                    put("imageUrl", item.imageUrl ?: "")
                    put("isExplicit", item.isExplicit)
                }
            )
        }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, arr.toString())
            .apply()
    }

    fun record(item: NowPlayingListItem) {
        if (items.lastOrNull()?.id == item.id) return
        items.add(item)
        while (items.size > 50) items.removeAt(0)
        save()
    }

    fun clear() {
        items.clear()
        save()
    }
}