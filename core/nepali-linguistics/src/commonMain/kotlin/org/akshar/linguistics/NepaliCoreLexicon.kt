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
 * Nepali lexicon: words with a frequency weight (1..1000), optional Romanized aliases and flags,
 * plus word bigrams for next-word prediction.
 *
 * [default] returns the **provisional built-in starter lexicon** ([NepaliLexiconData]): everyday,
 * conversational, formal, literary and administrative vocabulary, verb inflections, Nepal geography
 * and proper nouns. It guarantees a useful offline experience out of the box, but it is designed to
 * be augmented or superseded by loaded external open dictionaries (e.g. `akshar_ne_v1.tsv` built from
 * the MPP `ne_NP` Hunspell dictionary, merged with [AksharDictionaryLoader.mergeIntoNepaliLexicon])
 * and by future owner-provided or user-imported linguistic resources ([UserLexiconOverlay]).
 *
 * Scalability: the lexicon is built to hold 50,000+ words on memory-constrained devices (iOS
 * keyboard extensions have a 30–60 MB Jetsam ceiling). Prefix queries use a binary search over a
 * sorted array of unique words, so they cost `O(log n + matches)` instead of a linear scan, and the
 * Romanized phonetic indexes are only built lazily the first time Romanized lookups are used.
 *
 * Words are stored in canonical form ([DevanagariUnicodeComposer.normalizeDevanagari]).
 *
 * Text format, one record per line (`#` starts a comment line, `~` stands for ZWJ U+200D):
 * - entries: `word frequency [alias ...]`, e.g. `नमस्ते 960 namaste namastey`
 * - bigrams: `previous next weight`, e.g. `मेरो नाम 100`
 */
class NepaliCoreLexicon internal constructor(rawEntries: List<Entry>, rawBigrams: List<Bigram>) {

    /**
     * A lexicon word. [flags] is a bit set of [AksharDictionaryLoader] flags, e.g.
     * [DictionaryRow.FLAG_POSSIBLY_OFFENSIVE].
     */
    data class Entry(val word: String, val frequency: Int, val aliases: List<String>, val flags: Int = 0) {
        /** `true` when the entry must not be offered unsolicited unless offensive words are allowed. */
        val isPossiblyOffensive: Boolean get() = (flags and DictionaryRow.FLAG_POSSIBLY_OFFENSIVE) != 0
    }

    data class Bigram(val previous: String, val next: String, val weight: Int)

    internal class RomanMatch(
        val entry: Entry,
        val quality: Double,
        val explicitAlias: Boolean,
        val autoExact: Boolean,
    )

    private class RomanIndex(
        val romanization: Map<String, String>,
        val looseKeysByWord: Map<String, List<String>>,
        val looseIndex: Map<String, List<Entry>>,
        val skeletonIndex: Map<String, List<Entry>>,
        /** All loose keys, sorted, for prefix completion by binary search. */
        val sortedLooseKeys: Array<String>,
        /** Entries owning [sortedLooseKeys] at the same position. */
        val sortedLooseKeyEntries: Array<Entry>,
    )

    private val byWord: Map<String, Entry>
    private val bigramsByPrevious: Map<String, Map<String, Int>>

    /** Unique words in lexicographic (UTF-16) order, used for binary-search prefix lookups. */
    private val sortedWords: Array<String>

    /** All entries, most frequent first. */
    val entries: List<Entry>

    init {
        val merged = LinkedHashMap<String, Entry>()
        for (e in rawEntries) {
            val old = merged[e.word]
            merged[e.word] = if (old == null) {
                e
            } else {
                Entry(
                    e.word,
                    maxOf(old.frequency, e.frequency),
                    (old.aliases + e.aliases).distinct(),
                    old.flags or e.flags,
                )
            }
        }
        byWord = merged
        entries = merged.values.sortedWith(ENTRY_ORDER)
        sortedWords = merged.keys.toTypedArray().also { it.sort() }

        val bigrams = HashMap<String, MutableMap<String, Int>>()
        for (b in rawBigrams) {
            val m = bigrams.getOrPut(b.previous) { LinkedHashMap() }
            m[b.next] = maxOf(m[b.next] ?: 0, b.weight)
        }
        bigramsByPrevious = bigrams
    }

