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

"""Reproducible Akshar vs. NikitHamal/transliteration comparison (pure Python 3 stdlib).

Scores saved engine outputs on four word suites and two sentence suites, and composes the
Architecture D hybrid (Akshar first, neural fallback on low-confidence / out-of-lexicon words).

Word suites (``--suite KIND:PATH``):

* ``akshar:benchmarks/datasets`` or ``akshar:benchmarks/datasets/v2_realworld``
  (``romanized_words.jsonl``: ``expected`` + ``acceptable_alternatives``)
* ``nepalipi:path/to/word-cases.json`` (Nepalipi/transliteration-benchmark, MIT)
* ``section9:path/to/section9_cases.json`` (``[id, roman, [refs...], category]`` rows)

Prediction files (``--pred LABEL=PATH``), aligned to the suite by row order:

* plain TSV: ``roman<TAB>cand1<TAB>cand2...`` (nikit-ablation / ``tlm`` output)
* Akshar runner TSV: ``roman<TAB>latency_ms<TAB>flag<TAB>confidence<TAB>freq<TAB>cand1...``
  where ``flag`` is ``V`` (verbatim), ``L`` (lexicon-attested top-1) or ``-``
* JSON object ``{case_id: [cand, ...]}`` (Nepalipi prediction format)
* JSONL ``{"id": ..., "candidates": [...]}`` (Akshar evaluator format)

Scoring follows the Nepalipi convention for every suite: candidates are trimmed, NFC-normalized
and de-duplicated in order, the first five are kept, any accepted reference counts as a match,
and CER is the edit distance of the first output to the closest reference (summed edits over
summed reference code points; an empty output costs the full reference length).

Metrics never invented: anything that cannot be computed from the inputs is ``NOT_MEASURED``.

Examples::

    python3 benchmarks/tools/compare_nikit_akshar.py words \\
        --suite nepalipi:$NEPALIPI/data/word-cases.json \\
        --pred akshar=out/ak_base_pw.tsv --pred v5_tiny=out/v5t_pw.tsv \\
        --baseline akshar --size v5_tiny=2801661 --format markdown

    python3 benchmarks/tools/compare_nikit_akshar.py hybrid \\
        --akshar out/ak_enh_pw.tsv --neural out/v5t_pw.tsv --neural-latency out/v5t_pw.lat \\
        --gate-conf 0.0 --out out/hybrid_pw.tsv --stats-out out/hybrid_pw.json

    python3 benchmarks/tools/compare_nikit_akshar.py sentences \\
        --suite nepalipi:$NEPALIPI/data/sentence-cases.json \\
        --hyp akshar=out/np_sents_base.txt --hyp hybrid=out/np_sents_hyb.txt
"""

from __future__ import annotations

import argparse
import json
import sys
import unicodedata
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any, Dict, Iterable, List, Mapping, Optional, Sequence, Tuple

NOT_MEASURED = "NOT_MEASURED"
MAX_RANK = 5
VIRAMA = "\u094d"
DIACRITIC_MARKS = ("\u0901", "\u0902", "\u093c")  # candrabindu, anusvara, nukta
PROPER_NOUN_CATEGORIES = ("proper", "entity", "ak-nei", "ak-nef", "wikidata", "geography")
CODE_SWITCH_CATEGORIES = ("english", "code_switch", "loanword", "bypass")
# Runner TSV flags: V verbatim top-1, L lexicon-attested top-1, - unattested, H hybrid output row.
RUNNER_FLAGS = ("V", "L", "-", "H")


# --------------------------------------------------------------------------------------------
# Primitive metrics
# --------------------------------------------------------------------------------------------


def nfc(text: str) -> str:
    """Trim and NFC-normalize ``text``."""
    return unicodedata.normalize("NFC", text.strip())


