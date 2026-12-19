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
"""Shared GitHub REST/GraphQL client and pure domain helpers for Akshar project automation.

Pure Python 3 standard-library module (zero external pip dependencies).
Never prints or embeds authentication tokens in logs or exceptions.
"""

from __future__ import annotations

import difflib
import json
import os
import re
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path
from typing import Any, Iterable

ISSUE_KEY_PATTERN = re.compile(r"<!--\s*akshar-issue-key:\s*([a-z0-9][a-z0-9_-]*)\s*-->")
SUB_ISSUES_START = "<!-- akshar-sub-issues:start -->"
SUB_ISSUES_END = "<!-- akshar-sub-issues:end -->"
HEX_COLOR_PATTERN = re.compile(r"^[0-9A-Fa-f]{6}$")
LINK_NEXT_PATTERN = re.compile(r'<([^>]+)>;\s*rel="next"')

# Strip fenced code blocks and inline code before parsing PR/issue links or evidence.
FENCED_CODE_RE = re.compile(r"```.*?```", re.DOTALL)
INLINE_CODE_RE = re.compile(r"`[^`\n]+`")

# Matches GitHub issue linking / closing keywords (with optional repo qualifier or URL).
ISSUE_LINK_RE = re.compile(
    r"(?i)\b(?:close[sd]?|fix(?:e[sd])?|resolve[sd]?|refs?|references?|part\s+of|related\s+to)"
    r"\s*:?\s*"
    r"(?:(?:https?://github\.com/([A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+)/issues/)"
    r"|(?:([A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+)?#))"
    r"(\d+)\b"
)

# Concrete completion evidence patterns (when found in comments or added evidence notes).
EVIDENCE_URL_RE = re.compile(
    r"https?://github\.com/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+/(?:pull/\d+|commit/[0-9a-fA-F]{7,40}|releases/tag/[^\s)]+|actions/runs/\d+)"
)
EVIDENCE_PR_REF_RE = re.compile(
    r"(?i)\b(?:merged|fixed\s+in|closed\s+by|resolved\s+in|pr|pull\s+request)\s*#(\d+)\b"
)
EVIDENCE_COMMIT_SHA_RE = re.compile(
    r"(?i)\b(?:commit|sha|rev)\s+([0-9a-f]{7,40})\b"
)

REQUIRED_ISSUE_SECTIONS = (
    "objective",
    "background",
    "scope_included",
    "scope_excluded",
    "technical_requirements",
    "acceptance_criteria",
    "testing_requirements",
    "dependencies",
    "privacy_licensing",
    "completion_evidence",
)

DEFAULT_CONFIG_PATH = Path(__file__).resolve().parent / "config.json"


class GitHubAPIError(RuntimeError):
    """Sanitized GitHub API error (never exposes bearer tokens)."""

    def __init__(
        self,
        status: int,
        message: str,
        body: Any = None,
        headers: dict[str, str] | None = None,
    ) -> None:
        super().__init__(f"GitHub API error (HTTP {status}): {message}")
        self.status = status
        self.message = message
        self.body = body
        self.headers = headers or {}


