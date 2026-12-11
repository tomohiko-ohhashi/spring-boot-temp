#!/usr/bin/env bash
# Regenerates docs/schema (table pages + Mermaid ER diagram) from the Flyway migrations.
#
#   scripts/schema-docs.sh
#
# Runs the migrations on a throw-away PostgreSQL container, so your local database is not touched.
# Needs only Docker. Works in Git Bash on Windows too.
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1 # Git Bash: pass /flyway/sql etc. to Docker as written

name="schema-docs-$$"
cleanup() {
  docker rm -f "$name-db" >/dev/null 2>&1 || true
  docker network rm "$name" >/dev/null 2>&1 || true
}
trap cleanup EXIT

docker network create "$name" >/dev/null
docker run -d --name "$name-db" --network "$name" \
  -e POSTGRES_DB=app -e POSTGRES_USER=app -e POSTGRES_PASSWORD=app postgres:18 >/dev/null
until docker exec "$name-db" pg_isready -U app -d app -q; do sleep 1; done

# Same Flyway version as the backend; db/seed (demo rows) and db/roles are left out.
docker run --rm --network "$name" \
  -v "$PWD/backend/src/main/resources/db/migration:/flyway/sql:ro" \
  flyway/flyway:12.11-alpine \
  -url="jdbc:postgresql://$name-db:5432/app" -user=app -password=app -connectRetries=10 \
  migrate >/dev/null

docker run --rm --network "$name" --user "$(id -u):$(id -g)" -v "$PWD:/work" -w /work \
  -e TBLS_DSN="postgres://app:app@$name-db:5432/app?sslmode=disable" \
  ghcr.io/k1low/tbls:v1.97.0 doc --config .tbls.yml --rm-dist
