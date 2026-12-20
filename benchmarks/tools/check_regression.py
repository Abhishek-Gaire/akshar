#!/usr/bin/env python3
# Copyright (C) 2026 The Akshar Contributors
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

"""Compare a complete seed report with the pinned CI run and print a Markdown summary."""

import argparse
import json
import math
import sys
from pathlib import Path

BASELINE = Path(__file__).resolve().parents[1] / "ci_baseline.json"

METRIC_NAMES = {
    "top1_accuracy": "Top-1",
    "top3_accuracy": "Top-3",
    "english_preservation_rate": "English preserved",
    "correction_top1_accuracy": "Correction Top-1",
    "correction_top3_accuracy": "Correction Top-3",
    "false_autocorrection_rate": "False autocorrection (FAR)",
    "wer": "Word error rate",
    "exact_match_rate": "Exact match",
    "p50_ms": "Latency p50",
    "p95_ms": "Latency p95",
}


def compare(report: dict, baseline: dict) -> tuple[str, list[str]]:
    if report["dataset_version"] != baseline["dataset_version"]:
        raise ValueError("Dataset version differs from the pinned CI run")
    if report["manifest_verified"] is not True or not (
        report["predictions_loaded"] == report["total_seed_items"] == baseline["total_seed_items"]
    ):
        raise ValueError("Expected a verified report covering the complete seed dataset")

    words = report["results"]["romanized_words"]
    if words["latency"]["count"] != words["total_items"]:
        raise ValueError("Incomplete Romanized word latency sample")

    if not baseline["metrics"]:
        raise ValueError("Empty CI baseline")
    lines = [
        "## Akshar benchmark changes",
        "",
        f"Compared with [`{baseline['commit'][:8]}`]({baseline['source_run']}) "
        f"on `{baseline['dataset_version']}`. Rate changes are in percentage points (pp).",
        "",
        "| Track / category | Metric | Baseline | Current | Change | Limit | Result |",
        "| --- | --- | ---: | ---: | ---: | ---: | --- |",
    ]
    failures = []
    for path, rule in baseline["metrics"].items():
        if set(rule) not in ({"value"}, {"value", "min"}, {"value", "max"}):
            raise ValueError(f"Invalid baseline rule for {path}")
        current = report["results"]
        for key in path.split("."):
            current = current[key]
        for value in (current, *rule.values()):
            if type(value) not in (int, float) or not math.isfinite(value) or value < 0:
                raise ValueError(f"Missing or invalid measurement for {path}")

        before = rule["value"]
        change = current - before
        track, metric = path.rsplit(".", 1)
        track = track.replace(".categories.", " / ").removesuffix(".latency")
        track = track.replace("_", " ").capitalize()
        if metric.endswith("_ms"):
            values = f"{before:.3f} ms | {current:.3f} ms | {change:+.3f} ms"
            limit_format = "{:.3f} ms"
        else:
            if current > 1 and metric != "wer":
                raise ValueError(f"Invalid rate for {path}")
            values = f"{before:.2%} | {current:.2%} | {change * 100:+.2f} pp"
            limit_format = "{:.2%}"

        limit = result = "—"
        if "min" in rule or "max" in rule:
            if "min" in rule:
                limit = "≥ " + limit_format.format(rule["min"])
                passed = current >= rule["min"]
            else:
                limit = "≤ " + limit_format.format(rule["max"])
                passed = current <= rule["max"]
            result = "Pass" if passed else "**FAIL**"
            if not passed:
                failures.append(f"{path} was {limit_format.format(current)}, expected {limit}")

        lines.append(f"| {track} | {METRIC_NAMES[metric]} | {values} | {limit} | {result} |")
    return "\n".join(lines), failures


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("report", type=Path)
    args = parser.parse_args()
    try:
        report = json.loads(args.report.read_text(encoding="utf-8"))
        baseline = json.loads(BASELINE.read_text(encoding="utf-8"))
        table, failures = compare(report, baseline)
    except (KeyError, TypeError, ValueError, OSError) as exc:
        print(f"Cannot compare benchmark report: {exc}", file=sys.stderr)
        return 2

    print(table)
    for message in failures:
        print(f"::error title=Benchmark regression::{message}", file=sys.stderr)
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
