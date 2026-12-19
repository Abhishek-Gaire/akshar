/*
 * Copyright (C) 2026 The Akshar Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.patrickgold.florisboard.ime.media.emoji

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.florisboard.lib.android.readText
import java.text.Normalizer

/**
 * A single offline Nepali + Romanized + English emoji search record derived from Unicode CLDR v48
 * Nepali annotations (`annotations/ne.xml`, Unicode-3.0) and Akshar Romanized Nepali aliases.
 */
data class NepaliEmojiEntry(
    val emoji: String,
    val nepaliName: String,
    val nepaliKeywords: List<String>,
    val romanizedKeywords: List<String>,
    val englishKeywords: List<String>,
) {
    fun toEmoji(): Emoji {
        return Emoji(
            value = emoji,
            name = nepaliName,
            keywords = buildList {
                addAll(nepaliKeywords)
                addAll(romanizedKeywords)
                addAll(englishKeywords)
            },
        )
    }
}

/**
 * Ranked match returned by [NepaliEmojiSearchEngine.search].
 */
data class NepaliEmojiSearchMatch(
    val entry: NepaliEmojiEntry,
    val score: Double,
)

/**
 * 100% offline emoji search engine supporting:
 * - Devanagari Nepali (`खुसी`, `मुटु`, `नमस्ते`, `नेपाल`, `चिया`, `हिमाल`, `म:म`, `दियो`, `जन्मदिन`)
 * - Romanized Nepali (`khusi`, `khushi`, `mutu`, `namaste`, `nepal`, `chiya`, `himal`, `momo`, `diyo`, `dhanyabad`)
 * - English (`happy`, `heart`, `prayer`, `mountain`, `tea`, `flower`, `flag`, `fire`, `cake`)
 *
 * Applies Unicode NFC normalization, Devanagari orthographic/punctuation folding (e.g. `म:म` / `मःम` / `मम`,
 * `खुसी` / `खुशी`, `झण्डा` / `झन्डा`, `फूल` / `फुल`), and Romanized Nepali phonetic folding
 * (e.g. `khushi` <-> `khusi`, `dhanyawad` <-> `dhanyabad`, `himaal` <-> `himal`, `phool` <-> `phul`).
 */
