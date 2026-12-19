#!/usr/bin/env python3
# Copyright (C) 2026 The Akshar Contributors
# SPDX-License-Identifier: Apache-2.0
"""Reproducible vocabulary processing, normalization, and validation pipeline for Akshar.

Reads headwords from .txt, .json, .jsonl, .tsv, or .csv without modifying the source file,
extracting ONLY headword strings (never definitions or senses), normalizing canonical Unicode
Devanagari, expanding safe full-word slash variants, strictly validating Devanagari orthography,
and classifying accepted entries into single words, hyphenated compounds, and multi-word
expressions alongside full machine-readable and Markdown reports.

Uses only the Python 3 standard library (zero external dependencies).
"""

from __future__ import annotations

import argparse
import csv
import datetime
import hashlib
import json
import re
import sys
import unicodedata
from collections import Counter
from pathlib import Path
from typing import Any, Dict, Iterable, List, Optional, Sequence, Set, Tuple

# Legacy fake-vowel sequences found in older Nepali sources
FAKE_VOWEL_REPLACEMENTS: Tuple[Tuple[str, str], ...] = (
    ("अा", "आ"),
    ("अो", "ओ"),
    ("अौ", "औ"),
    ("अे", "ए"),
    ("अै", "ऐ"),
    ("एे", "ऐ"),
)

# Devanagari Unicode character classes (BMP U+0900..U+097F)
DEVANAGARI_BLOCK_START = 0x0900
DEVANAGARI_BLOCK_END = 0x097F
DEVANAGARI_EXT_START = 0xA8E0
DEVANAGARI_EXT_END = 0xA8FF

DEVANAGARI_HALANTA = 0x094D
DEVANAGARI_NUKTA = 0x093C
DEVANAGARI_AVAGRAHA = 0x093D
DEVANAGARI_OM = 0x0950
DEVANAGARI_LETTER_A = 0x0905
ZWJ_CP = 0x200D
ZWNJ_CP = 0x200C
ZWJ = "\u200d"
ZWNJ = "\u200c"

DEVANAGARI_CONSONANTS: Set[int] = (
    set(range(0x0915, 0x093A))
    | set(range(0x0958, 0x0960))
    | set(range(0x0979, 0x0980))
)
DEVANAGARI_INDEPENDENT_VOWELS: Set[int] = (
    set(range(0x0904, 0x0915))
    | {0x0960, 0x0961}
    | set(range(0x0972, 0x0978))
)
DEVANAGARI_LETTERS: Set[int] = (
    DEVANAGARI_CONSONANTS
    | DEVANAGARI_INDEPENDENT_VOWELS
    | {DEVANAGARI_OM}
)
DEVANAGARI_MATRAS: Set[int] = (
    {0x093A, 0x093B, 0x094E, 0x094F, 0x0962, 0x0963}
    | set(range(0x093E, 0x094D))
    | set(range(0x0955, 0x0958))
)
DEVANAGARI_SIGNS: Set[int] = {0x0900, 0x0901, 0x0902, 0x0903}
DEVANAGARI_VEDIC_MARKS: Set[int] = set(range(0x0951, 0x0955)) | set(range(0xA8E0, 0xA8F2))
DEVANAGARI_DIGITS: Set[int] = set(range(0x0966, 0x0970))
DEVANAGARI_PUNCT_DISALLOWED: Set[int] = {0x0964, 0x0965, 0x0970, 0x0971}

EXPLICIT_PUNCTUATION_CHARS: Set[str] = set("[]()+!.,;‘’\"'?{}*=_~`@#$%^&|\\<>।॥॰")

NUKTA_DECOMPOSITION: Dict[int, int] = {
    0x0929: 0x0928,
    0x0931: 0x0930,
    0x0934: 0x0933,
    0x0958: 0x0915,
    0x0959: 0x0916,
    0x095A: 0x0917,
    0x095B: 0x091C,
    0x095C: 0x0921,
    0x095D: 0x0922,
    0x095E: 0x092B,
    0x095F: 0x092F,
}
NUKTA_COMPOSITION: Dict[int, int] = {
    0x0928: 0x0929,
    0x0930: 0x0931,
    0x0933: 0x0934,
}

