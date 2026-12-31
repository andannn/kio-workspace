package kio.chat.db

import kio.async.io.connectFirstAvailable
import kio.async.io.getEnv
import kio.async.io.resolveDns
import kio.async.poller.select.Select
import kio.async.runPollEventLoop
import kio.auth.migration.migrations as authMigrations
import kio.postgres.conn.PgConnection
import kio.postgres.conn.asPgConnection
import kio.postgres.conn.exec
import kio.postgres.conn.query
import kio.postgres.migration.MigrationResult
import kio.postgres.migration.migrate
import kio.postgres.types.PgInt8
import kio.postgres.types.PgText
import kotlinx.coroutines.flow.toList
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds

class MigrationTest {

    @Test
    fun migrateFromVer3To4() = withTestPgDatabase {
        assertIs<MigrationResult.Success>(migrate(migrations, targetVersion = 3))
        exec("INSERT INTO users(username, password_hash) VALUES ('existing-user', 'hash')")
        exec("INSERT INTO messages(user_id, text) SELECT id, 'existing-message' FROM users")

        assertIs<MigrationResult.Success>(migrate(migrations, targetVersion = 4))

        @Serializable
        data class RoomEntity(
            val id: PgInt8,
            val name: PgText,
        )
        val room = query<RoomEntity>("SELECT id, name FROM rooms").toList().single()
        assertEquals(1L, room.id)
        assertEquals("公共聊天室", room.name)

        @Serializable
        data class MessageEntity(
            @SerialName("room_id") val roomId: PgInt8,
            val text: PgText,
        )
        val message = query<MessageEntity>("SELECT room_id, text FROM messages").toList().single()
        assertEquals(room.id, message.roomId)
        assertEquals("existing-message", message.text)

        // Existing callers can still insert messages without specifying a room.
        exec("INSERT INTO messages(user_id, text) SELECT id, 'new-message' FROM users")
        val messages = query<MessageEntity>("SELECT room_id, text FROM messages ORDER BY id").toList()
        assertEquals(listOf("existing-message", "new-message"), messages.map { it.text })
        assertEquals(listOf(room.id, room.id), messages.map { it.roomId })
    }

    @Test
    fun migrateFromVer4To5() = withTestPgDatabase {
        assertIs<MigrationResult.Success>(migrate(migrations, targetVersion = 4))
        exec("INSERT INTO users(username, password_hash) VALUES ('alice', 'hash'), ('bob', 'hash')")
        assertIs<MigrationResult.Success>(migrate(migrations, targetVersion = 5))

        @Serializable
        data class UserRoom(val username: PgText, val name: PgText)

        suspend fun userRooms() = query<UserRoom>(
            """
            SELECT u.username, r.name FROM room_members rm
            JOIN users u ON u.id = rm.user_id
            JOIN rooms r ON r.id = rm.room_id
            ORDER BY u.id
            """.trimIndent()
        ).toList()

        assertEquals(listOf(UserRoom("alice", "alice的房间"), UserRoom("bob", "bob的房间")), userRooms())
        exec("INSERT INTO users(username, password_hash) VALUES ('charlie', 'hash')")
        assertEquals(
            listOf(UserRoom("alice", "alice的房间"), UserRoom("bob", "bob的房间"), UserRoom("charlie", "charlie的房间")),
            userRooms(),
        )
    }

    @Test
    fun migrateFromVer5To6() = withTestPgDatabase {
        assertIs<MigrationResult.Success>(migrate(migrations, targetVersion = 5))
        exec("INSERT INTO users(username, password_hash) VALUES ('existing-owner', 'hash')")
        assertIs<MigrationResult.Success>(migrate(migrations, targetVersion = 6))
        exec("INSERT INTO users(username, password_hash) VALUES ('new-owner', 'hash')")

        @Serializable
        data class MemberRole(val username: PgText, val role: PgText)
        val owners = query<MemberRole>(
            "SELECT u.username, rm.role FROM room_members rm JOIN users u ON u.id = rm.user_id ORDER BY u.id"
        ).toList()
        assertEquals(listOf(MemberRole("existing-owner", "owner"), MemberRole("new-owner", "owner")), owners)

        exec(
            """
            INSERT INTO room_members(room_id, user_id)
            SELECT rm.room_id, new_user.id FROM room_members rm
            JOIN users owner_user ON owner_user.id = rm.user_id
            CROSS JOIN users new_user
            WHERE owner_user.username = 'existing-owner' AND new_user.username = 'new-owner'
            """.trimIndent()
        )
        val roles = query<MemberRole>(
            "SELECT u.username, rm.role FROM room_members rm JOIN users u ON u.id = rm.user_id WHERE rm.role = 'member'"
        ).toList()
        assertEquals(listOf(MemberRole("new-owner", "member")), roles)
    }

