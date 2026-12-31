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

val migration_3 = Migration(
    version = 3,
    name = "add_user_email_and_verifications",
    sql = """
ALTER TABLE users ADD COLUMN email TEXT;
ALTER TABLE users ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT FALSE;

CREATE UNIQUE INDEX IF NOT EXISTS idx_users_email_unique
ON users(LOWER(email))
WHERE email IS NOT NULL;

CREATE TABLE email_verifications (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    email TEXT NOT NULL,
    code TEXT NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL DEFAULT (NOW() + INTERVAL '10 minutes'),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_email_verifications_user_id
ON email_verifications(user_id);

CREATE INDEX IF NOT EXISTS idx_email_verifications_expires_at
ON email_verifications(expires_at);
    """.trimIndent()
)

val migration_4 = Migration(
    version = 4,
    name = "add_email_verification_purpose_and_attempts",
    sql = """
ALTER TABLE email_verifications
    ADD COLUMN purpose TEXT NOT NULL DEFAULT 'BIND',
    ADD COLUMN attempts INT NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_email_verifications_user_purpose
ON email_verifications(user_id, purpose);
    """.trimIndent()
)

val migration_5 = Migration(
    version = 5,
    name = "add_user_profiles_view",
    sql = """
CREATE OR REPLACE VIEW user_profiles AS
SELECT id, username, nickname
FROM users;
    """.trimIndent()
)

val migration_6 = Migration(
    version = 6,
    name = "add_active_sessions_view",
    sql = """
CREATE OR REPLACE VIEW active_sessions AS
SELECT
    s.id AS session_id,
    u.id AS user_id,
    u.username,
    u.nickname
FROM sessions s
JOIN users u ON u.id = s.user_id
WHERE s.expires_at > NOW()
  AND u.status = 'ACTIVE';
    """.trimIndent()
)

val migration_7 = Migration(
    version = 7,
    name = "slim_active_sessions_view",
    sql = """
DROP VIEW IF EXISTS active_sessions;
CREATE VIEW active_sessions AS
SELECT
    s.id AS session_id,
    u.id AS user_id
FROM sessions s
JOIN users u ON u.id = s.user_id
WHERE s.expires_at > NOW()
  AND u.status = 'ACTIVE';
    """.trimIndent()
)

val migration_8 = Migration(
    version = 8,
    name = "add_user_avatar_key",
    sql = """
ALTER TABLE users ADD COLUMN avatar_key TEXT;

CREATE OR REPLACE VIEW user_profiles AS
SELECT id, username, nickname, avatar_key
FROM users;
    """.trimIndent()
)

val migrations = listOf(
    migration_1,
    migration_2,
    migration_3,
    migration_4,
    migration_5,
    migration_6,
    migration_7,
    migration_8,
)