class GitHubClient:
    """Rate-limit-aware pure-stdlib GitHub REST and GraphQL client."""

    def __init__(
        self,
        token: str | None,
        api_base: str = "https://api.github.com",
        graphql_url: str = "https://api.github.com/graphql",
        dry_run: bool = False,
        max_retries: int = 4,
        max_backoff_seconds: float = 30.0,
        timeout_seconds: float = 30.0,
    ) -> None:
        self._token = (token or "").strip()
        self.api_base = api_base.rstrip("/")
        self.graphql_url = graphql_url
        self.dry_run = dry_run
        self.max_retries = max_retries
        self.max_backoff_seconds = max_backoff_seconds
        self.timeout_seconds = timeout_seconds

    @property
    def has_token(self) -> bool:
        return bool(self._token)

    def _build_headers(self, extra_headers: dict[str, str] | None = None) -> dict[str, str]:
        headers = {
            "Accept": "application/vnd.github+json",
            "X-GitHub-Api-Version": "2022-11-28",
            "User-Agent": "akshar-project-automation/1.0",
        }
        if self._token:
            headers["Authorization"] = f"Bearer {self._token}"
        if extra_headers:
            headers.update(extra_headers)
        return headers

    def _compute_backoff(self, attempt: int, headers: dict[str, str]) -> float:
        retry_after = headers.get("retry-after")
        if retry_after:
            try:
                return min(max(float(retry_after), 0.5), self.max_backoff_seconds)
            except ValueError:
                pass
        reset = headers.get("x-ratelimit-reset")
        remaining = headers.get("x-ratelimit-remaining")
        if remaining == "0" and reset:
            try:
                delta = float(reset) - time.time() + 1.0
                if delta > 0:
                    return min(delta, self.max_backoff_seconds)
            except ValueError:
                pass
        return min(float(2**attempt), self.max_backoff_seconds)

    def _is_retryable(self, status: int, headers: dict[str, str], message: str) -> bool:
        if status in (429, 500, 502, 503, 504):
            return True
        if status == 403:
            lowered = message.lower()
            if (
                "rate limit" in lowered
                or "secondary rate" in lowered
                or headers.get("retry-after") is not None
                or headers.get("x-ratelimit-remaining") == "0"
            ):
                return True
        return False

    def request(
        self,
        method: str,
        path_or_url: str,
        payload: dict[str, Any] | None = None,
        params: dict[str, Any] | None = None,
        extra_headers: dict[str, str] | None = None,
    ) -> tuple[int, Any, dict[str, str]]:
        method_upper = method.upper()
        if path_or_url.startswith(("http://", "https://")):
            url = path_or_url
        else:
            url = f"{self.api_base}/{path_or_url.lstrip('/')}"
        if params:
            query_str = urllib.parse.urlencode(
                {k: v for k, v in params.items() if v is not None}
            )
            if query_str:
                sep = "&" if "?" in url else "?"
                url = f"{url}{sep}{query_str}"

        if self.dry_run and method_upper not in ("GET", "HEAD"):
            return 200, {"dry_run": True, "method": method_upper, "url": url}, {}

        body_bytes: bytes | None = None
        headers = self._build_headers(extra_headers)
        if payload is not None:
            body_bytes = json.dumps(payload, ensure_ascii=False).encode("utf-8")
            headers["Content-Type"] = "application/json; charset=utf-8"

        last_err: GitHubAPIError | None = None
        for attempt in range(self.max_retries + 1):
            req = urllib.request.Request(
                url=url,
                data=body_bytes,
                headers=headers,
                method=method_upper,
            )
            try:
                with urllib.request.urlopen(req, timeout=self.timeout_seconds) as resp:
                    status = resp.getcode()
                    resp_headers = {k.lower(): v for k, v in resp.headers.items()}
                    raw = resp.read().decode("utf-8", errors="replace")
                    parsed = json.loads(raw) if raw.strip() else None
                    # Respect rate-limit exhaustion gently before returning.
                    if resp_headers.get("x-ratelimit-remaining") == "0":
                        wait_s = self._compute_backoff(0, resp_headers)
                        time.sleep(min(wait_s, 5.0))
                    return status, parsed, resp_headers
            except urllib.error.HTTPError as exc:
                status = exc.code
                resp_headers = {k.lower(): v for k, v in exc.headers.items()} if exc.headers else {}
                raw = exc.read().decode("utf-8", errors="replace")
                try:
                    parsed_err = json.loads(raw) if raw.strip() else {}
                except json.JSONDecodeError:
                    parsed_err = {"raw": raw[:500]}
                msg = (
                    parsed_err.get("message", raw[:300])
                    if isinstance(parsed_err, dict)
                    else str(parsed_err)[:300]
                )
                last_err = GitHubAPIError(status, msg, body=parsed_err, headers=resp_headers)
                if attempt < self.max_retries and self._is_retryable(status, resp_headers, msg):
                    time.sleep(self._compute_backoff(attempt, resp_headers))
                    continue
                raise last_err from None
            except urllib.error.URLError as exc:
                last_err = GitHubAPIError(0, f"Network error: {exc.reason}")
                if attempt < self.max_retries:
                    time.sleep(self._compute_backoff(attempt, {}))
                    continue
                raise last_err from None

        assert last_err is not None
        raise last_err

    def paginate(
        self,
        path: str,
        params: dict[str, Any] | None = None,
        max_pages: int = 50,
    ) -> list[Any]:
        query_params = dict(params or {})
        query_params.setdefault("per_page", 100)
        results: list[Any] = []
        next_url: str | None = path
        first_call = True
        pages = 0

        while next_url and pages < max_pages:
            _, data, headers = self.request(
                "GET",
                next_url,
                params=query_params if first_call else None,
            )
            first_call = False
            pages += 1
            if isinstance(data, list):
                results.extend(data)
            elif data is not None:
                results.append(data)
            link_header = headers.get("link", "")
            match = LINK_NEXT_PATTERN.search(link_header)
            next_url = match.group(1) if match else None
        return results

    def graphql(
        self,
        query: str,
        variables: dict[str, Any] | None = None,
        allow_in_dry_run: bool = False,
    ) -> dict[str, Any]:
        is_mutation = query.lstrip().startswith("mutation")
        if self.dry_run and is_mutation and not allow_in_dry_run:
            return {"dry_run": True}

        _, parsed, _ = self.request(
            "POST",
            self.graphql_url,
            payload={"query": query, "variables": variables or {}},
        )
        if not isinstance(parsed, dict):
            raise GitHubAPIError(500, "Unexpected non-JSON GraphQL response", body=parsed)
        if parsed.get("errors"):
            messages = "; ".join(
                str(err.get("message", "Unknown GraphQL error"))
                for err in parsed["errors"]
                if isinstance(err, dict)
            )
            raise GitHubAPIError(422, f"GraphQL error: {messages}", body=parsed)
        data = parsed.get("data")
        return data if isinstance(data, dict) else {}


