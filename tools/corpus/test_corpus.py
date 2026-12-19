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
"""Comprehensive unittest suite for Akshar Corpus pipeline & repository assets."""

from __future__ import annotations

import importlib.util
import io
import json
import sys
import tempfile
import unicodedata
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[2]
TOOLS_CORPUS_DIR = Path(__file__).resolve().parent
if str(TOOLS_CORPUS_DIR) not in sys.path:
    sys.path.insert(0, str(TOOLS_CORPUS_DIR))

import akshar_corpus as ac  # noqa: E402


def run_cli(*argv: str) -> tuple[int, str, str]:
    out_buf = io.StringIO()
    err_buf = io.StringIO()
    with redirect_stdout(out_buf), redirect_stderr(err_buf):
        rc = ac.main(list(argv))
    return rc, out_buf.getvalue(), err_buf.getvalue()


class TestNormalizationAndPII(unittest.TestCase):
    """Tests Unicode NFC normalization, Devanagari conjunct ZWJ/ZWNJ, and PII filtering."""

    def test_nfc_nukta_composition_and_exclusions(self) -> None:
        # NFC composition for NNNA, RRA, LLLA
        self.assertEqual(ac.normalize_text("\u0928\u093c", word_mode=True), "\u0929")
        self.assertEqual(ac.normalize_text("\u0930\u093c", word_mode=True), "\u0931")
        self.assertEqual(ac.normalize_text("\u0933\u093c", word_mode=True), "\u0934")
        # NFC composition exclusion decomposes U+0958..U+095F
        self.assertEqual(ac.normalize_text("\u0958", word_mode=True), "\u0915\u093c")
        self.assertEqual(ac.normalize_text("\u0938\u095c\u0915", word_mode=True), "\u0938\u0921\u093c\u0915")

    def test_combining_mark_order_and_legacy_repairs(self) -> None:
        # halanta + nukta -> nukta + halanta
        self.assertEqual(ac.normalize_text("\u0915\u094d\u093c", word_mode=True), "\u0915\u093c\u094d")
        # anusvara before matra -> matra before anusvara
        self.assertEqual(ac.normalize_text("\u0915\u0902\u093e", word_mode=True), "\u0915\u093e\u0902")
        # chandrabindu before matra -> matra before chandrabindu
        self.assertEqual(ac.normalize_text("\u0917\u0901\u093e", word_mode=True), "\u0917\u093e\u0901")
        # Legacy fake vowels and visarga colon
        self.assertEqual(ac.normalize_text("अाज", word_mode=True), "आज")
        self.assertEqual(ac.normalize_text("अौषधि", word_mode=True), "औषधि")
        self.assertEqual(ac.normalize_text("दु:ख", word_mode=True), "दुःख")

    def test_zwj_zwnj_preserved_in_conjuncts_and_stripped_outside(self) -> None:
        # Eyelash-ra ZWJ preserved
        eyelash = "गर्\u200dयो"
        self.assertEqual(ac.normalize_text(eyelash, word_mode=True), eyelash)
        self.assertTrue(ac.is_valid_devanagari_word(eyelash))
        # Explicit halanta ZWNJ preserved
        zwnj_conj = "क्\u200cष"
        self.assertEqual(ac.normalize_text(zwnj_conj, word_mode=True), zwnj_conj)
        self.assertTrue(ac.is_valid_devanagari_word(zwnj_conj))
        # Stray BOM, C0 control chars, ZWSP, leading/trailing ZWJ/ZWNJ stripped
        noisy = "\ufeff\u200dने\u200bपा\u200dल\u200c\x00"
        self.assertEqual(ac.normalize_text(noisy, word_mode=True), "नेपाल")

    def test_human_verified_normalization_seed_vectors_match_normalizer(self) -> None:
        seed_path = REPO_ROOT / "corpus" / "datasets" / "human-verified" / "unicode_normalization.jsonl"
        lines = [json.loads(ln) for ln in seed_path.read_text(encoding="utf-8").splitlines() if ln.strip()]
        self.assertEqual(len(lines), 20)
        pipeline_checked = 0
        for rec in lines:
            self.assertEqual(rec["expected"], unicodedata.normalize("NFC", rec["expected"]))
            if rec.get("normalization_scope") in ("corpus_pipeline", "both"):
                pipeline_checked += 1
                got = ac.normalize_text(rec["input"], word_mode=True)
                self.assertEqual(got, rec["expected"], f"Vector {rec['id']} failed")
        self.assertGreaterEqual(pipeline_checked, 18)

    def test_pii_detection_blocks_obvious_pii_without_false_positives(self) -> None:
        # Positive detections
        self.assertIn("email", ac.detect_pii("Contact ram.sharma@example.com please"))
        self.assertIn("url", ac.detect_pii("Visit https://news.example.org/story"))
        self.assertIn("url", ac.detect_pii("Check www.example.com.np now"))
        self.assertIn("phone", ac.detect_pii("Call +977-9841234567 today"))
        self.assertIn("phone", ac.detect_pii("मेरो नम्बर 9841234567 हो"))
        self.assertIn("phone", ac.detect_pii("मेरो नम्बर ९८४१२३४५६७ हो"))
        self.assertIn("phone", ac.detect_pii("Office 01-4412345"))
        self.assertIn("card_number", ac.detect_pii("Card 4532-1234-5678-9012"))
        self.assertIn("card_number", ac.detect_pii("4532 1234 5678 9012"))
        self.assertIn("card_number", ac.detect_pii("4532123456789012345"))
        self.assertIn("card_number", ac.detect_pii("४५३२-१२३४-५६७८-९०१२"))

        # Clean Nepali & mixed sentences must NOT false-positive
        self.assertEqual(ac.detect_pii("आजको meeting कति बजे सुरु हुन्छ?"), [])
        self.assertEqual(ac.detect_pii("वि.सं. २०८३ साल वैशाख १ गते नेपालमा ५०,००० शब्द छन्।"), [])
        self.assertEqual(ac.detect_pii("2026 Akshar corpus target 100000"), [])


