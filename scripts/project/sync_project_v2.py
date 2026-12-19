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
"""GitHub Projects v2 setup and event-driven issue/PR synchronization for Akshar (अक्षर).

Supports two modes:
  --mode setup-project  Creates or reuses "Akshar - Development & Ecosystem" Project v2,
                        links Rajsitaula/akshar, configures Status & custom fields,
                        enrolls repo issues, and sets deterministic metadata.
  --mode event          Handles GitHub Actions `issues` and `pull_request` events:
                        - Repository triage (`needs-triage`, `needs-evidence`) using GITHUB_TOKEN.
                        - Project v2 Status & Workstream transitions using PROJECT_TOKEN.

Note on GitHub Projects v2 Views API:
  GitHub's public GraphQL API does not currently expose a `createProjectV2View` mutation.
  This script outputs an exact copy-paste checklist for all 13 configured views.
"""

from __future__ import annotations

import argparse
import json
import os
import sys
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from github_client import (  # noqa: E402
    DEFAULT_CONFIG_PATH,
    GitHubAPIError,
    GitHubClient,
    append_markdown_summary,
    extract_issue_key,
    extract_linked_issue_numbers,
    get_env_token,
    has_completion_evidence,
    load_config,
    parse_repo,
    resolve_workstream,
    validate_config,
)

# --- GraphQL Queries & Mutations ---

GQL_USER_PROJECTS = """
query($login: String!) {
  user(login: $login) {
    id
    projectsV2(first: 50) {
      nodes {
        id
        number
        title
        url
        public
        shortDescription
      }
    }
  }
}
"""

GQL_CREATE_PROJECT = """
mutation($ownerId: ID!, $title: String!) {
  createProjectV2(input: { ownerId: $ownerId, title: $title }) {
    projectV2 {
      id
      number
      title
      url
    }
  }
}
"""

GQL_UPDATE_PROJECT = """
mutation($projectId: ID!, $title: String!, $shortDescription: String!, $readme: String!, $public: Boolean!) {
  updateProjectV2(input: {
    projectId: $projectId,
    title: $title,
    shortDescription: $shortDescription,
    readme: $readme,
    public: $public
  }) {
    projectV2 {
      id
      url
      public
    }
  }
}
"""

GQL_REPO_ID = """
query($owner: String!, $name: String!) {
  repository(owner: $owner, name: $name) {
    id
  }
}
"""

GQL_LINK_REPO = """
mutation($projectId: ID!, $repositoryId: ID!) {
  linkProjectV2ToRepository(input: { projectId: $projectId, repositoryId: $repositoryId }) {
    repository {
      id
    }
  }
}
"""

GQL_PROJECT_FIELDS = """
query($projectId: ID!) {
  node(id: $projectId) {
    ... on ProjectV2 {
      fields(first: 50) {
        nodes {
          ... on ProjectV2Field {
            id
            name
            dataType
          }
          ... on ProjectV2SingleSelectField {
            id
            name
            dataType
            options {
              id
              name
              color
              description
            }
          }
        }
      }
    }
  }
}
"""

GQL_CREATE_SINGLE_SELECT_FIELD = """
mutation($projectId: ID!, $name: String!, $options: [ProjectV2SingleSelectFieldOptionInput!]!) {
  createProjectV2Field(input: {
    projectId: $projectId,
    dataType: SINGLE_SELECT,
    name: $name,
    singleSelectOptions: $options
  }) {
    projectV2Field {
      ... on ProjectV2SingleSelectField {
        id
        name
        options {
          id
          name
        }
      }
    }
  }
}
"""

GQL_CREATE_DATE_FIELD = """
mutation($projectId: ID!, $name: String!) {
  createProjectV2Field(input: {
    projectId: $projectId,
    dataType: DATE,
    name: $name
  }) {
    projectV2Field {
      ... on ProjectV2Field {
        id
        name
      }
    }
  }
}
"""

GQL_UPDATE_SINGLE_SELECT_FIELD = """
mutation($fieldId: ID!, $options: [ProjectV2SingleSelectFieldOptionInput!]!) {
  updateProjectV2Field(input: {
    fieldId: $fieldId,
    singleSelectOptions: $options
  }) {
    projectV2Field {
      ... on ProjectV2SingleSelectField {
        id
        name
        options {
          id
          name
        }
      }
    }
  }
}
"""

