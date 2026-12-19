#!/usr/bin/env python3
# Copyright 2026 The Akshar Contributors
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

"""Dataset integrity, schema, manifest SHA-256, and training-pair leakage checker.

Validates all benchmark JSONL datasets under ``benchmarks/datasets/``:
  1. Manifest presence, required metadata, exact item counts, and SHA-256 digests.
  2. Strict per-dataset JSONL schema compliance and Unicode NFC normalization.
  3. Zero duplicate IDs across all benchmark files and zero duplicate inputs
     within any dataset category.
  4. Zero pair-level or sentence-level leakage against supplied training/corpus
     pair files (``--training-pairs``).
  5. Optional informational ``vocab_coverage_ratio`` reporting against a unigram
     dictionary file (``--vocab-file``), cleanly separated from pair-level leakage.
"""

from __future__ import annotations

import argparse
import csv
import hashlib
import json
import sys
import unicodedata
from collections import Counter
from pathlib import Path
from typing import Any, Dict, Iterable, List, Optional, Sequence, Set, Tuple

DEFAULT_DATASETS_DIR = Path(__file__).resolve().parent.parent / "datasets"

REQUIRED_MANIFEST_KEYS = (
    "schema_version",
    "dataset_version",
    "license",
    "status",
    "total_seed_items",
    "files",
)


def sha256_file(path: Path) -> str:
    """Compute lowercase hexadecimal SHA-256 digest of ``path``."""
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(65536), b""):
            digest.update(chunk)
    return digest.hexdigest()


def is_nfc(text: str) -> bool:
    """Return True iff ``text`` is already in Unicode Normalization Form C."""
    return unicodedata.normalize("NFC", text) == text


def contains_devanagari(text: str) -> bool:
    """Return True if ``text`` contains any Devanagari codepoint."""
    for ch in text:
        cp = ord(ch)
        if (0x0900 <= cp <= 0x097F) or (0xA8E0 <= cp <= 0xA8FF):
            return True
    return False


def normalize_key(text: str) -> str:
    """Normalize a string for duplicate/leakage key comparison."""
    return unicodedata.normalize("NFC", text).strip().casefold()


def _validate_nfc_field(
    errors: List[str], dataset_name: str, line_no: int, field: str, value: str
) -> None:
    if not is_nfc(value):
        errors.append(
            f"{dataset_name}:{line_no}: field '{field}' is not Unicode NFC: {value!r}"
        )


def _validate_string_list(
    errors: List[str],
    dataset_name: str,
    line_no: int,
    field: str,
    value: Any,
    allow_empty_items: bool = False,
) -> None:
    if not isinstance(value, list):
        errors.append(f"{dataset_name}:{line_no}: field '{field}' must be a list")
        return
    for idx, item in enumerate(value):
        if not isinstance(item, str):
            errors.append(
                f"{dataset_name}:{line_no}: field '{field}[{idx}]' must be a string"
            )
            continue
        if not allow_empty_items and not item:
            errors.append(
                f"{dataset_name}:{line_no}: field '{field}[{idx}]' must not be empty"
            )
        _validate_nfc_field(errors, dataset_name, line_no, f"{field}[{idx}]", item)