    /** Romanized phonetic indexes, built on first use (Bakaman/Devanagari-only users never pay for them). */
    private val romanIndex: RomanIndex by lazy { buildRomanIndex() }

    private fun buildRomanIndex(): RomanIndex {
        val roman = HashMap<String, String>(entries.size * 2)
        val keys = HashMap<String, List<String>>(entries.size * 2)
        val loose = HashMap<String, MutableList<Entry>>()
        val skel = HashMap<String, MutableList<Entry>>()
        val keyPairs = ArrayList<Pair<String, Entry>>(entries.size + entries.size / 2)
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
                keyPairs.add(k to e)
            }
        }
        keyPairs.sortWith(compareBy { it.first })
        return RomanIndex(
            romanization = roman,
            looseKeysByWord = keys,
            looseIndex = loose,
            skeletonIndex = skel,
            sortedLooseKeys = Array(keyPairs.size) { keyPairs[it].first },
            sortedLooseKeyEntries = Array(keyPairs.size) { keyPairs[it].second },
        )
    }

    val size: Int get() = entries.size

    val bigramCount: Int get() = bigramsByPrevious.values.sumOf { it.size }

    operator fun contains(word: String): Boolean = byWord.containsKey(word)

    fun entry(word: String): Entry? = byWord[word]

    fun frequencyOf(word: String): Int = byWord[word]?.frequency ?: 0

    /** `true` when [word] is known and flagged as possibly offensive. */
    fun isPossiblyOffensive(word: String): Boolean = byWord[word]?.isPossiblyOffensive == true

    /** Plain romanization of [word] as used for phonetic indexing, or `null` if unknown. */
    fun romanizationOf(word: String): String? = romanIndex.romanization[word]

    /**
     * Entries starting with [prefix] (canonical Devanagari), most frequent first.
     *
     * Runs a binary search over the sorted word array and then selects the top [limit] matches by
     * frequency, so a query against a 50,000-word lexicon touches only the matching range.
     */
    fun wordsWithPrefix(prefix: String, limit: Int = Int.MAX_VALUE): List<Entry> {
        if (prefix.isEmpty() || limit <= 0) return emptyList()
        val from = lowerBound(sortedWords, prefix)
        var to = from
        while (to < sortedWords.size && sortedWords[to].startsWith(prefix)) to++
        if (from == to) return emptyList()
        return topEntries(to - from, limit) { byWord.getValue(sortedWords[from + it]) }
    }

    fun bigramWeight(previous: String, next: String): Int = bigramsByPrevious[previous]?.get(next) ?: 0

    /** Words known to follow [previous], strongest first. */
    fun nextWords(previous: String): List<Pair<String, Int>> {
        val m = bigramsByPrevious[previous] ?: return emptyList()
        return m.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenByDescending { frequencyOf(it.key) })
            .map { it.key to it.value }
    }

    /** All bigrams of this lexicon (used when merging external dictionaries). */
    internal fun bigrams(): List<Bigram> {
        val result = ArrayList<Bigram>(bigramCount)
        for ((previous, m) in bigramsByPrevious) for ((next, w) in m) result.add(Bigram(previous, next, w))
        return result
    }

    /** Phonetic lookup of a lowercase Latin token against romanizations and aliases. */
    internal fun lookupRomanized(input: String): List<RomanMatch> {
        val lower = input.lowercase()
        val key = NepaliPhonetics.looseKey(lower)
        if (key.isEmpty()) return emptyList()
        val index = romanIndex
        val candidates = LinkedHashSet<Entry>()
        index.looseIndex[key]?.let { candidates.addAll(it) }
        index.skeletonIndex[NepaliPhonetics.skeleton(key)]?.let { candidates.addAll(it) }

        val result = ArrayList<RomanMatch>()
        for (e in candidates) {
            var quality = 0.0
            for (k in index.looseKeysByWord[e.word].orEmpty()) {
                val q = NepaliPhonetics.similarity(key, k)
                if (q > quality) quality = q
            }
            if (quality < MIN_MATCH_QUALITY) continue
            val r = index.romanization[e.word].orEmpty()
            val autoExact = lower == r || (r.endsWith("a") && lower == r.dropLast(1))
            result.add(RomanMatch(e, quality, lower in e.aliases, autoExact))
        }
        return result
    }

    /** Entries one of whose phonetic keys strictly extends [looseKey], most frequent first. */
    internal fun romanPrefixCompletions(looseKey: String, limit: Int): List<Entry> {
        if (looseKey.isEmpty() || limit <= 0) return emptyList()
        val index = romanIndex
        val keys = index.sortedLooseKeys
        val from = lowerBound(keys, looseKey)
        val seen = LinkedHashSet<Entry>()
        var i = from
        while (i < keys.size && keys[i].startsWith(looseKey)) {
            if (keys[i].length > looseKey.length) seen.add(index.sortedLooseKeyEntries[i])
            i++
        }
        if (seen.isEmpty()) return emptyList()
        val list = seen.toList()
        return topEntries(list.size, limit) { list[it] }
    }

    companion object {
        internal const val MIN_MATCH_QUALITY = 0.6

        private val WHITESPACE = Regex("\\s+")

        private val ENTRY_ORDER: Comparator<Entry> = compareByDescending<Entry> { it.frequency }.thenBy { it.word }

        private val DEFAULT: NepaliCoreLexicon by lazy {
            fromText(
                NepaliLexiconData.entryChunks.joinToString("\n"),
                NepaliLexiconData.bigramChunks.joinToString("\n"),
            )
        }

        /**
         * The shared **provisional built-in starter lexicon** (parsed once, thread-safe). Merge an
         * external dictionary into it with [AksharDictionaryLoader.mergeIntoNepaliLexicon].
         */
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

        internal fun canonicalWord(raw: String): String =
            DevanagariUnicodeComposer.normalizeDevanagari(raw.replace('~', DevanagariScript.ZWJ))

        /**
         * Selects the [limit] best of [count] entries (by [ENTRY_ORDER]) without sorting the whole
         * range when [limit] is small.
         */
        private inline fun topEntries(count: Int, limit: Int, at: (Int) -> Entry): List<Entry> {
            if (limit >= count || limit > TOP_K_SELECTION_MAX) {
                val all = ArrayList<Entry>(count)
                for (i in 0 until count) all.add(at(i))
                all.sortWith(ENTRY_ORDER)
                return if (limit < all.size) all.subList(0, limit).toList() else all
            }
            val best = ArrayList<Entry>(limit + 1)
            for (i in 0 until count) {
                val e = at(i)
                if (best.size == limit && ENTRY_ORDER.compare(e, best[limit - 1]) >= 0) continue
                var pos = best.size
                while (pos > 0 && ENTRY_ORDER.compare(e, best[pos - 1]) < 0) pos--
                best.add(pos, e)
                if (best.size > limit) best.removeAt(best.size - 1)
            }
            return best
        }

        private const val TOP_K_SELECTION_MAX = 64
    }
}

/** First index in sorted [array] whose element is `>=` [key]. */
internal fun lowerBound(array: Array<String>, key: String): Int {
    var lo = 0
    var hi = array.size
    while (lo < hi) {
        val mid = (lo + hi) ushr 1
        if (array[mid] < key) lo = mid + 1 else hi = mid
    }
    return lo
}

internal fun frequencyNorm(frequency: Int): Double = ln(1.0 + frequency.coerceAtLeast(0)) / ln(1001.0)

internal fun softmax(scores: List<Double>): List<Double> {
    if (scores.isEmpty()) return emptyList()
    val max = scores.maxOrNull() ?: 0.0
    val exps = scores.map { exp(it - max) }
    val sum = exps.sum()
    return exps.map { it / sum }
}