GQL_PROJECT_ITEMS = """
query($projectId: ID!, $after: String) {
  node(id: $projectId) {
    ... on ProjectV2 {
      items(first: 100, after: $after) {
        pageInfo {
          hasNextPage
          endCursor
        }
        nodes {
          id
          content {
            ... on Issue {
              id
              number
              state
              stateReason
            }
          }
          fieldValues(first: 20) {
            nodes {
              ... on ProjectV2ItemFieldSingleSelectValue {
                name
                field {
                  ... on ProjectV2FieldCommon {
                    name
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
"""

GQL_ADD_ITEM = """
mutation($projectId: ID!, $contentId: ID!) {
  addProjectV2ItemById(input: { projectId: $projectId, contentId: $contentId }) {
    item {
      id
    }
  }
}
"""

GQL_UPDATE_ITEM_SINGLE_SELECT = """
mutation($projectId: ID!, $itemId: ID!, $fieldId: ID!, $optionId: String!) {
  updateProjectV2ItemFieldValue(input: {
    projectId: $projectId,
    itemId: $itemId,
    fieldId: $fieldId,
    value: { singleSelectOptionId: $optionId }
  }) {
    projectV2Item {
      id
    }
  }
}
"""


@dataclass
class ProjectItemUpdate:
    issue_number: int
    issue_node_id: str | None = None
    enroll: bool = True
    set_status: str | None = None
    set_workstream: str | None = None
    reason: str = ""


@dataclass
class EventTransitionPlan:
    issue_number: int | None = None
    repo_labels_to_add: list[str] = field(default_factory=list)
    project_updates: list[ProjectItemUpdate] = field(default_factory=list)
    warnings: list[str] = field(default_factory=list)
    skipped_reason: str | None = None


def is_bot_event(payload: dict[str, Any]) -> bool:
    sender = payload.get("sender") or {}
    if str(sender.get("type", "")).lower() == "bot":
        return True
    login = str(sender.get("login", "")).lower()
    return login.endswith("[bot]")


def _extract_label_names(issue: dict[str, Any]) -> list[str]:
    names: list[str] = []
    for lbl in issue.get("labels") or []:
        if isinstance(lbl, dict) and lbl.get("name"):
            names.append(str(lbl["name"]))
        elif isinstance(lbl, str):
            names.append(lbl)
    return names