def levenshtein(a: Sequence[Any], b: Sequence[Any]) -> int:
    """Exact Levenshtein distance over characters or tokens."""
    if a == b:
        return 0
    if len(a) < len(b):
        a, b = b, a
    previous = list(range(len(b) + 1))
    for i, x in enumerate(a, start=1):
        current = [i]
        for j, y in enumerate(b, start=1):
            current.append(min(current[j - 1] + 1, previous[j] + 1, previous[j - 1] + (x != y)))
        previous = current
    return previous[-1]


def rank_candidates(candidates: Iterable[str], limit: int = MAX_RANK) -> List[str]:
    """NFC-normalize, drop empties, de-duplicate in order and keep ``limit`` candidates."""
    seen: List[str] = []
    for cand in candidates:
        norm = nfc(cand)
        if norm and norm not in seen:
            seen.append(norm)
        if len(seen) >= limit:
            break
    return seen


def match_rank(candidates: Sequence[str], references: Sequence[str]) -> int:
    """1-based rank of the first accepted reference in ``candidates`` (0 when absent)."""
    refs = {nfc(r) for r in references}
    for idx, cand in enumerate(rank_candidates(candidates), start=1):
        if cand in refs:
            return idx
    return 0


def closest_reference_edits(first: str, references: Sequence[str]) -> Tuple[int, int]:
    """``(edits, reference_length)`` against the reference with the lowest normalized distance."""
    best: Optional[Tuple[float, int, int]] = None
    for ref in references:
        r = nfc(ref)
        edits = levenshtein(first, r)
        length = len(r)
        ratio = edits / length if length else float(edits > 0)
        if best is None or ratio < best[0]:
            best = (ratio, edits, length)
    if best is None:
        return 0, 0
    return best[1], best[2]


def relative_gain(value: float, baseline: float) -> Optional[float]:
    """Relative improvement ``(value - baseline) / baseline`` (``None`` when baseline is 0)."""
    if baseline == 0:
        return None
    return (value - baseline) / baseline


def accuracy_per_kb(accuracy: float, size_bytes: Optional[int]) -> Optional[float]:
    """Top-1 accuracy points (percent) per KiB of shipped payload; ``None`` if size is unknown/zero."""
    if not size_bytes:
        return None
    return (accuracy * 100.0) / (size_bytes / 1024.0)


def accuracy_per_ms(accuracy: float, latency_ms: Optional[float]) -> Optional[float]:
    """Top-1 accuracy points (percent) per millisecond of mean per-word latency."""
    if not latency_ms:
        return None
    return (accuracy * 100.0) / latency_ms


def percentile(values: Sequence[float], p: float) -> float:
    """Nearest-rank percentile with linear index rounding (matches the Java/Rust drivers)."""
    if not values:
        return 0.0
    ordered = sorted(values)
    idx = min(len(ordered) - 1, int(round((p / 100.0) * (len(ordered) - 1))))
    return ordered[idx]


# --------------------------------------------------------------------------------------------
# Suites and predictions
# --------------------------------------------------------------------------------------------


@dataclass
class WordCase:
    case_id: str
    roman: str
    references: List[str]
    category: str
    latin_target: bool = False
    tags: List[str] = field(default_factory=list)


def _tags_for(category: str, references: Sequence[str], latin_target: bool) -> List[str]:
    cat = category.lower()
    tags: List[str] = []
    if latin_target or any(key in cat for key in CODE_SWITCH_CATEGORIES):
        tags.append("code_switch")
    if any(key in cat for key in PROPER_NOUN_CATEGORIES):
        tags.append("proper_noun")
    devanagari_refs = [r for r in references if any("\u0900" <= ch <= "\u097f" for ch in r)]
    if devanagari_refs and any(VIRAMA in r or any(m in r for m in DIACRITIC_MARKS) for r in devanagari_refs):
        tags.append("diacritic_conjunct")
    return tags


