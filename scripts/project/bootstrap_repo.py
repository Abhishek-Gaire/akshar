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
"""Idempotent repository bootstrapper for Akshar (अक्षर) GitHub project management.

Synchronizes declarative labels, milestones, parent Epics, linked Sub-Issues, and
Sub-Issue links from `scripts/project/config.json` into `Rajsitaula/akshar` using
standard `GITHUB_TOKEN` (no personal PAT required for repository artifacts).

Re-running this script creates 0 duplicate labels, milestones, or issues.
"""

from __future__ import annotations

import argparse
import os
import sys
import urllib.parse
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

# Ensure sibling import works whether executed directly or as a module.
SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from github_client import (  # noqa: E402
    DEFAULT_CONFIG_PATH,
    GitHubAPIError,
    GitHubClient,
    append_markdown_summary,
    extract_issue_key,
    get_env_token,
    load_config,
    parse_repo,
    render_issue_body,
    update_epic_sub_issues_section,
    validate_config,
)


@dataclass
class BootstrapStats:
    labels_created: int = 0
    labels_updated: int = 0
    labels_unchanged: int = 0
    milestones_created: int = 0
    milestones_updated: int = 0
    milestones_unchanged: int = 0
    epics_created: int = 0
    epics_unchanged: int = 0
    sub_issues_created: int = 0
    sub_issues_unchanged: int = 0
    sub_links_native_created: int = 0
    sub_links_native_unchanged: int = 0
    sub_links_fallback_epics_updated: int = 0
    warnings: list[str] = field(default_factory=list)
    mode_note: str = ""


def sync_labels(
    client: GitHubClient,
    owner: str,
    repo: str,
    config: dict[str, Any],
    stats: BootstrapStats,
    live_read: bool,
) -> None:
    existing_by_lower: dict[str, dict[str, Any]] = {}
    if live_read:
        existing = client.paginate(f"/repos/{owner}/{repo}/labels")
        for lbl in existing:
            if isinstance(lbl, dict) and lbl.get("name"):
                existing_by_lower[str(lbl["name"]).lower()] = lbl

    for spec in config.get("labels", []):
        name = spec["name"]
        color = spec["color"].lower()
        description = spec["description"]
        current = existing_by_lower.get(name.lower())

        if current is None:
            client.request(
                "POST",
                f"/repos/{owner}/{repo}/labels",
                payload={"name": name, "color": color, "description": description},
            )
            stats.labels_created += 1
            continue

        cur_name = str(current.get("name", name))
        cur_color = str(current.get("color", "")).lower()
        cur_desc = str(current.get("description") or "")
        if cur_name != name or cur_color != color or cur_desc != description:
            encoded = urllib.parse.quote(cur_name, safe="")
            client.request(
                "PATCH",
                f"/repos/{owner}/{repo}/labels/{encoded}",
                payload={"new_name": name, "color": color, "description": description},
            )
            stats.labels_updated += 1
        else:
            stats.labels_unchanged += 1


def sync_milestones(
    client: GitHubClient,
    owner: str,
    repo: str,
    config: dict[str, Any],
    stats: BootstrapStats,
    live_read: bool,
) -> dict[str, int]:
    existing_by_title: dict[str, dict[str, Any]] = {}
    if live_read:
        existing = client.paginate(
            f"/repos/{owner}/{repo}/milestones",
            params={"state": "all"},
        )
        for ms in existing:
            if isinstance(ms, dict) and ms.get("title"):
                existing_by_title[str(ms["title"])] = ms

    milestone_numbers: dict[str, int] = {}
    synthetic_number = 1
    for spec in config.get("milestones", []):
        title = spec["title"]
        description = spec["description"]
        state = spec.get("state", "open")
        due_on = spec.get("due_on")
        current = existing_by_title.get(title)

        if current is None:
            payload: dict[str, Any] = {
                "title": title,
                "state": state,
                "description": description,
            }
            if due_on:
                payload["due_on"] = due_on
            _, created, _ = client.request(
                "POST",
                f"/repos/{owner}/{repo}/milestones",
                payload=payload,
            )
            if isinstance(created, dict) and isinstance(created.get("number"), int):
                milestone_numbers[title] = created["number"]
            else:
                milestone_numbers[title] = synthetic_number
                synthetic_number += 1
            stats.milestones_created += 1
            continue

        ms_number = int(current["number"])
        milestone_numbers[title] = ms_number
        cur_desc = str(current.get("description") or "")
        if cur_desc != description:
            client.request(
                "PATCH",
                f"/repos/{owner}/{repo}/milestones/{ms_number}",
                payload={"title": title, "description": description},
            )
            stats.milestones_updated += 1
        else:
            stats.milestones_unchanged += 1

    return milestone_numbers


