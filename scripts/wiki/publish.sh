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

# Safe one-way publisher from a validated Akshar Wiki staging directory to the
# GitHub Wiki Git repository (*.wiki.git).
#
# Guarantees:
# - Never prints credentials or tokens (masks URLs, uses ephemeral GIT_ASKPASS).
# - Fails loudly if the Wiki remote is uninitialized, unauthorized, or unreachable.
# - Preserves unmanaged manual Wiki files while syncing managed manifest pages.
# - Strict zero-commit no-op when generated output matches published Wiki.
# - Never uses git push --force or rewrites Wiki history; uses bounded rebase retries.
# - Verifies byte-for-byte parity via scripts/wiki/validate.py --compare-dir.

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DEFAULT_REPO_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"

REPO_ROOT="${REPO_ROOT:-${DEFAULT_REPO_ROOT}}"
SOURCE_DIR="${WIKI_SOURCE_DIR:-}"
REMOTE_URL="${WIKI_REMOTE_URL:-https://github.com/Rajsitaula/akshar.wiki.git}"
MANIFEST_PATH="${WIKI_MANIFEST:-}"
EXCLUDE_PATH="${WIKI_EXCLUDE:-}"
DRY_RUN="${WIKI_DRY_RUN:-false}"
COMMIT_MESSAGE="${WIKI_COMMIT_MESSAGE:-}"
MAX_RETRIES="${WIKI_MAX_RETRIES:-3}"

usage() {
  cat <<'EOF'
Usage: scripts/wiki/publish.sh [options]

Options:
  --source-dir <dir>       Generated Wiki staging directory (default: <repo-root>/.wiki-build)
  --remote <git-url>       Wiki Git remote URL (default: https://github.com/Rajsitaula/akshar.wiki.git)
  --repo-root <dir>        Akshar repository root (default: auto-detected)
  --manifest <file>        Path to wiki/manifest.json
  --exclude <file>         Path to wiki/publish-exclude.json
  --dry-run                Preview changes & verify parity without committing or pushing
  --commit-message <msg>   Custom commit message for Wiki updates
  --max-retries <n>        Maximum push retry attempts on concurrent updates (default: 3)
  -h, --help               Show this help message
EOF
}

mask_url() {
  local raw="$1"
  # Mask any embedded credentials in https://user:pass@host/... or ssh://user:pass@host/...
  printf '%s' "$raw" | sed -E 's#(https?|ssh)://[^/@]+@#\1://***@#g'
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --source-dir)
      SOURCE_DIR="$2"
      shift 2
      ;;
    --remote)
      REMOTE_URL="$2"
      shift 2
      ;;
    --repo-root)
      REPO_ROOT="$2"
      shift 2
      ;;
    --manifest)
      MANIFEST_PATH="$2"
      shift 2
      ;;
    --exclude)
      EXCLUDE_PATH="$2"
      shift 2
      ;;
    --dry-run)
      DRY_RUN="true"
      shift
      ;;
    --commit-message)
      COMMIT_MESSAGE="$2"
      shift 2
      ;;
    --max-retries)
      MAX_RETRIES="$2"
      shift 2
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "ERROR: Unknown option: $1" >&2
      usage >&2
      exit 2
      ;;
  esac
done

REPO_ROOT="$(cd "$REPO_ROOT" && pwd)"
if [[ -z "$SOURCE_DIR" ]]; then
  SOURCE_DIR="${REPO_ROOT}/.wiki-build"