# Characters stripped as invisible clutter (excluding ZWJ/ZWNJ which are handled contextually)
INVISIBLE_STRIP_CHARS: Set[str] = {"\ufeff", "\u200b", "\u00ad"}
HEADER_COLUMN_NAMES: Set[str] = {"word", "headword", "lemma", "term", "entry", "token"}


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def contains_devanagari(text: str) -> bool:
    for ch in text:
        cp = ord(ch)
        if (DEVANAGARI_BLOCK_START <= cp <= DEVANAGARI_BLOCK_END) or (
            DEVANAGARI_EXT_START <= cp <= DEVANAGARI_EXT_END
        ):
            return True
    return False


def _is_combining_mark(cp: int) -> bool:
    return (
        cp in DEVANAGARI_SIGNS
        or cp == DEVANAGARI_NUKTA
        or cp in DEVANAGARI_MATRAS
        or cp == DEVANAGARI_HALANTA
        or cp in DEVANAGARI_VEDIC_MARKS
    )


def _mark_rank(cp: int) -> int:
    if cp == DEVANAGARI_NUKTA:
        return 0
    if cp == DEVANAGARI_HALANTA or cp in DEVANAGARI_MATRAS:
        return 1
    if cp in DEVANAGARI_SIGNS:
        return 2
    if cp in DEVANAGARI_VEDIC_MARKS:
        return 3
    return 1


def normalize_devanagari_marks(text: str) -> str:
    """Canonicalizes Devanagari combining-mark order identically to Kotlin's DevanagariUnicodeComposer."""
    if not contains_devanagari(text):
        return text

    decomposed: List[int] = []
    for ch in text:
        cp = ord(ch)
        base = NUKTA_DECOMPOSITION.get(cp)
        if base is not None:
            decomposed.append(base)
            decomposed.append(DEVANAGARI_NUKTA)
        else:
            decomposed.append(cp)

    n = len(decomposed)
    i = 0
    while i < n:
        if _is_combining_mark(decomposed[i]):
            j = i
            while j < n and _is_combining_mark(decomposed[j]):
                j += 1
            if j - i > 1:
                decomposed[i:j] = sorted(decomposed[i:j], key=_mark_rank)
            i = j
        else:
            i += 1

    out: List[str] = []
    k = 0
    while k < n:
        cp = decomposed[k]
        if k + 1 < n and decomposed[k + 1] == DEVANAGARI_NUKTA:
            composed = NUKTA_COMPOSITION.get(cp)
            if composed is not None:
                out.append(chr(composed))
                k += 2
                continue
        out.append(chr(cp))
        k += 1
    return "".join(out)


def _clean_joiners_in_token(token: str) -> str:
    """Keeps ZWJ/ZWNJ only when strictly medial inside a token and adjacent to Halant (U+094D)."""
    if ZWJ not in token and ZWNJ not in token:
        return token

    # Collapse consecutive joiners first (e.g. duplicate ZWJ after halant)
    collapsed: List[str] = []
    for ch in token:
        if ch in (ZWJ, ZWNJ) and collapsed and collapsed[-1] in (ZWJ, ZWNJ):
            continue
        collapsed.append(ch)

    cleaned: List[str] = []
    length = len(collapsed)
    for idx, ch in enumerate(collapsed):
        if ch in (ZWJ, ZWNJ):
            # Must be strictly medial and adjacent to Halant
            if idx == 0 or idx == length - 1:
                continue
            prev_is_halanta = ord(collapsed[idx - 1]) == DEVANAGARI_HALANTA
            next_is_halanta = ord(collapsed[idx + 1]) == DEVANAGARI_HALANTA
            if prev_is_halanta or next_is_halanta:
                cleaned.append(ch)
            # Stray joiner elsewhere is dropped
            continue
        cleaned.append(ch)
    return "".join(cleaned)


