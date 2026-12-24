package com.switchlanez08.lunarmusic.playback.equalizer

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder

enum class EqualizerEngine(val title: String) {
    APP("App Equaliser (AutoEq)"),
    SYSTEM("System Equaliser")
}

data class AutoEqSearchResult(
    val name: String,
    val source: String,
    val path: String
)

object AutoEqManager {
    private const val PREFS_NAME = "lunar_autoeq_prefs"
    private const val KEY_ENGINE = "eq_engine_mode"
    private const val KEY_ENABLED = "eq_enabled"
    private const val KEY_PREAMP = "eq_preamp_db"
    private const val KEY_PROFILE_NAME = "eq_profile_name"
    private const val KEY_BANDS_JSON = "eq_bands_json"

    private const val INDEX_URL = "https://raw.githubusercontent.com/jaakkopasanen/AutoEq/master/results/INDEX.md"
    private const val RAW_BASE_URL = "https://raw.githubusercontent.com/jaakkopasanen/AutoEq/master/"
    private const val INDEX_CACHE_FILE = "autoeq_index_v1.txt"
    private const val CACHE_MAX_AGE_MS = 7 * 24 * 60 * 60 * 1000L // 7 days

    private var appContext: Context? = null
    @Volatile
    private var indexCache: List<AutoEqSearchResult>? = null

    val defaultGraphicBands = listOf(
        EqBand(31f, 0f, 1.41f, EqFilterType.PK),
        EqBand(62f, 0f, 1.41f, EqFilterType.PK),
        EqBand(125f, 0f, 1.41f, EqFilterType.PK),
        EqBand(250f, 0f, 1.41f, EqFilterType.PK),
        EqBand(500f, 0f, 1.41f, EqFilterType.PK),
        EqBand(1000f, 0f, 1.41f, EqFilterType.PK),
        EqBand(2000f, 0f, 1.41f, EqFilterType.PK),
        EqBand(4000f, 0f, 1.41f, EqFilterType.PK),
        EqBand(8000f, 0f, 1.41f, EqFilterType.PK),
        EqBand(16000f, 0f, 1.41f, EqFilterType.PK)
    )

    var engine by mutableStateOf(EqualizerEngine.APP)
        private set
    var enabled by mutableStateOf(false)
        private set
    var preampDb by mutableFloatStateOf(0f)
        private set
    var activeProfileName by mutableStateOf("Flat")
        private set
    var bands by mutableStateOf<List<EqBand>>(defaultGraphicBands)
        private set

    // Thread-safe snapshots read directly by ExoPlayer's audio thread
    @Volatile var dspEnabledSnapshot: Boolean = false
        private set
    @Volatile var dspPreampSnapshot: Float = 0f
        private set
    @Volatile var dspBandsSnapshot: List<EqBand> = defaultGraphicBands
        private set
    @Volatile var dspVersion: Int = 0
        private set

    private fun syncDspSnapshots() {
        dspEnabledSnapshot = enabled
        dspPreampSnapshot = preampDb
        dspBandsSnapshot = bands
        dspVersion++
    }

    fun init(context: Context) {
        if (appContext != null) return
        val appCtx = context.applicationContext
        appContext = appCtx
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        engine = runCatching {
            EqualizerEngine.valueOf(prefs.getString(KEY_ENGINE, EqualizerEngine.APP.name)!!)
        }.getOrDefault(EqualizerEngine.APP)
        enabled = prefs.getBoolean(KEY_ENABLED, false)
        preampDb = prefs.getFloat(KEY_PREAMP, 0f)
        activeProfileName = prefs.getString(KEY_PROFILE_NAME, "Flat") ?: "Flat"
        val rawJson = prefs.getString(KEY_BANDS_JSON, null)
        if (!rawJson.isNullOrBlank()) {
            bands = decodeBands(rawJson).ifEmpty { defaultGraphicBands }
        }
        syncDspSnapshots()
    }

