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

case "$APP" in
  auth)
    export POSTGRES_DB=kio_auth
    ensure_db "$POSTGRES_DB"
    ./gradlew :kio-auth:migration:jvmRun
    ./gradlew :kio-auth:app:jvmRun -Pkio.dataSource=LOCAL_DB
    ;;
  note)
    export POSTGRES_DB=knote
    ensure_db "$POSTGRES_DB"
    ./gradlew :kio-note:tool:migration:jvmRun
    ./gradlew :kio-note:app:jvmRun -Pkio.dataSource=LOCAL_DB
    ;;
  chat)
    export POSTGRES_DB=kio_chat
    ensure_db "$POSTGRES_DB"
    ./gradlew :kio-chat:web:db:migration:jvmRun
    ./gradlew :kio-chat:web:app:jvmRun -Pkio.dataSource=LOCAL_DB
    ;;
  draw)
    export POSTGRES_DB=kio_draw
    ensure_db "$POSTGRES_DB"
    ./gradlew :kio-draw:migration:jvmRun
    ./gradlew :kio-draw:app:jvmRun -Pkio.dataSource=LOCAL_DB
    ;;
  *)
    echo "Usage: $(basename "$0") [auth|note|chat|draw]" >&2
    exit 1
    ;;
esac