def load_word_suite(spec: str) -> List[WordCase]:
    """Load ``KIND:PATH`` (``akshar``, ``nepalipi`` or ``section9``)."""
    kind, _, raw_path = spec.partition(":")
    path = Path(raw_path)
    cases: List[WordCase] = []
    if kind == "akshar":
        file = path / "romanized_words.jsonl" if path.is_dir() else path
        for line in file.read_text(encoding="utf-8").splitlines():
            if not line.strip():
                continue
            rec = json.loads(line)
            refs = [rec["expected"]] + list(rec.get("acceptable_alternatives") or [])
            latin = rec.get("script_target") == "latin"
            cases.append(WordCase(rec["id"], rec["input"], refs, rec.get("category", ""), latin))
    elif kind == "nepalipi":
        data = json.loads(path.read_text(encoding="utf-8"))
        for rec in data["cases"]:
            cases.append(WordCase(rec["id"], rec["roman"], list(rec["references"]), rec.get("category", "")))
    elif kind == "section9":
        for row in json.loads(path.read_text(encoding="utf-8")):
            case_id, roman, refs, category = row[0], row[1], list(row[2]), row[3]
            latin = any(nfc(r) == nfc(roman) for r in refs)
            cases.append(WordCase(case_id, roman, refs, category, latin))
    else:
        raise ValueError(f"Unknown suite kind {kind!r}; expected akshar, nepalipi or section9")
    for case in cases:
        case.tags = _tags_for(case.category, case.references, case.latin_target)
    return cases


@dataclass
class WordPredictions:
    candidates: List[List[str]]
    latencies: Optional[List[float]] = None
    flags: Optional[List[str]] = None
    confidences: Optional[List[float]] = None


def _is_float(text: str) -> bool:
    try:
        float(text)
    except ValueError:
        return False
    return True


def parse_tsv_row(line: str) -> Tuple[str, List[str], Optional[float], Optional[str], Optional[float]]:
    """Parse a plain or Akshar-runner TSV row into ``(roman, cands, latency, flag, confidence)``."""
    parts = line.rstrip("\n").split("\t")
    roman = parts[0]
    if len(parts) >= 5 and _is_float(parts[1]) and parts[2] in RUNNER_FLAGS and _is_float(parts[3]):
        return roman, [p for p in parts[5:] if p], float(parts[1]), parts[2], float(parts[3])
    return roman, [p for p in parts[1:] if p], None, None, None


def load_word_predictions(path: Path, cases: Sequence[WordCase]) -> WordPredictions:
    """Load predictions aligned to ``cases`` (TSV by row order, JSON/JSONL by case id)."""
    text = path.read_text(encoding="utf-8")
    stripped = text.lstrip()
    if path.suffix == ".jsonl":
        by_id = {}
        for line in text.splitlines():
            if line.strip():
                rec = json.loads(line)
                by_id[rec["id"]] = list(rec.get("candidates") or [])
        return WordPredictions([by_id.get(c.case_id, []) for c in cases])
    if stripped.startswith("{"):
        by_id = json.loads(text)
        return WordPredictions([list(by_id.get(c.case_id, [])) for c in cases])
    rows = [parse_tsv_row(line) for line in text.splitlines() if line.strip()]
    if len(rows) != len(cases):
        raise ValueError(f"{path}: {len(rows)} rows but suite has {len(cases)} cases")
    for (roman, *_), case in zip(rows, cases):
        if roman != case.roman:
            raise ValueError(f"{path}: row roman {roman!r} does not match case {case.case_id} ({case.roman!r})")
    has_runner = all(r[2] is not None for r in rows)
    return WordPredictions(
        candidates=[r[1] for r in rows],
        latencies=[r[2] for r in rows] if has_runner else None,  # type: ignore[misc]
        flags=[r[3] for r in rows] if has_runner else None,  # type: ignore[misc]
        confidences=[r[4] for r in rows] if has_runner else None,  # type: ignore[misc]
    )


def load_lexicon_words(path: Optional[Path]) -> Optional[set]:
    """First TSV column of a lexicon file as an NFC set (used for unknown-word accuracy)."""
    if path is None:
        return None
    words = set()
    for line in path.read_text(encoding="utf-8").splitlines():
        if line and not line.startswith("#"):
            words.add(nfc(line.split("\t", 1)[0]))
    return words


# --------------------------------------------------------------------------------------------
# Word scoring
# --------------------------------------------------------------------------------------------