    fun setEngine(newEngine: EqualizerEngine, audioSessionId: Int = 0) {
        val ctx = appContext
        if (newEngine == EqualizerEngine.SYSTEM) {
            // Bypass in-app DSP so audio isn't double-processed
            enabled = false
            syncDspSnapshots()
            if (ctx != null && audioSessionId > 0) {
                ctx.sendBroadcast(
                    android.content.Intent(android.media.audiofx.AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
                        putExtra(android.media.audiofx.AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
                        putExtra(android.media.audiofx.AudioEffect.EXTRA_PACKAGE_NAME, ctx.packageName)
                        putExtra(
                            android.media.audiofx.AudioEffect.EXTRA_CONTENT_TYPE,
                            android.media.audiofx.AudioEffect.CONTENT_TYPE_MUSIC
                        )
                    }
                )
            }
        } else {
            // Detach system EQ session when switching back to App AutoEq
            if (ctx != null && audioSessionId > 0) {
                ctx.sendBroadcast(
                    android.content.Intent(android.media.audiofx.AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
                        putExtra(android.media.audiofx.AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
                        putExtra(android.media.audiofx.AudioEffect.EXTRA_PACKAGE_NAME, ctx.packageName)
                    }
                )
            }
        }
        engine = newEngine
        save()
    }

    fun setEqEnabled(value: Boolean) {
        if (value && engine != EqualizerEngine.APP) {
            setEngine(EqualizerEngine.APP)
        }
        enabled = value
        syncDspSnapshots()
        save()
    }

    fun setPreamp(db: Float) {
        preampDb = db.coerceIn(-20f, 12f)
        syncDspSnapshots()
        save()
    }

    fun updateBandGain(index: Int, gainDb: Float) {
        if (index !in bands.indices) return
        val updated = bands.toMutableList()
        updated[index] = updated[index].copy(gainDb = gainDb.coerceIn(-15f, 15f))
        bands = updated
        activeProfileName = "Custom"
        syncDspSnapshots()
        save()
    }

    fun resetToFlat() {
        preampDb = 0f
        bands = defaultGraphicBands
        activeProfileName = "Flat"
        syncDspSnapshots()
        save()
    }

    /**
     * Parses standard AutoEq ParametricEQ.txt format:
     * Preamp: -6.4 dB
     * Filter 1: ON PK Fc 21 Hz Gain 5.2 dB Q 0.71
     */
    fun applyParametricEqText(profileName: String, rawText: String): Boolean {
        var parsedPreamp = 0f
        val parsedBands = mutableListOf<EqBand>()

        val preampRegex = Regex("""Preamp:\s*([+-]?\d+(?:[.,]\d+)?)\s*dB""", RegexOption.IGNORE_CASE)
        val filterRegex = Regex(
            """Filter\s+\d+:\s*ON\s+(PK|LS|HS|LSC|HSC)\s+Fc\s+(\d+(?:[.,]\d+)?)\s*Hz\s+Gain\s+([+-]?\d+(?:[.,]\d+)?)\s*dB\s+Q\s+(\d+(?:[.,]\d+)?)""",
            RegexOption.IGNORE_CASE
        )

        for (line in rawText.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue

            preampRegex.find(trimmed)?.let { m ->
                parsedPreamp = m.groupValues[1].replace(',', '.').toFloatOrNull() ?: 0f
            }

            filterRegex.find(trimmed)?.let { m ->
                val rawType = m.groupValues[1].uppercase()
                val type = when {
                    rawType.startsWith("LS") -> EqFilterType.LS
                    rawType.startsWith("HS") -> EqFilterType.HS
                    else -> EqFilterType.PK
                }
                val fc = m.groupValues[2].replace(',', '.').toFloatOrNull() ?: return@let
                val gain = m.groupValues[3].replace(',', '.').toFloatOrNull() ?: return@let
                val q = m.groupValues[4].replace(',', '.').toFloatOrNull() ?: 1.41f
                parsedBands += EqBand(freqHz = fc, gainDb = gain, q = q, type = type)
            }
        }

        if (parsedBands.isEmpty()) return false

        preampDb = parsedPreamp.coerceIn(-20f, 12f)
        bands = parsedBands.take(10)
        activeProfileName = profileName.trim().ifEmpty { "AutoEq Profile" }
        enabled = true
        syncDspSnapshots()
        save()
        return true
    }

    /**
     * Searches AutoEq database for matching headphone profiles.
     * Downloads & caches INDEX.md from jaakkopasanen/AutoEq repository.
     */
    suspend fun searchAutoEqProfiles(query: String): List<AutoEqSearchResult> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()

        val profiles = getOrFetchIndex()
        if (profiles.isEmpty()) return@withContext emptyList()

        val terms = clean.lowercase().split(Regex("""\s+""")).filter { it.isNotBlank() }
        profiles.filter { profile ->
            val nameLower = profile.name.lowercase()
            val sourceLower = profile.source.lowercase()
            terms.all { term -> nameLower.contains(term) || sourceLower.contains(term) }
        }
    }

    private fun getOrFetchIndex(): List<AutoEqSearchResult> {
        indexCache?.let { if (it.isNotEmpty()) return it }

        val ctx = appContext
        val cacheFile = if (ctx != null) File(ctx.cacheDir, INDEX_CACHE_FILE) else null

        // 1. Try reading from disk cache if fresh
        if (cacheFile != null && cacheFile.exists()) {
            val isFresh = (System.currentTimeMillis() - cacheFile.lastModified()) < CACHE_MAX_AGE_MS
            if (isFresh) {
                val parsed = runCatching {
                    val lines = cacheFile.readLines()
                    parseIndexLines(lines)
                }.getOrDefault(emptyList())
                if (parsed.isNotEmpty()) {
                    indexCache = parsed
                    return parsed
                }
            }
        }

        // 2. Fetch INDEX.md from raw GitHub
        val fetchedText = runCatching {
            val conn = (URL(INDEX_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 10000
                setRequestProperty("User-Agent", "LunarMusic-Android")
            }
            val code = conn.responseCode
            val text = if (code in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
            conn.disconnect()
            text
        }.getOrNull()

        if (!fetchedText.isNullOrBlank()) {
            val lines = fetchedText.lines()
            val parsed = parseIndexLines(lines)
            if (parsed.isNotEmpty()) {
                indexCache = parsed
                cacheFile?.runCatching { writeText(fetchedText) }
                return parsed
            }
        }

        // 3. Fallback: if fetch failed but stale disk cache exists, use stale cache
        if (cacheFile != null && cacheFile.exists()) {
            val parsed = runCatching {
                val lines = cacheFile.readLines()
                parseIndexLines(lines)
            }.getOrDefault(emptyList())
            if (parsed.isNotEmpty()) {
                indexCache = parsed
                return parsed
            }
        }

        return emptyList()
    }

    private val INDEX_LINE_REGEX = Regex("""^-\s*\[([^]]+)\]\(([^)]+)\)(?:\s+by\s+(.+))?""")

    private fun parseIndexLines(lines: List<String>): List<AutoEqSearchResult> {
        val results = mutableListOf<AutoEqSearchResult>()
        for (line in lines) {
            val match = INDEX_LINE_REGEX.find(line.trim()) ?: continue
            val displayName = match.groupValues[1].trim()
            val relPath = match.groupValues[2].trim()
            val source = match.groupValues.getOrNull(3)?.trim()?.ifBlank { null } ?: "AutoEq"

            val cleanRelPath = relPath.removePrefix("./").removePrefix("/")
            val segments = cleanRelPath.split("/")
            if (segments.isEmpty()) continue
            val rawLastSegment = segments.last()
            val decodedFolder = runCatching { URLDecoder.decode(rawLastSegment, "UTF-8") }.getOrDefault(rawLastSegment)
            val fileName = "$decodedFolder ParametricEQ.txt"

            val encodedFileName = runCatching {
                URLEncoder.encode(fileName, "UTF-8").replace("+", "%20")
            }.getOrDefault(fileName)

            val fullPath = "results/$cleanRelPath/$encodedFileName"
            val rawUrl = "$RAW_BASE_URL$fullPath"

            results.add(
                AutoEqSearchResult(
                    name = displayName,
                    source = source,
                    path = rawUrl
                )
            )
        }
        return results
    }

    /**
     * Downloads and applies a ParametricEQ.txt file from jaakkopasanen/AutoEq repository.
     */
    suspend fun fetchAndApplyProfile(result: AutoEqSearchResult): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val targetUrl = resolveRawUrl(result.path)
            val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 10000
                setRequestProperty("User-Agent", "LunarMusic-Android")
            }
            val code = conn.responseCode
            val text = if (code in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
            conn.disconnect()

            if (text.isNullOrBlank()) return@runCatching false
            withContext(Dispatchers.Main) {
                applyParametricEqText("${result.name} (${result.source})", text)
            }
        }.getOrDefault(false)
    }

    private fun resolveRawUrl(path: String): String {
        if (path.startsWith("http://") || path.startsWith("https://")) {
            return path
        }
        val cleanPath = path.removePrefix("./").removePrefix("/")
        val segments = cleanPath.split("/").map { segment ->
            runCatching {
                URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
            }.getOrDefault(segment)
        }
        return "$RAW_BASE_URL${segments.joinToString("/")}"
    }

    private fun save() {
        val ctx = appContext ?: return
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(KEY_ENGINE, engine.name)
            putBoolean(KEY_ENABLED, enabled)
            putFloat(KEY_PREAMP, preampDb)
            putString(KEY_PROFILE_NAME, activeProfileName)
            putString(KEY_BANDS_JSON, encodeBands(bands))
        }
    }

    private fun encodeBands(list: List<EqBand>): String {
        val arr = JSONArray()
        list.forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("fc", b.freqHz.toDouble())
                    put("gain", b.gainDb.toDouble())
                    put("q", b.q.toDouble())
                    put("type", b.type.name)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeBands(raw: String): List<EqBand> {
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val fc = obj.optDouble("fc", 0.0).toFloat()
                if (fc <= 0f) return@mapNotNull null
                val gain = obj.optDouble("gain", 0.0).toFloat()
                val q = obj.optDouble("q", 1.41).toFloat()
                val type = runCatching {
                    EqFilterType.valueOf(obj.optString("type", "PK"))
                }.getOrDefault(EqFilterType.PK)
                EqBand(freqHz = fc, gainDb = gain, q = q, type = type)
            }
        }.getOrDefault(emptyList())
    }
}