def sync_issues_and_sub_issues(
    client: GitHubClient,
    owner: str,
    repo: str,
    config: dict[str, Any],
    milestone_numbers: dict[str, int],
    stats: BootstrapStats,
    live_read: bool,
) -> dict[str, dict[str, Any]]:
    existing_by_key: dict[str, dict[str, Any]] = {}
    existing_by_title_lower: dict[str, dict[str, Any]] = {}

    if live_read:
        all_items = client.paginate(
            f"/repos/{owner}/{repo}/issues",
            params={"state": "all"},
        )
        for item in all_items:
            if not isinstance(item, dict) or "pull_request" in item:
                continue
            key = extract_issue_key(item.get("body"))
            if key:
                existing_by_key[key] = item
            title = str(item.get("title") or "").strip().lower()
            if title:
                existing_by_title_lower[title] = item

    issues_cfg = config.get("issues", [])
    epics = [i for i in issues_cfg if i.get("parent_key") is None]
    sub_issues = [i for i in issues_cfg if i.get("parent_key") is not None]

    resolved_by_key: dict[str, dict[str, Any]] = {}
    synthetic_num = 1000

    # Pass 1: Epics
    for spec in epics:
        key = spec["key"]
        existing = existing_by_key.get(key)
        if existing is not None:
            resolved_by_key[key] = existing
            stats.epics_unchanged += 1
            continue

        if spec["title"].strip().lower() in existing_by_title_lower:
            matched = existing_by_title_lower[spec["title"].strip().lower()]
            stats.warnings.append(
                f"Issue #{matched['number']} matches Epic title for key '{key}' "
                f"without akshar-issue-key marker; reusing without creating duplicate."
            )
            resolved_by_key[key] = matched
            stats.epics_unchanged += 1
            continue

        body = render_issue_body(spec, config)
        payload: dict[str, Any] = {
            "title": spec["title"],
            "body": body,
            "labels": spec["labels"],
        }
        ms_num = milestone_numbers.get(spec["milestone"])
        if ms_num is not None:
            payload["milestone"] = ms_num

        _, created, _ = client.request("POST", f"/repos/{owner}/{repo}/issues", payload=payload)
        if isinstance(created, dict) and isinstance(created.get("number"), int):
            resolved_by_key[key] = created
        else:
            synthetic_num += 1
            resolved_by_key[key] = {
                "number": synthetic_num,
                "id": synthetic_num * 100,
                "title": spec["title"],
                "body": body,
                "state": "open",
            }
        stats.epics_created += 1

    # Pass 2: Sub-Issues
    children_by_parent: dict[str, list[tuple[dict[str, Any], dict[str, Any]]]] = {}
    for spec in sub_issues:
        key = spec["key"]
        parent_key = spec["parent_key"]
        parent_issue = resolved_by_key.get(parent_key)
        parent_ref = f"#{parent_issue['number']}" if parent_issue else parent_key

        existing = existing_by_key.get(key)
        if existing is not None:
            resolved_by_key[key] = existing
            stats.sub_issues_unchanged += 1
            children_by_parent.setdefault(parent_key, []).append((spec, existing))
            continue

        if spec["title"].strip().lower() in existing_by_title_lower:
            matched = existing_by_title_lower[spec["title"].strip().lower()]
            stats.warnings.append(
                f"Issue #{matched['number']} matches Sub-Issue title for key '{key}' "
                f"without akshar-issue-key marker; reusing without creating duplicate."
            )
            resolved_by_key[key] = matched
            stats.sub_issues_unchanged += 1
            children_by_parent.setdefault(parent_key, []).append((spec, matched))
            continue

        body = render_issue_body(spec, config, parent_ref=parent_ref)
        payload = {
            "title": spec["title"],
            "body": body,
            "labels": spec["labels"],
        }
        ms_num = milestone_numbers.get(spec["milestone"])
        if ms_num is not None:
            payload["milestone"] = ms_num

        _, created, _ = client.request("POST", f"/repos/{owner}/{repo}/issues", payload=payload)
        if isinstance(created, dict) and isinstance(created.get("number"), int):
            issue_obj = created
        else:
            synthetic_num += 1
            issue_obj = {
                "number": synthetic_num,
                "id": synthetic_num * 100,
                "title": spec["title"],
                "body": body,
                "state": "open",
            }
        resolved_by_key[key] = issue_obj
        children_by_parent.setdefault(parent_key, []).append((spec, issue_obj))
        stats.sub_issues_created += 1

    # Pass 3: Link Sub-Issues to parent Epics via native Sub-Issues API with checklist fallback.
    native_supported = True
    for parent_key, child_pairs in children_by_parent.items():
        parent_issue = resolved_by_key.get(parent_key)
        if not parent_issue:
            continue
        parent_number = int(parent_issue["number"])

        if client.dry_run:
            stats.sub_links_native_created += len(child_pairs)
            continue

        needs_fallback = not native_supported
        linked_child_ids: set[int] = set()

        if native_supported:
            try:
                existing_subs = client.paginate(
                    f"/repos/{owner}/{repo}/issues/{parent_number}/sub_issues"
                )
                for sub in existing_subs:
                    if isinstance(sub, dict) and isinstance(sub.get("id"), int):
                        linked_child_ids.add(sub["id"])
            except GitHubAPIError as exc:
                if exc.status in (403, 404, 422):
                    native_supported = False
                    needs_fallback = True
                    stats.warnings.append(
                        f"Native Sub-Issues API unavailable (HTTP {exc.status}); "
                        f"falling back to parent Epic checklist."
                    )
                else:
                    raise

        if native_supported and not needs_fallback:
            for _, child_issue in child_pairs:
                child_id = child_issue.get("id")
                if not isinstance(child_id, int):
                    needs_fallback = True
                    continue
                if child_id in linked_child_ids:
                    stats.sub_links_native_unchanged += 1
                    continue
                try:
                    client.request(
                        "POST",
                        f"/repos/{owner}/{repo}/issues/{parent_number}/sub_issues",
                        payload={"sub_issue_id": child_id},
                    )
                    stats.sub_links_native_created += 1
                    linked_child_ids.add(child_id)
                except GitHubAPIError as exc:
                    msg_lower = exc.message.lower()
                    if exc.status == 422 and (
                        "already" in msg_lower or "duplicate" in msg_lower
                    ):
                        stats.sub_links_native_unchanged += 1
                    elif exc.status in (403, 404, 422):
                        needs_fallback = True
                        stats.warnings.append(
                            f"Native Sub-Issues link failed for #{parent_number} -> "
                            f"#{child_issue['number']} (HTTP {exc.status}); using checklist fallback."
                        )
                    else:
                        raise

        if needs_fallback:
            sub_refs = [
                (
                    int(child_issue["number"]),
                    str(child_issue.get("title") or spec["title"]),
                    str(child_issue.get("state", "open")) == "closed",
                )
                for spec, child_issue in child_pairs
            ]
            current_body = str(parent_issue.get("body") or "")
            updated_body = update_epic_sub_issues_section(current_body, sub_refs)
            if updated_body != current_body:
                client.request(
                    "PATCH",
                    f"/repos/{owner}/{repo}/issues/{parent_number}",
                    payload={"body": updated_body},
                )
                parent_issue["body"] = updated_body
                stats.sub_links_fallback_epics_updated += 1

    return resolved_by_key