def _validate_record_schema(
    dataset_name: str, line_no: int, record: Dict[str, Any], errors: List[str]
) -> None:
    """Validate schema invariants specific to each Akshar benchmark dataset."""
    for req in ("id", "input", "expected", "category"):
        if req not in record:
            errors.append(f"{dataset_name}:{line_no}: missing required key '{req}'")
        elif not isinstance(record[req], str) or not record[req].strip():
            errors.append(
                f"{dataset_name}:{line_no}: key '{req}' must be a non-empty string"
            )

    if isinstance(record.get("input"), str):
        _validate_nfc_field(errors, dataset_name, line_no, "input", record["input"])
    if isinstance(record.get("expected"), str):
        _validate_nfc_field(
            errors, dataset_name, line_no, "expected", record["expected"]
        )

    if dataset_name == "romanized_words":
        if "acceptable_alternatives" not in record:
            errors.append(
                f"{dataset_name}:{line_no}: missing required key 'acceptable_alternatives'"
            )
        else:
            _validate_string_list(
                errors,
                dataset_name,
                line_no,
                "acceptable_alternatives",
                record["acceptable_alternatives"],
            )
        script_target = record.get("script_target")
        if script_target not in ("devanagari", "latin"):
            errors.append(
                f"{dataset_name}:{line_no}: 'script_target' must be 'devanagari' or 'latin'"
            )

    elif dataset_name == "romanized_sentences":
        if "acceptable_alternatives" not in record:
            errors.append(
                f"{dataset_name}:{line_no}: missing required key 'acceptable_alternatives'"
            )
        else:
            _validate_string_list(
                errors,
                dataset_name,
                line_no,
                "acceptable_alternatives",
                record["acceptable_alternatives"],
            )
        alignments = record.get("word_alignments")
        if not isinstance(alignments, list) or not alignments:
            errors.append(
                f"{dataset_name}:{line_no}: 'word_alignments' must be a non-empty list"
            )
        else:
            in_tokens: List[str] = []
            exp_tokens: List[str] = []
            for idx, align in enumerate(alignments):
                if not isinstance(align, dict):
                    errors.append(
                        f"{dataset_name}:{line_no}: word_alignments[{idx}] must be an object"
                    )
                    continue
                for k in ("input", "expected", "script"):
                    if not isinstance(align.get(k), str) or not align[k]:
                        errors.append(
                            f"{dataset_name}:{line_no}: word_alignments[{idx}].{k} must be a non-empty string"
                        )
                if isinstance(align.get("input"), str):
                    _validate_nfc_field(
                        errors,
                        dataset_name,
                        line_no,
                        f"word_alignments[{idx}].input",
                        align["input"],
                    )
                    in_tokens.append(align["input"])
                if isinstance(align.get("expected"), str):
                    _validate_nfc_field(
                        errors,
                        dataset_name,
                        line_no,
                        f"word_alignments[{idx}].expected",
                        align["expected"],
                    )
                    exp_tokens.append(align["expected"])
            if isinstance(record.get("input"), str) and " ".join(in_tokens) != record["input"]:
                errors.append(
                    f"{dataset_name}:{line_no}: word_alignments inputs do not reconstruct 'input'"
                )
            if isinstance(record.get("expected"), str) and " ".join(exp_tokens) != record["expected"]:
                errors.append(
                    f"{dataset_name}:{line_no}: word_alignments expected tokens do not reconstruct 'expected'"
                )

    elif dataset_name == "spelling_correction":
        if "acceptable_alternatives" not in record:
            errors.append(
                f"{dataset_name}:{line_no}: missing required key 'acceptable_alternatives'"
            )
        else:
            _validate_string_list(
                errors,
                dataset_name,
                line_no,
                "acceptable_alternatives",
                record["acceptable_alternatives"],
            )
        mna = record.get("must_not_autocorrect")
        if not isinstance(mna, bool):
            errors.append(
                f"{dataset_name}:{line_no}: 'must_not_autocorrect' must be a boolean"
            )
        elif isinstance(record.get("input"), str) and isinstance(record.get("expected"), str):
            if mna and record["input"] != record["expected"]:
                errors.append(
                    f"{dataset_name}:{line_no}: must_not_autocorrect=true requires expected == input"
                )
            if not mna and record["input"] == record["expected"]:
                errors.append(
                    f"{dataset_name}:{line_no}: must_not_autocorrect=false requires expected != input"
                )
        if "is_valid_no_change" in record:
            ivnc = record.get("is_valid_no_change")
            if not isinstance(ivnc, bool):
                errors.append(
                    f"{dataset_name}:{line_no}: 'is_valid_no_change' must be a boolean"
                )
            elif isinstance(mna, bool) and ivnc != mna:
                errors.append(
                    f"{dataset_name}:{line_no}: 'is_valid_no_change' must match 'must_not_autocorrect'"
                )

    elif dataset_name == "contextual_prediction":
        if "acceptable_alternatives" not in record:
            errors.append(
                f"{dataset_name}:{line_no}: missing required key 'acceptable_alternatives'"
            )
        else:
            _validate_string_list(
                errors,
                dataset_name,
                line_no,
                "acceptable_alternatives",
                record["acceptable_alternatives"],
            )
        prev = record.get("previous")
        if not isinstance(prev, str) or not prev.strip():
            errors.append(
                f"{dataset_name}:{line_no}: 'previous' must be a non-empty string"
            )
        else:
            _validate_nfc_field(errors, dataset_name, line_no, "previous", prev)
        prev_prev = record.get("previous_previous")
        if prev_prev is not None:
            if not isinstance(prev_prev, str) or not prev_prev.strip():
                errors.append(
                    f"{dataset_name}:{line_no}: 'previous_previous' must be null or a non-empty string"
                )
            else:
                _validate_nfc_field(errors, dataset_name, line_no, "previous_previous", prev_prev)
        if isinstance(prev, str) and prev.strip() and isinstance(record.get("input"), str):
            expected_input = f"{prev_prev} {prev}" if isinstance(prev_prev, str) and prev_prev.strip() else prev
            if record["input"] != expected_input:
                errors.append(
                    f"{dataset_name}:{line_no}: 'input' ({record['input']!r}) must equal context ({expected_input!r})"
                )

    elif dataset_name == "unicode_composition":
        op = record.get("operation")
        if op not in ("compose", "eyelash_ra", "preeti_ikar_reorder", "backspace_delete"):
            errors.append(
                f"{dataset_name}:{line_no}: invalid 'operation': {op!r}"
            )
        seq = record.get("input_sequence")
        if not isinstance(seq, list) or not seq:
            errors.append(
                f"{dataset_name}:{line_no}: 'input_sequence' must be a non-empty list"
            )
        else:
            _validate_string_list(errors, dataset_name, line_no, "input_sequence", seq)
        cps = record.get("expected_codepoints")
        if not isinstance(cps, list) or not cps:
            errors.append(
                f"{dataset_name}:{line_no}: 'expected_codepoints' must be a non-empty list"
            )
        elif isinstance(record.get("expected"), str):
            actual_cps = [f"U+{ord(ch):04X}" for ch in record["expected"]]
            if cps != actual_cps:
                errors.append(
                    f"{dataset_name}:{line_no}: 'expected_codepoints' {cps} does not match "
                    f"actual codepoints {actual_cps} of 'expected'"
                )