def _rate(hits: int, total: int) -> Any:
    return round(hits / total, 6) if total else NOT_MEASURED


def score_words(
    cases: Sequence[WordCase],
    preds: WordPredictions,
    lexicon: Optional[set] = None,
) -> Dict[str, Any]:
    """Top-1/3/5, CER, empties and slice accuracies for one prediction set."""
    if len(preds.candidates) != len(cases):
        raise ValueError("predictions and cases differ in length")
    n = len(cases)
    first = three = five = empty = edits = chars = 0
    slices: Dict[str, List[int]] = {}

    def bump(name: str, hit: bool) -> None:
        slot = slices.setdefault(name, [0, 0])
        slot[0] += int(hit)
        slot[1] += 1

    for case, cands in zip(cases, preds.candidates):
        ranked = rank_candidates(cands)
        rank = match_rank(ranked, case.references)
        first += rank == 1
        three += 0 < rank <= 3
        five += rank > 0
        empty += not ranked
        e, c = closest_reference_edits(ranked[0] if ranked else "", case.references)
        edits += e
        chars += c
        for tag in case.tags:
            bump(tag, rank == 1)
        if lexicon is not None and not case.latin_target:
            if not any(nfc(r) in lexicon for r in case.references):
                bump("unknown_word", rank == 1)

    top1 = first / n if n else 0.0
    result: Dict[str, Any] = {
        "items": n,
        "top1": _rate(first, n),
        "top3": _rate(three, n),
        "top5": _rate(five, n),
        "cer": round(edits / chars, 6) if chars else NOT_MEASURED,
        "empty": empty,
        # A wrong Top-1 forces the user to pick another candidate or retype the word.
        "user_correction_rate": _rate(n - first, n),
        "retype_rate": _rate(n - five, n),
        "code_switch_top1": NOT_MEASURED,
        "proper_noun_top1": NOT_MEASURED,
        "diacritic_conjunct_top1": NOT_MEASURED,
        "unknown_word_top1": NOT_MEASURED,
    }
    for name, key in (
        ("code_switch", "code_switch_top1"),
        ("proper_noun", "proper_noun_top1"),
        ("diacritic_conjunct", "diacritic_conjunct_top1"),
        ("unknown_word", "unknown_word_top1"),
    ):
        if name in slices:
            hits, total = slices[name]
            result[key] = _rate(hits, total)
            result[key.replace("_top1", "_items")] = total
    if preds.latencies:
        lat = preds.latencies
        result["latency_ms"] = {
            "p50": round(percentile(lat, 50), 4),
            "p95": round(percentile(lat, 95), 4),
            "mean": round(sum(lat) / len(lat), 4),
        }
    result["_top1_float"] = top1
    return result


def add_efficiency(
    results: Dict[str, Dict[str, Any]],
    baseline: Optional[str],
    sizes: Mapping[str, int],
    latencies: Mapping[str, float],
) -> None:
    """Attach relative gain vs ``baseline``, accuracy/KB and accuracy/ms (or ``NOT_MEASURED``)."""
    base = results.get(baseline or "", {}).get("_top1_float") if baseline else None
    for label, res in results.items():
        top1 = res["_top1_float"]
        gain = relative_gain(top1, base) if base is not None else None
        res["relative_top1_gain_vs_baseline"] = round(gain, 6) if gain is not None else NOT_MEASURED
        res["absolute_top1_gain_pp_vs_baseline"] = round((top1 - base) * 100, 2) if base is not None else NOT_MEASURED
        per_kb = accuracy_per_kb(top1, sizes.get(label))
        res["top1_pct_per_kib"] = round(per_kb, 6) if per_kb is not None else NOT_MEASURED
        mean_ms = latencies.get(label)
        if mean_ms is None and isinstance(res.get("latency_ms"), dict):
            mean_ms = res["latency_ms"]["mean"]
        per_ms = accuracy_per_ms(top1, mean_ms)
        res["top1_pct_per_ms"] = round(per_ms, 4) if per_ms is not None else NOT_MEASURED


