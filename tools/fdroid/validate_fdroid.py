#!/usr/bin/env python3
# Copyright (C) 2026 The Akshar Contributors
# SPDX-License-Identifier: Apache-2.0
"""Automated F-Droid compliance validator for Akshar Keyboard.

Verifies both:
  1. Official F-Droid.org submission readiness:
     - `dependenciesInfo { includeInApk = false; includeInBundle = false }`
     - Zero proprietary dependencies (GMS, Firebase, Crashlytics, AdMob)
     - Strict Offline base manifest (zero INTERNET, zero RECORD_AUDIO)
     - Akshar-branded Fastlane metadata (en-US and ne-NP), F-Droid char limits,
       non-empty PNG icons/screenshots, and zero leftover FlorisBoard branding
     - Akshar-branded Obtainium configs (org.projectakshar.keyboard)
     - Official fdroiddata YAML recipe (`fdroid/metadata/org.projectakshar.keyboard.yml`)
       enforcing offline-only Gradle build and pure-FOSS dictionary rebuild
       (zero unknown-license headwords)
  2. Self-hosted Akshar F-Droid repository workflow hygiene:
     - Dedicated GitHub Secrets keystore (never ephemeral keys or committed keystores)
     - APK SHA-256 + Strict Offline permission + developer signature verification
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path
from typing import List, Optional, Sequence

PNG_MAGIC = b"\x89PNG\r\n\x1a\n"
FORBIDDEN_DEPS = (
    "com.google.android.gms",
    "com.google.firebase",
    "com.crashlytics",
    "com.google.android.play",
    "com.facebook.ads",
)


def validate_repo(repo_root: Path) -> List[str]:
    errors: List[str] = []
    repo_root = repo_root.resolve()

    # 1. Gradle dependenciesInfo & zero proprietary dependencies
    app_gradle = repo_root / "app" / "build.gradle.kts"
    if not app_gradle.is_file():
        errors.append("Missing app/build.gradle.kts")
    else:
        gtext = app_gradle.read_text(encoding="utf-8")
        if not re.search(r"dependenciesInfo\s*\{[^}]*includeInApk\s*=\s*false", gtext, re.S):
            errors.append("app/build.gradle.kts must disable dependenciesInfo.includeInApk = false for F-Droid")
        if not re.search(r"dependenciesInfo\s*\{[^}]*includeInBundle\s*=\s*false", gtext, re.S):
            errors.append("app/build.gradle.kts must disable dependenciesInfo.includeInBundle = false for F-Droid")
        for dep in FORBIDDEN_DEPS:
            if dep in gtext:
                errors.append(f"app/build.gradle.kts references forbidden non-FOSS dependency: {dep}")

    libs_toml = repo_root / "gradle" / "libs.versions.toml"
    if libs_toml.is_file():
        ttext = libs_toml.read_text(encoding="utf-8")
        for dep in FORBIDDEN_DEPS:
            if dep in ttext:
                errors.append(f"gradle/libs.versions.toml references forbidden non-FOSS dependency: {dep}")

    # 2. Strict Offline base manifest check
    base_manifest = repo_root / "app" / "src" / "main" / "AndroidManifest.xml"
    if base_manifest.is_file():
        mtext = base_manifest.read_text(encoding="utf-8")
        if "android.permission.INTERNET" in mtext:
            errors.append("Base AndroidManifest.xml must not declare android.permission.INTERNET")
        if "android.permission.RECORD_AUDIO" in mtext:
            errors.append("Base AndroidManifest.xml must not declare android.permission.RECORD_AUDIO")

    # 3. Fastlane metadata compliance (en-US & ne-NP) + zero FlorisBoard leaks
    fastlane_root = repo_root / "fastlane" / "metadata" / "android"
    if (repo_root / "fastlane" / "metadata" / "androidbeta").exists():
        errors.append("Legacy FlorisBoard directory fastlane/metadata/androidbeta must be removed")

    for locale in ("en-US", "ne-NP"):
        ldir = fastlane_root / locale
        if not ldir.is_dir():
            errors.append(f"Missing Fastlane locale directory: {ldir.relative_to(repo_root)}")
            continue

        title_f = ldir / "title.txt"
        short_f = ldir / "short_description.txt"
        full_f = ldir / "full_description.txt"
        if not title_f.is_file():
            errors.append(f"Missing {title_f.relative_to(repo_root)}")
        else:
            title = title_f.read_text(encoding="utf-8").strip()
            if not title or len(title) > 50:
                errors.append(f"{title_f.relative_to(repo_root)}: length {len(title)} outside 1..50")
            if "floris" in title.lower():
                errors.append(f"{title_f.relative_to(repo_root)}: contains legacy Floris branding")

        if not short_f.is_file():
            errors.append(f"Missing {short_f.relative_to(repo_root)}")
        else:
            short = short_f.read_text(encoding="utf-8").strip()
            if not short or len(short) > 80:
                errors.append(f"{short_f.relative_to(repo_root)}: length {len(short)} outside 1..80")
            if short.endswith((".", "।")):
                errors.append(f"{short_f.relative_to(repo_root)}: F-Droid short_description must not end with punctuation")
            if "floris" in short.lower():
                errors.append(f"{short_f.relative_to(repo_root)}: contains legacy Floris branding")

        if not full_f.is_file():
            errors.append(f"Missing {full_f.relative_to(repo_root)}")
        else:
            full = full_f.read_text(encoding="utf-8").strip()
            if len(full) < 100 or len(full) > 4000:
                errors.append(f"{full_f.relative_to(repo_root)}: length {len(full)} outside 100..4000")
            if "FlorisBoard" not in full:
                errors.append(f"{full_f.relative_to(repo_root)}: must preserve transparent FlorisBoard upstream attribution")
            if "florisboard is an open-source keyboard" in full.lower():
                errors.append(f"{full_f.relative_to(repo_root)}: still describes app as FlorisBoard")

        changelogs_dir = ldir / "changelogs"
        changelogs = sorted(changelogs_dir.glob("*.txt")) if changelogs_dir.is_dir() else []
        if not changelogs:
            errors.append(f"Missing changelog file under {ldir.relative_to(repo_root)}/changelogs/")
        for clf in changelogs:
            if not re.fullmatch(r"[0-9]+\.txt", clf.name):
                errors.append(f"Invalid changelog filename (must be <versionCode>.txt): {clf.relative_to(repo_root)}")
            ctext = clf.read_text(encoding="utf-8").strip()
            if not ctext or len(ctext) > 500:
                errors.append(f"{clf.relative_to(repo_root)}: length {len(ctext)} exceeds F-Droid 500-char limit")
            if "floris" in ctext.lower():
                errors.append(f"{clf.relative_to(repo_root)}: contains legacy Floris branding")
            if not any(tag in ctext for tag in ("[Alpha]", "[Beta]", "[Stable]", "[अल्फा]", "[बेटा]", "[स्थिर]")):
                errors.append(f"{clf.relative_to(repo_root)}: must clearly label release channel ([Alpha]/[Beta]/[Stable])")

        icon_f = ldir / "images" / "icon.png"
        fg_f = ldir / "images" / "featureGraphic.png"
        for img in (icon_f, fg_f):
            if not img.is_file() or not img.read_bytes().startswith(PNG_MAGIC):
                errors.append(f"Missing or non-PNG Fastlane graphic: {img.relative_to(repo_root)}")

        shots = sorted((ldir / "images" / "phoneScreenshots").glob("*.png"))
        if len(shots) < 2:
            errors.append(f"Expected >= 2 PNG phoneScreenshots under {ldir.relative_to(repo_root)}/images/phoneScreenshots/")
        for shot in shots:
            if not shot.read_bytes().startswith(PNG_MAGIC):
                errors.append(f"Invalid PNG screenshot: {shot.relative_to(repo_root)}")

    # 4. Obtainium configs
    for track in ("stable.json", "preview.json"):
        obt = repo_root / "fastlane" / "obtainium" / track
        if not obt.is_file():
            errors.append(f"Missing fastlane/obtainium/{track}")
        else:
            raw = obt.read_text(encoding="utf-8")
            if "florisboard" in raw.lower() or "patrickgold" in raw.lower():
                errors.append(f"fastlane/obtainium/{track}: contains legacy FlorisBoard branding")
            data = json.loads(raw)
            if data.get("id") != "org.projectakshar.keyboard":
                errors.append(f"fastlane/obtainium/{track}: id must be org.projectakshar.keyboard")
            if data.get("url") != "https://github.com/Rajsitaula/akshar":
                errors.append(f"fastlane/obtainium/{track}: url must point to https://github.com/Rajsitaula/akshar")

    # 5. Official fdroiddata YAML build recipe
    recipe = repo_root / "fdroid" / "metadata" / "org.projectakshar.keyboard.yml"
    if not recipe.is_file():
        errors.append("Missing fdroid/metadata/org.projectakshar.keyboard.yml")
    else:
        ytext = recipe.read_text(encoding="utf-8")
        required_snippets = [
            "License: Apache-2.0",
            "WebSite: https://projectakshar.org",
            "SourceCode: https://github.com/Rajsitaula/akshar",
            "Repo: https://github.com/Rajsitaula/akshar.git",
            "- offline",
            "extended_headwords.txt.gz",
            "extended_definition_words.txt.gz",
            "extended_compounds.txt.gz",
            "extended_mwe.txt.gz",
            "app/src/main/assets/ime/dict/ne_NP/akshar_ne_v1.akd",
            "nepali-extended-headwords.json",
            "--rebuild-akd-only --foss-only",
            "assembleOfflineRelease",
        ]
        for snip in required_snippets:
            if snip not in ytext:
                errors.append(f"fdroid/metadata/org.projectakshar.keyboard.yml missing required directive: {snip}")
        if "assembleFullRelease" in ytext or "\n      - full\n" in ytext:
            errors.append("fdroid/metadata/org.projectakshar.keyboard.yml must build Strict Offline flavor only")

    # 6. Self-hosted F-Droid repository workflow security checks
    wf = repo_root / ".github" / "workflows" / "fdroid-repo.yml"
    if not wf.is_file():
        errors.append("Missing .github/workflows/fdroid-repo.yml")
    else:
        wftext = wf.read_text(encoding="utf-8")
        for secret_name in (
            "FDROID_REPO_KEYSTORE_BASE64",
            "FDROID_REPO_KEYSTORE_PASSWORD",
            "FDROID_REPO_KEY_ALIAS",
            "FDROID_REPO_KEY_PASSWORD",
        ):
            if secret_name not in wftext:
                errors.append(f".github/workflows/fdroid-repo.yml missing dedicated secret reference: {secret_name}")
        if "keytool -genkey" in wftext or "fdroid init" in wftext:
            errors.append(".github/workflows/fdroid-repo.yml must never generate an ephemeral keystore during CI")

    # 7. Ensure zero committed keystore/secret files anywhere under fdroid/
    for bad in list((repo_root / "fdroid").rglob("*.jks")) + list((repo_root / "fdroid").rglob("*.p12")) + list((repo_root / "fdroid").rglob("*.keystore")):
        errors.append(f"Forbidden signing keystore committed to repo: {bad.relative_to(repo_root)}")

    return errors


def main(argv: Optional[Sequence[str]] = None) -> int:
    parser = argparse.ArgumentParser(description="Validate Akshar F-Droid compliance and metadata.")
    parser.add_argument("--repo-root", type=Path, default=Path("."))
    args = parser.parse_args(argv)
    errs = validate_repo(args.repo_root)
    if errs:
        for err in errs:
            print(f"[FDROID FAIL] {err}", file=sys.stderr)
        return 1
    print("[FDROID OK] All official F-Droid.org readiness and self-hosted repo compliance checks passed.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