def load_training_pairs(
    paths: Sequence[Path],
) -> Tuple[Set[Tuple[str, str]], Set[str], List[Tuple[str, int, str, str]], List[str]]:
    """Load training/corpus pair files (JSONL, TSV, or CSV) for leakage detection.

    Returns ``(pair_set, sentence_text_set, provenance_rows, parse_errors)``.
    """
    pair_set: Set[Tuple[str, str]] = set()
    sentence_texts: Set[str] = set()
    rows: List[Tuple[str, int, str, str]] = []
    errors: List[str] = []

    input_keys = ("input", "source", "romanized", "typo", "src", "text")
    target_keys = ("expected", "target", "devanagari", "correction", "tgt", "output")

    for path in paths:
        if not path.exists():
            errors.append(f"Training pair file does not exist: {path}")
            continue
        suffix = path.suffix.lower()
        try:
            content = path.read_text(encoding="utf-8")
        except (OSError, UnicodeDecodeError) as exc:
            errors.append(f"Failed reading training pair file {path}: {exc}")
            continue

        if suffix == ".jsonl":
            for line_no, raw_line in enumerate(content.splitlines(), start=1):
                line = raw_line.strip()
                if not line:
                    continue
                try:
                    obj = json.loads(line)
                except json.JSONDecodeError as exc:
                    errors.append(f"{path}:{line_no}: invalid JSON: {exc}")
                    continue
                if not isinstance(obj, dict):
                    errors.append(f"{path}:{line_no}: expected JSON object")
                    continue
                src_val = next((obj[k] for k in input_keys if isinstance(obj.get(k), str)), None)
                tgt_val = next((obj[k] for k in target_keys if isinstance(obj.get(k), str)), None)
                if src_val is not None and tgt_val is not None:
                    nk_src = normalize_key(src_val)
                    nk_tgt = normalize_key(tgt_val)
                    pair_set.add((nk_src, nk_tgt))
                    rows.append((str(path), line_no, nk_src, nk_tgt))
                    if " " in nk_src:
                        sentence_texts.add(nk_src)
                    if " " in nk_tgt:
                        sentence_texts.add(nk_tgt)
                elif src_val is not None and " " in src_val.strip():
                    sentence_texts.add(normalize_key(src_val))
        elif suffix in (".tsv", ".csv"):
            delimiter = "\t" if suffix == ".tsv" else ","
            reader = csv.reader(content.splitlines(), delimiter=delimiter)
            for line_no, row in enumerate(reader, start=1):
                if not row or row[0].strip().startswith("#"):
                    continue
                if len(row) >= 2:
                    nk_src = normalize_key(row[0])
                    nk_tgt = normalize_key(row[1])
                    if not nk_src or not nk_tgt:
                        continue
                    pair_set.add((nk_src, nk_tgt))
                    rows.append((str(path), line_no, nk_src, nk_tgt))
                    if " " in nk_src:
                        sentence_texts.add(nk_src)
                    if " " in nk_tgt:
                        sentence_texts.add(nk_tgt)
                elif len(row) == 1 and " " in row[0].strip():
                    sentence_texts.add(normalize_key(row[0]))
        else:
            # Plain text: tab-separated pairs or one sentence per line
            for line_no, raw_line in enumerate(content.splitlines(), start=1):
                line = raw_line.strip()
                if not line or line.startswith("#"):
                    continue
                if "\t" in line:
                    parts = line.split("\t")
                    if len(parts) >= 2:
                        nk_src = normalize_key(parts[0])
                        nk_tgt = normalize_key(parts[1])
                        pair_set.add((nk_src, nk_tgt))
                        rows.append((str(path), line_no, nk_src, nk_tgt))
                        if " " in nk_src:
                            sentence_texts.add(nk_src)
                        if " " in nk_tgt:
                            sentence_texts.add(nk_tgt)
                        continue
                if " " in line:
                    sentence_texts.add(normalize_key(line))

    return pair_set, sentence_texts, rows, errors