class TestMultiFormatImport(unittest.TestCase):
    """Tests importing all 5 supported formats: CSV, TSV, JSON, JSONL, TXT."""

    def setUp(self) -> None:
        self._tmp = tempfile.TemporaryDirectory()
        self.tmp = Path(self._tmp.name)

    def tearDown(self) -> None:
        self._tmp.cleanup()

    def _run_import(self, input_path: Path, dataset_id: str, dataset_type: str = "vocabulary", **extra: str) -> tuple[Path, Path, dict]:
        out_dir = self.tmp / f"out_{dataset_id}"
        argv = [
            "import",
            "--input", str(input_path),
            "--dataset-type", dataset_type,
            "--output-dir", str(out_dir),
            "--dataset-id", dataset_id,
            "--source", "test-fixture",
            "--license", "CC0-1.0",
            "--tier", "human-verified",
            "--locale", "ne-NP",
        ]
        for k, v in extra.items():
            argv.extend([k, v])
        rc, _out, err = run_cli(*argv)
        self.assertEqual(rc, 0, f"import failed: {err}")
        manifest_path = out_dir / f"{dataset_id}.manifest.json"
        jsonl_path = out_dir / f"{dataset_id}.jsonl"
        report = json.loads((out_dir / f"{dataset_id}.import_report.json").read_text(encoding="utf-8"))
        # Every imported dataset must pass `validate`
        v_rc, _vout, verr = run_cli("validate", "--manifest", str(manifest_path))
        self.assertEqual(v_rc, 0, f"validate failed on imported {dataset_id}: {verr}")
        return jsonl_path, manifest_path, report

    def test_import_csv(self) -> None:
        p = self.tmp / "words.csv"
        p.write_text(
            "word,frequency,flags,notes\n"
            "\ufeffनेपाल,250,0,Country\n"
            "गर्\u200dयो,210,0,Eyelash ra\n"
            "अाज,200,0,Fake vowel normalized\n"
            "user@example.com,100,0,PII rejected\n"
            "नेपाल,180,0,Lower freq duplicate\n",
            encoding="utf-8",
        )
        jsonl_path, _mp, report = self._run_import(p, "csv-vocab-v1")
        recs = [json.loads(ln) for ln in jsonl_path.read_text(encoding="utf-8").splitlines()]
        words = {r["word"]: r for r in recs}
        self.assertEqual(set(words.keys()), {"नेपाल", "गर्\u200dयो", "आज"})
        self.assertEqual(words["नेपाल"]["frequency"], 250)
        self.assertEqual(report["pii_rejected"], 1)

    def test_import_tsv_headerless_and_comments(self) -> None:
        p = self.tmp / "words.tsv"
        p.write_text(
            "# akshar-dict-v1 locale=ne-NP license=CC0-1.0\n"
            "तपाईं\t254\t0\n"
            "तपाई\t180\t2\n"
            "दु:ख\t205\t0\n"
            "9841234567\t120\t0\n",
            encoding="utf-8",
        )
        jsonl_path, _mp, report = self._run_import(p, "tsv-vocab-v1")
        recs = [json.loads(ln) for ln in jsonl_path.read_text(encoding="utf-8").splitlines()]
        words = {r["word"]: r for r in recs}
        self.assertEqual(set(words.keys()), {"तपाईं", "तपाई", "दुःख"})
        self.assertEqual(words["तपाई"]["flags"], 2)
        self.assertEqual(report["pii_rejected"], 1)

    def test_import_json_dict_and_list(self) -> None:
        p_dict = self.tmp / "words_map.json"
        p_dict.write_text(
            json.dumps({"अक्षर": 255, "किताब": 220, "https://spam.example": 99}, ensure_ascii=False),
            encoding="utf-8",
        )
        jsonl_path, _mp, report = self._run_import(p_dict, "json-map-v1")
        recs = [json.loads(ln) for ln in jsonl_path.read_text(encoding="utf-8").splitlines()]
        self.assertEqual([r["word"] for r in recs], ["अक्षर", "किताब"])
        self.assertEqual(report["pii_rejected"], 1)

        p_list = self.tmp / "words_list.json"
        p_list.write_text(
            json.dumps(["नेपाली", "भाषा", "नेपाली"], ensure_ascii=False),
            encoding="utf-8",
        )
        jsonl_path2, _mp2, report2 = self._run_import(p_list, "json-list-v1")
        recs2 = [json.loads(ln) for ln in jsonl_path2.read_text(encoding="utf-8").splitlines()]
        self.assertEqual(len(recs2), 2)
        self.assertEqual(report2["duplicates_collapsed"], 1)

    def test_import_jsonl_romanized_and_sentences(self) -> None:
        p_rom = self.tmp / "rom.jsonl"
        p_rom.write_text(
            "\n".join([
                json.dumps({"nepali": "छ", "romanized_variants": [{"text": "chha", "frequency": 240}], "frequency": 255}, ensure_ascii=False),
                json.dumps({"nepali": "छ", "romanized_variants": [{"text": "cha", "frequency": 250}, {"text": "xa", "frequency": 210}], "frequency": 255}, ensure_ascii=False),
            ]) + "\n",
            encoding="utf-8",
        )
        jsonl_path, _mp, _rep = self._run_import(p_rom, "jsonl-rom-v1", dataset_type="romanized_pair")
        recs = [json.loads(ln) for ln in jsonl_path.read_text(encoding="utf-8").splitlines()]
        self.assertEqual(len(recs), 1)
        texts = [v["text"] for v in recs[0]["romanized_variants"]]
        self.assertEqual(texts, ["cha", "chha", "xa"])

        p_sent = self.tmp / "sent.jsonl"
        p_sent.write_text(
            "\n".join([
                json.dumps({
                    "nepali": "आजको meeting कति बजे छ?",
                    "romanized": "aajako meeting kati baje cha?",
                    "english": "What time is today's meeting?",
                    "code_mixed": True,
                }, ensure_ascii=False),
                json.dumps({
                    "nepali": "मेरो कार्ड 4532-1234-5678-9012 हो।",
                    "romanized": "mero card 4532-1234-5678-9012 ho.",
                }, ensure_ascii=False),
            ]) + "\n",
            encoding="utf-8",
        )
        jsonl_s, _mp_s, rep_s = self._run_import(p_sent, "jsonl-sent-v1", dataset_type="sentence_pair")
        s_recs = [json.loads(ln) for ln in jsonl_s.read_text(encoding="utf-8").splitlines()]
        self.assertEqual(len(s_recs), 1)
        self.assertTrue(s_recs[0]["code_mixed"])
        self.assertEqual(rep_s["pii_rejected"], 1)

    def test_import_txt(self) -> None:
        p = self.tmp / "words.txt"
        p.write_text(
            "# Nepali wordlist\n"
            "मुस्ताङ\n"
            "पोखरा 230 0\n"
            "काठमाडौँ 250 0\n"
            "\u200dपोखरा\u200c 190 0\n",
            encoding="utf-8",
        )
        jsonl_path, _mp, report = self._run_import(p, "txt-vocab-v1")
        recs = [json.loads(ln) for ln in jsonl_path.read_text(encoding="utf-8").splitlines()]
        words = {r["word"]: r for r in recs}
        self.assertEqual(set(words.keys()), {"मुस्ताङ", "पोखरा", "काठमाडौँ"})
        self.assertEqual(words["पोखरा"]["frequency"], 230)
        self.assertEqual(report["duplicates_collapsed"], 1)

    def test_import_ngram_and_correction_pair_enforces_living_variant_safety(self) -> None:
        p_ng = self.tmp / "ngrams.tsv"
        p_ng.write_text(
            "तपाईंलाई\tकस्तो\t220\n"
            "तपाईंलाई\tकस्तो\tछ\t230\n",
            encoding="utf-8",
        )
        jsonl_ng, _mp_ng, _rep_ng = self._run_import(p_ng, "tsv-ngrams-v1", dataset_type="ngram")
        ng_recs = [json.loads(ln) for ln in jsonl_ng.read_text(encoding="utf-8").splitlines()]
        self.assertEqual({r["n"] for r in ng_recs}, {2, 3})

        p_corr = self.tmp / "corr.jsonl"
        p_corr.write_text(
            "\n".join([
                json.dumps({
                    "mistake": "नेपालि",
                    "correction": "नेपाली",
                    "error_category": "hrasva_dirgha",
                    "is_living_variant": False,
                    "auto_correct_safe": True,
                }, ensure_ascii=False),
                json.dumps({
                    "mistake": "तपाई",
                    "correction": "तपाईं",
                    "error_category": "nasalization",
                    "is_living_variant": True,
                    "auto_correct_safe": True,  # Must be forced False by canonicalizer for living variants
                }, ensure_ascii=False),
            ]) + "\n",
            encoding="utf-8",
        )
        jsonl_c, _mp_c, _rep_c = self._run_import(p_corr, "jsonl-corr-v1", dataset_type="correction_pair")
        c_by_mistake = {r["mistake"]: r for r in (json.loads(ln) for ln in jsonl_c.read_text(encoding="utf-8").splitlines())}
        self.assertTrue(c_by_mistake["नेपालि"]["auto_correct_safe"])
        self.assertFalse(c_by_mistake["तपाई"]["auto_correct_safe"])


