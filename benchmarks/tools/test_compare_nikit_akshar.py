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

"""Unit tests for the Akshar vs. NikitHamal/transliteration comparison tool."""

from __future__ import annotations

import io
import json
import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

try:
    from . import compare_nikit_akshar as cmp
except ImportError:
    _TOOLS_DIR = str(Path(__file__).resolve().parent)
    if _TOOLS_DIR not in sys.path:
        sys.path.insert(0, _TOOLS_DIR)
    import compare_nikit_akshar as cmp  # type: ignore[no-redef]

REPO_DATASETS_DIR = Path(__file__).resolve().parent.parent / "datasets"


def _case(case_id, roman, refs, category="", latin=False):
    case = cmp.WordCase(case_id, roman, list(refs), category, latin)
    case.tags = cmp._tags_for(category, refs, latin)
    return case


class PrimitiveMetricTests(unittest.TestCase):
    def test_levenshtein_chars_and_tokens(self):
        self.assertEqual(cmp.levenshtein("नमस्ते", "नमस्ते"), 0)
        self.assertEqual(cmp.levenshtein("kitten", "sitting"), 3)
        self.assertEqual(cmp.levenshtein(["म", "घर", "गएँ"], ["म", "घर", "गए"]), 1)
        self.assertEqual(cmp.levenshtein("", "abc"), 3)

    def test_rank_candidates_normalizes_deduplicates_and_limits(self):
        decomposed = "\u0915\u093c"  # क + nukta (NFC keeps the sequence; trimming still applies)
        ranked = cmp.rank_candidates([" राम्रो ", "राम्रो", "", decomposed, "a", "b", "c", "d"])
        self.assertEqual(ranked[0], "राम्रो")
        self.assertEqual(len(ranked), 5)
        self.assertEqual(ranked.count("राम्रो"), 1)

    def test_match_rank_accepts_any_reference(self):
        self.assertEqual(cmp.match_rank(["काठमाडौं", "काठमाडौँ"], ["काठमाडौँ"]), 2)
        self.assertEqual(cmp.match_rank(["x", "y"], ["z"]), 0)
        self.assertEqual(cmp.match_rank(["a", "b", "c", "d", "e", "z"], ["z"]), 0, "rank > 5 is a miss")

    def test_closest_reference_cer_uses_lowest_normalized_distance(self):
        edits, length = cmp.closest_reference_edits("बिराटनगर", ["विराटनगर", "बिराटनगर"])
        self.assertEqual((edits, length), (0, len("बिराटनगर")))
        edits, length = cmp.closest_reference_edits("", ["छ"])
        self.assertEqual((edits, length), (1, 1))

    def test_relative_gain_and_efficiency(self):
        self.assertAlmostEqual(cmp.relative_gain(0.5, 0.25), 1.0)
        self.assertIsNone(cmp.relative_gain(0.5, 0.0))
        self.assertAlmostEqual(cmp.accuracy_per_kb(0.5, 1024), 50.0)
        self.assertIsNone(cmp.accuracy_per_kb(0.5, None))
        self.assertIsNone(cmp.accuracy_per_kb(0.5, 0))
        self.assertAlmostEqual(cmp.accuracy_per_ms(0.6, 2.0), 30.0)
        self.assertIsNone(cmp.accuracy_per_ms(0.6, 0.0))

    def test_percentile_matches_driver_convention(self):
        self.assertEqual(cmp.percentile([], 95), 0.0)
        self.assertEqual(cmp.percentile([5.0, 1.0, 3.0], 50), 3.0)
        self.assertEqual(cmp.percentile(list(map(float, range(1, 101))), 95), 95.0)