def load_vocab_unigrams(vocab_path: Path) -> Tuple[Set[str], List[str]]:
    """Load unigram vocabulary entries from a TSV or plain-text wordlist."""
    vocab: Set[str] = set()
    errors: List[str] = []
    if not vocab_path.exists():
        errors.append(f"Vocab file does not exist: {vocab_path}")
        return vocab, errors
    try:
        content = vocab_path.read_text(encoding="utf-8")
    except (OSError, UnicodeDecodeError) as exc:
        errors.append(f"Failed reading vocab file {vocab_path}: {exc}")
        return vocab, errors

    for raw_line in content.splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#"):
            continue
        token = line.split("\t")[0].split()[0]
        if token:
            vocab.add(unicodedata.normalize("NFC", token))
    return vocab, errors


def compute_vocab_coverage(
    datasets: Dict[str, List[Dict[str, Any]]], vocab: Set[str]
) -> Dict[str, Any]:
    """Compute informational unigram dictionary coverage over Devanagari targets."""
    target_tokens: Set[str] = set()
    for name, records in datasets.items():
        if name == "unicode_composition":
            continue
        for rec in records:
            if name == "romanized_sentences":
                for align in rec.get("word_alignments", []):
                    tok = align.get("expected", "").strip("?।,.")
                    if tok and contains_devanagari(tok):
                        target_tokens.add(unicodedata.normalize("NFC", tok))
            else:
                exp = rec.get("expected", "")
                if exp and contains_devanagari(exp):
                    target_tokens.add(unicodedata.normalize("NFC", exp))

    covered = sum(1 for tok in target_tokens if tok in vocab)
    total = len(target_tokens)
    ratio = (covered / total) if total > 0 else 0.0
    return {
        "note": "Informational unigram dictionary coverage (NOT training-pair leakage)",
        "unique_devanagari_benchmark_tokens": total,
        "covered_tokens": covered,
        "vocab_coverage_ratio": round(ratio, 6),
    }


