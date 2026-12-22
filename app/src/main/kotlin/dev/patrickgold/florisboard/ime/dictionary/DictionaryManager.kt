/*
 * Copyright (C) 2021-2025 The FlorisBoard Contributors
 * Modified 2026 by The Akshar Contributors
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

package dev.patrickgold.florisboard.ime.dictionary

import android.content.Context
import androidx.core.os.UserManagerCompat
import androidx.room.Room
import dev.patrickgold.florisboard.app.FlorisPreferenceStore
import dev.patrickgold.florisboard.ime.nlp.SuggestionCandidate
import dev.patrickgold.florisboard.ime.nlp.WordSuggestionCandidate
import dev.patrickgold.florisboard.lib.FlorisLocale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.akshar.linguistics.PersonalizationNormalizer
import java.lang.ref.WeakReference

/**
 * TODO: document
 */
class DictionaryManager private constructor(context: Context) {
    private val applicationContext: WeakReference<Context> = WeakReference(context.applicationContext ?: context)
    private val prefs by FlorisPreferenceStore

    private var florisUserDictionaryDatabase: FlorisUserDictionaryDatabase? = null
    private var systemUserDictionaryDatabase: SystemUserDictionaryDatabase? = null

    private val _changeVersion = MutableStateFlow(0L)
    val changeVersion = _changeVersion.asStateFlow()

    companion object {
        @Volatile
        private var defaultInstance: DictionaryManager? = null

        fun init(applicationContext: Context): DictionaryManager {
            val instance = DictionaryManager(applicationContext)
            defaultInstance = instance
            return instance
        }

        fun defaultOrNull(): DictionaryManager? = defaultInstance

        fun default(): DictionaryManager {
            val instance = defaultInstance
            if (instance != null) {
                return instance
            } else {
                throw UninitializedPropertyAccessException(
                    "${DictionaryManager::class.simpleName} has not been initialized previously. Make sure to call init(applicationContext) before using default()."
                )
            }
        }

        /**
         * Returns `true` if a manual dictionary entry tagged with [entryLocale] belongs to a
         * locale Akshar hydrates into the shared overlay (Nepali, English, "All languages"
         * `null`/blank entries, or an active custom locale's language).
         */
        internal fun isSupportedUserEntryLocale(entryLocale: String?, activeLanguage: String? = null): Boolean {
            val trimmed = entryLocale?.trim()
            if (trimmed.isNullOrEmpty()) return true
            val baseLang = trimmed.substringBefore('_').substringBefore('-').lowercase()
            if (baseLang == "ne" || baseLang == "en") return true
            val activeBase = activeLanguage?.trim()?.lowercase()
            return !activeBase.isNullOrEmpty() && baseLang == activeBase
        }
    }

    fun notifyUserDictionaryChanged() {
        _changeVersion.value = _changeVersion.value + 1L
    }

    fun queryUserDictionary(word: String, locale: FlorisLocale): List<SuggestionCandidate> {
        loadUserDictionariesIfNecessary()
        val florisDao = florisUserDictionaryDao()
        val systemDao = systemUserDictionaryDao()
        if (florisDao == null && systemDao == null) {
            return emptyList()
        }
        val baseLang = locale.language.takeIf { it.isNotBlank() }
        val seen = linkedMapOf<String, WordSuggestionCandidate>()
        fun collect(entries: List<UserDictionaryEntry>?) {
            if (entries == null) return
            for (entry in entries) {
                val candidate = WordSuggestionCandidate(
                    text = entry.word,
                    confidence = (entry.freq.coerceIn(FREQUENCY_MIN, FREQUENCY_MAX) / 255.0),
                )
                val existing = seen[entry.word]
                if (existing == null || candidate.confidence > existing.confidence) {
                    seen[entry.word] = candidate
                }
            }
        }
        if (prefs.dictionary.enableFlorisUserDictionary.get()) {
            collect(runCatching { florisDao?.queryShortcutForLanguage(word, locale, baseLang) }.getOrNull())
            collect(runCatching { florisDao?.queryPrefix(word, locale, baseLang) }.getOrNull())
        }
        if (prefs.dictionary.enableSystemUserDictionary.get()) {
            collect(runCatching { systemDao?.queryShortcutForLanguage(word, locale, baseLang) }.getOrNull())
            collect(runCatching { systemDao?.queryPrefix(word, locale, baseLang) }.getOrNull())
        }
        return seen.values.sortedByDescending { it.confidence }
    }

