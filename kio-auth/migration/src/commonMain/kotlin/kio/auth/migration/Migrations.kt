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

val migration_2 = Migration(
    version = 2,
    name = "add_nickname_and_passkeys",
    sql = """
alter table users add column nickname text;
update users set nickname = username where nickname is null;
alter table users alter column nickname set not null;

create table passkey_credentials (
    credential_id text primary key,
    user_id bigint not null references users(id) on delete cascade,
    public_key_x text not null,
    public_key_y text not null,
    sign_count bigint not null default 0,
    label text not null default '',
    created_at timestamptz not null default now(),
    last_used_at timestamptz
);

create index if not exists idx_passkey_credentials_user_id
on passkey_credentials(user_id);

create table passkey_challenges (
    challenge text primary key,
    user_id bigint references users(id) on delete cascade,
    expires_at timestamptz not null default (now() + interval '5 minutes')
);

create index if not exists idx_passkey_challenges_expires_at
on passkey_challenges(expires_at);
    """.trimIndent()
)

val migrations = listOf(
    migration_1,
    migration_2,
)