def compute_event_transitions(
    event_name: str,
    payload: dict[str, Any],
    config: dict[str, Any],
    evidence_present: bool = False,
    current_status: str | None = None,
) -> EventTransitionPlan:
    """Pure, deterministic state machine mapping GitHub webhook payloads to actions.

    Enforces Akshar project invariants:
      - Unverified community issues receive `needs-triage`, never auto-labeled `bug`.
      - Opening/updating a PR moves linked issues to `In Progress` / `Review`, NEVER `Done`.
      - Closing with `state_reason == "not_planned"` or `"duplicate"` moves to `Deferred`.
      - Closing with `state_reason == "completed"` moves to `Done` ONLY when verifiable
        completion evidence exists; otherwise flags `needs-evidence` and moves to `Review`.
    """
    plan = EventTransitionPlan()
    repo_full = str(
        (payload.get("repository") or {}).get("full_name")
        or config["project"]["repo"]
    )
    action = str(payload.get("action") or "").lower()

    if event_name == "issues":
        issue = payload.get("issue")
        if not isinstance(issue, dict) or not isinstance(issue.get("number"), int):
            plan.skipped_reason = "Event payload missing issue object."
            return plan

        issue_num = int(issue["number"])
        issue_node_id = issue.get("node_id")
        plan.issue_number = issue_num
        labels = _extract_label_names(issue)
        labels_lower = {lbl.lower() for lbl in labels}
        workstream = resolve_workstream(labels, config)
        is_managed = extract_issue_key(issue.get("body")) is not None

        if action == "opened":
            has_area = any(lbl.startswith("area:") for lbl in labels_lower)
            if (
                not is_managed
                and "epic" not in labels_lower
                and not has_area
                and "needs-triage" not in labels_lower
            ):
                plan.repo_labels_to_add.append("needs-triage")

            initial_status = "Blocked" if "blocked" in labels_lower else "Backlog"
            plan.project_updates.append(
                ProjectItemUpdate(
                    issue_number=issue_num,
                    issue_node_id=issue_node_id,
                    enroll=True,
                    set_status=initial_status,
                    set_workstream=workstream,
                    reason=f"Issue #{issue_num} opened -> Status={initial_status}",
                )
            )
            return plan

        if action in ("labeled", "unlabeled", "edited", "milestoned", "demilestoned"):
            target_status: str | None = None
            changed_label = str((payload.get("label") or {}).get("name") or "").lower()
            if "blocked" in labels_lower and str(issue.get("state", "open")) == "open":
                target_status = "Blocked"
            elif (
                action == "unlabeled"
                and changed_label == "blocked"
                and current_status == "Blocked"
            ):
                target_status = "Ready"

            plan.project_updates.append(
                ProjectItemUpdate(
                    issue_number=issue_num,
                    issue_node_id=issue_node_id,
                    enroll=True,
                    set_status=target_status,
                    set_workstream=workstream,
                    reason=f"Issue #{issue_num} {action} -> sync Workstream/Blocked state",
                )
            )
            return plan

        if action == "closed":
            state_reason = str(issue.get("state_reason") or "completed").lower()
            if state_reason in ("not_planned", "duplicate"):
                plan.project_updates.append(
                    ProjectItemUpdate(
                        issue_number=issue_num,
                        issue_node_id=issue_node_id,
                        enroll=True,
                        set_status="Deferred",
                        set_workstream=workstream,
                        reason=f"Issue #{issue_num} closed as {state_reason} -> Status=Deferred",
                    )
                )
            elif evidence_present:
                plan.project_updates.append(
                    ProjectItemUpdate(
                        issue_number=issue_num,
                        issue_node_id=issue_node_id,
                        enroll=True,
                        set_status="Done",
                        set_workstream=workstream,
                        reason=f"Issue #{issue_num} completed with verifiable evidence -> Status=Done",
                    )
                )
            else:
                if "needs-evidence" not in labels_lower:
                    plan.repo_labels_to_add.append("needs-evidence")
                plan.warnings.append(
                    f"Issue #{issue_num} closed as completed without verifiable completion "
                    f"evidence (commit/PR/release link); flagged `needs-evidence` and moved to `Review`."
                )
                plan.project_updates.append(
                    ProjectItemUpdate(
                        issue_number=issue_num,
                        issue_node_id=issue_node_id,
                        enroll=True,
                        set_status="Review",
                        set_workstream=workstream,
                        reason=f"Issue #{issue_num} closed without evidence -> Status=Review",
                    )
                )
            return plan

        if action == "reopened":
            if "blocked" in labels_lower:
                next_status = "Blocked"
            elif "needs-evidence" in labels_lower:
                next_status = "Review"
            else:
                next_status = "Ready"
            plan.project_updates.append(
                ProjectItemUpdate(
                    issue_number=issue_num,
                    issue_node_id=issue_node_id,
                    enroll=True,
                    set_status=next_status,
                    set_workstream=workstream,
                    reason=f"Issue #{issue_num} reopened -> Status={next_status}",
                )
            )
            return plan

        plan.skipped_reason = f"Unhandled issues action: {action!r}"
        return plan

    if event_name == "pull_request":
        pr = payload.get("pull_request")
        if not isinstance(pr, dict):
            plan.skipped_reason = "Event payload missing pull_request object."
            return plan

        pr_text = f"{pr.get('title') or ''}\n{pr.get('body') or ''}"
        linked_nums = extract_linked_issue_numbers(pr_text, repo_full_name=repo_full)
        if not linked_nums:
            plan.skipped_reason = "Pull request does not reference any local issues."
            return plan

        is_draft = bool(pr.get("draft"))
        is_merged = bool(pr.get("merged"))

        target_status: str | None = None
        if action in ("opened", "edited", "reopened"):
            target_status = "In Progress" if is_draft else "Review"
        elif action == "ready_for_review":
            target_status = "Review"
        elif action == "closed":
            if is_merged:
                # Never mark Done solely from PR merge; open linked issues move to Testing
                # while auto-closed issues are verified by the `issues.closed` handler.
                target_status = "Testing"
            else:
                plan.skipped_reason = "Unmerged PR closed; linked issue status unchanged."
                return plan
        else:
            plan.skipped_reason = f"Unhandled pull_request action: {action!r}"
            return plan

        for num in linked_nums:
            plan.project_updates.append(
                ProjectItemUpdate(
                    issue_number=num,
                    enroll=True,
                    set_status=target_status,
                    reason=f"PR #{pr.get('number')} ({action}, draft={is_draft}) -> Issue #{num} Status={target_status}",
                )
            )
        return plan

    plan.skipped_reason = f"Unsupported event_name: {event_name!r}"
    return plan