def load_config(config_path: str | Path = DEFAULT_CONFIG_PATH) -> dict[str, Any]:
    path = Path(config_path)
    with path.open("r", encoding="utf-8") as fh:
        data = json.load(fh)
    if not isinstance(data, dict):
        raise ValueError(f"Expected JSON object in {path}")
    return data


def validate_config(config: dict[str, Any]) -> list[str]:
    """Validate declarative config.json schema and referential integrity.

    Returns a list of error strings (empty list means valid).
    """
    errors: list[str] = []

    project = config.get("project", {})
    if not project.get("name"):
        errors.append("project.name is required")
    desc = project.get("description", "")
    if not desc or len(desc) > 256:
        errors.append(f"project.description must be 1..256 chars (got {len(desc)})")
    if project.get("visibility") not in ("PUBLIC", "PRIVATE"):
        errors.append("project.visibility must be PUBLIC or PRIVATE")
    if "/" not in str(project.get("repo", "")):
        errors.append("project.repo must be 'owner/name'")

    status_names: set[str] = set()
    for opt in config.get("status_options", []):
        name = opt.get("name", "")
        if not name or name in status_names:
            errors.append(f"Duplicate or empty status option: {name!r}")
        status_names.add(name)
        if len(opt.get("description", "")) > 100:
            errors.append(f"Status option description > 100 chars: {name}")

    field_options: dict[str, set[str]] = {}
    for field in config.get("custom_fields", []):
        fname = field.get("name", "")
        dtype = field.get("data_type", "")
        if not fname:
            errors.append("Custom field missing name")
            continue
        if dtype == "SINGLE_SELECT":
            opts = {o["name"] for o in field.get("options", []) if o.get("name")}
            if len(opts) != len(field.get("options", [])):
                errors.append(f"Duplicate or empty option in custom field {fname}")
            for o in field.get("options", []):
                if len(o.get("description", "")) > 100:
                    errors.append(f"Option description > 100 chars in {fname}.{o.get('name')}")
            field_options[fname] = opts
        elif dtype == "DATE":
            field_options[fname] = set()
        else:
            errors.append(f"Unsupported custom field data_type {dtype!r} for {fname}")

    label_names_lower: dict[str, str] = {}
    for lbl in config.get("labels", []):
        name = lbl.get("name", "")
        color = lbl.get("color", "")
        ldesc = lbl.get("description", "")
        if not name:
            errors.append("Label missing name")
            continue
        if len(name) > 50:
            errors.append(f"Label name > 50 chars: {name}")
        if name.lower() in label_names_lower:
            errors.append(f"Duplicate label (case-insensitive): {name}")
        label_names_lower[name.lower()] = name
        if not HEX_COLOR_PATTERN.match(color):
            errors.append(f"Invalid 6-hex label color {color!r} on label {name}")
        if not ldesc or len(ldesc) > 100:
            errors.append(f"Label description must be 1..100 chars on label {name} (got {len(ldesc)})")

    workstreams = field_options.get("Workstream", set())
    for rule in config.get("label_to_workstream", []):
        rlbl = rule.get("label", "")
        rws = rule.get("workstream", "")
        if rlbl.lower() not in label_names_lower:
            errors.append(f"label_to_workstream references unknown label: {rlbl}")
        if rws not in workstreams:
            errors.append(f"label_to_workstream references unknown workstream: {rws}")

    milestone_titles: set[str] = set()
    for ms in config.get("milestones", []):
        title = ms.get("title", "")
        if not title or title in milestone_titles:
            errors.append(f"Duplicate or empty milestone title: {title!r}")
        milestone_titles.add(title)
        if not ms.get("description"):
            errors.append(f"Milestone missing description: {title}")
        if ms.get("due_on") is not None:
            errors.append(f"Milestone should not contain arbitrary due_on date: {title}")

    issue_keys: dict[str, dict[str, Any]] = {}
    for issue in config.get("issues", []):
        key = issue.get("key", "")
        if not key or key in issue_keys:
            errors.append(f"Duplicate or empty issue key: {key!r}")
            continue
        issue_keys[key] = issue

    for key, issue in issue_keys.items():
        if not issue.get("title"):
            errors.append(f"Issue {key} missing title")
        ms = issue.get("milestone")
        if ms not in milestone_titles:
            errors.append(f"Issue {key} references unknown milestone: {ms!r}")
        parent_key = issue.get("parent_key")
        if parent_key is not None:
            if parent_key not in issue_keys:
                errors.append(f"Issue {key} references unknown parent_key: {parent_key!r}")
            elif issue_keys[parent_key].get("parent_key") is not None:
                errors.append(f"Issue {key} parent_key {parent_key!r} is not a top-level epic")
        labels = issue.get("labels", [])
        if not labels:
            errors.append(f"Issue {key} has no labels")
        for lbl in labels:
            if lbl.lower() not in label_names_lower:
                errors.append(f"Issue {key} references unknown label: {lbl!r}")
        if issue.get("workstream") not in workstreams:
            errors.append(f"Issue {key} invalid workstream: {issue.get('workstream')!r}")
        resolved_ws = resolve_workstream(labels, config)
        if resolved_ws != issue.get("workstream"):
            errors.append(
                f"Issue {key} workstream {issue.get('workstream')!r} disagrees with "
                f"deterministic label mapping {resolved_ws!r}"
            )
        for field_key, field_name in (
            ("priority", "Priority"),
            ("effort", "Effort"),
            ("verification", "Verification"),
            ("risk", "Risk"),
        ):
            val = issue.get(field_key)
            if val not in field_options.get(field_name, set()):
                errors.append(f"Issue {key} invalid {field_key}: {val!r}")
        if issue.get("initial_status") not in status_names:
            errors.append(f"Issue {key} invalid initial_status: {issue.get('initial_status')!r}")
        for section in REQUIRED_ISSUE_SECTIONS:
            val = issue.get(section)
            if not val or (isinstance(val, list) and not any(str(x).strip() for x in val)):
                errors.append(f"Issue {key} missing required Standard Issue section: {section}")

    return errors


