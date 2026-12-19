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

package org.akshar.linguistics

import kotlin.math.exp
import kotlin.math.ln

/**
 * Built-in Nepali core lexicon: everyday, conversational, formal, literary and administrative
 * vocabulary, verb inflections, Nepal geography and proper nouns, each with a frequency weight
 * (1..1000) and optional Romanized aliases, plus common word bigrams for next-word prediction.
 *
 * The data lives in compact text blocks ([NepaliLexiconData]) that are parsed once, lazily, on the
 * first call to [default]. Words are stored in canonical form ([DevanagariUnicodeComposer.normalizeDevanagari]).
 *
 * Text format, one record per line (`#` starts a comment line, `~` stands for ZWJ U+200D):
 * - entries: `word frequency [alias ...]`, e.g. `नमस्ते 960 namaste namastey`
 * - bigrams: `previous next weight`, e.g. `मेरो नाम 100`
 */
class NepaliCoreLexicon internal constructor(rawEntries: List<Entry>, rawBigrams: List<Bigram>) {

    data class Entry(val word: String, val frequency: Int, val aliases: List<String>)

    data class Bigram(val previous: String, val next: String, val weight: Int)

    internal class RomanMatch(
        val entry: Entry,
        val quality: Double,
        val explicitAlias: Boolean,
        val autoExact: Boolean,
    )

    private val byWord: Map<String, Entry>
    private val romanization: Map<String, String>
    private val looseKeysByWord: Map<String, List<String>>
    private val looseIndex: Map<String, List<Entry>>
    private val skeletonIndex: Map<String, List<Entry>>
    private val bigramsByPrevious: Map<String, Map<String, Int>>

    /** All entries, most frequent first. */
    val entries: List<Entry>

    init {
        val merged = LinkedHashMap<String, Entry>()
        for (e in rawEntries) {
            val old = merged[e.word]
            merged[e.word] = if (old == null) {
                e
            } else {
                Entry(e.word, maxOf(old.frequency, e.frequency), (old.aliases + e.aliases).distinct())
            }
        }
        byWord = merged
        entries = merged.values.sortedWith(compareByDescending<Entry> { it.frequency }.thenBy { it.word })

        val roman = HashMap<String, String>(merged.size * 2)
        val keys = HashMap<String, List<String>>(merged.size * 2)
        val loose = HashMap<String, MutableList<Entry>>()
        val skel = HashMap<String, MutableList<Entry>>()
        for (e in entries) {
            val r = NepaliPhonetics.romanize(e.word)
            roman[e.word] = r
            val entryKeys = (listOf(r) + e.aliases).map { NepaliPhonetics.looseKey(it) }.filter { it.isNotEmpty() }.distinct()
            keys[e.word] = entryKeys
            for (k in entryKeys) {
                loose.getOrPut(k) { ArrayList() }.add(e)
                val s = NepaliPhonetics.skeleton(k)
                val list = skel.getOrPut(s) { ArrayList() }
                if (list.lastOrNull() !== e) list.add(e)
            }
        }
        romanization = roman
        looseKeysByWord = keys
        looseIndex = loose
        skeletonIndex = skel

        val bigrams = HashMap<String, MutableMap<String, Int>>()
        for (b in rawBigrams) {
            val m = bigrams.getOrPut(b.previous) { LinkedHashMap() }
            m[b.next] = maxOf(m[b.next] ?: 0, b.weight)
        }
        bigramsByPrevious = bigrams
    }

    val size: Int get() = entries.size

    val bigramCount: Int get() = bigramsByPrevious.values.sumOf { it.size }

    operator fun contains(word: String): Boolean = byWord.containsKey(word)

    fun entry(word: String): Entry? = byWord[word]

    fun frequencyOf(word: String): Int = byWord[word]?.frequency ?: 0

    /** Plain romanization of [word] as used for phonetic indexing, or `null` if unknown. */
    fun romanizationOf(word: String): String? = romanization[word]

    /** Entries starting with [prefix] (canonical Devanagari), most frequent first. */
    fun wordsWithPrefix(prefix: String, limit: Int = Int.MAX_VALUE): List<Entry> {
        if (prefix.isEmpty() || limit <= 0) return emptyList()
        val result = ArrayList<Entry>()
        for (e in entries) {
            if (e.word.startsWith(prefix)) {
                result.add(e)
                if (result.size >= limit) break
            }
        }
        return result
    }

    fun bigramWeight(previous: String, next: String): Int = bigramsByPrevious[previous]?.get(next) ?: 0

