#!/usr/bin/env bash
# Saves the local database (the `db` service in compose.yaml) to backups/app-<date>-<time>.dump.
#
#   scripts/db-backup.sh
#
# The file is in pg_dump's custom format; scripts/db-restore.sh puts it back. Needs only Docker.
# Works in Git Bash on Windows too. backups/ is git-ignored: dumps hold real rows, never commit them.
set -euo pipefail
cd "$(dirname "$0")/.."

mkdir -p backups
file="backups/app-$(date +%Y%m%d-%H%M%S).dump"

docker compose exec -T db pg_dump -U app -d app --format=custom >"$file"
echo "Saved $file ($(wc -c <"$file" | tr -d ' ') bytes)"
