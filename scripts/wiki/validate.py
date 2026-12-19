#!/usr/bin/env python3
# Copyright (C) 2026 The Akshar Contributors
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
# http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

"""Validate Akshar GitHub Wiki pages against all 14 quality & safety checks."""

from __future__ import annotations

import argparse
import fnmatch
import json
import os
import re
import sys
import unicodedata
import urllib.parse
from dataclasses import asdict, dataclass
from pathlib import Path
from typing import Any

CHROME_FILES = {"_Sidebar.md", "_Footer.md"}

RELATIVE_EXTENSIONS = (
    ".md",
    ".kt",
    ".kts",
    ".java",
    ".py",
    ".sh",
    ".json",
    ".jsonl",
    ".yml",
    ".yaml",
    ".xml",
    ".toml",
    ".properties",
    ".swift",
    ".ts",
    ".js",
    ".svelte",
    ".txt",
    ".tsv",
    ".csv",
    ".gradle",
    ".dic",
    ".aff",
    ".png",
    ".jpg",
    ".jpeg",
    ".svg",
    ".webp",
    ".pdf",
)

MD_LINK_RE = re.compile(r"(?<!!)\[[^\]]*\]\(([^)]+)\)")
WIKI_LINK_RE = re.compile(r"\[\[([^\]]+)\]\]")
GITHUB_BLOB_RE = re.compile(
    r"https://github\.com/Rajsitaula/akshar/(blob|tree)/main/([^)\s\"'<>#?]+)"
)
MARKER_TOKEN_RE = re.compile(
    r"<!--\s*AKSHAR:GENERATED:(START|END)\s+id=\"([^\"]+)\"\s*-->"
)
INLINE_CODE_RE = re.compile(r"`+[^`\n]*`+")

SECRET_PATTERNS: list[tuple[str, re.Pattern[str]]] = [
    ("GitHub classic token (ghp_)", re.compile(r"\bghp_[A-Za-z0-9_]{10,}\b")),
    ("GitHub fine-grained PAT (github_pat_)", re.compile(r"\bgithub_pat_[A-Za-z0-9_]{10,}\b")),
    ("GitHub OAuth/App token (gho_/ghs_)", re.compile(r"\bgh[os]_[A-Za-z0-9_]{10,}\b")),
    ("AWS Access Key ID (AKIA)", re.compile(r"\bAKIA[0-9A-Z]{16}\b")),
    ("Private Key PEM block", re.compile(r"-----BEGIN [A-Z0-9 ]*PRIVATE KEY-----")),
    ("Local machine username leak (blackkspydo)", re.compile(r"blackkspydo", re.IGNORECASE)),
]

PROD_READY_RE = re.compile(r"\bproduction[- ]ready\b", re.IGNORECASE)
PROD_HEDGE_BEFORE_RE = re.compile(
    r"(?:\bnot(?:\s+yet)?\b|\bisn't\b|\baren't\b|\bnever\b|\bno\b|\bnon[- ]|\bbefore\b|\buntil\b|\btowards?\b|\bfar\s+from\b|\bpre-|\bavoid\b|\breject\b|\bforbid\b|\bwithout\b|\bunhedged\b|नभएको)",
    re.IGNORECASE,
)
PROD_HEDGE_AFTER_RE = re.compile(
    r"(?:\?|छैन|छैनन्|होइन|होइनन्|नभएको)",
    re.IGNORECASE,
)

GBOARD_CLAIM_RE = re.compile(
    r"\b(?:beats|outperforms|surpasses|better\s+than)\s+(?:google\s+)?gboard\b",
    re.IGNORECASE,
)
GBOARD_HEDGE_RE = re.compile(
    r"(?:\bnot\b|\bdoes\s+not\b|\bdo\s+not\b|\bdon't\b|\bnever\b|\bcannot\b|\bcan't\b|\bno\s+claim\b|\bavoid\b|\breject\b|\bforbid\b|\bwithout\b|\bunhedged\b)",
    re.IGNORECASE,
)

