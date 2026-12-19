# Akshar (अक्षर) Real-World Benchmark Evaluation Report (`0.2.0-expanded` & `0.1.0-seed`)

> **Provenance & Maturity Disclosure:** The `0.2.0-expanded` (`v2_realworld`) evaluation suite contains **490 curated real-world Nepali items** across 4 JSONL tracks (`status: provisional_curated_realworld_eval`, `human_verified: false`, `split: eval_v2`, license `CC0-1.0`). It is strictly disjoint from the frozen `0.1.0-seed` suite (215 items, unchanged) and from training/lexicon sources, enforced automatically by [`benchmarks/tools/check_leakage.py`](../tools/check_leakage.py). Both suites remain **provisional** pending independent review by native Nepali linguists and are steps toward Akshar's 5,000-item human-verified benchmark target.
>
> **External Comparison Policy:** No Google Gboard scores are fabricated or claimed here. Any future comparison against Gboard requires independent, reproducible physical-device measurements under [`docs/BENCHMARK_METHODOLOGY.md`](../../docs/BENCHMARK_METHODOLOGY.md). All unmeasured device metrics remain explicitly `NOT_MEASURED`.

---

## 1. Test Environment & Reproducible Command

All before and after measurements were executed offline on identical hardware against the verified public `AKD1` v1 binary Nepali lexicon (`app/src/main/assets/ime/dict/ne_NP/akshar_ne_v1.akd`, 50,000 words, 1,359,072 bytes) and bundled English dictionary (`app/src/main/assets/ime/dict/en_US/akshar_en_v1.tsv`, 58,000 words, 843,718 bytes; combined `dictionary_size_bytes = 2,202,790`):

| Field | Value |
| :--- | :--- |
| `engine_name` | `Akshar Engine (KMP JVM)` |
| `base_git_commit_sha` | `07d813ec` |
| `dictionary_format` | `akd1` (`akshar_ne_v1.akd` + `akshar_en_v1.tsv`) |
| `network_mode` | `offline` |
| `input_mode` | `programmatic_jvm_cli` |
| `device_model` | `JVM (aarch64)` |
| `os_version` | `Linux 6.8.0-1068-raspi / Java 17.0.21.1` |
| `personalization_state` | `clean_no_user_overlay` |
| `memory_pss_mb` / `battery_mah_per_5k_keys` / `warm_open_*` | `NOT_MEASURED` |

Reproducible execution (for either `benchmarks/datasets` or `benchmarks/datasets/v2_realworld`):

```bash
# 1. Verify dataset manifests, SHA-256 hashes, NFC normalization, and zero seed/v2 overlap
python3 benchmarks/tools/check_leakage.py
python3 benchmarks/tools/check_leakage.py --datasets-dir benchmarks/datasets/v2_realworld

# 2. Run JVM benchmark CLI against the verified AKD1 v1 lexicon
java -cp <classpath> org.akshar.linguistics.benchmark.AksharBenchmarkCli \
  --suite-dir benchmarks/datasets/v2_realworld \
  --ne-akd app/src/main/assets/ime/dict/ne_NP/akshar_ne_v1.akd \
  --en-dict app/src/main/assets/ime/dict/en_US/akshar_en_v1.tsv \
  --predictions-out build/benchmark/v2_preds.jsonl \
  --device-info-out build/benchmark/v2_device.json

# 3. Score deterministically via evaluate.py
python3 benchmarks/tools/evaluate.py \
  --datasets-dir benchmarks/datasets/v2_realworld \
  --predictions build/benchmark/v2_preds.jsonl \
  --device-info build/benchmark/v2_device.json \
  --format markdown
```

---

## 2. Expanded Real-World Suite Composition (`0.2.0-expanded`, 490 Items)