def format_summary_markdown(
    repo: str,
    dry_run: bool,
    stats: BootstrapStats,
    config: dict[str, Any],
) -> str:
    mode_label = "DRY RUN (no repository changes applied)" if dry_run else "LIVE APPLY"
    lines = [
        f"## Akshar Repository Bootstrap Summary (`{repo}`)",
        "",
        f"- **Mode:** `{mode_label}`",
    ]
    if stats.mode_note:
        lines.append(f"- **Note:** {stats.mode_note}")
    lines.extend(
        [
            "",
            "| Resource | Configured | Created | Updated | Unchanged |",
            "| :--- | :---: | :---: | :---: | :---: |",
            f"| Labels | {len(config.get('labels', []))} | {stats.labels_created} | {stats.labels_updated} | {stats.labels_unchanged} |",
            f"| Milestones | {len(config.get('milestones', []))} | {stats.milestones_created} | {stats.milestones_updated} | {stats.milestones_unchanged} |",
            f"| Parent Epics | {sum(1 for i in config.get('issues', []) if i.get('parent_key') is None)} | {stats.epics_created} | 0 | {stats.epics_unchanged} |",
            f"| Sub-Issues | {sum(1 for i in config.get('issues', []) if i.get('parent_key') is not None)} | {stats.sub_issues_created} | 0 | {stats.sub_issues_unchanged} |",
            f"| Native Sub-Issue Links | {sum(1 for i in config.get('issues', []) if i.get('parent_key') is not None)} | {stats.sub_links_native_created} | {stats.sub_links_fallback_epics_updated} (fallback epics) | {stats.sub_links_native_unchanged} |",
        ]
    )
    if stats.warnings:
        lines.append("")
        lines.append("### Warnings")
        for warn in stats.warnings:
            lines.append(f"- {warn}")
    return "\n".join(lines)


