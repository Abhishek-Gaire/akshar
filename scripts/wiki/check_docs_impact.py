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

"""Check whether significant code/dataset changes include documentation updates.

Inspects ``git diff --name-only <base>...<head>`` (or an explicit ``--files``
list) and exits non-zero when user-facing or public API files change without
any accompanying Wiki/docs update, unless an explicit reviewable override tag
``[docs-not-needed: <reason>]`` is present in the commit message or PR body.
"""

from __future__ import annotations

import argparse
import json
import os
import re
import subprocess
import sys
from pathlib import Path
from typing import Any

SIGNIFICANT_RULES: list[tuple[str, list[str]]] = [
    (
        "app/src/main/kotlin/",
        ["wiki/Features.md", "wiki/Android-Development.md", "wiki/Akshar-Keyboard.md", "CHANGELOG.md"],
    ),
    (
        "core/nepali-linguistics/src/commonMain/",
        ["wiki/Akshar-Engine.md", "wiki/Akshar-SDK.md", "sdk/API_STABILITY.md", "CHANGELOG.md"],
    ),
    (
        "app/src/main/assets/ime/keyboard/",
        ["wiki/Keyboard-Layouts.md", "wiki/Bakaman-Keyboard.md", "wiki/Romanized-Nepali.md"],
    ),
    (
        "corpus/manifests/",
        ["wiki/Akshar-Corpus.md", "wiki/Linguistic-Contributions.md"],
    ),
    (
        "benchmarks/datasets/",
        ["wiki/Akshar-Benchmark.md", "wiki/Development-Progress.md"],
    ),
]

DOCS_PREFIXES = (
    "wiki/",
    "docs/",
    ".github/release-notes/",
)

ROOT_DOCS = {
    "README.md",
    "ARCHITECTURE.md",
    "CHANGELOG.md",
    "ROADMAP.md",
    "PRIVACY.md",
    "SECURITY.md",
    "CONTRIBUTING.md",
    "GOVERNANCE.md",
    "AI_POLICY.md",
    "THIRD_PARTY_NOTICES.md",
}

OVERRIDE_RE = re.compile(r"\[docs-not-needed:\s*([^\]]*?)\s*\]", re.IGNORECASE)


def normalize_rel(path_str: str) -> str:
    return path_str.strip().replace("\\", "/").lstrip("./")


def is_significant_file(rel_path: str) -> bool:
    norm = normalize_rel(rel_path)
    return any(norm.startswith(prefix) for prefix, _ in SIGNIFICANT_RULES)


def is_docs_file(rel_path: str) -> bool:
    norm = normalize_rel(rel_path)
    if norm in ROOT_DOCS:
        return True
    if any(norm.startswith(prefix) for prefix in DOCS_PREFIXES):
        return True
    if (norm.startswith("sdk/") or norm.startswith("ios/")) and norm.endswith(".md"):
        return True
    return False


def suggested_docs_for(files: list[str]) -> list[str]:
    suggestions: list[str] = []
    for f in files:
        norm = normalize_rel(f)
        for prefix, targets in SIGNIFICANT_RULES:
            if norm.startswith(prefix):
                for t in targets:
                    if t not in suggestions:
                        suggestions.append(t)
    return suggestions


def extract_override_reason(text: str) -> str | None:
    if not text:
        return None
    for match in OVERRIDE_RE.finditer(text):
        reason = match.group(1).strip()
        # Require a meaningful reason (not empty / trivial punctuation)
        if len(re.sub(r"[\W_]+", "", reason)) >= 3:
            return reason
    return None


def git_changed_files(repo_root: Path, base: str, head: str) -> list[str]:
    proc = subprocess.run(
        ["git", "-C", str(repo_root), "diff", "--name-only", f"{base}...{head}"],
        check=True,
        capture_output=True,
        text=True,
    )
    return [normalize_rel(ln) for ln in proc.stdout.splitlines() if ln.strip()]