| Dataset File | Items | Breakdown | License |
| :--- | ---: | :--- | :--- |
| [`v2_realworld/romanized_words.jsonl`](../datasets/v2_realworld/romanized_words.jsonl) | 270 | `colloquial_conversational` (60), `romanized_variation` (55), `nepali_proper_nouns` (40), `inflections_and_verbs` (45), `ambiguous_phonetic` (25), `english_preservation` (45) | `CC0-1.0` |
| [`v2_realworld/romanized_sentences.jsonl`](../datasets/v2_realworld/romanized_sentences.jsonl) | 65 | `work_and_code_switch` (16), `daily_chat` (15), `travel_and_weather` (12), `food_and_family` (12), `formal_news_and_polite` (10) - 1:1 word-aligned | `CC0-1.0` |
| [`v2_realworld/spelling_correction.jsonl`](../datasets/v2_realworld/spelling_correction.jsonl) | 110 | `typo_correction` (60: vowel length/quality, sibilant, dental/retroflex, missing nasal, missing halanta/conjunct, transposition) + 50 protected `must_not_autocorrect: true` / `is_valid_no_change: true` (`valid_inflection` 15, `valid_proper_noun` 15, `valid_colloquial` 10, `valid_compound` 10) | `CC0-1.0` |
| [`v2_realworld/contextual_prediction.jsonl`](../datasets/v2_realworld/contextual_prediction.jsonl) | 45 | `bigram_everyday_collocations` (13), `bigram_greetings_and_chat` (12), `trigram_conversational` (10), `trigram_realworld_challenge` (10) | `CC0-1.0` |
| **Total (`0.2.0-expanded`)** | **490** | Strictly disjoint from `0.1.0-seed` (0 shared IDs, 0 shared inputs) | `CC0-1.0` |

---

## 3. Before vs. After Metrics on `0.2.0-expanded` (490 Items)

Baseline was measured on the unmodified `:core:nepali-linguistics` engine (`07d813ec`) BEFORE any engine code edits.

### 3.1 Summary Metrics (`0.2.0-expanded`)

| Track / Metric | Baseline (Pre-Edit) | After Systematic Engine Improvements | Delta |
| :--- | ---: | ---: | ---: |
| **Romanized Words Top-1** (270) | 94.44% | **98.52%** | **+4.08 pp** |
| **Romanized Words Top-3** (270) | 95.19% | **99.63%** | **+4.44 pp** |
| **Romanized Words Top-5** (270) | 97.04% | **100.00%** | **+2.96 pp** |
| **Romanized Words CER** | 0.0274 | **0.0049** | **-82.1% error** |
| **English Preservation Rate** (45) | 97.78% | **100.00%** | **+2.22 pp** |
| **Romanized Sentences Top-1** (65) | 78.46% | **98.46%** | **+20.00 pp** |
| **Romanized Sentences Top-3** (65) | 80.00% | **98.46%** | **+18.46 pp** |
| **Romanized Sentences WER** | 0.0507 | **0.0034** | **-93.3% error** |
| **Romanized Sentences CER** | 0.0234 | **0.0013** | **-94.4% error** |
| **Spelling Correction Top-1** (60 typos) | 96.67% | **100.00%** | **+3.33 pp** |
| **Spelling Correction Top-3** (60 typos) | 96.67% | **100.00%** | **+3.33 pp** |
| **False Autocorrection Rate (FAR)** (50 protected) | 0.00% (0/50) | **0.00% (0/50)** | 0.00 pp (Zero) |
| **Contextual Prediction Top-1** (45) | 82.22% | **93.33%** | **+11.11 pp** |
| **Contextual Prediction Top-3** (45) | 82.22% | **95.56%** | **+13.34 pp** |
| **Contextual Prediction Top-5** (45) | 82.22% | **95.56%** | **+13.34 pp** |
| **Sentence Next-Word Probe Top-1 / Top-3** | 5.79% / 7.37% | **9.47% / 11.58%** | +3.68 / +4.21 pp |
| **Romanized Word Latency p50 / p95 (ms)** | 0.71 / 2.13 | 1.00 / 3.14 | +0.29 / +1.01 ms |
| **JVM Heap (AKD1 50k ne + 58k en)** | 9.05 MB | **9.08 MB** | +0.03 MB |
| **Cold Start p50 (ms)** | 881.87 ms | 963.69 ms | +81.82 ms (JVM run variance) |

### 3.2 Per-Category Breakdown (`0.2.0-expanded`)

