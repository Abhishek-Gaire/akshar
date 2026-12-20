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
"""Unit test suite for Akshar (अक्षर) GitHub project management & automation."""

from __future__ import annotations

import datetime
import re
import sys
import tempfile
import unittest
from pathlib import Path
from typing import Any

SCRIPT_DIR = Path(__file__).resolve().parent
REPO_ROOT = SCRIPT_DIR.parent.parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from bootstrap_repo import (  # noqa: E402
    BootstrapStats,
    run_bootstrap,
    sync_issues_and_sub_issues,
    sync_labels,
    sync_milestones,
)
from github_client import (  # noqa: E402
    DEFAULT_CONFIG_PATH,
    GitHubAPIError,
    extract_issue_key,
    extract_linked_issue_numbers,
    has_completion_evidence,
    load_config,
    render_issue_body,
    resolve_workstream,
    update_epic_sub_issues_section,
    validate_config,
)
from reconcile_project import (  # noqa: E402
    check_inconsistent_statuses,
    check_milestone_doc_drift,
    check_missing_completion_evidence,
    check_missing_from_project,
    check_missing_milestones,
    check_potential_duplicates,
    check_stale_blocked,
    check_workstream_mismatches,
    format_report_markdown,
    run_reconciliation_checks,
)
from sync_project_v2 import (  # noqa: E402
    compute_event_transitions,
    is_bot_event,
    render_views_checklist_markdown,
)


class FakeGitHubClient:
    """In-memory mock GitHub REST client to verify full bootstrap idempotency & fallback."""

    def __init__(self, native_sub_issues: bool = True) -> None:
        self.dry_run = False
        self.has_token = True
        self.native_sub_issues = native_sub_issues
        self.labels: dict[str, dict[str, Any]] = {}
        self.milestones: dict[int, dict[str, Any]] = {}
        self.issues: dict[int, dict[str, Any]] = {}
        self.sub_issues: dict[int, list[dict[str, Any]]] = {}
        self._next_ms = 1
        self._next_issue = 1

    def paginate(self, path: str, params: dict[str, Any] | None = None) -> list[Any]:
        if path.endswith("/labels"):
            return list(self.labels.values())
        if path.endswith("/milestones"):
            return list(self.milestones.values())
        if path.endswith("/issues"):
            return list(self.issues.values())
        if path.endswith("/sub_issues"):
            if not self.native_sub_issues:
                raise GitHubAPIError(404, "Sub-issues endpoint unavailable")
            num = int(path.split("/")[-2])
            return list(self.sub_issues.get(num, []))
        return []

    def request(
        self,
        method: str,
        path_or_url: str,
        payload: dict[str, Any] | None = None,
        params: dict[str, Any] | None = None,
        extra_headers: dict[str, str] | None = None,
    ) -> tuple[int, Any, dict[str, str]]:
        method = method.upper()
        payload = payload or {}

        if method == "POST" and path_or_url.endswith("/labels"):
            name = payload["name"]
            obj = {
                "name": name,
                "color": payload["color"],
                "description": payload["description"],
            }
            self.labels[name.lower()] = obj
            return 201, obj, {}

        if method == "PATCH" and "/labels/" in path_or_url:
            old_key = path_or_url.split("/labels/")[1].lower()
            new_name = payload.get("new_name", old_key)
            self.labels.pop(old_key, None)
            obj = {
                "name": new_name,
                "color": payload["color"],
                "description": payload["description"],
            }
            self.labels[new_name.lower()] = obj
            return 200, obj, {}

        if method == "POST" and path_or_url.endswith("/milestones"):
            num = self._next_ms
            self._next_ms += 1
            obj = {
                "number": num,
                "title": payload["title"],
                "description": payload.get("description", ""),
                "state": payload.get("state", "open"),
            }
            self.milestones[num] = obj
            return 201, obj, {}

        if method == "PATCH" and "/milestones/" in path_or_url:
            num = int(path_or_url.split("/")[-1])
            self.milestones[num].update(payload)
            return 200, self.milestones[num], {}

        if method == "POST" and path_or_url.endswith("/issues"):
            num = self._next_issue
            self._next_issue += 1
            obj = {
                "number": num,
                "id": 10000 + num,
                "node_id": f"I_node_{num}",
                "title": payload["title"],
                "body": payload.get("body", ""),
                "labels": [{"name": l} for l in payload.get("labels", [])],
                "milestone": {"number": payload["milestone"]} if "milestone" in payload else None,
                "state": "open",
            }
            self.issues[num] = obj
            return 201, obj, {}

        if method == "PATCH" and "/issues/" in path_or_url and not path_or_url.endswith("/sub_issues"):
            num = int(path_or_url.split("/")[-1])
            self.issues[num].update(payload)
            return 200, self.issues[num], {}

        if method == "POST" and path_or_url.endswith("/sub_issues"):
            if not self.native_sub_issues:
                raise GitHubAPIError(404, "Sub-issues endpoint unavailable")
            parent_num = int(path_or_url.split("/")[-2])
            child_id = int(payload["sub_issue_id"])
            existing = self.sub_issues.setdefault(parent_num, [])
            if any(item["id"] == child_id for item in existing):
                raise GitHubAPIError(422, "Sub-issue already linked")
            existing.append({"id": child_id})
            return 201, {"id": child_id}, {}

        raise AssertionError(f"Unhandled mock request: {method} {path_or_url}")


