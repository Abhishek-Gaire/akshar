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
"""Non-destructive daily reconciliation auditor for Akshar (अक्षर) GitHub Project & Repository.

Inspects repository issues, milestones, labels (via GITHUB_TOKEN), GitHub Project v2
items (when PROJECT_TOKEN is configured), and local roadmap/wiki documentation to detect
all 8 structural anomaly classes without mutating or closing any issues.
"""

from __future__ import annotations

import argparse
import datetime
import json
import os
import sys
from pathlib import Path
from typing import Any

SCRIPT_DIR = Path(__file__).resolve().parent
REPO_ROOT = SCRIPT_DIR.parent.parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from github_client import (  # noqa: E402
    DEFAULT_CONFIG_PATH,
    GitHubAPIError,
    GitHubClient,
    append_markdown_summary,
    extract_issue_key,
    get_env_token,
    has_completion_evidence,
    load_config,
    parse_repo,
    resolve_workstream,
    title_similarity,
    validate_config,
)
from sync_project_v2 import (  # noqa: E402
    GQL_USER_PROJECTS,
    _fetch_project_items_by_issue_number,
)


def _issue_labels(issue: dict[str, Any]) -> list[str]:
    result: list[str] = []
    for lbl in issue.get("labels") or []:
        if isinstance(lbl, dict) and lbl.get("name"):
            result.append(str(lbl["name"]))
        elif isinstance(lbl, str):
            result.append(lbl)
    return result


def _parse_iso_utc(ts: str | None) -> datetime.datetime | None:
    if not ts:
        return None
    cleaned = ts.strip()
    if cleaned.endswith("Z"):
        cleaned = cleaned[:-1] + "+00:00"
    try:
        dt = datetime.datetime.fromisoformat(cleaned)
        if dt.tzinfo is None:
            dt = dt.replace(tzinfo=datetime.timezone.utc)
        return dt.astimezone(datetime.timezone.utc)
    except ValueError:
        return None


# --- The 8 Non-Destructive Reconciliation Anomaly Detectors ---


def check_missing_from_project(
    issues: list[dict[str, Any]],
    project_items_by_number: dict[int, dict[str, Any]] | None,
) -> list[dict[str, Any]]:
    """Anomaly 1: Repository issues absent from the central GitHub Project v2."""
    if project_items_by_number is None:
        return []
    findings: list[dict[str, Any]] = []
    for issue in issues:
        num = int(issue["number"])
        if num not in project_items_by_number:
            findings.append(
                {
                    "issue": num,
                    "title": issue.get("title", ""),
                    "state": issue.get("state", "open"),
                    "detail": f"Issue #{num} is not enrolled in the central Project.",
                }
            )
    return findings


def check_workstream_mismatches(
    issues: list[dict[str, Any]],
    project_items_by_number: dict[int, dict[str, Any]] | None,
    config: dict[str, Any],
) -> list[dict[str, Any]]:
    """Anomaly 2: Missing or mismatched Workstream assignments vs deterministic area:* labels."""
    findings: list[dict[str, Any]] = []
    for issue in issues:
        num = int(issue["number"])
        labels = _issue_labels(issue)
        expected_ws = resolve_workstream(labels, config)
        labels_lower = {l.lower() for l in labels}

        if expected_ws is None:
            if str(issue.get("state", "open")) == "open" and "needs-triage" not in labels_lower:
                findings.append(
                    {
                        "issue": num,
                        "expected_workstream": None,
                        "actual_workstream": None,
                        "detail": (
                            f"Open issue #{num} has no area:* or workstream-mapped label "
                            f"and is not marked `needs-triage`."
                        ),
                    }
                )
            continue

        if project_items_by_number is not None and num in project_items_by_number:
            actual_ws = (project_items_by_number[num].get("values") or {}).get("Workstream")
            if actual_ws != expected_ws:
                findings.append(
                    {
                        "issue": num,
                        "expected_workstream": expected_ws,
                        "actual_workstream": actual_ws,
                        "detail": (
                            f"Issue #{num} Project Workstream is {actual_ws!r} "
                            f"but labels map deterministically to {expected_ws!r}."
                        ),
                    }
                )
    return findings


