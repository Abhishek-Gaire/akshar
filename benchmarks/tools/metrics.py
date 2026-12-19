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

"""Core evaluation metrics for the Akshar (अक्षर) Nepali benchmark suite.

Implemented strictly with Python 3 standard library modules for deterministic,
dependency-free, auditable benchmark scoring.
"""

from __future__ import annotations

import math
import unicodedata
from typing import Any, Mapping, Optional, Sequence, Tuple


def normalize_nfc(text: str) -> str:
    """Return Unicode Normalization Form C (NFC) of ``text``."""
    return unicodedata.normalize("NFC", text)


def levenshtein_distance(seq_a: Sequence[Any], seq_b: Sequence[Any]) -> int:
    """Compute exact Levenshtein edit distance between two sequences.

    Works uniformly on character sequences (``str``) and token sequences
    (e.g., ``list[str]``) using O(min(m, n)) auxiliary memory.
    """
    if seq_a == seq_b:
        return 0
    len_a = len(seq_a)
    len_b = len(seq_b)
    if len_a == 0:
        return len_b
    if len_b == 0:
        return len_a

    # Keep the shorter sequence along the inner dimension for space efficiency.
    if len_a < len_b:
        seq_a, seq_b = seq_b, seq_a
        len_a, len_b = len_b, len_a

    prev_row = list(range(len_b + 1))
    for i in range(1, len_a + 1):
        curr_row = [i] + [0] * len_b
        item_a = seq_a[i - 1]
        for j in range(1, len_b + 1):
            cost = 0 if item_a == seq_b[j - 1] else 1
            curr_row[j] = min(
                prev_row[j] + 1,      # deletion
                curr_row[j - 1] + 1,  # insertion
                prev_row[j - 1] + cost,  # substitution
            )
        prev_row = curr_row
    return prev_row[len_b]


def char_edit_distance(reference: str, hypothesis: str) -> int:
    """Compute NFC Unicode codepoint-level Levenshtein distance."""
    return levenshtein_distance(normalize_nfc(reference), normalize_nfc(hypothesis))


def token_edit_distance(
    reference_tokens: Sequence[str], hypothesis_tokens: Sequence[str]
) -> int:
    """Compute token-level Levenshtein distance over NFC-normalized tokens."""
    ref_norm = [normalize_nfc(tok) for tok in reference_tokens]
    hyp_norm = [normalize_nfc(tok) for tok in hypothesis_tokens]
    return levenshtein_distance(ref_norm, hyp_norm)


def character_error_rate(reference: str, hypothesis: str) -> float:
    """Compute Character Error Rate (CER) on NFC-normalized strings.

    CER = levenshtein_chars(reference, hypothesis) / len(reference).
    If ``reference`` is empty, returns ``0.0`` when ``hypothesis`` is also
    empty and ``1.0`` otherwise. Note that CER may exceed ``1.0`` when a
    hypothesis contains more insertions than reference length.
    """
    ref = normalize_nfc(reference)
    hyp = normalize_nfc(hypothesis)
    if len(ref) == 0:
        return 0.0 if len(hyp) == 0 else 1.0
    return levenshtein_distance(ref, hyp) / len(ref)


def word_error_rate(reference: str, hypothesis: str) -> float:
    """Compute Word Error Rate (WER) on whitespace-tokenized NFC strings.

    WER = levenshtein_tokens(ref_tokens, hyp_tokens) / len(ref_tokens).
    If ``reference`` has zero tokens, returns ``0.0`` when ``hypothesis`` is
    also empty and ``1.0`` otherwise.
    """
    ref_tokens = normalize_nfc(reference).split()
    hyp_tokens = normalize_nfc(hypothesis).split()
    if len(ref_tokens) == 0:
        return 0.0 if len(hyp_tokens) == 0 else 1.0
    return levenshtein_distance(ref_tokens, hyp_tokens) / len(ref_tokens)