def normalize_entry(raw: str) -> str:
    """Applies Unicode NFC, whitespace/control cleanup, and canonical Devanagari normalization."""
    chars: List[str] = []
    for ch in raw:
        if ch in INVISIBLE_STRIP_CHARS:
            continue
        if ch in ("\t", "\r", "\n", "\u00a0"):
            chars.append(" ")
            continue
        cat = unicodedata.category(ch)
        if cat == "Cc":
            continue
        if cat == "Zs":
            chars.append(" ")
            continue
        chars.append(ch)

    s = "".join(chars)
    s = re.sub(r" +", " ", s).strip()
    if not s:
        return ""

    s = unicodedata.normalize("NFC", s)

    if contains_devanagari(s):
        for bad, good in FAKE_VOWEL_REPLACEMENTS:
            if bad in s:
                s = s.replace(bad, good)
        # Normalize en-dash inside Devanagari compounds to ASCII hyphen
        if "\u2013" in s:
            s = s.replace("\u2013", "-")
        # Normalize ASCII colon inside Devanagari words to Visarga
        if ":" in s:
            s = s.replace(":", "ः")
        s = normalize_devanagari_marks(s)

    # Clean ZWJ/ZWNJ within each space/hyphen delimited segment
    if ZWJ in s or ZWNJ in s:
        space_parts: List[str] = []
        for word_part in s.split(" "):
            if "-" in word_part:
                hyphen_parts = [_clean_joiners_in_token(hp) for hp in word_part.split("-")]
                space_parts.append("-".join(hyphen_parts))
            else:
                space_parts.append(_clean_joiners_in_token(word_part))
        s = " ".join(space_parts)

    return s


def _count_devanagari_syllables(word: str) -> int:
    """Estimates Devanagari akshara (syllable) count for distinguishing full words vs suffix fragments."""
    count = 0
    prev_halanta = False
    for ch in word:
        cp = ord(ch)
        if cp in (ZWJ_CP, ZWNJ_CP):
            continue
        if cp in DEVANAGARI_INDEPENDENT_VOWELS or cp == DEVANAGARI_OM:
            count += 1
            prev_halanta = False
        elif cp in DEVANAGARI_CONSONANTS:
            if not prev_halanta:
                count += 1
            prev_halanta = False
        elif cp == DEVANAGARI_HALANTA:
            prev_halanta = True
        else:
            prev_halanta = False
    return count


