# Akshar (अक्षर) - Benchmark Methodology & Quality Evaluation Protocol

> **Akshar (अक्षर)** - *"Your language. Your keyboard. Your privacy."*  
> **Primary External Quality Benchmark:** Google Gboard (Nepali Romanized `ABC → नेपाली` and Nepali Traditional / Bakaman input).  
> **License:** Methodology documentation is Apache-2.0; benchmark datasets under [`benchmarks/datasets/`](../benchmarks/datasets/) are dedicated under `CC0-1.0`.

---

## 1. Epistemic Integrity & Non-Negotiable Ground-Truth Rules

A Nepali keyboard benchmark is only credible if its ground truth, measurement protocol, and reporting rules are completely transparent and falsifiable. Every contributor, researcher, and CI pipeline running Akshar benchmarks MUST uphold five binding rules:

1. **Human-Verified Nepali Linguistic Ground Truth Only:**
   - Ground-truth Devanagari references are authored and reviewed by native Nepali speakers and linguists following Unicode Normalization Form C (`NFC`) and standard Nepali orthography (with living orthographic variants explicitly listed in `acceptable_alternatives`, e.g., `काठमाडौँ` / `काठमाडौं`, `सञ्चै` / `सन्चै`).
   - **NEVER use Google Gboard outputs (or any proprietary IME's outputs) as ground truth.**
   - **NEVER scrape, reverse-engineer, automate-harvest, or extract proprietary suggestion tables, weights, or dictionaries from Gboard or any closed-source keyboard.** Gboard is evaluated strictly as an external black-box comparison target on physical user devices under identical human-typed or instrumented test sequences.
2. **Zero Fabricated Metrics:**
   - **NEVER fabricate, estimate, extrapolate, or back-fill benchmark scores, latency percentiles, memory footprints, or battery numbers.**
   - **NEVER claim Akshar matches or outperforms Gboard** without reproducible, timestamped measurements taken under comparable conditions on real hardware.
   - Any metric not explicitly measured in a run MUST be printed as **`NOT_MEASURED`** (enforced automatically by [`benchmarks/tools/evaluate.py`](../benchmarks/tools/evaluate.py)).
3. **Honest Dataset Maturity Disclosure (`[PROVISIONAL_SEED]` / `[PROVISIONAL_EXPANDED]`):**
   - The frozen initial seed dataset (`0.1.0-seed` / `seed-v1`, **215 curated items** across 4 JSONL files, `status: provisional_seed_awaiting_linguist_review`) is preserved unchanged for historical comparability.
   - The expanded real-world evaluation suite (`0.2.0-expanded` / `v2_realworld`, **490 curated items** across 4 JSONL files, `status: provisional_curated_realworld_eval`, `human_verified: false`, `split: eval_v2`) is strictly disjoint from `0.1.0-seed` and adds colloquial Nepali, alternative Romanizations, Nepali proper nouns, inflections/verb conjugations, code-switching, expanded Devanagari typos + FAR negative cases, and a dedicated contextual next-word prediction track.
   - Together they total **705 provisional curated items** toward Akshar's **5,000-example human-verified benchmark target**. No report may present either suite as the completed 5,000-example human-verified benchmark.
4. **Strict Offline vs. Online Separation:**
   - Akshar's core language engine operates **100% offline** with zero network permissions.
   - External baselines such as Google Gboard MUST be measured and reported **separately** in **Offline Mode** (Airplane Mode ON, Wi-Fi/Cellular OFF) and **Online Mode** (Wi-Fi/Cellular ON). Offline and online scores MUST NEVER be averaged or compared without explicit mode labels.
5. **Strict Training/Evaluation Isolation (Zero Pair Leakage):**
   - Benchmark evaluation datasets under [`benchmarks/datasets/`](../benchmarks/datasets/) MUST remain strictly segregated from production dictionaries, transliteration training tables, and statistical n-gram corpora, enforced via automated SHA-256 manifest pinning and pair-level leakage checks ([`benchmarks/tools/check_leakage.py`](../benchmarks/tools/check_leakage.py)).

### Epistemic Status Tags

| Tag | Meaning |
| :--- | :--- |
| **`[PROVISIONAL_SEED]`** | Frozen initial `0.1.0-seed` benchmark suite (215 items) awaiting independent native Nepali linguist review. |
| **`[PROVISIONAL_EXPANDED]`** | Curated `0.2.0-expanded` (`v2_realworld`, 490 items, strictly disjoint from `0.1.0-seed`) awaiting independent native Nepali linguist review toward the 5,000-example target. |
| **`[TARGET]`** | Engineering aspiration or release gate criterion - **not** an observed measurement. |
| **`[MEASURED]`** | Real empirical output recorded with exact Git SHA, dataset manifest SHA-256, device model, OS version, network mode, and raw prediction artifacts. |
| **`[NOT_MEASURED]`** | Metric not executed in the reported run; must remain literally `NOT_MEASURED`. |

---

## 2. Dataset Architecture & Roadmap (`0.1.0-seed` → `1.0.0`)

### 2.1 Current Curated Seed Inventory (`0.1.0-seed` / `seed-v1`) `[PROVISIONAL_SEED]`

All seed datasets are pinned in [`benchmarks/datasets/MANIFEST.json`](../benchmarks/datasets/MANIFEST.json) (`license: CC0-1.0`, `status: provisional_seed_awaiting_linguist_review`):

| Dataset File | Seed Items | Categories Covered | Primary Metrics |
| :--- | ---: | :--- | :--- |
| [`romanized_words.jsonl`](../benchmarks/datasets/romanized_words.jsonl) | **120** | `standard_nepali` (38), `romanized_variation` (30), `ambiguous` (12), `complex_conjuncts_and_geography` (24), `english_preservation` (16) | Top-1, Top-3, CER, English Preservation Rate |
| [`romanized_sentences.jsonl`](../benchmarks/datasets/romanized_sentences.jsonl) | **30** | `mixed_nepali_english` (10), `colloquial_chat` (8), `formal_and_greetings` (6), `questions_and_dates` (6) - all 1:1 word-aligned | Top-1, Top-3, CER, WER, Context Disambiguation |
| [`spelling_correction.jsonl`](../benchmarks/datasets/spelling_correction.jsonl) | **40** | `typo_correction` (20 genuine Devanagari typos) + 20 valid Nepali proper nouns / cultural / colloquial / literary words (`must_not_autocorrect: true`) | Correction Top-1/Top-3, Correction CER, **False Autocorrection Rate (FAR)** |
| [`unicode_composition.jsonl`](../benchmarks/datasets/unicode_composition.jsonl) | **25** | `devanagari_conjunct` (8), `eyelash_ra` (5), `preeti_ikar_reorder` (6), `akshara_deletion` (6) | Strict Codepoint Exact Match |
| **Total (`0.1.0-seed`)** | **215** | **Frozen initial curated seed (4.3% of 5,000-example target)** | All linguistic & Unicode seed checks |

### 2.1b Expanded Real-World Suite (`0.2.0-expanded` / `v2_realworld`) `[PROVISIONAL_EXPANDED]`

Pinned in [`benchmarks/datasets/v2_realworld/MANIFEST.json`](../benchmarks/datasets/v2_realworld/MANIFEST.json) and cross-registered in [`benchmarks/datasets/MANIFEST.json`](../benchmarks/datasets/MANIFEST.json) (`license: CC0-1.0`, `status: provisional_curated_realworld_eval`, `human_verified: false`, `split: eval_v2`, strictly disjoint from `0.1.0-seed`):

| Dataset File | Items | Categories Covered | Primary Metrics |
| :--- | ---: | :--- | :--- |
| [`v2_realworld/romanized_words.jsonl`](../benchmarks/datasets/v2_realworld/romanized_words.jsonl) | **270** | `colloquial_conversational` (60), `romanized_variation` (55), `nepali_proper_nouns` (40), `inflections_and_verbs` (45), `ambiguous_phonetic` (25), `english_preservation` (45) | Top-1, Top-3, Top-5, CER, English Preservation Rate |
| [`v2_realworld/romanized_sentences.jsonl`](../benchmarks/datasets/v2_realworld/romanized_sentences.jsonl) | **65** | `work_and_code_switch` (16), `daily_chat` (15), `travel_and_weather` (12), `food_and_family` (12), `formal_news_and_polite` (10) - all 1:1 word-aligned | Top-1, Top-3, CER, WER, Context Disambiguation |
| [`v2_realworld/spelling_correction.jsonl`](../benchmarks/datasets/v2_realworld/spelling_correction.jsonl) | **110** | `typo_correction` (60 genuine Devanagari typos) + 50 valid inflections, proper nouns, colloquialisms & compounds (`must_not_autocorrect: true`, `is_valid_no_change: true`) | Correction Top-1/Top-3, Correction CER, **False Autocorrection Rate (FAR)** |
| [`v2_realworld/contextual_prediction.jsonl`](../benchmarks/datasets/v2_realworld/contextual_prediction.jsonl) | **45** | `bigram_everyday_collocations` (13), `bigram_greetings_and_chat` (12), `trigram_conversational` (10), `trigram_realworld_challenge` (10) | Contextual Next-Word Top-1, Top-3, Top-5 |
| **Total (`0.2.0-expanded`)** | **490** | **Provisional real-world eval (705 combined provisional items with `0.1.0-seed`)** | Real-world Nepali typing & next-word prediction |

### 2.2 Expansion Path to `1.0.0` (5,000 Human-Verified Examples) `[TARGET]`

| Milestone | Target Size | Composition & Governance Gate |
| :--- | ---: | :--- |
| **`0.1.0-seed`** *(current)* | 215 | Provisional seed establishing schemas, SHA-256 manifest, leakage tooling, and evaluation harness. |
| **`0.2.0-reviewed`** | 1,000 | Independent review by ≥ 2 native Nepali linguists; adds contextual next-word prediction split and dialectal/regional variations (Eastern, Central, Western, Far-Western Nepal). |
| **`0.5.0-beta`** | 2,500 | Balanced stratification across formal news, literary prose, messaging chat, social media code-switching, banking/commerce, and noisy typo perturbations. |
| **`1.0.0-release`** | **5,000** | Full frozen human-verified evaluation benchmark with inter-annotator agreement (`κ ≥ 0.90`) and published public audit trail. |

---

## 3. Full 16-Category Benchmark Evaluation Protocol

Every comprehensive Akshar release benchmark report covers **all 16 categories** below. Categories not executed in a given test pass MUST appear as `NOT_MEASURED`.

### Category 1: Romanized Word Transliteration
- **Scope:** Single-token Romanized Nepali → Devanagari transliteration spanning standard vocabulary, natural chat spelling variants (`chha`/`cha`/`xa → छ`, `garxu`/`garchu`/`garchhu → गर्छु`, `ksto → कस्तो`), ambiguous inputs (`pani → पनि/पानी`), complex conjuncts & geography (`swatantrata → स्वतन्त्रता`, `rashtriyata → राष्ट्रियता`, `bhanjyang → भञ्ज्याङ`), and Latin preservation tokens.
- **Dataset:** [`benchmarks/datasets/romanized_words.jsonl`](../benchmarks/datasets/romanized_words.jsonl).
- **Protocol:** Feed each `input` string in isolation with zero preceding context; record ranked candidates `candidates`, automatic space-commit output `auto_commit`, and per-query engine latency `latency_ms`.

### Category 2: Romanized Sentence Transliteration
- **Scope:** Full multi-word Romanized Nepali and code-switched Nepali–English sentences with 1:1 `word_alignments`. Tests sequential composition, verb inflections, Nepali Bikram Sambat dates, questions, and in-sentence disambiguation (`ma pani bholi pokhara janchhu` → `पनि` vs. `malai ek gilas chiso pani dinuhos` → `पानी`).
- **Dataset:** [`benchmarks/datasets/romanized_sentences.jsonl`](../benchmarks/datasets/romanized_sentences.jsonl).
- **Protocol:** Input full sentence token-by-token (space-delimited) simulating real typing; score final committed sentence against `expected` and `acceptable_alternatives` using Exact Match, CER, and WER.

### Category 3: Top-1 Accuracy
- **Definition:** Fraction of test items whose rank-1 candidate (`candidates[0]`) matches `expected` or any string in `acceptable_alternatives` after Unicode NFC normalization:
  $$\text{Top-1} = \frac{1}{N} \sum_{i=1}^{N} \mathbb{I}\!\left[\operatorname{NFC}(\hat{y}_{i,1}) \in \mathcal{A}_i\right]$$
  where $\mathcal{A}_i = \{\operatorname{NFC}(y_i)\} \cup \{\operatorname{NFC}(a) : a \in \text{acceptable\_alternatives}_i\}$.
- **Implementation:** `metrics.top_k_accuracy(..., k=1)`.
- **Engineering Target `[TARGET]`:** `≥ 90%` on mature held-out Romanized word suite (Alpha gate `≥ 80%`).

### Category 4: Top-3 Accuracy
- **Definition:** Fraction of test items where any of the top 3 ranked candidates (`candidates[:3]`) appears in the NFC-normalized accepted reference set $\mathcal{A}_i$:
  $$\text{Top-3} = \frac{1}{N} \sum_{i=1}^{N} \mathbb{I}\!\left[\exists\, j \in \{1, 2, 3\}:\ \operatorname{NFC}(\hat{y}_{i,j}) \in \mathcal{A}_i\right]$$
- **Implementation:** `metrics.top_k_accuracy(..., k=3)`.
- **Engineering Target `[TARGET]`:** `≥ 97%` on mature held-out Romanized word suite.

### Category 5: Character Error Rate (CER)
- **Definition:** Micro-averaged Unicode NFC codepoint-level Levenshtein edit distance divided by total reference codepoints across the evaluation set:
  $$\text{CER}_{\text{corpus}} = \frac{\sum_{i=1}^{N} d_{\text{char}}(r_i^*, \hat{y}_{i,1})}{\sum_{i=1}^{N} |r_i^*|}$$
  where $r_i^* \in \mathcal{A}_i$ is the accepted NFC reference minimizing edit distance to hypothesis $\hat{y}_{i,1}$ (breaking ties in favor of primary `expected`). Per-item CER is $d_{\text{char}}(r, h) / |r|$ (returning `0.0` if $|r|=|h|=0$, else `1.0` if $|r|=0$).
- **Implementation:** `metrics.character_error_rate` and `metrics.corpus_character_error_rate`.
- **Rationale:** Captures fine-grained Devanagari errors such as missed halantas (`नमसते` vs `नमस्ते`), wrong matra lengths (`प्रकृती` vs `प्रकृति`), or dropped chandrabindu/anusvara.

### Category 6: Word Error Rate (WER)
- **Definition:** Micro-averaged whitespace-tokenized Levenshtein distance over NFC-normalized tokens:
  $$\text{WER}_{\text{corpus}} = \frac{\sum_{i=1}^{N} d_{\text{word}}(R_i^*, \hat{H}_i)}{\sum_{i=1}^{N} |R_i^*|}$$
- **Implementation:** `metrics.word_error_rate` and `metrics.corpus_word_error_rate`.
- **Applies To:** `romanized_sentences.jsonl` and future paragraph/conversation corpora.

### Category 7: Nepali Spelling Correction
- **Scope:** Devanagari-to-Devanagari spelling correction on genuine typing errors: missing halantas (`नमसते → नमस्ते`), consonant confusion (`विधालय → विद्यालय`), missing rakar (`राष्टिय → राष्ट्रीय/राष्ट्रिय`), dropped matras (`नेपल → नेपाल`), matra length errors (`परिक्षा → परीक्षा`), and matra transpositions (`शुभकमाना → शुभकामना`).
- **Dataset:** `must_not_autocorrect: false` subset of [`benchmarks/datasets/spelling_correction.jsonl`](../benchmarks/datasets/spelling_correction.jsonl) (20 seed items).
- **Metrics:** Correction Top-1 Accuracy, Correction Top-3 Accuracy, and Correction CER.

### Category 8: False Autocorrection Rate (FAR)
- **Scope:** Measures how often a keyboard's automatic commit logic wrongly mutates **valid** Nepali proper nouns (e.g., `स्याङ्जा`, `ताप्लेजुङ`, `अर्घाखाँची`, `सिटौला`), cultural words (`नेवाः`, `ढिँडो`, `गुन्द्रुक`), colloquial verbs (`गर्‍या`, `खै`), or literary words (`मञ्जरी`) when the user presses Space or punctuation.
- **Dataset:** `must_not_autocorrect: true` subset of [`benchmarks/datasets/spelling_correction.jsonl`](../benchmarks/datasets/spelling_correction.jsonl) (20 seed items).
- **Formula:**
  $$\text{FAR} = \frac{\sum_{i \in \mathcal{P}} \mathbb{I}\!\left[\text{auto\_commit}_i \neq \text{null} \land \operatorname{NFC}(\text{auto\_commit}_i) \neq \operatorname{NFC}(\text{input}_i)\right]}{|\mathcal{P}|}$$
  where $\mathcal{P}$ is the set of items with `must_not_autocorrect == true`.
- **Implementation:** `metrics.false_autocorrection_rate`.
- **Engineering Target `[TARGET]`:** `< 2.0%` (strict preference for non-destructive suggestions over aggressive auto-mutation).

### Category 9: Mixed Nepali–English Typing (Code-Switching & Latin Preservation)
- **Scope:** Real Nepali digital communication routinely mixes English words (`office`, `meeting`, `laptop`, `wifi`), brands (`github`, `android`, `whatsapp`), URLs (`https://akshar.org`), emails (`user@example.com`), `@handles`, and `#hashtags` inside Nepali sentences.
- **Metrics:**
  1. **English Preservation Rate** on `category == "english_preservation"` in `romanized_words.jsonl` (`metrics.english_preservation_rate`): fraction where rank-1 output stays exact Latin (never mangled into bogus Devanagari).
  2. **Mixed-Sentence WER & CER** on `category == "mixed_nepali_english"` in `romanized_sentences.jsonl`.
- **Hard Bypass Invariant:** URLs, email addresses, `@handles`, `#hashtags`, and sensitive/password fields MUST achieve `100%` Latin preservation.

### Category 10: Contextual Prediction (Next-Word & Disambiguation)
- **Scope:** Two sub-capabilities:
  1. **In-Context Transliteration Disambiguation:** Selecting contextually right Devanagari homographs (`pani` → `पनि` vs `पानी`, exercised in `rs-029` and `rs-030` of `romanized_sentences.jsonl`).
  2. **Next-Word Prediction & Keystroke Savings Rate (KSR):** Given committed prefix tokens $(w_1, \dots, w_{t-1})$, measuring Top-1 / Top-3 next-word recall and $\text{KSR} = 1 - \frac{\text{keystrokes\_with\_prediction}}{\text{keystrokes\_without\_prediction}}$.
- **Current Status:** A provisional 45-item dedicated next-word prediction track (`benchmarks/datasets/v2_realworld/contextual_prediction.jsonl`) is included in `0.2.0-expanded`, alongside sentence-level next-word probing in `AksharBenchmarkCli`. For suites without `contextual_prediction.jsonl` or runs without `--device-info` telemetry, `contextual_next_word_top1` and `contextual_next_word_top3` remain `NOT_MEASURED`.

### Category 11: Offline vs. Online Separation
- **Protocol:** Every benchmark report MUST record `network_mode` as one of:
  - `offline_airplane_mode` - Airplane Mode ON, Wi-Fi OFF, Mobile Data OFF, Bluetooth OFF (mandatory baseline for Akshar and Gboard Offline).
  - `online_wifi` / `online_cellular` - Active internet connection (applicable ONLY to cloud-capable external comparators like Gboard Online; never combined with offline metrics).
- **Fairness Rule:** Primary comparison is **Akshar Offline vs. Gboard Offline**. If Gboard Online is also tested for user reference, it MUST occupy a separate column clearly annotated with its cloud-assistance dependency and privacy difference.

### Category 12: Typing Latency (p50 / p95 / p99)
- **Two Distinct Latency Layers (Never Conflated):**
  1. **Engine Query Latency (JVM / KMP / Native Harness):** Pure per-keystroke candidate generation time (`latency_ms` per prediction record), summarized via linear-interpolated `metrics.percentile` at **p50**, **p95**, and **p99** (never mean-only).
  2. **End-to-End Physical-Device Touch-to-Frame Latency:** Measured on physical hardware using Android Macrobenchmark (`FrameTimingMetric`) / `dumpsys gfxinfo` / high-speed touch-to-commit trace over ≥ 500 keystrokes after warm-up.
- **Engineering Targets `[TARGET]`:** Engine p50 `< 15 ms`, p95 `< 30 ms`; UI frame time p95 `< 16.6 ms` (60 FPS floor on affordable Android devices).

### Category 13: Memory Consumption
- **Scope:** Resident memory footprint of the IME process / keyboard extension, measured separately on Android and iOS:
  - **Android:** `adb shell dumpsys meminfo <package>` recording **Total PSS**, **Native Heap**, **Dalvik/Art Heap**, and **mmap asset/code PSS** at (a) idle after open, (b) peak active Romanized typing, and (c) after 15 minutes of continuous typing (leak detection).
  - **iOS:** Xcode Instruments Allocations / VM Tracker peak dirty memory inside the Keyboard Extension process (critical due to the strict ~48–60 MB iOS Jetsam ceiling).
- **Engineering Targets `[TARGET]`:** Engine + lexicon resident footprint `≤ 14 MB`; total Android IME PSS competitive on 3–4 GB RAM Android Go devices.

### Category 14: Battery Consumption
- **Protocol:** Controlled physical-device workload (standardized 5,000-keystroke script over 30 minutes at fixed 50% display brightness, Airplane Mode ON, battery initially at 80–90%, background sync disabled).
- **Measurement:** Reset `adb shell dumpsys batterystats --reset` before run; record per-UID estimated power draw (`mAh`) and CPU foreground/background time (`user + sys ms`) immediately after completion, averaged across ≥ 3 trials per keyboard.

### Category 15: Dictionary Size
- **Scope:** Exact storage footprint of linguistic assets, reported in **exact bytes** and **MiB**:
  1. Compressed size inside distribution package (APK/AAB/IPA/language pack).
  2. Uncompressed on-disk footprint after installation / extraction.
  3. Split by language (`ne_NP` vs `en_US`) and total vocabulary entry count.
- **Engineering Target `[TARGET]`:** Combined bundled Nepali + English dictionary binary size `≤ 8 MiB` compressed.

### Category 16: Cold-Start Performance
- **Scope:** Time from process launch (`onCreate` / `onCreateInputView`) to first rendered interactive keyboard frame (`Time to Initial Display`, TTID) when tapping an `EditText` after `am force-stop` (cold start) and after keyboard hide/re-open (warm open), plus subtype switch latency (Bakaman ↔ Romanized ↔ English).
- **Measurement:** Android Jetpack Macrobenchmark (`StartupTimingMetric`) or `SurfaceFlinger` frame timestamps over ≥ 10 cold-start iterations per keyboard, reported at **p50** and **p95** (and noting whether Baseline Profiles / ART AOT compilation is active for BOTH keyboards).
- **Engineering Target `[TARGET]`:** Cold start p95 `< 350 ms`; warm open p50 `< 80 ms` / p95 `< 140 ms`.

### Bonus Verification Gate: Devanagari Unicode Composition & Akshara Editing
Alongside the 16 categories, [`benchmarks/datasets/unicode_composition.jsonl`](../benchmarks/datasets/unicode_composition.jsonl) enforces **100% strict codepoint exact-match accuracy** on Devanagari conjuncts (`क्ष`, `त्र`, `ज्ञ`, `श्र`, `ष्ट्र`, `द्वन्द्व`, `कर्तव्य`, `शृङ्खला`), Nepali eyelash-ra (`र्‍य`, `गर्‍यो`, `पर्‍यो`, `मर्‍यो`) and ZWNJ (`श्रीमान्‌को`), Preeti `ि` reorder sequences, and codepoint-step akshara deletion boundaries (ensuring single Backspace on `ष्ट्रि` produces `ष्ट्र` and on `गर्‍` leaves zero ghost `U+200D`).

---

## 4. Standardized Device, Software & Fair Comparison Template (vs. Google Gboard)

Whenever Akshar is benchmarked against Google Gboard on physical hardware, the operator MUST complete and commit the following machine-readable environment record (`--device-info device_info.json`) alongside raw predictions and report outputs.

### 4.1 Fair Comparison Protocol Rules

1. **Identical Hardware & Thermal State:** Run Akshar and Gboard on the **same physical device** back-to-back with a 5-minute thermal cooldown between runs; keep battery charge between 40%–90% and power-saving mode OFF.
2. **Identical Input Sequences:** Feed the **exact same** input sequence (verified by SHA-256 of the benchmark dataset manifest) to both keyboards. Never drop hard items or selectively re-run failures.
3. **Comparable Input Modes:**
   - Akshar Romanized (`ne-Latn → ne-Deva`) ↔ Gboard Nepali `ABC → नेपाली` (Transliteration).
   - Akshar Bakaman Traditional ↔ Gboard Nepali Traditional / Devanagari.
4. **Fresh Profile Parity:** Clear app storage / personal dictionary / learned history (`pm clear` or fresh test profile) before baseline runs so neither keyboard benefits from prior user-specific memorization. If testing personalization adaptation, disclose exact warm-up corpus separately.
5. **Offline & Online Tested Separately:**
   - **Run A (Primary):** Airplane Mode ON, Wi-Fi OFF - Akshar Offline vs. Gboard Offline (with Gboard's Nepali offline pack pre-downloaded before entering Airplane Mode; record pack version).
   - **Run B (Reference Only, Optional):** Wi-Fi ON - Gboard Online measured independently in its own column.
6. **Exact Software Versioning:** Record exact `versionName`, `versionCode`, Git commit SHA (for Akshar), Android/iOS OS version + build fingerprint, and security patch level.

### 4.2 Standardized `--device-info` JSON Template

```json
{
  "engine_name": "Akshar (or Google Gboard)",
  "engine_version": "0.1.0-alpha / Gboard 14.x.x.xxxxxxx-release-arm64-v8a",
  "git_commit_sha": "exact-40-char-sha-or-N/A-for-proprietary",
  "keyboard_package": "org.projectakshar.keyboard (or com.google.android.inputmethod.latin)",
  "network_mode": "offline_airplane_mode",
  "input_mode": "romanized_nepali_to_devanagari",
  "personalization_state": "fresh_install_zero_user_history",
  "device_model": "e.g., Samsung Galaxy A14 4G (SM-A145F) / Pixel 7a / iPhone SE (3rd gen)",
  "soc_and_ram": "e.g., MediaTek Helio G80, 4 GB RAM",
  "os_version": "e.g., Android 13 (API 33, Build TP1A.220624.014) / iOS 17.6",
  "display_refresh_hz": 60,
  "battery_start_pct": 85,
  "thermal_status": "nominal_ambient_24C",
  "language_pack_version": "ne_NP-2026.01 (or Gboard Nepali pack version)",
  "measured_at_utc": "YYYY-MM-DDTHH:MM:SSZ",
  "hardware_metrics": {
    "memory_rss_mb": null,
    "memory_pss_mb": null,
    "battery_mah_per_5k_keys": null,
    "dictionary_size_bytes": null,
    "cold_start_p50_ms": null,
    "cold_start_p95_ms": null,
    "warm_open_p50_ms": null,
    "warm_open_p95_ms": null,
    "contextual_next_word_top1": null,
    "contextual_next_word_top3": null
  }
}
```

*(Leaving any field `null` or omitting it causes `evaluate.py` to emit `"NOT_MEASURED"` automatically.)*

---

## 5. Leakage & Contamination Prevention Rules

Contamination between training data and evaluation benchmarks invalidates every accuracy number. Akshar enforces four structural safeguards:

### 5.1 Repository & Pipeline Segregation
- Evaluation datasets live **exclusively** under `benchmarks/datasets/`.
- Dictionary build scripts, transliteration training pipelines, and n-gram builders (`tools/dict-pipeline/`, `corpus/`, `core/`) MUST NEVER read from `benchmarks/datasets/`.
- Benchmark files are strictly **read-only** during model development and hyperparameter tuning; tuning MUST use separate development/validation splits.

### 5.2 Pair-Level Leakage vs. Unigram Vocabulary Coverage (Critical Distinction)
Akshar explicitly distinguishes two very different concepts:

| Check | What It Tests | Policy |
| :--- | :--- | :--- |
| **Pair-Level / Sentence-Level Training Leakage** (`--training-pairs`) | Overlap between `(input, expected)` pairs or full sentence strings in `benchmarks/datasets/*.jsonl` and ANY supervised transliteration training table, spelling-correction pair corpus, or n-gram training sentence corpus. | **HARD FAILURE (0 overlap allowed).** Any single match fails `check_leakage.py` with exit code `1`. |
| **Unigram Dictionary Vocabulary Coverage** (`--vocab-file`) | Fraction of target Nepali Devanagari words (e.g., `नेपाल`, `नमस्ते`, `पोखरा`) that exist as standalone unigrams in the production Nepali lexicon. | **INFORMATIONAL ONLY (`vocab_coverage_ratio`).** Any usable Nepali keyboard dictionary naturally contains common Nepali words; this ratio is reported transparently to distinguish in-vocabulary vs. out-of-vocabulary performance and is NEVER conflated with supervised pair leakage. |

### 5.3 Automated Verification Gate (`check_leakage.py`)
Every PR modifying `benchmarks/datasets/` or linguistic training data MUST pass:

```bash
python3 benchmarks/tools/check_leakage.py \
  --training-pairs path/to/transliteration_train_pairs.tsv \
  --vocab-file path/to/ne_NP_unigrams.tsv
```

`check_leakage.py` enforces:
1. Exact SHA-256 checksum match between every `.jsonl` file and [`benchmarks/datasets/MANIFEST.json`](../benchmarks/datasets/MANIFEST.json).
2. Zero unregistered `.jsonl` files inside `benchmarks/datasets/`.
3. Exact item count and per-category count verification against `MANIFEST.json`.
4. Strict Unicode NFC compliance on every Devanagari and Latin field (including catching Unicode Composition Exclusions and decomposed nuktas).
5. Strict per-dataset schema invariants (including 1:1 sentence `word_alignments` reconstruction, `must_not_autocorrect` polarity checks, and `expected_codepoints` exact match for Unicode composition cases).
6. Zero duplicate IDs globally and zero duplicate normalized inputs within any dataset or category.
7. Strict cross-suite disjointness between frozen `0.1.0-seed` and expanded suites (`0.2.0-expanded`), ensuring zero shared IDs and zero exact-input overlap.
8. Zero overlap against all supplied `--training-pairs` files (JSONL, TSV, or CSV).

### 5.4 Human Linguist Review & Version Freezing
- Before promoting `0.1.0-seed` (`provisional_seed_awaiting_linguist_review`) to a reviewed release (`0.2.0+` / `1.0.0`), at least two independent native Nepali reviewers verify orthography, naturalness, regional balance, and `acceptable_alternatives`.
- Once a benchmark version is tagged, its SHA-256 digests are frozen permanently; corrections or additions increment the semantic version (`0.1.0-seed` → `0.2.0` → `1.0.0`) so historical comparisons remain strictly reproducible.

---

## 6. Reproducible Execution & Publication Workflow

1. **Verify dataset integrity & leakage:**
   ```bash
   python3 benchmarks/tools/check_leakage.py
   ```
2. **Run benchmark tooling unit tests:**
   ```bash
   python3 -B -m unittest -v benchmarks/tools/test_benchmark.py
   ```
3. **Evaluate an engine's prediction JSONL:**
   ```bash
   python3 benchmarks/tools/evaluate.py \
     --predictions path/to/engine_predictions.jsonl \
     --device-info path/to/device_info.json \
     --format markdown \
     --output benchmarks/reports/run_YYYYMMDD.md
   ```
4. **Publish honest side-by-side comparisons** using [`benchmarks/reports/REPORT_TEMPLATE.md`](../benchmarks/reports/REPORT_TEMPLATE.md), keeping all unmeasured fields explicitly labeled `NOT_MEASURED`.
