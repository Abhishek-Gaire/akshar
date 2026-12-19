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

package dev.patrickgold.florisboard.ime.utilities

import dev.patrickgold.florisboard.BuildConfig
import java.text.Normalizer

/**
 * Translation direction for [AksharTranslationEngine].
 */
enum class TranslationDirection(val sourceLang: String, val targetLang: String) {
    AUTO("auto", "auto"),
    NEPALI_TO_ENGLISH("ne", "en"),
    ENGLISH_TO_NEPALI("en", "ne"),
}

/**
 * Classification of how a [TranslationResult] was produced or blocked.
 */
enum class TranslationMatchType {
    EXACT_PHRASE,
    PARTIAL_PHRASE,
    WORD_BY_WORD,
    NOT_FOUND,
    BLOCKED_PRIVACY,
}

/**
 * Explicit tap-to-translate request passed to an [AksharTranslationProvider].
 */
data class TranslationRequest(
    val text: String,
    val direction: TranslationDirection = TranslationDirection.AUTO,
    val isSensitiveField: Boolean = false,
    val isIncognitoSession: Boolean = false,
)

/**
 * Structured output returned by [AksharTranslationProvider.translate].
 */
data class TranslationResult(
    val sourceText: String,
    val translatedText: String,
    val detectedDirection: TranslationDirection,
    val providerId: String,
    val providerDisplayName: String,
    val isOffline: Boolean,
    val matchType: TranslationMatchType,
    val alternatives: List<String> = emptyList(),
)

/**
 * A single bilingual phrase or vocabulary entry in [OfflineNepaliPhraseTranslator].
 */
data class CuratedPhraseEntry(
    val nepali: String,
    val english: String,
    val romanizedAliases: List<String> = emptyList(),
    val englishAliases: List<String> = emptyList(),
    val category: String = "everyday",
)

/**
 * Pluggable translation backend interface.
 *
 * Implementations MUST only be invoked on explicit user tap (never automatically per keystroke).
 * In Akshar Strict Offline Edition (`BuildConfig.IS_OFFLINE_EDITION == true`), only providers with
 * [isOfflineOnly] = `true` are permitted to register.
 */
interface AksharTranslationProvider {
    val providerId: String
    val displayName: String
    val isOfflineOnly: Boolean
    fun supports(direction: TranslationDirection): Boolean
    fun translate(request: TranslationRequest): TranslationResult
}

/**
 * 100% offline built-in curated Nepali <-> English everyday phrase and vocabulary translator.
 *
 * Works identically in both Strict Offline and Full editions with zero network requests and
 * zero extra permissions. Supports Devanagari Nepali -> English, Romanized Nepali -> English,
 * and English -> Devanagari Nepali lookups with exact, partial, and word-by-word glossary fallback.
 */
