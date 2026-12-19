#!/usr/bin/env python3
# Copyright (C) 2026 The Akshar Contributors
# SPDX-License-Identifier: Apache-2.0
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
"""Akshar (अक्षर) Reproducible Multi-Format Corpus Pipeline.

Pure Python 3 standard-library CLI (zero pip dependencies) for importing,
normalizing, PII-filtering, validating, merging, and exporting Akshar Corpus
datasets and offline dictionary packages compatible with
`tools/dict-pipeline/build_dictionaries.py` and `AksharDictionaryLoader`.

Subcommands:
  import          Ingest CSV, TSV, JSON, JSONL, or TXT into normalized JSONL + manifest.
  validate        Validate schemas, manifests, SHA-256, NFC, PII, and tier separation.
  merge           Merge approved datasets under strict tier & license policies.
  export-package  Export akshar-dict-v1 TSV + package_manifest.json with rollback metadata.
"""

from __future__ import annotations

import argparse
import csv
import datetime
import hashlib
import json
import os
import re
import sys
import unicodedata
from pathlib import Path
from typing import Any, Dict, Iterable, List, Optional, Sequence, Set, Tuple

# ---------------------------------------------------------------------------
# Constants, Registries, and Character Classes
# ---------------------------------------------------------------------------

SCHEMA_VERSION = "1.0"
DRAFT_2020_12_URI = "https://json-schema.org/draft/2020-12/schema"

FLAG_NONE = 0
FLAG_OFFENSIVE = 1 << 0  # Bit 0 (1): suppress unsolicited suggestions; never censors explicit typing
FLAG_VARIANT = 1 << 1    # Bit 1 (2): accepted secondary living Nepali orthographic variant

TIER_RANK: Dict[str, int] = {
    "human-verified": 4,
    "imported": 3,
    "generated": 2,
    "experimental": 1,
}
PROVISIONAL_TIERS: Set[str] = {"generated", "experimental"}
VALID_TIERS: Set[str] = set(TIER_RANK.keys())

TIER_TO_DEFAULT_STATUS: Dict[str, str] = {
    "human-verified": "human-verified",
    "imported": "imported-upstream-verified",
    "generated": "provisional-generated",
    "experimental": "experimental-draft",
}

VALID_DATASET_TYPES: Set[str] = {
    "vocabulary",
    "romanized_pair",
    "sentence_pair",
    "ngram",
    "correction_pair",
    "normalization",
    "mixed",
}

# Allowed Open License Registry (OSI/FSF/CC/Unicode compatible; excludes NC/ND/proprietary)
ALLOWED_LICENSES: Dict[str, Dict[str, Any]] = {
    "CC0-1.0": {"spdx": "CC0-1.0", "copyleft": None, "rank": 0},
    "MIT": {"spdx": "MIT", "copyleft": None, "rank": 1},
    "SCOWL-Permissive": {"spdx": "MIT", "copyleft": None, "rank": 1},
    "BSD-2-Clause": {"spdx": "BSD-2-Clause", "copyleft": None, "rank": 1},
    "BSD-3-Clause": {"spdx": "BSD-3-Clause", "copyleft": None, "rank": 1},
    "Apache-2.0": {"spdx": "Apache-2.0", "copyleft": None, "rank": 2},
    "Unicode-3.0": {"spdx": "Unicode-3.0", "copyleft": None, "rank": 2},
    "CC-BY-4.0": {"spdx": "CC-BY-4.0", "copyleft": None, "rank": 3},
    "LGPL-2.1": {"spdx": "LGPL-2.1-only", "copyleft": "LGPL-2.1", "rank": 4},
    "LGPL-2.1-only": {"spdx": "LGPL-2.1-only", "copyleft": "LGPL-2.1", "rank": 4},
    "LGPL-2.1-or-later": {"spdx": "LGPL-2.1-or-later", "copyleft": "LGPL-2.1", "rank": 4},
    "CC-BY-SA-4.0": {"spdx": "CC-BY-SA-4.0", "copyleft": "CC-BY-SA-4.0", "rank": 5},
}

FORBIDDEN_LICENSE_TOKENS: Tuple[str, ...] = (
    "nc",
    "nd",
    "proprietary",
    "unknown",
    "unlicensed",
    "all-rights-reserved",
    "non-commercial",
    "freeware",
)

# Devanagari Unicode character classes aligned with build_dictionaries.py & DevanagariUnicodeComposer.kt
DEVANAGARI_CONSONANTS: Set[int] = set(range(0x0915, 0x093A)) | set(range(0x0958, 0x0960))
DEVANAGARI_LETTERS: Set[int] = set(range(0x0904, 0x093A)) | set(range(0x0958, 0x0962))
DEVANAGARI_MATRAS: Set[int] = (
    {0x093A, 0x093B}
    | set(range(0x093E, 0x094D))
    | {0x094E, 0x094F, 0x0955, 0x0956, 0x0957, 0x0962, 0x0963}
)
DEVANAGARI_SIGNS: Set[int] = {0x0900, 0x0901, 0x0902, 0x0903}
DEVANAGARI_VEDIC: Set[int] = {0x0951, 0x0952, 0x0953, 0x0954}
DEVANAGARI_HALANTA: int = 0x094D
DEVANAGARI_NUKTA: int = 0x093C
DEVANAGARI_COMBINING_MARKS: Set[int] = (
    {DEVANAGARI_NUKTA, DEVANAGARI_HALANTA}
    | DEVANAGARI_MATRAS
    | DEVANAGARI_SIGNS
    | DEVANAGARI_VEDIC
)
DEVANAGARI_DISALLOWED_IN_WORD: Set[int] = set(range(0x0964, 0x0971))  # danda, digits, abbr sign

FAKE_VOWEL_REPLACEMENTS: Tuple[Tuple[str, str], ...] = (
    ("अा", "आ"),
    ("अो", "ओ"),
    ("अौ", "औ"),
    ("अे", "ए"),
    ("अै", "ऐ"),
    ("एे", "ऐ"),
)

# Control chars & invisible formatting noise stripped outside valid Devanagari conjuncts
STRIP_NOISE_CHARS: Set[int] = (
    {0xFEFF, 0x200B, 0x2060, 0x00AD, 0x200E, 0x200F}
    | set(range(0x0000, 0x0009))
    | {0x000B, 0x000C}
    | set(range(0x000E, 0x0020))
    | set(range(0x007F, 0x00A0))
    | set(range(0x202A, 0x202F))
    | set(range(0x2066, 0x206A))
)

