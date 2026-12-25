package kio.auth.migration

import kio.postgres.migration.Migration

val migration_1 = Migration(
    version = 1,
    name = "init_auth_tables",
    sql = """
create table users (
    id bigserial primary key,
    username text not null unique,
    password_hash text not null,
    status text not null default 'ACTIVE',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create table sessions (
    id text primary key,
    user_id bigint not null
        references users(id)
        on delete cascade,
    expires_at timestamptz not null,
    created_at timestamptz not null default now()
);

create index if not exists idx_sessions_user_id
on sessions(user_id);

create index if not exists idx_sessions_expires_at
on sessions(expires_at);
    """.trimIndent()
)

val migrations = listOf(
    migration_1,
)
