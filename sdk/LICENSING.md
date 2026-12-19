<!--
  Copyright (C) 2026 The Akshar Contributors

  Licensed under the Apache License, Version 2.0 (the "License");
  you may not use this file except in compliance with the License.
  You may obtain a copy of the License at

  http://www.apache.org/licenses/LICENSE-2.0

  Unless required by applicable law or agreed to in writing, software
  distributed under the License is distributed on an "AS IS" BASIS,
  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
  See the License for the specific language governing permissions and
  limitations under the License.
-->

# Akshar SDK Licensing & Data Separation Guide

Akshar strictly separates **source code licensing** from **optional bundled linguistic dictionary data licensing**. This separation allows open-source apps, F-Droid packages, academic tools, and commercial/App Store applications to embed **Akshar SDK** with complete legal clarity.

> [!NOTE]
> This guide summarizes Akshar's license boundaries for engineers and integrators. It is **not** formal legal advice; consult qualified legal counsel if your organization has specific compliance questions. For the full repository-wide provenance audit, see [`docs/LICENSING.md`](../docs/LICENSING.md), [`docs/DATA_SOURCES.md`](../docs/DATA_SOURCES.md), [`LICENSE`](../LICENSE), [`NOTICE`](../NOTICE), and [`THIRD_PARTY_NOTICES.md`](../THIRD_PARTY_NOTICES.md).

---

## 1. Quick License Breakdown: Code vs. Dictionary Data

| Component | Artifact / Path | License (SPDX) | Bundled Inside SDK Code? | Commercial & Proprietary Embedding? |
| :--- | :--- | :--- | :---: | :--- |
| **Akshar SDK Engine Code** | `:core:nepali-linguistics` (`org.akshar.linguistics.*`), `NepaliLinguisticsKit.xcframework`, `sdk/**`, `ios/**` | **`Apache-2.0`** | **Yes** | **Yes** - retain `LICENSE`, `NOTICE`, copyright headers, and modification notices (Apache-2.0 §4). |
| **Built-in Starter Lexicons** | `NepaliCoreLexicon.default()` (~1.5k–2.5k entries in `NepaliLexiconData.kt`) & `EnglishWordEngine.builtIn()` (~400 entries in `EnglishStarterWords.kt`) | **`Apache-2.0`** | **Yes** (compiled into KMP core) | **Yes** - original Akshar starter data authored under Apache-2.0; zero LGPL content is ever pasted into source files. |
| **Bundled Nepali Dictionary Pack** *(Optional)* | `akshar_ne_v1.tsv` (derived from LibreOffice / Madan Puraskar Pustakalaya `ne_NP` Hunspell Release 1.1) | **`LGPL-2.1-only`** *(Separable Data Pack)* | **No** (runtime-loaded TSV asset) | **Conditional** - see §2.1 below. Ship strictly as a separable runtime data pack with `LICENSE_LGPL-2.1.txt`, MPP attribution, and source availability, **or omit it** and load your own/CC0 wordlist. |
| **Bundled English Dictionary Pack** *(Optional)* | `akshar_en_v1.tsv` (derived from SCOWL `en_US` Size 60 + Ispell BSD affix via LibreOffice) | **SCOWL Permissive (`MIT` / BSD-style)** | **No** (runtime-loaded TSV asset) | **Yes** - retain SCOWL/Ispell attribution (`README_en_US.txt` / `PROVENANCE.json`). |
| **Akshar Community Corpus & Wordlist Additions** *(Planned / Ongoing)* | Community-contributed Nepali wordlists & additions | **`CC0-1.0`** *(Public Domain Dedication)* | **No** (runtime-loaded TSV asset) | **Yes** - zero copyleft or attribution restrictions (attribution still appreciated). |

---

## 2. Detailed Component Rules

### 2.1 LibreOffice / MPP Nepali Dictionary (`akshar_ne_v1.tsv` - `LGPL-2.1-only`)