def check_missing_milestones(
    issues: list[dict[str, Any]],
    project_items_by_number: dict[int, dict[str, Any]] | None,
    config: dict[str, Any],
) -> list[dict[str, Any]]:
    """Anomaly 3: Missing milestones on release-blocker or P0/P1 open issues."""
    findings: list[dict[str, Any]] = []
    spec_by_key = {s["key"]: s for s in config.get("issues", [])}
    high_priorities = {"P0 - Critical", "P1 - High"}

    for issue in issues:
        if str(issue.get("state", "open")) != "open":
            continue
        if issue.get("milestone") is not None:
            continue
        num = int(issue["number"])
        labels_lower = {l.lower() for l in _issue_labels(issue)}
        proj_priority = None
        if project_items_by_number is not None and num in project_items_by_number:
            proj_priority = (project_items_by_number[num].get("values") or {}).get("Priority")

        key = extract_issue_key(issue.get("body"))
        cfg_priority = (spec_by_key.get(key) or {}).get("priority") if key else None
        priority = proj_priority or cfg_priority

        if "release-blocker" in labels_lower or priority in high_priorities:
            findings.append(
                {
                    "issue": num,
                    "priority": priority,
                    "release_blocker": "release-blocker" in labels_lower,
                    "detail": (
                        f"Open high-priority / release-blocker issue #{num} "
                        f"(priority={priority!r}) has no Milestone assigned."
                    ),
                }
            )
    return findings


def check_inconsistent_statuses(
    issues: list[dict[str, Any]],
    project_items_by_number: dict[int, dict[str, Any]] | None,
) -> list[dict[str, Any]]:
    """Anomaly 4: Contradictions between GitHub issue state/labels and Project Status."""
    if project_items_by_number is None:
        return []
    findings: list[dict[str, Any]] = []
    for issue in issues:
        num = int(issue["number"])
        item = project_items_by_number.get(num)
        if not item:
            continue
        status = (item.get("values") or {}).get("Status")
        state = str(issue.get("state", "open")).lower()
        state_reason = str(issue.get("state_reason") or "").lower()
        labels_lower = {l.lower() for l in _issue_labels(issue)}

        if state == "closed" and state_reason in ("not_planned", "duplicate") and status == "Done":
            findings.append(
                {
                    "issue": num,
                    "status": status,
                    "state": state,
                    "state_reason": state_reason,
                    "detail": (
                        f"Issue #{num} closed as `{state_reason}` must be `Deferred`, not `Done`."
                    ),
                }
            )
        elif state == "open" and status == "Done":
            findings.append(
                {
                    "issue": num,
                    "status": status,
                    "state": state,
                    "detail": f"Open issue #{num} is marked `Done` in Project.",
                }
            )
        elif state == "open" and "blocked" in labels_lower and status != "Blocked":
            findings.append(
                {
                    "issue": num,
                    "status": status,
                    "state": state,
                    "detail": f"Issue #{num} carries `blocked` label but Project Status is {status!r}.",
                }
            )
        elif state == "open" and status == "Blocked" and "blocked" not in labels_lower:
            findings.append(
                {
                    "issue": num,
                    "status": status,
                    "state": state,
                    "detail": f"Issue #{num} has Project Status `Blocked` without the `blocked` label.",
                }
            )
        elif (
            state == "closed"
            and state_reason == "completed"
            and status in ("Backlog", "Ready", "In Progress")
        ):
            findings.append(
                {
                    "issue": num,
                    "status": status,
                    "state": state,
                    "state_reason": state_reason,
                    "detail": f"Closed completed issue #{num} still has active Status {status!r}.",
                }
            )
    return findings