    /** Words known to follow [previous], strongest first. */
    fun nextWords(previous: String): List<Pair<String, Int>> {
        val m = bigramsByPrevious[previous] ?: return emptyList()
        return m.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenByDescending { frequencyOf(it.key) })
            .map { it.key to it.value }
    }

    /** Phonetic lookup of a lowercase Latin token against romanizations and aliases. */
    internal fun lookupRomanized(input: String): List<RomanMatch> {
        val lower = input.lowercase()
        val key = NepaliPhonetics.looseKey(lower)
        if (key.isEmpty()) return emptyList()
        val candidates = LinkedHashSet<Entry>()
        looseIndex[key]?.let { candidates.addAll(it) }
        skeletonIndex[NepaliPhonetics.skeleton(key)]?.let { candidates.addAll(it) }

        val result = ArrayList<RomanMatch>()
        for (e in candidates) {
            var quality = 0.0
            for (k in looseKeysByWord[e.word].orEmpty()) {
                val q = NepaliPhonetics.similarity(key, k)
                if (q > quality) quality = q
            }
            if (quality < MIN_MATCH_QUALITY) continue
            val r = romanization[e.word].orEmpty()
            val autoExact = lower == r || (r.endsWith("a") && lower == r.dropLast(1))
            result.add(RomanMatch(e, quality, lower in e.aliases, autoExact))
        }
        return result
    }

    /** Entries one of whose phonetic keys strictly extends [looseKey], most frequent first. */
    internal fun romanPrefixCompletions(looseKey: String, limit: Int): List<Entry> {
        if (looseKey.isEmpty() || limit <= 0) return emptyList()
        val result = ArrayList<Entry>()
        for (e in entries) {
            val keys = looseKeysByWord[e.word] ?: continue
            if (keys.any { it.length > looseKey.length && it.startsWith(looseKey) }) {
                result.add(e)
                if (result.size >= limit) break
            }
        }
        return result
    }

    companion object {
        internal const val MIN_MATCH_QUALITY = 0.6

        private val WHITESPACE = Regex("\\s+")

        private val DEFAULT: NepaliCoreLexicon by lazy {
            fromText(
                NepaliLexiconData.entryChunks.joinToString("\n"),
                NepaliLexiconData.bigramChunks.joinToString("\n"),
            )
        }

        /** The shared built-in lexicon (parsed once, thread-safe). */
        fun default(): NepaliCoreLexicon = DEFAULT

        /** Builds a lexicon from text in the format described on [NepaliCoreLexicon]. */
        fun fromText(entriesText: String, bigramsText: String = ""): NepaliCoreLexicon {
            val entries = ArrayList<Entry>()
            for (line in entriesText.lineSequence()) {
                val t = line.trim()
                if (t.isEmpty() || t.startsWith("#")) continue
                val parts = t.split(WHITESPACE)
                val word = canonicalWord(parts[0])
                if (word.isEmpty()) continue
                val freq = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 1000) ?: 1
                val aliases = if (parts.size > 2) parts.subList(2, parts.size).map { it.lowercase() } else emptyList()
                entries.add(Entry(word, freq, aliases))
            }
            val bigrams = ArrayList<Bigram>()
            for (line in bigramsText.lineSequence()) {
                val t = line.trim()
                if (t.isEmpty() || t.startsWith("#")) continue
                val parts = t.split(WHITESPACE)
                if (parts.size < 2) continue
                val weight = parts.getOrNull(2)?.toIntOrNull()?.coerceIn(1, 100) ?: 50
                bigrams.add(Bigram(canonicalWord(parts[0]), canonicalWord(parts[1]), weight))
            }
            return NepaliCoreLexicon(entries, bigrams)
        }

        private fun canonicalWord(raw: String): String =
            DevanagariUnicodeComposer.normalizeDevanagari(raw.replace('~', DevanagariScript.ZWJ))
    }
}

/** Frequency (1..1000) mapped logarithmically into `[0, 1]`. */
internal fun frequencyNorm(frequency: Int): Double = ln(1.0 + frequency.coerceAtLeast(0)) / ln(1001.0)

/** Numerically stable softmax. */
internal fun softmax(scores: List<Double>): List<Double> {
    if (scores.isEmpty()) return emptyList()
    val max = scores.maxOrNull() ?: 0.0
    val exps = scores.map { exp(it - max) }
    val sum = exps.sum()
    return exps.map { it / sum }
}