def render_views_checklist_markdown(config: dict[str, Any]) -> str:
    """Render the exact copy-paste configuration checklist for all 13 Project Views."""
    lines = [
        "### GitHub Project v2 Views Checklist (13 Views)",
        "",
        "> [!NOTE]",
        "> GitHub's public Projects v2 GraphQL API does not currently expose a `createProjectV2View` mutation.",
        "> Configure the 13 views once in the GitHub Project UI using the exact layouts and filter queries below.",
        "",
        "| # | View Name | Layout | Filter Query | Grouping |",
        "| :---: | :--- | :---: | :--- | :--- |",
    ]
    for idx, view in enumerate(config.get("views", []), start=1):
        flt = str(view.get("filter", "")).replace("|", "\\|")
        grp = str(view.get("group_by", "None"))
        lines.append(
            f"| {idx} | **{view['name']}** | `{view['layout']}` | `{flt}` | `{grp}` |"
        )
    return "\n".join(lines)


def _format_single_select_options(options: list[dict[str, Any]]) -> list[dict[str, str]]:
    return [
        {
            "name": str(opt["name"]),
            "color": str(opt.get("color", "GRAY")),
            "description": str(opt.get("description", "")),
        }
        for opt in options
    ]


def _build_project_readme(config: dict[str, Any]) -> str:
    proj = config["project"]
    return (
        f"# {proj['name']}\n\n"
        f"{proj['description']}\n\n"
        f"- **Repository:** `https://github.com/{proj['repo']}`\n"
        f"- **Management Guide:** `docs/PROJECT_MANAGEMENT.md`\n"
        f"- **Declarative Schema:** `scripts/project/config.json`\n\n"
        "Status transitions follow strict engineering honesty: PR creation never marks an "
        "issue `Done`, `not_planned` closures map to `Deferred`, and `Done` requires verifiable "
        "completion evidence.\n"
    )


def _find_or_create_project(
    gql_client: GitHubClient,
    config: dict[str, Any],
) -> tuple[dict[str, Any], bool]:
    owner = config["project"]["owner"]
    title = config["project"]["name"]
    data = gql_client.graphql(GQL_USER_PROJECTS, {"login": owner}, allow_in_dry_run=True)
    user = data.get("user")
    if not isinstance(user, dict) or not user.get("id"):
        raise GitHubAPIError(404, f"GitHub user {owner!r} not found or inaccessible with PROJECT_TOKEN.")

    owner_id = str(user["id"])
    nodes = ((user.get("projectsV2") or {}).get("nodes")) or []
    for node in nodes:
        if isinstance(node, dict) and node.get("title") == title:
            return node, False

    if gql_client.dry_run:
        return {"id": "DRY_RUN_PROJECT_ID", "number": 0, "title": title, "url": "(dry-run)"}, True

    created_data = gql_client.graphql(
        GQL_CREATE_PROJECT,
        {"ownerId": owner_id, "title": title},
    )
    proj = (created_data.get("createProjectV2") or {}).get("projectV2")
    if not isinstance(proj, dict) or not proj.get("id"):
        raise GitHubAPIError(500, "createProjectV2 did not return projectV2 node.")
    return proj, True


def _fetch_project_fields(
    gql_client: GitHubClient,
    project_id: str,
) -> dict[str, dict[str, Any]]:
    data = gql_client.graphql(GQL_PROJECT_FIELDS, {"projectId": project_id}, allow_in_dry_run=True)
    nodes = (((data.get("node") or {}).get("fields") or {}).get("nodes")) or []
    fields_by_name: dict[str, dict[str, Any]] = {}
    for node in nodes:
        if isinstance(node, dict) and node.get("name"):
            fields_by_name[str(node["name"])] = node
    return fields_by_name