def check_stale_blocked(
    issues: list[dict[str, Any]],
    project_items_by_number: dict[int, dict[str, Any]] | None,
    now_utc: datetime.datetime | None = None,
    stale_days: int = 14,
) -> list[dict[str, Any]]:
    """Anomaly 5: Open blocked issues with no updates for more than `stale_days` days."""
    ref_now = now_utc or datetime.datetime.now(datetime.timezone.utc)
    findings: list[dict[str, Any]] = []
    for issue in issues:
        if str(issue.get("state", "open")).lower() != "open":
            continue
        num = int(issue["number"])
        labels_lower = {l.lower() for l in _issue_labels(issue)}
        proj_status = (
            (project_items_by_number.get(num) or {}).get("values", {}).get("Status")
            if project_items_by_number is not None
            else None
        )
        if "blocked" not in labels_lower and proj_status != "Blocked":
            continue
        updated_at = _parse_iso_utc(issue.get("updated_at"))
        if updated_at is None:
            continue
        age_days = (ref_now - updated_at).days
        if age_days > stale_days:
            findings.append(
                {
                    "issue": num,
                    "title": issue.get("title", ""),
                    "age_days": age_days,
                    "detail": (
                        f"Blocked issue #{num} has been unupdated for {age_days} days "
                        f"(threshold: >{stale_days} days)."
                    ),
                }
            )
    return findings


def check_potential_duplicates(
    issues: list[dict[str, Any]],
    similarity_threshold: float = 0.78,
) -> list[dict[str, Any]]:
    """Anomaly 6: Open issues with highly similar normalized titles."""
    open_issues = [
        i
        for i in issues
        if str(i.get("state", "open")).lower() == "open"
        and "duplicate" not in {l.lower() for l in _issue_labels(i)}
    ]
    findings: list[dict[str, Any]] = []
    for idx in range(len(open_issues)):
        a = open_issues[idx]
        for jdx in range(idx + 1, len(open_issues)):
            b = open_issues[jdx]
            score = title_similarity(str(a.get("title", "")), str(b.get("title", "")))
            if score >= similarity_threshold:
                findings.append(
                    {
                        "issue_a": int(a["number"]),
                        "issue_b": int(b["number"]),
                        "similarity": round(score, 3),
                        "detail": (
                            f"Open issues #{a['number']} and #{b['number']} have high title "
                            f"similarity ({score:.2f}): {a.get('title', '')!r} vs {b.get('title', '')!r}."
                        ),
                    }
                )
    return findings


def check_missing_completion_evidence(
    issues: list[dict[str, Any]],
    comments_by_issue: dict[int, list[str]] | None = None,
    timeline_by_issue: dict[int, list[dict[str, Any]]] | None = None,
) -> list[dict[str, Any]]:
    """Anomaly 7: Closed `completed` issues lacking verifiable commit/PR/release evidence."""
    findings: list[dict[str, Any]] = []
    for issue in issues:
        if str(issue.get("state", "open")).lower() != "closed":
            continue
        state_reason = str(issue.get("state_reason") or "completed").lower()
        if state_reason != "completed":
            continue
        num = int(issue["number"])
        comments = (comments_by_issue or {}).get(num, [])
        timeline = (timeline_by_issue or {}).get(num, [])
        if not has_completion_evidence(
            issue.get("body"),
            comments_bodies=comments,
            timeline_events=timeline,
        ):
            findings.append(
                {
                    "issue": num,
                    "title": issue.get("title", ""),
                    "detail": (
                        f"Closed completed issue #{num} lacks linked merged PR, commit SHA, "
                        f"or release evidence in body/comments/timeline."
                    ),
                }
            )
    return findings