- **Upstream Origin:** Madan Puraskar Pustakalaya (MPP), Patan Dhoka, Lalitpur, Nepal - Nepali Hunspell `ne_NP` Release 1.1 (`2006-10-17`), distributed via LibreOffice `dictionaries/ne_NP` (`tools/dict-pipeline/sources.json`).
- **Strict Boundary Rule:** Akshar **never** compiles or embeds `ne_NP.dic` / `akshar_ne_v1.tsv` rows inside `Apache-2.0` Kotlin or Swift source files. The dictionary is loaded exclusively at runtime from an external TSV asset via `AksharDictionaryLoader.loadNepaliLexicon(...)`.
- **If you bundle `akshar_ne_v1.tsv` in your application, you MUST:**
  1. Keep `akshar_ne_v1.tsv` cleanly separated from your application source/binary as a standalone data resource (e.g., `assets/dict/ne_NP/` on Android or a resource folder inside your iOS bundle).
  2. Include the full verbatim **`LGPL-2.1`** license text (`LICENSE_LGPL-2.1.txt`), **`README_ne_NP.txt`**, and **`PROVENANCE.json`** crediting Madan Puraskar Pustakalaya and its contributors.
  3. Surface the LGPL-2.1 notice and MPP attribution in your app's Open-Source Licenses / About UI.
  4. Provide access to the corresponding unmodified `.dic`/`.aff` source files and deterministic build script (`tools/dict-pipeline/build_dictionaries.py`) - e.g., by linking to the pinned Akshar repository release tag or hosting a source archive.
- **Note for Proprietary / iOS App Store Integrators:** Loading `akshar_ne_v1.tsv` as a plain UTF-8 data file at runtime does not statically link LGPL code into your Mach-O/APK binary, which avoids LGPL static-linking conflicts with App Store distribution. However, if your organization enforces a blanket "zero LGPL artifacts (even data)" policy, use **Integration Path A (Code-Only)** or **Integration Path C (Code + CC0-1.0 / Custom Lexicon)** below.

### 2.2 SCOWL English Dictionary (`akshar_en_v1.tsv` - SCOWL Permissive)

- **Upstream Origin:** SCOWL `en_US` Size 60 (`2020.12.07`) by Kevin Atkinson (incorporating Alan Beale's 12Dicts/ENABLE and Geoff Kuenning's BSD-licensed Ispell `en_US.aff`), distributed via LibreOffice `dictionaries/en`.
- **Obligations:** Permissive MIT/BSD-style terms. Retain `README_en_US.txt` / SCOWL copyright notices and `PROVENANCE.json` in your third-party attributions. Fully compatible with Apache-2.0, F-Droid, Google Play, Apple App Store, and proprietary software.

### 2.3 Akshar Community Corpus (`CC0-1.0`)

- **Purpose:** Community-contributed Nepali vocabulary (modern everyday terms, regional Nepal geography, contemporary idioms, and benchmarked additions) is dedicated under **`CC0-1.0`** (Public Domain Dedication) so any downstream developer - open-source or commercial - can bundle or adapt Akshar community wordlists with zero copyleft overhead.
- **Usage:** Loaded identically through `AksharDictionaryLoader.loadNepaliLexicon(...)` or merged via `tools/dict-pipeline/build_dictionaries.py --extra-nepali`.

### 2.4 Strictly Excluded & Prohibited Assets

To protect downstream integrators, Akshar SDK and official Akshar dictionary builds **permanently exclude**:

- **Proprietary fonts (`Preeti.ttf`):** Never bundled. `PreetiUnicodeConverter` is an independent clean-room algorithmic encoding converter under Apache-2.0.
- **Non-commercial ML weights (`CC BY-NC-*`):** e.g., Meta NLLB-200 is strictly forbidden because non-commercial clauses break open-source and commercial downstream reuse.
- **GPL-3.0 / AGPL-3.0 tables or unattributed wordlists:** Upstream FlorisBoard's `han.sqlite3` (GPL-3.0 conflict) and unattributed `data.json` are excluded/replaced.