def _ensure_project_fields(
    gql_client: GitHubClient,
    project_id: str,
    config: dict[str, Any],
) -> tuple[dict[str, dict[str, Any]], list[str]]:
    actions: list[str] = []
    if gql_client.dry_run and project_id == "DRY_RUN_PROJECT_ID":
        actions.append("Dry-run: would configure Status (8 options) and 7 custom fields.")
        return {}, actions

    fields_by_name = _fetch_project_fields(gql_client, project_id)

    # 1. Built-in Status field
    desired_status = _format_single_select_options(config["status_options"])
    status_field = fields_by_name.get("Status")
    if status_field:
        cur_names = [o["name"] for o in status_field.get("options", []) if isinstance(o, dict)]
        desired_names = [o["name"] for o in desired_status]
        if cur_names != desired_names:
            if not gql_client.dry_run:
                gql_client.graphql(
                    GQL_UPDATE_SINGLE_SELECT_FIELD,
                    {
                        "fieldId": status_field["id"],
                        "options": desired_status,
                    },
                )
            actions.append(f"Updated Status options ({len(desired_status)} states).")

    # 2. Custom fields
    for spec in config.get("custom_fields", []):
        fname = spec["name"]
        dtype = spec["data_type"]
        existing = fields_by_name.get(fname)

        if dtype == "SINGLE_SELECT":
            desired_opts = _format_single_select_options(spec["options"])
            if existing is None:
                if not gql_client.dry_run:
                    gql_client.graphql(
                        GQL_CREATE_SINGLE_SELECT_FIELD,
                        {"projectId": project_id, "name": fname, "options": desired_opts},
                    )
                actions.append(f"Created SINGLE_SELECT field `{fname}` ({len(desired_opts)} options).")
            else:
                cur_names = [o["name"] for o in existing.get("options", []) if isinstance(o, dict)]
                desired_names = [o["name"] for o in desired_opts]
                if not set(desired_names).issubset(set(cur_names)):
                    if not gql_client.dry_run:
                        gql_client.graphql(
                            GQL_UPDATE_SINGLE_SELECT_FIELD,
                            {"fieldId": existing["id"], "options": desired_opts},
                        )
                    actions.append(f"Updated SINGLE_SELECT field `{fname}` options.")
        elif dtype == "DATE":
            if existing is None:
                if not gql_client.dry_run:
                    gql_client.graphql(
                        GQL_CREATE_DATE_FIELD,
                        {"projectId": project_id, "name": fname},
                    )
                actions.append(f"Created DATE field `{fname}`.")

    if not gql_client.dry_run:
        fields_by_name = _fetch_project_fields(gql_client, project_id)
    return fields_by_name, actions


def _fetch_project_items_by_issue_number(
    gql_client: GitHubClient,
    project_id: str,
) -> dict[int, dict[str, Any]]:
    items_by_num: dict[int, dict[str, Any]] = {}
    cursor: str | None = None
    while True:
        data = gql_client.graphql(
            GQL_PROJECT_ITEMS,
            {"projectId": project_id, "after": cursor},
            allow_in_dry_run=True,
        )
        items_conn = ((data.get("node") or {}).get("items")) or {}
        for node in items_conn.get("nodes") or []:
            if not isinstance(node, dict):
                continue
            content = node.get("content") or {}
            num = content.get("number")
            if not isinstance(num, int):
                continue
            values: dict[str, str] = {}
            for fv in ((node.get("fieldValues") or {}).get("nodes")) or []:
                if isinstance(fv, dict) and fv.get("name"):
                    f_name = ((fv.get("field") or {}).get("name"))
                    if f_name:
                        values[str(f_name)] = str(fv["name"])
            items_by_num[num] = {"item_id": node["id"], "values": values, "content": content}
        page_info = items_conn.get("pageInfo") or {}
        if not page_info.get("hasNextPage"):
            break
        cursor = page_info.get("endCursor")
        if not cursor:
            break
    return items_by_num


def _set_single_select_value(
    gql_client: GitHubClient,
    project_id: str,
    item_id: str,
    fields_by_name: dict[str, dict[str, Any]],
    field_name: str,
    option_name: str,
) -> bool:
    field_obj = fields_by_name.get(field_name)
    if not field_obj:
        return False
    option_id: str | None = None
    for opt in field_obj.get("options") or []:
        if isinstance(opt, dict) and opt.get("name") == option_name:
            option_id = str(opt["id"])
            break
    if not option_id:
        return False
    if not gql_client.dry_run:
        gql_client.graphql(
            GQL_UPDATE_ITEM_SINGLE_SELECT,
            {
                "projectId": project_id,
                "itemId": item_id,
                "fieldId": field_obj["id"],
                "optionId": option_id,
            },
        )
    return True