    @Test
    fun migrateFromVer15To16() = withTestPgDatabase {
        exec("DROP SCHEMA IF EXISTS auth CASCADE; CREATE SCHEMA auth; SET search_path TO auth, public;")
        assertIs<MigrationResult.Success>(migrate(authMigrations))
        exec("INSERT INTO auth.users(id, username, password_hash, nickname) VALUES (1, 'alice', 'hash', 'Alice')")
        exec("SET search_path TO chat, public;")

        assertIs<MigrationResult.Success>(migrate(migrations, targetVersion = 15))
        exec("INSERT INTO users(id, username, nickname) VALUES (1, 'alice', 'Alice')")
        exec("INSERT INTO messages(room_id, user_id, text) VALUES (1, 1, 'hello')")

        assertIs<MigrationResult.Success>(migrate(migrations, targetVersion = 16))

        @Serializable
        data class TableExistsRow(
            @SerialName("table_name") val tableName: PgText?,
        )
        val chatUsersTable = query<TableExistsRow>(
            "SELECT to_regclass('chat.users')::text AS table_name"
        ).toList().single().tableName
        assertNull(chatUsersTable)

        @Serializable
        data class MessageAuthor(
            val text: PgText,
            val username: PgText,
            val nickname: PgText,
        )
        val messages = query<MessageAuthor>(
            """
            SELECT m.text, u.username, u.nickname
            FROM messages m
            JOIN auth.user_profiles u ON u.id = m.user_id
            """.trimIndent()
        ).toList()
        assertEquals(listOf(MessageAuthor("hello", "alice", "Alice")), messages)

        @Serializable
        data class TriggerCountRow(val count: PgInt8)
        val triggerCount = query<TriggerCountRow>(
            "SELECT COUNT(*) AS count FROM pg_trigger WHERE tgname = 'users_create_room'"
        ).toList().single().count
        assertEquals(0L, triggerCount)

        // Foreign key now cascades from auth.users(id)
        exec("DELETE FROM auth.users WHERE id = 1")
        val remainingMessages = query<MessageAuthor>(
            "SELECT m.text, ''::text AS username, ''::text AS nickname FROM messages m"
        ).toList()
        assertFalse(remainingMessages.isNotEmpty())
        exec("DROP SCHEMA IF EXISTS auth CASCADE;")
    }

    fun withTestPgDatabase(
        block: suspend PgConnection.() -> Unit
    ) = runPollEventLoop(Select) {
            val host = getEnv("POSTGRES_HOST") ?: "127.0.0.1"
            val port = getEnv("POSTGRES_PORT")?.toInt() ?: 5432
            val user = getEnv("POSTGRES_USER")  ?: error("no value found: POSTGRES_USER")
            val password = getEnv("POSTGRES_PASSWORD")  ?: error("no value found: POSTGRES_PASSWORD")
            val database = getEnv("POSTGRES_DB") ?: error("no value found: POSTGRES_DB")

            withTimeout(1.seconds) {
                val addresses = resolveDns(host, port).getOrThrow()
                val socket = connectFirstAvailable(addresses).getOrThrow()
                val conn = socket.asPgConnection(
                    scope = this@runPollEventLoop,
                    user = user,
                    password = password,
                    database = database,
                )

                try {
                    conn.exec("DROP SCHEMA IF EXISTS chat CASCADE; CREATE SCHEMA chat; SET search_path TO chat, public;")
                    conn.block()
                } finally {
                    conn.exec("DROP SCHEMA IF EXISTS chat CASCADE;")
                }

                conn.close()
            }
        }
}