class OfflineNepaliPhraseTranslator(
    val entries: List<CuratedPhraseEntry> = BUILT_IN_PHRASES,
) : AksharTranslationProvider {

    override val providerId: String = PROVIDER_ID
    override val displayName: String = "Akshar Offline Phrasebook"
    override val isOfflineOnly: Boolean = true

    private val neToEn = LinkedHashMap<String, MutableList<CuratedPhraseEntry>>()
    private val enToNe = LinkedHashMap<String, MutableList<CuratedPhraseEntry>>()
    private val romanToEn = LinkedHashMap<String, MutableList<CuratedPhraseEntry>>()

    init {
        for (entry in entries) {
            neToEn.getOrPut(normalizeKey(entry.nepali)) { mutableListOf() }.add(entry)
            enToNe.getOrPut(normalizeKey(entry.english)) { mutableListOf() }.add(entry)
            for (alias in entry.englishAliases) {
                val key = normalizeKey(alias)
                if (key.isNotEmpty()) {
                    enToNe.getOrPut(key) { mutableListOf() }.add(entry)
                }
            }
            for (roman in entry.romanizedAliases) {
                val key = normalizeKey(roman)
                if (key.isNotEmpty()) {
                    romanToEn.getOrPut(key) { mutableListOf() }.add(entry)
                }
            }
        }
    }

    override fun supports(direction: TranslationDirection): Boolean = true

    override fun translate(request: TranslationRequest): TranslationResult {
        if (request.isSensitiveField || request.isIncognitoSession) {
            return blockedResult(request.direction, providerId, displayName, isOffline = true)
        }
        val raw = request.text.trim()
        if (raw.isEmpty()) {
            return notFoundResult("", request.direction)
        }

        val normalized = normalizeKey(raw)
        val hasDevanagari = raw.any { it in '\u0900'..'\u097F' }
        val resolvedDirection = when (request.direction) {
            TranslationDirection.NEPALI_TO_ENGLISH -> TranslationDirection.NEPALI_TO_ENGLISH
            TranslationDirection.ENGLISH_TO_NEPALI -> TranslationDirection.ENGLISH_TO_NEPALI
            TranslationDirection.AUTO -> when {
                hasDevanagari -> TranslationDirection.NEPALI_TO_ENGLISH
                romanToEn.containsKey(normalized) && !enToNe.containsKey(normalized) ->
                    TranslationDirection.NEPALI_TO_ENGLISH
                else -> TranslationDirection.ENGLISH_TO_NEPALI
            }
        }

        return when (resolvedDirection) {
            TranslationDirection.NEPALI_TO_ENGLISH -> translateNepaliToEnglish(raw, normalized, hasDevanagari)
            TranslationDirection.ENGLISH_TO_NEPALI -> translateEnglishToNepali(raw, normalized)
            TranslationDirection.AUTO -> translateEnglishToNepali(raw, normalized)
        }
    }

    private fun translateNepaliToEnglish(
        raw: String,
        normalized: String,
        hasDevanagari: Boolean,
    ): TranslationResult {
        // 1. Exact Devanagari or Romanized Nepali phrase match
        val exactMatches = if (hasDevanagari) {
            neToEn[normalized]
        } else {
            romanToEn[normalized] ?: neToEn[normalized]
        }
        if (!exactMatches.isNullOrEmpty()) {
            val primary = exactMatches.first().english
            val alts = exactMatches.drop(1).map { it.english }.distinct().filter { it != primary }
            return TranslationResult(
                sourceText = raw,
                translatedText = primary,
                detectedDirection = TranslationDirection.NEPALI_TO_ENGLISH,
                providerId = providerId,
                providerDisplayName = displayName,
                isOffline = true,
                matchType = TranslationMatchType.EXACT_PHRASE,
                alternatives = alts,
            )
        }

        // 2. Word-by-word glossary translation for multi-word Nepali inputs
        val tokens = normalized.split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
        if (tokens.size >= 2) {
            val mapped = ArrayList<String>(tokens.size)
            var hits = 0
            for (tok in tokens) {
                val lookup = (if (hasDevanagari) neToEn[tok] else romanToEn[tok])?.firstOrNull()?.english
                if (lookup != null) {
                    mapped.add(lookup)
                    hits++
                } else {
                    mapped.add(tok)
                }
            }
            if (hits > 0 && hits * 2 >= tokens.size) {
                return TranslationResult(
                    sourceText = raw,
                    translatedText = mapped.joinToString(" "),
                    detectedDirection = TranslationDirection.NEPALI_TO_ENGLISH,
                    providerId = providerId,
                    providerDisplayName = displayName,
                    isOffline = true,
                    matchType = TranslationMatchType.WORD_BY_WORD,
                )
            }
        }

        // 3. Partial phrase prefix/contains fallback
        if (normalized.length >= 2) {
            val sourceMap = if (hasDevanagari) neToEn else romanToEn
            val partial = sourceMap.entries
                .asSequence()
                .filter { (key, _) -> key.startsWith(normalized) || key.contains(normalized) }
                .flatMap { it.value.asSequence() }
                .distinctBy { it.english }
                .take(4)
                .toList()
            if (partial.isNotEmpty()) {
                val primary = partial.first().english
                val alts = partial.drop(1).map { "${it.nepali} = ${it.english}" }
                return TranslationResult(
                    sourceText = raw,
                    translatedText = primary,
                    detectedDirection = TranslationDirection.NEPALI_TO_ENGLISH,
                    providerId = providerId,
                    providerDisplayName = displayName,
                    isOffline = true,
                    matchType = TranslationMatchType.PARTIAL_PHRASE,
                    alternatives = alts,
                )
            }
        }

        return notFoundResult(raw, TranslationDirection.NEPALI_TO_ENGLISH)
    }

    private fun translateEnglishToNepali(raw: String, normalized: String): TranslationResult {
        // 1. Exact English phrase/word match
        val exactMatches = enToNe[normalized]
        if (!exactMatches.isNullOrEmpty()) {
            val primary = exactMatches.first().nepali
            val alts = exactMatches.drop(1).map { it.nepali }.distinct().filter { it != primary }
            return TranslationResult(
                sourceText = raw,
                translatedText = primary,
                detectedDirection = TranslationDirection.ENGLISH_TO_NEPALI,
                providerId = providerId,
                providerDisplayName = displayName,
                isOffline = true,
                matchType = TranslationMatchType.EXACT_PHRASE,
                alternatives = alts,
            )
        }

        // 2. Word-by-word glossary translation for multi-word English inputs
        val tokens = normalized.split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
        if (tokens.size >= 2) {
            val mapped = ArrayList<String>(tokens.size)
            var hits = 0
            for (tok in tokens) {
                val lookup = enToNe[tok]?.firstOrNull()?.nepali
                if (lookup != null) {
                    mapped.add(lookup)
                    hits++
                } else {
                    mapped.add(tok)
                }
            }
            if (hits > 0 && hits * 2 >= tokens.size) {
                return TranslationResult(
                    sourceText = raw,
                    translatedText = mapped.joinToString(" "),
                    detectedDirection = TranslationDirection.ENGLISH_TO_NEPALI,
                    providerId = providerId,
                    providerDisplayName = displayName,
                    isOffline = true,
                    matchType = TranslationMatchType.WORD_BY_WORD,
                )
            }
        }

        // 3. Partial phrase prefix/contains fallback
        if (normalized.length >= 2) {
            val partial = enToNe.entries
                .asSequence()
                .filter { (key, _) -> key.startsWith(normalized) || key.contains(normalized) }
                .flatMap { it.value.asSequence() }
                .distinctBy { it.nepali }
                .take(4)
                .toList()
            if (partial.isNotEmpty()) {
                val primary = partial.first().nepali
                val alts = partial.drop(1).map { "${it.english} = ${it.nepali}" }
                return TranslationResult(
                    sourceText = raw,
                    translatedText = primary,
                    detectedDirection = TranslationDirection.ENGLISH_TO_NEPALI,
                    providerId = providerId,
                    providerDisplayName = displayName,
                    isOffline = true,
                    matchType = TranslationMatchType.PARTIAL_PHRASE,
                    alternatives = alts,
                )
            }
        }

        return notFoundResult(raw, TranslationDirection.ENGLISH_TO_NEPALI)
    }

    private fun notFoundResult(raw: String, direction: TranslationDirection): TranslationResult {
        return TranslationResult(
            sourceText = raw,
            translatedText = "",
            detectedDirection = direction,
            providerId = providerId,
            providerDisplayName = displayName,
            isOffline = true,
            matchType = TranslationMatchType.NOT_FOUND,
        )
    }

    companion object {
        const val PROVIDER_ID = "org.akshar.translation.offline.phrasebook"
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val EDGE_PUNCTUATION_REGEX = Regex("^[\\s.,!?;:\"'()।॥-]+|[\\s.,!?;:\"'()।॥-]+$")

        fun normalizeKey(text: String): String {
            val nfc = Normalizer.normalize(text.trim(), Normalizer.Form.NFC)
            val stripped = EDGE_PUNCTUATION_REGEX.replace(nfc, "")
            return WHITESPACE_REGEX.replace(stripped, " ").lowercase()
        }

        fun blockedResult(
            direction: TranslationDirection,
            providerId: String,
            providerDisplayName: String,
            isOffline: Boolean,
        ): TranslationResult {
            return TranslationResult(
                sourceText = "",
                translatedText = "",
                detectedDirection = direction,
                providerId = providerId,
                providerDisplayName = providerDisplayName,
                isOffline = isOffline,
                matchType = TranslationMatchType.BLOCKED_PRIVACY,
            )
        }

        /**
         * Curated 100% offline Nepali <-> English everyday phrasebook (140+ phrases & core words).
         */
        val BUILT_IN_PHRASES: List<CuratedPhraseEntry> = listOf(
            // Greetings & Politeness
            CuratedPhraseEntry("नमस्ते", "Hello", listOf("namaste", "namaskar"), listOf("hi", "greetings", "hello there"), "greetings"),
            CuratedPhraseEntry("शुभ बिहानी", "Good morning", listOf("subha bihani", "shubha bihani"), listOf("morning"), "greetings"),
            CuratedPhraseEntry("शुभ दिन", "Good day", listOf("subha din"), listOf("have a good day", "good afternoon"), "greetings"),
            CuratedPhraseEntry("शुभ सन्ध्या", "Good evening", listOf("subha sandhya"), emptyList(), "greetings"),
            CuratedPhraseEntry("शुभ रात्रि", "Good night", listOf("subha ratri", "shubha ratri"), listOf("goodnight"), "greetings"),
            CuratedPhraseEntry("धन्यवाद", "Thank you", listOf("dhanyabad", "dhanyawad"), listOf("thanks", "thank u"), "greetings"),
            CuratedPhraseEntry("धेरै धन्यवाद", "Thank you very much", listOf("dherai dhanyabad", "dherai dhanyawad"), listOf("thanks a lot", "many thanks"), "greetings"),
            CuratedPhraseEntry("स्वागत छ", "Welcome", listOf("swagat cha", "swagat chha"), listOf("you are welcome", "you're welcome"), "greetings"),
            CuratedPhraseEntry("माफ गर्नुहोस्", "Sorry", listOf("maaf garnuhos", "maf garnuhos"), listOf("excuse me", "i am sorry", "apologies", "pardon"), "greetings"),
            CuratedPhraseEntry("कृपया", "Please", listOf("kripaya"), emptyList(), "greetings"),
            CuratedPhraseEntry("शुभकामना", "Best wishes", listOf("subhakamana", "shubhakamana"), listOf("good luck", "all the best", "wishes"), "greetings"),
            CuratedPhraseEntry("बधाई छ", "Congratulations", listOf("badhai cha", "badhai chha"), listOf("congrats"), "greetings"),
            CuratedPhraseEntry("जन्मदिनको शुभकामना", "Happy birthday", listOf("janmadin ko subhakamana", "janmadinko shubhakamana"), listOf("happy bday"), "greetings"),
            CuratedPhraseEntry("नयाँ वर्षको शुभकामना", "Happy New Year", listOf("naya barsha ko subhakamana"), emptyList(), "greetings"),
            CuratedPhraseEntry("दशैंको शुभकामना", "Happy Dashain", listOf("dashain ko subhakamana"), emptyList(), "greetings"),
            CuratedPhraseEntry("तिहारको शुभकामना", "Happy Tihar", listOf("tihar ko subhakamana"), listOf("happy diwali"), "greetings"),
            CuratedPhraseEntry("फेरि भेटौंला", "See you again", listOf("feri bhetaula", "pheri bhetaula"), listOf("see you later", "goodbye", "bye"), "greetings"),
            CuratedPhraseEntry("शुभ यात्रा", "Safe journey", listOf("subha yatra"), listOf("have a safe trip", "safe travels"), "greetings"),
            CuratedPhraseEntry("तपाईंलाई कस्तो छ", "How are you", listOf("tapailai kasto cha", "kasto cha"), listOf("how are you doing"), "greetings"),
            CuratedPhraseEntry("के छ खबर", "What's up", listOf("ke cha khabar", "k cha khabar"), listOf("how is it going", "any news"), "greetings"),
            CuratedPhraseEntry("सञ्चै छु", "I am fine", listOf("sanchai chu", "sanchai chhu"), listOf("i'm fine", "doing well", "all good"), "greetings"),

            // Daily Conversation & Messaging
            CuratedPhraseEntry("मेरो नाम", "My name", listOf("mero naam", "mero nam"), listOf("my name is"), "conversation"),
            CuratedPhraseEntry("तपाईंको नाम के हो", "What is your name", listOf("tapaiko naam ke ho"), emptyList(), "conversation"),
            CuratedPhraseEntry("हो", "Yes", listOf("ho"), listOf("yeah", "yep"), "conversation"),
            CuratedPhraseEntry("होइन", "No", listOf("hoina"), listOf("nope", "not"), "conversation"),
            CuratedPhraseEntry("ठीक छ", "Okay", listOf("thik cha", "thik chha"), listOf("ok", "alright", "all right", "fine"), "conversation"),
            CuratedPhraseEntry("राम्रो छ", "It is good", listOf("ramro cha", "ramro chha"), listOf("very good", "nice", "looks good"), "conversation"),
            CuratedPhraseEntry("एकछिन पर्खनुहोस्", "Please wait a moment", listOf("ekchin parkhanuhos"), listOf("wait a minute", "please wait", "hold on"), "conversation"),
            CuratedPhraseEntry("अहिले आउँछु", "I am coming now", listOf("ahile aauchu"), listOf("on my way", "coming now", "i am coming"), "conversation"),
            CuratedPhraseEntry("बाटोमा छु", "I am on the way", listOf("batoma chu"), listOf("on the way"), "conversation"),
            CuratedPhraseEntry("घरमा छु", "I am at home", listOf("gharma chu"), listOf("at home"), "conversation"),
            CuratedPhraseEntry("अफिसमा छु", "I am at the office", listOf("officema chu"), listOf("at office", "at work"), "conversation"),
            CuratedPhraseEntry("व्यस्त छु", "I am busy", listOf("byasta chu"), listOf("busy right now", "busy"), "conversation"),
            CuratedPhraseEntry("अलि ढिला हुन्छ", "It will be a bit late", listOf("ali dhila huncha"), listOf("running late", "i will be late"), "conversation"),
            CuratedPhraseEntry("समयमै आउनुहोस्", "Please come on time", listOf("samayamai aaunuhos"), listOf("come on time"), "conversation"),
            CuratedPhraseEntry("मलाई मद्दत चाहिन्छ", "I need help", listOf("malai maddat chahincha"), listOf("please help me", "help me", "need help"), "conversation"),
            CuratedPhraseEntry("के भयो", "What happened", listOf("ke bhayo", "k bhayo"), listOf("what's wrong"), "conversation"),
            CuratedPhraseEntry("थाहा छैन", "I don't know", listOf("thaha chaina", "thaha chhaina"), listOf("do not know", "no idea"), "conversation"),
            CuratedPhraseEntry("बुझें", "I understood", listOf("bujhe", "bujhen"), listOf("got it", "understood", "i understand"), "conversation"),
            CuratedPhraseEntry("बुझिनँ", "I didn't understand", listOf("bujhina"), listOf("do not understand", "did not understand"), "conversation"),
            CuratedPhraseEntry("कति बज्यो", "What time is it", listOf("kati bajyo"), listOf("what is the time"), "conversation"),
            CuratedPhraseEntry("कहाँ हुनुहुन्छ", "Where are you", listOf("kaha hunuhuncha", "kaha hunuhunchha"), emptyList(), "conversation"),
            CuratedPhraseEntry("मलाई फोन गर्नुहोस्", "Please call me", listOf("malai phone garnuhos"), listOf("call me"), "conversation"),
            CuratedPhraseEntry("पछि फोन गर्छु", "I will call later", listOf("pachi phone garchu"), listOf("call you later", "will call back"), "conversation"),
            CuratedPhraseEntry("सन्देश पठाउनुहोस्", "Send a message", listOf("sandesh pathaunuhos"), listOf("text me", "message me"), "conversation"),
            CuratedPhraseEntry("कुनै समस्या छैन", "No problem", listOf("kunai samasya chaina"), listOf("no worries", "never mind"), "conversation"),
            CuratedPhraseEntry("ध्यान दिनुहोस्", "Take care", listOf("dhyan dinuhos"), listOf("be careful", "pay attention"), "conversation"),
            CuratedPhraseEntry("म तिमीलाई माया गर्छु", "I love you", listOf("ma timilai maya garchu"), emptyList(), "conversation"),

            // Food, Shopping & Travel
            CuratedPhraseEntry("खाना खानुभयो", "Have you eaten", listOf("khana khanubhayo"), listOf("did you eat"), "food"),
            CuratedPhraseEntry("खाना", "Food", listOf("khana"), listOf("meal", "dinner", "lunch"), "food"),
            CuratedPhraseEntry("पानी", "Water", listOf("pani", "paani"), listOf("drinking water"), "food"),
            CuratedPhraseEntry("चिया", "Tea", listOf("chiya", "cha"), emptyList(), "food"),
            CuratedPhraseEntry("कफी", "Coffee", listOf("kafi"), emptyList(), "food"),
            CuratedPhraseEntry("दूध", "Milk", listOf("dudh", "doodh"), emptyList(), "food"),
            CuratedPhraseEntry("दाल भात", "Dal bhat", listOf("dal bhat", "dalbhat"), listOf("rice and lentils"), "food"),
            CuratedPhraseEntry("म:म", "Momo", listOf("momo"), listOf("dumpling", "dumplings"), "food"),
            CuratedPhraseEntry("मिठो छ", "It is delicious", listOf("mitho cha", "mitho chha"), listOf("delicious", "tasty", "yummy"), "food"),
            CuratedPhraseEntry("मलाई भोक लाग्यो", "I am hungry", listOf("malai bhok lagyo"), listOf("hungry"), "food"),
            CuratedPhraseEntry("मलाई तिर्खा लाग्यो", "I am thirsty", listOf("malai tirkha lagyo"), listOf("thirsty"), "food"),
            CuratedPhraseEntry("यसको मूल्य कति हो", "How much does this cost", listOf("yasko mulya kati ho", "kati parcha"), listOf("how much", "what is the price"), "shopping"),
            CuratedPhraseEntry("बिल दिनुहोस्", "Please give the bill", listOf("bill dinuhos"), listOf("the bill please", "check please"), "shopping"),
            CuratedPhraseEntry("पैसा", "Money", listOf("paisa"), listOf("cash"), "shopping"),
            CuratedPhraseEntry("बजार", "Market", listOf("bajar", "bazaar"), listOf("shop", "store"), "shopping"),
            CuratedPhraseEntry("बसपार्क कहाँ छ", "Where is the bus park", listOf("buspark kaha cha"), listOf("where is the bus station"), "travel"),
            CuratedPhraseEntry("विमानस्थल", "Airport", listOf("bimansthal"), emptyList(), "travel"),
            CuratedPhraseEntry("अस्पताल", "Hospital", listOf("aspatal"), listOf("clinic"), "travel"),
            CuratedPhraseEntry("बैंक", "Bank", listOf("bank"), emptyList(), "travel"),
            CuratedPhraseEntry("औषधि पसल", "Pharmacy", listOf("aushadhi pasal"), listOf("medical shop", "chemist"), "travel"),
            CuratedPhraseEntry("होटल", "Hotel", listOf("hotel"), emptyList(), "travel"),
            CuratedPhraseEntry("बाटो", "Road", listOf("bato"), listOf("way", "street", "path"), "travel"),
            CuratedPhraseEntry("दायाँ", "Right", listOf("daya", "dayan"), listOf("turn right"), "travel"),
            CuratedPhraseEntry("बायाँ", "Left", listOf("baya", "bayan"), listOf("turn left"), "travel"),
            CuratedPhraseEntry("सिधा", "Straight", listOf("sidha"), listOf("go straight"), "travel"),
            CuratedPhraseEntry("नजिक", "Near", listOf("najik"), listOf("close", "nearby"), "travel"),
            CuratedPhraseEntry("टाढा", "Far", listOf("tadha"), listOf("far away"), "travel"),
            CuratedPhraseEntry("टिकट", "Ticket", listOf("ticket"), emptyList(), "travel"),

            // Family, People, Work & School
            CuratedPhraseEntry("परिवार", "Family", listOf("pariwar"), emptyList(), "people"),
            CuratedPhraseEntry("साथी", "Friend", listOf("sathi"), listOf("buddy"), "people"),
            CuratedPhraseEntry("आमा", "Mother", listOf("aama", "ama"), listOf("mom", "mum"), "people"),
            CuratedPhraseEntry("बुबा", "Father", listOf("buba", "buwa"), listOf("dad"), "people"),
            CuratedPhraseEntry("दाइ", "Older brother", listOf("dai"), listOf("elder brother"), "people"),
            CuratedPhraseEntry("दिदी", "Older sister", listOf("didi"), listOf("elder sister"), "people"),
            CuratedPhraseEntry("भाइ", "Younger brother", listOf("bhai"), listOf("brother"), "people"),
            CuratedPhraseEntry("बहिनी", "Younger sister", listOf("bahini"), listOf("sister"), "people"),
            CuratedPhraseEntry("शिक्षक", "Teacher", listOf("shikshak"), emptyList(), "work"),
            CuratedPhraseEntry("विद्यार्थी", "Student", listOf("bidyarthi"), emptyList(), "work"),
            CuratedPhraseEntry("डाक्टर", "Doctor", listOf("daktar"), emptyList(), "work"),
            CuratedPhraseEntry("कार्यालय", "Office", listOf("karyalaya"), emptyList(), "work"),
            CuratedPhraseEntry("बैठक", "Meeting", listOf("baithak"), emptyList(), "work"),
            CuratedPhraseEntry("विद्यालय", "School", listOf("bidyalaya"), emptyList(), "work"),
            CuratedPhraseEntry("विश्वविद्यालय", "University", listOf("bishwabidyalaya"), listOf("college"), "work"),
            CuratedPhraseEntry("काम", "Work", listOf("kaam", "kam"), listOf("job", "task"), "work"),
            CuratedPhraseEntry("बिदा", "Holiday", listOf("bida"), listOf("leave", "vacation", "day off"), "work"),
            CuratedPhraseEntry("कागजात", "Document", listOf("kagajat"), listOf("paperwork", "file"), "work"),
            CuratedPhraseEntry("ठेगाना", "Address", listOf("thegana"), listOf("location"), "work"),
            CuratedPhraseEntry("फोन नम्बर", "Phone number", listOf("phone number"), listOf("contact number"), "work"),
            CuratedPhraseEntry("सम्पर्क", "Contact", listOf("samparka"), emptyList(), "work"),
            CuratedPhraseEntry("हस्ताक्षर", "Signature", listOf("hastakshar"), emptyList(), "work"),
            CuratedPhraseEntry("रसिद", "Receipt", listOf("rasid"), listOf("invoice"), "work"),
            CuratedPhraseEntry("किताब", "Book", listOf("kitab", "pustak"), emptyList(), "work"),
            CuratedPhraseEntry("परीक्षा", "Exam", listOf("pariksha"), listOf("test"), "work"),
            CuratedPhraseEntry("औषधि", "Medicine", listOf("aushadhi"), listOf("medication"), "health"),
            CuratedPhraseEntry("म बिरामी छु", "I am sick", listOf("ma birami chu"), listOf("not feeling well", "i am ill"), "health"),
            CuratedPhraseEntry("आकस्मिक", "Emergency", listOf("aakasmik"), listOf("urgent"), "health"),

            // Time, Weather, Adjectives & Places
            CuratedPhraseEntry("आज", "Today", listOf("aaja", "aja"), emptyList(), "time"),
            CuratedPhraseEntry("भोलि", "Tomorrow", listOf("bholi"), emptyList(), "time"),
            CuratedPhraseEntry("हिजो", "Yesterday", listOf("hijo"), emptyList(), "time"),
            CuratedPhraseEntry("अहिले", "Now", listOf("ahile"), listOf("right now"), "time"),
            CuratedPhraseEntry("पछि", "Later", listOf("pachi", "pachhi"), listOf("afterwards"), "time"),
            CuratedPhraseEntry("बिहान", "Morning", listOf("bihan", "bihana"), emptyList(), "time"),
            CuratedPhraseEntry("दिउँसो", "Afternoon", listOf("diuso"), emptyList(), "time"),
            CuratedPhraseEntry("बेलुका", "Evening", listOf("beluka"), emptyList(), "time"),
            CuratedPhraseEntry("राति", "Night", listOf("rati", "raati"), emptyList(), "time"),
            CuratedPhraseEntry("समय", "Time", listOf("samaya"), emptyList(), "time"),
            CuratedPhraseEntry("मिति", "Date", listOf("miti"), emptyList(), "time"),
            CuratedPhraseEntry("घाम", "Sun", listOf("gham"), listOf("sunshine", "sunny"), "weather"),
            CuratedPhraseEntry("पानी पर्दैछ", "It is raining", listOf("pani pardaicha"), listOf("raining", "rain"), "weather"),
            CuratedPhraseEntry("जाडो", "Cold", listOf("jado", "chiso"), listOf("winter"), "weather"),
            CuratedPhraseEntry("गर्मी", "Hot", listOf("garmi", "tato"), listOf("summer", "warm"), "weather"),
            CuratedPhraseEntry("मौसम", "Weather", listOf("mausam"), emptyList(), "weather"),
            CuratedPhraseEntry("राम्रो", "Good", listOf("ramro"), listOf("great", "beautiful"), "adjectives"),
            CuratedPhraseEntry("नराम्रो", "Bad", listOf("naramro"), emptyList(), "adjectives"),
            CuratedPhraseEntry("ठूलो", "Big", listOf("thulo"), listOf("large"), "adjectives"),
            CuratedPhraseEntry("सानो", "Small", listOf("sano"), listOf("little"), "adjectives"),
            CuratedPhraseEntry("नयाँ", "New", listOf("naya"), emptyList(), "adjectives"),
            CuratedPhraseEntry("पुरानो", "Old", listOf("purano"), emptyList(), "adjectives"),
            CuratedPhraseEntry("सस्तो", "Cheap", listOf("sasto"), listOf("affordable"), "adjectives"),
            CuratedPhraseEntry("महँगो", "Expensive", listOf("mahango"), listOf("costly"), "adjectives"),
            CuratedPhraseEntry("सजिलो", "Easy", listOf("sajilo"), listOf("simple"), "adjectives"),
            CuratedPhraseEntry("गाह्रो", "Difficult", listOf("gahro", "garo"), listOf("hard"), "adjectives"),
            CuratedPhraseEntry("छिटो", "Fast", listOf("chito", "chhito"), listOf("quick", "hurry"), "adjectives"),
            CuratedPhraseEntry("बिस्तारै", "Slowly", listOf("bistarai"), listOf("slow"), "adjectives"),
            CuratedPhraseEntry("खुसी", "Happy", listOf("khusi", "khushi"), listOf("glad", "joyful"), "adjectives"),
            CuratedPhraseEntry("दुःखी", "Sad", listOf("dukhi"), listOf("unhappy"), "adjectives"),
            CuratedPhraseEntry("माया", "Love", listOf("maya", "prem"), listOf("affection"), "adjectives"),
            CuratedPhraseEntry("शान्ति", "Peace", listOf("shanti"), listOf("calm"), "adjectives"),
            CuratedPhraseEntry("सत्य", "Truth", listOf("satya"), listOf("true"), "adjectives"),
            CuratedPhraseEntry("घर", "Home", listOf("ghar"), listOf("house"), "places"),
            CuratedPhraseEntry("नेपाल", "Nepal", listOf("nepal"), emptyList(), "places"),
            CuratedPhraseEntry("हिमाल", "Mountain", listOf("himal", "himalaya"), listOf("himalayas"), "places"),
            CuratedPhraseEntry("काठमाडौं", "Kathmandu", listOf("kathmandu", "ktm"), emptyList(), "places"),
            CuratedPhraseEntry("पोखरा", "Pokhara", listOf("pokhara"), emptyList(), "places"),
            CuratedPhraseEntry("ललितपुर", "Lalitpur", listOf("lalitpur", "patan"), emptyList(), "places"),
            CuratedPhraseEntry("भक्तपुर", "Bhaktapur", listOf("bhaktapur"), emptyList(), "places"),
            CuratedPhraseEntry("लुम्बिनी", "Lumbini", listOf("lumbini"), emptyList(), "places"),
            CuratedPhraseEntry("सगरमाथा", "Mount Everest", listOf("sagarmatha"), listOf("everest"), "places"),
        )
    }
}