def run_checks(
    datasets_dir: Path = DEFAULT_DATASETS_DIR,
    training_pair_paths: Sequence[Path] = (),
    vocab_file: Optional[Path] = None,
) -> Dict[str, Any]:
    """Execute full manifest, schema, NFC, duplicate, and leakage verification."""
    errors: List[str] = []
    warnings: List[str] = []
    datasets: Dict[str, List[Dict[str, Any]]] = {}
    dataset_stats: Dict[str, Dict[str, Any]] = {}

    manifest_path = datasets_dir / "MANIFEST.json"
    if not manifest_path.exists():
        return {
            "passed": False,
            "datasets_dir": str(datasets_dir),
            "errors": [f"Missing MANIFEST.json in {datasets_dir}"],
            "warnings": warnings,
            "datasets": dataset_stats,
            "leakage_findings": [],
        }

    try:
        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        return {
            "passed": False,
            "datasets_dir": str(datasets_dir),
            "errors": [f"Failed parsing MANIFEST.json: {exc}"],
            "warnings": warnings,
            "datasets": dataset_stats,
            "leakage_findings": [],
        }

    for key in REQUIRED_MANIFEST_KEYS:
        if key not in manifest:
            errors.append(f"MANIFEST.json: missing required top-level key '{key}'")

    manifest_files = manifest.get("files", [])
    if not isinstance(manifest_files, list) or not manifest_files:
        errors.append("MANIFEST.json: 'files' must be a non-empty list")
        manifest_files = []

    registered_paths: Set[str] = set()
    global_ids: Dict[str, str] = {}
    total_actual_items = 0

    for entry in manifest_files:
        name = entry.get("name", "<unknown>")
        rel_path = entry.get("path", "")
        registered_paths.add(rel_path)
        file_path = datasets_dir / rel_path
        if not file_path.exists():
            errors.append(f"MANIFEST.json: listed file does not exist: {rel_path}")
            continue

        actual_sha = sha256_file(file_path)
        expected_sha = entry.get("sha256", "")
        if actual_sha != expected_sha:
            errors.append(
                f"SHA-256 mismatch for {rel_path}: manifest={expected_sha}, actual={actual_sha}"
            )

        records: List[Dict[str, Any]] = []
        seen_inputs_in_category: Dict[str, Dict[str, int]] = {}
        seen_inputs_in_file: Dict[str, int] = {}
        category_counts: Counter[str] = Counter()

        try:
            raw_text = file_path.read_text(encoding="utf-8")
        except UnicodeDecodeError as exc:
            errors.append(f"{rel_path}: invalid UTF-8 encoding: {exc}")
            continue

        for line_no, raw_line in enumerate(raw_text.splitlines(), start=1):
            stripped = raw_line.strip()
            if not stripped:
                continue
            try:
                rec = json.loads(stripped)
            except json.JSONDecodeError as exc:
                errors.append(f"{rel_path}:{line_no}: invalid JSON: {exc}")
                continue
            if not isinstance(rec, dict):
                errors.append(f"{rel_path}:{line_no}: JSON line must be an object")
                continue

            _validate_record_schema(name, line_no, rec, errors)

            rec_id = rec.get("id")
            if isinstance(rec_id, str):
                if rec_id in global_ids:
                    errors.append(
                        f"{rel_path}:{line_no}: duplicate ID '{rec_id}' "
                        f"(already seen in {global_ids[rec_id]})"
                    )
                else:
                    global_ids[rec_id] = f"{rel_path}:{line_no}"

            rec_input = rec.get("input")
            rec_cat = rec.get("category")
            if isinstance(rec_input, str) and isinstance(rec_cat, str):
                norm_in = normalize_key(rec_input)
                cat_map = seen_inputs_in_category.setdefault(rec_cat, {})
                if norm_in in cat_map:
                    errors.append(
                        f"{rel_path}:{line_no}: duplicate input {rec_input!r} "
                        f"in category '{rec_cat}' (first seen at line {cat_map[norm_in]})"
                    )
                else:
                    cat_map[norm_in] = line_no

                if norm_in in seen_inputs_in_file:
                    errors.append(
                        f"{rel_path}:{line_no}: duplicate input {rec_input!r} "
                        f"within dataset '{name}' (first seen at line {seen_inputs_in_file[norm_in]})"
                    )
                else:
                    seen_inputs_in_file[norm_in] = line_no

                category_counts[rec_cat] += 1

            records.append(rec)

        datasets[name] = records
        actual_count = len(records)
        total_actual_items += actual_count
        expected_count = entry.get("item_count")
        if actual_count != expected_count:
            errors.append(
                f"Item count mismatch for {rel_path}: manifest={expected_count}, actual={actual_count}"
            )

        manifest_cat_counts = entry.get("category_counts")
        if isinstance(manifest_cat_counts, dict) and dict(category_counts) != manifest_cat_counts:
            errors.append(
                f"Category count mismatch for {rel_path}: "
                f"manifest={manifest_cat_counts}, actual={dict(category_counts)}"
            )

        dataset_stats[name] = {
            "path": rel_path,
            "item_count": actual_count,
            "sha256": actual_sha,
            "category_counts": dict(category_counts),
        }

    # Ensure no unregistered .jsonl files exist in datasets_dir
    for jsonl_path in sorted(datasets_dir.glob("*.jsonl")):
        if jsonl_path.name not in registered_paths:
            errors.append(
                f"Unregistered JSONL dataset found in {datasets_dir}: {jsonl_path.name}"
            )

    if manifest.get("total_seed_items") != total_actual_items:
        errors.append(
            f"MANIFEST.json: total_seed_items={manifest.get('total_seed_items')} "
            f"does not match sum of dataset counts={total_actual_items}"
        )

    # Verify strict cross-suite disjointness when manifest declares `disjoint_from`
    disjoint_rel = manifest.get("disjoint_from")
    if isinstance(disjoint_rel, str) and disjoint_rel.strip():
        other_dir = (datasets_dir / disjoint_rel).resolve()
        other_manifest_path = other_dir / "MANIFEST.json"
        if not other_manifest_path.exists():
            errors.append(f"MANIFEST.json: disjoint_from directory missing MANIFEST.json: {other_dir}")
        else:
            try:
                other_manifest = json.loads(other_manifest_path.read_text(encoding="utf-8"))
                other_ids: Dict[str, str] = {}
                other_inputs_by_name: Dict[str, Set[str]] = {}
                for other_entry in other_manifest.get("files", []):
                    o_name = other_entry.get("name", "")
                    o_path = other_dir / other_entry.get("path", "")
                    if not o_path.exists():
                        continue
                    o_inputs = other_inputs_by_name.setdefault(o_name, set())
                    for o_line in o_path.read_text(encoding="utf-8").splitlines():
                        o_line = o_line.strip()
                        if not o_line:
                            continue
                        o_rec = json.loads(o_line)
                        if isinstance(o_rec.get("id"), str):
                            other_ids[o_rec["id"]] = f"{o_name}"
                        if isinstance(o_rec.get("input"), str):
                            o_inputs.add(normalize_key(o_rec["input"]))
                for name, records in datasets.items():
                    o_inputs = other_inputs_by_name.get(name, set())
                    for rec in records:
                        rid = rec.get("id")
                        if isinstance(rid, str) and rid in other_ids:
                            errors.append(
                                f"CROSS-SUITE OVERLAP [{name}:{rid}]: duplicate ID also exists in {other_manifest.get('dataset_version')}"
                            )
                        rin = rec.get("input")
                        if isinstance(rin, str) and normalize_key(rin) in o_inputs:
                            errors.append(
                                f"CROSS-SUITE OVERLAP [{name}:{rid}]: input {rin!r} overlaps with {other_manifest.get('dataset_version')}"
                            )
            except (OSError, json.JSONDecodeError) as exc:
                errors.append(f"Failed verifying disjoint_from manifest {other_manifest_path}: {exc}")

    # Verify any registered expanded suites (e.g. 0.2.0-expanded under v2_realworld/)
    expanded_results: Dict[str, Any] = {}
    expanded_suites = manifest.get("expanded_suites")
    if isinstance(expanded_suites, list):
        for suite_entry in expanded_suites:
            if not isinstance(suite_entry, dict):
                errors.append("MANIFEST.json: expanded_suites entries must be objects")
                continue
            suite_ver = str(suite_entry.get("dataset_version", "<unknown>"))
            suite_dir_rel = suite_entry.get("suite_dir", "")
            suite_dir = (datasets_dir / suite_dir_rel).resolve()
            if not suite_dir.is_dir():
                errors.append(f"MANIFEST.json: expanded suite directory does not exist: {suite_dir_rel}")
                continue
            sub_res = run_checks(datasets_dir=suite_dir)
            expanded_results[suite_ver] = {
                "passed": sub_res["passed"],
                "total_items": sub_res.get("total_items", 0),
                "status": sub_res.get("status"),
                "datasets": sub_res.get("datasets", {}),
            }
            if not sub_res["passed"]:
                for sub_err in sub_res["errors"]:
                    errors.append(f"expanded_suite[{suite_ver}]: {sub_err}")
            if suite_entry.get("total_items") != sub_res.get("total_items"):
                errors.append(
                    f"MANIFEST.json: expanded_suite[{suite_ver}] total_items={suite_entry.get('total_items')} "
                    f"does not match sub-manifest total_items={sub_res.get('total_items')}"
                )
            for f_entry in suite_entry.get("files", []):
                f_name = f_entry.get("name", "<unknown>")
                f_path = datasets_dir / f_entry.get("path", "")
                if not f_path.exists():
                    errors.append(f"MANIFEST.json: expanded_suite[{suite_ver}] file missing: {f_entry.get('path')}")
                    continue
                actual_sha = sha256_file(f_path)
                if actual_sha != f_entry.get("sha256"):
                    errors.append(
                        f"SHA-256 mismatch for expanded_suite[{suite_ver}] {f_entry.get('path')}: "
                        f"manifest={f_entry.get('sha256')}, actual={actual_sha}"
                    )
                sub_ds = sub_res.get("datasets", {}).get(f_name)
                if not sub_ds or sub_ds.get("item_count") != f_entry.get("item_count"):
                    errors.append(
                        f"Item count mismatch for expanded_suite[{suite_ver}] {f_name}: "
                        f"root_manifest={f_entry.get('item_count')}, sub_manifest={sub_ds.get('item_count') if sub_ds else None}"
                    )

    # Cross-dataset training-pair leakage check
    leakage_findings: List[Dict[str, Any]] = []
    if training_pair_paths:
        pair_set, sentence_texts, _, tp_errors = load_training_pairs(training_pair_paths)
        errors.extend(tp_errors)
        for name, records in datasets.items():
            for rec in records:
                rec_id = rec.get("id", "<unknown>")
                nk_in = normalize_key(str(rec.get("input", "")))
                nk_exp = normalize_key(str(rec.get("expected", "")))
                targets = [nk_exp] + [
                    normalize_key(str(alt))
                    for alt in (rec.get("acceptable_alternatives") or ())
                ]
                for nk_tgt in targets:
                    if (nk_in, nk_tgt) in pair_set:
                        finding = {
                            "type": "training_pair_overlap",
                            "dataset": name,
                            "id": rec_id,
                            "input": rec.get("input"),
                            "expected": rec.get("expected"),
                        }
                        leakage_findings.append(finding)
                        errors.append(
                            f"LEAKAGE [{name}:{rec_id}]: training pair overlap for "
                            f"({rec.get('input')!r} -> {rec.get('expected')!r})"
                        )
                        break

                if name == "romanized_sentences":
                    if nk_in in sentence_texts or any(t in sentence_texts for t in targets):
                        finding = {
                            "type": "sentence_text_overlap",
                            "dataset": name,
                            "id": rec_id,
                            "input": rec.get("input"),
                            "expected": rec.get("expected"),
                        }
                        leakage_findings.append(finding)
                        errors.append(
                            f"LEAKAGE [{name}:{rec_id}]: training sentence text overlap for "
                            f"{rec.get('input')!r}"
                        )

    result: Dict[str, Any] = {
        "passed": len(errors) == 0,
        "dataset_version": manifest.get("dataset_version"),
        "status": manifest.get("status"),
        "license": manifest.get("license"),
        "total_items": total_actual_items,
        "datasets_dir": str(datasets_dir),
        "datasets": dataset_stats,
        "expanded_suites": expanded_results,
        "training_pairs_checked": [str(p) for p in training_pair_paths],
        "leakage_findings": leakage_findings,
        "errors": errors,
        "warnings": warnings,
    }

    if vocab_file is not None:
        vocab, vocab_errors = load_vocab_unigrams(vocab_file)
        if vocab_errors:
            errors.extend(vocab_errors)
            result["passed"] = False
        else:
            result["vocab_coverage"] = compute_vocab_coverage(datasets, vocab)

    return result