ENGLISH_WORD_RE = re.compile(r"^[A-Za-z][A-Za-z'-]*$")
SHA256_RE = re.compile(r"^[0-9a-f]{64}$")
SEMVER_RE = re.compile(r"^[0-9]+\.[0-9]+\.[0-9]+(-[A-Za-z0-9.-]+)?$")
DATE_RE = re.compile(r"^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
VISARGA_MEDIAL_RE = re.compile(r"(?<=[\u0900-\u097F]):(?=[\u0900-\u097F])")

# PII patterns (evaluated on both original text and Devanagari-digit->ASCII normalized text)
EMAIL_RE = re.compile(r"(?i)(?<![A-Za-z0-9._%+-])[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}(?![A-Za-z0-9.-])")
URL_RE = re.compile(r"(?i)(?:\b(?:https?|ftp)://\S+|\bwww\.[A-Za-z0-9.-]+\.[A-Za-z]{2,}\S*|\bmailto:\S+)")
CARD_CANDIDATE_RE = re.compile(r"(?<!\d)\d(?:[\s-]?\d){12,18}(?!\d)")
PHONE_INTL_RE = re.compile(r"(?<!\w)\+\d{1,3}[\s.-]?(?:\(?\d{1,4}\)?[\s.-]?){2,4}\d{2,4}(?!\w)")
PHONE_GROUPED_RE = re.compile(
    r"(?<!\d)(?:\(\d{2,4}\)\s*\d{3,4}[\s.-]\d{3,4}|\d{3}[\s.-]\d{3}[\s.-]\d{4}|0\d{1,2}[\s.-]\d{6,7})(?!\d)"
)
PHONE_NEPALI_MOBILE_RE = re.compile(r"(?<!\d)(?:9[678]\d{8}|9[678]\d[\s.-]\d{3}[\s.-]\d{4})(?!\d)")

DEVANAGARI_DIGIT_TRANS = str.maketrans("०१२३४५६७८९", "0123456789")


# ---------------------------------------------------------------------------
# Utility Functions: Hashing, Timestamps, Unicode Normalization, PII
# ---------------------------------------------------------------------------

def utc_now_iso() -> str:
    return datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def utc_today_iso() -> str:
    return datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%d")


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def clamp_freq(freq: int) -> int:
    return max(1, min(255, int(freq)))


def _mark_sort_rank(cp: int) -> int:
    if cp == DEVANAGARI_NUKTA:
        return 0
    if cp == DEVANAGARI_HALANTA or cp in DEVANAGARI_MATRAS:
        return 1
    if cp in DEVANAGARI_SIGNS:
        return 2
    if cp in DEVANAGARI_VEDIC:
        return 3
    return 4


def _reorder_devanagari_marks(text: str) -> str:
    """Reorders Devanagari combining-mark runs into canonical syllable order
    (nukta -> virama/matras -> candrabindu/anusvara/visarga -> Vedic marks),
    matching core/nepali-linguistics DevanagariUnicodeComposer.normalizeDevanagari.
    """
    if not any(0x0900 <= ord(c) <= 0x097F for c in text):
        return text
    chars = list(text)
    n = len(chars)
    i = 0
    while i < n:
        if ord(chars[i]) in DEVANAGARI_COMBINING_MARKS:
            j = i + 1
            while j < n and ord(chars[j]) in DEVANAGARI_COMBINING_MARKS:
                j += 1
            if j - i > 1:
                chars[i:j] = sorted(chars[i:j], key=lambda ch: _mark_sort_rank(ord(ch)))
            i = j
        else:
            i += 1
    return "".join(chars)


def _strip_noise_zwj_zwnj(text: str) -> str:
    """Strips ZWJ (U+200D) and ZWNJ (U+200C) outside valid Devanagari conjunct contexts.

    Valid stored conjunct contexts:
      - Immediately after Devanagari virama/halanta (U+094D) and before a Devanagari consonant
        (e.g. Nepali eyelash-ra र्‍य in गर्‍यो / भर्‍याङ, half-form क्‍ष, or explicit halanta क्‌ष).
    """
    if "\u200c" not in text and "\u200d" not in text:
        return text
    out: List[str] = []
    n = len(text)
    for idx, ch in enumerate(text):
        cp = ord(ch)
        if cp in (0x200C, 0x200D):
            if 0 < idx < n - 1:
                prev_cp = ord(out[-1]) if out else -1
                next_cp = ord(text[idx + 1])
                if prev_cp == DEVANAGARI_HALANTA and next_cp in DEVANAGARI_CONSONANTS:
                    out.append(ch)
            continue
        out.append(ch)
    return "".join(out)


def normalize_text(text: str, *, word_mode: bool = False) -> str:
    """Applies strict NFC Unicode normalization and Devanagari hygiene.

    Steps:
      1. Strip UTF-8 BOM, C0/C1 control characters, zero-width space, soft hyphen, bidi noise.
      2. Normalize Unicode with NFC (handles NNNA/RRA/LLLA composition & U+0958..U+095F exclusions).
      3. Reorder Devanagari combining-mark runs (nukta -> virama/matras -> signs -> Vedic) and re-NFC.
      4. Canonicalize legacy fake vowels (अा->आ, अो->ओ, अौ->औ, अे->ए, अै->ऐ, एे->ऐ).
      5. Replace ASCII colon used as Devanagari visarga inside Devanagari words (दु:ख -> दुःख).
      6. Strip stray ZWJ/ZWNJ outside valid Devanagari conjunct contexts (preserving र्‍य, क्‌ष).
      7. Trim outer whitespace (and collapse internal whitespace in sentence mode).
    """
    if not text:
        return ""
    cleaned = "".join(ch for ch in text if ord(ch) not in STRIP_NOISE_CHARS)
    cleaned = unicodedata.normalize("NFC", cleaned)
    cleaned = _reorder_devanagari_marks(cleaned)
    cleaned = unicodedata.normalize("NFC", cleaned)
    for bad, good in FAKE_VOWEL_REPLACEMENTS:
        if bad in cleaned:
            cleaned = cleaned.replace(bad, good)
    if ":" in cleaned:
        cleaned = VISARGA_MEDIAL_RE.sub("ः", cleaned)
        if word_mode and cleaned.endswith(":") and len(cleaned) >= 2 and (0x0900 <= ord(cleaned[-2]) <= 0x097F):
            cleaned = cleaned[:-1] + "ः"
    cleaned = _strip_noise_zwj_zwnj(cleaned)
    if word_mode:
        return cleaned.strip()
    return re.sub(r"\s+", " ", cleaned).strip()


def is_valid_devanagari_word(word: str) -> bool:
    """Matches tools/dict-pipeline/build_dictionaries.py orthographic rules."""
    if not word:
        return False
    has_letter = False
    prev: Optional[int] = None
    last_idx = len(word) - 1
    for i, ch in enumerate(word):
        cp = ord(ch)
        if cp in (0x200C, 0x200D):
            if i == 0 or i == last_idx:
                return False
            if prev != DEVANAGARI_HALANTA:
                return False
            prev = cp
            continue
        if not (0x0900 <= cp <= 0x097F) or cp in DEVANAGARI_DISALLOWED_IN_WORD:
            return False
        if cp in DEVANAGARI_LETTERS:
            has_letter = True
        if i == 0 and (
            cp in DEVANAGARI_MATRAS
            or cp in DEVANAGARI_SIGNS
            or cp in (DEVANAGARI_HALANTA, DEVANAGARI_NUKTA)
        ):
            return False
        if cp in DEVANAGARI_MATRAS:
            if prev not in DEVANAGARI_CONSONANTS and prev != DEVANAGARI_NUKTA:
                return False
        elif cp == DEVANAGARI_HALANTA:
            if prev not in DEVANAGARI_CONSONANTS and prev != DEVANAGARI_NUKTA:
                return False
        elif cp == DEVANAGARI_NUKTA:
            if prev not in DEVANAGARI_CONSONANTS:
                return False
        prev = cp
    return has_letter


def detect_script(text: str) -> str:
    has_deva = any(0x0900 <= ord(ch) <= 0x097F for ch in text)
    has_latn = any(("A" <= ch <= "Z") or ("a" <= ch <= "z") for ch in text)
    if has_deva and has_latn:
        return "Mixed"
    if has_deva:
        return "Deva"
    return "Latn"


def detect_pii(text: str) -> List[str]:
    """Detects obvious PII: emails, URLs, phone numbers, and 13-19 digit card numbers.

    Converts Nepali Devanagari digits (०-९) to ASCII digits for numeric checks so
    Devanagari-digit phone numbers and card numbers are also rejected.
    """
    if not text:
        return []
    reasons: Set[str] = set()
    ascii_digits = text.translate(DEVANAGARI_DIGIT_TRANS)

    if EMAIL_RE.search(text):
        reasons.add("email")
    if URL_RE.search(text):
        reasons.add("url")

    for match in CARD_CANDIDATE_RE.finditer(ascii_digits):
        digits_only = re.sub(r"\D", "", match.group(0))
        if 13 <= len(digits_only) <= 19:
            reasons.add("card_number")
            break

    for match in PHONE_INTL_RE.finditer(ascii_digits):
        digits_only = re.sub(r"\D", "", match.group(0))
        if 7 <= len(digits_only) <= 15:
            reasons.add("phone")
            break
    if "phone" not in reasons:
        for match in PHONE_GROUPED_RE.finditer(ascii_digits):
            digits_only = re.sub(r"\D", "", match.group(0))
            if 7 <= len(digits_only) <= 12:
                reasons.add("phone")
                break
    if "phone" not in reasons and PHONE_NEPALI_MOBILE_RE.search(ascii_digits):
        reasons.add("phone")

    return sorted(reasons)


def record_pii_reasons(record: Dict[str, Any], *, dataset_type: str) -> List[str]:
    """Scans all user-facing text fields of a corpus record for PII."""
    texts: List[str] = []
    if dataset_type == "vocabulary":
        for key in ("word", "lemma", "standard_form", "notes"):
            val = record.get(key)
            if isinstance(val, str):
                texts.append(val)
        for v in record.get("variants") or []:
            if isinstance(v, str):
                texts.append(v)
    elif dataset_type == "romanized_pair":
        for key in ("nepali", "context_notes"):
            val = record.get(key)
            if isinstance(val, str):
                texts.append(val)
        for rv in record.get("romanized_variants") or []:
            if isinstance(rv, dict):
                for k in ("text", "context_notes"):
                    if isinstance(rv.get(k), str):
                        texts.append(rv[k])
    elif dataset_type == "sentence_pair":
        for key in ("nepali", "romanized", "english", "notes"):
            val = record.get(key)
            if isinstance(val, str):
                texts.append(val)
    elif dataset_type == "ngram":
        for tok in record.get("tokens") or []:
            if isinstance(tok, str):
                texts.append(tok)
    elif dataset_type == "correction_pair":
        for key in ("mistake", "correction", "context_example", "notes"):
            val = record.get(key)
            if isinstance(val, str):
                texts.append(val)
    elif dataset_type == "normalization":
        for key in ("input", "expected", "rule_summary", "notes"):
            val = record.get(key)
            if isinstance(val, str):
                texts.append(val)
    else:
        for key, val in record.items():
            if isinstance(val, str) and key not in ("source", "license", "verification_tier"):
                texts.append(val)

    found: Set[str] = set()
    for t in texts:
        found.update(detect_pii(t))
    return sorted(found)


def is_allowed_license(license_id: str) -> bool:
    if not license_id or not isinstance(license_id, str):
        return False
    low = license_id.strip().lower()
    for bad in FORBIDDEN_LICENSE_TOKENS:
        if bad == low or f"-{bad}" in low or f"{bad}-" in low:
            return False
    return license_id in ALLOWED_LICENSES


def resolve_effective_license(licenses: Sequence[str]) -> Tuple[Optional[str], Optional[str]]:
    """Computes effective redistribution license for merged datasets.

    Returns (effective_license, error_message). Rejects incompatible copyleft
    combinations (e.g. LGPL-2.1-only + CC-BY-SA-4.0).
    """
    unique = sorted(set(licenses))
    for lic in unique:
        if not is_allowed_license(lic):
            return None, f"Disallowed license in merge inputs: {lic!r}"
    copylefts = {ALLOWED_LICENSES[lic]["copyleft"] for lic in unique if ALLOWED_LICENSES[lic]["copyleft"]}
    if len(copylefts) > 1:
        return None, (
            f"Incompatible copyleft licenses cannot be merged into one pack: "
            f"{sorted(copylefts)} (from {unique}). Keep in separate data packs."
        )
    # Pick highest-obligation license deterministically
    effective = max(unique, key=lambda lic: (ALLOWED_LICENSES[lic]["rank"], lic))
    return effective, None


# ---------------------------------------------------------------------------
# Multi-Format Input Parsing (CSV, TSV, JSON, JSONL, TXT)
# ---------------------------------------------------------------------------

HEADER_KEYWORDS: Set[str] = {
    "word", "term", "token", "nepali", "devanagari", "romanized", "roman",
    "english", "mistake", "correction", "frequency", "freq", "flags",
    "w1", "w2", "token1", "token2", "id", "input", "expected",
}


def detect_input_format(path: Path, explicit_format: str = "auto") -> str:
    if explicit_format != "auto":
        return explicit_format.lower()
    ext = path.suffix.lower().lstrip(".")
    if ext in ("csv", "tsv", "json", "jsonl", "txt"):
        return ext
    if ext == "ndjson":
        return "jsonl"
    raise ValueError(f"Cannot infer input format for {path}; specify --format explicitly.")


def _parse_int(val: Any, default: Optional[int] = None) -> Optional[int]:
    if val is None:
        return default
    if isinstance(val, bool):
        return default
    if isinstance(val, int):
        return val
    s = str(val).strip()
    if not s:
        return default
    return int(float(s))


def _parse_bool(val: Any, default: bool = False) -> bool:
    if isinstance(val, bool):
        return val
    if val is None:
        return default
    s = str(val).strip().lower()
    if s in ("true", "1", "yes", "y"):
        return True
    if s in ("false", "0", "no", "n"):
        return False
    return default


def _row_to_raw_dict(cols: List[str], dataset_type: str) -> Dict[str, Any]:
    """Maps a headerless positional row (TSV/CSV/TXT) into a raw record dict."""
    if dataset_type == "vocabulary":
        d: Dict[str, Any] = {"word": cols[0]}
        if len(cols) >= 2 and cols[1].strip():
            d["frequency"] = cols[1].strip()
        if len(cols) >= 3 and cols[2].strip():
            d["flags"] = cols[2].strip()
        if len(cols) >= 4 and cols[3].strip():
            d["notes"] = cols[3].strip()
        return d
    if dataset_type == "romanized_pair":
        d = {"nepali": cols[0], "romanized": cols[1] if len(cols) >= 2 else ""}
        if len(cols) >= 3 and cols[2].strip():
            d["frequency"] = cols[2].strip()
        if len(cols) >= 4 and cols[3].strip():
            d["context_notes"] = cols[3].strip()
        return d
    if dataset_type == "sentence_pair":
        d = {"nepali": cols[0]}
        if len(cols) >= 2 and cols[1].strip():
            d["romanized"] = cols[1].strip()
        if len(cols) >= 3 and cols[2].strip():
            d["english"] = cols[2].strip()
        return d
    if dataset_type == "ngram":
        if len(cols) >= 4:
            return {"tokens": [cols[0], cols[1], cols[2]], "frequency": cols[3]}
        if len(cols) == 3:
            return {"tokens": [cols[0], cols[1]], "frequency": cols[2]}
        return {"tokens": cols, "frequency": 1}
    if dataset_type == "correction_pair":
        d = {
            "mistake": cols[0],
            "correction": cols[1] if len(cols) >= 2 else "",
        }
        if len(cols) >= 3 and cols[2].strip():
            d["error_category"] = cols[2].strip()
        if len(cols) >= 4 and cols[3].strip():
            d["auto_correct_safe"] = cols[3].strip()
        return d
    return {"word": cols[0]}


def read_input_records(path: Path, dataset_type: str, fmt: str = "auto") -> List[Dict[str, Any]]:
    """Reads raw records from CSV, TSV, JSON, JSONL, or TXT."""
    resolved_fmt = detect_input_format(path, fmt)
    raw_text = path.read_text(encoding="utf-8-sig")

    if resolved_fmt == "json":
        obj = json.loads(raw_text)
        if isinstance(obj, list):
            out: List[Dict[str, Any]] = []
            for item in obj:
                if isinstance(item, dict):
                    out.append(item)
                elif isinstance(item, str):
                    out.append({"word": item})
                else:
                    raise ValueError(f"Unsupported JSON list element type: {type(item).__name__}")
            return out
        if isinstance(obj, dict):
            for wrapper_key in ("records", "entries", "words", "data"):
                if wrapper_key in obj and isinstance(obj[wrapper_key], list):
                    return [
                        item if isinstance(item, dict) else {"word": str(item)}
                        for item in obj[wrapper_key]
                    ]
            # Plain {word: frequency} dictionary (e.g. FlorisBoard/Akshar data.json style)
            if all(isinstance(v, (int, float)) and not isinstance(v, bool) for v in obj.values()):
                return [{"word": k, "frequency": int(v)} for k, v in obj.items()]
            raise ValueError(f"Unrecognized JSON object shape in {path}")
        raise ValueError(f"JSON root in {path} must be a list or object")

    if resolved_fmt == "jsonl":
        records: List[Dict[str, Any]] = []
        for lineno, line in enumerate(raw_text.splitlines(), start=1):
            s = line.strip()
            if not s:
                continue
            item = json.loads(s)
            if not isinstance(item, dict):
                raise ValueError(f"{path}:{lineno}: expected JSON object per line")
            records.append(item)
        return records

    if resolved_fmt == "txt":
        records = []
        for line in raw_text.splitlines():
            s = line.strip()
            if not s or s.startswith("#"):
                continue
            if "\t" in s:
                cols = [c.strip() for c in s.split("\t")]
            elif dataset_type == "vocabulary":
                parts = s.split()
                if len(parts) >= 2 and parts[1].lstrip("-").isdigit():
                    cols = parts
                else:
                    cols = [s]
            elif dataset_type == "ngram":
                parts = s.split()
                if len(parts) in (3, 4) and parts[-1].isdigit():
                    cols = parts
                else:
                    cols = parts
            else:
                cols = [s]
            records.append(_row_to_raw_dict(cols, dataset_type))
        return records

    if resolved_fmt in ("csv", "tsv"):
        delimiter = "," if resolved_fmt == "csv" else "\t"
        non_comment_lines = [
            ln for ln in raw_text.splitlines()
            if ln.strip() and not ln.lstrip().startswith("#")
        ]
        if not non_comment_lines:
            return []
        reader = csv.reader(non_comment_lines, delimiter=delimiter)
        rows = [row for row in reader if row and any(cell.strip() for cell in row)]
        if not rows:
            return []
        first_norm = [c.strip().lower() for c in rows[0]]
        has_header = bool(first_norm) and first_norm[0] in HEADER_KEYWORDS
        records = []
        if has_header:
            headers = first_norm
            for row in rows[1:]:
                d: Dict[str, Any] = {}
                for i, h in enumerate(headers):
                    if i < len(row):
                        d[h] = row[i].strip()
                records.append(d)
        else:
            for row in rows:
                records.append(_row_to_raw_dict([c.strip() for c in row], dataset_type))
        return records

    raise ValueError(f"Unsupported format: {resolved_fmt}")


def load_overrides(path: Optional[Path]) -> Dict[str, Dict[str, Any]]:
    """Loads explicit override rules from JSON or TSV for deterministic conflict resolution."""
    if path is None:
        return {}
    raw = path.read_text(encoding="utf-8-sig")
    overrides: Dict[str, Dict[str, Any]] = {}
    if path.suffix.lower() == ".json":
        obj = json.loads(raw)
        if isinstance(obj, dict):
            for k, v in obj.items():
                nk = normalize_text(k, word_mode=True)
                if isinstance(v, dict):
                    overrides[nk] = dict(v)
                elif isinstance(v, int):
                    overrides[nk] = {"frequency": clamp_freq(v)}
        elif isinstance(obj, list):
            for item in obj:
                if isinstance(item, dict) and item.get("word"):
                    nk = normalize_text(str(item["word"]), word_mode=True)
                    overrides[nk] = dict(item)
    else:
        for line in raw.splitlines():
            s = line.strip()
            if not s or s.startswith("#"):
                continue
            cols = s.split("\t")
            nk = normalize_text(cols[0], word_mode=True)
            entry: Dict[str, Any] = {}
            if len(cols) >= 2 and cols[1].strip():
                entry["frequency"] = clamp_freq(int(cols[1].strip()))
            if len(cols) >= 3 and cols[2].strip():
                entry["flags"] = int(cols[2].strip())
            overrides[nk] = entry
    return overrides


# ---------------------------------------------------------------------------
# Record Normalization, Deduplication & Deterministic Conflict Resolution
# ---------------------------------------------------------------------------

def canonicalize_record(
    raw: Dict[str, Any],
    *,
    dataset_type: str,
    locale: str,
    source: str,
    license_id: str,
    tier: str,
    default_frequency: int,
    provisional_frequency: bool,
) -> Tuple[Optional[Dict[str, Any]], Optional[str]]:
    """Normalizes a single raw dict into a schema-compliant record.

    Returns (normalized_record, rejection_reason).
    """
    rec_tier = str(raw.get("verification_tier") or tier).strip()
    if rec_tier not in VALID_TIERS:
        return None, f"invalid_tier:{rec_tier}"
    rec_license = str(raw.get("license") or license_id).strip()
    if not is_allowed_license(rec_license):
        return None, f"disallowed_license:{rec_license}"
    rec_source = normalize_text(str(raw.get("source") or source), word_mode=False)
    rec_locale = str(raw.get("locale") or locale).strip()

    if dataset_type == "vocabulary":
        raw_word = raw.get("word") or raw.get("term") or raw.get("token") or raw.get("nepali") or ""
        word = normalize_text(str(raw_word), word_mode=True)
        if not word:
            return None, "empty_word"
        pii = detect_pii(word)
        if pii:
            return None, "pii:" + ",".join(pii)
        if rec_locale.startswith("ne"):
            if not is_valid_devanagari_word(word):
                return None, "invalid_devanagari_word"
        elif rec_locale.startswith("en"):
            if not ENGLISH_WORD_RE.match(word):
                return None, "invalid_english_word"

        freq_val = _parse_int(raw.get("frequency", raw.get("freq")), default_frequency)
        freq = clamp_freq(freq_val if freq_val is not None else default_frequency)
        flags_val = _parse_int(raw.get("flags"), FLAG_NONE)
        flags = max(0, flags_val if flags_val is not None else FLAG_NONE)
        notes = normalize_text(str(raw["notes"]), word_mode=False) if raw.get("notes") else None
        if notes:
            notes_pii = detect_pii(notes)
            if notes_pii:
                return None, "pii:" + ",".join(notes_pii)

        rec: Dict[str, Any] = {
            "word": word,
            "locale": rec_locale,
            "script": detect_script(word),
            "frequency": freq,
            "provisional_frequency": _parse_bool(raw.get("provisional_frequency"), provisional_frequency),
            "flags": flags,
            "verification_tier": rec_tier,
            "source": rec_source,
            "license": rec_license,
        }
        if raw.get("corpus_count") is not None and str(raw.get("corpus_count")).strip() != "":
            rec["corpus_count"] = max(0, int(raw["corpus_count"]))
        if raw.get("pos"):
            rec["pos"] = str(raw["pos"]).strip()
        if raw.get("lemma"):
            rec["lemma"] = normalize_text(str(raw["lemma"]), word_mode=True)
        if raw.get("standard_form"):
            rec["standard_form"] = normalize_text(str(raw["standard_form"]), word_mode=True)
        if raw.get("domain"):
            rec["domain"] = normalize_text(str(raw["domain"]), word_mode=False)
        if notes:
            rec["notes"] = notes
        if raw.get("explicit_override") is True:
            rec["_explicit_override"] = True
        return rec, None

    if dataset_type == "romanized_pair":
        nepali = normalize_text(str(raw.get("nepali") or raw.get("devanagari") or ""), word_mode=False)
        if not nepali:
            return None, "empty_nepali"
        variants_in = raw.get("romanized_variants")
        variants_clean: List[Dict[str, Any]] = []
        if isinstance(variants_in, list):
            for item in variants_in:
                if isinstance(item, str):
                    t = normalize_text(item, word_mode=False)
                    if t:
                        variants_clean.append({"text": t})
                elif isinstance(item, dict) and item.get("text"):
                    t = normalize_text(str(item["text"]), word_mode=False)
                    if t:
                        vobj: Dict[str, Any] = {"text": t}
                        if item.get("frequency") is not None:
                            vobj["frequency"] = max(1, int(item["frequency"]))
                        if item.get("weight") is not None:
                            vobj["weight"] = float(item["weight"])
                        if item.get("register"):
                            vobj["register"] = str(item["register"]).strip()
                        if item.get("context_notes"):
                            vobj["context_notes"] = normalize_text(str(item["context_notes"]), word_mode=False)
                        variants_clean.append(vobj)
        else:
            raw_rom = str(raw.get("romanized") or raw.get("roman") or "")
            for tok in re.split(r"[|;]", raw_rom):
                t = normalize_text(tok, word_mode=False)
                if t:
                    variants_clean.append({"text": t})

        if not variants_clean:
            return None, "empty_romanized_variants"

        freq_val = _parse_int(raw.get("frequency", raw.get("freq")), default_frequency)
        ctx = normalize_text(str(raw["context_notes"]), word_mode=False) if raw.get("context_notes") else None
        rec = {
            "nepali": nepali,
            "romanized_variants": variants_clean,
            "frequency": max(1, freq_val) if freq_val is not None else default_frequency,
            "provisional_frequency": _parse_bool(raw.get("provisional_frequency"), provisional_frequency),
            "locale": rec_locale,
            "verification_tier": rec_tier,
            "source": rec_source,
            "license": rec_license,
        }
        if ctx:
            rec["context_notes"] = ctx
        pii = record_pii_reasons(rec, dataset_type="romanized_pair")
        if pii:
            return None, "pii:" + ",".join(pii)
        return rec, None

    if dataset_type == "sentence_pair":
        nepali = normalize_text(str(raw.get("nepali") or ""), word_mode=False)
        romanized = normalize_text(str(raw.get("romanized") or ""), word_mode=False) or None
        english = normalize_text(str(raw.get("english") or ""), word_mode=False) or None
        if not nepali or (romanized is None and english is None):
            return None, "incomplete_sentence_pair"
        script = detect_script(nepali)
        code_mixed = _parse_bool(raw.get("code_mixed"), script == "Mixed")
        langs = raw.get("languages")
        if not isinstance(langs, list) or not langs:
            langs = ["ne-NP", "en-US"] if code_mixed else ["ne-NP"]
        rec = {
            "nepali": nepali,
            "romanized": romanized,
            "english": english,
            "code_mixed": code_mixed,
            "languages": langs,
            "pii_checked": True,
            "verification_tier": rec_tier,
            "source": rec_source,
            "license": rec_license,
        }
        if raw.get("id"):
            rec["id"] = str(raw["id"]).strip()
        if raw.get("register"):
            rec["register"] = str(raw["register"]).strip()
        if raw.get("domain"):
            rec["domain"] = normalize_text(str(raw["domain"]), word_mode=False)
        pii = record_pii_reasons(rec, dataset_type="sentence_pair")
        if pii:
            return None, "pii:" + ",".join(pii)
        return rec, None

    if dataset_type == "ngram":
        toks_raw = raw.get("tokens")
        if not isinstance(toks_raw, list):
            toks_raw = [raw.get(k) for k in ("w1", "w2", "w3", "token1", "token2", "token3") if raw.get(k)]
        tokens = [normalize_text(str(t), word_mode=True) for t in toks_raw if str(t).strip()]
        if len(tokens) not in (2, 3):
            return None, "invalid_ngram_arity"
        freq_val = _parse_int(raw.get("frequency", raw.get("freq")), default_frequency)
        rec = {
            "n": len(tokens),
            "tokens": tokens,
            "frequency": max(1, freq_val if freq_val is not None else default_frequency),
            "frequency_scale": str(raw.get("frequency_scale") or "quantized_255"),
            "provisional_frequency": _parse_bool(raw.get("provisional_frequency"), provisional_frequency),
            "locale": rec_locale,
            "verification_tier": rec_tier,
            "source": rec_source,
            "license": rec_license,
        }
        pii = record_pii_reasons(rec, dataset_type="ngram")
        if pii:
            return None, "pii:" + ",".join(pii)
        return rec, None

    if dataset_type == "correction_pair":
        mistake = normalize_text(str(raw.get("mistake") or ""), word_mode=False)
        correction = normalize_text(str(raw.get("correction") or ""), word_mode=False)
        if not mistake or not correction or mistake == correction:
            return None, "invalid_correction_pair"
        is_living = _parse_bool(raw.get("is_living_variant"), False)
        auto_safe = False if is_living else _parse_bool(raw.get("auto_correct_safe"), False)
        rec = {
            "mistake": mistake,
            "correction": correction,
            "error_category": str(raw.get("error_category") or "other").strip(),
            "is_living_variant": is_living,
            "auto_correct_safe": auto_safe,
            "locale": rec_locale,
            "verification_tier": rec_tier,
            "source": rec_source,
            "license": rec_license,
        }
        if raw.get("notes"):
            rec["notes"] = normalize_text(str(raw["notes"]), word_mode=False)
        pii = record_pii_reasons(rec, dataset_type="correction_pair")
        if pii:
            return None, "pii:" + ",".join(pii)
        return rec, None

    if dataset_type == "normalization":
        rec_id = str(raw.get("id") or "").strip()
        inp = str(raw.get("input") or "")
        exp = normalize_text(str(raw.get("expected") or ""), word_mode=False)
        summary = normalize_text(str(raw.get("rule_summary") or ""), word_mode=False)
        if not rec_id or not inp or not exp or not summary:
            return None, "incomplete_normalization_record"
        rec = {
            "id": rec_id,
            "category": str(raw.get("category") or "other").strip(),
            "input": inp,
            "expected": exp,
            "input_codepoints": [f"U+{ord(c):04X}" for c in inp],
            "expected_codepoints": [f"U+{ord(c):04X}" for c in exp],
            "rule_summary": summary,
            "normalization_scope": str(raw.get("normalization_scope") or "corpus_pipeline"),
            "preserve_zwj_zwnj": _parse_bool(raw.get("preserve_zwj_zwnj"), False),
            "verification_tier": rec_tier,
            "source": rec_source,
            "license": rec_license,
        }
        if raw.get("dataset_tag"):
            rec["dataset_tag"] = str(raw["dataset_tag"]).strip()
        pii = record_pii_reasons(rec, dataset_type="normalization")
        if pii:
            return None, "pii:" + ",".join(pii)
        return rec, None

    return None, f"unsupported_dataset_type:{dataset_type}"


def record_dedup_key(record: Dict[str, Any], dataset_type: str) -> str:
    if dataset_type == "vocabulary":
        return str(record["word"])
    if dataset_type == "romanized_pair":
        return str(record["nepali"])
    if dataset_type == "sentence_pair":
        return f"{record.get('nepali', '')}\u001f{record.get('romanized', '')}\u001f{record.get('english', '')}"
    if dataset_type == "ngram":
        return "\t".join(record["tokens"])
    if dataset_type == "correction_pair":
        return f"{record['mistake']}\u001f{record['correction']}"
    if dataset_type == "normalization":
        return str(record["id"])
    return json.dumps(record, ensure_ascii=False, sort_keys=True)


def _priority_tuple(rec: Dict[str, Any]) -> Tuple[int, int, int, str]:
    is_override = 1 if rec.get("_explicit_override") else 0
    tier_score = TIER_RANK.get(str(rec.get("verification_tier", "")), 0)
    freq_score = int(rec.get("frequency") or 0)
    # Smaller source string wins tie-break deterministically when negated? Use reverse via compare helper.
    return (is_override, tier_score, freq_score, str(rec.get("source", "")))


def _compare_records(a: Dict[str, Any], b: Dict[str, Any]) -> Tuple[int, str]:
    """Deterministically compares two competing records for the same key.

    Returns (winner_flag, reason) where winner_flag > 0 means `a` beats `b`,
    winner_flag < 0 means `b` beats `a`.
    Precedence:
      1. explicit_override (True > False)
      2. higher trust tier (human-verified > imported > generated > experimental)
      3. higher frequency
      4. deterministic lexicographical tie-breaker on (source, canonical JSON)
    """
    a_ov = 1 if a.get("_explicit_override") else 0
    b_ov = 1 if b.get("_explicit_override") else 0
    if a_ov != b_ov:
        return (1 if a_ov > b_ov else -1), "explicit_override"

    a_tier = TIER_RANK.get(str(a.get("verification_tier", "")), 0)
    b_tier = TIER_RANK.get(str(b.get("verification_tier", "")), 0)
    if a_tier != b_tier:
        return (1 if a_tier > b_tier else -1), "higher_trust_tier"

    a_freq = int(a.get("frequency") or 0)
    b_freq = int(b.get("frequency") or 0)
    if a_freq != b_freq:
        return (1 if a_freq > b_freq else -1), "higher_frequency"

    a_tie = (str(a.get("source", "")), json.dumps({k: v for k, v in a.items() if not k.startswith("_")}, ensure_ascii=False, sort_keys=True))
    b_tie = (str(b.get("source", "")), json.dumps({k: v for k, v in b.items() if not k.startswith("_")}, ensure_ascii=False, sort_keys=True))
    if a_tie <= b_tie:
        return 1, "deterministic_tiebreak"
    return -1, "deterministic_tiebreak"


def _merge_romanized_variants(
    winner: Dict[str, Any],
    loser: Dict[str, Any],
) -> List[Dict[str, Any]]:
    by_text: Dict[str, Dict[str, Any]] = {}
    for src in (loser.get("romanized_variants") or [], winner.get("romanized_variants") or []):
        for item in src:
            key = str(item["text"]).lower()
            if key not in by_text:
                by_text[key] = dict(item)
            else:
                existing = by_text[key]
                f_new = item.get("frequency")
                f_old = existing.get("frequency")
                if f_new is not None and (f_old is None or f_new > f_old):
                    existing["frequency"] = f_new
                if item.get("register") and not existing.get("register"):
                    existing["register"] = item["register"]
                if item.get("context_notes") and not existing.get("context_notes"):
                    existing["context_notes"] = item["context_notes"]
    merged = list(by_text.values())
    merged.sort(key=lambda x: (-(int(x["frequency"]) if x.get("frequency") is not None else 0), str(x["text"]).lower()))
    return merged


def deduplicate_and_resolve(
    records: Sequence[Dict[str, Any]],
    *,
    dataset_type: str,
    overrides: Optional[Dict[str, Dict[str, Any]]] = None,
) -> Tuple[List[Dict[str, Any]], List[Dict[str, Any]]]:
    """Deduplicates records and resolves collisions deterministically."""
    overrides = overrides or {}
    buckets: Dict[str, Dict[str, Any]] = {}
    conflicts: List[Dict[str, Any]] = []

    for rec in records:
        item = dict(rec)
        key = record_dedup_key(item, dataset_type)

        if key in overrides:
            ov = overrides[key]
            if "frequency" in ov:
                item["frequency"] = clamp_freq(int(ov["frequency"]))
            if "flags" in ov:
                item["flags"] = max(0, int(ov["flags"]))
            item["_explicit_override"] = True

        if key not in buckets:
            buckets[key] = item
            continue

        cur = buckets[key]
        cmp_res, reason = _compare_records(item, cur)
        if cmp_res > 0:
            winner, loser = item, cur
        else:
            winner, loser = cur, item

        # Preserve safety flags on same-tier non-override vocabulary merges
        if dataset_type == "vocabulary":
            same_tier = winner.get("verification_tier") == loser.get("verification_tier")
            if same_tier and not winner.get("_explicit_override"):
                winner["flags"] = int(winner.get("flags", 0)) | int(loser.get("flags", 0))
        elif dataset_type == "romanized_pair":
            winner["romanized_variants"] = _merge_romanized_variants(winner, loser)

        buckets[key] = winner

        # Record conflict if substantive fields differed
        meaningful_diff = (
            winner.get("verification_tier") != loser.get("verification_tier")
            or winner.get("frequency") != loser.get("frequency")
            or winner.get("flags") != loser.get("flags")
            or winner.get("source") != loser.get("source")
            or reason == "explicit_override"
        )
        if meaningful_diff:
            conflicts.append({
                "key": key,
                "reason": reason,
                "winner": {
                    "source": winner.get("source"),
                    "verification_tier": winner.get("verification_tier"),
                    "frequency": winner.get("frequency"),
                    "flags": winner.get("flags"),
                },
                "loser": {
                    "source": loser.get("source"),
                    "verification_tier": loser.get("verification_tier"),
                    "frequency": loser.get("frequency"),
                    "flags": loser.get("flags"),
                },
            })

    # Apply overrides even for unique keys and strip internal helper keys
    final_records: List[Dict[str, Any]] = []
    for key, rec in buckets.items():
        clean = {k: v for k, v in rec.items() if not k.startswith("_")}
        final_records.append(clean)

    # Deterministic sorting
    if dataset_type == "vocabulary":
        final_records.sort(key=lambda r: (-int(r["frequency"]), str(r["word"])))
    elif dataset_type == "romanized_pair":
        final_records.sort(key=lambda r: (-int(r.get("frequency") or 0), str(r["nepali"])))
    elif dataset_type == "ngram":
        final_records.sort(key=lambda r: (-int(r["frequency"]), tuple(r["tokens"])))
    elif dataset_type == "correction_pair":
        final_records.sort(key=lambda r: (str(r["mistake"]), str(r["correction"])))
    elif dataset_type == "normalization":
        final_records.sort(key=lambda r: str(r["id"]))
    else:
        final_records.sort(key=lambda r: record_dedup_key(r, dataset_type))

    conflicts.sort(key=lambda c: (str(c["key"]), str(c["reason"])))
    return final_records, conflicts


def write_jsonl(path: Path, records: Sequence[Dict[str, Any]]) -> str:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8", newline="\n") as f:
        for rec in records:
            f.write(json.dumps(rec, ensure_ascii=False, sort_keys=True) + "\n")
    return sha256_file(path)


def write_json_pretty(path: Path, obj: Any) -> str:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")
    return sha256_file(path)


# ---------------------------------------------------------------------------
# Validation Engine
# ---------------------------------------------------------------------------

def _resolve_data_file_path(data_file: str, manifest_path: Path, repo_root: Path) -> Path:
    p = Path(data_file)
    if p.is_absolute():
        return p
    rel_to_manifest = (manifest_path.parent / p).resolve()
    if rel_to_manifest.exists():
        return rel_to_manifest
    rel_to_repo = (repo_root / p).resolve()
    if rel_to_repo.exists():
        return rel_to_repo
    return rel_to_manifest


def validate_schema_file(schema_path: Path) -> List[str]:
    errors: List[str] = []
    try:
        doc = json.loads(schema_path.read_text(encoding="utf-8"))
    except Exception as exc:
        return [f"{schema_path}: invalid JSON ({exc})"]
    if not isinstance(doc, dict):
        return [f"{schema_path}: schema root must be a JSON object"]
    if doc.get("$schema") != DRAFT_2020_12_URI:
        errors.append(f"{schema_path}: $schema must be {DRAFT_2020_12_URI!r}")
    for req_key in ("$id", "title", "type", "required", "properties"):
        if req_key not in doc:
            errors.append(f"{schema_path}: missing required schema key {req_key!r}")
    return errors


def _check_nfc_fields(record: Dict[str, Any], dataset_type: str, context: str) -> List[str]:
    errors: List[str] = []

    def check_str(field_name: str, val: Any) -> None:
        if not isinstance(val, str):
            return
        if val != unicodedata.normalize("NFC", val):
            errors.append(f"{context}: field {field_name!r} is not Unicode NFC normalized")
        if any(ord(ch) in STRIP_NOISE_CHARS for ch in val):
            errors.append(f"{context}: field {field_name!r} contains BOM/control/invisible noise")

    if dataset_type == "normalization":
        # `input` intentionally stores non-canonical test vectors; `expected` MUST be NFC
        check_str("expected", record.get("expected"))
        check_str("rule_summary", record.get("rule_summary"))
        inp = record.get("input")
        exp = record.get("expected")
        if isinstance(inp, str) and isinstance(record.get("input_codepoints"), list):
            actual_in_cps = [f"U+{ord(c):04X}" for c in inp]
            if actual_in_cps != record["input_codepoints"]:
                errors.append(f"{context}: input_codepoints mismatch")
        if isinstance(exp, str) and isinstance(record.get("expected_codepoints"), list):
            actual_exp_cps = [f"U+{ord(c):04X}" for c in exp]
            if actual_exp_cps != record["expected_codepoints"]:
                errors.append(f"{context}: expected_codepoints mismatch")
        return errors

    for key, val in record.items():
        if isinstance(val, str):
            check_str(key, val)
        elif isinstance(val, list):
            for idx, elem in enumerate(val):
                if isinstance(elem, str):
                    check_str(f"{key}[{idx}]", elem)
                elif isinstance(elem, dict):
                    for sk, sv in elem.items():
                        if isinstance(sv, str):
                            check_str(f"{key}[{idx}].{sk}", sv)
    return errors


def validate_jsonl_dataset(
    dataset_path: Path,
    *,
    dataset_type: str,
    expected_tier: Optional[str] = None,
) -> Tuple[List[str], int]:
    """Validates every JSONL record for syntax, required fields, NFC, PII, license, and tier."""
    errors: List[str] = []
    if not dataset_path.exists():
        return [f"{dataset_path}: file not found"], 0

    raw_bytes = dataset_path.read_bytes()
    if raw_bytes.startswith(b"\xef\xbb\xbf"):
        errors.append(f"{dataset_path}: file must not start with UTF-8 BOM")

    lines = raw_bytes.decode("utf-8").splitlines()
    count = 0
    seen_ids: Set[str] = set()

    required_by_type: Dict[str, Tuple[str, ...]] = {
        "vocabulary": ("word", "locale", "frequency", "flags", "verification_tier", "source", "license"),
        "romanized_pair": ("nepali", "romanized_variants", "verification_tier", "source", "license"),
        "sentence_pair": ("nepali", "code_mixed", "languages", "pii_checked", "verification_tier", "source", "license"),
        "ngram": ("n", "tokens", "frequency", "locale", "verification_tier", "source", "license"),
        "correction_pair": ("mistake", "correction", "error_category", "auto_correct_safe", "verification_tier", "source", "license"),
        "normalization": ("id", "category", "input", "expected", "rule_summary", "verification_tier", "source", "license"),
    }
    req_fields = required_by_type.get(dataset_type, ("verification_tier", "source", "license"))

    for lineno, line in enumerate(lines, start=1):
        if not line.strip():
            errors.append(f"{dataset_path}:{lineno}: blank line in JSONL")
            continue
        ctx = f"{dataset_path}:{lineno}"
        try:
            rec = json.loads(line)
        except Exception as exc:
            errors.append(f"{ctx}: invalid JSON ({exc})")
            continue
        if not isinstance(rec, dict):
            errors.append(f"{ctx}: record must be a JSON object")
            continue
        count += 1

        for field in req_fields:
            if field not in rec or rec[field] is None or rec[field] == "":
                errors.append(f"{ctx}: missing required field {field!r}")

        lic = rec.get("license")
        if not is_allowed_license(str(lic or "")):
            errors.append(f"{ctx}: disallowed or missing license {lic!r}")

        rec_tier = str(rec.get("verification_tier") or "")
        if rec_tier not in VALID_TIERS:
            errors.append(f"{ctx}: invalid verification_tier {rec_tier!r}")
        elif expected_tier is not None:
            if TIER_RANK.get(rec_tier, 0) < TIER_RANK.get(expected_tier, 0):
                errors.append(
                    f"{ctx}: tier violation - {rec_tier!r} record cannot appear inside a {expected_tier!r} dataset"
                )

        if dataset_type == "vocabulary":
            freq = rec.get("frequency")
            if not isinstance(freq, int) or isinstance(freq, bool) or not (1 <= freq <= 255):
                errors.append(f"{ctx}: frequency must be integer in 1..255")
            flags = rec.get("flags")
            if not isinstance(flags, int) or isinstance(flags, bool) or flags < 0:
                errors.append(f"{ctx}: flags must be non-negative integer")
        elif dataset_type == "ngram":
            n_val = rec.get("n")
            toks = rec.get("tokens")
            if n_val not in (2, 3) or not isinstance(toks, list) or len(toks) != n_val:
                errors.append(f"{ctx}: ngram tokens length must match n (2 or 3)")
        elif dataset_type == "sentence_pair":
            if not rec.get("romanized") and not rec.get("english"):
                errors.append(f"{ctx}: sentence_pair requires romanized and/or english")
        elif dataset_type == "correction_pair":
            if rec.get("is_living_variant") is True and rec.get("auto_correct_safe") is True:
                errors.append(f"{ctx}: living orthographic variant must have auto_correct_safe=false")
        elif dataset_type == "normalization":
            rec_id = str(rec.get("id") or "")
            if rec_id in seen_ids:
                errors.append(f"{ctx}: duplicate normalization id {rec_id!r}")
            seen_ids.add(rec_id)

        errors.extend(_check_nfc_fields(rec, dataset_type, ctx))

        pii = record_pii_reasons(rec, dataset_type=dataset_type)
        if pii:
            errors.append(f"{ctx}: PII detected ({', '.join(pii)})")

    return errors, count


def _count_tsv_data_rows(tsv_path: Path) -> int:
    count = 0
    with tsv_path.open("r", encoding="utf-8") as f:
        for line in f:
            s = line.strip()
            if not s or s.startswith("#"):
                continue
            count += 1
    return count


def validate_manifest(
    manifest_path: Path,
    *,
    repo_root: Optional[Path] = None,
) -> Tuple[List[str], Optional[Dict[str, Any]]]:
    """Validates a dataset manifest for schema compliance, tier separation, license, and SHA-256."""
    repo_root = (repo_root or Path.cwd()).resolve()
    errors: List[str] = []
    if not manifest_path.exists():
        return [f"{manifest_path}: manifest file not found"], None
    try:
        m = json.loads(manifest_path.read_text(encoding="utf-8"))
    except Exception as exc:
        return [f"{manifest_path}: invalid JSON ({exc})"], None
    if not isinstance(m, dict):
        return [f"{manifest_path}: manifest must be a JSON object"], None

    required = (
        "schema_version",
        "dataset_id",
        "name",
        "dataset_type",
        "locale",
        "version",
        "verification_tier",
        "verification_status",
        "license",
        "redistribution_allowed",
        "provenance",
        "sha256",
        "record_count",
    )
    for k in required:
        if k not in m:
            errors.append(f"{manifest_path}: missing required field {k!r}")

    if m.get("schema_version") != SCHEMA_VERSION:
        errors.append(f"{manifest_path}: schema_version must be {SCHEMA_VERSION!r}")

    dtype = m.get("dataset_type")
    if dtype not in VALID_DATASET_TYPES:
        errors.append(f"{manifest_path}: invalid dataset_type {dtype!r}")

    lic = str(m.get("license") or "")
    if not is_allowed_license(lic):
        errors.append(f"{manifest_path}: disallowed or unknown license {lic!r}")

    if not isinstance(m.get("redistribution_allowed"), bool):
        errors.append(f"{manifest_path}: redistribution_allowed must be boolean")

    prov = m.get("provenance")
    if not isinstance(prov, dict):
        errors.append(f"{manifest_path}: provenance must be an object")
    else:
        for pk in ("origin", "attribution", "collected_date_utc", "provisional_frequencies"):
            if pk not in prov or prov[pk] is None or prov[pk] == "":
                errors.append(f"{manifest_path}: provenance missing required field {pk!r}")
        if isinstance(prov.get("collected_date_utc"), str) and not DATE_RE.match(prov["collected_date_utc"]):
            errors.append(f"{manifest_path}: provenance.collected_date_utc must be YYYY-MM-DD")

    tier = str(m.get("verification_tier") or "")
    status = str(m.get("verification_status") or "")
    rec_count = m.get("record_count")
    data_file = m.get("data_file")
    contains_prov = bool(m.get("contains_provisional", False))
    tiers_inc = m.get("tiers_included") or []

    if tier not in VALID_TIERS:
        errors.append(f"{manifest_path}: invalid verification_tier {tier!r}")
    else:
        # Strict tier separation enforcement
        if tier == "human-verified":
            if status == "unverified-seed":
                if rec_count != 0 or data_file is not None:
                    errors.append(
                        f"{manifest_path}: unverified-seed status is only valid for empty v0 seeds (record_count=0, data_file=null)"
                    )
            elif status != "human-verified":
                errors.append(
                    f"{manifest_path}: human-verified tier requires verification_status='human-verified', got {status!r}"
                )
            if contains_prov or any(t in PROVISIONAL_TIERS for t in tiers_inc):
                errors.append(
                    f"{manifest_path}: tier violation - human-verified manifest cannot include provisional/generated/experimental data"
                )
        elif tier == "imported":
            if status != "imported-upstream-verified":
                errors.append(
                    f"{manifest_path}: imported tier requires verification_status='imported-upstream-verified', got {status!r}"
                )
            if contains_prov or any(t in PROVISIONAL_TIERS for t in tiers_inc):
                errors.append(
                    f"{manifest_path}: tier violation - imported manifest cannot include provisional/generated/experimental data"
                )
        elif tier == "generated":
            if status != "provisional-generated":
                errors.append(
                    f"{manifest_path}: generated tier MUST have verification_status='provisional-generated' (cannot masquerade as {status!r})"
                )
        elif tier == "experimental":
            if status != "experimental-draft":
                errors.append(
                    f"{manifest_path}: experimental tier MUST have verification_status='experimental-draft' (cannot masquerade as {status!r})"
                )

    if not isinstance(rec_count, int) or isinstance(rec_count, bool) or rec_count < 0:
        errors.append(f"{manifest_path}: record_count must be a non-negative integer")

    expected_sha = m.get("sha256")
    if expected_sha is not None and (not isinstance(expected_sha, str) or not SHA256_RE.match(expected_sha)):
        errors.append(f"{manifest_path}: sha256 must be 64 lowercase hex characters or null")

    if data_file is not None:
        resolved = _resolve_data_file_path(str(data_file), manifest_path, repo_root)
        # Directory-vs-tier separation check when data_file lives inside datasets/<tier>/
        parts = resolved.parts
        if "datasets" in parts:
            ds_idx = parts.index("datasets")
            if ds_idx + 1 < len(parts) and parts[ds_idx + 1] in VALID_TIERS:
                dir_tier = parts[ds_idx + 1]
                if dir_tier != tier:
                    errors.append(
                        f"{manifest_path}: directory tier mismatch ({dir_tier!r} directory vs {tier!r} manifest)"
                    )

        if not resolved.exists():
            errors.append(f"{manifest_path}: referenced data_file not found: {resolved}")
        else:
            actual_sha = sha256_file(resolved)
            if expected_sha is None:
                errors.append(f"{manifest_path}: materialized data_file requires non-null sha256")
            elif actual_sha != expected_sha:
                errors.append(
                    f"{manifest_path}: SHA-256 mismatch for {resolved} (actual={actual_sha}, manifest={expected_sha})"
                )
            if resolved.suffix.lower() == ".jsonl":
                ds_errors, actual_count = validate_jsonl_dataset(
                    resolved,
                    dataset_type=str(dtype),
                    expected_tier=tier if tier in VALID_TIERS else None,
                )
                errors.extend(ds_errors)
                if isinstance(rec_count, int) and actual_count != rec_count:
                    errors.append(
                        f"{manifest_path}: record_count mismatch (manifest={rec_count}, actual={actual_count})"
                    )
            elif resolved.suffix.lower() == ".tsv":
                actual_count = _count_tsv_data_rows(resolved)
                if isinstance(rec_count, int) and actual_count != rec_count:
                    errors.append(
                        f"{manifest_path}: TSV row count mismatch (manifest={rec_count}, actual={actual_count})"
                    )

    return errors, m


def validate_corpus_dir(corpus_dir: Path, *, repo_root: Optional[Path] = None) -> Dict[str, Any]:
    """Validates schemas, catalog.json, all manifests, and all materialized JSONL files."""
    corpus_dir = corpus_dir.resolve()
    repo_root = (repo_root or corpus_dir.parent).resolve()
    errors: List[str] = []
    checked_schemas = 0
    checked_manifests = 0

    schemas_dir = corpus_dir / "schemas"
    if not schemas_dir.is_dir():
        errors.append(f"Missing schemas directory: {schemas_dir}")
    else:
        for schema_path in sorted(schemas_dir.glob("*.schema.json")):
            checked_schemas += 1
            errors.extend(validate_schema_file(schema_path))

    manifests_dir = corpus_dir / "manifests"
    loaded_manifests: Dict[str, Dict[str, Any]] = {}
    referenced_jsonl_paths: Set[Path] = set()
    if not manifests_dir.is_dir():
        errors.append(f"Missing manifests directory: {manifests_dir}")
    else:
        for manifest_path in sorted(manifests_dir.glob("*.manifest.json")):
            checked_manifests += 1
            m_errors, m_obj = validate_manifest(manifest_path, repo_root=repo_root)
            errors.extend(m_errors)
            if m_obj and m_obj.get("dataset_id"):
                loaded_manifests[str(m_obj["dataset_id"])] = m_obj
                if m_obj.get("data_file"):
                    resolved_df = _resolve_data_file_path(str(m_obj["data_file"]), manifest_path, repo_root)
                    referenced_jsonl_paths.add(resolved_df)

        datasets_dir = corpus_dir / "datasets"
        if datasets_dir.is_dir():
            for jsonl_file in sorted(datasets_dir.rglob("*.jsonl")):
                if jsonl_file.resolve() not in referenced_jsonl_paths:
                    errors.append(f"Unmanifested dataset file in corpus/datasets: {jsonl_file}")

        catalog_path = manifests_dir / "catalog.json"
        if not catalog_path.exists():
            errors.append(f"Missing catalog file: {catalog_path}")
        else:
            try:
                catalog = json.loads(catalog_path.read_text(encoding="utf-8"))
                for entry in catalog.get("datasets", []):
                    ds_id = entry.get("dataset_id")
                    if ds_id not in loaded_manifests:
                        errors.append(f"{catalog_path}: catalog dataset {ds_id!r} has no matching manifest")
                        continue
                    m_obj = loaded_manifests[ds_id]
                    for field in ("verification_tier", "verification_status", "license", "record_count", "sha256"):
                        if entry.get(field) != m_obj.get(field):
                            errors.append(
                                f"{catalog_path}: field {field!r} mismatch for {ds_id!r} "
                                f"(catalog={entry.get(field)!r}, manifest={m_obj.get(field)!r})"
                            )
            except Exception as exc:
                errors.append(f"{catalog_path}: invalid JSON ({exc})")

    return {
        "passed": len(errors) == 0,
        "checked_schemas": checked_schemas,
        "checked_manifests": checked_manifests,
        "error_count": len(errors),
        "errors": errors,
    }


def validate_package_manifest(pkg_manifest_path: Path) -> List[str]:
    """Validates an exported dictionary package_manifest.json and its TSV artifact."""
    errors: List[str] = []
    if not pkg_manifest_path.exists():
        return [f"{pkg_manifest_path}: package manifest not found"]
    try:
        pm = json.loads(pkg_manifest_path.read_text(encoding="utf-8"))
    except Exception as exc:
        return [f"{pkg_manifest_path}: invalid JSON ({exc})"]

    required = (
        "schema_version",
        "package_id",
        "version",
        "locale",
        "format",
        "artifact_filename",
        "source_manifest",
        "license",
        "redistribution_allowed",
        "sha256",
        "min_engine_version",
        "compatibility",
        "validation_results",
        "changelog",
        "rollback_from",
    )
    for k in required:
        if k not in pm:
            errors.append(f"{pkg_manifest_path}: missing required field {k!r}")

    if not is_allowed_license(str(pm.get("license") or "")):
        errors.append(f"{pkg_manifest_path}: disallowed license {pm.get('license')!r}")
    if not isinstance(pm.get("sha256"), str) or not SHA256_RE.match(pm["sha256"]):
        errors.append(f"{pkg_manifest_path}: invalid sha256")
    if not isinstance(pm.get("min_engine_version"), str) or not SEMVER_RE.match(pm["min_engine_version"]):
        errors.append(f"{pkg_manifest_path}: invalid min_engine_version")
    if not isinstance(pm.get("changelog"), list) or not pm["changelog"]:
        errors.append(f"{pkg_manifest_path}: changelog must be a non-empty list")

    art_name = pm.get("artifact_filename")
    if isinstance(art_name, str) and art_name:
        art_path = pkg_manifest_path.parent / art_name
        if not art_path.exists():
            errors.append(f"{pkg_manifest_path}: missing artifact {art_path}")
        else:
            actual_sha = sha256_file(art_path)
            if actual_sha != pm.get("sha256"):
                errors.append(f"{pkg_manifest_path}: artifact SHA-256 mismatch ({actual_sha} != {pm.get('sha256')})")
            lines = art_path.read_text(encoding="utf-8").splitlines()
            if not lines or not lines[0].startswith("# akshar-dict-v1 "):
                errors.append(f"{art_path}: missing '# akshar-dict-v1 ' header")
            else:
                prev_key: Optional[Tuple[int, str]] = None
                seen: Set[str] = set()
                for idx, ln in enumerate(lines[1:], start=2):
                    parts = ln.split("\t")
                    if len(parts) != 3:
                        errors.append(f"{art_path}:{idx}: expected 3 TSV columns")
                        break
                    w, fs, fls = parts
                    freq, flags = int(fs), int(fls)
                    if not (1 <= freq <= 255) or flags < 0:
                        errors.append(f"{art_path}:{idx}: invalid freq/flags")
                        break
                    if w != unicodedata.normalize("NFC", w):
                        errors.append(f"{art_path}:{idx}: non-NFC word {w!r}")
                        break
                    if w in seen:
                        errors.append(f"{art_path}:{idx}: duplicate word {w!r}")
                        break
                    seen.add(w)
                    sk = (-freq, w)
                    if prev_key is not None and sk < prev_key:
                        errors.append(f"{art_path}:{idx}: unsorted row {w!r}")
                        break
                    prev_key = sk
                if pm.get("entry_count") is not None and len(seen) != pm.get("entry_count"):
                    errors.append(f"{pkg_manifest_path}: entry_count mismatch ({pm.get('entry_count')} != {len(seen)})")
    return errors


# ---------------------------------------------------------------------------
# Subcommand Implementations: import, validate, merge, export-package
# ---------------------------------------------------------------------------

def cmd_import(args: argparse.Namespace) -> int:
    if not is_allowed_license(args.license):
        print(f"[ERROR] Disallowed or unknown license: {args.license!r}", file=sys.stderr)
        return 1
    if args.tier not in VALID_TIERS:
        print(f"[ERROR] Invalid verification tier: {args.tier!r}", file=sys.stderr)
        return 1

    overrides = load_overrides(args.override_file)
    provisional_freq = not args.calibrated_frequencies

    raw_total = 0
    accepted: List[Dict[str, Any]] = []
    rejected_counts: Dict[str, int] = {}
    pii_rejected = 0

    for input_path in args.input:
        rows = read_input_records(input_path, args.dataset_type, args.format)
        for row in rows:
            raw_total += 1
            rec, reason = canonicalize_record(
                row,
                dataset_type=args.dataset_type,
                locale=args.locale,
                source=args.source,
                license_id=args.license,
                tier=args.tier,
                default_frequency=args.default_frequency,
                provisional_frequency=provisional_freq,
            )
            if reason is not None:
                rejected_counts[reason] = rejected_counts.get(reason, 0) + 1
                if reason.startswith("pii:"):
                    pii_rejected += 1
                continue
            assert rec is not None
            accepted.append(rec)

    deduped, conflicts = deduplicate_and_resolve(
        accepted,
        dataset_type=args.dataset_type,
        overrides=overrides,
    )

    out_dir: Path = args.output_dir
    out_dir.mkdir(parents=True, exist_ok=True)
    jsonl_filename = f"{args.dataset_id}.jsonl"
    jsonl_path = out_dir / jsonl_filename
    data_sha = write_jsonl(jsonl_path, deduped)

    now_iso = utc_now_iso()
    today_iso = utc_today_iso()
    lic_meta = ALLOWED_LICENSES[args.license]
    status = TIER_TO_DEFAULT_STATUS[args.tier]
    is_provisional = args.tier in PROVISIONAL_TIERS

    schema_map = {
        "vocabulary": "corpus/schemas/vocabulary.schema.json",
        "romanized_pair": "corpus/schemas/romanized_pair.schema.json",
        "sentence_pair": "corpus/schemas/sentence_pair.schema.json",
        "ngram": "corpus/schemas/ngram.schema.json",
        "correction_pair": "corpus/schemas/correction_pair.schema.json",
        "normalization": "corpus/schemas/normalization.schema.json",
    }

    manifest = {
        "schema_version": SCHEMA_VERSION,
        "dataset_id": args.dataset_id,
        "name": args.name or args.dataset_id,
        "description": args.description or f"Imported {args.dataset_type} dataset ({args.source}).",
        "dataset_type": args.dataset_type,
        "locale": args.locale,
        "version": args.version,
        "verification_tier": args.tier,
        "verification_status": status,
        "license": args.license,
        "license_spdx": lic_meta["spdx"],
        "license_boundary": None,
        "redistribution_allowed": True,
        "provenance": {
            "origin": args.source,
            "attribution": args.attribution or args.source,
            "upstream_url": args.upstream_url,
            "reference_path": None,
            "provenance_file": None,
            "collected_date_utc": today_iso,
            "provisional_frequencies": provisional_freq,
            "notes": f"Ingested {raw_total} raw records; emitted {len(deduped)} normalized deduplicated records ({pii_rejected} PII rejected).",
        },
        "data_file": jsonl_filename,
        "schema_ref": schema_map.get(args.dataset_type),
        "sha256": data_sha,
        "record_count": len(deduped),
        "contains_provisional": is_provisional,
        "tiers_included": [args.tier] if deduped else [],
        "pii_scrubbed": True,
        "created_at_utc": now_iso,
        "updated_at_utc": now_iso,
    }
    manifest_path = out_dir / f"{args.dataset_id}.manifest.json"
    write_json_pretty(manifest_path, manifest)

    report = {
        "dataset_id": args.dataset_id,
        "raw_records": raw_total,
        "accepted_before_dedup": len(accepted),
        "emitted_records": len(deduped),
        "duplicates_collapsed": len(accepted) - len(deduped),
        "pii_rejected": pii_rejected,
        "rejected_breakdown": rejected_counts,
        "conflict_count": len(conflicts),
        "conflicts": conflicts,
        "sha256": data_sha,
    }
    write_json_pretty(out_dir / f"{args.dataset_id}.import_report.json", report)

    print(
        f"[IMPORT OK] {args.dataset_id}: {len(deduped)} records -> {jsonl_path} "
        f"(sha256={data_sha[:12]}..., pii_rejected={pii_rejected}, conflicts={len(conflicts)})"
    )
    return 0


def cmd_validate(args: argparse.Namespace) -> int:
    repo_root = (args.repo_root or Path.cwd()).resolve()
    all_errors: List[str] = []
    summary: Dict[str, Any] = {}

    if args.corpus_dir:
        res = validate_corpus_dir(args.corpus_dir, repo_root=repo_root)
        all_errors.extend(res["errors"])
        summary["corpus"] = res

    if args.manifest:
        manifest_results = []
        for mp in args.manifest:
            errs, _ = validate_manifest(mp, repo_root=repo_root)
            all_errors.extend(errs)
            manifest_results.append({"manifest": str(mp), "passed": len(errs) == 0, "errors": errs})
        summary["manifests"] = manifest_results

    if args.dataset:
        if not args.dataset_type:
            print("[ERROR] --dataset requires --dataset-type", file=sys.stderr)
            return 1
        errs, count = validate_jsonl_dataset(
            args.dataset,
            dataset_type=args.dataset_type,
            expected_tier=args.expected_tier,
        )
        all_errors.extend(errs)
        summary["dataset"] = {"path": str(args.dataset), "records": count, "passed": len(errs) == 0, "errors": errs}

    if args.package_manifest:
        pkg_results = []
        for pm in args.package_manifest:
            errs = validate_package_manifest(pm)
            all_errors.extend(errs)
            pkg_results.append({"package_manifest": str(pm), "passed": len(errs) == 0, "errors": errs})
        summary["package_manifests"] = pkg_results

    if not (args.corpus_dir or args.manifest or args.dataset or args.package_manifest):
        print("[ERROR] Provide --corpus-dir, --manifest, --dataset, or --package-manifest", file=sys.stderr)
        return 1

    summary["passed"] = len(all_errors) == 0
    summary["error_count"] = len(all_errors)

    if args.json:
        print(json.dumps(summary, indent=2, ensure_ascii=False))
    elif all_errors:
        for err in all_errors:
            print(f"[VALIDATE FAIL] {err}", file=sys.stderr)
    else:
        print("[VALIDATE OK] All checks passed (schemas, manifests, SHA-256, NFC, PII, tier separation).")

    return 0 if not all_errors else 1


def _load_records_from_manifest(manifest_path: Path, manifest: Dict[str, Any], repo_root: Path) -> List[Dict[str, Any]]:
    data_file = manifest.get("data_file")
    if not data_file:
        return []
    resolved = _resolve_data_file_path(str(data_file), manifest_path, repo_root)
    if resolved.suffix.lower() == ".jsonl":
        records: List[Dict[str, Any]] = []
        for line in resolved.read_text(encoding="utf-8").splitlines():
            if line.strip():
                records.append(json.loads(line))
        return records
    if resolved.suffix.lower() == ".tsv":
        raw_rows = read_input_records(resolved, str(manifest["dataset_type"]), fmt="tsv")
        out: List[Dict[str, Any]] = []
        for row in raw_rows:
            rec, reason = canonicalize_record(
                row,
                dataset_type=str(manifest["dataset_type"]),
                locale=str(manifest["locale"]),
                source=str(manifest["dataset_id"]),
                license_id=str(manifest["license"]),
                tier=str(manifest["verification_tier"]),
                default_frequency=128,
                provisional_frequency=bool(manifest["provenance"].get("provisional_frequencies", True)),
            )
            if reason is None and rec is not None:
                out.append(rec)
        return out
    raise ValueError(f"Unsupported data_file extension for merge/export: {resolved}")


def cmd_merge(args: argparse.Namespace) -> int:
    repo_root = (args.repo_root or Path.cwd()).resolve()
    allow_tiers = {t.strip() for t in args.allow_tiers.split(",") if t.strip()}
    invalid_tiers = allow_tiers - VALID_TIERS
    if invalid_tiers:
        print(f"[ERROR] Unknown tiers in --allow-tiers: {sorted(invalid_tiers)}", file=sys.stderr)
        return 1

    # Guardrail: provisional tiers require BOTH --include-provisional AND explicit inclusion
    if (allow_tiers & PROVISIONAL_TIERS) and not args.include_provisional:
        print(
            "[ERROR] Refusing generated/experimental tiers without explicit --include-provisional flag.",
            file=sys.stderr,
        )
        return 1
    if args.include_provisional:
        allow_tiers |= PROVISIONAL_TIERS

    loaded: List[Tuple[Path, Dict[str, Any]]] = []
    for mp in args.manifest:
        errs, m = validate_manifest(mp, repo_root=repo_root)
        if errs or m is None:
            for e in errs:
                print(f"[MERGE FAIL] Input manifest invalid: {e}", file=sys.stderr)
            return 1
        if not m.get("redistribution_allowed", False):
            print(f"[MERGE FAIL] Redistribution disallowed for {mp}", file=sys.stderr)
            return 1
        tier = str(m["verification_tier"])
        has_prov = bool(m.get("contains_provisional", False)) or (tier in PROVISIONAL_TIERS)
        if has_prov and not args.include_provisional:
            print(
                f"[MERGE FAIL] Refusing provisional/generated/experimental dataset {m['dataset_id']!r} "
                f"(tier={tier!r}). Pass --include-provisional to explicitly include and flag output.",
                file=sys.stderr,
            )
            return 1
        if tier not in allow_tiers:
            print(
                f"[MERGE FAIL] Dataset {m['dataset_id']!r} has tier {tier!r}, "
                f"not allowed by --allow-tiers={sorted(allow_tiers)}",
                file=sys.stderr,
            )
            return 1
        loaded.append((mp, m))

    if not loaded:
        print("[ERROR] Provide at least one --manifest to merge", file=sys.stderr)
        return 1

    dataset_types = {str(m["dataset_type"]) for _, m in loaded}
    if len(dataset_types) != 1:
        print(f"[MERGE FAIL] Cannot merge mixed dataset_types: {sorted(dataset_types)}", file=sys.stderr)
        return 1
    dtype = next(iter(dataset_types))

    effective_license, lic_err = resolve_effective_license([str(m["license"]) for _, m in loaded])
    if lic_err or not effective_license:
        print(f"[MERGE FAIL] {lic_err}", file=sys.stderr)
        return 1

    overrides = load_overrides(args.override_file)
    all_records: List[Dict[str, Any]] = []
    per_tier_input_counts: Dict[str, int] = {}
    tiers_seen: Set[str] = set()
    any_provisional_freq = False
    contributing_ids: List[str] = []

    for mp, m in loaded:
        contributing_ids.append(str(m["dataset_id"]))
        if m["provenance"].get("provisional_frequencies", True):
            any_provisional_freq = True
        recs = _load_records_from_manifest(mp, m, repo_root)
        for rec in recs:
            rt = str(rec.get("verification_tier") or m["verification_tier"])
            tiers_seen.add(rt)
            per_tier_input_counts[rt] = per_tier_input_counts.get(rt, 0) + 1
            all_records.append(rec)

    merged_records, conflicts = deduplicate_and_resolve(
        all_records,
        dataset_type=dtype,
        overrides=overrides,
    )

    contains_provisional = bool(tiers_seen & PROVISIONAL_TIERS) or any(
        bool(m.get("contains_provisional", False)) or m["verification_tier"] in PROVISIONAL_TIERS
        for _, m in loaded
    )
    # Merged dataset tier is ALWAYS the lowest (least-trusted) contributing tier so provisional/imported
    # data can never be silently upgraded to human-verified!
    contributing_tiers = sorted(
        tiers_seen or {str(m["verification_tier"]) for _, m in loaded},
        key=lambda t: TIER_RANK[t],
    )
    lowest_tier = contributing_tiers[0]
    merged_status = TIER_TO_DEFAULT_STATUS[lowest_tier]

    out_dir: Path = args.output_dir
    out_dir.mkdir(parents=True, exist_ok=True)
    jsonl_filename = f"{args.output_id}.jsonl"
    jsonl_path = out_dir / jsonl_filename
    data_sha = write_jsonl(jsonl_path, merged_records)

    now_iso = utc_now_iso()
    today_iso = utc_today_iso()
    locale = args.locale or str(loaded[0][1]["locale"])

    merged_manifest = {
        "schema_version": SCHEMA_VERSION,
        "dataset_id": args.output_id,
        "name": args.name or f"Merged {args.output_id}",
        "description": (
            f"Deterministic merge of {contributing_ids} under allowed tiers {sorted(allow_tiers)}."
            + (" WARNING: Contains provisional/generated data." if contains_provisional else "")
        ),
        "dataset_type": dtype,
        "locale": locale,
        "version": args.version,
        "verification_tier": lowest_tier,
        "verification_status": merged_status,
        "license": effective_license,
        "license_spdx": ALLOWED_LICENSES[effective_license]["spdx"],
        "license_boundary": (
            "Separable linguistic data pack."
            if ALLOWED_LICENSES[effective_license]["copyleft"]
            else None
        ),
        "redistribution_allowed": True,
        "provenance": {
            "origin": f"Merged via tools/corpus/akshar_corpus.py from {', '.join(contributing_ids)}",
            "attribution": "; ".join(sorted({str(m["provenance"]["attribution"]) for _, m in loaded})),
            "upstream_url": None,
            "reference_path": None,
            "provenance_file": None,
            "collected_date_utc": today_iso,
            "provisional_frequencies": any_provisional_freq,
            "source_manifests": contributing_ids,
            "notes": f"Conflicts resolved deterministically: {len(conflicts)}. Contains provisional: {contains_provisional}.",
        },
        "data_file": jsonl_filename,
        "schema_ref": loaded[0][1].get("schema_ref"),
        "sha256": data_sha,
        "record_count": len(merged_records),
        "contains_provisional": contains_provisional,
        "tiers_included": contributing_tiers,
        "pii_scrubbed": True,
        "created_at_utc": now_iso,
        "updated_at_utc": now_iso,
    }
    manifest_path = out_dir / f"{args.output_id}.manifest.json"
    write_json_pretty(manifest_path, merged_manifest)

    conflict_summary = {
        "output_id": args.output_id,
        "source_manifests": contributing_ids,
        "tiers_included": contributing_tiers,
        "contains_provisional": contains_provisional,
        "effective_license": effective_license,
        "total_input_records": len(all_records),
        "unique_output_records": len(merged_records),
        "duplicates_collapsed": len(all_records) - len(merged_records),
        "per_tier_input_counts": per_tier_input_counts,
        "conflict_count": len(conflicts),
        "conflicts": conflicts,
        "output_sha256": data_sha,
    }
    conflicts_path = out_dir / f"{args.output_id}.conflicts.json"
    write_json_pretty(conflicts_path, conflict_summary)

    print(
        f"[MERGE OK] {args.output_id}: {len(merged_records)} unique records from {len(loaded)} manifests "
        f"(tier={lowest_tier}, provisional={contains_provisional}, conflicts={len(conflicts)}, sha256={data_sha[:12]}...)"
    )
    return 0


def cmd_export_package(args: argparse.Namespace) -> int:
    repo_root = (args.repo_root or Path.cwd()).resolve()
    manifest_path: Path = args.manifest
    errs, manifest = validate_manifest(manifest_path, repo_root=repo_root)
    if errs or manifest is None:
        for e in errs:
            print(f"[EXPORT FAIL] Invalid source manifest: {e}", file=sys.stderr)
        return 1

    if manifest.get("dataset_type") != "vocabulary":
        print(
            f"[EXPORT FAIL] export-package requires dataset_type='vocabulary', got {manifest.get('dataset_type')!r}",
            file=sys.stderr,
        )
        return 1
    if not manifest.get("redistribution_allowed", False):
        print("[EXPORT FAIL] Source manifest does not permit redistribution.", file=sys.stderr)
        return 1
    if not manifest.get("sha256") or not manifest.get("data_file"):
        print("[EXPORT FAIL] Source manifest has no materialized data_file/sha256.", file=sys.stderr)
        return 1

    if not SEMVER_RE.match(args.min_engine_version):
        print(f"[EXPORT FAIL] Invalid --min-engine-version {args.min_engine_version!r}", file=sys.stderr)
        return 1

    tier = str(manifest["verification_tier"])
    contains_provisional = bool(manifest.get("contains_provisional", False)) or (tier in PROVISIONAL_TIERS)
    if contains_provisional and not args.allow_provisional:
        print(
            f"[EXPORT FAIL] Refusing to export provisional/generated/experimental dataset {manifest['dataset_id']!r} "
            f"(tier={tier!r}) without explicit --allow-provisional flag.",
            file=sys.stderr,
        )
        return 1

    records = _load_records_from_manifest(manifest_path, manifest, repo_root)
    locale = args.locale or str(manifest["locale"])
    lic = str(manifest["license"])
    lic_spdx = ALLOWED_LICENSES[lic]["spdx"]

    warnings: List[str] = []
    if contains_provisional:
        warnings.append("Package contains provisional (generated/experimental) data; not approved for verified release.")
    if manifest["provenance"].get("provisional_frequencies", True):
        warnings.append("Frequency weights are provisional pending empirical open-corpus calibration.")

    # Validate & deduplicate rows for akshar-dict-v1 export
    rows_map: Dict[str, Tuple[int, int]] = {}
    duplicate_count = 0
    invalid_count = 0
    pii_clean = True
    nfc_valid = True

    for rec in records:
        word = str(rec.get("word") or "")
        if word != unicodedata.normalize("NFC", word):
            nfc_valid = False
            invalid_count += 1
            continue
        if detect_pii(word):
            pii_clean = False
            invalid_count += 1
            continue
        if locale.startswith("ne") and not is_valid_devanagari_word(word):
            invalid_count += 1
            continue
        if locale.startswith("en") and not ENGLISH_WORD_RE.match(word):
            invalid_count += 1
            continue
        freq = clamp_freq(int(rec.get("frequency", 128)))
        flags = max(0, int(rec.get("flags", FLAG_NONE)))
        if word in rows_map:
            duplicate_count += 1
            prev_f, prev_fl = rows_map[word]
            rows_map[word] = (max(prev_f, freq), prev_fl | flags)
        else:
            rows_map[word] = (freq, flags)

    if not pii_clean or not nfc_valid:
        print(
            f"[EXPORT FAIL] Validation gate failed (nfc_valid={nfc_valid}, pii_clean={pii_clean}, invalid={invalid_count})",
            file=sys.stderr,
        )
        return 1

    sorted_rows = [(w, meta[0], meta[1]) for w, meta in rows_map.items()]
    sorted_rows.sort(key=lambda item: (-item[1], item[0]))
    if args.max_words is not None and args.max_words > 0:
        sorted_rows = sorted_rows[: args.max_words]

    out_dir: Path = args.output_dir
    out_dir.mkdir(parents=True, exist_ok=True)
    lang_code = locale.split("-")[0].lower()
    artifact_filename = args.artifact_name or f"akshar_{lang_code}_{args.version}.tsv"
    tsv_path = out_dir / artifact_filename

    header_license_tag = "LGPL-2.1-data" if lic.startswith("LGPL-2.1") else lic
    header = f"# akshar-dict-v1 locale={locale} license={header_license_tag}"
    with tsv_path.open("w", encoding="utf-8", newline="\n") as f:
        f.write(header + "\n")
        for word, freq, flags in sorted_rows:
            f.write(f"{word}\t{freq}\t{flags}\n")

    artifact_sha = sha256_file(tsv_path)
    artifact_bytes = tsv_path.stat().st_size
    manifest_sha = sha256_file(manifest_path)
    now_iso = utc_now_iso()

    changelog_entries = list(args.changelog) if args.changelog else [
        f"Exported {len(sorted_rows)} entries from {manifest['dataset_id']} ({manifest['version']})."
    ]

    package_id = args.package_id or f"akshar-{lang_code}-dict"
    tiers_included = manifest.get("tiers_included") or [tier]

    pkg_manifest = {
        "schema_version": SCHEMA_VERSION,
        "package_id": package_id,
        "version": args.version,
        "locale": locale,
        "format": "akshar-dict-v1",
        "artifact_filename": artifact_filename,
        "source_manifest": {
            "dataset_id": manifest["dataset_id"],
            "manifest_path": str(manifest_path),
            "manifest_sha256": manifest_sha,
            "dataset_sha256": manifest["sha256"],
            "version": manifest["version"],
            "verification_tier": tier,
            "contributing_manifests": manifest["provenance"].get("source_manifests", [manifest["dataset_id"]]),
        },
        "license": lic,
        "license_spdx": lic_spdx,
        "redistribution_allowed": True,
        "sha256": artifact_sha,
        "byte_size": artifact_bytes,
        "entry_count": len(sorted_rows),
        "min_engine_version": args.min_engine_version,
        "compatibility": {
            "min_engine_version": args.min_engine_version,
            "max_engine_version": args.max_engine_version,
            "dict_format": "akshar-dict-v1",
            "unicode_normalization": "NFC",
            "frequency_scale": "1..255",
            "flags_bitmask": {
                "1": "OFFENSIVE_OR_NOSUGGEST (suppress unsolicited suggestions; never censors explicit typing)",
                "2": "LIVING_VARIANT (secondary living orthographic variant)",
            },
            "dict_pipeline_compatible": True,
        },
        "contains_provisional": contains_provisional,
        "tiers_included": tiers_included,
        "validation_results": {
            "passed": invalid_count == 0 and nfc_valid and pii_clean,
            "checked_at_utc": now_iso,
            "nfc_valid": nfc_valid,
            "pii_clean": pii_clean,
            "tier_policy_passed": (not contains_provisional) or bool(args.allow_provisional),
            "duplicate_count": duplicate_count,
            "invalid_count": invalid_count,
            "entry_count": len(sorted_rows),
            "warnings": warnings,
            "errors": [],
        },
        "changelog": changelog_entries,
        "rollback_from": args.rollback_from,
        "created_at_utc": now_iso,
    }

    pkg_manifest_path = out_dir / "package_manifest.json"
    write_json_pretty(pkg_manifest_path, pkg_manifest)

    print(
        f"[EXPORT OK] {package_id} v{args.version}: {len(sorted_rows)} entries -> {tsv_path} "
        f"(sha256={artifact_sha[:12]}..., rollback_from={args.rollback_from})"
    )
    return 0


# ---------------------------------------------------------------------------
# CLI Argument Parser
# ---------------------------------------------------------------------------

def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="akshar_corpus.py",
        description="Akshar (अक्षर) reproducible multi-format Nepali corpus pipeline.",
    )
    sub = parser.add_subparsers(dest="command", required=True)

    # import
    p_imp = sub.add_parser("import", help="Import CSV/TSV/JSON/JSONL/TXT into normalized JSONL + manifest.")
    p_imp.add_argument("--input", type=Path, action="append", required=True, help="Input file path (repeatable).")
    p_imp.add_argument("--format", default="auto", choices=("auto", "csv", "tsv", "json", "jsonl", "txt"))
    p_imp.add_argument("--dataset-type", default="vocabulary", choices=sorted(VALID_DATASET_TYPES - {"mixed"}))
    p_imp.add_argument("--output-dir", type=Path, required=True, help="Output directory for JSONL & manifest.")
    p_imp.add_argument("--dataset-id", required=True, help="Stable kebab-case dataset ID.")
    p_imp.add_argument("--name", default=None, help="Human-readable dataset name.")
    p_imp.add_argument("--description", default=None, help="Honest dataset description.")
    p_imp.add_argument("--source", required=True, help="Provenance origin identifier.")
    p_imp.add_argument("--attribution", default=None, help="Attribution string (defaults to --source).")
    p_imp.add_argument("--upstream-url", default=None, help="Optional upstream URL.")
    p_imp.add_argument("--license", required=True, help="Allowed license ID (e.g. CC0-1.0, MIT, LGPL-2.1-only).")
    p_imp.add_argument("--tier", required=True, choices=sorted(VALID_TIERS), help="Provenance verification tier.")
    p_imp.add_argument("--locale", default="ne-NP", help="BCP-47 locale (default: ne-NP).")
    p_imp.add_argument("--version", default="0.1.0", help="Dataset version string (default: 0.1.0).")
    p_imp.add_argument("--default-frequency", type=int, default=128, help="Default frequency 1..255 (default: 128).")
    p_imp.add_argument("--calibrated-frequencies", action="store_true", help="Mark frequencies as empirically calibrated.")
    p_imp.add_argument("--override-file", type=Path, default=None, help="Optional JSON/TSV explicit override file.")
    p_imp.set_defaults(func=cmd_import)

    # validate
    p_val = sub.add_parser("validate", help="Validate corpus schemas, manifests, SHA-256, NFC, PII & tier separation.")
    p_val.add_argument("--corpus-dir", type=Path, default=None, help="Validate entire corpus/ directory.")
    p_val.add_argument("--manifest", type=Path, action="append", default=None, help="Manifest file to validate (repeatable).")
    p_val.add_argument("--package-manifest", type=Path, action="append", default=None, help="Dictionary package_manifest.json to validate.")
    p_val.add_argument("--dataset", type=Path, default=None, help="Standalone JSONL dataset file to validate.")
    p_val.add_argument("--dataset-type", default=None, choices=sorted(VALID_DATASET_TYPES - {"mixed"}))
    p_val.add_argument("--expected-tier", default=None, choices=sorted(VALID_TIERS))
    p_val.add_argument("--repo-root", type=Path, default=None, help="Repository root for resolving relative paths.")
    p_val.add_argument("--json", action="store_true", help="Emit structured JSON validation summary.")
    p_val.set_defaults(func=cmd_validate)

    # merge
    p_mrg = sub.add_parser("merge", help="Deterministically merge multiple validated datasets under tier policy.")
    p_mrg.add_argument("--manifest", type=Path, action="append", required=True, help="Input manifest (repeatable).")
    p_mrg.add_argument("--output-dir", type=Path, required=True, help="Output directory for merged JSONL, manifest & conflicts.")
    p_mrg.add_argument("--output-id", required=True, help="Dataset ID for merged output.")
    p_mrg.add_argument("--name", default=None)
    p_mrg.add_argument("--locale", default=None)
    p_mrg.add_argument("--version", default="0.1.0")
    p_mrg.add_argument("--allow-tiers", default="human-verified,imported", help="Comma-separated allowed tiers.")
    p_mrg.add_argument("--include-provisional", action="store_true", help="Explicitly allow generated/experimental tiers and flag output.")
    p_mrg.add_argument("--override-file", type=Path, default=None, help="Optional JSON/TSV explicit override file.")
    p_mrg.add_argument("--repo-root", type=Path, default=None)
    p_mrg.set_defaults(func=cmd_merge)

    # export-package
    p_exp = sub.add_parser("export-package", help="Export akshar-dict-v1 TSV + package_manifest.json.")
    p_exp.add_argument("--manifest", type=Path, required=True, help="Validated vocabulary dataset manifest.")
    p_exp.add_argument("--output-dir", type=Path, required=True, help="Output package directory.")
    p_exp.add_argument("--version", required=True, help="Package version (e.g. 1.0.0 or v2).")
    p_exp.add_argument("--package-id", default=None, help="Package ID (default: akshar-<lang>-dict).")
    p_exp.add_argument("--artifact-name", default=None, help="Optional custom TSV filename.")
    p_exp.add_argument("--locale", default=None, help="Locale override (default from manifest).")
    p_exp.add_argument("--min-engine-version", default="1.0.0", help="Minimum Akshar engine semver (default: 1.0.0).")
    p_exp.add_argument("--max-engine-version", default=None, help="Optional maximum Akshar engine semver.")
    p_exp.add_argument("--changelog", action="append", default=[], help="Changelog bullet (repeatable).")
    p_exp.add_argument("--rollback-from", default=None, help="Previous stable package version for rollback traceability.")
    p_exp.add_argument("--allow-provisional", action="store_true", help="Allow exporting provisional/generated manifests.")
    p_exp.add_argument("--max-words", type=int, default=None, help="Optional maximum vocabulary size cap.")
    p_exp.add_argument("--repo-root", type=Path, default=None)
    p_exp.set_defaults(func=cmd_export_package)

    return parser


def main(argv: Optional[Sequence[str]] = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)
    return int(args.func(args))


if __name__ == "__main__":
    raise SystemExit(main())
