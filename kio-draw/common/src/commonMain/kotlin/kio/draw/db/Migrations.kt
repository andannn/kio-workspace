package kio.draw.db

import kio.postgres.migration.Migration

val migrations get() = listOf(
    migration_1,
)

val migration_1 = Migration(
    version = 1,
    name = "create_drawings_table",
    sql = """
create table if not exists drawings (
    id bigserial primary key,
    user_id bigint not null,
    title text not null default 'Untitled',
    canvas_data text not null default '',
    create_at timestamptz not null default now(),
    update_at timestamptz not null default now()
);
create index if not exists idx_drawings_user_updated
on drawings(user_id, update_at desc);
    """.trimIndent()
)
