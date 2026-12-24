package com.switchlanez08.lunarmusic

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.lang.reflect.Type


object LocalSnapshotCache {
    private val gson: Gson = Gson()
    @Volatile
    private var cacheDir: File? = null

    fun init(context: Context) {
        if (cacheDir == null) {
            cacheDir = File(context.applicationContext.filesDir, "snapshot_cache").apply {
                if (!exists()) mkdirs()
            }
        }
    }

    private fun fileForKey(key: String): File? {
        val dir = cacheDir ?: return null
        val safeName = key.replace(Regex("[^a-zA-Z0-9._-]"), "_") + ".json"
        return File(dir, safeName)
    }

    suspend fun <T> read(key: String, type: Type): T? = withContext(Dispatchers.IO) {
        val file = fileForKey(key) ?: return@withContext null
        if (!file.exists()) return@withContext null
        try {
            gson.fromJson<T>(file.readText(), type)
        } catch (e: Throwable) {
            android.util.Log.e("LocalSnapshotCache", "Failed reading $key", e)
            null
        }
    }

    suspend fun <T> write(key: String, value: T) = withContext(Dispatchers.IO) {
        val file = fileForKey(key) ?: return@withContext
        try {
            file.writeText(gson.toJson(value))
        } catch (e: Throwable) {
            android.util.Log.e("LocalSnapshotCache", "Failed writing $key", e)
        }
    }

    suspend inline fun <reified T> getOrFetch(
        key: String,
        forceNetwork: Boolean = false,
        crossinline fetcher: suspend () -> T?
    ): T? {
        val type: Type = object : TypeToken<T>() {}.type
        if (!forceNetwork) {
            val cached = read<T>(key, type)
            if (cached != null) return cached
        }
        val fresh = fetcher() ?: return read<T>(key, type)
        write(key, fresh)
        return fresh
    }

    fun invalidate(key: String) {
        fileForKey(key)?.takeIf { it.exists() }?.delete()
    }

    fun clearAll() {
        cacheDir?.listFiles()?.forEach { it.delete() }
    }
}