def run_bootstrap(
    config_path: str | Path = DEFAULT_CONFIG_PATH,
    repo_override: str | None = None,
    dry_run: bool = False,
    summary_file: str | Path | None = None,
    token: str | None = None,
) -> tuple[int, BootstrapStats, str]:
    config = load_config(config_path)
    errors = validate_config(config)
    if errors:
        msg = "Invalid config.json:\n" + "\n".join(f"  - {e}" for e in errors)
        return 1, BootstrapStats(), msg

    repo_str = (
        repo_override
        or os.environ.get("GITHUB_REPOSITORY")
        or config["project"]["repo"]
    )
    owner, repo = parse_repo(repo_str)

    resolved_token = token if token is not None else get_env_token("GITHUB_TOKEN", "GH_TOKEN")
    if not dry_run and not resolved_token:
        return (
            1,
            BootstrapStats(),
            "ERROR: GITHUB_TOKEN environment variable is required when not running with --dry-run.",
        )

    client = GitHubClient(token=resolved_token, dry_run=dry_run)
    live_read = client.has_token
    stats = BootstrapStats()
    if dry_run and not live_read:
        stats.mode_note = (
            "Offline dry-run (no GITHUB_TOKEN set): showing full creation plan from config.json."
        )
    elif dry_run and live_read:
        stats.mode_note = (
            "Online dry-run (read-only API inspection): showing exact diff against live repository."
        )

    sync_labels(client, owner, repo, config, stats, live_read=live_read)
    milestone_numbers = sync_milestones(client, owner, repo, config, stats, live_read=live_read)
    sync_issues_and_sub_issues(
        client,
        owner,
        repo,
        config,
        milestone_numbers,
        stats,
        live_read=live_read,
    )

    markdown = format_summary_markdown(f"{owner}/{repo}", dry_run, stats, config)
    append_markdown_summary(summary_file, markdown)
    return 0, stats, markdown


def build_arg_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        description="Idempotently bootstrap Akshar GitHub labels, milestones, epics, and sub-issues."
    )
    parser.add_argument(
        "--config",
        default=str(DEFAULT_CONFIG_PATH),
        help="Path to declarative project config JSON (default: scripts/project/config.json).",
    )
    parser.add_argument(
        "--repo",
        default=None,
        help="Target GitHub repository 'owner/repo' (defaults to GITHUB_REPOSITORY or config.json).",
    )
    parser.add_argument(
        "--dry-run",
        action="store_true",
        help="Preview changes without modifying GitHub.",
    )
    parser.add_argument(
        "--summary-file",
        default=None,
        help="Optional Markdown file path to append summary (e.g. $GITHUB_STEP_SUMMARY).",
    )
    return parser


def main(argv: list[str] | None = None) -> int:
    args = build_arg_parser().parse_args(argv)
    try:
        code, _, output = run_bootstrap(
            config_path=args.config,
            repo_override=args.repo,
            dry_run=args.dry_run,
            summary_file=args.summary_file,
        )
    except (GitHubAPIError, ValueError, OSError) as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 1
    print(output)
    return code


if __name__ == "__main__":
    raise SystemExit(main())