def run_setup_project(
    config: dict[str, Any],
    repo_str: str,
    dry_run: bool,
    allow_missing_token: bool,
    summary_file: str | Path | None,
) -> tuple[int, str]:
    project_token = get_env_token("PROJECT_TOKEN")
    repo_token = get_env_token("GITHUB_TOKEN", "GH_TOKEN") or project_token
    views_md = render_views_checklist_markdown(config)

    if not project_token:
        msg_lines = [
            "## Akshar GitHub Project v2 Setup",
            "",
            "- **Status:** Skipped (`PROJECT_TOKEN` secret is not configured).",
            "- **Action required once:** Create a fine-grained PAT or GitHub App token with **User Projects: Read & Write** and **Repository Issues: Read & Write**, save it as repository secret `PROJECT_TOKEN`, and re-run `Akshar Project Bootstrap`.",
            "",
            views_md,
        ]
        md = "\n".join(msg_lines)
        append_markdown_summary(summary_file, md)
        return (0 if (allow_missing_token or dry_run) else 1), md

    owner, repo = parse_repo(repo_str)
    gql_client = GitHubClient(token=project_token, dry_run=dry_run)
    rest_client = GitHubClient(token=repo_token, dry_run=dry_run)

    project, created = _find_or_create_project(gql_client, config)
    project_id = str(project["id"])
    project_url = str(project.get("url") or "(created)")

    if not dry_run:
        gql_client.graphql(
            GQL_UPDATE_PROJECT,
            {
                "projectId": project_id,
                "title": config["project"]["name"],
                "shortDescription": config["project"]["description"],
                "readme": _build_project_readme(config),
                "public": config["project"]["visibility"] == "PUBLIC",
            },
        )

        # Link repository idempotently.
        repo_data = gql_client.graphql(GQL_REPO_ID, {"owner": owner, "name": repo})
        repo_id = ((repo_data.get("repository") or {}).get("id"))
        if repo_id:
            try:
                gql_client.graphql(
                    GQL_LINK_REPO,
                    {"projectId": project_id, "repositoryId": repo_id},
                )
            except GitHubAPIError as exc:
                if "already linked" not in exc.message.lower():
                    raise

    fields_by_name, field_actions = _ensure_project_fields(gql_client, project_id, config)

    # Enroll all repository issues and apply deterministic fields.
    existing_items = (
        {}
        if (dry_run and project_id == "DRY_RUN_PROJECT_ID")
        else _fetch_project_items_by_issue_number(gql_client, project_id)
    )
    repo_issues = [
        item
        for item in rest_client.paginate(f"/repos/{owner}/{repo}/issues", params={"state": "all"})
        if isinstance(item, dict) and "pull_request" not in item
    ]
    spec_by_key = {spec["key"]: spec for spec in config.get("issues", [])}

    enrolled_count = 0
    fields_updated_count = 0

    for issue in repo_issues:
        num = int(issue["number"])
        node_id = issue.get("node_id")
        if not node_id:
            continue

        item_info = existing_items.get(num)
        if item_info is None:
            enrolled_count += 1
            if dry_run:
                item_id = f"DRY_ITEM_{num}"
                cur_values: dict[str, str] = {}
            else:
                add_data = gql_client.graphql(
                    GQL_ADD_ITEM,
                    {"projectId": project_id, "contentId": node_id},
                )
                item_id = str(((add_data.get("addProjectV2ItemById") or {}).get("item") or {}).get("id", ""))
                cur_values = {}
        else:
            item_id = str(item_info["item_id"])
            cur_values = dict(item_info.get("values") or {})

        if not item_id:
            continue

        labels = _extract_label_names(issue)
        key = extract_issue_key(issue.get("body"))
        spec = spec_by_key.get(key) if key else None
        resolved_ws = resolve_workstream(labels, config) or (spec["workstream"] if spec else None)

        updates: dict[str, str] = {}
        if resolved_ws and cur_values.get("Workstream") != resolved_ws:
            updates["Workstream"] = resolved_ws

        forced_status = spec.get("force_status") if spec else None
        if forced_status and str(issue.get("state", "open")) == "open" and cur_values.get("Status") != forced_status:
            updates["Status"] = str(forced_status)
        elif "Status" not in cur_values:
            if str(issue.get("state", "open")) == "closed":
                sr = str(issue.get("state_reason") or "completed").lower()
                if sr in ("not_planned", "duplicate"):
                    updates["Status"] = "Deferred"
                elif has_completion_evidence(issue.get("body")):
                    updates["Status"] = "Done"
                else:
                    updates["Status"] = "Review"
            elif spec:
                updates["Status"] = spec["initial_status"]
            elif "blocked" in {l.lower() for l in labels}:
                updates["Status"] = "Blocked"
            else:
                updates["Status"] = "Backlog"

        if spec:
            for field_name, cfg_key in (
                ("Priority", "priority"),
                ("Effort", "effort"),
                ("Verification", "verification"),
                ("Risk", "risk"),
            ):
                if field_name not in cur_values and spec.get(cfg_key):
                    updates[field_name] = spec[cfg_key]

        for fname, opt_val in updates.items():
            if _set_single_select_value(gql_client, project_id, item_id, fields_by_name, fname, opt_val):
                fields_updated_count += 1

    lines = [
        "## Akshar GitHub Project v2 Setup Summary",
        "",
        f"- **Project:** `{config['project']['name']}` ({'created' if created else 'reused'})",
        f"- **URL:** {project_url}",
        f"- **Visibility:** `{config['project']['visibility']}`",
        f"- **Repository Issues Scanned:** {len(repo_issues)}",
        f"- **Newly Enrolled Items:** {enrolled_count}",
        f"- **Field Value Updates Applied:** {fields_updated_count}",
    ]
    if field_actions:
        lines.append("- **Schema Updates:**")
        for act in field_actions:
            lines.append(f"  - {act}")
    lines.append("")
    lines.append(views_md)

    md = "\n".join(lines)
    append_markdown_summary(summary_file, md)
    return 0, md


