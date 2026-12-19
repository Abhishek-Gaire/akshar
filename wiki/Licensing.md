# Licensing & Third-Party Notices

**Akshar (अक्षर)** maintains strict, transparent separation between **Apache License 2.0 application/engine source code** and **openly licensed third-party libraries and linguistic data packs**.

> [!NOTE]
> This page summarizes Akshar's verified licensing structure for users and developers and is not formal legal advice. Canonical legal documents live in [`LICENSE`](https://github.com/Rajsitaula/akshar/blob/main/LICENSE), [`NOTICE`](https://github.com/Rajsitaula/akshar/blob/main/NOTICE), [`THIRD_PARTY_NOTICES.md`](https://github.com/Rajsitaula/akshar/blob/main/THIRD_PARTY_NOTICES.md), [`docs/LICENSING.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/LICENSING.md), and [`sdk/LICENSING.md`](https://github.com/Rajsitaula/akshar/blob/main/sdk/LICENSING.md). An interactive view is also available in the Android app under **Settings → About → Third-party licenses** (AboutLibraries).

---

## 1. Primary Source Code License (`Apache-2.0`)

Akshar's source code (Android `:app`, `:lib/*`, KMP `:core:nepali-linguistics`, `ios/`, `sdk/`, `tools/`, `benchmarks/tools/`, `website/`) is licensed under the **[Apache License, Version 2.0](https://github.com/Rajsitaula/akshar/blob/main/LICENSE)**.