# --------------------------------------------------------------------------------------------
# Architecture D hybrid composition
# --------------------------------------------------------------------------------------------


def compose_hybrid(
    akshar_rows: Sequence[Tuple[str, List[str], Optional[float], Optional[str], Optional[float]]],
    neural_rows: Sequence[Tuple[str, List[str]]],
    gate_conf: float = 0.0,
    neural_latencies: Optional[Sequence[float]] = None,
    neural_head: int = 3,
) -> Tuple[List[Tuple[str, List[str], float]], Dict[str, Any]]:
    """Akshar first; fall back to neural candidates on low-confidence / unattested words.

    A word keeps Akshar's ranking when its top-1 is verbatim (English, URL, e-mail, handle) or a
    lexicon-attested Devanagari reading with softmax confidence ``>= gate_conf``. Otherwise the
    neural top-``neural_head`` candidates come first, followed by Akshar's remaining candidates.
    Blended latency = Akshar latency + neural latency on gated words (sequential worst case).
    """
    if len(akshar_rows) != len(neural_rows):
        raise ValueError("akshar and neural rows differ in length")
    if neural_latencies is not None and len(neural_latencies) != len(neural_rows):
        raise ValueError("neural latency file length mismatch")
    out: List[Tuple[str, List[str], float]] = []
    gated = verbatim = 0
    blended: List[float] = []
    for idx, ((roman, a_cands, a_lat, flag, conf), (n_roman, n_cands)) in enumerate(zip(akshar_rows, neural_rows)):
        if roman != n_roman:
            raise ValueError(f"row {idx}: {roman!r} != {n_roman!r}")
        if flag is None:
            raise ValueError("akshar rows must come from the Akshar runner TSV (latency/flag/confidence)")
        keep = flag == "V" or (flag == "L" and (conf or 0.0) >= gate_conf)
        verbatim += flag == "V"
        lat = a_lat or 0.0
        if keep:
            merged = rank_candidates(a_cands)
        else:
            gated += 1
            merged = rank_candidates(list(n_cands[:neural_head]) + list(a_cands) + list(n_cands[neural_head:]))
            if neural_latencies is not None:
                lat += neural_latencies[idx]
        blended.append(lat)
        out.append((roman, merged, lat))
    n = len(out)
    stats: Dict[str, Any] = {
        "items": n,
        "gate_conf": gate_conf,
        "neural_fallback_count": gated,
        "neural_fallback_rate": _rate(gated, n),
        "akshar_verbatim_kept": verbatim,
        "blended_latency_ms": {
            "p50": round(percentile(blended, 50), 4),
            "p95": round(percentile(blended, 95), 4),
            "p99": round(percentile(blended, 99), 4),
            "mean": round(sum(blended) / n, 4) if n else 0.0,
        }
        if neural_latencies is not None
        else NOT_MEASURED,
    }
    return out, stats


# --------------------------------------------------------------------------------------------
# Sentences
# --------------------------------------------------------------------------------------------


def load_sentence_refs(spec: str) -> List[Tuple[str, List[str]]]:
    """``akshar:DIR`` (romanized_sentences.jsonl) or ``nepalipi:sentence-cases.json``."""
    kind, _, raw_path = spec.partition(":")
    path = Path(raw_path)
    if kind == "akshar":
        file = path / "romanized_sentences.jsonl" if path.is_dir() else path
        refs = []
        for line in file.read_text(encoding="utf-8").splitlines():
            if line.strip():
                rec = json.loads(line)
                refs.append((rec["id"], [rec["expected"]] + list(rec.get("acceptable_alternatives") or [])))
        return refs
    if kind == "nepalipi":
        data = json.loads(path.read_text(encoding="utf-8"))
        return [(c["id"], list(c["references"])) for c in data["cases"]]
    raise ValueError(f"Unknown sentence suite kind {kind!r}")