def validate_devanagari_token(token: str) -> Optional[str]:
    """Validates a single Devanagari word token (no spaces or hyphens). Returns None if valid, else reason."""
    if not token:
        return "empty"

    for ch in token:
        cp = ord(ch)
        if cp > 0xFFFF or (0xD800 <= cp <= 0xDFFF):
            return "non_bmp"

    for ch in token:
        cp = ord(ch)
        if ("0" <= ch <= "9") or (cp in DEVANAGARI_DIGITS):
            return "contains_digit"

    for ch in token:
        cp = ord(ch)
        if ch in EXPLICIT_PUNCTUATION_CHARS or cp in DEVANAGARI_PUNCT_DISALLOWED:
            return "contains_punctuation"

    has_letter = False
    prev_cp: Optional[int] = None
    last_idx = len(token) - 1

    for i, ch in enumerate(token):
        cp = ord(ch)

        if cp in (ZWJ_CP, ZWNJ_CP):
            if i == 0 or i == last_idx:
                return "dangling_joiner"
            prev_is_h = ord(token[i - 1]) == DEVANAGARI_HALANTA
            next_is_h = ord(token[i + 1]) == DEVANAGARI_HALANTA
            if not (prev_is_h or next_is_h):
                return "dangling_joiner"
            prev_cp = cp
            continue

        if not (DEVANAGARI_BLOCK_START <= cp <= DEVANAGARI_BLOCK_END):
            return "non_devanagari"

        if cp in DEVANAGARI_LETTERS:
            has_letter = True

        if i == 0 and (
            cp in DEVANAGARI_MATRAS
            or cp in DEVANAGARI_SIGNS
            or cp in DEVANAGARI_VEDIC_MARKS
            or cp in (DEVANAGARI_HALANTA, DEVANAGARI_NUKTA, DEVANAGARI_AVAGRAHA)
        ):
            return "leading_combining_mark"

        if cp == DEVANAGARI_HALANTA:
            if prev_cp == DEVANAGARI_HALANTA:
                return "double_halant"
            if prev_cp in DEVANAGARI_MATRAS:
                return "matra_plus_halant"
            # Allow halant after consonants, nukta, or अ (Kirat/Limbu glottal stop orthography)
            if prev_cp not in DEVANAGARI_CONSONANTS and prev_cp not in (DEVANAGARI_NUKTA, DEVANAGARI_LETTER_A):
                return "invalid_halant_sequence"
        elif cp in DEVANAGARI_MATRAS:
            if prev_cp == DEVANAGARI_HALANTA:
                return "halant_plus_matra"
            if prev_cp not in DEVANAGARI_CONSONANTS and prev_cp != DEVANAGARI_NUKTA:
                return "invalid_matra_sequence"
        elif cp == DEVANAGARI_NUKTA:
            if prev_cp not in DEVANAGARI_CONSONANTS:
                return "invalid_nukta_sequence"

        prev_cp = cp

    if not has_letter:
        return "no_devanagari_letter"
    return None


def validate_devanagari_compound(word: str) -> Optional[str]:
    """Validates a hyphenated Devanagari compound (no spaces)."""
    if not word:
        return "empty"
    if word.startswith("-") or word.endswith("-") or "--" in word:
        return "malformed_hyphen"
    parts = word.split("-")
    for part in parts:
        reason = validate_devanagari_token(part)
        if reason is not None:
            return reason
    return None


def validate_entry(entry: str) -> Optional[str]:
    """Validates a normalized single word, compound, or multi-word expression."""
    if not entry:
        return "empty"
    if "/" in entry:
        return "slash_abbreviation"

    words = entry.split(" ")
    for w in words:
        if not w:
            return "empty"
        if "-" in w:
            reason = validate_devanagari_compound(w)
        else:
            reason = validate_devanagari_token(w)
        if reason is not None:
            return reason
    return None


def _is_full_word_slash_group(parts: Sequence[str], allow_phrase_option: bool = False) -> bool:
    """Determines whether slash-separated parts are standalone full-word variants rather than suffix fragments."""
    if len(parts) < 2:
        return False
    if any(len(p) < 2 for p in parts):
        return False

    syllables: List[int] = []
    for p in parts:
        # Must look like a standalone Devanagari word (reject fragments containing spaces here)
        if " " in p:
            return False
        s_cnt = _count_devanagari_syllables(p)
        if s_cnt < 1:
            return False
        syllables.append(s_cnt)

    max_syl = max(syllables)
    min_syl = min(syllables)

    if allow_phrase_option:
        # Inside a multi-word phrase (e.g. "गहते डाँडो/पाखो", "डङ्का पिट्नु/बजाउनु"),
        # require each alternative to be a multi-character standalone word with >= 2 syllables
        # (or same syllable count as the head alternative).
        return min_syl >= 2 or (min_syl == max_syl and min_syl >= 1)

    # Single-word slash variants (e.g. "अठपरिया/अठपरी/अठपरे", "एवं/एवम्"):
    # Reject truncated suffix abbreviations such as "गलाइनु/नो" (4 vs 1 syl),
    # "प्रौढता/त्व" (3 vs 1 syl), "जिउँदोपन/पना" (5 vs 2 syl), "आजकल/काल" (4 vs 2 syl).
    if max_syl >= 2 and (min_syl / max_syl) < 0.65:
        return False
    return True


