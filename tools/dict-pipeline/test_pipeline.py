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
        prov_path = ne_dir / "PROVENANCE.json"
        readme_path = ne_dir / "README_ne_NP.txt"
        license_path = ne_dir / "LICENSE_LGPL-2.1.txt"

        for p in (tsv_path, prov_path, readme_path, license_path):
            self.assertTrue(p.exists(), f"Expected required file to exist: {p}")

        prov = json.loads(prov_path.read_text(encoding="utf-8"))
        self.assertEqual(prov["license"], "LGPL-2.1")
        self.assertTrue(prov["provisional_frequencies"])
        self.assertEqual(
            sha256_of(tsv_path),
            prov["outputs"]["akshar_ne_v1.tsv"]["sha256"],
            "akshar_ne_v1.tsv SHA-256 must match PROVENANCE.json",
        )
        self.assertEqual(
            sha256_of(readme_path),
            prov["outputs"]["README_ne_NP.txt"]["sha256"],
        )
        self.assertEqual(
            sha256_of(license_path),
            prov["outputs"]["LICENSE_LGPL-2.1.txt"]["sha256"],
        )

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

    def test_total_asset_size_under_4mb(self) -> None:
        total_bytes = sum(p.stat().st_size for p in DICT_DIR.rglob("*") if p.is_file())
        self.assertLess(
            total_bytes,
            4 * 1024 * 1024,
            f"Uncompressed dict assets should stay < 4 MB, got {total_bytes} bytes",
        )

    def test_aboutlibraries_configs_valid(self) -> None:
        ne_lib = json.loads((CONFIG_DIR / "libraries" / "nepali-hunspell-mpp.json").read_text(encoding="utf-8"))
        en_lib = json.loads((CONFIG_DIR / "libraries" / "scowl-en-us.json").read_text(encoding="utf-8"))
        lgpl = json.loads((CONFIG_DIR / "licenses" / "lgpl-2.1.json").read_text(encoding="utf-8"))

        self.assertEqual(ne_lib["uniqueId"], "nepali-hunspell-mpp")
        self.assertIn("lgpl-2.1", ne_lib["licenses"])
        self.assertEqual(en_lib["uniqueId"], "scowl-en-us")
        self.assertIn("MIT", en_lib["licenses"])
        self.assertEqual(lgpl["hash"], "lgpl-2.1")
        self.assertIn("GNU LESSER GENERAL PUBLIC LICENSE", lgpl["content"])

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


if __name__ == "__main__":
    unittest.main()
