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

package dev.patrickgold.florisboard.ime.nlp.nepali

import android.content.Context
import dev.patrickgold.florisboard.ime.dictionary.DictionaryManager
import dev.patrickgold.florisboard.ime.dictionary.FREQUENCY_MAX
import dev.patrickgold.florisboard.ime.dictionary.FREQUENCY_MIN
import dev.patrickgold.florisboard.lib.FlorisLocale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.akshar.linguistics.AksharDictionaryLoader
import org.akshar.linguistics.EnglishWordEngine
import org.akshar.linguistics.NepaliAutocorrectEngine
import org.akshar.linguistics.NepaliCoreLexicon
import org.akshar.linguistics.NepaliWordPredictor
import org.akshar.linguistics.RomanizedNepaliTransliterator
import org.akshar.linguistics.TransliterationEnhancementConfig
import org.akshar.linguistics.UserLexiconOverlay
import org.florisboard.lib.android.readText
import kotlin.math.roundToInt

/**
 * Shared process-wide holder for Akshar's offline linguistic engines so the bundled Nepali
 * compact binary lexicon (`akshar_ne_v1.akd`, LibreOffice/MPP LGPL-2.1, with TSV fallback) and
 * 58,000-word English lexicon (SCOWL) are loaded once on [Dispatchers.IO] and shared cleanly
 * across Romanized Nepali, Devanagari (Bakaman/Unicode Phonetic/Alphabet), and English providers.
 *
 * Also bridges [DictionaryManager] (Room personal dictionary + Android System User Dictionary)
 * into the pure-Kotlin [UserLexiconOverlay] while keeping rejection learning and usage history
 * strictly disabled during private/incognito/password sessions.
 */
object AksharLinguisticsStore {
    private const val NEPALI_LOCAL_BINARY_DICT_ASSET = "ime/dict/ne_NP/akshar_ne_local.akd"
    private const val NEPALI_BINARY_DICT_ASSET = "ime/dict/ne_NP/akshar_ne_v1.akd"
    private const val NEPALI_DICT_ASSET = "ime/dict/ne_NP/akshar_ne_v1.tsv"
    private const val ENGLISH_DICT_ASSET = "ime/dict/en_US/akshar_en_v1.tsv"

    private val loadMutex = Mutex()
    private val syncLock = Any()

    @Volatile
    private var assetsLoaded: Boolean = false

    @Volatile
    var nepaliLexicon: NepaliCoreLexicon = NepaliCoreLexicon.default()
        private set

    @Volatile
    var englishEngine: EnglishWordEngine = EnglishWordEngine.builtIn()
        private set

    @Volatile
    var romanizedTransliterator: RomanizedNepaliTransliterator =
        RomanizedNepaliTransliterator(
            lexicon = nepaliLexicon,
            englishEngine = englishEngine,
            enhancementConfig = TransliterationEnhancementConfig.ARCHITECTURE_A,
        )
        private set

    @Volatile
    var nepaliPredictor: NepaliWordPredictor = NepaliWordPredictor(nepaliLexicon)
        private set

    @Volatile
    var nepaliAutocorrect: NepaliAutocorrectEngine = NepaliAutocorrectEngine(nepaliLexicon)
        private set

    val userOverlay: UserLexiconOverlay = UserLexiconOverlay()

    private var lastSyncedVersion: Long = -1L
    private var lastSyncedLocaleTag: String? = null
    private var lastSyncedPersonalWords: Set<String> = emptySet()
    private var lastSyncedShortcuts: Set<String> = emptySet()

    /**
     * Lazily loads the bundled `ne_NP` compact binary lexicon (`AKD1` v1, falling back to TSV)
     * and `en_US` TSV dictionary from APK assets on [Dispatchers.IO]. Falls back safely to the
     * built-in starter engines if an asset is missing or corrupt.
     */
    suspend fun ensureLoaded(context: Context) {
        if (assetsLoaded) return
        loadMutex.withLock {
            if (assetsLoaded) return
            withContext(Dispatchers.IO) {
                val appAssets = (context.applicationContext ?: context).assets
                val loadedNepali = loadNepaliFromAssets(appAssets)

                val loadedEnglish = runCatching {
                    val tsv = appAssets.readText(ENGLISH_DICT_ASSET)
                    EnglishWordEngine.fromTsv(tsv)
                }.getOrElse { EnglishWordEngine.builtIn() }

                nepaliLexicon = loadedNepali
                englishEngine = loadedEnglish
                romanizedTransliterator = RomanizedNepaliTransliterator(
                    lexicon = loadedNepali,
                    englishEngine = loadedEnglish,
                    enhancementConfig = TransliterationEnhancementConfig.ARCHITECTURE_A,
                )
                nepaliPredictor = NepaliWordPredictor(loadedNepali)
                nepaliAutocorrect = NepaliAutocorrectEngine(loadedNepali)
                assetsLoaded = true
            }
        }
    }

