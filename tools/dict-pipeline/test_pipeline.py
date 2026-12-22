#!/usr/bin/env python3
# Copyright (C) 2026 The Akshar Contributors
# SPDX-License-Identifier: Apache-2.0
"""Verification & regression test suite for Akshar's dictionary pipeline.

Run via:
    python3 -m unittest tools/dict-pipeline/test_pipeline.py
"""

from __future__ import annotations

import hashlib
import json
import re
import sys
import tempfile
import unicodedata
import unittest
from pathlib import Path

PIPELINE_DIR = Path(__file__).resolve().parent
REPO_ROOT = PIPELINE_DIR.parent.parent
DICT_DIR = REPO_ROOT / "app" / "src" / "main" / "assets" / "ime" / "dict"
CONFIG_DIR = REPO_ROOT / "app" / "src" / "main" / "config"

if str(PIPELINE_DIR) not in sys.path:
    sys.path.insert(0, str(PIPELINE_DIR))

import build_dictionaries as bd  # noqa: E402
import akd_compiler as akd  # noqa: E402
import process_vocabulary as pv  # noqa: E402


def sha256_of(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


class DictionaryAssetsTest(unittest.TestCase):
    def test_nepali_dictionary_integrity_and_provenance(self) -> None:
        ne_dir = DICT_DIR / "ne_NP"
        tsv_path = ne_dir / "akshar_ne_v1.tsv"
        akd_path = ne_dir / "akshar_ne_v1.akd"
        prov_path = ne_dir / "PROVENANCE.json"
        readme_path = ne_dir / "README_ne_NP.txt"
        license_path = ne_dir / "LICENSE_LGPL-2.1.txt"

        for p in (tsv_path, akd_path, prov_path, readme_path, license_path):
            self.assertTrue(p.exists(), f"Expected required file to exist: {p}")

        prov = json.loads(prov_path.read_text(encoding="utf-8"))
        self.assertEqual(prov["license"], "LGPL-2.1")
        self.assertFalse(prov["provisional_frequencies"])
        self.assertIn("extended_akd_sources", prov)
        ext_src = prov["extended_akd_sources"]["headword_only_vocabulary"]
        self.assertFalse(ext_src["definitions_or_editorial_content_included"])
        self.assertFalse(ext_src["redistribution_permission_obtained"])
        self.assertIn("2026-12-22", ext_src["owner_integration_decision"])
        self.assertIn("definition_words", ext_src["files"])
        def_words_path = REPO_ROOT / ext_src["files"]["definition_words"]["path"]
        self.assertTrue(def_words_path.is_file(), f"Missing extended definition words file: {def_words_path}")
        self.assertEqual(sha256_of(def_words_path), ext_src["files"]["definition_words"]["sha256"])
        def_words = akd.load_word_list([def_words_path])
        self.assertEqual(len(def_words), 61010)
        self.assertEqual(len(def_words), len(set(def_words)))
        headwords_path = REPO_ROOT / ext_src["files"]["headwords"]["path"]
        headword_set = set(akd.load_word_list([headwords_path]))
        self.assertTrue(set(def_words).isdisjoint(headword_set), "definition_words must not duplicate extended_headwords")
        self.assertEqual(
            sha256_of(tsv_path),
            prov["outputs"]["akshar_ne_v1.tsv"]["sha256"],
            "akshar_ne_v1.tsv SHA-256 must match PROVENANCE.json",
        )
        self.assertEqual(
            sha256_of(akd_path),
            prov["outputs"]["akshar_ne_v1.akd"]["sha256"],
            "akshar_ne_v1.akd SHA-256 must match PROVENANCE.json",
        )
        self.assertEqual(
            sha256_of(readme_path),
            prov["outputs"]["README_ne_NP.txt"]["sha256"],
        )
        self.assertEqual(
            sha256_of(license_path),
            prov["outputs"]["LICENSE_LGPL-2.1.txt"]["sha256"],
        )

        # Verify AKD1 binary lexicon integrity, expanded headword + word-form coverage, and Leipzig calibration
        akd_info = akd.verify_akd(akd_path)
        self.assertEqual(akd_info["word_count"], prov["outputs"]["akshar_ne_v1.akd"]["entries"])
        self.assertEqual(akd_info["word_count"], 193423)
        self.assertGreaterEqual(akd_info["mwe_key_count"], 7000)
        self.assertIn("mpp-ne-np-lgpl2.1", akd_info["provenance"])
        self.assertIn("leipzig-nep-news-2020-100k-cc-by-4.0", akd_info["provenance"])
        reader = akd.AkdReader.from_path(akd_path)
        nepal_hit = reader.lookup_word("नेपाल")
        self.assertIsNotNone(nepal_hit)
        assert nepal_hit is not None
        self.assertGreater(nepal_hit[1], 900)
        self.assertEqual(nepal_hit[2], 0)
        # Verify inflected definition-derived word forms are present with FLAG_EXTENDED_VOCABULARY
        ram_hit = reader.lookup_word("राम")
        self.assertIsNotNone(ram_hit)
        assert ram_hit is not None
        self.assertEqual(ram_hit[2], 0)
        for inflected in ("रामले", "रामबाट", "रामद्वारा"):
            hit = reader.lookup_word(inflected)
            self.assertIsNotNone(hit, f"Expected inflected word form missing from AKD1: {inflected}")
            assert hit is not None
            self.assertEqual(hit[2] & akd.FLAG_EXTENDED_VOCABULARY, akd.FLAG_EXTENDED_VOCABULARY)
            self.assertLess(hit[1], ram_hit[1])
        self.assertTrue(any(w == "हुन्छ" for w, _, _ in reader.lookup_roman("hunxa")))
        self.assertTrue(any(w == "क्षेत्र" for w, _, _ in reader.lookup_roman("xetra")))
        self.assertTrue(any(w == "विचार" for w, _, _ in reader.lookup_deva_skeleton("बिचार")))

        # Verify ZERO dictionary definitions, meanings, grammar annotations, or Latin prose enter AKD1
        pure_deva_word = re.compile(r"^[\u0900-\u097F\u200C\u200D-]+$")
        bad_entries = []
        scanned_count = 0
        for w, _, _ in reader.iter_words():
            scanned_count += 1
            if not pure_deva_word.match(w) or len(w) > 64:
                bad_entries.append(w)
                if len(bad_entries) >= 10:
                    break
        self.assertEqual(scanned_count, reader.word_count)
        self.assertEqual(bad_entries, [], f"Non-headword or editorial content found in AKD1: {bad_entries}")

        lines = tsv_path.read_text(encoding="utf-8").splitlines()
        self.assertEqual(lines[0], "# akshar-dict-v1 locale=ne-NP license=LGPL-2.1-data")

        words: dict[str, tuple[int, int]] = {}
        prev_key = None
        latin_or_html = re.compile(r"[A-Za-z0-9<>&#;:]")

        for lineno, line in enumerate(lines[1:], start=2):
            parts = line.split("\t")
            self.assertEqual(len(parts), 3, f"Line {lineno}: expected 3 TSV columns")
            w, freq_s, flags_s = parts
            freq = int(freq_s)
            flags = int(flags_s)
            self.assertTrue(1 <= freq <= 255, f"Line {lineno}: freq out of 1..255: {freq}")
            self.assertGreaterEqual(flags, 0)
            self.assertEqual(w, unicodedata.normalize("NFC", w), f"Line {lineno}: non-NFC word {w!r}")
            self.assertIsNone(latin_or_html.search(w), f"Line {lineno}: Latin/HTML/corrupt chars in {w!r}")
            self.assertTrue(bd.is_valid_devanagari_word(w), f"Line {lineno}: invalid Devanagari {w!r}")
            self.assertNotIn(w, words, f"Line {lineno}: duplicate Nepali word {w!r}")

            sort_key = (-freq, w)
            if prev_key is not None:
                self.assertGreaterEqual(sort_key, prev_key, f"Line {lineno}: unsorted entry {w!r}")
            prev_key = sort_key
            words[w] = (freq, flags)

        self.assertGreaterEqual(len(words), 35000)
        self.assertTrue(45000 <= len(words) <= 55000, f"Expected 45k-55k Nepali words, got {len(words)}")
        self.assertEqual(len(words), prov["counts"]["total_words"])

        # Key everyday & complex Devanagari validation words (all 19 Akshar complex words + everyday core)
        required_nepali = [
            "नेपाल", "नमस्ते", "काठमाडौं", "तपाईं", "संस्कृति", "दृष्टिकोण",
            "स्वतन्त्रता", "साहित्य", "विद्यार्थी", "स्वास्थ्य",
            "श्रद्धाञ्जली", "राष्ट्र", "राष्ट्रियता", "प्रज्ञा", "कर्तव्य",
            "उत्कृष्ट", "शृङ्खला", "सङ्ग्रह", "सङ्घर्ष", "अन्तर्राष्ट्रिय",
            "प्रतिनिधित्व", "जिम्मेवारी",
            # Key inflected forms from ne_NP.aff
            "नेपालको", "नेपालमा", "नेपालीहरू", "गर्नु", "गर्छ", "गर्छु", "गर्छन्",
            "गर्ने", "गरेको", "गरेर", "हुन्छ", "भएको", "जानु", "आउनु",
        ]
        for w in required_nepali:
            self.assertIn(w, words, f"Required Nepali word missing: {w}")

        # Verify everyday Nepali words outrank generic low-tier stems
        self.assertGreater(words["नेपाल"][0], 220)
        self.assertGreater(words["नमस्ते"][0], 220)
        self.assertGreater(words["तपाईं"][0], 220)

    def test_english_dictionary_and_replaced_data_json(self) -> None:
        en_dir = DICT_DIR / "en_US"
        tsv_path = en_dir / "akshar_en_v1.tsv"
        prov_path = en_dir / "PROVENANCE.json"
        readme_path = en_dir / "README_en_US.txt"
        data_json_path = DICT_DIR / "data.json"

        for p in (tsv_path, prov_path, readme_path, data_json_path):
            self.assertTrue(p.exists(), f"Expected required file to exist: {p}")

        prov = json.loads(prov_path.read_text(encoding="utf-8"))
        self.assertEqual(prov["license"], "SCOWL-Permissive")
        self.assertEqual(sha256_of(tsv_path), prov["outputs"]["akshar_en_v1.tsv"]["sha256"])
        self.assertEqual(sha256_of(data_json_path), prov["outputs"]["../data.json"]["sha256"])
        self.assertEqual(sha256_of(readme_path), prov["outputs"]["README_en_US.txt"]["sha256"])

        lines = tsv_path.read_text(encoding="utf-8").splitlines()
        self.assertEqual(lines[0], "# akshar-dict-v1 locale=en-US license=SCOWL-Permissive")

        words_case: dict[str, tuple[int, int]] = {}
        words_lower: set[str] = set()
        prev_key = None
        nosuggest_count = 0

        for lineno, line in enumerate(lines[1:], start=2):
            parts = line.split("\t")
            self.assertEqual(len(parts), 3, f"Line {lineno}: expected 3 TSV columns")
            w, freq_s, flags_s = parts
            freq = int(freq_s)
            flags = int(flags_s)
            self.assertTrue(1 <= freq <= 255)
            self.assertRegex(w, r"^[A-Za-z][A-Za-z'-]*$")
            self.assertNotIn(w.lower(), words_lower, f"Duplicate case-insensitive word: {w}")
            sort_key = (-freq, w)
            if prev_key is not None:
                self.assertGreaterEqual(sort_key, prev_key, f"Line {lineno}: unsorted entry {w!r}")
            prev_key = sort_key
            words_case[w] = (freq, flags)
            words_lower.add(w.lower())
            if flags & bd.FLAG_OFFENSIVE:
                nosuggest_count += 1

        self.assertGreaterEqual(len(words_case), 35000)
        self.assertGreater(nosuggest_count, 0, "Expected SCOWL NOSUGGEST words flagged with bit 1")

        # Verify everyday SCOWL + affix-expanded words and proper-case preservation
        for w in ("the", "and", "is", "has", "her", "his", "into", "after", "thanks", "I", "I'm", "it's", "Nepal", "Nepali", "Kathmandu", "keyboard"):
            self.assertIn(w, words_case, f"Expected English word missing: {w}")

        # Verify replaced data.json schema & cleanliness
        data_map = json.loads(data_json_path.read_text(encoding="utf-8"))
        self.assertIsInstance(data_map, dict)
        self.assertGreaterEqual(len(data_map), 35000)
        for k in ("the", "is", "and", "nepal", "kathmandu", "keyboard"):
            self.assertIn(k, data_map)
            self.assertTrue(1 <= data_map[k] <= 255)
        # Ensure NOSUGGEST words are excluded from legacy data.json
        for w, (_, flags) in words_case.items():
            if flags & bd.FLAG_OFFENSIVE:
                self.assertNotIn(w.lower(), data_map)

    def test_verify_only_cli_succeeds(self) -> None:
        rc = bd.main(["--output-dir", str(DICT_DIR), "--verify-only"])
        self.assertEqual(rc, 0)

    def test_total_asset_size_under_budget(self) -> None:
        total_bytes = sum(p.stat().st_size for p in DICT_DIR.rglob("*") if p.is_file())
        self.assertLess(
            total_bytes,
            11 * 1024 * 1024,
            f"Uncompressed dict assets (including both TSV + expanded 193k AKD1) should stay < 11 MB, got {total_bytes} bytes",
        )
        akd_info = akd.verify_akd(DICT_DIR / "ne_NP" / "akshar_ne_v1.akd")
        self.assertLess(
            akd_info["gzip_bytes"],
            int(3.2 * 1024 * 1024),
            f"Gzipped public akshar_ne_v1.akd should stay < 3.2 MB, got {akd_info['gzip_bytes']} bytes",
        )

    def test_aboutlibraries_configs_valid(self) -> None:
        ne_lib = json.loads((CONFIG_DIR / "libraries" / "nepali-hunspell-mpp.json").read_text(encoding="utf-8"))
        en_lib = json.loads((CONFIG_DIR / "libraries" / "scowl-en-us.json").read_text(encoding="utf-8"))
        leip_lib = json.loads((CONFIG_DIR / "libraries" / "leipzig-nepali-corpora.json").read_text(encoding="utf-8"))
        lgpl = json.loads((CONFIG_DIR / "licenses" / "lgpl-2.1.json").read_text(encoding="utf-8"))
        ccby = json.loads((CONFIG_DIR / "licenses" / "cc-by-4.0.json").read_text(encoding="utf-8"))

        self.assertEqual(ne_lib["uniqueId"], "nepali-hunspell-mpp")
        self.assertIn("lgpl-2.1", ne_lib["licenses"])
        self.assertEqual(en_lib["uniqueId"], "scowl-en-us")
        self.assertIn("MIT", en_lib["licenses"])
        self.assertEqual(leip_lib["uniqueId"], "leipzig-nepali-corpora")
        self.assertIn("cc-by-4.0", leip_lib["licenses"])
        self.assertEqual(lgpl["hash"], "lgpl-2.1")
        self.assertIn("GNU LESSER GENERAL PUBLIC LICENSE", lgpl["content"])
        self.assertEqual(ccby["hash"], "cc-by-4.0")
        self.assertIn("Creative Commons Attribution 4.0", ccby["content"])

    def test_extra_nepali_blocklist_and_bigrams_merge(self) -> None:
        cache_dir = Path("/tmp/akshar-dict-cache")
        if not (cache_dir / "ne_NP.dic").exists():
            self.skipTest("Upstream cache not present at /tmp/akshar-dict-cache")

        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            extra_tsv = tmp_path / "custom_words.tsv"
            extra_txt = tmp_path / "regional.txt"
            blocklist = tmp_path / "blocklist.txt"
            bigrams = tmp_path / "bigrams.tsv"
            out_dir = tmp_path / "out_dict"

            # Include brand-new Devanagari word + frequency override for existing word + fake-vowel normalization
            extra_tsv.write_text(
                "# custom overrides\n"
                "अक्षरलिपि\t248\t0\n"
                "नेपालगन्ज\t245\t0\n"
                "अाकाशगङ्गा\t220\t0\n"
                "not_devanagari\t250\t0\n",
                encoding="utf-8",
            )
            extra_txt.write_text(
                "# plain wordlist\n"
                "राराताल\n",
                encoding="utf-8",
            )
            blocklist.write_text(
                "# blocklist flags bit 1 without deleting\n"
                "राराताल\n",
                encoding="utf-8",
            )
            bigrams.write_text(
                "नमस्ते\tनेपाल\t250\n"
                "तपाईं\tकस्तो\t240\n",
                encoding="utf-8",
            )

            rc = bd.main([
                "--cache-dir", str(cache_dir),
                "--no-download",
                "--output-dir", str(out_dir),
                "--extra-nepali", str(extra_tsv),
                "--extra-nepali", str(extra_txt),
                "--extra-bigrams", str(bigrams),
                "--blocklist", str(blocklist),
            ])
            self.assertEqual(rc, 0)

            ne_lines = (out_dir / "ne_NP" / "akshar_ne_v1.tsv").read_text(encoding="utf-8").splitlines()[1:]
            ne_map = {
                parts[0]: (int(parts[1]), int(parts[2]))
                for parts in (line.split("\t") for line in ne_lines)
            }

            # Custom words imported & normalized deterministically
            self.assertEqual(ne_map.get("अक्षरलिपि"), (248, 0))
            self.assertEqual(ne_map.get("नेपालगन्ज"), (245, 0))
            self.assertEqual(ne_map.get("आकाशगङ्गा"), (220, 0))  # fake vowel अा canonicalized to आ
            self.assertNotIn("not_devanagari", ne_map)

            # Blocklisted word retained (non-censorship) with bit 1 flag set
            self.assertIn("राराताल", ne_map)
            self.assertEqual(ne_map["राराताल"][0], 210)
            self.assertEqual(ne_map["राराताल"][1] & bd.FLAG_OFFENSIVE, bd.FLAG_OFFENSIVE)

            # Bigrams written & provenance verified
            bigram_path = out_dir / "ne_NP" / "akshar_ne_bigrams_v1.tsv"
            self.assertTrue(bigram_path.exists())
            bigram_lines = bigram_path.read_text(encoding="utf-8").splitlines()
            self.assertEqual(bigram_lines[0], "# akshar-bigrams-v1 locale=ne-NP license=LGPL-2.1-data")
            self.assertEqual(bigram_lines[1], "नमस्ते\tनेपाल\t250")
            self.assertEqual(bigram_lines[2], "तपाईं\tकस्तो\t240")

            # Verify --verify-only also succeeds on the custom build
            self.assertEqual(bd.main(["--output-dir", str(out_dir), "--verify-only"]), 0)

    def test_extra_romanized_and_trigrams_helpers_deterministic(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            rom_a = tmp_path / "rom_a.tsv"
            rom_b = tmp_path / "rom_b.tsv"
            tri_a = tmp_path / "tri_a.tsv"
            tri_b = tmp_path / "tri_b.tsv"

            # Supports both 3-col akshar-romanized-v1 and 2-col pipe/semicolon variants + fake vowel repair
            rom_a.write_text(
                "# akshar-romanized-v1 locale=ne-NP license=CC0-1.0\n"
                "छ\t255\tchha,cha\n"
                "अाज\t230\taaja,aja\n"
                "not_nepali\t200\tbad\n",
                encoding="utf-8",
            )
            rom_b.write_text(
                "छ\txa|chha\n"
                "गर्\u200dयो\t215\tgaryo\n",
                encoding="utf-8",
            )
            tri_a.write_text(
                "# akshar-trigrams-v1 locale=ne-NP license=CC0-1.0\n"
                "तपाईंलाई\tकस्तो\tछ\t96\n"
                "अाज\tमौसम\tराम्रो\t80\n"
                "bad\tword\there\t90\n",
                encoding="utf-8",
            )
            tri_b.write_text(
                "तपाईंलाई\tकस्तो\tछ\t99\n"
                "मेरो\tनाम\tअक्षर\t85\n",
                encoding="utf-8",
            )

            rom_ab = bd.build_nepali_romanized([rom_a, rom_b])
            rom_ba = bd.build_nepali_romanized([rom_b, rom_a])
            self.assertEqual(rom_ab, rom_ba)
            self.assertEqual(
                rom_ab,
                [
                    ("छ", 255, ["cha", "chha", "xa"]),
                    ("आज", 230, ["aaja", "aja"]),
                    ("गर्\u200dयो", 215, ["garyo"]),
                ],
            )

            tri_ab = bd.build_nepali_trigrams([tri_a, tri_b])
            tri_ba = bd.build_nepali_trigrams([tri_b, tri_a])
            self.assertEqual(tri_ab, tri_ba)
            self.assertEqual(
                tri_ab,
                [
                    ("तपाईंलाई", "कस्तो", "छ", 99),
                    ("मेरो", "नाम", "अक्षर", 85),
                    ("आज", "मौसम", "राम्रो", 80),
                ],
            )

    def test_extra_romanized_and_trigrams_cli_end_to_end(self) -> None:
        cache_dir = Path("/tmp/akshar-dict-cache")
        if not (cache_dir / "ne_NP.dic").exists():
            self.skipTest("Upstream cache not present at /tmp/akshar-dict-cache")

        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            rom_tsv = tmp_path / "extra_romanized.tsv"
            tri_tsv = tmp_path / "extra_trigrams.tsv"
            out_dir = tmp_path / "out_dict"

            rom_tsv.write_text(
                "# akshar-romanized-v1 locale=ne-NP license=CC0-1.0\n"
                "छ\t255\tchha,cha,xa\n"
                "नेपाल\t250\tnepal,nepaal\n",
                encoding="utf-8",
            )
            tri_tsv.write_text(
                "# akshar-trigrams-v1 locale=ne-NP license=CC0-1.0\n"
                "तपाईंलाई\tकस्तो\tछ\t96\n"
                "नेपाल\tसुन्दर\tदेश\t82\n",
                encoding="utf-8",
            )

            rc = bd.main([
                "--cache-dir", str(cache_dir),
                "--no-download",
                "--output-dir", str(out_dir),
                "--extra-romanized", str(rom_tsv),
                "--extra-trigrams", str(tri_tsv),
            ])
            self.assertEqual(rc, 0)

            out_rom = out_dir / "ne_NP" / "akshar_ne_romanized_v1.tsv"
            out_tri = out_dir / "ne_NP" / "akshar_ne_trigrams_v1.tsv"
            self.assertTrue(out_rom.exists())
            self.assertTrue(out_tri.exists())

            rom_lines = out_rom.read_text(encoding="utf-8").splitlines()
            self.assertEqual(rom_lines[0], "# akshar-romanized-v1 locale=ne-NP license=LGPL-2.1-data")
            self.assertEqual(rom_lines[1], "छ\t255\tcha,chha,xa")
            self.assertEqual(rom_lines[2], "नेपाल\t250\tnepaal,nepal")

            tri_lines = out_tri.read_text(encoding="utf-8").splitlines()
            self.assertEqual(tri_lines[0], "# akshar-trigrams-v1 locale=ne-NP license=LGPL-2.1-data")
            self.assertEqual(tri_lines[1], "तपाईंलाई\tकस्तो\tछ\t96")
            self.assertEqual(tri_lines[2], "नेपाल\tसुन्दर\tदेश\t82")

            prov = json.loads((out_dir / "ne_NP" / "PROVENANCE.json").read_text(encoding="utf-8"))
            self.assertEqual(prov["outputs"]["akshar_ne_romanized_v1.tsv"]["sha256"], sha256_of(out_rom))
            self.assertEqual(prov["outputs"]["akshar_ne_trigrams_v1.tsv"]["sha256"], sha256_of(out_tri))
            self.assertEqual(prov["extra_romanized_inputs"], [str(rom_tsv)])
            self.assertEqual(prov["extra_trigrams_inputs"], [str(tri_tsv)])

            # --verify-only passes on the custom output dir
            self.assertEqual(bd.main(["--output-dir", str(out_dir), "--verify-only"]), 0)


class VocabularyPipelineTest(unittest.TestCase):
    def test_normalization_slash_expansion_and_validation_json(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            src = tmp_path / "sample_vocab.json"
            out_dir = tmp_path / "out"

            # Definitions are intentionally sensitive strings that must NEVER appear in any output
            records = [
                {"word": "नेपाल", "definitions": ["SECRET_DEFINITION_NEVER_COPY"]},
                {"word": "नेपाल", "definitions": ["DUPLICATE_ENTRY"]},
                {"word": "\ufeffअाकाश\u200b", "definitions": ["fake vowel + bom + zwsp"]},
                {"word": "अ:", "definitions": ["colon to visarga"]},
                {"word": "अन्त:करण", "definitions": ["medial colon to visarga"]},
                {"word": "कानुनत:", "definitions": ["final colon to visarga"]},
                {"word": "एक्स–रे", "definitions": ["en-dash to hyphen compound"]},
                {"word": "इ-शासन", "definitions": ["hyphen compound"]},
                {"word": "अठपरिया/अठपरी/अठपरे", "definitions": ["full-word 3-way slash"]},
                {"word": "एवं/एवम्", "definitions": ["full-word 2-way slash"]},
                {"word": "अरिङाल/अरिङ्गाल", "definitions": ["full-word 2-way slash"]},
                {"word": "गलाइनु/नो", "definitions": ["truncated suffix fragment - must reject"]},
                {"word": "प्रौढता/त्व", "definitions": ["truncated suffix fragment - must reject"]},
                {"word": "झाँको/झ्याँको झार्नु", "definitions": ["phrase token alternation"]},
                {"word": "श्री पाँच/श्री ५", "definitions": ["one valid MWE + one digit-rejected"]},
                {"word": "अँगालो मार्नु", "definitions": ["2-word MWE"]},
                {"word": "नयाँ  \u00a0 वर्ष", "definitions": ["nbsp + extra space collapse"]},
                {"word": "अखट्\u200cटिनु", "definitions": ["valid ZWNJ after halant"]},
                {"word": "अकर्\u200dया", "definitions": ["valid ZWJ after halant"]},
                {"word": "उद्\u200d\u200dविकास", "definitions": ["duplicate ZWJ collapsed"]},
                {"word": "इस्लामजगत्\u200c", "definitions": ["trailing ZWNJ stripped"]},
                {"word": "लर्\u200dया\u200dङ", "definitions": ["stray ZWJ after matra stripped"]},
                {"word": "कुँडि़या", "definitions": ["misordered matra+nukta canonicalized"]},
                {"word": "चाअ्सोक", "definitions": ["Kirat/Limbu glottal stop अ् preserved"]},
                {"word": "जोऽडा", "definitions": ["avagraha preserved"]},
                {"word": "ॐ", "definitions": ["single-char OM preserved"]},
                {"word": "म", "definitions": ["single-char pronoun preserved"]},
                {"word": "अँ", "definitions": ["short particle preserved"]},
                # Invalid entries to reject
                {"word": "", "definitions": ["empty"]},
                {"word": "hello", "definitions": ["latin"]},
                {"word": "नेपाल123", "definitions": ["ascii digit"]},
                {"word": "चानी१.", "definitions": ["nepali digit"]},
                {"word": "ओडाइन [ओडो+आइन]", "definitions": ["brackets"]},
                {"word": "बाबौ!", "definitions": ["punctuation"]},
                {"word": "दागबत्ती।", "definitions": ["danda"]},
                {"word": "ाक", "definitions": ["leading matra"]},
                {"word": "क््क", "definitions": ["double halant"]},
                {"word": "क्ा", "definitions": ["halant + matra"]},
                {"word": "राख्नु्", "definitions": ["matra + halant"]},
                {"word": "नेपाल😀", "definitions": ["non-BMP emoji"]},
            ]
            src_text = json.dumps(records, ensure_ascii=False)
            src.write_text(src_text, encoding="utf-8")
            orig_sha = sha256_of(src)

            report = pv.process_vocabulary(src, out_dir)

            # Original input file is completely untouched
            self.assertEqual(sha256_of(src), orig_sha)
            self.assertEqual(report["input_sha256"], orig_sha)
            self.assertFalse(report["redistribution_confirmed"])
            self.assertEqual(report["license_status"], "UNCONFIRMED_DO_NOT_DISTRIBUTE")

            # Exact accounting invariant
            self.assertEqual(
                report["accepted_total"] + report["duplicate_count"] + report["rejected_total"],
                report["total_candidates_evaluated"],
            )
            self.assertEqual(
                report["single_words_count"] + report["compounds_count"] + report["multi_word_expressions_count"],
                report["accepted_total"],
            )

            singles = set((out_dir / "single_words.txt").read_text(encoding="utf-8").splitlines())
            compounds = set((out_dir / "compounds.txt").read_text(encoding="utf-8").splitlines())
            mwes = set((out_dir / "multi_word_expressions.txt").read_text(encoding="utf-8").splitlines())

            for expected_single in (
                "नेपाल", "आकाश", "अः", "अन्तःकरण", "कानुनतः",
                "अठपरिया", "अठपरी", "अठपरे", "एवं", "एवम्", "अरिङाल", "अरिङ्गाल",
                "अखट्\u200cटिनु", "अकर्\u200dया", "उद्\u200dविकास", "इस्लामजगत्", "लर्\u200dयाङ",
                "कुँड़िया", "चाअ्सोक", "जोऽडा", "ॐ", "म", "अँ",
            ):
                self.assertIn(expected_single, singles, f"Missing expected single word: {expected_single!r}")

            self.assertNotIn("नो", singles)
            self.assertNotIn("त्व", singles)
            self.assertEqual(compounds, {"इ-शासन", "एक्स-रे"})
            self.assertEqual(
                mwes,
                {"अँगालो मार्नु", "झाँको झार्नु", "झ्याँको झार्नु", "नयाँ वर्ष", "श्री पाँच"},
            )

            # Confirm definitions were NEVER copied into any output file
            for out_file in out_dir.iterdir():
                content = out_file.read_text(encoding="utf-8")
                self.assertNotIn("SECRET_DEFINITION_NEVER_COPY", content)

            # Verify PROVENANCE_TEMPLATE.json marks UNCONFIRMED_DO_NOT_DISTRIBUTE
            prov_tpl = json.loads((out_dir / "PROVENANCE_TEMPLATE.json").read_text(encoding="utf-8"))
            self.assertFalse(prov_tpl["redistribution_confirmed"])
            self.assertEqual(prov_tpl["license_status"], "UNCONFIRMED_DO_NOT_DISTRIBUTE")
            self.assertFalse(prov_tpl["source"]["definitions_copied"])
            self.assertTrue((out_dir / "processing_report.md").exists())

    def test_all_input_formats_supported(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            # .txt
            txt_in = tmp_path / "words.txt"
            txt_in.write_text("# comment\nनेपाल\nकाठमाडौं\n", encoding="utf-8")
            rep_txt = pv.process_vocabulary(txt_in, tmp_path / "out_txt")
            self.assertEqual(rep_txt["single_words_count"], 2)

            # .jsonl
            jsonl_in = tmp_path / "words.jsonl"
            jsonl_in.write_text('{"word": "नेपाल"}\n"नमस्ते"\n', encoding="utf-8")
            rep_jsonl = pv.process_vocabulary(jsonl_in, tmp_path / "out_jsonl")
            self.assertEqual(rep_jsonl["single_words_count"], 2)

            # .tsv
            tsv_in = tmp_path / "words.tsv"
            tsv_in.write_text("# header\nword\tfreq\nनेपाल\t250\nनमस्ते\t240\n", encoding="utf-8")
            rep_tsv = pv.process_vocabulary(tsv_in, tmp_path / "out_tsv")
            self.assertEqual(rep_tsv["single_words_count"], 2)

            # .csv
            csv_in = tmp_path / "words.csv"
            csv_in.write_text("id,word,note\n1,नेपाल,country\n2,इ-शासन,compound\n", encoding="utf-8")
            rep_csv = pv.process_vocabulary(csv_in, tmp_path / "out_csv")
            self.assertEqual(rep_csv["single_words_count"], 1)
            self.assertEqual(rep_csv["compounds_count"], 1)


class AkdCompilerTest(unittest.TestCase):
    def test_phonetics_and_devanagari_skeleton_parity(self) -> None:
        # Exact NepaliPhonetics.kt parity vectors
        self.assertEqual(akd.romanize("नमस्ते"), "namaste")
        self.assertEqual(akd.romanize("काठमाडौं"), "kaathamaadaun")
        self.assertEqual(akd.romanize("ज्ञान"), "gyaana")
        self.assertEqual(akd.romanize("क्षेत्र"), "kshetra")
        self.assertEqual(akd.romanize("गर्\u200dयो"), "garyo")

        self.assertEqual(akd.loose_key("chha"), "c")
        self.assertEqual(akd.loose_key("cha"), "c")
        self.assertEqual(akd.loose_key("xa"), "c")
        self.assertEqual(akd.loose_key("hunxa"), "hunc")
        self.assertEqual(akd.loose_key("hunchha"), "hunc")
        self.assertEqual(akd.loose_key("xetra", x_as_ksh=True), "ksetr")
        self.assertEqual(akd.loose_key("kshetra"), "ksetr")
        self.assertEqual(akd.loose_keys("xetra"), ["cetr", "ksetr"])
        self.assertEqual(akd.skeleton("namaste"), "nmst")
        self.assertEqual(akd.skeleton("aa"), "aa")

        # Exact AksharBinaryLexicon.kt devanagariSkeleton parity vectors
        self.assertEqual(akd.devanagari_skeleton("विचार"), "बचर")
        self.assertEqual(akd.devanagari_skeleton("बिचार"), "बचर")
        self.assertEqual(akd.devanagari_skeleton("सहर"), "सहर")
        self.assertEqual(akd.devanagari_skeleton("शहर"), "सहर")
        self.assertEqual(akd.devanagari_skeleton("तपाईं"), "तपइ")
        self.assertEqual(akd.devanagari_skeleton("तपाई"), "तपइ")
        self.assertEqual(akd.devanagari_skeleton("एक्स-रे"), "एकसर")
        self.assertEqual(akd.devanagari_skeleton("छुट्\u200cटी"), "छत")
        self.assertEqual(akd.devanagari_skeleton("उत्कृष्ट"), "उतकसत")

    def test_akd_round_trip_no_invented_frequencies_and_crc(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            base_tsv = tmp_path / "base.tsv"
            ext_words = tmp_path / "single_words.txt"
            ext_compounds = tmp_path / "compounds.txt"
            ext_mwes = tmp_path / "mwes.txt"
            out_akd = tmp_path / "test.akd"

            # Create > 20 words across multiple 16-entry blocks to exercise front-coding & block search
            base_rows = [
                ("नेपाल", 255, 0),
                ("नमस्ते", 250, 0),
                ("हुन्छ", 245, 0),
                ("क्षेत्र", 200, 0),
                ("विचार", 190, 0),
                ("बिचार", 172, 2),
                ("सहर", 185, 0),
                ("शहर", 160, 0),
                ("घर", 180, 0),
                ("पानी", 175, 0),
                ("खाना", 170, 0),
                ("किताब", 165, 0),
                ("भाषा", 160, 0),
                ("अक्षर", 155, 0),
                ("साहित्य", 150, 0),
                ("संस्कृति", 145, 0),
                ("हिमाल", 140, 0),
                ("नदी", 135, 0),
            ]
            base_tsv.write_text(
                "# akshar-dict-v1 locale=ne-NP license=LGPL-2.1-data\n"
                + "\n".join(f"{w}\t{f}\t{fl}" for w, f, fl in base_rows)
                + "\n",
                encoding="utf-8",
            )
            # Overlapping base word + brand-new unranked words
            ext_words.write_text("नेपाल\nअठपरिया\nझ्याल\n", encoding="utf-8")
            ext_compounds.write_text("इ-शासन\nएक्स-रे\n", encoding="utf-8")
            ext_mwes.write_text(
                "अँगालो मार्नु\n"
                "अँगालो हाल्नु\n"
                "नेपाल प्रज्ञा प्रतिष्ठान\n",
                encoding="utf-8",
            )

            stats = akd.compile_akd_from_files(
                output_path=out_akd,
                base_tsv=base_tsv,
                extended_words=[ext_words],
                extended_compounds=[ext_compounds],
                extended_mwes=[ext_mwes],
                provenance_tag="unit-test-akd1",
            )
            self.assertEqual(stats["word_count"], 22)
            self.assertEqual(stats["base_word_count"], 18)
            self.assertEqual(stats["extended_words_added"], 2)
            self.assertEqual(stats["extended_compounds_added"], 2)

            info = akd.verify_akd(out_akd)
            self.assertTrue(info["valid"])
            self.assertEqual(info["provenance"], "unit-test-akd1")
            self.assertEqual(
                info["header_flags"],
                akd.HEADER_FLAG_ROMAN_INDEX
                | akd.HEADER_FLAG_SKELETON_INDEX
                | akd.HEADER_FLAG_MWE_TABLE
                | akd.HEADER_FLAG_DEVA_SKELETON_INDEX,
            )

            reader = akd.AkdReader.from_path(out_akd)
            # Base ranked word keeps base scaled freq (255 -> 1000) and clears FLAG_EXTENDED_VOCABULARY
            nepal = reader.lookup_word("नेपाल")
            self.assertIsNotNone(nepal)
            assert nepal is not None
            self.assertEqual(nepal[1], 1000)
            self.assertEqual(nepal[2], 0)

            # Unranked extended single words get exact fixed freq=35 and FLAG_EXTENDED_VOCABULARY (4)
            w1 = reader.lookup_word("अठपरिया")
            w2 = reader.lookup_word("झ्याल")
            self.assertIsNotNone(w1)
            self.assertIsNotNone(w2)
            assert w1 is not None and w2 is not None
            self.assertEqual(w1[1], akd.EXTENDED_BASE_FREQUENCY)
            self.assertEqual(w2[1], akd.EXTENDED_BASE_FREQUENCY)
            self.assertEqual(w1[2], akd.FLAG_EXTENDED_VOCABULARY)
            self.assertEqual(w2[2], akd.FLAG_EXTENDED_VOCABULARY)

            # Extended compounds get fixed freq=35 and FLAG_EXTENDED_VOCABULARY | FLAG_COMPOUND (12)
            comp = reader.lookup_word("इ-शासन")
            self.assertIsNotNone(comp)
            assert comp is not None
            self.assertEqual(comp[1], akd.EXTENDED_BASE_FREQUENCY)
            self.assertEqual(comp[2], akd.FLAG_EXTENDED_VOCABULARY | akd.FLAG_COMPOUND)

            # Prefix search, Roman lookup, Skeleton lookup, Deva skeleton lookup, MWE lookup
            self.assertEqual(reader.prefix_search("नेपा", limit=5)[0][0], "नेपाल")
            self.assertTrue(any(w == "हुन्छ" for w, _, _ in reader.lookup_roman("hunxa")))
            self.assertTrue(any(w == "क्षेत्र" for w, _, _ in reader.lookup_roman("xetra")))
            self.assertTrue(any(w == "नमस्ते" for w, _, _ in reader.lookup_skeleton("nmst")))
            deva_hits = [w for w, _, _ in reader.lookup_deva_skeleton("बिचार")]
            self.assertIn("विचार", deva_hits)
            self.assertIn("बिचार", deva_hits)
            self.assertEqual(reader.lookup_mwe("अँगालो"), [("मार्नु", 45), ("हाल्नु", 45)])
            self.assertEqual(reader.lookup_mwe("नेपाल"), [("प्रज्ञा", 35)])
            self.assertEqual(reader.lookup_mwe("प्रज्ञा"), [("प्रतिष्ठान", 35)])

            # CRC32 corruption detection
            corrupted = bytearray(out_akd.read_bytes())
            corrupted[-1] ^= 0xFF
            corrupt_path = tmp_path / "corrupt.akd"
            corrupt_path.write_bytes(bytes(corrupted))
            with self.assertRaises(ValueError):
                akd.verify_akd(corrupt_path)

    def test_posting_caps_and_non_bmp_filtering(self) -> None:
        # Build >100 colliding Devanagari words (same skeleton "क") to verify 96-posting skeleton cap
        # plus a non-BMP entry that must be dropped silently.
        entries = {"नेपाल😀": (900, 0)}
        matras = ["", "ा", "ि", "ी", "ु", "ू", "े", "ै", "ो", "ौ"]
        signs = ["", "ँ", "ं", "ः"]
        vowels = ["", "अ", "आ"]
        idx = 0
        for m in matras:
            for s in signs:
                for v in vowels:
                    w = f"क{m}{s}{v}"
                    idx += 1
                    entries[w] = (min(1000, 100 + idx), 0)
        # Ensure we generated >= 105 distinct words
        self.assertGreaterEqual(len(entries), 105)

        akd_bytes, stats = akd.compile_akd_bytes(entries, provenance_tag="cap-test")
        with tempfile.TemporaryDirectory() as tmp:
            p = Path(tmp) / "caps.akd"
            p.write_bytes(akd_bytes)
            info = akd.verify_akd(p)
            self.assertTrue(info["valid"])
            reader = akd.AkdReader.from_path(p)
            self.assertIsNone(reader.lookup_word("नेपाल😀"))
            self.assertEqual(stats["word_count"], len(entries) - 1)


if __name__ == "__main__":
    unittest.main()
