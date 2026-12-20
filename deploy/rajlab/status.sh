#!/usr/bin/env bash
set -euo pipefail
state=/var/lib/akshar-deploy
for field in current previous failed last-success; do
  if [[ -f "$state/$field" ]]; then
    printf '%s: %s\n' "$field" "$(cat "$state/$field")"
  fi
done
if [[ -s "$state/current" ]]; then
  docker image inspect --format 'Commit: {{index .Config.Labels "org.opencontainers.image.revision"}}' "$(cat "$state/current")" || true
fi
systemctl list-timers akshar-deploy.timer --no-pager
docker ps -a --filter label=com.docker.compose.project=akshar-production --format 'table {{.Names}}\t{{.Status}}\t{{.Image}}'
mapfile -t containers < <(docker ps -q --filter label=com.docker.compose.project=akshar-production)
if (( ${#containers[@]} )); then
  docker stats --no-stream --format 'table {{.Name}}\t{{.CPUPerc}}\t{{.MemUsage}}' "${containers[@]}" || true
fi
df -h /opt/akshar /var/lib/akshar-deploy
curl -fsS --max-time 8 http://127.0.0.1:8090/api/health || true
printf '\n'