def score_sentences(refs: Sequence[Tuple[str, List[str]]], hyps: Sequence[str]) -> Dict[str, Any]:
    """Exact match, pooled WER and pooled CER against the closest accepted reference."""
    if len(refs) != len(hyps):
        raise ValueError(f"{len(hyps)} hypotheses for {len(refs)} sentences")
    exact = w_edits = w_total = c_edits = c_total = 0
    for (_, references), hyp in zip(refs, hyps):
        h = nfc(hyp)
        normalized = [nfc(r) for r in references]
        exact += h in normalized
        best_w = min(((levenshtein(r.split(), h.split()), len(r.split())) for r in normalized), key=lambda t: t[0] / max(1, t[1]))
        best_c = min(((levenshtein(r, h), len(r)) for r in normalized), key=lambda t: t[0] / max(1, t[1]))
        w_edits += best_w[0]
        w_total += best_w[1]
        c_edits += best_c[0]
        c_total += best_c[1]
    n = len(refs)
    return {
        "items": n,
        "exact": _rate(exact, n),
        "wer": round(w_edits / w_total, 6) if w_total else NOT_MEASURED,
        "cer": round(c_edits / c_total, 6) if c_total else NOT_MEASURED,
    }


# --------------------------------------------------------------------------------------------
# Rendering and CLI
# --------------------------------------------------------------------------------------------


def _pct(value: Any) -> str:
    return f"{value * 100:.2f}%" if isinstance(value, (int, float)) else str(value)


def render_words_markdown(results: Mapping[str, Mapping[str, Any]]) -> str:
    cols = [
        ("Top-1", "top1"), ("Top-3", "top3"), ("Top-5", "top5"), ("CER", "cer"),
        ("Code-switch", "code_switch_top1"), ("Proper noun", "proper_noun_top1"),
        ("Diacritic/conjunct", "diacritic_conjunct_top1"), ("Unknown word", "unknown_word_top1"),
        ("User correction", "user_correction_rate"), ("Rel. gain", "relative_top1_gain_vs_baseline"),
    ]
    lines = ["| Variant | " + " | ".join(c for c, _ in cols) + " | Top-1 %/KiB | Top-1 %/ms |"]
    lines.append("| :--- |" + " ---: |" * (len(cols) + 2))
    for label, res in results.items():
        cells = [_pct(res.get(key, NOT_MEASURED)) for _, key in cols]
        per_kb = res.get("top1_pct_per_kib", NOT_MEASURED)
        per_ms = res.get("top1_pct_per_ms", NOT_MEASURED)
        cells.append(f"{per_kb:.4f}" if isinstance(per_kb, float) else str(per_kb))
        cells.append(f"{per_ms:.2f}" if isinstance(per_ms, float) else str(per_ms))
        lines.append(f"| {label} | " + " | ".join(cells) + " |")
    return "\n".join(lines) + "\n"


def _kv(values: Sequence[str], cast=str) -> Dict[str, Any]:
    out: Dict[str, Any] = {}
    for item in values or []:
        key, _, val = item.partition("=")
        if not key or not val:
            raise ValueError(f"Expected LABEL=VALUE, got {item!r}")
        out[key] = cast(val)
    return out


def _clean(results: Dict[str, Dict[str, Any]]) -> Dict[str, Dict[str, Any]]:
    return {k: {kk: vv for kk, vv in v.items() if not kk.startswith("_")} for k, v in results.items()}


def cmd_words(args: argparse.Namespace) -> int:
    cases = load_word_suite(args.suite)
    lexicon = load_lexicon_words(Path(args.lexicon)) if args.lexicon else None
    results: Dict[str, Dict[str, Any]] = {}
    for label, path in _kv(args.pred).items():
        results[label] = score_words(cases, load_word_predictions(Path(path), cases), lexicon)
    add_efficiency(results, args.baseline, _kv(args.size, int), _kv(args.latency, float))
    if args.format == "markdown":
        sys.stdout.write(render_words_markdown(results))
    else:
        sys.stdout.write(json.dumps({"suite": args.suite, "results": _clean(results)}, ensure_ascii=False, indent=2) + "\n")
    return 0


