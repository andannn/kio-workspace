#!/usr/bin/env bash

set -euo pipefail

cleanup() {
  docker compose -f pg-integration.docker-compose.yml down
}
trap cleanup EXIT

docker compose -f pg-integration.docker-compose.yml  up -d --wait

POSTGRES_HOST=127.0.0.1 \
POSTGRES_PORT=15430 \
POSTGRES_USER=test_user \
POSTGRES_PASSWORD=test_password \
POSTGRES_DB=test_database \
./gradlew :shared:jvmTest --tests "kio.note.db.MigrationTest" "$@"
