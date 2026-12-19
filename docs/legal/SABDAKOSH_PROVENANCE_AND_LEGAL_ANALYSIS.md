# Provenance Record & Legal Risk Analysis: `sabdakosh.json`

> [!IMPORTANT]
> **Status:** **BLOCKED FROM PUBLIC DISTRIBUTION (`redistribution_confirmed: false`).**  
> **Disclaimer:** This document is a technical provenance record and preliminary statutory research note for open-source license compliance. It is **not** formal legal advice. Before publishing any dataset derived from this source, obtain explicit written permission from **Nepal Academy (नेपाल प्रज्ञा-प्रतिष्ठान)** or formal legal sign-off from qualified Nepali intellectual property counsel.

---

## 1. Established Provenance

The locally processed `sabdakosh.json` file (31,342,339 bytes, 123,371 raw JSON records) has been traced to the following chain of custody:

| Field | Established Fact |
| :--- | :--- |
| **Upstream GitHub Repository** | [`bikashpadhikari/nepali-brihat-sabdakosh-json`](https://github.com/bikashpadhikari/nepali-brihat-sabdakosh-json) |
| **Repository License Scope** | The repository README explicitly states that its **MIT license covers the repository's code only**, and that the **dictionary's licensing is unknown**. |
| **Underlying Work** | **Nepali Brihat Sabdakosh (नेपाली बृहत् शब्दकोश)**, published by **Nepal Academy (नेपाल प्रज्ञा-प्रतिष्ठान)**. |
| **Intermediate Extraction Source** | Extracted from a third-party Android application. |
| **Local Processing Performed** | Processed locally under `.gitignore`d `local-datasets/sabdakosh/` via `tools/dict-pipeline/process_vocabulary.py` and `akd_compiler.py`, extracting strictly the `word` field (zero definitions, meanings, examples, grammar notes, or etymology) into NFC-normalized headwords (`113,403` single words, `14` compounds, `9,966` multi-word expressions) and a local evaluation `AKD1` v1 binary (`136,940` union words when merged with the verified 50,000-word MPP lexicon). |
| **Public Distribution Status** | **Quarantined locally (`redistribution_confirmed: false`).** Zero files, wordlists, or binaries derived from `sabdakosh.json` are committed to public Git or bundled into public APKs. |

---

## 2. Intended Scope vs. Original Dictionary

Akshar does **not** intend to reproduce, mirror, or distribute Nepal Academy's dictionary:

- **Extracted:** Strictly the `word` field (Devanagari headword strings), NFC Unicode normalized, validated, deduplicated, and sorted.
- **Excluded completely:** All definitions, meanings, usage examples, part-of-speech / grammatical annotations, etymologies, cross-references, and all other editorial content.
- **Frequency weights:** Generated strictly from independent, legally permitted open corpora - never copied from proprietary dictionaries.
- **Engineering purpose:** Expanding Akshar's offline vocabulary from 50,000 verified MPP words to ~136,000+ words primarily improves **vocabulary coverage, Romanized transliteration recall, and Devanagari spelling recognition** (local offline evaluation showed Romanized sentence accuracy rising from `86.67%` to `90.00%` and WER falling from `3.47%` to `2.78%` at `11.44 MB` JVM heap).

---

## 3. Statutory Analysis Under Nepal's Copyright Act, 2059 (2002)

Nepal's **Copyright Act, 2059 (2002)** (`प्रतिलिपि अधिकार ऐन, २०५९`) - aligned with the **Berne Convention (Article 2(5))** and **TRIPS Agreement (Article 10.2)** - draws an explicit distinction between raw uncopyrightable linguistic facts and protected compilations/databases:

### 3.1 Individual Words Are Not Copyrightable (Section 4)
Under **Section 4 (Non-availability of copyright protection)**, copyright does **not** extend to ideas, concepts, principles, or **"general data"** even when expressed, explained, or included inside a protected work. Individual words of the Nepali language (`नेपाल`, `काठमाडौं`, `अक्षर`, etc.) belong to the public linguistic commons and cannot be monopolized by any publisher.

### 3.2 Compilations and Databases Are Protected for Selection & Arrangement (Section 3(2))
Under **Section 3(2)**, copyright protects as original works:
- *"collections of works presented as original from the viewpoint of selection, presentation, collection, or expression"*, and
- *"data or database readable with or without support of machine"*.

Under **Section 6** and **Section 7**, the institutional rights holder (Nepal Academy for commissioned/published institutional works, subject to its governing statute and authorship agreements) holds exclusive economic rights of reproduction, distribution, adaptation, and communication to the public over the protected compilation.

### 3.3 Why Headword-Only Wholesale Extraction Still Carries Legal Risk Without Permission
Even though excluding all definitions and editorial prose eliminates literary-text reproduction, **two legal risks remain** if Akshar publicly redistributed a headword list extracted wholesale from `sabdakosh.json` without authorization:

1. **Selection Copyright Risk (Section 3(2)):** Lexicographers exercise editorial judgment when deciding which ~123,000 Nepali words, regional terms, compounds, and orthographic variants to include or exclude in *Nepali Brihat Sabdakosh*. Copying the entire headword inventory of one curated dictionary wholesale - even after alphabetical re-sorting and NFC normalization - could be challenged as reproducing a substantial part of the dictionary's protected **selection**.
2. **No Public Redistribution Exemption (Section 16) & Third-Party App Provenance:** **Section 16** permits only limited personal-use reproduction and explicitly bars copying substantial portions of books or databases in ways that prejudice economic rights. It does **not** authorize open-source GitHub publication or public APK distribution. In addition, the upstream JSON originated via extraction from a third-party Android app (which may carry separate app terms of service) and its GitHub repo explicitly disclaims any license over the dictionary data.

---

## 4. Akshar Policy & Concrete Next Steps

1. **Strict Quarantine Maintained:** Keep `sabdakosh.json` and all derived outputs under `.gitignore`d `local-datasets/` with `redistribution_confirmed: false`. Never commit them to `Rajsitaula/akshar` or ship them in public GitHub Releases APKs.
2. **No Laundering:** Never reuse this unlicensed extraction to synthesize "supposedly independent" public wordlists.
3. **Request Written Permission from Nepal Academy:** Submit the formal headword-only permission request drafted in [`docs/legal/NEPAL_ACADEMY_PERMISSION_REQUEST.md`](NEPAL_ACADEMY_PERMISSION_REQUEST.md). Because Akshar is a free, non-commercial, ad-free, open-source public-interest Nepali language initiative requesting headwords only (zero definitions) with full attribution, Nepal Academy is the exact proper institutional authority to grant clean permission.
4. **Keep Pipeline Ready:** Retain `tools/dict-pipeline/process_vocabulary.py`, `akd_compiler.py`, and the optional local-only `-Pakshar.localNepaliAkd` Gradle hook so any properly licensed dictionary (whether via written Nepal Academy permission or another verified open corpus) can be integrated reproducibly with zero architectural rework.
5. **Continue Clean-Room Public Dictionary Growth:** Public builds continue improving immediately using legally verified redistributable resources:
   - Verified 50,000-word Madan Puraskar Pustakalaya `ne_NP` (`LGPL-2.1-only`) compiled to `akshar_ne_v1.akd`
   - Verified 58,000-word SCOWL `en_US` (`SCOWL-Permissive`)
   - Independent human-verified `CC0-1.0` vocabulary, Romanized pairs, and sentence contributions via **Akshar Lab** and **Akshar Corpus**
   - Future audited open-licensed corpora (each individually license-verified before import).