def run_event_sync(
    config: dict[str, Any],
    repo_str: str,
    event_name: str,
    event_path: str | Path,
    dry_run: bool,
    allow_missing_token: bool,
    summary_file: str | Path | None,
) -> tuple[int, str]:
    with Path(event_path).open("r", encoding="utf-8") as fh:
        payload = json.load(fh)

    if is_bot_event(payload):
        md = f"## Akshar Project Sync\n\n- Skipped bot-authored `{event_name}` event to prevent automation loops."
        append_markdown_summary(summary_file, md)
        return 0, md

    owner, repo = parse_repo(repo_str)
    repo_token = get_env_token("GITHUB_TOKEN", "GH_TOKEN")
    project_token = get_env_token("PROJECT_TOKEN")
    rest_client = GitHubClient(token=repo_token, dry_run=dry_run)

    # Gather evidence for closed issues before computing deterministic transition.
    evidence_present = False
    if event_name == "issues" and str(payload.get("action") or "").lower() == "closed":
        issue = payload.get("issue") or {}
        issue_num = issue.get("number")
        comments_bodies: list[str] = []
        timeline_events: list[dict[str, Any]] = []
        if rest_client.has_token and isinstance(issue_num, int):
            try:
                comments = rest_client.paginate(
                    f"/repos/{owner}/{repo}/issues/{issue_num}/comments"
                )
                comments_bodies = [
                    str(c.get("body") or "") for c in comments if isinstance(c, dict)
                ]
            except GitHubAPIError:
                pass
            try:
                timeline = rest_client.paginate(
                    f"/repos/{owner}/{repo}/issues/{issue_num}/timeline"
                )
                timeline_events = [e for e in timeline if isinstance(e, dict)]
            except GitHubAPIError:
                pass
        evidence_present = has_completion_evidence(
            issue.get("body"),
            comments_bodies=comments_bodies,
            timeline_events=timeline_events,
        )

    plan = compute_event_transitions(
        event_name=event_name,
        payload=payload,
        config=config,
        evidence_present=evidence_present,
    )

    applied_repo_labels: list[str] = []
    if plan.repo_labels_to_add and plan.issue_number is not None:
        if rest_client.has_token or dry_run:
            rest_client.request(
                "POST",
                f"/repos/{owner}/{repo}/issues/{plan.issue_number}/labels",
                payload={"labels": plan.repo_labels_to_add},
            )
            applied_repo_labels.extend(plan.repo_labels_to_add)

    project_notes: list[str] = []
    if plan.project_updates:
        if not project_token:
            project_notes.append(
                "Project v2 field sync skipped (`PROJECT_TOKEN` secret not configured); "
                "repository-level triage completed normally."
            )
        else:
            gql_client = GitHubClient(token=project_token, dry_run=dry_run)
            project, _ = _find_or_create_project(gql_client, config)
            project_id = str(project["id"])
            fields_by_name = (
                {}
                if (dry_run and project_id == "DRY_RUN_PROJECT_ID")
                else _fetch_project_fields(gql_client, project_id)
            )
            existing_items = (
                {}
                if (dry_run and project_id == "DRY_RUN_PROJECT_ID")
                else _fetch_project_items_by_issue_number(gql_client, project_id)
            )

            for upd in plan.project_updates:
                # Re-check blocked->Ready transition with live current_status if unlabeled.
                live_status = (existing_items.get(upd.issue_number) or {}).get("values", {}).get("Status")
                if (
                    event_name == "issues"
                    and str(payload.get("action") or "").lower() == "unlabeled"
                    and str((payload.get("label") or {}).get("name") or "").lower() == "blocked"
                    and live_status == "Blocked"
                ):
                    upd.set_status = "Ready"

                node_id = upd.issue_node_id
                issue_state = "open"
                if not node_id and rest_client.has_token:
                    try:
                        _, issue_data, _ = rest_client.request(
                            "GET", f"/repos/{owner}/{repo}/issues/{upd.issue_number}"
                        )
                        if isinstance(issue_data, dict):
                            node_id = issue_data.get("node_id")
                            issue_state = str(issue_data.get("state", "open"))
                    except GitHubAPIError as exc:
                        project_notes.append(
                            f"Could not fetch linked issue #{upd.issue_number}: HTTP {exc.status}"
                        )
                        continue

                # Do not regress an already-closed issue via PR events.
                if event_name == "pull_request" and issue_state == "closed":
                    project_notes.append(
                        f"Issue #{upd.issue_number} is already closed; leaving Project Status unchanged."
                    )
                    continue

                item_info = existing_items.get(upd.issue_number)
                if item_info:
                    item_id = str(item_info["item_id"])
                elif node_id and upd.enroll:
                    if dry_run:
                        item_id = f"DRY_ITEM_{upd.issue_number}"
                    else:
                        add_data = gql_client.graphql(
                            GQL_ADD_ITEM,
                            {"projectId": project_id, "contentId": node_id},
                        )
                        item_id = str(
                            ((add_data.get("addProjectV2ItemById") or {}).get("item") or {}).get("id", "")
                        )
                else:
                    continue

                if upd.set_workstream:
                    _set_single_select_value(
                        gql_client,
                        project_id,
                        item_id,
                        fields_by_name,
                        "Workstream",
                        upd.set_workstream,
                    )
                if upd.set_status:
                    _set_single_select_value(
                        gql_client,
                        project_id,
                        item_id,
                        fields_by_name,
                        "Status",
                        upd.set_status,
                    )
                project_notes.append(upd.reason)

    lines = [
        f"## Akshar Project Sync (`{event_name}` / `{payload.get('action', 'n/a')}`)",
        "",
        f"- **Repository:** `{owner}/{repo}`",
        f"- **Mode:** `{'DRY RUN' if dry_run else 'LIVE'}`",
    ]
    if plan.skipped_reason:
        lines.append(f"- **Result:** Skipped ({plan.skipped_reason})")
    if applied_repo_labels:
        lines.append(f"- **Repository Labels Added:** `{', '.join(applied_repo_labels)}`")
    for note in project_notes:
        lines.append(f"- **Project Sync:** {note}")
    for warn in plan.warnings:
        lines.append(f"- **Warning:** {warn}")

    md = "\n".join(lines)
    append_markdown_summary(summary_file, md)
    return 0, md