---

## 3. How Third-Party Integrators Can Ship Cleanly

Choose the integration path that matches your application's licensing policy:

### Path A - Code-Only (`100% Apache-2.0`, Zero External Dictionaries)

Best for: text editors, search normalizers, Bikram Sambat utilities, Preeti converters, or apps with strict permissive-only corporate compliance.

1. Depend only on `:core:nepali-linguistics` (JVM/Android) or `NepaliLinguisticsKit.xcframework` (iOS).
2. Do **not** bundle `akshar_ne_v1.tsv` or `akshar_en_v1.tsv`.
3. Use `DevanagariUnicodeComposer`, `DevanagariDeletionEngine`, `BakamanKeyMapper`, `BikramSambatCalendar`, `PreetiUnicodeConverter`, `NepaliSnippets`, and optionally the Apache-2.0 built-in starter lexicons (`NepaliCoreLexicon.default()`, `EnglishWordEngine.builtIn()`).
4. **Compliance checklist:** Include Akshar's Apache-2.0 [`LICENSE`](../LICENSE) and [`NOTICE`](../NOTICE) in your app's notices. Zero LGPL obligations apply.

### Path B - Code + Full Akshar Dictionaries (`Apache-2.0` Code + `LGPL-2.1` Nepali Data + `SCOWL Permissive` English Data)

Best for: open-source keyboards, F-Droid apps, and products wanting full out-of-the-box Nepali (~40k+ expanded forms) and English coverage immediately.

1. Depend on `:core:nepali-linguistics` / `NepaliLinguisticsKit.xcframework`.
2. Bundle `akshar_ne_v1.tsv` and `akshar_en_v1.tsv` as separate runtime assets and load them via `AksharDictionaryLoader.loadNepaliLexicon(...)` and `EnglishWordEngine.fromTsv(...)`.
3. **Compliance checklist:**
   - Include Apache-2.0 `LICENSE` + `NOTICE`.
   - Include `LICENSE_LGPL-2.1.txt`, `README_ne_NP.txt`, and `ne_NP/PROVENANCE.json` (plus source link/offer for `ne_NP.dic`/`.aff` and `tools/dict-pipeline/build_dictionaries.py`).
   - Include `README_en_US.txt` and `en_US/PROVENANCE.json` for SCOWL.
   - Display all notices in your application's Third-Party Licenses screen.

### Path C - Code + `CC0-1.0` / Custom / Proprietary Dictionary (`Apache-2.0` + Your Data)

Best for: commercial Nepali apps, institutional spellcheckers, or publishers supplying their own domain dictionary without LGPL data packs.

1. Depend on `:core:nepali-linguistics` / `NepaliLinguisticsKit.xcframework`.
2. Supply your own `akshar-dict-v1` TSV (or Akshar `CC0-1.0` community wordlists) at runtime via `AksharDictionaryLoader.loadNepaliLexicon(tsv, base = NepaliCoreLexicon.default())`.
3. **Compliance checklist:** Include Apache-2.0 `LICENSE` + `NOTICE` (plus whatever license terms apply to your own data). Zero LGPL obligations apply.

---

## 4. Upstream Attribution Reminder

When redistributing **Akshar SDK** (`:core:nepali-linguistics`), retain the copyright header (`Copyright (C) 2026 The Akshar Contributors`) and Apache-2.0 [`LICENSE`](../LICENSE). Note that `:core:nepali-linguistics` was authored from scratch for Akshar (it contains no FlorisBoard UI code); however, if you also reuse Android IME modules from `:app` or `:lib:*`, preserve all upstream FlorisBoard copyright headers and [`NOTICE`](../NOTICE) entries per Apache-2.0 §4.