def check_milestone_doc_drift(
    repo_milestones: list[dict[str, Any]] | None,
    config: dict[str, Any],
    repo_root: str | Path | None = None,
) -> list[dict[str, Any]]:
    """Anomaly 8: Drift between configured/live milestones, ROADMAP.md, and wiki/manifest.json."""
    findings: list[dict[str, Any]] = []
    root = Path(repo_root) if repo_root else REPO_ROOT
    configured_titles = {str(m["title"]) for m in config.get("milestones", [])}

    if repo_milestones is not None:
        live_titles = {
            str(m["title"]) for m in repo_milestones if isinstance(m, dict) and m.get("title")
        }
        open_live_titles = {
            str(m["title"])
            for m in repo_milestones
            if isinstance(m, dict)
            and m.get("title")
            and str(m.get("state", "open")).lower() == "open"
        }
        for missing in sorted(configured_titles - live_titles):
            findings.append(
                {
                    "source": "milestones",
                    "detail": f"Configured milestone missing from repository: {missing!r}.",
                }
            )
        for extra in sorted(open_live_titles - configured_titles):
            findings.append(
                {
                    "source": "milestones",
                    "detail": f"Live open milestone not tracked in scripts/project/config.json: {extra!r}.",
                }
            )

    roadmap_path = root / "ROADMAP.md"
    if not roadmap_path.is_file():
        findings.append(
            {"source": "ROADMAP.md", "detail": "ROADMAP.md is missing from repository root."}
        )
    else:
        roadmap_text = roadmap_path.read_text(encoding="utf-8")
        expected_anchors = (
            "Phase 1",
            "Phase 2",
            "Phase 3",
            "Phase 4",
            "Phase 5",
            "Akshar Corpus",
            "Akshar Benchmark",
            "Akshar SDK",
            "iOS",
        )
        missing_anchors = [a for a in expected_anchors if a not in roadmap_text]
        if missing_anchors:
            findings.append(
                {
                    "source": "ROADMAP.md",
                    "detail": f"ROADMAP.md missing expected milestone anchors: {', '.join(missing_anchors)}.",
                }
            )

    wiki_manifest_path = root / "wiki" / "manifest.json"
    if wiki_manifest_path.is_file():
        try:
            manifest = json.loads(wiki_manifest_path.read_text(encoding="utf-8"))
            if manifest.get("repository") != config["project"]["repo"]:
                findings.append(
                    {
                        "source": "wiki/manifest.json",
                        "detail": (
                            f"wiki/manifest.json repository {manifest.get('repository')!r} "
                            f"differs from config.json {config['project']['repo']!r}."
                        ),
                    }
                )
            pages = manifest.get("pages") or []
            page_ids = {
                str(p.get("slug") or p.get("id") or p.get("page") or p.get("file", "")).replace(".md", "")
                for p in pages
                if isinstance(p, dict)
            }
            for expected_page in ("Roadmap", "Development-Progress"):
                if expected_page not in page_ids:
                    findings.append(
                        {
                            "source": "wiki/manifest.json",
                            "detail": f"Expected tracking wiki page {expected_page!r} missing from wiki/manifest.json.",
                        }
                    )
        except (json.JSONDecodeError, OSError) as exc:
            findings.append(
                {
                    "source": "wiki/manifest.json",
                    "detail": f"Failed to parse wiki/manifest.json: {exc}",
                }
            )
    else:
        findings.append(
            {
                "source": "wiki/manifest.json",
                "detail": "wiki/manifest.json not found; unable to cross-check wiki roadmap sync.",
            }
        )

    return findings