def _read_rows(path: Path) -> List[Tuple[str, List[str], Optional[float], Optional[str], Optional[float]]]:
    return [parse_tsv_row(line) for line in path.read_text(encoding="utf-8").splitlines() if line.strip()]


def cmd_hybrid(args: argparse.Namespace) -> int:
    akshar_rows = _read_rows(Path(args.akshar))
    neural_rows = [(r[0], r[1]) for r in _read_rows(Path(args.neural))]
    lats = None
    if args.neural_latency:
        lats = [float(x) for x in Path(args.neural_latency).read_text().split()]
    rows, stats = compose_hybrid(akshar_rows, neural_rows, args.gate_conf, lats, args.neural_head)
    Path(args.out).write_text(
        "".join(f"{roman}\t{lat:.5f}\tH\t0\t0\t" + "\t".join(c) + "\n" for roman, c, lat in rows), encoding="utf-8"
    )
    payload = json.dumps(stats, indent=2)
    if args.stats_out:
        Path(args.stats_out).write_text(payload + "\n", encoding="utf-8")
    sys.stdout.write(payload + "\n")
    return 0


def cmd_sentences(args: argparse.Namespace) -> int:
    refs = load_sentence_refs(args.suite)
    results = {}
    for label, path in _kv(args.hyp).items():
        hyps = Path(path).read_text(encoding="utf-8").splitlines()
        hyps = hyps[: len(refs)] if len(hyps) > len(refs) and not any(h.strip() for h in hyps[len(refs):]) else hyps
        results[label] = score_sentences(refs, hyps)
    sys.stdout.write(json.dumps({"suite": args.suite, "results": results}, ensure_ascii=False, indent=2) + "\n")
    return 0


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    sub = parser.add_subparsers(dest="command", required=True)

    w = sub.add_parser("words", help="Score word prediction files on one suite")
    w.add_argument("--suite", required=True, help="akshar:DIR | nepalipi:word-cases.json | section9:cases.json")
    w.add_argument("--pred", action="append", required=True, help="LABEL=PATH (TSV, JSON or JSONL)")
    w.add_argument("--baseline", help="Label used for relative gain")
    w.add_argument("--size", action="append", default=[], help="LABEL=BYTES shipped payload for accuracy/KiB")
    w.add_argument("--latency", action="append", default=[], help="LABEL=MEAN_MS overriding runner latency")
    w.add_argument("--lexicon", help="Lexicon TSV (word in column 1) defining unknown words")
    w.add_argument("--format", choices=("json", "markdown"), default="json")
    w.set_defaults(func=cmd_words)

    h = sub.add_parser("hybrid", help="Compose Architecture D (Akshar first, neural fallback)")
    h.add_argument("--akshar", required=True, help="Akshar runner TSV (latency/flag/confidence columns)")
    h.add_argument("--neural", required=True, help="Neural TSV (roman<TAB>cands...) in the same row order")
    h.add_argument("--neural-latency", help="Per-row neural latency file (one ms value per line)")
    h.add_argument("--gate-conf", type=float, default=0.0, help="Minimum Akshar top-1 confidence to skip neural")
    h.add_argument("--neural-head", type=int, default=3, help="Neural candidates placed before Akshar's")
    h.add_argument("--out", required=True)
    h.add_argument("--stats-out")
    h.set_defaults(func=cmd_hybrid)

    s = sub.add_parser("sentences", help="Score sentence outputs (exact / WER / CER)")
    s.add_argument("--suite", required=True, help="akshar:DIR | nepalipi:sentence-cases.json")
    s.add_argument("--hyp", action="append", required=True, help="LABEL=PATH (one sentence per line)")
    s.set_defaults(func=cmd_sentences)
    return parser


def main(argv: Optional[Sequence[str]] = None) -> int:
    args = build_parser().parse_args(argv)
    try:
        return args.func(args)
    except (ValueError, OSError, json.JSONDecodeError) as exc:
        sys.stderr.write(f"compare_nikit_akshar: {exc}\n")
        return 2


if __name__ == "__main__":
    sys.exit(main())
