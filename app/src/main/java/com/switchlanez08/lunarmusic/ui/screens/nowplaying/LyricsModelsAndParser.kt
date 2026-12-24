package com.switchlanez08.lunarmusic.ui.screens.nowplaying

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/** `text` keeps its trailing space. `endMs` = -1 means "unknown, use the next word's start". */
data class LyricWord(val startMs: Long, val text: String, val endMs: Long = -1L)

enum class LyricAlign { Start, Center, End }

data class LyricLine(
    val startMs: Long,
    val text: String,
    val words: List<LyricWord> = emptyList(),
    /** Long.MAX_VALUE = unknown (LRC); the UI then uses the next line's start. */
    val endMs: Long = Long.MAX_VALUE,
    val align: LyricAlign = LyricAlign.Start,
    /** Small "background vocal" style line, e.g. "(Shine, shine)". */
    val isBackground: Boolean = false,
    /** Optional line-level subtitle from <itunes:translations>. */
    val translation: String? = null,
    /** Optional romanized/phonetic line from <itunes:transliterations>. */
    val pronunciationText: String? = null,
    val pronunciationWords: List<LyricWord> = emptyList()
)

private val lrcLineTag = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
private val lrcWordTag = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""")
private val lrcOffsetTag = Regex("""^\[offset:([+-]?\d+)]$""", RegexOption.IGNORE_CASE)

private fun matchToMillis(m: MatchResult): Long {
    val minutes = m.groupValues[1].toLong()
    val seconds = m.groupValues[2].toLong()
    val frac = m.groupValues[3]
    val millis = when (frac.length) {
        0 -> 0L
        1 -> frac.toLong() * 100
        2 -> frac.toLong() * 10
        else -> frac.take(3).toLong()
    }
    return minutes * 60_000L + seconds * 1_000L + millis
}

/** Parses Enhanced LRC `<mm:ss.xx>` inline word tags into clean text + [LyricWord]s. */
fun parseEnhancedLrcWords(rawText: String, baseStartMs: Long, offsetMs: Long = 0L): Pair<String, List<LyricWord>> {
    val wordMatches = lrcWordTag.findAll(rawText).toList()
    if (wordMatches.isEmpty()) {
        return rawText.trim() to emptyList()
    }

    val rawWords = mutableListOf<LyricWord>()
    val firstStart = wordMatches.first().range.first
    if (firstStart > 0) {
        val leading = rawText.substring(0, firstStart)
        if (leading.isNotBlank()) {
            rawWords += LyricWord(startMs = baseStartMs, text = leading, endMs = -1L)
        }
    }

    var trailingEndMs = -1L
    for (i in wordMatches.indices) {
        val m = wordMatches[i]
        val wStart = (matchToMillis(m) + offsetMs).coerceAtLeast(0L)
        val textStart = m.range.last + 1
        val textEnd = if (i < wordMatches.lastIndex) wordMatches[i + 1].range.first else rawText.length
        val segment = rawText.substring(textStart, textEnd)
        if (segment.isNotEmpty()) {
            rawWords += LyricWord(startMs = wStart, text = segment, endMs = -1L)
        } else if (i == wordMatches.lastIndex) {
            // Trailing <mm:ss.xx> tag at end of line marks the exact end time of the last word
            trailingEndMs = wStart
        }
    }

    if (rawWords.isEmpty()) return "" to emptyList()

    // Fold standalone whitespace cues (e.g. `<00:12.50> `) into the previous word's trailing space
    val merged = mutableListOf<LyricWord>()
    for (w in rawWords) {
        val normText = w.text.replace(Regex("\\s+"), " ")
        if (normText == " " && merged.isNotEmpty()) {
            val prev = merged.last()
            if (!prev.text.endsWith(" ")) {
                merged[merged.lastIndex] = prev.copy(text = prev.text + " ")
            }
        } else if (normText.isNotEmpty()) {
            merged += w.copy(text = normText)
        }
    }
    if (merged.isEmpty()) return "" to emptyList()

    merged[0] = merged[0].copy(text = merged[0].text.trimStart())
    merged[merged.lastIndex] = merged[merged.lastIndex].copy(text = merged[merged.lastIndex].text.trimEnd())
    val filtered = merged.filter { it.text.isNotEmpty() }.toMutableList()
    if (filtered.isEmpty()) return "" to emptyList()

    for (i in 0 until filtered.lastIndex) {
        val nextStart = filtered[i + 1].startMs
        if (nextStart > filtered[i].startMs) {
            filtered[i] = filtered[i].copy(endMs = nextStart)
        }
    }
    if (trailingEndMs > filtered.last().startMs) {
        filtered[filtered.lastIndex] = filtered.last().copy(endMs = trailingEndMs)
    }

    val cleanText = filtered.joinToString("") { it.text }
    return cleanText to filtered
}

/** Parses standard `.lrc` and Enhanced `.lrc` (`<mm:ss.xx>`) text into [LyricLine]s. */
fun parseLrc(raw: String): List<LyricLine> {
    var offsetMs = 0L
    raw.lineSequence().forEach { line ->
        val m = lrcOffsetTag.find(line.trim())
        if (m != null) {
            offsetMs = m.groupValues[1].toLongOrNull() ?: 0L
        }
    }

    val out = mutableListOf<LyricLine>()
    raw.lineSequence().forEach { line ->
        val trimmed = line.trim()
        val tags = lrcLineTag.findAll(trimmed).toList()
        if (tags.isEmpty()) return@forEach
        val rawBody = trimmed.substring(tags.last().range.last + 1).trim()
        if (rawBody.isEmpty()) return@forEach

        tags.forEach { m ->
            val lineTagMs = (matchToMillis(m) + offsetMs).coerceAtLeast(0L)
            val deltaMs = if (tags.size > 1) lineTagMs - matchToMillis(tags.first()) else 0L
            val (cleanText, words) = parseEnhancedLrcWords(rawBody, lineTagMs, offsetMs + deltaMs)
            if (cleanText.isNotEmpty()) {
                val effectiveStartMs = words.firstOrNull()?.startMs ?: lineTagMs
                val effectiveEndMs = words.lastOrNull()?.endMs?.takeIf { it > effectiveStartMs }
                    ?: Long.MAX_VALUE
                out += LyricLine(
                    startMs = effectiveStartMs,
                    text = cleanText,
                    words = words,
                    endMs = effectiveEndMs
                )
            }
        }
    }
    return out.sortedBy { it.startMs }
}

private class SpanCtx(val isBg: Boolean, val ignore: Boolean, val beginMs: Long, val endMs: Long) {
    val text = StringBuilder()
    var children = 0
}

/** Reads an attribute by LOCAL name, whatever prefix the file uses (ttm:agent, ttm:role, xml:id ...). */
private fun XmlPullParser.attr(local: String): String? {
    for (i in 0 until attributeCount) if (getAttributeName(i) == local) return getAttributeValue(i)
    return null
}

fun parseTtml(raw: String): List<LyricLine> {
    // (paragraph begin, lines of that paragraph) - kept grouped so a bg line stays next to its main line
    val groups = mutableListOf<Pair<Long, List<LyricLine>>>()
    try {
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val parser = factory.newPullParser().apply { setInput(raw.reader()) }

        val agentAlignMap = mutableMapOf<String, LyricAlign>()
        val personAgents = mutableListOf<String>()

        val preferredLang = java.util.Locale.getDefault().language.lowercase()
        var inTranslation = false
        var currentTranslationMatches = false
        var pickedTranslationLang = false
        val translationsByKey = mutableMapOf<String, String>()

        var inTransliteration = false
        var currentTranslitKey: String? = null
        val translitByKey = mutableMapOf<String, List<LyricWord>>()
        val metaPlain = StringBuilder()
        val metaWords = mutableListOf<LyricWord>()
        var metaTextFor: String? = null
        var inMetaSpan = false
        var metaSpanBegin = -1L
        var metaSpanEnd = -1L
        val metaSpanText = StringBuilder()
        var metaSawWhitespace = false

        var inP = false
        var pBegin = -1L
        var pEnd = -1L
        var pAgent: String? = null
        var pKey: String? = null
        val plain = StringBuilder()
        val mainWords = mutableListOf<LyricWord>()
        val bgWords = mutableListOf<LyricWord>()
        val stack = mutableListOf<SpanCtx>()
        var bgDepth = 0
        var lastList: MutableList<LyricWord>? = null

        fun addTrailingSpace(list: MutableList<LyricWord>?) {
            if (list.isNullOrEmpty()) return
            val last = list.last()
            if (!last.text.last().isWhitespace()) list[list.lastIndex] = last.copy(text = last.text + " ")
        }

        fun cleanWords(words: List<LyricWord>): List<LyricWord> {
            if (words.isEmpty()) return words
            val m = words.map { it.copy(text = it.text.replace(Regex("\\s+"), " ")) }.toMutableList()
            m[0] = m[0].copy(text = m[0].text.trimStart())
            m[m.lastIndex] = m[m.lastIndex].copy(text = m[m.lastIndex].text.trimEnd())
            return m.filter { it.text.isNotEmpty() }
        }

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name.lowercase()) {
                    "agent" -> {
                        val id = parser.attr("id")
                        val type = parser.attr("type")?.lowercase()
                        if (!id.isNullOrBlank()) {
                            if (type == "group" || id.equals("v1000", ignoreCase = true) || id.contains("all", ignoreCase = true)) {
                                agentAlignMap[id] = LyricAlign.Center
                            } else {
                                if (id !in personAgents) personAgents += id
                                agentAlignMap[id] = if (personAgents.indexOf(id) % 2 == 0) LyricAlign.Start else LyricAlign.End
                            }
                        }
                    }
                    "translation" -> {
                        val lang = parser.attr("lang")?.lowercase().orEmpty()
                        val langBase = lang.substringBefore("-")
                        inTranslation = true
                        currentTranslationMatches = (langBase == preferredLang) || !pickedTranslationLang
                        if (langBase == preferredLang) {
                            translationsByKey.clear()
                            pickedTranslationLang = true
                        }
                    }
                    "transliteration" -> {
                        inTransliteration = true
                    }
                    "text" -> if (inTranslation || inTransliteration) {
                        metaTextFor = parser.attr("for")
                        metaPlain.clear()
                        metaWords.clear()
                        metaSawWhitespace = false
                        currentTranslitKey = metaTextFor
                    }
                    "span" -> if (inP) {
                        val parentIgnored = stack.lastOrNull()?.ignore == true
                        stack.lastOrNull()?.let { it.children++ }
                        val role = parser.attr("role")?.lowercase()
                        val isBg = role == "x-bg"
                        if (isBg) bgDepth++
                        stack += SpanCtx(
                            isBg = isBg,
                            ignore = parentIgnored || role == "x-translation" || role == "x-roman",
                            beginMs = parser.attr("begin")?.let(::parseTtmlTimestamp) ?: -1L,
                            endMs = parser.attr("end")?.let(::parseTtmlTimestamp) ?: -1L
                        )
                    } else if (inTransliteration && metaTextFor != null) {
                        inMetaSpan = true
                        metaSpanBegin = parser.attr("begin")?.let(::parseTtmlTimestamp) ?: -1L
                        metaSpanEnd = parser.attr("end")?.let(::parseTtmlTimestamp) ?: -1L
                        metaSpanText.clear()
                    }
                    "p" -> {
                        inP = true
                        pBegin = parser.attr("begin")?.let(::parseTtmlTimestamp) ?: -1L
                        pEnd = parser.attr("end")?.let(::parseTtmlTimestamp) ?: -1L
                        pAgent = parser.attr("agent")
                        pKey = parser.attr("key")
                        plain.clear(); mainWords.clear(); bgWords.clear(); stack.clear()
                        bgDepth = 0; lastList = null
                    }
                    "br" -> if (inP && stack.isEmpty()) plain.append(' ')
                }

                XmlPullParser.TEXT -> {
                    val t = parser.text ?: ""
                    if (inP) {
                        if (t.isBlank()) {
                            // whitespace between <span>s is the space between words
                            addTrailingSpace(lastList)
                        } else {
                            val top = stack.lastOrNull()
                            if (top != null) top.text.append(t) else plain.append(t)
                        }
                    } else if (inMetaSpan) {
                        metaSpanText.append(t)
                    } else if ((inTranslation || inTransliteration) && metaTextFor != null) {
                        if (t.isBlank() && inTransliteration) {
                            metaSawWhitespace = true
                            addTrailingSpace(metaWords)
                        } else {
                            metaPlain.append(t)
                        }
                    }
                }

                XmlPullParser.END_TAG -> when (parser.name.lowercase()) {
                    "span" -> if (inP && stack.isNotEmpty()) {
                        val ctx = stack.removeAt(stack.lastIndex)
                        if (ctx.isBg) bgDepth--
                        val isLeaf = ctx.children == 0
                        val txt = ctx.text.toString()
                        if (isLeaf && !ctx.ignore && txt.isNotBlank()) {
                            val begin = ctx.beginMs.takeIf { it >= 0 }
                                ?: stack.lastOrNull()?.beginMs?.takeIf { it >= 0 }
                                ?: pBegin.coerceAtLeast(0L)
                            val target = if (ctx.isBg || bgDepth > 0) bgWords else mainWords
                            target.add(LyricWord(startMs = begin, text = txt, endMs = ctx.endMs))
                            lastList = target
                        }
                    } else if (inMetaSpan) {
                        inMetaSpan = false
                        val txt = metaSpanText.toString()
                        if (txt.isNotBlank()) {
                            metaWords += LyricWord(
                                startMs = metaSpanBegin.coerceAtLeast(0L),
                                text = txt,
                                endMs = metaSpanEnd
                            )
                        }
                    }
                    "text" -> if ((inTranslation || inTransliteration) && metaTextFor != null) {
                        val key = metaTextFor!!
                        if (inTranslation && currentTranslationMatches) {
                            val line = metaPlain.toString().replace(Regex("\\s+"), " ").trim()
                            if (line.isNotEmpty()) translationsByKey[key] = line
                        }
                        if (inTransliteration && !translitByKey.containsKey(key)) {
                            val normalized = if (metaWords.isNotEmpty()) {
                                val spaced = if (!metaSawWhitespace && metaWords.size > 1) {
                                    metaWords.mapIndexed { idx, w ->
                                        if (idx < metaWords.lastIndex && !w.text.endsWith(" ")) {
                                            w.copy(text = w.text + " ")
                                        } else w
                                    }
                                } else metaWords
                                cleanWords(spaced)
                            } else {
                                val line = metaPlain.toString().replace(Regex("\\s+"), " ").trim()
                                if (line.isNotEmpty()) listOf(LyricWord(0L, line, -1L)) else emptyList()
                            }
                            if (normalized.isNotEmpty()) translitByKey[key] = normalized
                        }
                        metaTextFor = null
                        currentTranslitKey = null
                    }
                    "translation" -> {
                        inTranslation = false
                        currentTranslationMatches = false
                    }
                    "transliteration" -> {
                        inTransliteration = false
                    }
                    "p" -> if (inP) {
                        inP = false
                        val align = when {
                            pAgent.isNullOrBlank() -> LyricAlign.Start
                            agentAlignMap.containsKey(pAgent) -> agentAlignMap.getValue(pAgent!!)
                            pAgent.equals("v1000", ignoreCase = true) -> LyricAlign.Center
                            else -> {
                                if (pAgent !in personAgents) personAgents += pAgent!!
                                if (personAgents.indexOf(pAgent) % 2 == 0) LyricAlign.Start else LyricAlign.End
                            }
                        }
                        val out = mutableListOf<LyricLine>()
                        val lineTranslation = pKey?.let { translationsByKey[it] }
                        val rawPronWords = pKey?.let { translitByKey[it] }.orEmpty()

                        val bg = cleanWords(bgWords)
                        if (bg.isNotEmpty()) {
                            val bgStart = bg.first().startMs
                            val bgEnd = bg.last().endMs.takeIf { it >= 0 } ?: (bg.last().startMs + 1500)
                            out += LyricLine(
                                startMs = bgStart,
                                text = bg.joinToString("") { it.text },
                                words = bg,
                                endMs = bgEnd,
                                align = align,
                                isBackground = true
                            )
                        }

                        val main = cleanWords(mainWords)
                        val mainStart = if (pBegin >= 0) pBegin else main.firstOrNull()?.startMs ?: 0L
                        val pronWords = rawPronWords.map { w ->
                            if (w.startMs == 0L && mainStart > 0L) w.copy(startMs = mainStart) else w
                        }
                        val pronText = pronWords.joinToString("") { it.text }.takeIf { it.isNotEmpty() }

                        if (main.isNotEmpty()) {
                            out += LyricLine(
                                startMs = mainStart,
                                text = main.joinToString("") { it.text },
                                words = main,
                                endMs = pEnd.takeIf { it >= 0 }
                                    ?: main.last().endMs.takeIf { it >= 0 }
                                    ?: Long.MAX_VALUE,
                                align = align,
                                translation = lineTranslation,
                                pronunciationText = pronText,
                                pronunciationWords = pronWords
                            )
                        } else {
                            val line = plain.toString().replace(Regex("\\s+"), " ").trim()
                            if (line.isNotEmpty()) {
                                out += LyricLine(
                                    startMs = mainStart,
                                    text = line,
                                    endMs = pEnd.takeIf { it >= 0 } ?: Long.MAX_VALUE,
                                    align = align,
                                    translation = lineTranslation,
                                    pronunciationText = pronText,
                                    pronunciationWords = pronWords
                                )
                            }
                        }
                        if (out.isNotEmpty()) groups += (mainStart to out)
                    }
                }
            }
            event = parser.next()
        }
    } catch (e: Throwable) {
        android.util.Log.e("TtmlParser", "Failed to parse TTML lyrics", e)
    }
    return groups.sortedBy { it.first }.flatMap { it.second }
}

private fun parseTtmlTimestamp(raw: String?): Long {
    if (raw.isNullOrBlank()) return 0L
    val value = raw.trim()
    if (value.endsWith("ms", ignoreCase = true)) {
        return (value.dropLast(2).toDoubleOrNull() ?: 0.0).toLong()
    }
    if (value.endsWith("s", ignoreCase = true)) {
        return ((value.dropLast(1).toDoubleOrNull() ?: 0.0) * 1000.0).toLong()
    }
    val parts = value.split(":")
    return when (parts.size) {
        3 -> {
            val h = parts[0].toLongOrNull() ?: 0L
            val m = parts[1].toLongOrNull() ?: 0L
            val s = parts[2].toDoubleOrNull() ?: 0.0
            (h * 3_600_000L) + (m * 60_000L) + (s * 1000.0).toLong()
        }
        2 -> {
            val m = parts[0].toLongOrNull() ?: 0L
            val s = parts[1].toDoubleOrNull() ?: 0.0
            (m * 60_000L) + (s * 1000.0).toLong()
        }
        else -> ((value.toDoubleOrNull() ?: 0.0) * 1000.0).toLong()
    }
}