DEVANAGARI_RE = re.compile(r"[\u0900-\u097F]")


@dataclass
class Issue:
    check_id: int
    check_name: str
    file: str
    message: str


def load_json(path: Path) -> dict[str, Any]:
    with path.open("r", encoding="utf-8") as fh:
        return json.load(fh)


def parse_properties(path: Path) -> dict[str, str]:
    props: dict[str, str] = {}
    if not path.is_file():
        return props
    for raw_line in path.read_text(encoding="utf-8").splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, val = line.split("=", 1)
        props[key.strip()] = val.strip()
    return props


def is_excluded(slug_or_filename: str, exclude_cfg: dict[str, Any]) -> bool:
    slug = slug_or_filename[:-3] if slug_or_filename.endswith(".md") else slug_or_filename
    filename = f"{slug}.md"
    excluded_pages = {str(p).removesuffix(".md") for p in exclude_cfg.get("excluded_pages", [])}
    if slug in excluded_pages:
        return True
    for pat in exclude_cfg.get("excluded_patterns", []):
        if fnmatch.fnmatch(filename, pat) or fnmatch.fnmatch(slug, pat):
            return True
    return False


def strip_fenced_code(markdown: str) -> str:
    """Replace fenced code blocks with blank lines to preserve line structure."""
    out_lines: list[str] = []
    in_fence = False
    fence_char = ""
    fence_len = 0
    for line in markdown.splitlines():
        stripped = line.lstrip()
        m = re.match(r"^(`{3,}|~{3,})", stripped)
        if not in_fence and m:
            in_fence = True
            fence_char = m.group(1)[0]
            fence_len = len(m.group(1))
            out_lines.append("")
        elif in_fence:
            out_lines.append("")
            if (
                m
                and m.group(1)[0] == fence_char
                and len(m.group(1)) >= fence_len
                and stripped[len(m.group(1)):].strip() == ""
            ):
                in_fence = False
        else:
            out_lines.append(line)
    return "\n".join(out_lines)


def strip_code_for_prose(markdown: str) -> str:
    no_fences = strip_fenced_code(markdown)
    return INLINE_CODE_RE.sub("", no_fences)


def extract_link_target(raw_inside_parens: str) -> str:
    cleaned = raw_inside_parens.strip()
    if cleaned.startswith("<") and ">" in cleaned:
        return cleaned[1 : cleaned.index(">")].strip()
    # Strip optional Markdown link title: (Target "Title")
    parts = cleaned.split()
    return parts[0] if parts else ""


def is_relative_source_link(target: str) -> bool:
    base = target.split("#", 1)[0].split("?", 1)[0]
    if not base:
        return False
    if base.startswith(("./", "../", "/")):
        return True
    if "/" in base:
        return True
    low = base.lower()
    if any(low.endswith(ext) for ext in RELATIVE_EXTENSIONS):
        return True
    return False


def parse_wikilink_slug(raw_inner: str) -> str:
    # Gollum / GitHub Wiki: [[Page-Name]] or [[Display Text|Page-Name]]
    if "|" in raw_inner:
        target = raw_inner.split("|", 1)[1].strip()
    else:
        target = raw_inner.strip()
    target = target.split("#", 1)[0].strip()
    return target.replace(" ", "-")