elif [[ "$SOURCE_DIR" != /* ]]; then
  SOURCE_DIR="${REPO_ROOT}/${SOURCE_DIR}"
fi
if [[ -z "$MANIFEST_PATH" ]]; then
  MANIFEST_PATH="${REPO_ROOT}/wiki/manifest.json"
elif [[ "$MANIFEST_PATH" != /* ]]; then
  MANIFEST_PATH="${REPO_ROOT}/${MANIFEST_PATH}"
fi
if [[ -z "$EXCLUDE_PATH" ]]; then
  EXCLUDE_PATH="${REPO_ROOT}/wiki/publish-exclude.json"
elif [[ "$EXCLUDE_PATH" != /* ]]; then
  EXCLUDE_PATH="${REPO_ROOT}/${EXCLUDE_PATH}"
fi

if [[ ! -d "$SOURCE_DIR" ]]; then
  echo "ERROR: Generated Wiki source directory does not exist: $SOURCE_DIR" >&2
  exit 1
fi
if [[ ! -f "$MANIFEST_PATH" ]]; then
  echo "ERROR: Wiki manifest not found: $MANIFEST_PATH" >&2
  exit 1
fi
if ! [[ "$MAX_RETRIES" =~ ^[1-9][0-9]*$ ]]; then
  echo "ERROR: --max-retries must be a positive integer (got '$MAX_RETRIES')" >&2
  exit 2
fi

MASKED_REMOTE="$(mask_url "$REMOTE_URL")"

WORK_DIR="$(mktemp -d "${TMPDIR:-/tmp}/akshar-wiki-publish.XXXXXX")"
WIKI_CLONE_DIR="${WORK_DIR}/wiki-repo"

cleanup() {
  unset AKSHAR_WIKI_AUTH_TOKEN || true
  rm -rf "$WORK_DIR"
}
trap cleanup EXIT

export GIT_TERMINAL_PROMPT=0

AUTH_TOKEN="${WIKI_PUSH_TOKEN:-${GITHUB_TOKEN:-}}"
if [[ -n "$AUTH_TOKEN" && "$REMOTE_URL" == https://* ]]; then
  ASKPASS_SCRIPT="${WORK_DIR}/git-askpass.sh"
  cat > "$ASKPASS_SCRIPT" <<'EOF'
#!/usr/bin/env sh
case "$1" in
  *Username*|*username*) printf '%s\n' "x-access-token" ;;
  *) printf '%s\n' "${AKSHAR_WIKI_AUTH_TOKEN:-}" ;;
esac
EOF
  chmod 700 "$ASKPASS_SCRIPT"
  export AKSHAR_WIKI_AUTH_TOKEN="$AUTH_TOKEN"
  export GIT_ASKPASS="$ASKPASS_SCRIPT"
fi

echo "Cloning Wiki remote: ${MASKED_REMOTE}"
CLONE_LOG="${WORK_DIR}/clone.log"
if ! git clone "$REMOTE_URL" "$WIKI_CLONE_DIR" >"$CLONE_LOG" 2>&1; then
  echo "ERROR: Failed to clone Wiki repository (${MASKED_REMOTE})." >&2
  echo "Diagnostic hints:" >&2
  echo "  1. Ensure GitHub Wiki is initialized (create at least one initial page in the GitHub Wiki UI once)." >&2
  echo "  2. Verify token permissions (WIKI_PUSH_TOKEN or GITHUB_TOKEN with contents: write)." >&2
  echo "  3. Confirm the remote URL is reachable and valid." >&2
  sed -E 's#(https?|ssh)://[^/@]+@#\1://***@#g; s#gh[pos]_[A-Za-z0-9_]+#***#g; s#github_pat_[A-Za-z0-9_]+#***#g' "$CLONE_LOG" >&2 || true
  exit 1
fi

# Sync managed files from SOURCE_DIR into WIKI_CLONE_DIR while preserving
# unmanaged manual Wiki files and removing only explicitly excluded managed pages.
TOUCHED_LIST="${WORK_DIR}/touched-files.txt"
python3 - "$SOURCE_DIR" "$WIKI_CLONE_DIR" "$MANIFEST_PATH" "$EXCLUDE_PATH" "$TOUCHED_LIST" <<'PY'
import fnmatch
import json
import shutil
import sys
from pathlib import Path

source_dir = Path(sys.argv[1])
dest_dir = Path(sys.argv[2])
manifest_path = Path(sys.argv[3])
exclude_path = Path(sys.argv[4])
touched_list_path = Path(sys.argv[5])

manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
exclude_cfg = (
    json.loads(exclude_path.read_text(encoding="utf-8"))
    if exclude_path.is_file()
    else {"excluded_pages": [], "excluded_patterns": []}
)

excluded_pages = {str(p).removesuffix(".md") for p in exclude_cfg.get("excluded_pages", [])}
excluded_patterns = [str(p) for p in exclude_cfg.get("excluded_patterns", [])]

def is_excluded(filename: str) -> bool:
    slug = filename[:-3] if filename.endswith(".md") else filename
    if slug in excluded_pages:
        return True
    return any(fnmatch.fnmatch(filename, pat) or fnmatch.fnmatch(slug, pat) for pat in excluded_patterns)

managed_files = [str(p.get("file", f"{p['slug']}.md")) for p in manifest.get("pages", [])]
chrome_files = list(manifest.get("chrome_files", ["_Sidebar.md", "_Footer.md"]))

touched: list[str] = []

# 1. Sync non-excluded managed pages and chrome files
for fname in managed_files + chrome_files:
    if fname not in chrome_files and is_excluded(fname):
        target = dest_dir / fname
        if target.exists():
            target.unlink()
            touched.append(fname)
        continue
    src = source_dir / fname
    if not src.is_file():
        print(f"ERROR: Expected generated file missing in source-dir: {fname}", file=sys.stderr)
        sys.exit(1)
    dst = dest_dir / fname
    if not dst.is_file() or dst.read_bytes() != src.read_bytes():
        shutil.copyfile(src, dst)
        touched.append(fname)

# 2. Remove any previously-published files explicitly matching publish-exclude.json
for existing in sorted(dest_dir.glob("*.md")):
    if existing.name in chrome_files:
        continue
    if is_excluded(existing.name):
        existing.unlink()
        if existing.name not in touched:
            touched.append(existing.name)

touched_list_path.write_text("\n".join(sorted(set(touched))) + ("\n" if touched else ""), encoding="utf-8")
PY

STATUS_OUTPUT="$(git -C "$WIKI_CLONE_DIR" status --porcelain)"
if [[ -z "$STATUS_OUTPUT" ]]; then
  echo "[NO-OP] Wiki is already up to date (0 changes)"
  python3 "${REPO_ROOT}/scripts/wiki/validate.py" \
    --repo-root "$REPO_ROOT" \
    --wiki-dir "$SOURCE_DIR" \
    --manifest "$MANIFEST_PATH" \
    --exclude "$EXCLUDE_PATH" \
    --compare-dir "$WIKI_CLONE_DIR"
  exit 0
fi

if [[ "$DRY_RUN" == "true" ]]; then
  echo "[DRY-RUN] Planned Wiki changes:"
  git -C "$WIKI_CLONE_DIR" status --short
  python3 "${REPO_ROOT}/scripts/wiki/validate.py" \
    --repo-root "$REPO_ROOT" \
    --wiki-dir "$SOURCE_DIR" \
    --manifest "$MANIFEST_PATH" \
    --exclude "$EXCLUDE_PATH" \
    --compare-dir "$WIKI_CLONE_DIR"
  echo "[DRY-RUN] Skipping commit and push."
  exit 0
fi

# Configure commit identity locally inside the temporary clone
GIT_BOT_NAME="${WIKI_GIT_USER_NAME:-Akshar Wiki Bot}"
GIT_BOT_EMAIL="${WIKI_GIT_USER_EMAIL:-actions@users.noreply.github.com}"
git -C "$WIKI_CLONE_DIR" config user.name "$GIT_BOT_NAME"
git -C "$WIKI_CLONE_DIR" config user.email "$GIT_BOT_EMAIL"

if [[ -z "$COMMIT_MESSAGE" ]]; then
  SRC_SHA="$(git -C "$REPO_ROOT" rev-parse --short HEAD 2>/dev/null || printf 'local')"
  COMMIT_MESSAGE="docs(wiki): sync Akshar Wiki from source ${SRC_SHA}"
fi

# Stage only touched managed/excluded files (never touching unmanaged manual files)
while IFS= read -r rel_file; do
  [[ -z "$rel_file" ]] && continue
  git -C "$WIKI_CLONE_DIR" add -A -- "$rel_file"
done < "$TOUCHED_LIST"

if git -C "$WIKI_CLONE_DIR" diff --cached --quiet; then
  echo "[NO-OP] Wiki is already up to date (0 staged changes)"
  python3 "${REPO_ROOT}/scripts/wiki/validate.py" \
    --repo-root "$REPO_ROOT" \
    --wiki-dir "$SOURCE_DIR" \
    --manifest "$MANIFEST_PATH" \
    --exclude "$EXCLUDE_PATH" \
    --compare-dir "$WIKI_CLONE_DIR"
  exit 0
fi

git -C "$WIKI_CLONE_DIR" commit -m "$COMMIT_MESSAGE"

BRANCH="$(git -C "$WIKI_CLONE_DIR" symbolic-ref --short HEAD 2>/dev/null || printf 'master')"

PUSH_OK="false"
PUSH_LOG="${WORK_DIR}/push.log"
for attempt in $(seq 1 "$MAX_RETRIES"); do
  echo "Pushing Wiki update to ${MASKED_REMOTE} (branch=${BRANCH}, attempt ${attempt}/${MAX_RETRIES})..."
  if git -C "$WIKI_CLONE_DIR" push origin "$BRANCH" >"$PUSH_LOG" 2>&1; then
    PUSH_OK="true"
    break
  fi
  echo "WARNING: Push attempt ${attempt} failed." >&2
  sed -E 's#(https?|ssh)://[^/@]+@#\1://***@#g; s#gh[pos]_[A-Za-z0-9_]+#***#g; s#github_pat_[A-Za-z0-9_]+#***#g' "$PUSH_LOG" >&2 || true
  if [[ "$attempt" -lt "$MAX_RETRIES" ]]; then
    echo "Fetching and rebasing on origin/${BRANCH} before retry (never force-pushing)..." >&2
    if ! git -C "$WIKI_CLONE_DIR" pull --rebase origin "$BRANCH" >"${WORK_DIR}/rebase.log" 2>&1; then
      echo "ERROR: Rebase onto origin/${BRANCH} failed; aborting without force-push." >&2
      sed -E 's#(https?|ssh)://[^/@]+@#\1://***@#g; s#gh[pos]_[A-Za-z0-9_]+#***#g; s#github_pat_[A-Za-z0-9_]+#***#g' "${WORK_DIR}/rebase.log" >&2 || true
      exit 1
    fi
  fi
done

if [[ "$PUSH_OK" != "true" ]]; then
  echo "ERROR: Failed to push Wiki updates after ${MAX_RETRIES} attempt(s)." >&2
  exit 1
fi

echo "Verifying published Wiki parity against generated staging tree..."
python3 "${REPO_ROOT}/scripts/wiki/validate.py" \
  --repo-root "$REPO_ROOT" \
  --wiki-dir "$SOURCE_DIR" \
  --manifest "$MANIFEST_PATH" \
  --exclude "$EXCLUDE_PATH" \
  --compare-dir "$WIKI_CLONE_DIR"

echo "SUCCESS: Akshar Wiki published and verified."