class NepaliEmojiSearchEngine(
    val entries: List<NepaliEmojiEntry>,
) {
    private class IndexedEntry(
        val entry: NepaliEmojiEntry,
        val orderIndex: Int,
        val nepaliNameNorm: String,
        val nepaliNameLoose: String,
        val nepaliKeywordsNorm: List<String>,
        val nepaliKeywordsLoose: List<String>,
        val romanizedNorm: List<String>,
        val romanizedPhonetic: List<String>,
        val englishNorm: List<String>,
    )

    private val indexed: List<IndexedEntry> = entries.mapIndexed { idx, entry ->
        val nameNorm = normalizeQuery(entry.nepaliName)
        val neNorm = entry.nepaliKeywords.map { normalizeQuery(it) }.filter { it.isNotEmpty() }.distinct()
        val roNorm = entry.romanizedKeywords.map { normalizeQuery(it) }.filter { it.isNotEmpty() }.distinct()
        val enNorm = entry.englishKeywords.map { normalizeQuery(it) }.filter { it.isNotEmpty() }.distinct()
        IndexedEntry(
            entry = entry,
            orderIndex = idx,
            nepaliNameNorm = nameNorm,
            nepaliNameLoose = foldDevanagari(nameNorm),
            nepaliKeywordsNorm = neNorm,
            nepaliKeywordsLoose = neNorm.map { foldDevanagari(it) }.filter { it.isNotEmpty() }.distinct(),
            romanizedNorm = roNorm,
            romanizedPhonetic = roNorm.map { foldRomanizedPhonetic(it) }.filter { it.isNotEmpty() }.distinct(),
            englishNorm = enNorm,
        )
    }

    val size: Int get() = entries.size

    /**
     * Searches indexed emojis by Devanagari Nepali, Romanized Nepali, or English query.
     */
    fun search(query: String, maxResults: Int = 36): List<NepaliEmojiSearchMatch> {
        if (maxResults <= 0 || indexed.isEmpty()) return emptyList()
        val normalized = normalizeQuery(query)
        if (normalized.isEmpty()) return emptyList()

        val tokens = normalized.split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
        val isMultiToken = tokens.size > 1
        val queryDevanagariLoose = if (containsDevanagari(normalized)) foldDevanagari(normalized) else ""
        val queryLatinPhonetic = if (containsAsciiLetter(normalized)) foldRomanizedPhonetic(normalized) else ""

        val matches = ArrayList<NepaliEmojiSearchMatch>()
        for (item in indexed) {
            var bestScore = scoreSingleQuery(
                item = item,
                q = normalized,
                qDevLoose = queryDevanagariLoose,
                qLatinPhonetic = queryLatinPhonetic,
            )
            if (isMultiToken) {
                var tokenSum = 0.0
                var matchedTokens = 0
                for (tok in tokens) {
                    val tokDev = if (containsDevanagari(tok)) foldDevanagari(tok) else ""
                    val tokLat = if (containsAsciiLetter(tok)) foldRomanizedPhonetic(tok) else ""
                    val s = scoreSingleQuery(item, tok, tokDev, tokLat)
                    if (s > 0.0) {
                        tokenSum += s
                        matchedTokens++
                    }
                }
                if (matchedTokens > 0) {
                    val coverage = matchedTokens.toDouble() / tokens.size.toDouble()
                    val multiScore = (tokenSum / tokens.size.toDouble()) * (0.55 + 0.45 * coverage)
                    if (multiScore > bestScore) bestScore = multiScore
                }
            }
            if (bestScore > 0.0) {
                // Tiny deterministic tie-breaker favoring earlier everyday entries
                val tieBreak = 1e-4 * (1.0 / (1.0 + item.orderIndex))
                matches.add(NepaliEmojiSearchMatch(item.entry, bestScore + tieBreak))
            }
        }

        matches.sortWith(compareByDescending<NepaliEmojiSearchMatch> { it.score }.thenBy { it.entry.emoji })
        return if (matches.size > maxResults) matches.subList(0, maxResults) else matches
    }

    private fun scoreSingleQuery(
        item: IndexedEntry,
        q: String,
        qDevLoose: String,
        qLatinPhonetic: String,
    ): Double {
        var best = 0.0
        fun consider(score: Double) {
            if (score > best) best = score
        }

        // 1. Devanagari primary name and keywords
        consider(matchTerm(item.nepaliNameNorm, q, exact = 105.0, prefix = 82.0, substring = 44.0))
        for ((idx, kw) in item.nepaliKeywordsNorm.withIndex()) {
            val priorityBoost = if (idx == 0) 4.0 else 0.0
            consider(matchTerm(kw, q, exact = 100.0 + priorityBoost, prefix = 78.0 + priorityBoost, substring = 40.0))
        }
        if (qDevLoose.isNotEmpty()) {
            consider(matchTerm(item.nepaliNameLoose, qDevLoose, exact = 92.0, prefix = 68.0, substring = 34.0))
            for (kwLoose in item.nepaliKeywordsLoose) {
                consider(matchTerm(kwLoose, qDevLoose, exact = 88.0, prefix = 64.0, substring = 32.0))
            }
        }

        // 2. Romanized Nepali keywords (direct + phonetic)
        for ((idx, kw) in item.romanizedNorm.withIndex()) {
            val priorityBoost = if (idx == 0) 4.0 else 0.0
            consider(matchTerm(kw, q, exact = 100.0 + priorityBoost, prefix = 78.0 + priorityBoost, substring = 40.0))
        }
        if (qLatinPhonetic.length >= 2) {
            for (ph in item.romanizedPhonetic) {
                consider(matchTerm(ph, qLatinPhonetic, exact = 72.0, prefix = 52.0, substring = 0.0))
            }
        }

        // 3. English CLDR names & keywords
        for ((idx, kw) in item.englishNorm.withIndex()) {
            val priorityBoost = if (idx == 0) 3.0 else 0.0
            consider(matchTerm(kw, q, exact = 98.0 + priorityBoost, prefix = 76.0 + priorityBoost, substring = 38.0))
        }

        return best
    }

    private fun matchTerm(
        candidate: String,
        query: String,
        exact: Double,
        prefix: Double,
        substring: Double,
    ): Double {
        if (candidate.isEmpty() || query.isEmpty()) return 0.0
        if (candidate == query) return exact
        if (candidate.startsWith(query)) {
            val ratio = query.length.toDouble() / candidate.length.toDouble()
            return prefix + 12.0 * ratio
        }
        if (substring > 0.0 && query.length >= 2 && candidate.contains(query)) {
            val ratio = query.length.toDouble() / candidate.length.toDouble()
            return substring + 10.0 * ratio
        }
        return 0.0
    }

    companion object {
        const val ASSET_PATH = "ime/emoji/akshar_emoji_ne.tsv"
        val EMPTY = NepaliEmojiSearchEngine(emptyList())
        private val WHITESPACE_REGEX = Regex("\\s+")

        /**
         * Parses a 5-column TSV (`emoji\tnepali_name\tnepali_keywords\tromanized_keywords\tenglish_keywords`).
         */
        fun fromTsv(tsvContent: String): NepaliEmojiSearchEngine {
            if (tsvContent.isBlank()) return EMPTY
            val seen = HashSet<String>()
            val parsed = ArrayList<NepaliEmojiEntry>(280)
            for (rawLine in tsvContent.lineSequence()) {
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                val cols = line.split('\t')
                if (cols.size < 5) continue
                val emoji = Normalizer.normalize(cols[0].trim(), Normalizer.Form.NFC)
                if (emoji.isEmpty() || !seen.add(emoji)) continue
                val nepaliName = Normalizer.normalize(cols[1].trim(), Normalizer.Form.NFC)
                val nepaliKeywords = splitKeywords(cols[2])
                val romanizedKeywords = splitKeywords(cols[3])
                val englishKeywords = splitKeywords(cols[4])
                parsed.add(
                    NepaliEmojiEntry(
                        emoji = emoji,
                        nepaliName = nepaliName,
                        nepaliKeywords = nepaliKeywords,
                        romanizedKeywords = romanizedKeywords,
                        englishKeywords = englishKeywords,
                    )
                )
            }
            return NepaliEmojiSearchEngine(parsed)
        }

        private fun splitKeywords(field: String): List<String> {
            if (field.isBlank()) return emptyList()
            return field.split('|')
                .map { Normalizer.normalize(it.trim(), Normalizer.Form.NFC) }
                .filter { it.isNotEmpty() }
                .distinct()
        }

        /**
         * Normalizes any incoming query or keyword using Unicode NFC and lowercase folding.
         */
        fun normalizeQuery(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            return Normalizer.normalize(trimmed, Normalizer.Form.NFC).lowercase()
        }

        /**
         * Orthographic/phonetic fold for Devanagari emoji queries so common Nepal spelling
         * variations match seamlessly (`खुसी` <-> `खुशी`, `फूल` <-> `फुल`, `झण्डा` <-> `झन्डा`,
         * `हाँसो` <-> `हासो`, `म:म` <-> `मःम` <-> `मम`).
         */
        fun foldDevanagari(nfcText: String): String {
            if (nfcText.isEmpty()) return ""
            val sb = StringBuilder(nfcText.length)
            for (ch in nfcText) {
                when (ch) {
                    '\u0936', '\u0937' -> sb.append('\u0938') // श, ष -> स
                    '\u0940' -> sb.append('\u093F')           // ी -> ि
                    '\u0942' -> sb.append('\u0941')           // ू -> ु
                    '\u0908' -> sb.append('\u0907')           // ई -> इ
                    '\u090A' -> sb.append('\u0909')           // ऊ -> उ
                    '\u0923' -> sb.append('\u0928')           // ण -> न
                    '\u0935' -> sb.append('\u092C')           // व -> ब
                    '\u0901', '\u0902', '\u0903', ':', '-', '.', '।', '\u200C', '\u200D' -> Unit
                    else -> if (!ch.isWhitespace()) sb.append(ch)
                }
            }
            return sb.toString()
        }

        /**
         * Phonetic fold for Romanized Nepali queries so everyday chat spellings collide
         * (`khushi` <-> `khusi`, `dhanyawad` <-> `dhanyabad`, `himaal` <-> `himal`,
         * `phool` <-> `phul` <-> `ful`, `chha` <-> `cha`).
         */
        fun foldRomanizedPhonetic(latinText: String): String {
            val cleaned = buildString(latinText.length) {
                for (ch in latinText) {
                    val lc = ch.lowercaseChar()
                    if (lc in 'a'..'z') append(lc)
                }
            }
            if (cleaned.isEmpty()) return ""
            var s = cleaned
                .replace("chh", "ch")
                .replace("sh", "s")
                .replace("ph", "f")
                .replace("aa", "a")
                .replace("ee", "i")
                .replace("oo", "u")
                .replace("kh", "k")
                .replace("gh", "g")
                .replace("th", "t")
                .replace("dh", "d")
                .replace("bh", "b")
                .replace("jh", "j")
                .replace('w', 'b')
                .replace('v', 'b')
            val deduped = StringBuilder(s.length)
            for (ch in s) {
                if (deduped.isEmpty() || deduped[deduped.length - 1] != ch) {
                    deduped.append(ch)
                }
            }
            if (deduped.length > 2 && deduped[deduped.length - 1] == 'a') {
                deduped.setLength(deduped.length - 1)
            }
            return deduped.toString()
        }

        private fun containsDevanagari(text: String): Boolean {
            return text.any { it in '\u0900'..'\u097F' }
        }

        private fun containsAsciiLetter(text: String): Boolean {
            return text.any { it in 'a'..'z' || it in 'A'..'Z' }
        }
    }
}

/**
 * Shared process-wide cache for [NepaliEmojiSearchEngine] loaded lazily from APK assets on
 * [Dispatchers.IO] (100% offline, zero network permissions).
 */
object AksharEmojiSearchStore {
    private val loadMutex = Mutex()

    @Volatile
    private var loaded: Boolean = false

    @Volatile
    var engine: NepaliEmojiSearchEngine = NepaliEmojiSearchEngine.EMPTY
        private set

    suspend fun ensureLoaded(context: Context): NepaliEmojiSearchEngine {
        if (loaded && engine.size > 0) return engine
        return loadMutex.withLock {
            if (loaded && engine.size > 0) return@withLock engine
            val parsed = withContext(Dispatchers.IO) {
                val appAssets = (context.applicationContext ?: context).assets
                runCatching {
                    val tsv = appAssets.readText(NepaliEmojiSearchEngine.ASSET_PATH)
                    NepaliEmojiSearchEngine.fromTsv(tsv)
                }.getOrElse { NepaliEmojiSearchEngine.EMPTY }
            }
            engine = parsed
            loaded = true
            parsed
        }
    }
}