def resolve_workstream(labels: Iterable[str], config: dict[str, Any]) -> str | None:
    """Deterministically resolve the single Project Workstream from issue labels."""
    normalized = {str(lbl).strip().lower() for lbl in labels if str(lbl).strip()}
    for rule in config.get("label_to_workstream", []):
        if str(rule.get("label", "")).strip().lower() in normalized:
            return str(rule["workstream"])
    return None


def extract_issue_key(body: str | None) -> str | None:
    """Extract embedded `<!-- akshar-issue-key: <key> -->` idempotency marker."""
    if not body:
        return None
    match = ISSUE_KEY_PATTERN.search(body)
    return match.group(1) if match else None


def _format_bullets(items: str | list[str], checkbox: bool = False) -> str:
    if isinstance(items, str):
        lines = [items]
    else:
        lines = [str(item) for item in items]
    prefix = "- [ ] " if checkbox else "- "
    return "\n".join(f"{prefix}{line}" for line in lines)


def render_issue_body(
    issue_spec: dict[str, Any],
    config: dict[str, Any],
    parent_ref: str | None = None,
    sub_issue_refs: list[tuple[int, str, bool]] | None = None,
) -> str:
    """Render a 10-section Standard Issue Format body with embedded idempotency key."""
    key = issue_spec["key"]
    lines: list[str] = []

    if parent_ref:
        lines.append(f"> **Parent Epic:** {parent_ref}")
        lines.append("")

    lines.extend(
        [
            "## 1. Objective",
            issue_spec["objective"],
            "",
            "## 2. Background & Context",
            issue_spec["background"],
            "",
            "## 3. Scope",
            "### Included",
            _format_bullets(issue_spec["scope_included"]),
            "",
            "### Excluded",
            _format_bullets(issue_spec["scope_excluded"]),
            "",
            "## 4. Technical Requirements",
            _format_bullets(issue_spec["technical_requirements"]),
            "",
            "## 5. Acceptance Criteria",
            _format_bullets(issue_spec["acceptance_criteria"], checkbox=True),
            "",
            "## 6. Testing & Verification Requirements",
            _format_bullets(issue_spec["testing_requirements"]),
            "",
            "## 7. Dependencies",
            _format_bullets(issue_spec["dependencies"]),
            "",
            "## 8. Privacy, Security & Licensing Considerations",
            issue_spec["privacy_licensing"],
            "",
            "## 9. Completion Evidence Required",
            issue_spec["completion_evidence"],
            "",
            "## 10. Project Metadata",
            "| Field | Value |",
            "| :--- | :--- |",
            f"| **Workstream** | `{issue_spec['workstream']}` |",
            f"| **Priority** | `{issue_spec['priority']}` |",
            f"| **Effort** | `{issue_spec['effort']}` |",
            f"| **Verification** | `{issue_spec['verification']}` |",
            f"| **Risk** | `{issue_spec['risk']}` |",
            f"| **Milestone** | `{issue_spec['milestone']}` |",
        ]
    )

    if sub_issue_refs:
        lines.append("")
        lines.append(render_sub_issues_block(sub_issue_refs))

    lines.append("")
    lines.append(f"<!-- akshar-issue-key: {key} -->")
    return "\n".join(lines).strip() + "\n"