def validate_wiki(
    repo_root: Path,
    wiki_dir: Path,
    manifest_path: Path | None = None,
    exclude_path: Path | None = None,
    compare_dir: Path | None = None,
) -> dict[str, Any]:
    issues: list[Issue] = []

    manifest_file = manifest_path or (repo_root / "wiki" / "manifest.json")
    if not manifest_file.is_file() and (wiki_dir / "manifest.json").is_file():
        manifest_file = wiki_dir / "manifest.json"
    if not manifest_file.is_file():
        issues.append(Issue(1, "required-pages", str(manifest_file), "Manifest file not found"))
        return _build_report(wiki_dir, issues, 0)

    exclude_file = exclude_path or (repo_root / "wiki" / "publish-exclude.json")
    if not exclude_file.is_file() and (wiki_dir / "publish-exclude.json").is_file():
        exclude_file = wiki_dir / "publish-exclude.json"

    manifest = load_json(manifest_file)
    exclude_cfg = (
        load_json(exclude_file)
        if exclude_file.is_file()
        else {"excluded_pages": [], "excluded_patterns": []}
    )

    if not wiki_dir.is_dir():
        issues.append(Issue(1, "required-pages", str(wiki_dir), "Wiki directory does not exist"))
        return _build_report(wiki_dir, issues, 0)

    # Discover all .md files in wiki_dir
    md_files = sorted(wiki_dir.glob("*.md"))
    existing_filenames = {p.name for p in md_files}
    existing_page_slugs = {p.stem for p in md_files if p.name not in CHROME_FILES}

    # --- Check 1: Required managed pages exist (respecting publish-exclude.json) ---
    managed_pages = manifest.get("pages", [])
    expected_non_excluded_files: list[str] = []
    for page in managed_pages:
        slug = str(page["slug"])
        filename = str(page.get("file", f"{slug}.md"))
        if is_excluded(filename, exclude_cfg):
            continue
        expected_non_excluded_files.append(filename)
        fpath = wiki_dir / filename
        if not fpath.is_file():
            issues.append(Issue(1, "required-pages", filename, f"Required managed page missing: {filename}"))
        elif fpath.stat().st_size == 0:
            issues.append(Issue(1, "required-pages", filename, f"Required managed page is empty: {filename}"))

    # --- Check 2: Zero duplicate page names or case-insensitive slug collisions ---
    manifest_seen: dict[str, str] = {}
    for page in managed_pages:
        slug = str(page["slug"])
        low = slug.lower()
        if low in manifest_seen:
            issues.append(
                Issue(
                    2,
                    "slug-collisions",
                    "manifest.json",
                    f"Duplicate/colliding slug in manifest.json: '{slug}' collides with '{manifest_seen[low]}'",
                )
            )
        else:
            manifest_seen[low] = slug

    disk_seen: dict[str, str] = {}
    for p in md_files:
        if p.name in CHROME_FILES:
            continue
        low = p.stem.lower()
        if low in disk_seen:
            issues.append(
                Issue(
                    2,
                    "slug-collisions",
                    p.name,
                    f"Case-insensitive slug collision on disk: '{p.name}' collides with '{disk_seen[low]}'",
                )
            )
        else:
            disk_seen[low] = p.name

    # Read raw bytes & decode UTF-8 for Check 7 and subsequent content checks
    decoded_texts: dict[str, str] = {}
    prose_texts: dict[str, str] = {}
    for p in md_files:
        raw_bytes = p.read_bytes()
        try:
            text = raw_bytes.decode("utf-8")
        except UnicodeDecodeError as exc:
            issues.append(Issue(7, "utf8-nfc", p.name, f"Invalid UTF-8 encoding: {exc}"))
            continue
        decoded_texts[p.name] = text
        prose = strip_code_for_prose(text)
        prose_texts[p.name] = prose

        # --- Check 7: NFC-normalized Devanagari / prose content ---
        if DEVANAGARI_RE.search(prose):
            if prose != unicodedata.normalize("NFC", prose):
                issues.append(
                    Issue(
                        7,
                        "utf8-nfc",
                        p.name,
                        "Non-NFC normalized Devanagari/Unicode sequence found in prose",
                    )
                )
        elif prose != unicodedata.normalize("NFC", prose):
            issues.append(
                Issue(
                    7,
                    "utf8-nfc",
                    p.name,
                    "Non-NFC normalized Unicode sequence found in prose",
                )
            )

    # --- Check 3: _Sidebar.md exists and every internal link resolves ---
    sidebar_path = wiki_dir / "_Sidebar.md"
    if not sidebar_path.is_file():
        issues.append(Issue(3, "sidebar-links", "_Sidebar.md", "_Sidebar.md is missing"))
    elif "_Sidebar.md" in prose_texts:
        sb_prose = prose_texts["_Sidebar.md"]
        if not sb_prose.strip():
            issues.append(Issue(3, "sidebar-links", "_Sidebar.md", "_Sidebar.md is empty"))
        for raw_target in MD_LINK_RE.findall(sb_prose):
            target = extract_link_target(raw_target)
            if not target or target.startswith(("http://", "https://", "mailto:", "tel:", "ui://", "#")):
                continue
            if is_relative_source_link(target):
                issues.append(
                    Issue(
                        3,
                        "sidebar-links",
                        "_Sidebar.md",
                        f"Sidebar link '{target}' uses relative file path instead of Wiki slug",
                    )
                )
                continue
            slug = target.split("#", 1)[0]
            if slug not in existing_page_slugs:
                issues.append(
                    Issue(
                        3,
                        "sidebar-links",
                        "_Sidebar.md",
                        f"Broken _Sidebar.md target '{slug}' (expected {slug}.md)",
                    )
                )
        for raw_wiki in WIKI_LINK_RE.findall(sb_prose):
            slug = parse_wikilink_slug(raw_wiki)
            if slug and slug not in existing_page_slugs:
                issues.append(
                    Issue(
                        3,
                        "sidebar-links",
                        "_Sidebar.md",
                        f"Broken _Sidebar.md wikilink '[[{raw_wiki}]]' (expected {slug}.md)",
                    )
                )

    # --- Checks 4, 5, 6, 10, 11 across all pages ---
    known_blocks = set(str(b) for b in manifest.get("generated_blocks", []))
    wiki_url_prefix = str(manifest.get("wiki_url", "https://github.com/Rajsitaula/akshar/wiki")).rstrip("/") + "/"

    for filename, full_text in sorted(decoded_texts.items()):
        prose = prose_texts[filename]
        no_fences = strip_fenced_code(full_text)

        # Check 4 & Check 5: Markdown links [text](target)
        for raw_target in MD_LINK_RE.findall(prose):
            target = extract_link_target(raw_target)
            if not target or target.startswith("#"):
                continue
            if target.startswith(("mailto:", "tel:", "ui://")):
                continue
            if target.startswith(("http://", "https://")):
                # Also validate explicit wiki URL slugs if pointing directly to a page
                if target.startswith(wiki_url_prefix):
                    wiki_tail = target[len(wiki_url_prefix) :].split("#", 1)[0].split("?", 1)[0].strip("/")
                    if wiki_tail and "/" not in wiki_tail and wiki_tail not in existing_page_slugs:
                        issues.append(
                            Issue(
                                4,
                                "internal-links",
                                filename,
                                f"Broken full Wiki URL target '{wiki_tail}' in {target}",
                            )
                        )
                continue

            if is_relative_source_link(target):
                issues.append(
                    Issue(
                        5,
                        "source-links",
                        filename,
                        f"Broken relative source/file link '{target}' (breaks on GitHub Wiki; use full blob/main URL or Wiki slug)",
                    )
                )
            else:
                slug = target.split("#", 1)[0]
                if slug not in existing_page_slugs:
                    issues.append(
                        Issue(
                            4,
                            "internal-links",
                            filename,
                            f"Broken internal Wiki link '({target})' (missing {slug}.md)",
                        )
                    )

        # Check 4: Wikilinks [[Slug]] / [[Label|Slug]]
        for raw_wiki in WIKI_LINK_RE.findall(prose):
            slug = parse_wikilink_slug(raw_wiki)
            if slug and slug not in existing_page_slugs:
                issues.append(
                    Issue(
                        4,
                        "internal-links",
                        filename,
                        f"Broken internal wikilink '[[{raw_wiki}]]' (missing {slug}.md)",
                    )
                )

        # Check 5: Verify GitHub blob/main & tree/main links exist in repo_root
        for kind, raw_rel in GITHUB_BLOB_RE.findall(prose):
            rel_path = urllib.parse.unquote(raw_rel).rstrip(".,;:")
            resolved = repo_root / rel_path
            if not resolved.exists():
                issues.append(
                    Issue(
                        5,
                        "source-links",
                        filename,
                        f"Broken GitHub {kind}/main link: '{rel_path}' does not exist in repository",
                    )
                )

        # Check 6: Generated block markers paired, valid id, and non-empty
        tokens = list(MARKER_TOKEN_RE.finditer(no_fences))
        open_token: re.Match[str] | None = None
        for tok in tokens:
            kind = tok.group(1)
            block_id = tok.group(2)
            if kind == "START":
                if open_token is not None:
                    issues.append(
                        Issue(
                            6,
                            "generated-markers",
                            filename,
                            f"Nested or unclosed AKSHAR:GENERATED:START id='{open_token.group(2)}' before id='{block_id}'",
                        )
                    )
                if known_blocks and block_id not in known_blocks:
                    issues.append(
                        Issue(
                            6,
                            "generated-markers",
                            filename,
                            f"Unknown AKSHAR:GENERATED block id='{block_id}' (not in wiki/manifest.json)",
                        )
                    )
                open_token = tok
            else:  # END
                if open_token is None:
                    issues.append(
                        Issue(
                            6,
                            "generated-markers",
                            filename,
                            f"Orphan AKSHAR:GENERATED:END id='{block_id}' without matching START",
                        )
                    )
                else:
                    if open_token.group(2) != block_id:
                        issues.append(
                            Issue(
                                6,
                                "generated-markers",
                                filename,
                                f"Mismatched marker IDs: START id='{open_token.group(2)}' closed by END id='{block_id}'",
                            )
                        )
                    else:
                        body = no_fences[open_token.end() : tok.start()]
                        if not body.strip():
                            issues.append(
                                Issue(
                                    6,
                                    "generated-markers",
                                    filename,
                                    f"Empty generated block for id='{block_id}'",
                                )
                            )
                    open_token = None
        if open_token is not None:
            issues.append(
                Issue(
                    6,
                    "generated-markers",
                    filename,
                    f"Unclosed AKSHAR:GENERATED:START id='{open_token.group(2)}'",
                )
            )

        # Check 10: Unsupported claims guard (prose lines outside code)
        for line_no, line in enumerate(prose.splitlines(), start=1):
            for m in PROD_READY_RE.finditer(line):
                before_ctx = line[max(0, m.start() - 55) : m.start()]
                after_ctx = line[m.end() : min(len(line), m.end() + 25)]
                is_question_line = line.rstrip().endswith("?")
                if not (
                    is_question_line
                    or PROD_HEDGE_BEFORE_RE.search(before_ctx)
                    or PROD_HEDGE_AFTER_RE.search(after_ctx)
                ):
                    issues.append(
                        Issue(
                            10,
                            "unsupported-claims",
                            filename,
                            f"Line {line_no}: unhedged 'production-ready' claim detected",
                        )
                    )
            for m in GBOARD_CLAIM_RE.finditer(line):
                ctx = line[max(0, m.start() - 55) : m.start()]
                if not GBOARD_HEDGE_RE.search(ctx):
                    issues.append(
                        Issue(
                            10,
                            "unsupported-claims",
                            filename,
                            f"Line {line_no}: unhedged comparative Gboard superiority claim '{m.group(0)}'",
                        )
                    )

        # Check 11: Secret / credential / blackkspydo leak scan (RAW full text including code blocks!)
        for label, pat in SECRET_PATTERNS:
            if pat.search(full_text):
                issues.append(
                    Issue(
                        11,
                        "secret-scan",
                        filename,
                        f"Potential secret or local-path leak detected: {label}",
                    )
                )

        # Check 14: Em-dash style check (Akshar uses normal ASCII dash '-', not em dash)
        if "\u2014" in full_text:
            em_count = full_text.count("\u2014")
            issues.append(
                Issue(
                    14,
                    "no-em-dash",
                    filename,
                    f"Found {em_count} em dash character(s) (U+2014); replace with normal ASCII dash '-'",
                )
            )

    # --- Check 8: Required attribution & policy checks ---
    for fname in ("Home.md", "Upstream-FlorisBoard.md"):
        if fname in decoded_texts:
            if "florisboard/florisboard" not in decoded_texts[fname].lower():
                issues.append(
                    Issue(
                        8,
                        "attribution-policy",
                        fname,
                        f"{fname} must reference upstream FlorisBoard (florisboard/florisboard)",
                    )
                )
    if "Licensing.md" in decoded_texts:
        if "Apache License 2.0" not in decoded_texts["Licensing.md"]:
            issues.append(
                Issue(
                    8,
                    "attribution-policy",
                    "Licensing.md",
                    "Licensing.md must reference 'Apache License 2.0'",
                )
            )
    if "AI-Assisted-Development.md" in decoded_texts:
        required_phrase = "Built with AI. Maintained by humans. Open to everyone."
        if required_phrase not in decoded_texts["AI-Assisted-Development.md"]:
            issues.append(
                Issue(
                    8,
                    "attribution-policy",
                    "AI-Assisted-Development.md",
                    f"AI-Assisted-Development.md must contain '{required_phrase}'",
                )
            )

    # --- Check 9: Version consistency against gradle.properties ---
    gradle_props = parse_properties(repo_root / "gradle.properties")
    expected_version = gradle_props.get("projectVersionName", "")
    expected_min_sdk = gradle_props.get("projectMinSdk", "")
    if expected_version:
        for fname in ("Home.md", "Installation.md", "Releases.md"):
            if fname in decoded_texts and expected_version not in decoded_texts[fname]:
                issues.append(
                    Issue(
                        9,
                        "version-consistency",
                        fname,
                        f"{fname} does not reference current projectVersionName '{expected_version}' from gradle.properties",
                    )
                )
    if expected_min_sdk:
        min_sdk_re = re.compile(rf"\b(?:API\s*|minSdk[^0-9]{{0,10}}){re.escape(expected_min_sdk)}\b", re.IGNORECASE)
        for fname in ("Installation.md", "Android-Development.md"):
            if fname in decoded_texts and not min_sdk_re.search(decoded_texts[fname]):
                issues.append(
                    Issue(
                        9,
                        "version-consistency",
                        fname,
                        f"{fname} does not reference current projectMinSdk '{expected_min_sdk}' from gradle.properties",
                    )
                )

    # --- Check 12: Bilingual page hygiene (*-ne.md) ---
    pair_map: dict[str, str] = {}
    for pair in manifest.get("bilingual_pairs", []):
        pair_map[str(pair["ne"])] = str(pair["en"])

    for filename, text in sorted(decoded_texts.items()):
        if not filename.endswith("-ne.md"):
            continue
        slug = filename[:-3]
        en_slug = pair_map.get(slug, slug[:-3])
        prose = prose_texts[filename]

        has_en_link = False
        for raw_target in MD_LINK_RE.findall(prose):
            t = extract_link_target(raw_target).split("#", 1)[0]
            if t == en_slug:
                has_en_link = True
                break
        if not has_en_link:
            for raw_wiki in WIKI_LINK_RE.findall(prose):
                if parse_wikilink_slug(raw_wiki) == en_slug:
                    has_en_link = True
                    break
        if not has_en_link:
            issues.append(
                Issue(
                    12,
                    "bilingual-hygiene",
                    filename,
                    f"Nepali page '{filename}' must link back to its English counterpart '{en_slug}'",
                )
            )
        if "समीक्षाधीन" not in text and "मस्यौदा" not in text:
            issues.append(
                Issue(
                    12,
                    "bilingual-hygiene",
                    filename,
                    f"Nepali page '{filename}' must contain a Nepali draft/review status note ('समीक्षाधीन' or 'मस्यौदा')",
                )
            )

    # --- Check 13: --compare-dir post-publish parity verification ---
    if compare_dir is not None:
        if not compare_dir.is_dir():
            issues.append(
                Issue(
                    13,
                    "publish-parity",
                    str(compare_dir),
                    f"Compare directory does not exist: {compare_dir}",
                )
            )
        else:
            files_to_compare = sorted(set(expected_non_excluded_files) | CHROME_FILES)
            for fname in files_to_compare:
                src = wiki_dir / fname
                dst = compare_dir / fname
                if not src.is_file():
                    continue
                if not dst.is_file():
                    issues.append(
                        Issue(
                            13,
                            "publish-parity",
                            fname,
                            f"Managed file missing in published directory: {fname}",
                        )
                    )
                elif src.read_bytes() != dst.read_bytes():
                    issues.append(
                        Issue(
                            13,
                            "publish-parity",
                            fname,
                            f"Published file differs from generated staging copy: {fname}",
                        )
                    )
            # Ensure no excluded pages leaked into compare_dir
            for pub_file in sorted(compare_dir.glob("*.md")):
                if pub_file.name in CHROME_FILES:
                    continue
                if is_excluded(pub_file.name, exclude_cfg):
                    issues.append(
                        Issue(
                            13,
                            "publish-parity",
                            pub_file.name,
                            f"Excluded file leaked into published directory: {pub_file.name}",
                        )
                    )

    return _build_report(wiki_dir, issues, len(md_files))