def _format_text_report(result: Dict[str, Any]) -> str:
    lines: List[str] = [
        "Akshar Benchmark Dataset Validation & Leakage Report",
        "=" * 52,
        f"Dataset Version : {result.get('dataset_version')}",
        f"Status          : {result.get('status')}",
        f"License         : {result.get('license')}",
        f"Total Seed Items: {result.get('total_items')}",
        f"Result          : {'PASS' if result['passed'] else 'FAIL'}",
        "",
        "Datasets Verified:",
    ]
    for name, info in result.get("datasets", {}).items():
        lines.append(
            f"  - {name} ({info['path']}): {info['item_count']} items | sha256={info['sha256'][:16]}..."
        )
    if result.get("expanded_suites"):
        lines.append("")
        lines.append("Expanded Suites Verified:")
        for sver, sinfo in result["expanded_suites"].items():
            status_str = "PASS" if sinfo.get("passed") else "FAIL"
            lines.append(
                f"  - {sver} ({sinfo.get('status')}): {sinfo.get('total_items')} items [{status_str}]"
            )
    if result.get("training_pairs_checked"):
        lines.append("")
        lines.append(
            f"Training Pairs Checked: {', '.join(result['training_pairs_checked'])}"
        )
        lines.append(f"Leakage Findings      : {len(result.get('leakage_findings', []))}")
    if "vocab_coverage" in result:
        vc = result["vocab_coverage"]
        lines.append("")
        lines.append(
            f"Unigram Vocab Coverage (informational, NOT leakage): "
            f"{vc['covered_tokens']}/{vc['unique_devanagari_benchmark_tokens']} "
            f"({vc['vocab_coverage_ratio']:.4f})"
        )
    if result["errors"]:
        lines.append("")
        lines.append(f"Errors ({len(result['errors'])}):")
        for err in result["errors"]:
            lines.append(f"  [ERROR] {err}")
    return "\n".join(lines)