    /**
     * Loads all personal dictionary entries matching [locale], its base language, or
     * "All languages" (`locale == null`). Safe to call from Direct Boot or restricted contexts.
     */
    fun queryAllUserEntries(locale: FlorisLocale): List<UserDictionaryEntry> {
        loadUserDictionariesIfNecessary()
        val florisDao = florisUserDictionaryDao()
        val systemDao = systemUserDictionaryDao()
        if (florisDao == null && systemDao == null) {
            return emptyList()
        }
        val baseLang = locale.language.takeIf { it.isNotBlank() }
        val dedup = linkedMapOf<Pair<String, String?>, UserDictionaryEntry>()
        fun collect(entries: List<UserDictionaryEntry>?) {
            if (entries == null) return
            for (entry in entries) {
                val key = entry.word to entry.shortcut
                val existing = dedup[key]
                if (existing == null || entry.freq > existing.freq) {
                    dedup[key] = entry
                }
            }
        }
        if (prefs.dictionary.enableFlorisUserDictionary.get()) {
            collect(runCatching { florisDao?.queryAllForLanguage(locale, baseLang) }.getOrNull())
        }
        if (prefs.dictionary.enableSystemUserDictionary.get()) {
            collect(runCatching { systemDao?.queryAllForLanguage(locale, baseLang) }.getOrNull())
        }
        return dedup.values.toList()
    }

    /**
     * Loads manual personal dictionary entries across all locales used by Akshar (Nepali, English,
     * and "All languages" `locale == null` entries, plus [activeLocale] if another locale is
     * active), preserving each entry's own locale tag so subtype switches never evict another
     * language's personal words.
     */
    fun queryAllSupportedUserEntries(activeLocale: FlorisLocale? = null): List<UserDictionaryEntry> {
        loadUserDictionariesIfNecessary()
        val florisDao = florisUserDictionaryDao()
        val systemDao = systemUserDictionaryDao()
        if (florisDao == null && systemDao == null) {
            return emptyList()
        }
        val activeLang = activeLocale?.language?.takeIf { it.isNotBlank() }
        val dedup = linkedMapOf<Pair<String, String?>, UserDictionaryEntry>()
        fun collect(entries: List<UserDictionaryEntry>?) {
            if (entries == null) return
            for (entry in entries) {
                if (!isSupportedUserEntryLocale(entry.locale, activeLang)) continue
                val wordKey = PersonalizationNormalizer.lookupKey(entry.word)
                if (wordKey.isEmpty()) continue
                val shortcutKey = entry.shortcut?.trim()?.takeIf { it.isNotEmpty() }
                    ?.let { PersonalizationNormalizer.lookupKey(it) }
                val key = wordKey to shortcutKey
                val existing = dedup[key]
                val preferNew = existing == null ||
                    entry.freq > existing.freq ||
                    (entry.freq == existing.freq && existing.locale.isNullOrBlank() && !entry.locale.isNullOrBlank())
                if (preferNew) {
                    dedup[key] = entry
                }
            }
        }
        if (prefs.dictionary.enableFlorisUserDictionary.get()) {
            collect(runCatching { florisDao?.queryAll() }.getOrNull())
        }
        if (prefs.dictionary.enableSystemUserDictionary.get()) {
            collect(runCatching { systemDao?.queryAll() }.getOrNull())
        }
        return dedup.values.toList()
    }

