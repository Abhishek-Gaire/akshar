# Copyright (C) 2026 The Akshar Contributors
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

"""Exercise the CI command with the seed evaluator and synthetic predictions."""

import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

if __package__:
    from . import evaluate
else:
    import evaluate

TOOLS = Path(__file__).resolve().parent


class TestRegressionGate(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.directory = Path(temp.name)
        _, datasets = evaluate.load_datasets(evaluate.DEFAULT_DATASETS_DIR)
        self.predictions = {}
        for records in datasets.values():
            for record in records:
                expected = record["input"] if record.get("must_not_autocorrect") else record["expected"]
                self.predictions[record["id"]] = {
                    "id": record["id"], "candidates": [expected], "auto_commit": expected, "latency_ms": 1.0,
                }

    def evaluate(self):
        path = self.directory / "predictions.jsonl"
        path.write_text("".join(json.dumps(row) + "\n" for row in self.predictions.values()), encoding="utf-8")
        return evaluate.evaluate_predictions(path)

    def check(self, report, expected_code):
        path = self.directory / "report.json"
        path.write_text(json.dumps(report), encoding="utf-8")
        result = subprocess.run(
            [sys.executable, str(TOOLS / "check_regression.py"), str(path)],
            capture_output=True, text=True,
        )
        self.assertEqual(result.returncode, expected_code, result.stderr + result.stdout)
        return result.stdout

    def test_top1_drop_keeps_top3_and_prints_deltas_even_on_failure(self):
        # Two wrong first choices still clear 98% (118/120). Three do not.
        for rid in ("rw-001", "rw-002"):
            self.predictions[rid]["candidates"].insert(0, "wrong")
        self.check(self.evaluate(), 0)
        self.predictions["rw-003"]["candidates"].insert(0, "wrong")
        table = self.check(self.evaluate(), 1)
        self.assertIn("99.17% | 97.50% | -1.67 pp", table)
        self.assertIn("Romanized words / standard nepali", table)
        self.assertIn("FAIL", table)
        self.assertIn("Romanized words | Top-3 | 100.00% | 100.00% | +0.00 pp", table)

    def test_one_false_autocorrection_fails(self):
        self.predictions["sc-021"]["auto_commit"] = "wrong"
        table = self.check(self.evaluate(), 1)
        self.assertIn("False autocorrection (FAR) | 0.00% | 5.00% | +5.00 pp", table)

    def test_multiple_regressions_keep_the_full_summary(self):
        for rid in ("rw-001", "rw-002", "rw-003"):
            self.predictions[rid]["candidates"].insert(0, "wrong")
        self.predictions["sc-021"]["auto_commit"] = "wrong"

        table = self.check(self.evaluate(), 1)
        baseline = json.loads((TOOLS.parent / "ci_baseline.json").read_text(encoding="utf-8"))
        # Skip the Markdown header and separator, then check every track/metric pair.
        rows = [line.strip("| ").split(" | ") for line in table.splitlines() if line.startswith("| ")][2:]
        self.assertEqual(len(rows), len(baseline["metrics"]))
        self.assertEqual(len({(row[0], row[1]) for row in rows}), len(rows))
        self.assertCountEqual(
            [(row[0], row[1]) for row in rows if row[-1] == "**FAIL**"],
            [("Romanized words", "Top-1"), ("Spelling correction", "False autocorrection (FAR)")],
        )

    def test_latency_is_in_ms_and_thresholds_are_inclusive(self):
        report = self.evaluate()
        words = report["results"]["romanized_words"]
        words["top1_accuracy"] = 0.98
        words["latency"]["p95_ms"] = 5.0
        self.assertIn("1.605 ms | 5.000 ms | +3.395 ms", self.check(report, 0))
        words["latency"]["p95_ms"] = 5.1
        self.check(report, 1)

    def test_remaining_quality_limits_still_block_regressions(self):
        for track, metric, value in (
            ("romanized_words", "top3_accuracy", 0.98),
            ("romanized_words", "english_preservation_rate", 0.98),
            ("romanized_sentences", "top1_accuracy", 0.79),
            ("romanized_sentences", "wer", 0.06),
            ("spelling_correction", "correction_top1_accuracy", 0.84),
            ("unicode_composition", "exact_match_rate", 0.96),
        ):
            with self.subTest(track=track, metric=metric):
                report = self.evaluate()
                report["results"][track][metric] = value
                self.check(report, 1)

    def test_partial_or_incompatible_results_are_not_compared(self):
        report = self.evaluate()
        report["dataset_version"] = "another-suite"
        self.check(report, 2)
        del self.predictions["rw-001"]["latency_ms"]
        self.check(self.evaluate(), 2)
        del self.predictions["rw-001"]
        self.check(self.evaluate(), 2)

    def test_missing_or_invalid_metric_cannot_pass(self):
        report = self.evaluate()
        for bad in ("NOT_MEASURED", None, float("nan"), True, -1, 1.1):
            with self.subTest(value=bad):
                report["results"]["spelling_correction"]["false_autocorrection_rate"] = bad
                self.check(report, 2)