class WordScoringTests(unittest.TestCase):
    def setUp(self):
        self.cases = [
            _case("c1", "namaste", ["नमस्ते"], "standard_nepali"),
            _case("c2", "office", ["office"], "english_preservation", latin=True),
            _case("c3", "biratnagar", ["विराटनगर", "बिराटनगर"], "proper_noun"),
            _case("c4", "samriddhi", ["समृद्धि"], "conjunct_diacritic"),
        ]

    def test_topk_cer_corrections_and_slices(self):
        preds = cmp.WordPredictions(
            candidates=[
                ["नमस्ते"],
                ["अफिस", "office"],
                ["विराटनगर"],
                [],
            ]
        )
        lexicon = {"नमस्ते", "विराटनगर"}
        res = cmp.score_words(self.cases, preds, lexicon)
        self.assertEqual(res["top1"], 0.5)
        self.assertEqual(res["top3"], 0.75)
        self.assertEqual(res["top5"], 0.75)
        self.assertEqual(res["empty"], 1)
        self.assertEqual(res["user_correction_rate"], 0.5)
        self.assertEqual(res["retype_rate"], 0.25)
        self.assertEqual(res["code_switch_top1"], 0.0)
        self.assertEqual(res["proper_noun_top1"], 1.0)
        # समृद्धि (virama) and नमस्ते (virama) count as conjunct items; only नमस्ते is right.
        self.assertEqual(res["diacritic_conjunct_top1"], 0.5)
        # Unknown words: c4 (समृद्धि) is outside the lexicon and missed; the Latin target is excluded.
        self.assertEqual(res["unknown_word_top1"], 0.0)
        self.assertEqual(res["unknown_word_items"], 1)
        expected_cer = (len("office") + len("समृद्धि")) / sum(
            len(x) for x in ("नमस्ते", "office", "विराटनगर", "समृद्धि")
        )
        # c2 compares अफिस to office (4 substitutions + 2 insertions = 6 edits) = len(office)
        self.assertAlmostEqual(res["cer"], round(expected_cer, 6))

    def test_unmeasurable_slices_stay_not_measured(self):
        cases = [_case("c1", "ramro", ["राम्रो"], "standard_nepali")]
        res = cmp.score_words(cases, cmp.WordPredictions([["राम्रो"]]), lexicon=None)
        self.assertEqual(res["code_switch_top1"], cmp.NOT_MEASURED)
        self.assertEqual(res["proper_noun_top1"], cmp.NOT_MEASURED)
        self.assertEqual(res["unknown_word_top1"], cmp.NOT_MEASURED)
        self.assertNotIn("latency_ms", res)

    def test_efficiency_and_relative_gain_against_baseline(self):
        cases = [_case("c1", "a", ["अ"]), _case("c2", "b", ["ब"])]
        results = {
            "base": cmp.score_words(cases, cmp.WordPredictions([["अ"], ["x"]])),
            "new": cmp.score_words(cases, cmp.WordPredictions([["अ"], ["ब"]], latencies=[1.0, 3.0])),
        }
        cmp.add_efficiency(results, "base", {"new": 2048}, {})
        self.assertEqual(results["new"]["relative_top1_gain_vs_baseline"], 1.0)
        self.assertEqual(results["new"]["absolute_top1_gain_pp_vs_baseline"], 50.0)
        self.assertEqual(results["new"]["top1_pct_per_kib"], 50.0)
        self.assertEqual(results["new"]["top1_pct_per_ms"], 50.0)
        self.assertEqual(results["base"]["top1_pct_per_kib"], cmp.NOT_MEASURED)
        self.assertEqual(results["base"]["top1_pct_per_ms"], cmp.NOT_MEASURED)