def _build_report(wiki_dir: Path, issues: list[Issue], files_checked: int) -> dict[str, Any]:
    return {
        "ok": len(issues) == 0,
        "wiki_dir": str(wiki_dir),
        "files_checked": files_checked,
        "error_count": len(issues),
        "errors": [asdict(i) for i in issues],
    }


def resolve_path(repo_root: Path, raw: str) -> Path:
    p = Path(raw)
    return p if p.is_absolute() else (repo_root / p)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description="Validate Akshar Wiki pages against all 14 quality, provenance, style, and safety checks."
    )
    parser.add_argument("--repo-root", default=".", help="Path to Akshar repository root (default: .)")
    parser.add_argument("--wiki-dir", default="wiki", help="Wiki directory to validate (default: wiki)")
    parser.add_argument("--manifest", default=None, help="Optional explicit path to manifest.json")
    parser.add_argument("--exclude", default=None, help="Optional explicit path to publish-exclude.json")
    parser.add_argument(
        "--compare-dir",
        default=None,
        help="Optional published Wiki clone directory for byte-for-byte parity verification",
    )
    parser.add_argument("--json", action="store_true", help="Output structured JSON validation report")
    args = parser.parse_args(argv)

    repo_root = Path(args.repo_root).resolve()
    wiki_dir = resolve_path(repo_root, args.wiki_dir).resolve()
    manifest_path = resolve_path(repo_root, args.manifest).resolve() if args.manifest else None
    exclude_path = resolve_path(repo_root, args.exclude).resolve() if args.exclude else None
    compare_dir = resolve_path(repo_root, args.compare_dir).resolve() if args.compare_dir else None

    report = validate_wiki(
        repo_root=repo_root,
        wiki_dir=wiki_dir,
        manifest_path=manifest_path,
        exclude_path=exclude_path,
        compare_dir=compare_dir,
    )

    if args.json:
        print(json.dumps(report, indent=2, ensure_ascii=False))
    else:
        if report["ok"]:
            print(
                f"OK: All Akshar Wiki validation checks passed ({report['files_checked']} markdown file(s) checked)."
            )
        else:
            print(
                f"FAILED: {report['error_count']} validation error(s) found across {report['files_checked']} file(s):",
                file=sys.stderr,
            )
            for err in report["errors"]:
                print(
                    f"  [Check {err['check_id']:02d} {err['check_name']}] {err['file']}: {err['message']}",
                    file=sys.stderr,
                )

    return 0 if report["ok"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