def git_commit_messages(repo_root: Path, base: str, head: str) -> str:
    proc = subprocess.run(
        ["git", "-C", str(repo_root), "log", "--format=%B", f"{base}..{head}"],
        check=True,
        capture_output=True,
        text=True,
    )
    return proc.stdout


def evaluate_docs_impact(
    changed_files: list[str],
    metadata_text: str = "",
) -> dict[str, Any]:
    norm_files = [normalize_rel(f) for f in changed_files if f.strip()]
    significant = sorted({f for f in norm_files if is_significant_file(f)})
    docs = sorted({f for f in norm_files if is_docs_file(f)})
    override_reason = extract_override_reason(metadata_text)

    if not significant:
        status = "pass_no_significant_changes"
        ok = True
    elif docs:
        status = "pass_docs_updated"
        ok = True
    elif override_reason:
        status = "pass_override"
        ok = True
    else:
        status = "fail_docs_missing"
        ok = False

    return {
        "ok": ok,
        "status": status,
        "significant_files": significant,
        "docs_files": docs,
        "suggested_docs": suggested_docs_for(significant),
        "override_reason": override_reason,
    }


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description="Verify that significant code/dataset changes include docs/wiki updates or an explicit override."
    )
    parser.add_argument("--repo-root", default=".", help="Path to Akshar repository root (default: .)")
    parser.add_argument("--base", default=None, help="Git base ref for diff (e.g. origin/main or HEAD~1)")
    parser.add_argument("--head", default="HEAD", help="Git head ref for diff (default: HEAD)")
    parser.add_argument(
        "--files",
        nargs="*",
        default=None,
        help="Explicit list of changed file paths (bypasses git diff; useful for CI/testing)",
    )
    parser.add_argument(
        "--commit-message",
        default="",
        help="Commit message / PR body text to inspect for [docs-not-needed: <reason>]",
    )
    parser.add_argument("--json", action="store_true", help="Emit structured JSON report")
    args = parser.parse_args(argv)

    repo_root = Path(args.repo_root).resolve()

    metadata_parts = [
        args.commit_message or "",
        os.environ.get("PR_BODY", ""),
        os.environ.get("COMMIT_MESSAGE", ""),
    ]

    try:
        if args.files is not None:
            changed_files = list(args.files)
        else:
            base_ref = args.base or "HEAD~1"
            changed_files = git_changed_files(repo_root, base_ref, args.head)
            metadata_parts.append(git_commit_messages(repo_root, base_ref, args.head))
    except subprocess.CalledProcessError as exc:
        print(f"ERROR: Failed to inspect git diff: {exc.stderr or exc}", file=sys.stderr)
        return 2

    result = evaluate_docs_impact(changed_files, "\n".join(metadata_parts))

    if args.json:
        print(json.dumps(result, indent=2, ensure_ascii=False))
    else:
        if result["status"] == "pass_no_significant_changes":
            print("OK: No user-facing or public API paths changed; documentation update not required.")
        elif result["status"] == "pass_docs_updated":
            print(
                f"OK: {len(result['significant_files'])} significant file(s) changed alongside "
                f"{len(result['docs_files'])} documentation file(s)."
            )
        elif result["status"] == "pass_override":
            print(
                f"OK (Override): [docs-not-needed] accepted for {len(result['significant_files'])} "
                f"significant file(s). Reason: {result['override_reason']}"
            )
        else:
            print("ACTION REQUIRED: Significant user-facing or public API files changed with zero docs/wiki updates.", file=sys.stderr)
            print("Changed significant files:", file=sys.stderr)
            for f in result["significant_files"]:
                print(f"  - {f}", file=sys.stderr)
            if result["suggested_docs"]:
                print("Suggested documentation / Wiki pages to review and update:", file=sys.stderr)
                for doc in result["suggested_docs"]:
                    print(f"  - {doc}", file=sys.stderr)
            print(
                "If this change genuinely requires no documentation update, add an explicit reviewable "
                "override to the commit message or PR description: [docs-not-needed: <clear reason>]",
                file=sys.stderr,
            )

    return 0 if result["ok"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
