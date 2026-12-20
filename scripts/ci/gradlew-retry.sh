#!/usr/bin/env bash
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

# Runs Gradle (default: ./gradlew) with bounded backoff retries ONLY when the
# failure output indicates a transient repository or network error (such as
# Maven Central HTTP 429 Too Many Requests, 5xx gateway errors, DNS/socket
# timeouts, or truncated HTTP responses). Genuine compilation, lint, or test
# failures exit immediately with Gradle's original exit code.
#
# Usage:
#   bash scripts/ci/gradlew-retry.sh [--log-file <path>] [--] <gradle args...>
#
# Environment overrides:
#   AKSHAR_GRADLE_CMD                  Command to execute (default: ./gradlew)
#   AKSHAR_GRADLE_RETRY_MAX_ATTEMPTS   Total attempts including initial try (default: 3)
#   AKSHAR_GRADLE_RETRY_DELAYS         Space-separated sleep seconds between retries (default: "20 45")

set -euo pipefail

LOG_FILE=""
while [ "$#" -gt 0 ]; do
  case "$1" in
    --log-file)
      if [ "$#" -lt 2 ] || [ -z "$2" ]; then
        echo "ERROR: --log-file requires a non-empty path." >&2
        exit 2
      fi
      LOG_FILE="$2"
      shift 2
      ;;
    --log-file=*)
      LOG_FILE="${1#--log-file=}"
      if [ -z "$LOG_FILE" ]; then
        echo "ERROR: --log-file requires a non-empty path." >&2
        exit 2
      fi
      shift
      ;;
    --)
      shift
      break
      ;;
    *)
      break
      ;;
  esac
done

if [ "$#" -eq 0 ]; then
  echo "Usage: bash scripts/ci/gradlew-retry.sh [--log-file <path>] [--] <gradle args...>" >&2
  exit 2
fi

GRADLE_CMD="${AKSHAR_GRADLE_CMD:-./gradlew}"
MAX_ATTEMPTS="${AKSHAR_GRADLE_RETRY_MAX_ATTEMPTS:-3}"
RETRY_DELAYS="${AKSHAR_GRADLE_RETRY_DELAYS:-20 45}"

case "$MAX_ATTEMPTS" in
  ''|*[!0-9]*|0)
    echo "ERROR: AKSHAR_GRADLE_RETRY_MAX_ATTEMPTS must be a positive integer (got '$MAX_ATTEMPTS')." >&2
    exit 2
    ;;
esac

if [ -n "$LOG_FILE" ]; then
  mkdir -p "$(dirname "$LOG_FILE")"
fi

ATTEMPT_LOG="$(mktemp "${TMPDIR:-/tmp}/akshar-gradlew-retry.XXXXXX")"
trap 'rm -f "$ATTEMPT_LOG"' EXIT

delay_for_retry() {
  local retry_index="$1"
  local idx=1
  local chosen="20"
  local d
  for d in $RETRY_DELAYS; do
    chosen="$d"
    if [ "$idx" -eq "$retry_index" ]; then
      printf '%s\n' "$chosen"
      return 0
    fi
    idx=$((idx + 1))
  done
  printf '%s\n' "$chosen"
}

is_transient_error() {
  local log_path="$1"
  grep -aEiq \
    -e 'Received status code (429|500|502|503|504)([^0-9]|$)' \
    -e 'status code (429|500|502|503|504)([^0-9]|$)' \
    -e 'HTTP response code: (429|500|502|503|504)([^0-9]|$)' \
    -e 'Too Many Requests' \
    -e 'Bad Gateway' \
    -e 'Service Unavailable' \
    -e 'Gateway Time-?out' \
    -e 'Connection reset' \
    -e 'Connection timed out' \
    -e 'Read timed out' \
    -e 'Connect timed out' \
    -e 'SocketTimeoutException' \
    -e 'UnknownHostException' \
    -e 'NoRouteToHostException' \
    -e 'Temporary failure in name resolution' \
    -e 'Remote host terminated the handshake' \
    -e 'Premature end of Content-Length delimited message body' \
    -e 'Unexpected end of file from server' \
    "$log_path"
}

attempt=1
while :; do
  : > "$ATTEMPT_LOG"
  set +e
  "$GRADLE_CMD" "$@" 2>&1 | tee "$ATTEMPT_LOG"
  status=${PIPESTATUS[0]}
  set -e

  if [ -n "$LOG_FILE" ]; then
    cp "$ATTEMPT_LOG" "$LOG_FILE"
  fi

  if [ "$status" -eq 0 ]; then
    exit 0
  fi

  if [ "$attempt" -lt "$MAX_ATTEMPTS" ] && is_transient_error "$ATTEMPT_LOG"; then
    delay="$(delay_for_retry "$attempt")"
    msg="Gradle attempt ${attempt}/${MAX_ATTEMPTS} failed with a transient repository/network error (exit ${status}); retrying in ${delay}s..."
    if [ "${GITHUB_ACTIONS:-}" = "true" ]; then
      echo "::warning title=Gradle Transient Retry::${msg}"
    else
      echo "WARN: ${msg}" >&2
    fi
    if [ "$delay" -gt 0 ] 2>/dev/null; then
      sleep "$delay"
    fi
    attempt=$((attempt + 1))
    continue
  fi

  exit "$status"
done