class TestTierSeparationMergeAndExport(unittest.TestCase):
    """Tests strict tier separation, deterministic merge, conflict resolution, and package export."""

    def setUp(self) -> None:
        self._tmp = tempfile.TemporaryDirectory()
        self.tmp = Path(self._tmp.name)

    def tearDown(self) -> None:
        self._tmp.cleanup()

    def _make_dataset(self, ds_id: str, rows: list[tuple[str, int, int]], tier: str, lic: str = "CC0-1.0") -> Path:
        raw = self.tmp / f"{ds_id}.tsv"
        raw.write_text("\n".join(f"{w}\t{f}\t{fl}" for w, f, fl in rows) + "\n", encoding="utf-8")
        out_dir = self.tmp / ds_id
        rc, _out, err = run_cli(
            "import",
            "--input", str(raw),
            "--output-dir", str(out_dir),
            "--dataset-id", ds_id,
            "--source", f"src-{ds_id}",
            "--license", lic,
            "--tier", tier,
            "--locale", "ne-NP",
        )
        self.assertEqual(rc, 0, err)
        return out_dir / f"{ds_id}.manifest.json"

    def test_validate_blocks_tier_spoofing_and_disallowed_license_and_sha_tamper(self) -> None:
        mp = self._make_dataset("gen-ds", [("नेपाल", 200, 0)], tier="generated")
        m = json.loads(mp.read_text(encoding="utf-8"))

        # 1. Spoofing generated manifest as human-verified MUST fail
        spoofed = dict(m)
        spoofed["verification_status"] = "human-verified"
        spoof_path = mp.parent / "spoof_status.manifest.json"
        spoof_path.write_text(json.dumps(spoofed), encoding="utf-8")
        rc, _out, err = run_cli("validate", "--manifest", str(spoof_path))
        self.assertNotEqual(rc, 0)
        self.assertIn("provisional-generated", err)

        # 2. Spoofing manifest tier to human-verified while JSONL holds generated records MUST fail
        spoofed_tier = dict(m)
        spoofed_tier["verification_tier"] = "human-verified"
        spoofed_tier["verification_status"] = "human-verified"
        spoofed_tier["contains_provisional"] = False
        spoofed_tier["tiers_included"] = ["human-verified"]
        spoof_tier_path = mp.parent / "spoof_tier.manifest.json"
        spoof_tier_path.write_text(json.dumps(spoofed_tier), encoding="utf-8")
        rc2, _out2, err2 = run_cli("validate", "--manifest", str(spoof_tier_path))
        self.assertNotEqual(rc2, 0)
        self.assertIn("tier violation", err2)

        # 3. Disallowed CC-BY-NC-4.0 license MUST fail
        bad_lic = dict(m)
        bad_lic["license"] = "CC-BY-NC-4.0"
        bad_lic_path = mp.parent / "bad_lic.manifest.json"
        bad_lic_path.write_text(json.dumps(bad_lic), encoding="utf-8")
        rc3, _out3, err3 = run_cli("validate", "--manifest", str(bad_lic_path))
        self.assertNotEqual(rc3, 0)
        self.assertIn("disallowed", err3.lower())

        # 4. SHA-256 tamper MUST fail
        tampered = dict(m)
        tampered["sha256"] = "0" * 64
        tamper_path = mp.parent / "tamper.manifest.json"
        tamper_path.write_text(json.dumps(tampered), encoding="utf-8")
        rc4, _out4, err4 = run_cli("validate", "--manifest", str(tamper_path))
        self.assertNotEqual(rc4, 0)
        self.assertIn("SHA-256 mismatch", err4)

        # 5. Directory-vs-tier mismatch (generated dataset under datasets/human-verified/) MUST fail
        hv_dir = self.tmp / "datasets" / "human-verified"
        hv_dir.mkdir(parents=True, exist_ok=True)
        src_jsonl = mp.parent / "gen-ds.jsonl"
        misplaced = hv_dir / "gen-ds.jsonl"
        misplaced.write_bytes(src_jsonl.read_bytes())
        dir_m = dict(m)
        dir_m["data_file"] = str(misplaced)
        dir_m_path = self.tmp / "dir_mismatch.manifest.json"
        dir_m_path.write_text(json.dumps(dir_m), encoding="utf-8")
        rc5, _out5, err5 = run_cli("validate", "--manifest", str(dir_m_path))
        self.assertNotEqual(rc5, 0)
        self.assertIn("directory tier mismatch", err5)

    def test_same_tier_merge_preserves_offensive_flag_bitmask(self) -> None:
        m1 = self._make_dataset("hv-1", [("शब्द", 240, 0)], tier="human-verified")
        m2 = self._make_dataset("hv-2", [("शब्द", 180, ac.FLAG_OFFENSIVE)], tier="human-verified")
        out_dir = self.tmp / "merge_flags"
        rc, _o, err = run_cli(
            "merge",
            "--manifest", str(m1),
            "--manifest", str(m2),
            "--output-dir", str(out_dir),
            "--output-id", "merged-flags",
        )
        self.assertEqual(rc, 0, err)
        rec = json.loads((out_dir / "merged-flags.jsonl").read_text(encoding="utf-8").strip())
        self.assertEqual(rec["frequency"], 240)
        self.assertEqual(rec["flags"] & ac.FLAG_OFFENSIVE, ac.FLAG_OFFENSIVE)

    def test_merge_blocks_provisional_by_default_and_flags_when_forced(self) -> None:
        m_hv = self._make_dataset("hv-v1", [("नेपाल", 200, 0), ("अक्षर", 240, 0)], tier="human-verified")
        m_gen = self._make_dataset("gen-v1", [("नेपाल", 255, 0), ("किताब", 180, 0)], tier="generated")

        # Default merge MUST refuse generated dataset
        rc, _out, err = run_cli(
            "merge",
            "--manifest", str(m_hv),
            "--manifest", str(m_gen),
            "--output-dir", str(self.tmp / "merge_fail"),
            "--output-id", "merged-fail",
        )
        self.assertNotEqual(rc, 0)
        self.assertIn("--include-provisional", err)

        # Explicit --include-provisional succeeds AND flags merged manifest as provisional/generated
        out_dir = self.tmp / "merge_prov"
        rc2, _out2, err2 = run_cli(
            "merge",
            "--manifest", str(m_hv),
            "--manifest", str(m_gen),
            "--output-dir", str(out_dir),
            "--output-id", "merged-prov",
            "--include-provisional",
        )
        self.assertEqual(rc2, 0, err2)
        mm = json.loads((out_dir / "merged-prov.manifest.json").read_text(encoding="utf-8"))
        self.assertTrue(mm["contains_provisional"])
        self.assertEqual(mm["verification_tier"], "generated")
        self.assertEqual(mm["verification_status"], "provisional-generated")

        # Higher trust tier (human-verified freq 200) MUST beat lower tier (generated freq 255)!
        recs = {r["word"]: r for r in (json.loads(ln) for ln in (out_dir / "merged-prov.jsonl").read_text(encoding="utf-8").splitlines())}
        self.assertEqual(recs["नेपाल"]["frequency"], 200)
        self.assertEqual(recs["नेपाल"]["verification_tier"], "human-verified")

        # Merged manifest itself passes validate
        v_rc, _vo, ve = run_cli("validate", "--manifest", str(out_dir / "merged-prov.manifest.json"))
        self.assertEqual(v_rc, 0, ve)

    def test_merge_is_deterministic_with_overrides_and_license_check(self) -> None:
        m_hv = self._make_dataset("hv-a", [("नेपाल", 210, 0), ("भाषा", 190, 0)], tier="human-verified", lic="CC0-1.0")
        m_imp = self._make_dataset("imp-b", [("नेपाल", 250, 0), ("भाषा", 220, 1), ("सहर", 170, 0)], tier="imported", lic="LGPL-2.1-only")

        override_file = self.tmp / "overrides.json"
        override_file.write_text(json.dumps({"भाषा": {"frequency": 255, "flags": 0}}, ensure_ascii=False), encoding="utf-8")

        out_ab = self.tmp / "merge_ab"
        out_ba = self.tmp / "merge_ba"
        for out_dir, order in ((out_ab, [m_hv, m_imp]), (out_ba, [m_imp, m_hv])):
            rc, _out, err = run_cli(
                "merge",
                "--manifest", str(order[0]),
                "--manifest", str(order[1]),
                "--output-dir", str(out_dir),
                "--output-id", "merged-det",
                "--override-file", str(override_file),
            )
            self.assertEqual(rc, 0, err)

        # Byte-for-byte identical output regardless of input manifest order
        sha_ab = ac.sha256_file(out_ab / "merged-det.jsonl")
        sha_ba = ac.sha256_file(out_ba / "merged-det.jsonl")
        self.assertEqual(sha_ab, sha_ba)

        mm = json.loads((out_ab / "merged-det.manifest.json").read_text(encoding="utf-8"))
        self.assertEqual(mm["license"], "LGPL-2.1-only")
        self.assertEqual(mm["verification_tier"], "imported")
        self.assertFalse(mm["contains_provisional"])

        recs = {r["word"]: r for r in (json.loads(ln) for ln in (out_ab / "merged-det.jsonl").read_text(encoding="utf-8").splitlines())}
        # Explicit override won for भाषा
        self.assertEqual(recs["भाषा"]["frequency"], 255)
        self.assertEqual(recs["भाषा"]["flags"], 0)
        # Higher tier (human-verified) won for नेपाल over higher-frequency imported
        self.assertEqual(recs["नेपाल"]["frequency"], 210)

        # Incompatible copyleft merge (LGPL-2.1-only + CC-BY-SA-4.0) MUST be rejected
        m_ccsa = self._make_dataset("imp-ccsa", [("हिमाल", 200, 0)], tier="imported", lic="CC-BY-SA-4.0")
        rc_bad, _o, err_bad = run_cli(
            "merge",
            "--manifest", str(m_imp),
            "--manifest", str(m_ccsa),
            "--output-dir", str(self.tmp / "merge_bad_lic"),
            "--output-id", "merged-bad-lic",
        )
        self.assertNotEqual(rc_bad, 0)
        self.assertIn("Incompatible copyleft", err_bad)

    def test_export_package_sha256_rollback_and_dict_pipeline_compatibility(self) -> None:
        m_hv = self._make_dataset(
            "owner-ne-v1",
            [("अक्षर", 255, 0), ("गर्\u200dयो", 215, 0), ("तपाई", 185, 2), ("मुस्ताङ", 225, 0)],
            tier="human-verified",
            lic="CC0-1.0",
        )
        m_gen = self._make_dataset("gen-only", [("शब्द", 150, 0)], tier="generated")

        # Exporting provisional manifest without --allow-provisional MUST fail
        rc_refuse, _o, err_refuse = run_cli(
            "export-package",
            "--manifest", str(m_gen),
            "--output-dir", str(self.tmp / "pkg_refused"),
            "--version", "0.1.0",
        )
        self.assertNotEqual(rc_refuse, 0)
        self.assertIn("--allow-provisional", err_refuse)

        # Exporting verified manifest succeeds with full metadata & rollback_from
        pkg_dir = self.tmp / "pkg_v2"
        rc, _out, err = run_cli(
            "export-package",
            "--manifest", str(m_hv),
            "--output-dir", str(pkg_dir),
            "--version", "2.0.0",
            "--min-engine-version", "1.0.0",
            "--changelog", "Added owner-curated Nepali words",
            "--changelog", "Verified eyelash-ra and living variants",
            "--rollback-from", "1.0.0",
        )
        self.assertEqual(rc, 0, err)

        pkg_manifest_path = pkg_dir / "package_manifest.json"
        pm = json.loads(pkg_manifest_path.read_text(encoding="utf-8"))
        for required_key in (
            "version",
            "source_manifest",
            "license",
            "sha256",
            "min_engine_version",
            "compatibility",
            "validation_results",
            "changelog",
            "rollback_from",
        ):
            self.assertIn(required_key, pm)

        self.assertEqual(pm["version"], "2.0.0")
        self.assertEqual(pm["rollback_from"], "1.0.0")
        self.assertEqual(pm["license"], "CC0-1.0")
        self.assertEqual(pm["min_engine_version"], "1.0.0")
        self.assertEqual(pm["entry_count"], 4)
        self.assertTrue(pm["validation_results"]["passed"])
        self.assertEqual(len(pm["changelog"]), 2)

        tsv_path = pkg_dir / pm["artifact_filename"]
        self.assertEqual(ac.sha256_file(tsv_path), pm["sha256"])

        # Validate package via CLI
        v_rc, _vo, ve = run_cli("validate", "--package-manifest", str(pkg_manifest_path))
        self.assertEqual(v_rc, 0, ve)

        # Verify direct compatibility with tools/dict-pipeline/build_dictionaries.py load_extra_nepali()
        dp_path = REPO_ROOT / "tools" / "dict-pipeline" / "build_dictionaries.py"
        spec = importlib.util.spec_from_file_location("build_dictionaries", dp_path)
        assert spec is not None and spec.loader is not None
        dp_mod = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(dp_mod)
        loaded = dp_mod.load_extra_nepali([tsv_path])
        self.assertEqual(
            loaded,
            [
                ("अक्षर", 255, 0),
                ("मुस्ताङ", 225, 0),
                ("गर्\u200dयो", 215, 0),
                ("तपाई", 185, 2),
            ],
        )