/**
 * Edition-aware pluggable translation engine.
 *
 * - **Strict Offline Edition (`isOfflineEdition = true`):** Strictly rejects any provider whose
 *   [AksharTranslationProvider.isOfflineOnly] is `false`. Always runs 100% offline with zero
 *   network permissions.
 * - **Full Edition (`isOfflineEdition = false`):** Uses [OfflineNepaliPhraseTranslator] by default
 *   (zero network permissions required) while exposing a clean registration interface for future
 *   opt-in on-device or user-configured translation providers.
 * - **Privacy Gate:** Never translates sensitive/password/PIN or Incognito inputs regardless of
 *   which provider is active.
 */
class AksharTranslationEngine(
    val isOfflineEdition: Boolean,
    defaultProvider: AksharTranslationProvider = OfflineNepaliPhraseTranslator(),
) {
    private val lock = Any()
    private val providers = LinkedHashMap<String, AksharTranslationProvider>()
    private var activeProviderId: String

    init {
        require(!isOfflineEdition || defaultProvider.isOfflineOnly) {
            "Strict Offline Edition only accepts offline-only translation providers"
        }
        providers[defaultProvider.providerId] = defaultProvider
        activeProviderId = defaultProvider.providerId
    }

    /**
     * Registers an opt-in translation provider. Returns `false` and ignores the provider if running
     * in Strict Offline Edition and `!provider.isOfflineOnly`.
     */
    fun registerProvider(provider: AksharTranslationProvider): Boolean {
        if (isOfflineEdition && !provider.isOfflineOnly) {
            return false
        }
        synchronized(lock) {
            providers[provider.providerId] = provider
        }
        return true
    }

    fun unregisterProvider(providerId: String): Boolean {
        synchronized(lock) {
            if (providers.size <= 1 || !providers.containsKey(providerId)) return false
            providers.remove(providerId)
            if (activeProviderId == providerId) {
                activeProviderId = providers.keys.first()
            }
            return true
        }
    }

    fun registeredProviders(): List<AksharTranslationProvider> {
        return synchronized(lock) { providers.values.toList() }
    }

    fun activeProvider(): AksharTranslationProvider {
        return synchronized(lock) {
            providers[activeProviderId] ?: providers.values.first()
        }
    }

    fun selectProvider(providerId: String): Boolean {
        synchronized(lock) {
            val target = providers[providerId] ?: return false
            if (isOfflineEdition && !target.isOfflineOnly) return false
            activeProviderId = providerId
            return true
        }
    }

    /**
     * Performs an explicit on-demand translation only when triggered by a user tap.
     * Enforces password/PIN/sensitive & Incognito blocking before invoking any provider.
     */
    fun translateOnDemand(request: TranslationRequest): TranslationResult {
        val provider = activeProvider()
        if (request.isSensitiveField || request.isIncognitoSession) {
            return OfflineNepaliPhraseTranslator.blockedResult(
                direction = request.direction,
                providerId = provider.providerId,
                providerDisplayName = provider.displayName,
                isOffline = provider.isOfflineOnly,
            )
        }
        if (isOfflineEdition && !provider.isOfflineOnly) {
            return OfflineNepaliPhraseTranslator.blockedResult(
                direction = request.direction,
                providerId = provider.providerId,
                providerDisplayName = provider.displayName,
                isOffline = true,
            )
        }
        return provider.translate(request)
    }
}

/**
 * Shared process-wide translation engine configured automatically for the current build flavor
 * (`BuildConfig.IS_OFFLINE_EDITION`).
 */
object AksharTranslationRegistry {
    val defaultEngine: AksharTranslationEngine = AksharTranslationEngine(
        isOfflineEdition = BuildConfig.IS_OFFLINE_EDITION,
        defaultProvider = OfflineNepaliPhraseTranslator(),
    )
}
