# Extended Nepali Headword, Word-Form & Corpus Calibration Sources

This directory holds clean, deterministic, compressed build inputs compiled alongside the verified 50,000-word Madan Puraskar Pustakalaya (`ne_NP`, `LGPL-2.1-only`) base lexicon into `app/src/main/assets/ime/dict/ne_NP/akshar_ne_v1.akd` (`193,423` merged Nepali words, `8,324` MWE/bigram heads).

## Files & Provenance

| File | Entries | Contents | Provenance & License Status |
| :--- | ---: | :--- | :--- |
| `extended_headwords.txt.gz` | 113,403 | NFC-normalized Devanagari single headwords (`word` field only) | Extracted from [`bikashpadhikari/nepali-brihat-sabdakosh-json`](https://github.com/bikashpadhikari/nepali-brihat-sabdakosh-json) (underlying: **Nepal Academy's *Nepali Brihat Sabdakosh***, extracted from a third-party Android app). The upstream repository's MIT license covers its code only; the dictionary's data licensing is unknown and no formal written redistribution permission has been obtained. Zero definitions, meanings, examples, grammar annotations, or etymologies are included. |
| `extended_definition_words.txt.gz` | 61,010 | NFC-normalized Devanagari single word forms appearing in definition text (`word` field only; `4,527` already in the 50k MPP base, `56,483` new to `akshar_ne_v1.akd`) | Same provenance as `extended_headwords.txt.gz` (underlying: **Nepal Academy's *Nepali Brihat Sabdakosh***; data license unknown, no formal written redistribution permission obtained). Contains strictly single word forms (such as inflected forms `रामले`, `रामबाट`, `रामद्वारा`); zero definitions, sentences, examples, or editorial prose are included. Excluded from official F-Droid pure-FOSS builds (`--foss-only`). |
| `extended_compounds.txt.gz` | 14 | NFC-normalized Devanagari hyphenated compound headwords (`word` field only) | Same provenance and strict word-only scope as above. |
| `extended_mwe.txt.gz` | 9,966 | NFC-normalized Devanagari multi-word headword phrases (`word` field only) | Same provenance and strict word-only scope as above. |
| `leipzig_nep_news_2020_100k_freq.tsv.gz` | 20,493 | Independent empirical word frequency counts (`word<TAB>count`) filtered to Akshar's lexicon | **University of Leipzig Corpora Collection** (`nep_news_2020_100K`, `CC-BY-4.0`). Aggregate counts only; zero raw sentences. |
| `leipzig_nep_news_2020_100k_bigrams.tsv.gz` | 12,000 | Independent empirical adjacent word-pair bigram weights (`prev<TAB>next<TAB>weight`) | **University of Leipzig Corpora Collection** (`nep_news_2020_100K`, `CC-BY-4.0`). Aggregate word-pair weights only; zero raw sentences. |

## Project Owner Integration Decisions

Separately from the verified licensing facts recorded above (and without claiming the data is openly licensed):
- **2026-12-19:** The project owner explicitly authorized integrating the normalized, headword-only (`word` field only) vocabulary (`extended_headwords.txt.gz`, `extended_compounds.txt.gz`, `extended_mwe.txt.gz`) into Akshar's offline `AKD1` predictive lexicon to improve Nepali typing coverage, transliteration recall, and spelling recognition, while permanently excluding all dictionary definitions and editorial content and calibrating weights from independent `CC-BY-4.0` corpus data.
- **2026-12-22:** The project owner explicitly authorized appending normalized, deduplicated single word forms that appear inside the dictionary's definition text (`extended_definition_words.txt.gz`, word forms only, zero definitions) to improve coverage of everyday inflected Nepali word forms. Both decisions are tracked openly as an owner-approved compliance exception and all four unknown-license `extended_*.txt.gz` archives are excluded from official F-Droid pure-FOSS builds (`--foss-only`).
