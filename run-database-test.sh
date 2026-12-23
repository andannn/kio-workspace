#!/usr/bin/env bash

set -euo pipefail

COMPOSE_FILE="pg-integration.docker-compose.yml"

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
./gradlew :app:jvmTest --tests "kio.note.database.*" "$@"