class TestRepositoryCorpusIntegrity(unittest.TestCase):
    """Validates every schema, manifest, catalog entry, and dataset file under corpus/."""

    def test_validate_full_corpus_directory(self) -> None:
        corpus_dir = REPO_ROOT / "corpus"
        rc, out, err = run_cli("validate", "--corpus-dir", str(corpus_dir), "--repo-root", str(REPO_ROOT), "--json")
        self.assertEqual(rc, 0, f"Corpus validation failed:\n{out}\n{err}")
        summary = json.loads(out)
        self.assertTrue(summary["passed"])
        self.assertEqual(summary["corpus"]["checked_schemas"], 8)
        self.assertEqual(summary["corpus"]["checked_manifests"], 7)

    def test_all_expected_schemas_exist_and_are_draft_2020_12(self) -> None:
        expected = {
            "vocabulary.schema.json",
            "romanized_pair.schema.json",
            "sentence_pair.schema.json",
            "ngram.schema.json",
            "correction_pair.schema.json",
            "normalization.schema.json",
            "dataset_manifest.schema.json",
            "dictionary_package.schema.json",
        }
        schemas_dir = REPO_ROOT / "corpus" / "schemas"
        actual = {p.name for p in schemas_dir.glob("*.schema.json")}
        self.assertEqual(actual, expected)
        for p in sorted(schemas_dir.glob("*.schema.json")):
            doc = json.loads(p.read_text(encoding="utf-8"))
            self.assertEqual(doc["$schema"], ac.DRAFT_2020_12_URI)

    def test_catalog_honest_truth_invariants(self) -> None:
        catalog = json.loads((REPO_ROOT / "corpus" / "manifests" / "catalog.json").read_text(encoding="utf-8"))
        by_id = {d["dataset_id"]: d for d in catalog["datasets"]}

        # Imported third-party datasets honestly marked imported with provisional frequencies
        self.assertEqual(by_id["mpp-ne-np-v1"]["verification_tier"], "imported")
        self.assertEqual(by_id["mpp-ne-np-v1"]["license"], "LGPL-2.1-only")
        self.assertEqual(by_id["mpp-ne-np-v1"]["record_count"], 50000)
        self.assertTrue(by_id["mpp-ne-np-v1"]["provisional_frequencies"])

        self.assertEqual(by_id["scowl-en-us-v1"]["verification_tier"], "imported")
        self.assertEqual(by_id["scowl-en-us-v1"]["record_count"], 58000)
        self.assertTrue(by_id["scowl-en-us-v1"]["provisional_frequencies"])

        # Phase 1 starter lexicon honestly marked generated / provisional
        self.assertEqual(by_id["akshar-starter-lexicon-v1"]["verification_tier"], "generated")
        self.assertEqual(by_id["akshar-starter-lexicon-v1"]["verification_status"], "provisional-generated")

        # Empty-ready CC0 community seed manifests honestly at 0 records
        for seed_id in ("community-romanized-v0", "community-sentences-v0", "community-corrections-v0"):
            self.assertEqual(by_id[seed_id]["license"], "CC0-1.0")
            self.assertEqual(by_id[seed_id]["record_count"], 0)
            self.assertEqual(by_id[seed_id]["verification_status"], "unverified-seed")


if __name__ == "__main__":
    unittest.main()