    private fun loadNepaliFromAssets(assets: android.content.res.AssetManager): NepaliCoreLexicon {
        val base = NepaliCoreLexicon.default()
        for (binaryAsset in listOf(NEPALI_LOCAL_BINARY_DICT_ASSET, NEPALI_BINARY_DICT_ASSET)) {
            val loaded = runCatching {
                val bytes = assets.open(binaryAsset).use { it.readBytes() }
                AksharDictionaryLoader.loadNepaliBinaryLexicon(
                    bytes = bytes,
                    base = base,
                    verifyChecksum = true,
                )
            }.getOrNull()
            if (loaded != null) {
                return loaded
            }
        }
        return runCatching {
            val tsv = assets.readText(NEPALI_DICT_ASSET)
            AksharDictionaryLoader.loadNepaliLexicon(tsv, base = base)
        }.getOrElse { base }
    }

    /**
     * Synchronizes entries from [DictionaryManager] into [userOverlay] whenever the personal
     * dictionary version or active [locale] changes, preserving runtime rejection learning and
     * blocked words.
     */
    fun syncedOverlay(locale: FlorisLocale): UserLexiconOverlay {
        val dictManager = DictionaryManager.defaultOrNull() ?: return userOverlay
        val version = dictManager.changeVersion.value
        val localeTag = locale.localeTag()
        if (version == lastSyncedVersion && localeTag == lastSyncedLocaleTag) {
            return userOverlay
        }
        synchronized(syncLock) {
            if (version == lastSyncedVersion && localeTag == lastSyncedLocaleTag) {
                return userOverlay
            }
            val entries = runCatching { dictManager.queryAllUserEntries(locale) }.getOrElse { emptyList() }
            val currentWords = HashSet<String>(entries.size)
            val currentShortcuts = HashSet<String>()

            for (entry in entries) {
                val word = entry.word.trim()
                if (word.isEmpty()) continue
                val scaledFreq = (entry.freq.coerceIn(FREQUENCY_MIN, FREQUENCY_MAX) * 1000.0 / FREQUENCY_MAX)
                    .roundToInt()
                    .coerceIn(1, 1000)
                val entryLocale = entry.locale?.takeIf { it.isNotBlank() } ?: locale.language.ifBlank { "ne" }
                userOverlay.addWord(word = word, frequency = scaledFreq, localeTag = entryLocale)
                currentWords.add(word)
                val shortcut = entry.shortcut?.trim()?.takeIf { it.isNotEmpty() }
                if (shortcut != null) {
                    userOverlay.addShortcut(shortcut = shortcut, expansion = word)
                    currentShortcuts.add(shortcut)
                }
            }

            // Remove entries deleted from the user dictionary since the previous sync
            for (staleWord in lastSyncedPersonalWords) {
                if (staleWord !in currentWords) {
                    userOverlay.removeWord(staleWord)
                }
            }
            for (staleShortcut in lastSyncedShortcuts) {
                if (staleShortcut !in currentShortcuts) {
                    userOverlay.removeShortcut(staleShortcut)
                }
            }

            lastSyncedPersonalWords = currentWords
            lastSyncedShortcuts = currentShortcuts
            lastSyncedVersion = version
            lastSyncedLocaleTag = localeTag
        }
        return userOverlay
    }

    fun recordRejection(rawTyped: String, rejectedText: String, isPrivateSession: Boolean): Boolean {
        if (isPrivateSession) return false
        return userOverlay.recordRejection(
            rawTyped = rawTyped,
            rejectedText = rejectedText,
            isPrivateSession = false,
        )
    }

    fun recordCommittedWord(word: String, isPrivateSession: Boolean) {
        if (isPrivateSession) return
        userOverlay.recordCommittedWord(
            word = word,
            isPrivateSession = false,
        )
    }

    fun recordCommittedBigram(previousWord: String, nextWord: String, isPrivateSession: Boolean) {
        if (isPrivateSession) return
        userOverlay.recordCommittedBigram(
            previousWord = previousWord,
            nextWord = nextWord,
            isPrivateSession = false,
        )
    }

    /**
     * Clears locally learned typing history (recency/usage counts, learned bigrams, and
     * autocorrect rejections) while keeping explicit personal dictionary words, text shortcuts,
     * and blocked words intact.
     */
    fun clearLearnedTypingData() {
        userOverlay.clearLearnedHistory()
    }

    fun blockSuggestion(word: String, isPrivateSession: Boolean = false): Boolean {
        if (isPrivateSession) return false
        val trimmed = word.trim()
        if (trimmed.isEmpty()) return false
        userOverlay.blockWord(trimmed)
        return true
    }
}