class ParsingAndSuiteTests(unittest.TestCase):
    def test_parse_plain_and_runner_rows(self):
        roman, cands, lat, flag, conf = cmp.parse_tsv_row("ramro\tराम्रो\tरम्रो\n")
        self.assertEqual((roman, cands, lat, flag, conf), ("ramro", ["राम्रो", "रम्रो"], None, None, None))
        roman, cands, lat, flag, conf = cmp.parse_tsv_row("office\t1.25000\tV\t0.91000\t0\toffice\tअफिस")
        self.assertEqual((roman, cands, lat, flag, conf), ("office", ["office", "अफिस"], 1.25, "V", 0.91))

    def test_load_all_suite_kinds(self):
        seed = cmp.load_word_suite(f"akshar:{REPO_DATASETS_DIR}")
        self.assertEqual(len(seed), 120)
        self.assertTrue(any("code_switch" in c.tags for c in seed))
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            nepalipi = tmp_path / "word-cases.json"
            nepalipi.write_text(
                json.dumps({"cases": [{"id": "nep1", "roman": "disha", "references": ["दिशा"], "category": "AK-NEI"}]}),
                encoding="utf-8",
            )
            cases = cmp.load_word_suite(f"nepalipi:{nepalipi}")
            self.assertEqual(cases[0].tags, ["proper_noun"])
            s9 = tmp_path / "s9.json"
            s9.write_text(json.dumps([["s9-1", "github", ["github"], "code_switch"]]), encoding="utf-8")
            cases = cmp.load_word_suite(f"section9:{s9}")
            self.assertTrue(cases[0].latin_target)
            with self.assertRaises(ValueError):
                cmp.load_word_suite(f"unknown:{s9}")

    def test_prediction_alignment_is_enforced(self):
        cases = [_case("c1", "ramro", ["राम्रो"]), _case("c2", "hamro", ["हाम्रो"])]
        with tempfile.TemporaryDirectory() as tmp:
            good = Path(tmp) / "p.tsv"
            good.write_text("ramro\t0.5\tL\t0.9\t100\tराम्रो\nhamro\t0.7\t-\t0.2\t0\tहम्रो\n", encoding="utf-8")
            preds = cmp.load_word_predictions(good, cases)
            self.assertEqual(preds.flags, ["L", "-"])
            self.assertEqual(preds.latencies, [0.5, 0.7])
            bad = Path(tmp) / "bad.tsv"
            bad.write_text("hamro\tहाम्रो\nramro\tराम्रो\n", encoding="utf-8")
            with self.assertRaises(ValueError):
                cmp.load_word_predictions(bad, cases)
            short = Path(tmp) / "short.tsv"
            short.write_text("ramro\tराम्रो\n", encoding="utf-8")
            with self.assertRaises(ValueError):
                cmp.load_word_predictions(short, cases)
            as_json = Path(tmp) / "p.json"
            as_json.write_text(json.dumps({"c2": ["हाम्रो"]}, ensure_ascii=False), encoding="utf-8")
            self.assertEqual(cmp.load_word_predictions(as_json, cases).candidates, [[], ["हाम्रो"]])


class HybridTests(unittest.TestCase):
    def test_gate_keeps_verbatim_and_confident_lexicon_hits(self):
        akshar = [
            ("office", ["office", "अफिस"], 1.0, "V", 0.9),
            ("ramro", ["राम्रो", "रम्रो"], 1.0, "L", 0.95),
            ("bhanjyang", ["भन्ज्याङ"], 2.0, "-", 0.4),
            ("dhangadhi", ["धनगडी"], 1.0, "L", 0.3),
        ]
        neural = [
            ("office", ["अफिस"]),
            ("ramro", ["राम्रो"]),
            ("bhanjyang", ["भञ्ज्याङ", "भन्ज्याङ"]),
            ("dhangadhi", ["धनगढी"]),
        ]
        rows, stats = cmp.compose_hybrid(akshar, neural, gate_conf=0.5, neural_latencies=[9.0, 9.0, 10.0, 8.0])
        self.assertEqual(rows[0][1][0], "office", "English stays verbatim Top-1")
        self.assertEqual(rows[1][1][0], "राम्रो")
        self.assertEqual(rows[2][1][:2], ["भञ्ज्याङ", "भन्ज्याङ"], "neural first, Akshar de-duplicated")
        self.assertEqual(rows[3][1], ["धनगढी", "धनगडी"], "low-confidence lexicon hit falls back")
        self.assertEqual(stats["neural_fallback_count"], 2)
        self.assertEqual(stats["neural_fallback_rate"], 0.5)
        self.assertEqual(stats["akshar_verbatim_kept"], 1)
        self.assertEqual([r[2] for r in rows], [1.0, 1.0, 12.0, 9.0])
        self.assertEqual(stats["blended_latency_ms"]["mean"], 5.75)

    def test_gate_zero_only_falls_back_on_unattested(self):
        akshar = [("a", ["अ"], 1.0, "L", 0.01), ("b", ["ब"], 1.0, "-", 0.99)]
        neural = [("a", ["आ"]), ("b", ["भ"])]
        rows, stats = cmp.compose_hybrid(akshar, neural, gate_conf=0.0)
        self.assertEqual(rows[0][1][0], "अ")
        self.assertEqual(rows[1][1][0], "भ")
        self.assertEqual(stats["blended_latency_ms"], cmp.NOT_MEASURED)

    def test_hybrid_rejects_misaligned_or_plain_inputs(self):
        with self.assertRaises(ValueError):
            cmp.compose_hybrid([("a", ["अ"], 1.0, "L", 1.0)], [("b", ["ब"])])
        with self.assertRaises(ValueError):
            cmp.compose_hybrid([("a", ["अ"], None, None, None)], [("a", ["अ"])])