def build_arg_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        description="Set up Akshar GitHub Project v2 and synchronize issue/PR lifecycle events."
    )
    parser.add_argument(
        "--mode",
        required=True,
        choices=("setup-project", "event"),
        help="Execution mode: setup-project or event.",
    )
    parser.add_argument(
        "--config",
        default=str(DEFAULT_CONFIG_PATH),
        help="Path to declarative project config JSON.",
    )
    parser.add_argument(
        "--repo",
        default=None,
        help="Target GitHub repository 'owner/repo'.",
    )
    parser.add_argument(
        "--event-name",
        default=None,
        help="GitHub Actions event name (`issues` or `pull_request`) for --mode event.",
    )
    parser.add_argument(
        "--event-path",
        default=None,
        help="Path to GitHub Actions event JSON file for --mode event.",
    )
    parser.add_argument(
        "--dry-run",
        action="store_true",
        help="Preview mutations without applying changes.",
    )
    parser.add_argument(
        "--allow-missing-token",
        action="store_true",
        help="Exit 0 with guidance when PROJECT_TOKEN is not configured.",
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
        config = load_config(args.config)
        errors = validate_config(config)
        if errors:
            print("Invalid config.json:\n" + "\n".join(f"  - {e}" for e in errors), file=sys.stderr)
            return 1
        repo_str = args.repo or os.environ.get("GITHUB_REPOSITORY") or config["project"]["repo"]

        if args.mode == "setup-project":
            code, md = run_setup_project(
                config=config,
                repo_str=repo_str,
                dry_run=args.dry_run,
                allow_missing_token=args.allow_missing_token,
                summary_file=args.summary_file,
            )
        else:
            event_name = args.event_name or os.environ.get("GITHUB_EVENT_NAME") or ""
            event_path = args.event_path or os.environ.get("GITHUB_EVENT_PATH") or ""
            if not event_name or not event_path:
                print(
                    "ERROR: --event-name and --event-path are required in --mode event.",
                    file=sys.stderr,
                )
                return 1
            code, md = run_event_sync(
                config=config,
                repo_str=repo_str,
                event_name=event_name,
                event_path=event_path,
                dry_run=args.dry_run,
                allow_missing_token=args.allow_missing_token,
                summary_file=args.summary_file,
            )
    except (GitHubAPIError, ValueError, OSError) as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 1

    print(md)
    return code


if __name__ == "__main__":
    raise SystemExit(main())