def render_sub_issues_block(sub_issue_refs: list[tuple[int, str, bool]]) -> str:
    """Render an idempotent fallback Sub-Issues checklist block for a parent Epic."""
    rows = [SUB_ISSUES_START, "## Sub-Issues", ""]
    for number, title, is_closed in sorted(sub_issue_refs, key=lambda x: x[0]):
        mark = "x" if is_closed else " "
        rows.append(f"- [{mark}] #{number} {title}")
    rows.append(SUB_ISSUES_END)
    return "\n".join(rows)


def update_epic_sub_issues_section(
    body: str,
    sub_issue_refs: list[tuple[int, str, bool]],
) -> str:
    """Idempotently insert or update the fallback Sub-Issues checklist in an Epic body."""
    block = render_sub_issues_block(sub_issue_refs)
    pattern = re.compile(
        re.escape(SUB_ISSUES_START) + r".*?" + re.escape(SUB_ISSUES_END),
        re.DOTALL,
    )
    if pattern.search(body):
        return pattern.sub(block, body).rstrip() + "\n"

    key_match = ISSUE_KEY_PATTERN.search(body)
    if key_match:
        before = body[: key_match.start()].rstrip()
        after = body[key_match.start() :].lstrip()
        return f"{before}\n\n{block}\n\n{after.rstrip()}\n"
    return f"{body.rstrip()}\n\n{block}\n"


def strip_code_blocks(text: str) -> str:
    cleaned = FENCED_CODE_RE.sub("", text or "")
    cleaned = INLINE_CODE_RE.sub("", cleaned)
    return cleaned