class SentenceTests(unittest.TestCase):
    def test_exact_wer_cer_against_closest_reference(self):
        refs = [("s1", ["मैले email पठाएँ", "मैले इमेल पठाएँ"]), ("s2", ["म घर गएँ"])]
        res = cmp.score_sentences(refs, ["मैले इमेल पठाएँ", "म घर गए"])
        self.assertEqual(res["exact"], 0.5)
        self.assertAlmostEqual(res["wer"], round(1 / 6, 6))
        self.assertAlmostEqual(res["cer"], round(1 / (len("मैले इमेल पठाएँ") + len("म घर गएँ")), 6))
        with self.assertRaises(ValueError):
            cmp.score_sentences(refs, ["x"])

    def test_loads_repo_sentence_suite(self):
        refs = cmp.load_sentence_refs(f"akshar:{REPO_DATASETS_DIR}")
        self.assertEqual(len(refs), 30)
        self.assertTrue(all(r[1] for r in refs))


class CliTests(unittest.TestCase):
    def test_words_markdown_and_hybrid_end_to_end(self):
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            suite = tmp_path / "s9.json"
            suite.write_text(
                json.dumps([["s1", "office", ["office"], "code_switch"], ["s2", "garam", ["गरम"], "aspiration_trap"]]),
                encoding="utf-8",
            )
            akshar = tmp_path / "ak.tsv"
            akshar.write_text("office\t1.0\tV\t0.9\t0\toffice\ngaram\t2.0\t-\t0.3\t0\tघरमा\tगरम\n", encoding="utf-8")
            neural = tmp_path / "nn.tsv"
            neural.write_text("office\tअफिस\ngaram\tगरम\n", encoding="utf-8")
            lat = tmp_path / "nn.lat"
            lat.write_text("7.0\n8.0\n", encoding="utf-8")
            hybrid = tmp_path / "hy.tsv"
            out = io.StringIO()
            with redirect_stdout(out):
                code = cmp.main([
                    "hybrid", "--akshar", str(akshar), "--neural", str(neural),
                    "--neural-latency", str(lat), "--out", str(hybrid),
                ])
            self.assertEqual(code, 0)
            self.assertEqual(json.loads(out.getvalue())["neural_fallback_count"], 1)
            out = io.StringIO()
            with redirect_stdout(out):
                code = cmp.main([
                    "words", "--suite", f"section9:{suite}", "--baseline", "akshar",
                    "--pred", f"akshar={akshar}", "--pred", f"neural={neural}", "--pred", f"hybrid={hybrid}",
                    "--size", "neural=1024", "--format", "json",
                ])
            self.assertEqual(code, 0)
            results = json.loads(out.getvalue())["results"]
            self.assertEqual(results["akshar"]["top1"], 0.5)
            self.assertEqual(results["neural"]["top1"], 0.5)
            self.assertEqual(results["hybrid"]["top1"], 1.0)
            self.assertEqual(results["hybrid"]["code_switch_top1"], 1.0)
            self.assertEqual(results["neural"]["top1_pct_per_kib"], 50.0)
            self.assertEqual(results["hybrid"]["latency_ms"]["mean"], 5.5)
            out = io.StringIO()
            with redirect_stdout(out):
                cmp.main(["words", "--suite", f"section9:{suite}", "--pred", f"akshar={akshar}", "--format", "markdown"])
            self.assertIn("| akshar | 50.00%", out.getvalue())

    def test_cli_reports_bad_input_with_exit_code_2(self):
        err = io.StringIO()
        old = sys.stderr
        sys.stderr = err
        try:
            code = cmp.main(["words", "--suite", "bogus:/nonexistent", "--pred", "a=/nonexistent"])
        finally:
            sys.stderr = old
        self.assertEqual(code, 2)
        self.assertIn("compare_nikit_akshar", err.getvalue())


if __name__ == "__main__":
    unittest.main()
