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

"""Unit and end-to-end tests for Akshar benchmark metrics, leakage checks, and evaluator."""

from __future__ import annotations

import io
import json
import shutil
import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path
from typing import Any, Dict, List

try:
    from . import check_leakage, evaluate, metrics
except ImportError:
    _TOOLS_DIR = str(Path(__file__).resolve().parent)
    if _TOOLS_DIR not in sys.path:
        sys.path.insert(0, _TOOLS_DIR)
    import check_leakage  # type: ignore[no-redef]
    import evaluate  # type: ignore[no-redef]
    import metrics  # type: ignore[no-redef]

REPO_DATASETS_DIR = Path(__file__).resolve().parent.parent / "datasets"
REPO_V2_DATASETS_DIR = REPO_DATASETS_DIR / "v2_realworld"


class TestMetrics(unittest.TestCase):
    """Tests for exact mathematical behavior of benchmarks/tools/metrics.py."""

    def test_levenshtein_char_and_token(self) -> None:
        self.assertEqual(metrics.levenshtein_distance("नमस्ते", "नमस्ते"), 0)
        self.assertEqual(metrics.levenshtein_distance("", "नेपाल"), 5)
        self.assertEqual(metrics.levenshtein_distance("नेपाल", ""), 5)
        # नमसते -> नमस्ते requires 1 insertion (्)
        self.assertEqual(metrics.char_edit_distance("नमस्ते", "नमसते"), 1)
        # Token-level distance
        self.assertEqual(
            metrics.token_edit_distance(
                ["आज", "office", "जान", "ढिला", "हुन्छ"],
                ["आज", "अफिस", "जान", "अलि", "ढिला", "हुन्छ"],
            ),
            2,  # 1 substitution + 1 insertion
        )

    def test_character_error_rate(self) -> None:
        self.assertEqual(metrics.character_error_rate("नेपाल", "नेपाल"), 0.0)
        self.assertEqual(metrics.character_error_rate("", ""), 0.0)
        self.assertEqual(metrics.character_error_rate("", "क"), 1.0)
        # "नमस्ते" has 6 codepoints; "नमसते" misses 1 codepoint (्) -> 1/6
        self.assertAlmostEqual(
            metrics.character_error_rate("नमस्ते", "नमसते"), 1.0 / 6.0, places=6
        )
        # NFC equivalence (both composition-exclusion and canonical composition directions)
        self.assertEqual(
            metrics.character_error_rate("\u0958", "\u0915\u093c"), 0.0
        )
        self.assertEqual(
            metrics.character_error_rate("\u0931", "\u0930\u093c"), 0.0
        )

    def test_corpus_cer_with_alternatives(self) -> None:
        refs = ["काठमाडौँ", "नमस्ते"]
        hyps = ["काठमाडौं", "नमसते"]
        alts = [["काठमाडौं"], []]
        # First matches alt (0 edits over 8 chars); second has 1 edit over 6 chars -> 1 / 14
        expected_cer = 1.0 / (len("काठमाडौं") + len("नमस्ते"))
        self.assertAlmostEqual(
            metrics.corpus_character_error_rate(refs, hyps, alts),
            expected_cer,
            places=6,
        )

    def test_word_error_rate(self) -> None:
        ref = "आज office जान अलि ढिला हुन्छ"
        self.assertEqual(metrics.word_error_rate(ref, ref), 0.0)
        self.assertEqual(metrics.word_error_rate("", ""), 0.0)
        self.assertEqual(metrics.word_error_rate("", "आज"), 1.0)
        # 1 substituted token out of 6
        hyp = "आज अफिस जान अलि ढिला हुन्छ"
        self.assertAlmostEqual(metrics.word_error_rate(ref, hyp), 1.0 / 6.0, places=6)

        # Corpus WER with acceptable alternative counts 0 edits
        self.assertEqual(
            metrics.corpus_word_error_rate([ref], [hyp], [[hyp]]),
            0.0,
        )

    def test_top_k_accuracy(self) -> None:
        preds = [
            ["नमस्ते", "नमश्ते"],
            ["कल", "काल"],
            ["पानी", "पनि"],
            ["गलत", "अर्को", "नेपाल"],
            ["अन्य", "केही", "छैन", "धन्यवाद"],
        ]
        expected = ["नमस्ते", "काल", "पनि", "नेपाल", "धन्यवाद"]
        alts = [[], ["कल"], ["पानी"], [], []]

        # Top-1 hits: idx 0 (नमस्ते), idx 1 (alt कल), idx 2 (alt पानी) -> 3/5 = 0.6
        self.assertAlmostEqual(metrics.top_k_accuracy(preds, expected, alts, k=1), 0.6)
        # Top-3 hits: idx 0, 1, 2, 3 (नेपाल at rank 3) -> 4/5 = 0.8
        self.assertAlmostEqual(metrics.top_k_accuracy(preds, expected, alts, k=3), 0.8)
        # Without alternatives: Top-1 only idx 0 -> 1/5 = 0.2
        self.assertAlmostEqual(metrics.top_k_accuracy(preds, expected, None, k=1), 0.2)

        with self.assertRaises(ValueError):
            metrics.top_k_accuracy(preds, expected, alts, k=0)
        with self.assertRaises(ValueError):
            metrics.top_k_accuracy(preds[:2], expected, alts, k=1)

    def test_false_autocorrection_rate(self) -> None:
        cases = [
            {"id": "1", "input": "नमसते", "expected": "नमस्ते", "must_not_autocorrect": False},
            {"id": "2", "input": "स्याङ्जा", "expected": "स्याङ्जा", "must_not_autocorrect": True},
            {"id": "3", "input": "नेवाः", "expected": "नेवाः", "must_not_autocorrect": True},
            {"id": "4", "input": "ढिँडो", "expected": "ढिँडो", "must_not_autocorrect": True},
            {"id": "5", "input": "जुम्ला", "expected": "जुम्ला", "must_not_autocorrect": True},
        ]
        # 2 untouched ("स्याङ्जा", None), 1 wrongly stripped ("नेवा"), 1 wrongly mutated ("जुमला")
        auto_commits = ["नमस्ते", "स्याङ्जा", "नेवा", None, "जुमला"]
        # Protected total = 4, false corrections = 2 -> FAR = 0.5
        self.assertAlmostEqual(
            metrics.false_autocorrection_rate(cases, auto_commits), 0.5
        )
        # Zero false corrections when all protected words stay intact
        clean_commits = ["नमस्ते", "स्याङ्जा", None, "ढिँडो", None]
        self.assertEqual(metrics.false_autocorrection_rate(cases, clean_commits), 0.0)

    def test_english_preservation_rate(self) -> None:
        cases = [
            {"input": "namaste", "expected": "नमस्ते", "category": "standard_nepali", "script_target": "devanagari"},
            {"input": "office", "expected": "office", "category": "english_preservation", "script_target": "latin"},
            {"input": "github", "expected": "github", "acceptable_alternatives": ["GitHub"], "category": "english_preservation", "script_target": "latin"},
            {"input": "wifi", "expected": "wifi", "category": "english_preservation", "script_target": "latin"},
            {"input": "https://akshar.org", "expected": "https://akshar.org", "category": "english_preservation", "script_target": "latin"},
        ]
        # office ok, GitHub alt ok, wifi wrongly transliterated, URL ok -> 3/4 = 0.75
        top1 = ["नमस्ते", "office", "GitHub", "वाइफाइ", "https://akshar.org"]
        self.assertAlmostEqual(metrics.english_preservation_rate(cases, top1), 0.75)

    def test_percentile(self) -> None:
        vals = [10.0, 20.0, 30.0, 40.0, 50.0]
        self.assertAlmostEqual(metrics.percentile(vals, 50), 30.0)
        self.assertAlmostEqual(metrics.percentile(vals, 0), 10.0)
        self.assertAlmostEqual(metrics.percentile(vals, 100), 50.0)
        self.assertAlmostEqual(metrics.percentile(vals, 95), 48.0)
        self.assertAlmostEqual(metrics.percentile(vals, 99), 49.6)
        self.assertAlmostEqual(metrics.percentile([7.5], 95), 7.5)

        with self.assertRaises(ValueError):
            metrics.percentile([], 50)
        with self.assertRaises(ValueError):
            metrics.percentile(vals, -1)
        with self.assertRaises(ValueError):
            metrics.percentile(vals, 101)