def expand_slash_variants(entry: str) -> Tuple[List[str], bool]:
    """Expands slash-separated full-word variants cleanly while preserving truncated suffix items unsplit.

    Returns (candidates, was_expanded).
    """
    if "/" not in entry:
        return [entry], False

    compact = re.sub(r" */ *", "/", entry).strip()
    if not compact:
        return [entry], False

    # Case 1: Single-word slash variants (no spaces anywhere, e.g. "अठपरिया/अठपरी/अठपरे", "गिजिजी /गिजिज्ज")
    if " " not in compact:
        parts = [p.strip() for p in compact.split("/") if p.strip()]
        if len(parts) >= 2 and _is_full_word_slash_group(parts, allow_phrase_option=False):
            return parts, True
        return [entry], False

    # Case 2: Whole-phrase slash variants where every side has spaces (e.g. "श्री पाँच/श्री ५")
    slash_sides = [side.strip() for side in entry.split("/")]
    if len(slash_sides) >= 2 and all(" " in side and len(side) >= 3 for side in slash_sides):
        return slash_sides, True

    # Case 3: Multi-word phrase with exactly one token carrying slash alternatives
    # (e.g. "झाँको/झ्याँको झार्नु", "जङ्गी परेट/परेठ/परेड")
    tokens = compact.split(" ")
    slash_indices = [idx for idx, tok in enumerate(tokens) if "/" in tok]
    if len(slash_indices) == 1:
        s_idx = slash_indices[0]
        alts = [a.strip() for a in tokens[s_idx].split("/") if a.strip()]
        if len(alts) >= 2 and _is_full_word_slash_group(alts, allow_phrase_option=True):
            expanded: List[str] = []
            for alt in alts:
                phrase_tokens = list(tokens)
                phrase_tokens[s_idx] = alt
                expanded.append(" ".join(phrase_tokens))
            return expanded, True

    return [entry], False


def iter_raw_headwords(
    input_path: Path,
    word_key: str = "word",
    word_column: Optional[int] = None,
) -> Iterable[Any]:
    """Streams raw headword values from .txt, .json, .jsonl, .tsv, or .csv without reading definitions."""
    suffix = input_path.suffix.lower()

    if suffix == ".json":
        with input_path.open("r", encoding="utf-8") as f:
            payload = json.load(f)
        if isinstance(payload, list):
            for item in payload:
                if isinstance(item, dict):
                    # Extract ONLY the headword field; never inspect or copy definitions/senses
                    yield item.get(word_key, "")
                else:
                    yield item
        elif isinstance(payload, dict):
            for list_key in ("words", "entries", "data", "items"):
                if isinstance(payload.get(list_key), list):
                    for item in payload[list_key]:
                        if isinstance(item, dict):
                            yield item.get(word_key, "")
                        else:
                            yield item
                    return
            for key in payload.keys():
                yield key
        else:
            raise ValueError(f"Unsupported JSON root type: {type(payload).__name__}")
        return

    if suffix in (".jsonl", ".ndjson"):
        with input_path.open("r", encoding="utf-8") as f:
            for line in f:
                stripped = line.strip()
                if not stripped:
                    continue
                item = json.loads(stripped)
                if isinstance(item, dict):
                    yield item.get(word_key, "")
                else:
                    yield item
        return

    if suffix == ".tsv":
        col_idx = 0 if word_column is None else word_column
        with input_path.open("r", encoding="utf-8") as f:
            first_data = True
            for raw_line in f:
                line = raw_line.replace("\ufeff", "").rstrip("\r\n")
                if line.lstrip().startswith("#"):
                    continue
                parts = line.split("\t")
                if first_data:
                    first_data = False
                    if parts and parts[col_idx].strip().lower() in HEADER_COLUMN_NAMES:
                        continue
                yield parts[col_idx] if col_idx < len(parts) else ""
        return

    if suffix == ".csv":
        with input_path.open("r", encoding="utf-8", newline="") as f:
            reader = csv.reader(f)
            col_idx = word_column
            first_row = True
            for row in reader:
                if not row:
                    yield ""
                    continue
                if first_row:
                    first_row = False
                    cleaned_hdr = [c.replace("\ufeff", "").strip().lower() for c in row]
                    if col_idx is None:
                        if word_key.lower() in cleaned_hdr:
                            col_idx = cleaned_hdr.index(word_key.lower())
                            continue
                        for name in HEADER_COLUMN_NAMES:
                            if name in cleaned_hdr:
                                col_idx = cleaned_hdr.index(name)
                                break
                        if col_idx is not None:
                            continue
                        col_idx = 0
                    elif cleaned_hdr[col_idx] in HEADER_COLUMN_NAMES:
                        continue
                assert col_idx is not None
                yield row[col_idx] if col_idx < len(row) else ""
        return

    # Default: plain text (.txt), one headword per line
    with input_path.open("r", encoding="utf-8") as f:
        for raw_line in f:
            line = raw_line.replace("\ufeff", "").rstrip("\r\n")
            if line.lstrip().startswith("#"):
                continue
            yield line