def select_best_reference(
    expected: str,
    acceptable_alternatives: Optional[Sequence[str]],
    hypothesis: str,
    unit: str = "char",
) -> Tuple[str, int, int]:
    """Select the accepted reference minimizing edit distance to ``hypothesis``.

    Returns ``(best_reference, edit_distance, reference_length)``.
    Ties prefer the primary ``expected`` string.
    """
    candidates = [normalize_nfc(expected)]
    if acceptable_alternatives:
        for alt in acceptable_alternatives:
            norm_alt = normalize_nfc(alt)
            if norm_alt not in candidates:
                candidates.append(norm_alt)

    hyp = normalize_nfc(hypothesis)
    best_ref = candidates[0]
    best_dist: Optional[int] = None
    best_len = 0

    for ref in candidates:
        if unit == "word":
            ref_seq: Sequence[Any] = ref.split()
            hyp_seq: Sequence[Any] = hyp.split()
        elif unit == "char":
            ref_seq = ref
            hyp_seq = hyp
        else:
            raise ValueError(f"Unsupported unit: {unit!r}")

        dist = levenshtein_distance(ref_seq, hyp_seq)
        if best_dist is None or dist < best_dist:
            best_dist = dist
            best_ref = ref
            best_len = len(ref_seq)

    assert best_dist is not None
    return best_ref, best_dist, best_len


def corpus_character_error_rate(
    references: Sequence[str],
    hypotheses: Sequence[str],
    acceptable_alternatives_list: Optional[Sequence[Optional[Sequence[str]]]] = None,
) -> float:
    """Compute micro-averaged corpus CER = sum(char_edits) / sum(ref_chars)."""
    if len(references) != len(hypotheses):
        raise ValueError("references and hypotheses must have the same length")
    if acceptable_alternatives_list is not None and len(acceptable_alternatives_list) != len(references):
        raise ValueError("acceptable_alternatives_list must match references length")
    if not references:
        return 0.0

    total_edits = 0
    total_chars = 0
    for idx, (ref, hyp) in enumerate(zip(references, hypotheses)):
        alts = acceptable_alternatives_list[idx] if acceptable_alternatives_list is not None else None
        _, dist, ref_len = select_best_reference(ref, alts, hyp, unit="char")
        total_edits += dist
        total_chars += ref_len

    if total_chars == 0:
        return 0.0 if total_edits == 0 else 1.0
    return total_edits / total_chars


def corpus_word_error_rate(
    references: Sequence[str],
    hypotheses: Sequence[str],
    acceptable_alternatives_list: Optional[Sequence[Optional[Sequence[str]]]] = None,
) -> float:
    """Compute micro-averaged corpus WER = sum(word_edits) / sum(ref_words)."""
    if len(references) != len(hypotheses):
        raise ValueError("references and hypotheses must have the same length")
    if acceptable_alternatives_list is not None and len(acceptable_alternatives_list) != len(references):
        raise ValueError("acceptable_alternatives_list must match references length")
    if not references:
        return 0.0

    total_edits = 0
    total_words = 0
    for idx, (ref, hyp) in enumerate(zip(references, hypotheses)):
        alts = acceptable_alternatives_list[idx] if acceptable_alternatives_list is not None else None
        _, dist, ref_len = select_best_reference(ref, alts, hyp, unit="word")
        total_edits += dist
        total_words += ref_len

    if total_words == 0:
        return 0.0 if total_edits == 0 else 1.0
    return total_edits / total_words