class TestLeakageAndManifest(unittest.TestCase):
    """Tests for benchmarks/tools/check_leakage.py."""

    def _copy_datasets(self, tmp_dir: Path) -> Path:
        dst = tmp_dir / "datasets"
        shutil.copytree(REPO_DATASETS_DIR, dst)
        return dst

    def _update_manifest_hashes(self, datasets_dir: Path) -> None:
        manifest_path = datasets_dir / "MANIFEST.json"
        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
        total = 0
        for entry in manifest["files"]:
            fp = datasets_dir / entry["path"]
            entry["sha256"] = check_leakage.sha256_file(fp)
            lines = [l for l in fp.read_text(encoding="utf-8").splitlines() if l.strip()]
            entry["item_count"] = len(lines)
            counts: Dict[str, int] = {}
            for line in lines:
                cat = json.loads(line)["category"]
                counts[cat] = counts.get(cat, 0) + 1
            entry["category_counts"] = counts
            total += len(lines)
        manifest["total_seed_items"] = total
        manifest_path.write_text(json.dumps(manifest, indent=2, ensure_ascii=False), encoding="utf-8")

    def test_real_seed_datasets_pass_cleanly(self) -> None:
        result = check_leakage.run_checks(REPO_DATASETS_DIR)
        self.assertTrue(result["passed"], f"Unexpected errors: {result['errors']}")
        self.assertEqual(result["dataset_version"], "0.1.0-seed")
        self.assertEqual(result["license"], "CC0-1.0")
        self.assertEqual(result["status"], "provisional_seed_awaiting_linguist_review")
        self.assertEqual(result["total_items"], 215)
        self.assertEqual(result["datasets"]["romanized_words"]["item_count"], 120)
        self.assertEqual(result["datasets"]["romanized_sentences"]["item_count"], 30)
        self.assertEqual(result["datasets"]["spelling_correction"]["item_count"], 40)
        self.assertEqual(result["datasets"]["unicode_composition"]["item_count"], 25)

    def test_manifest_sha256_mismatch_detected(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            ds_dir = self._copy_datasets(Path(tmp))
            rw_path = ds_dir / "romanized_words.jsonl"
            rw_path.write_text(rw_path.read_text(encoding="utf-8") + "\n", encoding="utf-8")
            result = check_leakage.run_checks(ds_dir)
            self.assertFalse(result["passed"])
            self.assertTrue(any("SHA-256 mismatch" in e for e in result["errors"]))

    def test_duplicate_id_and_duplicate_input_detected(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            ds_dir = self._copy_datasets(Path(tmp))
            rw_path = ds_dir / "romanized_words.jsonl"
            extra = json.dumps({
                "id": "rw-001",
                "input": "namaste",
                "expected": "नमस्ते",
                "acceptable_alternatives": [],
                "category": "standard_nepali",
                "script_target": "devanagari",
            }, ensure_ascii=False)
            rw_path.write_text(rw_path.read_text(encoding="utf-8") + extra + "\n", encoding="utf-8")
            self._update_manifest_hashes(ds_dir)
            result = check_leakage.run_checks(ds_dir)
            self.assertFalse(result["passed"])
            self.assertTrue(any("duplicate ID" in e for e in result["errors"]))
            self.assertTrue(any("duplicate input" in e for e in result["errors"]))

    def test_non_nfc_devanagari_detected(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            ds_dir = self._copy_datasets(Path(tmp))
            rw_path = ds_dir / "romanized_words.jsonl"
            # Non-NFC Devanagari: र (U+0930) + nukta (U+093C) composes to NFC ऱ (U+0931),
            # and U+095C is a Unicode Composition Exclusion that decomposes in NFC.
            non_nfc_record = json.dumps({
                "id": "rw-999",
                "input": "non_nfc_test",
                "expected": "ग\u0930\u093c\u094dयो",
                "acceptable_alternatives": ["ल\u095cका"],
                "category": "standard_nepali",
                "script_target": "devanagari",
            }, ensure_ascii=False)
            rw_path.write_text(rw_path.read_text(encoding="utf-8") + non_nfc_record + "\n", encoding="utf-8")
            self._update_manifest_hashes(ds_dir)
            result = check_leakage.run_checks(ds_dir)
            self.assertFalse(result["passed"])
            self.assertTrue(any("not Unicode NFC" in e for e in result["errors"]))

    def test_training_pair_leakage_detected_jsonl_and_tsv(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            # Clean training pairs file (disjoint)
            clean_tsv = tmp_path / "clean_train.tsv"
            clean_tsv.write_text("kukur\tकुकुर\nbiralo\tबिरालो\n", encoding="utf-8")
            clean_res = check_leakage.run_checks(REPO_DATASETS_DIR, training_pair_paths=[clean_tsv])
            self.assertTrue(clean_res["passed"], f"Unexpected failure: {clean_res['errors']}")
            self.assertEqual(len(clean_res["leakage_findings"]), 0)

            # Leaking JSONL file with an exact word pair + sentence overlap
            leaking_jsonl = tmp_path / "leaking_train.jsonl"
            leaking_jsonl.write_text(
                json.dumps({"input": "namaste", "expected": "नमस्ते"}, ensure_ascii=False) + "\n"
                + json.dumps({"source": "timi kata xau", "target": "तिमी कता छौ"}, ensure_ascii=False) + "\n",
                encoding="utf-8",
            )
            leak_res = check_leakage.run_checks(REPO_DATASETS_DIR, training_pair_paths=[leaking_jsonl])
            self.assertFalse(leak_res["passed"])
            leaked_ids = {f["id"] for f in leak_res["leakage_findings"]}
            self.assertIn("rw-001", leaked_ids)
            self.assertIn("rs-011", leaked_ids)

    def test_unigram_vocab_coverage_not_conflated_with_leakage(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            vocab_path = Path(tmp) / "ne_unigrams.tsv"
            vocab_path.write_text(
                "# word\tfreq\nनमस्ते\t1000\nनेपाल\t2000\nकाठमाडौँ\t1500\n",
                encoding="utf-8",
            )
            res = check_leakage.run_checks(REPO_DATASETS_DIR, vocab_file=vocab_path)
            self.assertTrue(res["passed"])
            self.assertIn("vocab_coverage", res)
            vc = res["vocab_coverage"]
            self.assertGreater(vc["vocab_coverage_ratio"], 0.0)
            self.assertEqual(vc["covered_tokens"], 3)

    def test_v2_realworld_expanded_suite_passes_and_is_disjoint_from_seed(self) -> None:
        result = check_leakage.run_checks(REPO_V2_DATASETS_DIR)
        self.assertTrue(result["passed"], f"Unexpected v2 errors: {result['errors']}")
        self.assertEqual(result["dataset_version"], "0.2.0-expanded")
        self.assertEqual(result["status"], "provisional_curated_realworld_eval")
        self.assertGreaterEqual(result["datasets"]["romanized_words"]["item_count"], 220)
        self.assertGreaterEqual(result["datasets"]["romanized_sentences"]["item_count"], 60)
        self.assertGreaterEqual(result["datasets"]["spelling_correction"]["item_count"], 100)
        self.assertGreaterEqual(result["datasets"]["contextual_prediction"]["item_count"], 40)

        root_res = check_leakage.run_checks(REPO_DATASETS_DIR)
        self.assertTrue(root_res["passed"], f"Unexpected root errors: {root_res['errors']}")
        self.assertIn("0.2.0-expanded", root_res["expanded_suites"])
        self.assertTrue(root_res["expanded_suites"]["0.2.0-expanded"]["passed"])

    def test_cross_suite_overlap_between_seed_and_v2_detected(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            ds_dir = self._copy_datasets(Path(tmp))
            v2_dir = ds_dir / "v2_realworld"
            rw_path = v2_dir / "romanized_words.jsonl"
            overlap_rec = json.dumps({
                "id": "rw2-999",
                "input": "namaste",
                "expected": "नमस्ते",
                "acceptable_alternatives": [],
                "category": "colloquial_conversational",
                "script_target": "devanagari",
            }, ensure_ascii=False)
            rw_path.write_text(rw_path.read_text(encoding="utf-8") + overlap_rec + "\n", encoding="utf-8")
            self._update_manifest_hashes(v2_dir)
            result = check_leakage.run_checks(v2_dir)
            self.assertFalse(result["passed"])
            self.assertTrue(any("CROSS-SUITE OVERLAP" in e for e in result["errors"]))


class TestEvaluatorEndToEnd(unittest.TestCase):
    """End-to-end tests for benchmarks/tools/evaluate.py on mock engine predictions."""

    def _build_mock_predictions(self, output_path: Path) -> None:
        _, datasets = evaluate.load_datasets(REPO_DATASETS_DIR)
        lines: List[str] = []

        # 1. romanized_words (120):
        #    - rw-001: rank 2 correct (tests Top-3 vs Top-1)
        #    - rw-003 (kathmandu): uses acceptable alternative "काठमाडौं" (counts as Top-1!)
        #    - rw-105 (office, english_preservation): wrongly transliterated -> English pres 15/16
        #    - all others: exact Top-1 match
        for idx, rec in enumerate(datasets["romanized_words"]):
            rid = rec["id"]
            if rid == "rw-001":
                cands = ["नमसते", "नमस्ते", "नमस्कार"]
            elif rid == "rw-003":
                cands = ["काठमाडौं", "काठमाडौँ"]
            elif rid == "rw-105":
                cands = ["अफिस", "office"]
            else:
                cands = [rec["expected"]]
            lines.append(json.dumps({
                "id": rid,
                "candidates": cands,
                "auto_commit": cands[0],
                "latency_ms": round(0.5 + (idx % 10) * 0.1, 3),
            }, ensure_ascii=False))

        # 2. romanized_sentences (30):
        #    - rs-001: 1 word wrong ("अफिस" is acceptable alt, so use "अफिसमा" for deliberate error)
        #    - all others: exact Top-1 match
        for idx, rec in enumerate(datasets["romanized_sentences"]):
            rid = rec["id"]
            if rid == "rs-001":
                cands = ["आज अफिसमा जान अलि ढिला हुन्छ"]
            else:
                cands = [rec["expected"]]
            lines.append(json.dumps({
                "id": rid,
                "candidates": cands,
                "auto_commit": cands[0],
                "latency_ms": round(2.0 + (idx % 5) * 0.5, 3),
            }, ensure_ascii=False))

        # 3. spelling_correction (40 = 20 typos + 20 protected):
        #    - sc-001: typo missed in Top-1, hit in Top-2 -> corr Top-1 = 19/20, Top-3 = 20/20
        #    - sc-021, sc-033 (protected): wrongly mutated -> FAR = 2/20 = 0.10
        #    - remaining 18 protected: auto_commit = None or unchanged input
        for rec in datasets["spelling_correction"]:
            rid = rec["id"]
            if rid == "sc-001":
                cands = ["नमसते", "नमस्ते"]
                auto_commit = "नमसते"
            elif rid == "sc-021":
                cands = ["स्याङ्जा"]
                auto_commit = "स्यांजा"  # false autocorrection #1
            elif rid == "sc-033":
                cands = ["नेवा"]
                auto_commit = "नेवा"     # false autocorrection #2 (stripped visarga)
            elif rec["must_not_autocorrect"]:
                cands = [rec["input"]]
                auto_commit = None
            else:
                cands = [rec["expected"]]
                auto_commit = rec["expected"]
            lines.append(json.dumps({
                "id": rid,
                "candidates": cands,
                "auto_commit": auto_commit,
                "latency_ms": 1.2,
            }, ensure_ascii=False))

        # 4. unicode_composition (25):
        #    - uc-021: wrong (simulated broken grapheme backspace deleting entire cluster) -> 24/25
        for rec in datasets["unicode_composition"]:
            rid = rec["id"]
            out = "" if rid == "uc-021" else rec["expected"]
            lines.append(json.dumps({
                "id": rid,
                "candidates": [out],
                "auto_commit": out,
                "latency_ms": 0.25,
            }, ensure_ascii=False))

        output_path.write_text("\n".join(lines) + "\n", encoding="utf-8")

    def test_end_to_end_evaluation_and_report_formats(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            pred_path = tmp_path / "mock_preds.jsonl"
            self._build_mock_predictions(pred_path)

            device_info_path = tmp_path / "device_info.json"
            device_info_path.write_text(json.dumps({
                "engine_name": "MockAksharEngine",
                "engine_version": "0.0.0-test",
                "network_mode": "offline_airplane_mode",
                "hardware_metrics": {
                    "dictionary_size_bytes": 4194304
                }
            }), encoding="utf-8")

            # Run CLI in JSON mode
            json_out = tmp_path / "report.json"
            rc_json = evaluate.main([
                "--predictions", str(pred_path),
                "--datasets-dir", str(REPO_DATASETS_DIR),
                "--device-info", str(device_info_path),
                "--format", "json",
                "--output", str(json_out),
            ])
            self.assertEqual(rc_json, 0)
            report = json.loads(json_out.read_text(encoding="utf-8"))

            # Verify exact computed metrics
            rw = report["results"]["romanized_words"]
            self.assertEqual(rw["evaluated_items"], 120)
            # 118/120 Top-1 (rw-001 missed rank 1, rw-105 missed rank 1; rw-003 matched alt)
            self.assertAlmostEqual(rw["top1_accuracy"], 118.0 / 120.0, places=5)
            # 120/120 Top-3 (both rw-001 and rw-105 have expected at rank 2)
            self.assertAlmostEqual(rw["top3_accuracy"], 1.0, places=5)
            # English preservation: 15/16
            self.assertAlmostEqual(rw["english_preservation_rate"], 15.0 / 16.0, places=5)
            self.assertGreater(rw["cer"], 0.0)

            rs = report["results"]["romanized_sentences"]
            self.assertEqual(rs["evaluated_items"], 30)
            self.assertAlmostEqual(rs["top1_accuracy"], 29.0 / 30.0, places=5)
            self.assertGreater(rs["wer"], 0.0)
            self.assertGreater(rs["cer"], 0.0)

            sc = report["results"]["spelling_correction"]
            self.assertEqual(sc["evaluated_items"], 40)
            self.assertAlmostEqual(sc["correction_top1_accuracy"], 19.0 / 20.0, places=5)
            self.assertAlmostEqual(sc["correction_top3_accuracy"], 1.0, places=5)
            self.assertEqual(sc["false_autocorrection_count"], 2)
            self.assertAlmostEqual(sc["false_autocorrection_rate"], 2.0 / 20.0, places=5)

            uc = report["results"]["unicode_composition"]
            self.assertEqual(uc["evaluated_items"], 25)
            self.assertEqual(uc["exact_match_count"], 24)
            self.assertAlmostEqual(uc["exact_match_rate"], 24.0 / 25.0, places=5)

            # Verify provided vs unprovided hardware metrics (no fabrication!)
            hw = report["system_and_hardware_metrics"]
            self.assertEqual(hw["dictionary_size_bytes"], 4194304)
            self.assertEqual(hw["memory_rss_mb"], "NOT_MEASURED")
            self.assertEqual(hw["battery_mah_per_5k_keys"], "NOT_MEASURED")
            self.assertEqual(hw["cold_start_p95_ms"], "NOT_MEASURED")
            self.assertEqual(report["device_and_environment"]["device_model"], "NOT_MEASURED")
            self.assertEqual(report["device_and_environment"]["engine_name"], "MockAksharEngine")

            # Run CLI in Markdown mode to stdout
            buf = io.StringIO()
            with redirect_stdout(buf):
                rc_md = evaluate.main([
                    "--predictions", str(pred_path),
                    "--datasets-dir", str(REPO_DATASETS_DIR),
                    "--device-info", str(device_info_path),
                    "--format", "markdown",
                ])
            self.assertEqual(rc_md, 0)
            md_text = buf.getvalue()
            self.assertIn("# Akshar (अक्षर) Benchmark Evaluation Report", md_text)
            self.assertIn("0.1.0-seed", md_text)
            self.assertIn("NOT_MEASURED", md_text)
            self.assertIn("MockAksharEngine", md_text)
            self.assertIn("98.33%", md_text)  # 118/120 Top-1

    def test_partial_predictions_mark_unmeasured_datasets(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            pred_path = Path(tmp) / "partial_preds.jsonl"
            pred_path.write_text(
                json.dumps({"id": "rw-001", "candidates": ["नमस्ते"], "auto_commit": "नमस्ते"}) + "\n",
                encoding="utf-8",
            )
            report = evaluate.evaluate_predictions(pred_path, REPO_DATASETS_DIR)
            self.assertEqual(report["results"]["romanized_words"]["status"], "MEASURED")
            self.assertEqual(report["results"]["romanized_words"]["evaluated_items"], 1)
            self.assertEqual(report["results"]["romanized_words"]["latency"]["p50_ms"], "NOT_MEASURED")
            self.assertEqual(report["results"]["romanized_sentences"]["status"], "NOT_MEASURED")
            self.assertEqual(report["results"]["spelling_correction"]["status"], "NOT_MEASURED")
            self.assertEqual(report["results"]["unicode_composition"]["status"], "NOT_MEASURED")
            self.assertEqual(report["overall_latency"]["p95_ms"], "NOT_MEASURED")
            self.assertEqual(report["system_and_hardware_metrics"]["memory_rss_mb"], "NOT_MEASURED")

    def test_unknown_prediction_id_rejected(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            pred_path = Path(tmp) / "bad_preds.jsonl"
            pred_path.write_text(
                json.dumps({"id": "unknown-999", "candidates": ["नमस्ते"]}) + "\n",
                encoding="utf-8",
            )
            with self.assertRaises(ValueError):
                evaluate.evaluate_predictions(pred_path, REPO_DATASETS_DIR)

    def test_v2_realworld_evaluator_scores_contextual_prediction(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            _, v2_datasets = evaluate.load_datasets(REPO_V2_DATASETS_DIR)
            pred_lines: List[str] = []
            for idx, rec in enumerate(v2_datasets["contextual_prediction"]):
                if idx == 0:
                    cands = ["गलत", rec["expected"], "अन्य"]  # rank 2 -> misses top1, hits top3
                elif idx == 1:
                    cands = ["क", "ख", "ग", rec["expected"], "ङ"]  # rank 4 -> misses top3, hits top5
                else:
                    cands = [rec["expected"]]
                pred_lines.append(json.dumps({
                    "id": rec["id"],
                    "candidates": cands,
                    "auto_commit": None,
                    "latency_ms": 0.15,
                }, ensure_ascii=False))
            pred_path = tmp_path / "v2_cp_preds.jsonl"
            pred_path.write_text("\n".join(pred_lines) + "\n", encoding="utf-8")

            report = evaluate.evaluate_predictions(pred_path, REPO_V2_DATASETS_DIR)
            self.assertEqual(report["dataset_version"], "0.2.0-expanded")
            cp = report["results"]["contextual_prediction"]
            total_cp = len(v2_datasets["contextual_prediction"])
            self.assertEqual(cp["status"], "MEASURED")
            self.assertEqual(cp["evaluated_items"], total_cp)
            self.assertAlmostEqual(cp["top1_accuracy"], (total_cp - 2) / total_cp, places=5)
            self.assertAlmostEqual(cp["top3_accuracy"], (total_cp - 1) / total_cp, places=5)
            self.assertAlmostEqual(cp["top5_accuracy"], 1.0, places=5)

            md = evaluate.render_markdown(report)
            self.assertIn("0.2.0-expanded", md)
            self.assertIn("`contextual_prediction`", md)
            self.assertIn("Contextual Next-Word Prediction Per-Category Breakdown", md)


if __name__ == "__main__":
    unittest.main()