    /**
     * Inserts or boosts a word in Akshar's local Room personal dictionary.
     * Callers must never invoke this during incognito / private sessions.
     */
    fun addOrBoostUserWord(
        word: String,
        locale: FlorisLocale?,
        freq: Int = FREQUENCY_MAX,
        shortcut: String? = null,
    ): Boolean {
        val trimmed = word.trim()
        if (trimmed.isEmpty()) return false
        loadUserDictionariesIfNecessary()
        val dao = florisUserDictionaryDao() ?: return false
        val clampedFreq = freq.coerceIn(FREQUENCY_MIN, FREQUENCY_MAX)
        return runCatching {
            val existing = dao.queryExact(trimmed, locale)
            if (existing.isNotEmpty()) {
                val current = existing.first()
                dao.update(
                    current.copy(
                        freq = maxOf(current.freq, clampedFreq),
                        shortcut = shortcut ?: current.shortcut,
                    )
                )
            } else {
                dao.insert(
                    UserDictionaryEntry(
                        id = 0,
                        word = trimmed,
                        freq = clampedFreq,
                        locale = locale?.localeTag(),
                        shortcut = shortcut?.trim()?.takeIf { it.isNotEmpty() },
                    )
                )
            }
            notifyUserDictionaryChanged()
            true
        }.getOrDefault(false)
    }

    fun spell(word: String, locale: FlorisLocale): Boolean {
        loadUserDictionariesIfNecessary()
        val florisDao = florisUserDictionaryDao()
        val systemDao = systemUserDictionaryDao()
        if (florisDao == null && systemDao == null) {
            return false
        }
        val baseLang = locale.language.takeIf { it.isNotBlank() }
        var ret = false
        if (prefs.dictionary.enableFlorisUserDictionary.get()) {
            ret = ret || runCatching { florisDao?.queryExactFuzzyLocale(word, locale)?.isNotEmpty() }.getOrNull() ?: false
            ret = ret || runCatching { florisDao?.queryShortcutForLanguage(word, locale, baseLang)?.isNotEmpty() }.getOrNull() ?: false
        }
        if (prefs.dictionary.enableSystemUserDictionary.get()) {
            ret = ret || runCatching { systemDao?.queryExactFuzzyLocale(word, locale)?.isNotEmpty() }.getOrNull() ?: false
            ret = ret || runCatching { systemDao?.queryShortcutForLanguage(word, locale, baseLang)?.isNotEmpty() }.getOrNull() ?: false
        }
        return ret
    }

    @Synchronized
    fun florisUserDictionaryDao(): UserDictionaryDao? {
        return if (prefs.dictionary.enableFlorisUserDictionary.get()) {
            florisUserDictionaryDatabase?.userDictionaryDao()
        } else {
            null
        }
    }

    @Synchronized
    fun florisUserDictionaryDatabase(): FlorisUserDictionaryDatabase? {
        return if (prefs.dictionary.enableFlorisUserDictionary.get()) {
            florisUserDictionaryDatabase
        } else {
            null
        }
    }

    @Synchronized
    fun systemUserDictionaryDao(): UserDictionaryDao? {
        return if (prefs.dictionary.enableSystemUserDictionary.get()) {
            systemUserDictionaryDatabase?.userDictionaryDao()
        } else {
            null
        }
    }

    @Synchronized
    fun systemUserDictionaryDatabase(): SystemUserDictionaryDatabase? {
        return if (prefs.dictionary.enableSystemUserDictionary.get()) {
            systemUserDictionaryDatabase
        } else {
            null
        }
    }

    @Synchronized
    fun loadUserDictionariesIfNecessary() {
        val context = applicationContext.get() ?: return
        if (!UserManagerCompat.isUserUnlocked(context)) return

        if (florisUserDictionaryDatabase == null && prefs.dictionary.enableFlorisUserDictionary.get()) {
            runCatching {
                florisUserDictionaryDatabase = Room.databaseBuilder(
                    context,
                    FlorisUserDictionaryDatabase::class.java,
                    FlorisUserDictionaryDatabase.DB_FILE_NAME
                ).allowMainThreadQueries().build()
            }
        }
        if (systemUserDictionaryDatabase == null && prefs.dictionary.enableSystemUserDictionary.get()) {
            runCatching {
                systemUserDictionaryDatabase = SystemUserDictionaryDatabase(context)
            }
        }
    }

    @Synchronized
    fun unloadUserDictionariesIfNecessary() {
        if (florisUserDictionaryDatabase != null) {
            florisUserDictionaryDatabase?.close()
            florisUserDictionaryDatabase = null
        }
        if (systemUserDictionaryDatabase != null) {
            systemUserDictionaryDatabase = null
        }
    }
}
