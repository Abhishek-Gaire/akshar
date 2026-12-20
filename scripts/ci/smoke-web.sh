#!/usr/bin/env bash
set -Eeuo pipefail
image=${1:?image tag required}
# Build and test precisely the image that will be pushed.
docker build --platform linux/amd64 --label "org.opencontainers.image.source=https://github.com/Rajsitaula/akshar" \
  --label "org.opencontainers.image.title=Akshar Website" --label "org.opencontainers.image.licenses=Apache-2.0" \
  --label "org.opencontainers.image.version=$(node -p "require('./website/package.json').version")" \
  --label "org.opencontainers.image.revision=${GITHUB_SHA:-$(git rev-parse HEAD)}" -t "$image" website
export AKSHAR_IMAGE="$image" AKSHAR_DATA_VOLUME="akshar-ci-${GITHUB_RUN_ID:-$$}-${GITHUB_RUN_ATTEMPT:-1}"
export POSTGRES_PASSWORD="$(openssl rand -hex 24)" ADMIN_API_TOKEN="$(openssl rand -hex 32)" ADMIN_SESSION_SECRET="$(openssl rand -hex 32)"
export PUBLIC_TURNSTILE_SITE_KEY=1x00000000000000000000AA TURNSTILE_SECRET_KEY=1x0000000000000000000000000000000AA
export AKSHAR_HOST_PORT=18090
compose=(docker compose -p "$AKSHAR_DATA_VOLUME" -f deploy/rajlab/compose.yml)
docker volume create "$AKSHAR_DATA_VOLUME" >/dev/null
cleanup() {
  if [[ $1 != 0 ]]; then "${compose[@]}" logs --tail 50 || true; fi
  "${compose[@]}" down --remove-orphans || true
  docker volume rm "$AKSHAR_DATA_VOLUME" >/dev/null || true
}
trap 'cleanup $?' EXIT
"${compose[@]}" up -d --wait postgres
"${compose[@]}" run --rm --no-deps website node db/migrate.mjs
"${compose[@]}" up -d --no-deps --wait --wait-timeout 120 website
curl --fail --silent --show-error http://127.0.0.1:18090/api/health | python3 -c 'import json,sys; d=json.load(sys.stdin); assert d["ok"] and d["storage"]=="postgres"'
curl --fail --silent --show-error http://127.0.0.1:18090/ >/dev/null
# Migrations must be repeatable, and readiness must fail if the database is unavailable.
"${compose[@]}" run --rm --no-deps website node db/migrate.mjs
"${compose[@]}" stop postgres
test "$(curl -s -o /dev/null -w '%{http_code}' --max-time 10 http://127.0.0.1:18090/api/health)" = 503