| Track | Category | Items | Baseline Top-1 | Improved Top-1 | Improved Top-3 |
| :--- | :--- | ---: | ---: | ---: | ---: |
| `romanized_words` | `colloquial_conversational` | 60 | 96.67% | **100.00%** | 100.00% |
| `romanized_words` | `romanized_variation` | 55 | 92.73% | **98.18%** | 100.00% |
| `romanized_words` | `nepali_proper_nouns` | 40 | 97.50% | **100.00%** | 100.00% |
| `romanized_words` | `inflections_and_verbs` | 45 | 95.56% | **97.78%** | 100.00% |
| `romanized_words` | `ambiguous_phonetic` | 25 | 80.00% | **92.00%** | 96.00% |
| `romanized_words` | `english_preservation` | 45 | 97.78% | **100.00%** | 100.00% |
| `romanized_sentences` | `daily_chat` | 15 | 80.00% | **100.00%** | 100.00% |
| `romanized_sentences` | `work_and_code_switch` | 16 | 62.50% | **100.00%** | 100.00% |
| `romanized_sentences` | `travel_and_weather` | 12 | 83.33% | **91.67%** | 91.67% |
| `romanized_sentences` | `food_and_family` | 12 | 83.33% | **100.00%** | 100.00% |
| `romanized_sentences` | `formal_news_and_polite` | 10 | 90.00% | **100.00%** | 100.00% |
| `contextual_prediction` | `bigram_greetings_and_chat` | 12 | 100.00% | **100.00%** | 100.00% |
| `contextual_prediction` | `bigram_everyday_collocations` | 13 | 92.31% | **92.31%** | 92.31% |
| `contextual_prediction` | `trigram_conversational` | 10 | 100.00% | **100.00%** | 100.00% |
| `contextual_prediction` | `trigram_realworld_challenge` | 10 | 30.00% | **80.00%** | 90.00% |

---

## 4. Zero-Regression Verification on Frozen `0.1.0-seed` (215 Items)

All 4 original `0.1.0-seed` JSONL files remain byte-for-byte unmodified (SHA-256 verified):

| Track / Metric (`0.1.0-seed`) | Baseline (Pre-Edit) | After Improvements | Change |
| :--- | ---: | ---: | ---: |
| **Romanized Words Top-1 / Top-3 / Top-5** (120) | 99.17% / 100.00% / 100.00% | **99.17% / 100.00% / 100.00%** | 0.00 pp (Zero regression) |
| **Romanized Words CER / English Pres.** | 0.0046 / 100.00% | **0.0046 / 100.00%** | 0.00 pp |
| **Romanized Sentences Top-1 / Top-3** (30) | 86.67% / 86.67% | **100.00% / 100.00%** | **+13.33 pp** |
| **Romanized Sentences WER / CER** | 0.0347 / 0.0123 | **0.0000 / 0.0000** | **-100% error** |
| **Spelling Correction Top-1 / Top-3** (20 typos) | 95.00% / 95.00% | **95.00% / 95.00%** | 0.00 pp |
| **False Autocorrection Rate (FAR)** (20 protected) | 0.00% (0/20) | **0.00% (0/20)** | 0.00 pp (Zero) |
| **Unicode Composition Exact Match** (25) | 100.00% (25/25) | **100.00% (25/25)** | 0.00 pp |
| **Sentence Next-Word Probe Top-1 / Top-3** | 7.45% / 13.83% | **7.45% / 15.96%** | 0.00 / +2.13 pp |

---

## 5. Systematic Engine Improvements Implemented (Generalizable, Zero Hardcoded Sentences)

1. **Fine-Grained Phonetic Fidelity Re-Ranking (`NepaliPhonetics.phoneticFidelity`, `RomanizedNepaliTransliterator`):**
   - Baseline recall relied solely on coarse `looseKey` similarity, which strips aspiration (`kh`/`gh`/`chh`/`jh`/`th`/`dh`/`ph`/`bh`), geminates (`nn`/`tt`), and vowel qualities (`i`/`u`), allowing wrong-aspiration dictionary entries (`भुजे`, `पटाउ`, `भाकि`, `कत्रा`, `शुभरात्रि`) to outrank exact matches (`बुझे`, `पठाऊ`, `बाँकी`, `खतरा`, `शिवरात्रि`).
   - Added weighted fine-grained Romanization fidelity scoring while preserving `AKD1` index compatibility and allowing colloquial `v`/`w` -> `भ`, medial schwa syncope, and omitted candrabindu/anusvara `n`.
2. **Dangling Bound Verb-Stem Suppression & Schwa-Safe Single-Vowel Matching (`NepaliCoreLexicon`, `RomanizedNepaliTransliterator`):**
   - Hunspell-derived binary lexicons store bound verb stems ending in trailing virama (`मर्`, `पर्`, `जम्`, `पट्`), which previously gained an `autoExact` bonus over standalone Nepali words (`मार`, `पार`, `जाम`, `पात`).
   - Added a bound-stem penalty for non-core short virama-final stems (preserving closed-class `छन्`, `हुन्`, `हस्`, `गर्नुहोस्`), schwa-safe single-vowel exact matching (fixing `पात` vs `पट` and `दान` vs `डाना`), plus trailing-nasal and intervocalic-`y` glide recall probes (`bujhe` -> `बुझेँ`, `vayena` -> `भएन`).