def extract_linked_issue_numbers(
    text: str | None,
    repo_full_name: str = "Rajsitaula/akshar",
) -> list[int]:
    """Extract linked issue numbers referenced via GitHub closing/linking keywords."""
    if not text:
        return []
    cleaned = strip_code_blocks(text)
    expected_repo = repo_full_name.lower()
    seen: set[int] = set()
    ordered: list[int] = []
    for match in ISSUE_LINK_RE.finditer(cleaned):
        url_repo, short_repo, num_str = match.group(1), match.group(2), match.group(3)
        explicit_repo = url_repo or short_repo
        if explicit_repo and explicit_repo.lower() != expected_repo:
            continue
        num = int(num_str)
        if num not in seen:
            seen.add(num)
            ordered.append(num)
    return ordered


def has_completion_evidence(
    issue_body: str | None,
    comments_bodies: Iterable[str] | None = None,
    timeline_events: Iterable[dict[str, Any]] | None = None,
) -> bool:
    """Return True only when concrete verifiable completion evidence exists.

    A freshly created issue body describing *required* evidence returns False.
    """
    # 1. Verified timeline evidence: closed by commit or cross-referenced merged PR.
    for ev in timeline_events or []:
        if not isinstance(ev, dict):
            continue
        ev_type = ev.get("event")
        if ev_type in ("closed", "referenced") and ev.get("commit_id"):
            return True
        if ev_type == "cross-referenced":
            source_issue = (ev.get("source") or {}).get("issue") or {}
            pr_info = source_issue.get("pull_request")
            if isinstance(pr_info, dict) and pr_info.get("merged_at"):
                return True

    # 2. Concrete evidence in issue comments (commit/PR/release/actions URLs or merged PR refs).
    for comment in comments_bodies or []:
        cleaned = strip_code_blocks(comment or "")
        if (
            EVIDENCE_URL_RE.search(cleaned)
            or EVIDENCE_PR_REF_RE.search(cleaned)
            or EVIDENCE_COMMIT_SHA_RE.search(cleaned)
        ):
            return True

    # 3. Concrete evidence added directly in issue body (URLs, merged PR refs, or commit SHAs).
    cleaned_body = strip_code_blocks(issue_body or "")
    if (
        EVIDENCE_URL_RE.search(cleaned_body)
        or EVIDENCE_PR_REF_RE.search(cleaned_body)
        or EVIDENCE_COMMIT_SHA_RE.search(cleaned_body)
    ):
        return True

    return False


def normalize_title(title: str) -> str:
    """Normalize an issue title for duplicate similarity analysis."""
    text = (title or "").lower()
    text = re.sub(r"^\[[^\]]+\]\s*", "", text)
    text = re.sub(r"[^a-z0-9\u0900-\u097f]+", " ", text)
    return " ".join(text.split())


def title_similarity(title_a: str, title_b: str) -> float:
    """Compute blended token-Jaccard + sequence similarity score in [0.0, 1.0]."""
    norm_a = normalize_title(title_a)
    norm_b = normalize_title(title_b)
    if not norm_a or not norm_b:
        return 0.0
    if norm_a == norm_b:
        return 1.0
    tokens_a = set(norm_a.split())
    tokens_b = set(norm_b.split())
    union = tokens_a | tokens_b
    jaccard = len(tokens_a & tokens_b) / len(union) if union else 0.0
    seq = difflib.SequenceMatcher(None, norm_a, norm_b).ratio()
    return 0.5 * jaccard + 0.5 * seq


def append_markdown_summary(summary_file: str | Path | None, markdown: str) -> None:
    if not summary_file:
        return
    path = Path(summary_file)
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("a", encoding="utf-8") as fh:
        fh.write(markdown.rstrip() + "\n\n")


def parse_repo(repo_str: str) -> tuple[str, str]:
    parts = repo_str.strip().split("/")
    if len(parts) != 2 or not parts[0] or not parts[1]:
        raise ValueError(f"Invalid repository specifier {repo_str!r}; expected 'owner/repo'")
    return parts[0], parts[1]


def get_env_token(*env_names: str) -> str:
    for name in env_names:
        val = os.environ.get(name, "").strip()
        if val:
            return val
    return ""
