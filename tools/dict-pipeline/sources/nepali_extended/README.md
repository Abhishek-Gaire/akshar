# Extended Nepali Headword & Corpus Calibration Sources

This directory holds clean, deterministic, compressed build inputs compiled alongside the verified 50,000-word Madan Puraskar Pustakalaya (`ne_NP`, `LGPL-2.1-only`) base lexicon into `app/src/main/assets/ime/dict/ne_NP/akshar_ne_v1.akd`.

## Files & Provenance

| File | Entries | Contents | Provenance & License Status |
| :--- | ---: | :--- | :--- |
| `extended_headwords.txt.gz` | 113,403 | NFC-normalized Devanagari single headwords (`word` field only) | Extracted from [`bikashpadhikari/nepali-brihat-sabdakosh-json`](https://github.com/bikashpadhikari/nepali-brihat-sabdakosh-json) (underlying: **Nepal Academy's *Nepali Brihat Sabdakosh***, extracted from a third-party Android app). The upstream repository's MIT license covers its code only; the dictionary's data licensing is unknown and no formal written redistribution permission has been obtained. Zero definitions, meanings, examples, grammar annotations, or etymologies are included. |
| `extended_compounds.txt.gz` | 14 | NFC-normalized Devanagari hyphenated compound headwords (`word` field only) | Same provenance and strict headword-only scope as above. |
| `extended_mwe.txt.gz` | 9,966 | NFC-normalized Devanagari multi-word headword phrases (`word` field only) | Same provenance and strict headword-only scope as above. |
| `leipzig_nep_news_2020_100k_freq.tsv.gz` | 20,493 | Independent empirical word frequency counts (`word<TAB>count`) filtered to Akshar's lexicon | **University of Leipzig Corpora Collection** (`nep_news_2020_100K`, `CC-BY-4.0`). Aggregate counts only; zero raw sentences. |
| `leipzig_nep_news_2020_100k_bigrams.tsv.gz` | 12,000 | Independent empirical adjacent word-pair bigram weights (`prev<TAB>next<TAB>weight`) | **University of Leipzig Corpora Collection** (`nep_news_2020_100K`, `CC-BY-4.0`). Aggregate word-pair weights only; zero raw sentences. |

## Project Owner Integration Decision

Separately from the verified licensing facts recorded above: on **2026-12-19**, the project owner explicitly authorized integrating the normalized, headword-only (`word` field only) vocabulary into Akshar's offline `AKD1` predictive lexicon to improve Nepali typing coverage, transliteration recall, and spelling recognition, while permanently excluding all dictionary definitions and editorial content and calibrating weights from independent `CC-BY-4.0` corpus data.