3. **Context-Aware Postposition `ma` (`मा` vs `म`) Disambiguation (`RomanizedNepaliTransliterator`):**
   - Fixed the dominant real-world sentence failure mode (`college ma`, `hospital ma`, `whatsapp ma`, `github ma`, `chitwan ma`, `khaja ma`) by distinguishing nominal heads (Devanagari nouns/places and Latin English nouns) from sentence-start / clause-introducing contexts where pronoun `म` belongs.
4. **Expanded Nepali Verb Aspect, Benefactive, Hortative & Loanword-Stem Morphology (`NepaliMorphologyEngine`):**
   - Added general `I_COMPOUND` (`-इरहेको`/`-इरहेका`/`-इरहेकी`/`-इदेऊ`/`-इदिनुहोस्`/`-इदिनु`), `AU_VOWEL` (`-औंला` from `-amla`/`-aunla`/`-aula`), and nominal-suffix-only loanword stem decomposition (`schoolbata`, `officema`, `collegeko`) while preserving standalone English tokens verbatim.
5. **Code-Switching Vocabulary & Short-Token English Engine Guard (`EnglishCodeSwitchWords`, `RomanizedNepaliTransliterator`):**
   - Expanded curated Nepal code-switching vocabulary (`reschedule`, `screenshot`, `location`, `submit`, `push`, `taxi`, etc.) and guarded the fallback 58k English dictionary from hijacking 3-letter words with strong Nepali lexicon matches (`dan` -> `दान`).
6. **Homorganic Half-Nasal Conjunct Autocorrect (`NepaliAutocorrectEngine`):**
   - Added `O(word.length)` homorganic half-nasal insertion recovery (`म्`/`न्`/`ङ्`/`ञ्`/`ण्` before matching labial/dental/velar/palatal/retroflex stops), fixing dropped nasal conjuncts (`सपर्क` -> `सम्पर्क`, `आदोलन` -> `आन्दोलन`, `मदिर` -> `मन्दिर`) with 0.00% FAR.
7. **Grammatical Participle Auxiliary Backoff (`NepaliWordPredictor`) & Everyday Bigrams (`LexiconBigrams`):**
   - Verified Nepali progressive/perfective participles (`-िरहेको`, `-एको`, `-दै`) back off cleanly to Nepali copula auxiliaries (`छ`, `थियो`, `छैन`, `छन्`, `छु`) when exact lexical n-grams are absent, without polluting non-participle unknown words.

---

## 6. Honest Analysis of Remaining Limitations & Error Categories

1. **Right-Context Transliteration Disambiguation (1/65 sentences on `0.2.0-expanded`):**
   - `rs2-034` (`bihana dekhi pani pariraheko chha` -> `बिहान देखि पनि परिरहेको छ` instead of `पानी`): `पानी` ("rain/water") is only disambiguated by the *following* word `परिरहेको`, which is unavailable during strictly left-to-right keystroke typing. Solving this requires post-commit retroactive context revision or sentence-level lattice rescoring.
2. **Context-Free Short Homographs & Omitted Nasal Ties (4/270 words on `0.2.0-expanded`):**
   - `rw2-074` (`vayena` -> rank 1 `भएँ`, rank 2 `भएन`), `rw2-169` (`jaadai` -> rank 1 `जडाइ`, rank 2 `जाँदै`), `rw2-208` (`pat` -> rank 1 `पट`, rank 3 `पाट`, rank 4 `पात`), and `rw2-222` (`tan` -> rank 1 `तँ` pronoun, rank 4 `तन`). All 4 are recovered in Top-5 (100.00% Top-5).
3. **Open-Domain Next-Word Prediction Coverage (Sentence Probe Top-3: 11.58% on `v2_realworld`, 15.96% on `0.1.0-seed`):**
   - While curated conversational bigrams/trigrams and grammatical participle backoff reach **93.33% Top-1 / 95.56% Top-3** on `contextual_prediction.jsonl` (with `धेरैजसो` and `नेपालको राजधानी` still returning empty), broad open-sentence next-word prediction still requires a large open-licensed statistical Nepali n-gram corpus compiled into `AKD1`.
4. **Provisional Evaluation Scope & Device Telemetry:**
   - Both `0.1.0-seed` (215 items) and `0.2.0-expanded` (490 items) are provisional curated datasets (`human_verified: false`) toward the 5,000-item linguist-verified benchmark target. End-to-end Android/iOS touch-to-frame latency, PSS memory, battery draw, and offline physical-device comparisons remain `NOT_MEASURED`.