def top_k_accuracy(
    predictions_list: Sequence[Sequence[str]],
    expected_list: Sequence[str],
    acceptable_alternatives_list: Optional[Sequence[Optional[Sequence[str]]]] = None,
    k: int = 1,
) -> float:
    """Compute Top-k accuracy allowing ``expected`` or any acceptable alternative.

    Comparisons are performed on Unicode NFC-normalized strings.
    """
    if k < 1:
        raise ValueError(f"k must be >= 1, got {k}")
    if len(predictions_list) != len(expected_list):
        raise ValueError("predictions_list and expected_list must have the same length")
    if acceptable_alternatives_list is not None and len(acceptable_alternatives_list) != len(expected_list):
        raise ValueError("acceptable_alternatives_list must match expected_list length")
    if not expected_list:
        return 0.0

    hits = 0
    for idx, (preds, expected) in enumerate(zip(predictions_list, expected_list)):
        accepted = {normalize_nfc(expected)}
        if acceptable_alternatives_list is not None and acceptable_alternatives_list[idx]:
            accepted.update(normalize_nfc(alt) for alt in acceptable_alternatives_list[idx] or ())

        top_k_preds = [normalize_nfc(p) for p in preds[:k]]
        if any(candidate in accepted for candidate in top_k_preds):
            hits += 1

    return hits / len(expected_list)


def false_autocorrection_rate(
    cases: Sequence[Mapping[str, Any]],
    auto_committed_outputs: Sequence[Optional[str]],
) -> float:
    """Compute False Autocorrection Rate (FAR) on ``must_not_autocorrect`` cases.

    Only cases with ``case.get("must_not_autocorrect") is True`` are included
    in the denominator. A false autocorrection occurs whenever ``auto_commit``
    is non-None and differs from ``case["input"]`` after NFC normalization.
    """
    if len(cases) != len(auto_committed_outputs):
        raise ValueError("cases and auto_committed_outputs must have the same length")

    protected_total = 0
    false_corrections = 0
    for case, auto_commit in zip(cases, auto_committed_outputs):
        if not case.get("must_not_autocorrect", False):
            continue
        protected_total += 1
        expected_untouched = normalize_nfc(str(case["input"]))
        if auto_commit is not None and normalize_nfc(auto_commit) != expected_untouched:
            false_corrections += 1

    if protected_total == 0:
        return 0.0
    return false_corrections / protected_total


def english_preservation_rate(
    cases: Sequence[Mapping[str, Any]],
    top1_outputs: Sequence[Optional[str]],
) -> float:
    """Compute Latin/English preservation accuracy on ``english_preservation`` cases.

    Evaluates cases marked with ``category == "english_preservation"`` (or
    ``script_target == "latin"``). Counts a hit when ``top1_output`` matches
    ``expected`` or any entry in ``acceptable_alternatives`` (NFC-normalized).
    """
    if len(cases) != len(top1_outputs):
        raise ValueError("cases and top1_outputs must have the same length")

    english_total = 0
    preserved = 0
    for case, output in zip(cases, top1_outputs):
        is_english = (
            case.get("category") == "english_preservation"
            or case.get("script_target") == "latin"
        )
        if not is_english:
            continue
        english_total += 1
        if output is None:
            continue
        accepted = {normalize_nfc(str(case["expected"]))}
        for alt in case.get("acceptable_alternatives") or ():
            accepted.add(normalize_nfc(str(alt)))
        if normalize_nfc(output) in accepted:
            preserved += 1

    if english_total == 0:
        return 0.0
    return preserved / english_total


def percentile(values: Sequence[float], p: float) -> float:
    """Compute the ``p``-th percentile (0 <= p <= 100) using linear interpolation.

    Follows the R-7 / NumPy default definition: index = (n - 1) * (p / 100.0).
    """
    if not values:
        raise ValueError("values must not be empty")
    if not (0.0 <= p <= 100.0):
        raise ValueError(f"percentile p must be in [0, 100], got {p}")

    sorted_vals = sorted(float(v) for v in values)
    n = len(sorted_vals)
    if n == 1:
        return sorted_vals[0]

    rank = (n - 1) * (p / 100.0)
    lower = math.floor(rank)
    upper = math.ceil(rank)
    if lower == upper:
        return sorted_vals[lower]
    fraction = rank - lower
    return sorted_vals[lower] + (sorted_vals[upper] - sorted_vals[lower]) * fraction