### Upstream FlorisBoard Attribution & Contributor Notice
Akshar is an independent Apache-2.0 derivative of **[FlorisBoard](https://github.com/florisboard/florisboard)** (`Copyright 2020–2026 The FlorisBoard Contributors`, baseline commit **`2a44855c7fcce943a2d3b2092fe45808037ad258`**):
- All original FlorisBoard and AOSP copyright headers are preserved verbatim; modified upstream files carry `Modified 2026 by The Akshar Contributors` directly beneath (Apache-2.0 §4(b)).
- Full upstream Git history is intentionally preserved for transparent provenance. As a result, **historical FlorisBoard contributors appear in GitHub's contributor count alongside Akshar's contributors - this reflects upstream historical authorship only and does not imply they actively maintain, sponsor, or endorse Akshar.**
- Akshar maintains its own independent [AI-Assisted Development Policy](AI-Assisted-Development) (**Built with AI. Maintained by humans. Open to everyone.**) while fully respecting FlorisBoard's independent human-only upstream AI policy (never submitting AI-generated contributions upstream to `florisboard/florisboard`).

---

## 2. Code vs. Linguistic Data License Separation

Akshar never mixes copyleft dictionary rows into Apache-2.0 Kotlin or Swift source files. Every linguistic dataset is loaded cleanly at runtime from separable assets with SHA-256 `PROVENANCE.json` manifests:

| Component / Dataset | Path | Origin / Attribution | License | Separation & Notes |
| :--- | :--- | :--- | :--- | :--- |
| **Akshar Source & Built-In Starter Lexicons** | `core/nepali-linguistics/`, `app/`, `sdk/`, `ios/`, `website/`, `tools/` | The Akshar Contributors (+ FlorisBoard Contributors in derived Android files) | **`Apache-2.0`** | Includes provisional starter fallback (`1,575` Nepali words + `110` bigrams; ~400 English starter words). Zero LGPL rows compiled into code. |
| **Nepali Spellcheck Lexicon (`ne_NP`, 50,000 words)** | `app/src/main/assets/ime/dict/ne_NP/` | Madan Puraskar Pustakalaya (MPP), Nepal via LibreOffice Dictionaries | **`LGPL-2.1-only`** | **Separable runtime data pack.** Ships verbatim `LICENSE_LGPL-2.1.txt`, `README_ne_NP.txt`, `PROVENANCE.json`, AboutLibraries entries, and reproducible build script (`tools/dict-pipeline/build_dictionaries.py`). Frequencies provisional. |
| **SCOWL English Wordlist (`en_US`, 58,000 words)** | `app/src/main/assets/ime/dict/en_US/` & `data.json` | Kevin Atkinson & SCOWL Contributors (+ Ispell BSD affix) via LibreOffice | **SCOWL Permissive (`MIT`/BSD-style)** | Replaced unattributed upstream `data.json`; ships `README_en_US.txt`, `PROVENANCE.json`, and AboutLibraries entry. Frequencies provisional. |
| **Akshar Community Corpus & Benchmark Seeds** | `corpus/datasets/human-verified/`, `benchmarks/datasets/`, Akshar Lab exports | The Akshar Contributors & Community | **`CC0-1.0`** | Public domain dedication for original Nepali linguistic contributions and benchmark suites. |
| **Unicode CLDR v48 Emoji Data** | `app/src/main/assets/ime/media/emoji/*.txt` | Unicode, Inc. (1991–2026) | **`Unicode-3.0`** | Explicit AboutLibraries notice in `app/src/main/config/`. |
| **Leipzig Nepali Corpus Calibration (`20,493` frequencies + `12,000` bigrams)** | `tools/dict-pipeline/sources/nepali_extended/leipzig_nep_news_2020_100k_*.tsv.gz` -> `akshar_ne_v1.akd` | University of Leipzig Corpora Collection (`nep_news_2020_100K`) | **`CC-BY-4.0`** | Aggregate word frequencies and adjacent word-pair bigram weights only (zero raw sentences); AboutLibraries entry bundled. |
| **Extended Nepali Headword Vocabulary (`113,403` single words + `14` compounds + `9,966` MWEs)** | `tools/dict-pipeline/sources/nepali_extended/extended_*.txt.gz` -> `akshar_ne_v1.akd` | [`bikashpadhikari/nepali-brihat-sabdakosh-json`](https://github.com/bikashpadhikari/nepali-brihat-sabdakosh-json) (underlying: Nepal Academy's *Nepali Brihat Sabdakosh*, extracted from a third-party Android app) | **Unknown Data License** *(repo MIT covers code only; no written permission obtained)* | Strictly `word` field only (zero definitions, meanings, examples, grammar, or etymology). Integrated into offline `akshar_ne_v1.akd` by explicit project-owner decision (`2026-12-19`), recorded separately from verified licensing facts in [`PROVENANCE.json`](https://github.com/Rajsitaula/akshar/blob/main/app/src/main/assets/ime/dict/ne_NP/PROVENANCE.json). |

---

## 3. Software Dependencies Overview

All direct Maven, Cargo, and npm dependencies are verified in [`THIRD_PARTY_NOTICES.md`](https://github.com/Rajsitaula/akshar/blob/main/THIRD_PARTY_NOTICES.md) with **zero `-SNAPSHOT` artifacts**:

- **Android / KMP (`gradle/libs.versions.toml`):** AndroidX (`Activity`, `Compose BOM 2026.03.01`, `Core`, `Emoji2`, `Navigation`, `Room 2.8.4`, `Window`), Kotlin `2.3.20`, Coroutines, Serialization, Coil 3 (without network fetchers), Cache4k, AboutLibraries, JetPref, Compose Tooltip, Kotest, Turbine (`Apache-2.0`), and MaterialKolor (`MIT`).
- **Native / Rust (`:lib:native`):** `jni 0.21.1` (`Apache-2.0 OR MIT`) and locked permissive transitive crates (`MIT` / `Apache-2.0` / `Unlicense`).
- **Website & Akshar Lab (`website/package.json`):** Svelte, SvelteKit, `@sveltejs/adapter-node`, Vite, `pg`, Vitest (`MIT`), TypeScript (`Apache-2.0`) - deployed independently from mobile apps.
- **Icons & Docs:** AOSP drawables, Google Material Icons, Pictogrammers Material Icons (`Apache-2.0`); Contributor Covenant v2.1 (`CC BY 4.0`).

---

## 4. Completed Upstream Provenance Remediations & Permanent Exclusions

Both inherited upstream audit defects from FlorisBoard `2a44855c` have been **remediated**:
1. **Removed `han.sqlite3` (7.43 MB):** Removed in Phase 1 along with `HanShapeBasedLanguageProvider` due to conflicting GPL-3.0 / Apache-2.0 provenance and Boshiamy IP concerns (guarded permanently in CI).
2. **Replaced unattributed `ime/dict/data.json` (808 KB):** Replaced in Phase 2 with a reproducibly generated, license-audited SCOWL `en_US` wordlist and `PROVENANCE.json`.

**Permanently prohibited in Akshar:** `CC-BY-NC-*` / `CC-BY-ND-*` assets (e.g., Meta NLLB-200 weights), proprietary fonts (`Preeti.ttf`), proprietary keyboard databases, GPL/AGPL tables inside Apache-2.0 code, and raw scraped web prose.

For third-party SDK integrators choosing between **Path A (100% Apache-2.0 Code-Only)**, **Path B (Code + Full Dictionaries)**, and **Path C (Code + CC0/Custom Data)**, see [Akshar SDK](Akshar-SDK) and [`sdk/LICENSING.md`](https://github.com/Rajsitaula/akshar/blob/main/sdk/LICENSING.md).

---

## Related Wiki Pages & Source Links

- **Wiki:** [Upstream FlorisBoard](Upstream-FlorisBoard) · [Akshar SDK](Akshar-SDK) · [Akshar Corpus](Akshar-Corpus) · [AI-Assisted Development](AI-Assisted-Development)
- **Repository:** [`LICENSE`](https://github.com/Rajsitaula/akshar/blob/main/LICENSE) · [`NOTICE`](https://github.com/Rajsitaula/akshar/blob/main/NOTICE) · [`THIRD_PARTY_NOTICES.md`](https://github.com/Rajsitaula/akshar/blob/main/THIRD_PARTY_NOTICES.md) · [`docs/LICENSING.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/LICENSING.md)