def _write_lines(path: Path, lines: Sequence[str]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8", newline="\n") as f:
        for line in lines:
            f.write(line + "\n")


def _write_json(path: Path, obj: object) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")


def _render_markdown_report(report: Dict[str, Any]) -> str:
    lines = [
        "# Akshar Vocabulary Processing Report",
        "",
        f"- **Generated (UTC):** `{report['generated_date_utc']}`",
        f"- **Input filename:** `{report['input_filename']}`",
        f"- **Input SHA-256:** `{report['input_sha256']}`",
        f"- **Input size (bytes):** `{report['input_bytes']:,}`",
        f"- **Redistribution confirmed:** `{str(report['redistribution_confirmed']).lower()}`",
        f"- **License status:** `{report['license_status']}`",
        "",
        "## Summary Counts",
        "",
        "| Metric | Count |",
        "| --- | ---: |",
        f"| Total raw records | {report['total_raw_records']:,} |",
        f"| Slash-expanded source records | {report['slash_expanded_records']:,} |",
        f"| Slash-expanded candidate tokens | {report['slash_expanded_tokens']:,} |",
        f"| Total candidates evaluated | {report['total_candidates_evaluated']:,} |",
        f"| Normalized entries (changed by cleanup) | {report['normalized_count']:,} |",
        f"| Duplicates removed | {report['duplicate_count']:,} |",
        f"| Accepted total | {report['accepted_total']:,} |",
        f"| Single words (`single_words.txt`) | {report['single_words_count']:,} |",
        f"| Hyphenated compounds (`compounds.txt`) | {report['compounds_count']:,} |",
        f"| Multi-word expressions (`multi_word_expressions.txt`) | {report['multi_word_expressions_count']:,} |",
        f"| Rejected total (`rejected.tsv`) | {report['rejected_total']:,} |",
        f"| Accepted entries preserving ZWJ/ZWNJ | {report['zwj_zwnj_preserved_count']:,} |",
        "",
        "## Rejected Breakdown by Reason",
        "",
        "| Reason | Count |",
        "| --- | ---: |",
    ]
    rejected_by_reason = report.get("rejected_by_reason", {})
    if rejected_by_reason:
        for reason, count in sorted(rejected_by_reason.items(), key=lambda kv: (-kv[1], kv[0])):
            lines.append(f"| `{reason}` | {count:,} |")
    else:
        lines.append("| *(none)* | 0 |")
    lines.append("")
    return "\n".join(lines)


def process_vocabulary(
    input_path: Path,
    output_dir: Path,
    word_key: str = "word",
    word_column: Optional[int] = None,
    redistribution_confirmed: bool = False,
) -> Dict[str, Any]:
    """Processes an input headword file and writes classified vocabularies, reports, and provenance template."""
    input_sha256 = sha256_file(input_path)
    input_bytes = input_path.stat().st_size

    total_raw_records = 0
    slash_expanded_records = 0
    slash_expanded_tokens = 0
    normalized_count = 0
    duplicate_count = 0
    rejected_entries: List[Tuple[str, str]] = []
    rejected_by_reason: Counter[str] = Counter()

    seen_accepted: Set[str] = set()
    single_words: List[str] = []
    compounds: List[str] = []
    multi_word_expressions: List[str] = []

    for raw_item in iter_raw_headwords(input_path, word_key=word_key, word_column=word_column):
        total_raw_records += 1
        if not isinstance(raw_item, str):
            reason = "non_string_record"
            rejected_entries.append((str(raw_item), reason))
            rejected_by_reason[reason] += 1
            continue

        normalized = normalize_entry(raw_item)
        record_was_normalized = normalized != raw_item

        candidates, was_expanded = expand_slash_variants(normalized)
        if was_expanded:
            slash_expanded_records += 1
            slash_expanded_tokens += len(candidates)

        if record_was_normalized:
            normalized_count += 1

        for cand in candidates:
            cand_norm = normalize_entry(cand) if was_expanded else cand
            reason = validate_entry(cand_norm)
            if reason is not None:
                raw_label = raw_item.replace("\t", " ").replace("\r", " ").replace("\n", " ")
                if was_expanded:
                    raw_label = f"{raw_label} -> {cand_norm}"
                rejected_entries.append((raw_label, reason))
                rejected_by_reason[reason] += 1
                continue

            if cand_norm in seen_accepted:
                duplicate_count += 1
                continue

            seen_accepted.add(cand_norm)
            if " " in cand_norm:
                multi_word_expressions.append(cand_norm)
            elif "-" in cand_norm:
                compounds.append(cand_norm)
            else:
                single_words.append(cand_norm)

    single_words.sort(key=lambda w: w.encode("utf-8"))
    compounds.sort(key=lambda w: w.encode("utf-8"))
    multi_word_expressions.sort(key=lambda w: w.encode("utf-8"))

    zwj_zwnj_preserved_count = sum(
        1
        for w in (single_words + compounds + multi_word_expressions)
        if (ZWJ in w or ZWNJ in w)
    )

    output_dir.mkdir(parents=True, exist_ok=True)
    single_path = output_dir / "single_words.txt"
    compounds_path = output_dir / "compounds.txt"
    mwes_path = output_dir / "multi_word_expressions.txt"
    rejected_path = output_dir / "rejected.tsv"
    report_json_path = output_dir / "processing_report.json"
    report_md_path = output_dir / "processing_report.md"
    provenance_path = output_dir / "PROVENANCE_TEMPLATE.json"

    _write_lines(single_path, single_words)
    _write_lines(compounds_path, compounds)
    _write_lines(mwes_path, multi_word_expressions)

    with rejected_path.open("w", encoding="utf-8", newline="\n") as f:
        f.write("raw_entry\treason\n")
        for raw_entry, reason in rejected_entries:
            f.write(f"{raw_entry}\t{reason}\n")

    today_utc = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%d")
    license_status = "CONFIRMED_OPEN" if redistribution_confirmed else "UNCONFIRMED_DO_NOT_DISTRIBUTE"
    accepted_total = len(single_words) + len(compounds) + len(multi_word_expressions)
    rejected_total = len(rejected_entries)
    total_candidates_evaluated = total_raw_records - slash_expanded_records + slash_expanded_tokens

    report: Dict[str, Any] = {
        "schema_version": "1.0",
        "generated_date_utc": today_utc,
        "input_filename": input_path.name,
        "input_bytes": input_bytes,
        "input_sha256": input_sha256,
        "redistribution_confirmed": redistribution_confirmed,
        "license_status": license_status,
        "total_raw_records": total_raw_records,
        "slash_expanded_records": slash_expanded_records,
        "slash_expanded_tokens": slash_expanded_tokens,
        "total_candidates_evaluated": total_candidates_evaluated,
        "normalized_count": normalized_count,
        "duplicate_count": duplicate_count,
        "accepted_total": accepted_total,
        "single_words_count": len(single_words),
        "compounds_count": len(compounds),
        "multi_word_expressions_count": len(multi_word_expressions),
        "rejected_total": rejected_total,
        "rejected_by_reason": dict(sorted(rejected_by_reason.items())),
        "zwj_zwnj_preserved_count": zwj_zwnj_preserved_count,
    }

    _write_json(report_json_path, report)
    report_md_path.write_text(_render_markdown_report(report), encoding="utf-8")

    provenance_template: Dict[str, Any] = {
        "schema_version": "1.0",
        "generated_date_utc": today_utc,
        "generator": "tools/dict-pipeline/process_vocabulary.py",
        "redistribution_confirmed": redistribution_confirmed,
        "license_status": license_status,
        "warning": (
            "Verified open redistribution."
            if redistribution_confirmed
            else "DO NOT COMMIT OR DISTRIBUTE: Redistribution rights are UNCONFIRMED. Local evaluation only."
        ),
        "source": {
            "filename": input_path.name,
            "bytes": input_bytes,
            "sha256": input_sha256,
            "definitions_copied": False,
        },
        "outputs": {
            "single_words.txt": {
                "sha256": sha256_file(single_path),
                "bytes": single_path.stat().st_size,
                "entries": len(single_words),
            },
            "compounds.txt": {
                "sha256": sha256_file(compounds_path),
                "bytes": compounds_path.stat().st_size,
                "entries": len(compounds),
            },
            "multi_word_expressions.txt": {
                "sha256": sha256_file(mwes_path),
                "bytes": mwes_path.stat().st_size,
                "entries": len(multi_word_expressions),
            },
            "rejected.tsv": {
                "sha256": sha256_file(rejected_path),
                "bytes": rejected_path.stat().st_size,
                "entries": rejected_total,
            },
        },
    }
    _write_json(provenance_path, provenance_template)

    return report


def parse_args(argv: Optional[Sequence[str]] = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Normalize, validate, deduplicate, and classify Nepali vocabulary headwords."
    )
    parser.add_argument(
        "--input",
        type=Path,
        required=True,
        help="Path to input vocabulary file (.txt, .json, .jsonl, .tsv, .csv).",
    )
    parser.add_argument(
        "--output-dir",
        type=Path,
        required=True,
        help="Directory to write classified outputs, reports, and PROVENANCE_TEMPLATE.json.",
    )
    parser.add_argument(
        "--word-key",
        type=str,
        default="word",
        help="JSON object key containing the headword (default: 'word').",
    )
    parser.add_argument(
        "--word-column",
        type=int,
        default=None,
        help="0-based column index for .tsv/.csv inputs (auto-detected by default).",
    )
    parser.add_argument(
        "--redistribution-confirmed",
        action="store_true",
        help="Mark redistribution rights as confirmed (default: false / UNCONFIRMED_DO_NOT_DISTRIBUTE).",
    )
    return parser.parse_args(argv)


def main(argv: Optional[Sequence[str]] = None) -> int:
    args = parse_args(argv)
    if not args.input.exists():
        print(f"[ERROR] Input file does not exist: {args.input}", file=sys.stderr)
        return 1

    report = process_vocabulary(
        input_path=args.input,
        output_dir=args.output_dir,
        word_key=args.word_key,
        word_column=args.word_column,
        redistribution_confirmed=args.redistribution_confirmed,
    )
    print(
        f"[OK] Processed {report['total_raw_records']:,} raw records -> "
        f"{report['accepted_total']:,} accepted "
        f"({report['single_words_count']:,} single, {report['compounds_count']:,} compounds, "
        f"{report['multi_word_expressions_count']:,} MWEs), "
        f"{report['duplicate_count']:,} duplicates, {report['rejected_total']:,} rejected "
        f"[redistribution_confirmed={str(report['redistribution_confirmed']).lower()}]"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