def main(argv: Optional[Sequence[str]] = None) -> int:
    parser = argparse.ArgumentParser(
        description="Validate Akshar benchmark datasets, manifest SHA-256 digests, and training-pair leakage."
    )
    parser.add_argument(
        "--datasets-dir",
        type=Path,
        default=DEFAULT_DATASETS_DIR,
        help="Path to benchmark datasets directory containing MANIFEST.json",
    )
    parser.add_argument(
        "--training-pairs",
        action="append",
        default=[],
        type=Path,
        help="Training/corpus pair file (JSONL, TSV, or CSV) to check for zero overlap (repeatable)",
    )
    parser.add_argument(
        "--vocab-file",
        type=Path,
        default=None,
        help="Optional unigram dictionary TSV/TXT file for informational vocab_coverage_ratio reporting",
    )
    parser.add_argument(
        "--json",
        action="store_true",
        help="Emit machine-readable JSON report to stdout",
    )
    args = parser.parse_args(argv)

    result = run_checks(
        datasets_dir=args.datasets_dir,
        training_pair_paths=args.training_pairs,
        vocab_file=args.vocab_file,
    )
    if args.json:
        print(json.dumps(result, indent=2, ensure_ascii=False))
    else:
        print(_format_text_report(result))
    return 0 if result["passed"] else 1


if __name__ == "__main__":
    sys.exit(main())
