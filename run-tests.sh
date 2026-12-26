#!/usr/bin/env bash

set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
COMPOSE_FILE="$ROOT_DIR/pg-integration.docker-compose.yml"

cleanup() {
  docker compose -f "$COMPOSE_FILE" down
}
trap cleanup EXIT

docker compose -f "$COMPOSE_FILE" up -d --wait

POSTGRES_HOST=127.0.0.1 \
POSTGRES_PORT=15430 \
POSTGRES_USER=test_user \
POSTGRES_PASSWORD=test_password \
POSTGRES_DB=test_database \
"$ROOT_DIR/gradlew" -p "$ROOT_DIR" --max-workers=1 \
  :kio-note:tool:cleanup:jvmTest \
  :kio-note:app:jvmTest \
  :kio-note:common:jvmTest \
  :kio-auth:sdk:jvmTest \
  :kio-auth:app:jvmTest \
  :kio-auth:migration:jvmTest \
  :kio-chat:web:app:jvmTest \
  :kio-chat:web:db:schema:jvmTest \
  "$@"