def run_reconciliation_checks(
    issues: list[dict[str, Any]],
    repo_milestones: list[dict[str, Any]] | None,
    project_items_by_number: dict[int, dict[str, Any]] | None,
    config: dict[str, Any],
    comments_by_issue: dict[int, list[str]] | None = None,
    timeline_by_issue: dict[int, list[dict[str, Any]]] | None = None,
    repo_root: str | Path | None = None,
    now_utc: datetime.datetime | None = None,
    stale_days: int = 14,
    duplicate_threshold: float = 0.78,
) -> dict[str, Any]:
    """Run all 8 non-destructive anomaly detectors and return a structured report."""
    anomalies = {
        "missing_from_project": check_missing_from_project(issues, project_items_by_number),
        "workstream_mismatch": check_workstream_mismatches(issues, project_items_by_number, config),
        "missing_milestone": check_missing_milestones(issues, project_items_by_number, config),
        "inconsistent_status": check_inconsistent_statuses(issues, project_items_by_number),
        "stale_blocked": check_stale_blocked(
            issues, project_items_by_number, now_utc=now_utc, stale_days=stale_days
        ),
        "potential_duplicates": check_potential_duplicates(
            issues, similarity_threshold=duplicate_threshold
        ),
        "missing_completion_evidence": check_missing_completion_evidence(
            issues, comments_by_issue=comments_by_issue, timeline_by_issue=timeline_by_issue
        ),
        "milestone_doc_drift": check_milestone_doc_drift(
            repo_milestones, config, repo_root=repo_root
        ),
    }
    total = sum(len(v) for v in anomalies.values())
    return {
        "generated_at_utc": (now_utc or datetime.datetime.now(datetime.timezone.utc)).isoformat(),
        "repository": config["project"]["repo"],
        "project_name": config["project"]["name"],
        "project_checked": project_items_by_number is not None,
        "issues_inspected": len(issues),
        "total_anomalies": total,
        "anomalies": anomalies,
    }


def format_report_markdown(report: dict[str, Any]) -> str:
    labels_human = {
        "missing_from_project": "1. Issues Missing from Project",
        "workstream_mismatch": "2. Workstream Mismatches / Unmapped",
        "missing_milestone": "3. Missing Milestones (P0/P1 / Release Blockers)",
        "inconsistent_status": "4. Inconsistent Project Statuses",
        "stale_blocked": "5. Stale Blocked Issues (>14d)",
        "potential_duplicates": "6. Potential Duplicate Open Issues",
        "missing_completion_evidence": "7. Closed Issues Lacking Completion Evidence",
        "milestone_doc_drift": "8. Milestone & Documentation Drift",
    }
    lines = [
        f"## Akshar Project Reconciliation Audit (`{report['repository']}`)",
        "",
        f"- **Generated (UTC):** `{report['generated_at_utc']}`",
        f"- **Issues Inspected:** {report['issues_inspected']}",
        f"- **Project v2 Inspected:** `{'yes' if report['project_checked'] else 'skipped (PROJECT_TOKEN not configured)'}`",
        f"- **Total Anomalies Found:** **{report['total_anomalies']}** *(read-only audit; zero issues modified)*",
        "",
        "| Check | Findings |",
        "| :--- | :---: |",
    ]
    anomalies = report["anomalies"]
    for key, title in labels_human.items():
        count = len(anomalies.get(key, []))
        if key in ("missing_from_project", "inconsistent_status") and not report["project_checked"]:
            badge = "skipped (`PROJECT_TOKEN` unset)"
        else:
            badge = str(count)
        lines.append(f"| {title} | {badge} |")

    for key, title in labels_human.items():
        items = anomalies.get(key, [])
        if not items:
            continue
        lines.append("")
        lines.append(f"### {title}")
        for entry in items[:50]:
            lines.append(f"- {entry['detail']}")
        if len(items) > 50:
            lines.append(f"- *... and {len(items) - 50} more findings (see JSON report).*")

    return "\n".join(lines)


def build_arg_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        description="Run non-destructive reconciliation checks for Akshar GitHub Project & Repository."
    )
    parser.add_argument(
        "--config",
        default=str(DEFAULT_CONFIG_PATH),
        help="Path to declarative project config JSON.",
    )
    parser.add_argument(
        "--repo",
        default=None,
        help="Target repository 'owner/repo'.",
    )
    parser.add_argument(
        "--stale-blocked-days",
        type=int,
        default=14,
        help="Days after which an unupdated blocked issue is flagged as stale (default: 14).",
    )
    parser.add_argument(
        "--duplicate-threshold",
        type=float,
        default=0.78,
        help="Normalized title similarity threshold for potential duplicate detection (default: 0.78).",
    )
    parser.add_argument(
        "--offline",
        action="store_true",
        help="Run local documentation/config drift audit only without GitHub API requests.",
    )
    parser.add_argument(
        "--json-out",
        default=None,
        help="Optional path to write full machine-readable JSON report.",
    )
    parser.add_argument(
        "--summary-file",
        default=None,
        help="Optional Markdown file path to append audit summary (e.g. $GITHUB_STEP_SUMMARY).",
    )
    return parser


