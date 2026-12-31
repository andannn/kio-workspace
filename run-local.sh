#!/usr/bin/env bash

set -euo pipefail

APP="${1:-auth}"
COMPOSE_FILE="pg-integration.docker-compose.yml"

docker compose -f "$COMPOSE_FILE" up -d --wait

export POSTGRES_HOST=127.0.0.1
export POSTGRES_PORT=15430
export POSTGRES_USER=test_user
export POSTGRES_PASSWORD=test_password

ensure_db() {
  local db="$1"
  docker compose -f "$COMPOSE_FILE" exec -T postgres-trust \
    psql -U "$POSTGRES_USER" -d test_database -tc \
    "SELECT 1 FROM pg_database WHERE datname = '$db'" | grep -q 1 || \
  docker compose -f "$COMPOSE_FILE" exec -T postgres-trust \
    psql -U "$POSTGRES_USER" -d test_database -c "CREATE DATABASE $db;"
}

export POSTGRES_DB=kio
ensure_db "$POSTGRES_DB"

case "$APP" in
  auth)
    ./gradlew :kio-auth:migration:jvmRun
    ./gradlew :kio-auth:app:jvmRun -Pkio.dataSource=LOCAL_DB
    ;;
  note)
    ./gradlew :kio-note:tool:migration:jvmRun
    ./gradlew :kio-note:app:jvmRun -Pkio.dataSource=LOCAL_DB
    ;;
  chat)
    ./gradlew :kio-auth:migration:jvmRun
    ./gradlew :kio-chat:web:db:migration:jvmRun
    ./gradlew :kio-chat:web:app:jvmRun -Pkio.dataSource=LOCAL_DB
    ;;
  *)
    echo "Usage: $(basename "$0") [auth|note|chat]" >&2
    exit 1
    ;;
esac
