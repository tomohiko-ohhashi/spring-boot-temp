#!/usr/bin/env bash
# Replaces the local database (the `db` service in compose.yaml) with a dump from db-backup.sh.
#
#   scripts/db-restore.sh backups/app-20261212-030000.dump
#
# Everything in the local database is dropped first, and anyone connected is disconnected (the
# backend reconnects by itself; restart it if it shows errors). Asks before it starts; pass --yes
# to skip that. Works in Git Bash on Windows too.
set -euo pipefail
cd "$(dirname "$0")/.."

yes=false
file=""
for arg in "$@"; do
  case "$arg" in
    --yes) yes=true ;;
    *) file="$arg" ;;
  esac
done

if [[ -z "$file" || ! -f "$file" ]]; then
  echo "Usage: scripts/db-restore.sh [--yes] backups/<file>.dump" >&2
  ls -1t backups/*.dump 2>/dev/null | head -5 | sed 's/^/  /' >&2 || true
  exit 1
fi

if ! $yes; then
  read -r -p "Drop the local database and restore $file? [y/N] " answer
  [[ "$answer" == [yY]* ]] || exit 1
fi

docker compose exec -T db psql -U app -d postgres -v ON_ERROR_STOP=1 -q \
  -c 'DROP DATABASE IF EXISTS app WITH (FORCE)' \
  -c 'CREATE DATABASE app OWNER app'
docker compose exec -T db pg_restore -U app -d app --no-owner --exit-on-error <"$file"
echo "Restored $file"