class TestConfigIntegrity(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.config = load_config(DEFAULT_CONFIG_PATH)

    def test_validate_config_has_zero_errors(self) -> None:
        errors = validate_config(self.config)
        self.assertEqual(errors, [], f"Config validation failed: {errors}")

    def test_exact_expected_schema_counts(self) -> None:
        self.assertEqual(len(self.config["status_options"]), 8)
        self.assertEqual(len(self.config["custom_fields"]), 7)
        fields = {f["name"]: f for f in self.config["custom_fields"]}
        self.assertEqual(len(fields["Workstream"]["options"]), 12)
        self.assertEqual(len(fields["Priority"]["options"]), 4)
        self.assertEqual(len(fields["Effort"]["options"]), 5)
        self.assertEqual(len(fields["Verification"]["options"]), 6)
        self.assertEqual(len(fields["Risk"]["options"]), 4)
        self.assertEqual(fields["Start Date"]["data_type"], "DATE")
        self.assertEqual(fields["Target Date"]["data_type"], "DATE")
        self.assertEqual(len(self.config["views"]), 13)
        self.assertEqual(len(self.config["labels"]), 49)
        self.assertEqual(len(self.config["milestones"]), 10)
        issues = self.config["issues"]
        self.assertGreaterEqual(len(issues), 32)
        self.assertLessEqual(len(issues), 38)
        epics = [i for i in issues if i["parent_key"] is None]
        subs = [i for i in issues if i["parent_key"] is not None]
        self.assertEqual(len(epics), 7)
        self.assertEqual(len(subs), 31)

    def test_all_preexisting_repo_labels_preserved(self) -> None:
        existing_10 = {
            "accessibility",
            "bug",
            "documentation",
            "duplicate",
            "enhancement",
            "good first issue",
            "help wanted",
            "invalid",
            "question",
            "wontfix",
        }
        configured = {lbl["name"] for lbl in self.config["labels"]}
        self.assertTrue(existing_10.issubset(configured))

    def test_all_workstreams_and_milestones_covered(self) -> None:
        fields = {f["name"]: f for f in self.config["custom_fields"]}
        all_ws = {o["name"] for o in fields["Workstream"]["options"]}
        covered_ws = {i["workstream"] for i in self.config["issues"]}
        self.assertEqual(covered_ws, all_ws)

        all_ms = {m["title"] for m in self.config["milestones"]}
        covered_ms = {i["milestone"] for i in self.config["issues"]}
        self.assertEqual(covered_ms, all_ms)

        epic_keys = {i["key"] for i in self.config["issues"] if i["parent_key"] is None}
        parents_with_children = {
            i["parent_key"] for i in self.config["issues"] if i["parent_key"] is not None
        }
        self.assertEqual(parents_with_children, epic_keys)

    def test_views_checklist_contains_all_13_views(self) -> None:
        md = render_views_checklist_markdown(self.config)
        for view in self.config["views"]:
            self.assertIn(view["name"], md)
            self.assertIn(view["layout"], md)
        self.assertIn("createProjectV2View", md)


class TestWorkstreamMapping(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.config = load_config(DEFAULT_CONFIG_PATH)

    def test_deterministic_priority_order(self) -> None:
        self.assertEqual(
            resolve_workstream(["area:android", "area:security"], self.config),
            "Security & Privacy",
        )
        self.assertEqual(
            resolve_workstream(["area:android", "privacy"], self.config),
            "Android Keyboard",
        )
        self.assertEqual(
            resolve_workstream(["privacy"], self.config),
            "Security & Privacy",
        )
        self.assertEqual(
            resolve_workstream(["AREA:IOS", "performance"], self.config),
            "iOS Keyboard",
        )
        self.assertEqual(
            resolve_workstream(["transliteration", "nepali-language"], self.config),
            "Akshar Engine",
        )
        self.assertIsNone(resolve_workstream(["needs-triage", "help wanted"], self.config))


class TestRenderingAndIdempotency(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.config = load_config(DEFAULT_CONFIG_PATH)

    def test_render_issue_body_roundtrip_and_no_false_evidence(self) -> None:
        spec = self.config["issues"][0]
        body = render_issue_body(spec, self.config)
        self.assertEqual(extract_issue_key(body), spec["key"])
        for num in range(1, 11):
            self.assertIn(f"## {num}. ", body)
        # Freshly rendered template describing *required* evidence must NOT count as evidence!
        self.assertFalse(has_completion_evidence(body))

    def test_epic_sub_issues_checklist_fallback_is_idempotent(self) -> None:
        spec = self.config["issues"][0]
        body = render_issue_body(spec, self.config)
        refs = [(12, "Child A", False), (15, "Child B", True)]
        once = update_epic_sub_issues_section(body, refs)
        twice = update_epic_sub_issues_section(once, refs)
        self.assertEqual(once, twice)
        self.assertIn("- [ ] #12 Child A", once)
        self.assertIn("- [x] #15 Child B", once)
        self.assertEqual(extract_issue_key(once), spec["key"])

        updated_refs = [(12, "Child A", True), (15, "Child B", True)]
        updated = update_epic_sub_issues_section(once, updated_refs)
        self.assertIn("- [x] #12 Child A", updated)
        self.assertEqual(updated.count("## Sub-Issues"), 1)


class TestPRLinkExtractionAndEvidence(unittest.TestCase):
    def test_extract_linked_issue_numbers(self) -> None:
        pr_body = (
            "Fixes #12 and closes #34.\n"
            "Also resolves Rajsitaula/akshar#56 and Refs https://github.com/Rajsitaula/akshar/issues/78.\n"
            "Ignore external: Fixes other/repo#999.\n"
            "```md\nCloses #888\n```\n"
            "Inline `Fixes #777` should also be ignored.\n"
        )
        nums = extract_linked_issue_numbers(pr_body, repo_full_name="Rajsitaula/akshar")
        self.assertEqual(nums, [12, 34, 56, 78])

    def test_completion_evidence_detection(self) -> None:
        self.assertFalse(has_completion_evidence("Plain description with no links.", ["Looks good!"]))
        self.assertTrue(
            has_completion_evidence(
                "Body",
                comments_bodies=["Resolved via https://github.com/Rajsitaula/akshar/pull/42"],
            )
        )
        self.assertTrue(
            has_completion_evidence("Body", comments_bodies=["Fixed in #19 and verified."])
        )
        self.assertTrue(
            has_completion_evidence("Body", comments_bodies=["Landed in commit 8a9b0c1d."])
        )
        self.assertTrue(
            has_completion_evidence(
                "Body",
                timeline_events=[{"event": "closed", "commit_id": "deadbeef123456"}],
            )
        )
        self.assertTrue(
            has_completion_evidence(
                "Body",
                timeline_events=[
                    {
                        "event": "cross-referenced",
                        "source": {"issue": {"pull_request": {"merged_at": "2026-12-19T00:00:00Z"}}},
                    }
                ],
            )
        )
        # Unmerged PR cross-reference alone is NOT completion evidence!
        self.assertFalse(
            has_completion_evidence(
                "Body",
                timeline_events=[
                    {
                        "event": "cross-referenced",
                        "source": {"issue": {"pull_request": {"merged_at": None}}},
                    }
                ],
            )
        )


class TestEventTransitions(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.config = load_config(DEFAULT_CONFIG_PATH)

    def test_community_issue_opened_gets_needs_triage_not_bug(self) -> None:
        payload = {
            "action": "opened",
            "issue": {
                "number": 101,
                "node_id": "I_101",
                "body": "Keyboard lags when typing.",
                "labels": [],
                "state": "open",
            },
        }
        plan = compute_event_transitions("issues", payload, self.config)
        self.assertEqual(plan.repo_labels_to_add, ["needs-triage"])
        self.assertNotIn("bug", plan.repo_labels_to_add)
        self.assertEqual(len(plan.project_updates), 1)
        self.assertEqual(plan.project_updates[0].set_status, "Backlog")

    def test_pr_events_never_mark_issue_done(self) -> None:
        for action, draft, merged, expected_status in (
            ("opened", True, False, "In Progress"),
            ("opened", False, False, "Review"),
            ("ready_for_review", False, False, "Review"),
            ("closed", False, True, "Testing"),
        ):
            payload = {
                "action": action,
                "repository": {"full_name": "Rajsitaula/akshar"},
                "pull_request": {
                    "number": 55,
                    "title": "Improve phonetic weights",
                    "body": "Closes #12",
                    "draft": draft,
                    "merged": merged,
                },
            }
            plan = compute_event_transitions("pull_request", payload, self.config)
            self.assertEqual(len(plan.project_updates), 1)
            self.assertEqual(plan.project_updates[0].issue_number, 12)
            self.assertEqual(plan.project_updates[0].set_status, expected_status)
            self.assertNotEqual(plan.project_updates[0].set_status, "Done")

    def test_issue_closed_reasons_and_evidence_gate(self) -> None:
        base_issue = {
            "number": 20,
            "node_id": "I_20",
            "body": "Body",
            "labels": [{"name": "area:engine"}],
            "state": "closed",
        }
        # 1. completed WITH evidence -> Done
        plan_done = compute_event_transitions(
            "issues",
            {"action": "closed", "issue": {**base_issue, "state_reason": "completed"}},
            self.config,
            evidence_present=True,
        )
        self.assertEqual(plan_done.project_updates[0].set_status, "Done")
        self.assertEqual(plan_done.repo_labels_to_add, [])

        # 2. completed WITHOUT evidence -> Review + needs-evidence
        plan_no_ev = compute_event_transitions(
            "issues",
            {"action": "closed", "issue": {**base_issue, "state_reason": "completed"}},
            self.config,
            evidence_present=False,
        )
        self.assertEqual(plan_no_ev.project_updates[0].set_status, "Review")
        self.assertEqual(plan_no_ev.repo_labels_to_add, ["needs-evidence"])
        self.assertTrue(plan_no_ev.warnings)

        # 3. not_planned -> Deferred (NEVER Done)
        plan_np = compute_event_transitions(
            "issues",
            {"action": "closed", "issue": {**base_issue, "state_reason": "not_planned"}},
            self.config,
            evidence_present=True,
        )
        self.assertEqual(plan_np.project_updates[0].set_status, "Deferred")
        self.assertEqual(plan_np.repo_labels_to_add, [])

    def test_reopened_and_blocked_transitions(self) -> None:
        reopen_plan = compute_event_transitions(
            "issues",
            {
                "action": "reopened",
                "issue": {
                    "number": 21,
                    "node_id": "I_21",
                    "body": "",
                    "labels": [{"name": "area:android"}],
                    "state": "open",
                },
            },
            self.config,
        )
        self.assertEqual(reopen_plan.project_updates[0].set_status, "Ready")
        self.assertEqual(reopen_plan.project_updates[0].set_workstream, "Android Keyboard")

        unblock_plan = compute_event_transitions(
            "issues",
            {
                "action": "unlabeled",
                "label": {"name": "blocked"},
                "issue": {
                    "number": 22,
                    "node_id": "I_22",
                    "body": "",
                    "labels": [{"name": "area:website"}],
                    "state": "open",
                },
            },
            self.config,
            current_status="Blocked",
        )
        self.assertEqual(unblock_plan.project_updates[0].set_status, "Ready")
        self.assertEqual(unblock_plan.project_updates[0].set_workstream, "Website")

    def test_bot_event_detection(self) -> None:
        self.assertTrue(is_bot_event({"sender": {"type": "Bot", "login": "github-actions[bot]"}}))
        self.assertFalse(is_bot_event({"sender": {"type": "User", "login": "Rajsitaula"}}))


class TestReconciliationDetectors(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.config = load_config(DEFAULT_CONFIG_PATH)

    def test_all_8_anomaly_detectors(self) -> None:
        now = datetime.datetime(2026, 12, 20, 0, 0, tzinfo=datetime.timezone.utc)
        issues = [
            {
                "number": 1,
                "title": "Fix Bakaman shift layer on Samsung One UI",
                "state": "open",
                "labels": [{"name": "area:android"}, {"name": "release-blocker"}],
                "milestone": None,  # Triggers #3 missing_milestone
                "updated_at": "2026-12-19T00:00:00Z",
                "body": "",
            },
            {
                "number": 2,
                "title": "Fix Bakaman shift layer on Samsung One UI devices",  # Triggers #6 duplicate with #1
                "state": "open",
                "labels": [{"name": "area:android"}, {"name": "blocked"}],
                "milestone": {"title": "Milestone 1 - Android Alpha Foundation (v0.1.0)"},
                "updated_at": "2026-11-01T00:00:00Z",  # Triggers #5 stale_blocked (>14d)
                "body": "",
            },
            {
                "number": 3,
                "title": "Closed not planned task wrongly marked Done",
                "state": "closed",
                "state_reason": "not_planned",
                "labels": [{"name": "area:engine"}],
                "milestone": {"title": "Milestone 2 - Language Intelligence & Dictionaries (v0.2.0)"},
                "updated_at": "2026-12-18T00:00:00Z",
                "body": "",
            },
            {
                "number": 4,
                "title": "Closed completed task without evidence",
                "state": "closed",
                "state_reason": "completed",
                "labels": [{"name": "area:ios"}],
                "milestone": {"title": "Milestone 7 - Native iOS Alpha (v0.6.0)"},
                "updated_at": "2026-12-18T00:00:00Z",
                "body": "Done!",  # Triggers #7 missing_completion_evidence
            },
        ]
        project_items = {
            # Issue #1 intentionally omitted -> Triggers #1 missing_from_project
            2: {"item_id": "PVTI_2", "values": {"Status": "In Progress", "Workstream": "Akshar Engine"}},
            # #2 triggers #2 workstream_mismatch (expected Android Keyboard) AND #4 inconsistent_status (blocked label vs In Progress)
            3: {"item_id": "PVTI_3", "values": {"Status": "Done", "Workstream": "Akshar Engine"}},
            # #3 triggers #4 inconsistent_status (not_planned vs Done)
            4: {"item_id": "PVTI_4", "values": {"Status": "Done", "Workstream": "iOS Keyboard"}},
        }

        self.assertEqual(len(check_missing_from_project(issues, project_items)), 1)
        self.assertEqual(len(check_workstream_mismatches(issues, project_items, self.config)), 1)
        self.assertEqual(len(check_missing_milestones(issues, project_items, self.config)), 1)
        self.assertEqual(len(check_inconsistent_statuses(issues, project_items)), 2)
        self.assertEqual(len(check_stale_blocked(issues, project_items, now_utc=now, stale_days=14)), 1)
        self.assertEqual(len(check_potential_duplicates(issues, similarity_threshold=0.78)), 1)
        self.assertEqual(len(check_missing_completion_evidence(issues)), 1)

        # #8 milestone_doc_drift: missing configured milestones in mock repo_milestones
        drift = check_milestone_doc_drift(
            repo_milestones=[{"title": "Unconfigured Rogue Milestone", "state": "open"}],
            config=self.config,
            repo_root=REPO_ROOT,
        )
        self.assertGreaterEqual(len(drift), 11)

        # Full aggregated report + markdown formatting
        report = run_reconciliation_checks(
            issues=issues,
            repo_milestones=[{"title": m["title"], "state": "open"} for m in self.config["milestones"]],
            project_items_by_number=project_items,
            config=self.config,
            repo_root=REPO_ROOT,
            now_utc=now,
        )
        self.assertEqual(report["anomalies"]["milestone_doc_drift"], [])
        self.assertGreater(report["total_anomalies"], 0)
        md = format_report_markdown(report)
        self.assertIn("Akshar Project Reconciliation Audit", md)


class TestBootstrapDryRunAndIdempotency(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.config = load_config(DEFAULT_CONFIG_PATH)

    def test_dry_run_bootstrap_succeeds_without_token(self) -> None:
        with tempfile.TemporaryDirectory() as tmpdir:
            summary = Path(tmpdir) / "summary.md"
            code, stats, output = run_bootstrap(
                config_path=DEFAULT_CONFIG_PATH,
                dry_run=True,
                summary_file=summary,
                token="",
            )
            self.assertEqual(code, 0)
            self.assertEqual(stats.labels_created, 49)
            self.assertEqual(stats.milestones_created, 10)
            self.assertEqual(stats.epics_created, 7)
            self.assertEqual(stats.sub_issues_created, 31)
            self.assertEqual(stats.sub_links_native_created, 31)
            self.assertTrue(summary.is_file())
            self.assertIn("DRY RUN", output)

    def test_live_bootstrap_is_100_percent_idempotent_native_sub_issues(self) -> None:
        client = FakeGitHubClient(native_sub_issues=True)
        stats1 = BootstrapStats()
        sync_labels(client, "Rajsitaula", "akshar", self.config, stats1, live_read=True)
        ms1 = sync_milestones(client, "Rajsitaula", "akshar", self.config, stats1, live_read=True)
        sync_issues_and_sub_issues(client, "Rajsitaula", "akshar", self.config, ms1, stats1, live_read=True)
        self.assertEqual(stats1.labels_created, 49)
        self.assertEqual(stats1.milestones_created, 10)
        self.assertEqual(stats1.epics_created, 7)
        self.assertEqual(stats1.sub_issues_created, 31)
        self.assertEqual(stats1.sub_links_native_created, 31)

        # Second run MUST create/update ZERO duplicates!
        stats2 = BootstrapStats()
        sync_labels(client, "Rajsitaula", "akshar", self.config, stats2, live_read=True)
        ms2 = sync_milestones(client, "Rajsitaula", "akshar", self.config, stats2, live_read=True)
        sync_issues_and_sub_issues(client, "Rajsitaula", "akshar", self.config, ms2, stats2, live_read=True)
        self.assertEqual(stats2.labels_created, 0)
        self.assertEqual(stats2.labels_updated, 0)
        self.assertEqual(stats2.labels_unchanged, 49)
        self.assertEqual(stats2.milestones_created, 0)
        self.assertEqual(stats2.milestones_updated, 0)
        self.assertEqual(stats2.milestones_unchanged, 10)
        self.assertEqual(stats2.epics_created, 0)
        self.assertEqual(stats2.epics_unchanged, 7)
        self.assertEqual(stats2.sub_issues_created, 0)
        self.assertEqual(stats2.sub_issues_unchanged, 31)
        self.assertEqual(stats2.sub_links_native_created, 0)
        self.assertEqual(stats2.sub_links_native_unchanged, 31)

    def test_sub_issues_checklist_fallback_when_native_api_returns_404(self) -> None:
        client = FakeGitHubClient(native_sub_issues=False)
        stats1 = BootstrapStats()
        ms1 = sync_milestones(client, "Rajsitaula", "akshar", self.config, stats1, live_read=True)
        sync_issues_and_sub_issues(client, "Rajsitaula", "akshar", self.config, ms1, stats1, live_read=True)
        self.assertEqual(stats1.sub_links_fallback_epics_updated, 7)

        # Second run leaves fallback Epic checklists unchanged.
        stats2 = BootstrapStats()
        sync_issues_and_sub_issues(client, "Rajsitaula", "akshar", self.config, ms1, stats2, live_read=True)
        self.assertEqual(stats2.sub_links_fallback_epics_updated, 0)
        self.assertEqual(stats2.epics_created, 0)
        self.assertEqual(stats2.sub_issues_created, 0)


class TestSecurityHygieneAndWorkflows(unittest.TestCase):
    OWNED_FILES = [
        REPO_ROOT / "scripts/project/config.json",
        REPO_ROOT / "scripts/project/github_client.py",
        REPO_ROOT / "scripts/project/bootstrap_repo.py",
        REPO_ROOT / "scripts/project/sync_project_v2.py",
        REPO_ROOT / "scripts/project/reconcile_project.py",
        REPO_ROOT / "scripts/project/test_project_automation.py",
        REPO_ROOT / ".github/workflows/project-bootstrap.yml",
        REPO_ROOT / ".github/workflows/project-sync.yml",
        REPO_ROOT / ".github/workflows/project-reconcile.yml",
        REPO_ROOT / "docs/PROJECT_MANAGEMENT.md",
    ]

    def test_zero_secrets_or_local_paths_in_owned_files(self) -> None:
        secret_patterns = [
            re.compile(r"\bghp_[A-Za-z0-9]{20,}\b"),
            re.compile(r"\bgithub_pat_[A-Za-z0-9_]{20,}\b"),
            re.compile(r"\bgho_[A-Za-z0-9]{20,}\b"),
            re.compile(r"BEGIN [A-Z ]*PRIVATE KEY"),
            re.compile(r"/home/[a-zA-Z0-9._-]+"),
            re.compile(r"[A-Za-z]:\\Users\\[a-zA-Z0-9._-]+"),
        ]
        for path in self.OWNED_FILES:
            self.assertTrue(path.is_file(), f"Missing owned deliverable: {path}")
            content = path.read_text(encoding="utf-8")
            for pat in secret_patterns:
                self.assertIsNone(
                    pat.search(content),
                    f"Forbidden secret or local path pattern {pat.pattern!r} matched in {path}",
                )

    def test_apache_license_headers_on_python_scripts(self) -> None:
        for path in SCRIPT_DIR.glob("*.py"):
            head = "\n".join(path.read_text(encoding="utf-8").splitlines()[:15])
            self.assertIn("SPDX-License-Identifier: Apache-2.0", head, f"Missing SPDX header in {path}")

    def test_workflows_use_pinned_checkout_concurrency_and_permissions(self) -> None:
        for name in ("project-bootstrap.yml", "project-sync.yml", "project-reconcile.yml"):
            wf = (REPO_ROOT / ".github/workflows" / name).read_text(encoding="utf-8")
            self.assertRegex(
                wf,
                r"(?m)^\s*-\s+uses:\s+actions/checkout@[0-9a-f]{40}\s+#\s+v7\s*$",
                f"{name} must pin actions/checkout v7 to a full commit SHA",
            )
            self.assertIn("concurrency:", wf, f"{name} missing concurrency block")
            self.assertIn("permissions:", wf, f"{name} missing explicit permissions block")

    def test_project_management_doc_relative_links_exist(self) -> None:
        doc_path = REPO_ROOT / "docs/PROJECT_MANAGEMENT.md"
        content = re.sub(r"```.*?```", "", doc_path.read_text(encoding="utf-8"), flags=re.DOTALL)
        for target in re.findall(r"\[[^\]]+\]\(([^)#\s]+)", content):
            if target.startswith(("http://", "https://", "mailto:")):
                continue
            resolved = (doc_path.parent / target).resolve()
            self.assertTrue(resolved.exists(), f"Broken relative link in {doc_path.name}: {target}")


if __name__ == "__main__":
    unittest.main()