def main(argv: list[str] | None = None) -> int:
    args = build_arg_parser().parse_args(argv)
    try:
        config = load_config(args.config)
        errors = validate_config(config)
        if errors:
            print("Invalid config.json:\n" + "\n".join(f"  - {e}" for e in errors), file=sys.stderr)
            return 1

        repo_str = args.repo or os.environ.get("GITHUB_REPOSITORY") or config["project"]["repo"]
        owner, repo = parse_repo(repo_str)

        issues: list[dict[str, Any]] = []
        repo_milestones: list[dict[str, Any]] | None = None
        project_items: dict[int, dict[str, Any]] | None = None
        comments_by_issue: dict[int, list[str]] = {}
        timeline_by_issue: dict[int, list[dict[str, Any]]] = {}

        repo_token = get_env_token("GITHUB_TOKEN", "GH_TOKEN")
        project_token = get_env_token("PROJECT_TOKEN")

        if not args.offline and repo_token:
            rest_client = GitHubClient(token=repo_token, dry_run=True)
            all_items = rest_client.paginate(
                f"/repos/{owner}/{repo}/issues", params={"state": "all"}
            )
            issues = [
                item for item in all_items if isinstance(item, dict) and "pull_request" not in item
            ]
            repo_milestones = rest_client.paginate(
                f"/repos/{owner}/{repo}/milestones", params={"state": "all"}
            )

            # Only fetch comments/timeline for closed `completed` issues that don't already show body evidence.
            for issue in issues:
                if (
                    str(issue.get("state", "open")).lower() == "closed"
                    and str(issue.get("state_reason") or "completed").lower() == "completed"
                    and not has_completion_evidence(issue.get("body"))
                ):
                    num = int(issue["number"])
                    try:
                        cmts = rest_client.paginate(f"/repos/{owner}/{repo}/issues/{num}/comments")
                        comments_by_issue[num] = [
                            str(c.get("body") or "") for c in cmts if isinstance(c, dict)
                        ]
                    except GitHubAPIError:
                        comments_by_issue[num] = []
                    try:
                        tl = rest_client.paginate(f"/repos/{owner}/{repo}/issues/{num}/timeline")
                        timeline_by_issue[num] = [e for e in tl if isinstance(e, dict)]
                    except GitHubAPIError:
                        timeline_by_issue[num] = []

        if not args.offline and project_token:
            gql_client = GitHubClient(token=project_token, dry_run=True)
            user_data = gql_client.graphql(
                GQL_USER_PROJECTS,
                {"login": config["project"]["owner"]},
                allow_in_dry_run=True,
            )
            nodes = (((user_data.get("user") or {}).get("projectsV2") or {}).get("nodes")) or []
            matched = next(
                (n for n in nodes if isinstance(n, dict) and n.get("title") == config["project"]["name"]),
                None,
            )
            if matched and matched.get("id"):
                project_items = _fetch_project_items_by_issue_number(gql_client, str(matched["id"]))

        report = run_reconciliation_checks(
            issues=issues,
            repo_milestones=repo_milestones,
            project_items_by_number=project_items,
            config=config,
            comments_by_issue=comments_by_issue,
            timeline_by_issue=timeline_by_issue,
            repo_root=REPO_ROOT,
            stale_days=args.stale_blocked_days,
            duplicate_threshold=args.duplicate_threshold,
        )
        markdown = format_report_markdown(report)

        if args.json_out:
            out_path = Path(args.json_out)
            out_path.parent.mkdir(parents=True, exist_ok=True)
            out_path.write_text(json.dumps(report, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

        append_markdown_summary(args.summary_file, markdown)
        print(markdown)
        return 0
    except (GitHubAPIError, ValueError, OSError) as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
