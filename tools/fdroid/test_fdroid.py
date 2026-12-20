#!/usr/bin/env python3
# Copyright (C) 2026 The Akshar Contributors
# SPDX-License-Identifier: Apache-2.0
"""Unit tests for Akshar F-Droid compliance validator, pure-FOSS dict mode, and repo builder."""

from __future__ import annotations

import json
import shutil
import sys
import tempfile
import unittest
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(REPO_ROOT / "tools" / "fdroid"))
sys.path.insert(0, str(REPO_ROOT / "tools" / "dict-pipeline"))

import build_dictionaries  # noqa: E402
import build_pages_repo  # noqa: E402
import validate_fdroid  # noqa: E402


class TestFdroidComplianceAndRepoBuilder(unittest.TestCase):
    def test_real_repository_passes_all_fdroid_compliance_checks(self) -> None:
        errors = validate_fdroid.validate_repo(REPO_ROOT)
        self.assertEqual(errors, [], f"F-Droid compliance errors: {errors}")

    def test_validator_catches_missing_dependencies_info_and_floris_fastlane_leak(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "app" / "src" / "main").mkdir(parents=True)
            (root / "gradle").mkdir(parents=True)
            (root / "fdroid" / "metadata").mkdir(parents=True)
            (root / ".github" / "workflows").mkdir(parents=True)
            (root / "fastlane" / "obtainium").mkdir(parents=True)

            (root / "app" / "build.gradle.kts").write_text("configure<ApplicationExtension> {}\n", encoding="utf-8")
            (root / "gradle" / "libs.versions.toml").write_text("gms = \"com.google.android.gms:play-services\"\n", encoding="utf-8")
            (root / "app" / "src" / "main" / "AndroidManifest.xml").write_text(
                '<manifest><uses-permission android:name="android.permission.INTERNET" /></manifest>',
                encoding="utf-8",
            )
            for loc in ("en-US", "ne-NP"):
                ldir = root / "fastlane" / "metadata" / "android" / loc
                (ldir / "changelogs").mkdir(parents=True)
                (ldir / "images" / "phoneScreenshots").mkdir(parents=True)
                (ldir / "title.txt").write_text("FlorisBoard\n", encoding="utf-8")
                (ldir / "short_description.txt").write_text("Has trailing dot.\n", encoding="utf-8")
                (ldir / "full_description.txt").write_text("Short", encoding="utf-8")
                (ldir / "changelogs" / "7.txt").write_text("No channel tag", encoding="utf-8")
            (root / "fastlane" / "obtainium" / "stable.json").write_text(
                '{"id":"dev.patrickgold.florisboard","url":"https://github.com/florisboard/florisboard"}',
                encoding="utf-8",
            )
            (root / "fastlane" / "obtainium" / "preview.json").write_text(
                '{"id":"org.projectakshar.keyboard","url":"https://github.com/Rajsitaula/akshar"}',
                encoding="utf-8",
            )
            (root / "fdroid" / "metadata" / "org.projectakshar.keyboard.yml").write_text("License: MIT\n", encoding="utf-8")
            (root / ".github" / "workflows" / "fdroid-repo.yml").write_text("run: fdroid init\n", encoding="utf-8")

            errs = validate_fdroid.validate_repo(root)
            joined = "\n".join(errs)
            self.assertIn("includeInApk", joined)
            self.assertIn("com.google.android.gms", joined)
            self.assertIn("android.permission.INTERNET", joined)
            self.assertIn("legacy Floris branding", joined)
            self.assertIn("must not end with punctuation", joined)
            self.assertIn("ephemeral keystore", joined)

    def test_foss_only_dictionary_mode_excludes_unknown_license_headwords_and_is_reproducible(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            d1 = tmp_path / "run1"
            d2 = tmp_path / "run2"
            src_dict = REPO_ROOT / "app" / "src" / "main" / "assets" / "ime" / "dict"
            shutil.copytree(src_dict, d1)
            shutil.copytree(src_dict, d2)

            rc1 = build_dictionaries.main(["--rebuild-akd-only", "--foss-only", "--output-dir", str(d1)])
            rc2 = build_dictionaries.main(["--rebuild-akd-only", "--foss-only", "--output-dir", str(d2)])
            self.assertEqual(rc1, 0)
            self.assertEqual(rc2, 0)

            akd1 = (d1 / "ne_NP" / "akshar_ne_v1.akd").read_bytes()
            akd2 = (d2 / "ne_NP" / "akshar_ne_v1.akd").read_bytes()
            self.assertEqual(akd1, akd2, "Pure-FOSS AKD1 build must be byte-for-byte reproducible")

            prov = json.loads((d1 / "ne_NP" / "PROVENANCE.json").read_text(encoding="utf-8"))
            self.assertEqual(prov["outputs"]["akshar_ne_v1.akd"]["entries"], 50000)
            self.assertTrue(prov["outputs"]["akshar_ne_v1.akd"]["foss_only"])
            self.assertNotIn("headword_only_vocabulary", prov["extended_akd_sources"])
            self.assertTrue(prov["extended_akd_sources"]["foss_only"])
            self.assertEqual(prov["extended_akd_sources"]["independent_corpus_calibration"]["license"], "CC-BY-4.0")

    def test_release_channel_classification_and_landing_page_rendering(self) -> None:
        self.assertEqual(build_pages_repo.classify_release_channel("0.7.0-alpha.1"), "Alpha")
        self.assertEqual(build_pages_repo.classify_release_channel("0.8.0-beta.2"), "Beta")
        self.assertEqual(build_pages_repo.classify_release_channel("1.0.0-rc.1"), "Beta")
        self.assertEqual(build_pages_repo.classify_release_channel("1.0.0"), "Stable")

        fp = "AB" * 32
        html_doc = build_pages_repo.render_landing_html(
            repo_url="https://rajsitaula.github.io/akshar/fdroid/repo",
            fingerprint_hex=fp,
            releases=[
                {
                    "tag": "v0.7.0-alpha.1",
                    "version": "0.7.0-alpha.1",
                    "channel": "Alpha",
                    "filename": "akshar-v0.7.0-alpha.1-offline-release.apk",
                    "sha256": "3b0444b711404f13be0af859d0b9a381a424ac168e4809c4bf4253b288d3c01f",
                }
            ],
        )
        self.assertIn("fdroidrepos://rajsitaula.github.io/akshar/fdroid/repo?fingerprint=" + fp, html_doc)
        self.assertIn("AB:AB:AB", html_doc)
        self.assertIn("Alpha", html_doc)
        self.assertIn("org.projectakshar.keyboard", html_doc)


if __name__ == "__main__":
    unittest.main()
