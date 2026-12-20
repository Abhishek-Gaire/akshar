#!/usr/bin/env bash
set -Eeuo pipefail
repo=ghcr.io/rajsitaula/akshar-web
sha=${GITHUB_SHA:?}
[[ $GITHUB_REF == refs/heads/main && $GITHUB_REPOSITORY == Rajsitaula/akshar ]]
# Require the commit to be a merged PR's merge result, not a direct push.
gh api "repos/$GITHUB_REPOSITORY/commits/$sha/pulls" --paginate --jq ".[] | select(.merged_at != null and .base.ref == \"main\" and .merge_commit_sha == \"$sha\") | .number" | grep -qE '^[0-9]+$'
printf '%s' "$GH_TOKEN" | docker login ghcr.io -u "$GITHUB_ACTOR" --password-stdin
trap 'docker logout ghcr.io >/dev/null 2>&1 || true' EXIT
# A SHA tag is write-once by policy. Only a definitive missing manifest permits creation.
exists() {
  local result
  if result=$(docker manifest inspect "$1" 2>&1); then return 0; fi
  if grep -qiE 'manifest unknown|no such manifest' <<< "$result"; then return 1; fi
  echo "Registry lookup failed for $1" >&2
  exit 1
}
if exists "$repo:stable"; then
  docker pull --platform linux/amd64 "$repo:stable"
  old=$(docker image inspect --format '{{ index .Config.Labels "org.opencontainers.image.revision" }}' "$repo:stable")
  [[ $old =~ ^[0-9a-f]{40}$ ]]
  if [[ $old == "$sha" ]]; then echo "Already promoted"; exit 0; fi
  if ! git merge-base --is-ancestor "$old" "$sha"; then
    echo "Refusing to replace a newer or unrelated production revision"; exit 1
  fi
fi
if exists "$repo:$sha"; then
  docker pull --platform linux/amd64 "$repo:$sha"
  test "$(docker image inspect --format '{{ index .Config.Labels "org.opencontainers.image.revision" }}' "$repo:$sha")" = "$sha"
else
  bash scripts/ci/smoke-web.sh "$repo:$sha"
  docker push "$repo:$sha"
fi
docker tag "$repo:$sha" "$repo:stable"
docker push "$repo:stable"
digest=$(docker image inspect --format '{{range .RepoDigests}}{{println .}}{{end}}' "$repo:stable" | grep -m1 "^$repo@sha256:")
printf 'Production revision: %s\n\nDigest: %s\n' "$sha" "$digest" >> "$GITHUB_STEP_SUMMARY"
