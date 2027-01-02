package kio.note.database

import kio.async.PollerFactory
import kio.async.io.connectFirstAvailable
import kio.async.io.getEnv
import kio.async.io.resolveDns
import kio.async.runPollEventLoop
import kio.note.db.dropAllTables
import kio.note.db.migrations
import kio.postgres.conn.PgConnection
import kio.postgres.conn.asPgConnection
import kio.postgres.migration.MigrationResult
import kio.postgres.migration.migrate
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

abstract class DatabaseTest {
    abstract val pollerFactory: PollerFactory

    @Test
    fun getNoteByIdTest() = withTestPgDatabase {
        val note = createNoteForUser("new note", 1)
        assertEquals("new note", getNoteByIdAndBlocks(note.id).firstOrNull()?.title)
    }

    @Test
    fun publicShareNoteTest() = withTestPgDatabase {
        val note = createNoteForUser("shared note", 1)
        createBlockAfter(note.id, "text", null)!!

        // Not public initially
        assertFalse(isNotePublic(note.id))

        // Enable public share
        val shared = setNotePublicShare(note.id, isPublic = true)
        assertEquals(true, shared?.isPublic)
        assertTrue(isNotePublic(note.id))

        // Disable public share
        val disabled = setNotePublicShare(note.id, isPublic = false)
        assertEquals(false, disabled?.isPublic)
        assertFalse(isNotePublic(note.id))

        // Deleting note hides public view
        setNotePublicShare(note.id, isPublic = true)
        deleteNoteById(note.id)
        assertFalse(isNotePublic(note.id))
    }

    @Test
    fun isNoteOwnerTest() = withTestPgDatabase {
        val note = createNoteForUser("new note", 1)
        assertTrue(isNoteOwner(1, note.id))
        assertFalse(isNoteOwner(2, note.id))
        assertFalse(isNoteOwner(1, note.id + 999))

        deleteNoteById(note.id)
        assertTrue(isNoteOwner(1, note.id))
    }

    @Test
    fun deleteNoteByIdTest() = withTestPgDatabase {
        val note = createNoteForUser("new note", 1)
        deleteNoteById(note.id)
        assertTrue(getNoteByIdAndBlocks(note.id).isEmpty())
        assertTrue(getTrashNotes(1).any { it.id == note.id })
    }

    @Test
    fun restoreNoteByIdTest() = withTestPgDatabase {
        val note = createNoteForUser("new note", 1)
        deleteNoteById(note.id)
        assertTrue(getNoteByIdAndBlocks(note.id).isEmpty())

        val restored = restoreNoteById(note.id)
        assertEquals(note.id, restored?.id)
        assertTrue(getTrashNotes(1).none { it.id == note.id })
        assertEquals("new note", getNoteByIdAndBlocks(note.id).firstOrNull()?.title)
    }

    @Test
    fun changeNoteTitleTest() = withTestPgDatabase {
        val note = createNoteForUser("new note", 1)
        val newNote = changeNoteTitle(note.id, "new title")
        assertEquals("new title", newNote?.title)
        assertEquals("new title", getNoteByIdAndBlocks(note.id).firstOrNull()?.title)
    }

    @Test
    fun updateContentForTextBlockTest() = withTestPgDatabase {
        val note = createNoteForUser("new note", 1)
        val block = createBlockAfter(note.id, "text", null)!!
        val ret = updateContentForTextBlock(note.id, noteBlockId = block.id, "new content")
        assertEquals("new content", ret?.textContent)
    }

    @Test
    fun getAllNoteTest() = withTestPgDatabase {
        val note = createNoteForUser("new note", 1)
        assertEquals(1, getAllNote(userId = 1).size)
    }

    @Test
    fun deleteBlock() = withTestPgDatabase {
        val note = createNoteForUser("new note", 1)
        assertEquals(0, getNoteBlocksById(note.id).size)
        val block1 = createBlockAfter(note.id, "text", null)!!
        assertEquals(1, getNoteBlocksById(note.id).size)
        assertNull(deleteBlockById(note.id, block1.id))
        assertEquals(0, getNoteBlocksById(note.id).size)
    }

    @Test
    fun getNoteBlocksByNoteBlockIdTest() = withTestPgDatabase {
        val note = createNoteForUser("new note", 1)
        assertEquals(0, getNoteBlocksById(note.id).size)
        val block1 =  createBlockAfter(note.id, "text", null)!!
        assertEquals(block1, getNoteBlocksByNoteBlockId(note.id, noteBlockId = block1.id))
    }

    @Test
    fun insertNoteBlockAtBeginningTest() = withTestPgDatabase {
        val note = createNoteForUser("new note", 1)
        val first =  createBlockAfter(note.id, "text", null)!!
        val second =  createBlockAfter(note.id, "text", null)!!
        val third =  createBlockAfter(note.id, "text", null)!!

        assertEquals(1000L, first.sortOrder)
        assertEquals(0L, second.sortOrder)
        assertEquals(-1000L, third.sortOrder)
        assertEquals(
            listOf(third.id, second.id, first.id),
            getNoteBlocksById(note.id).map { it.id }
        )
    }

    @Test
    fun insertNoteBlockBetweenTest() = withTestPgDatabase {
        val note = createNoteForUser("new note", 1)
        val block1 =  createBlockAfter(note.id, "text", null)!!
        assertEquals(1000, block1.sortOrder)
        val block2 =  createBlockAfter(note.id, "text", block1.id)!!
        assertEquals(2000, block2.sortOrder)

        // insert block between 1 and 2
        val block3 =  createBlockAfter(note.id, "text", block1.id)!!
        assertEquals(1500, block3.sortOrder)
    }

    @Test
    fun insertNoteBlockReassignsExhaustedSortOrdersTest() = withTestPgDatabase {
        val note = createNoteForUser("new note", 1)
        val first =  createBlockAfter(note.id, "text", null)!!
        val last =  createBlockAfter(note.id, "text", first.id)!!
        val expectedIds = mutableListOf(first.id, last.id)
        val otherNote = createNoteForUser("other note", 1)
        val otherBlock =  createBlockAfter(otherNote.id, "text", null)!!

        repeat(20) {
            val inserted =  createBlockAfter(note.id, "text", first.id)!!
            expectedIds.add(1, inserted.id)
            val blocks = getNoteBlocksById(note.id)
            assertEquals(expectedIds, blocks.map { it.id })
            assertEquals(blocks.size, blocks.map { it.sortOrder }.distinct().size)
        }
        assertEquals(listOf(otherBlock), getNoteBlocksById(otherNote.id))
    }

    @Test
    fun updateImageUrlTest() = withTestPgDatabase {
        val note = createNoteForUser("new note", 1)
        val block1 =  createBlockAfter(note.id, "text", null)!!
        val newBlock = updateImageBlock(note.id, block1.id, "new url")
        assertEquals("new url", newBlock?.imageUrl)
    }

    @Test
    fun updateImageUrlAndChangeImageTypeTest() = withTestPgDatabase {
        val note = createNoteForUser("new note", 1)
        val block1 =  createBlockAfter(note.id, "text", null)!!
        val newBlock = saveImageToBlockAndChangeTypeToImage(note.id, block1.id, "new url")
        assertEquals("new url", newBlock?.imageUrl)
        assertEquals("image", newBlock?.type)
        assertEquals("new url", deleteBlockById(note.id, newBlock!!.id))
    }

    @Test
    fun changeTextBlockTypeAndContentTest() = withTestPgDatabase {
        val note = createNoteForUser("new note", 1)
        val block1 =  createBlockAfter(note.id, "text", null)!!
        val newBlock = updateNoteBlock(note.id, block1.id, "h1", "new c")
        assertEquals("h1", newBlock!!.type)
        assertEquals("new c", newBlock.textContent)
    }

    @Test
    fun updateTimeUpdatedWhenInsertBlock() = withTestPgDatabase {
        val note = createNoteForUser("new note", 1)
        val block1 =  createBlockAfter(note.id, "text", null)!!
        val updateTime1 = getNoteByIdAndBlocks(note.id).first().updateAt

        createBlockAfter(note.id, "text", block1.id)!!
        val updateTime2 = getNoteByIdAndBlocks(note.id).first().updateAt

        assertTrue { updateTime2 > updateTime1 }
    }

    @Test
    fun saveCheckedToBlockTest() = withTestPgDatabase {
        val note = createNoteForUser("new note", 1)
        val block1 =  createBlockAfter(note.id, "text", null)!!
        val retBlock = saveCheckedToBlock(note.id, block1.id, true)
        assertTrue(retBlock!!.checked)
        assertTrue(getNoteBlocksByNoteBlockId(note.id, block1.id)!!.checked)
    }

    @Test
    fun createNoteFolder() = withTestPgDatabase {
        val folder = createNewNoteFolder(1, "Test")
        assertEquals("Test", folder.name)
    }

    @Test
    fun getAllNoteFolderTest() = withTestPgDatabase {
        val folder1 = createNewNoteFolder(1, "Test1")
        val folder2 = createNewNoteFolder(1, "Test2")
        getAllNoteFolder(1, listOf()).also {
            assertEquals(2, it.size)
            assertTrue(it.any { it.folderId == folder1.id })
            assertTrue(it.any { it.folderId == folder2.id })
        }
        getAllNoteFolder(1, listOf(folder1.id)).also {
            assertEquals(1, it.size)
            assertTrue(it.any { it.folderId == folder2.id })
        }
    }

    @Test
    fun deleteNoteFolderTest() = withTestPgDatabase {
        val folder = createNewNoteFolder(1, "Test")
        val deleted = deleteNoteFolder(1, folder.id)
        assertEquals(folder, deleted)
    }

    @Test
    fun getNoteFolderByNoteIdTest() = withTestPgDatabase {
        val folder1 = createNewNoteFolder(1, "Test 1")
        val note = createNoteForUser("new note", 1)
        changeNoteFolder(note.id, folder1.id)
        getNoteFolderByNoteId(note.id).also { folder ->
            assertEquals(1, folder.size)
            assertEquals(note.id, folder.first().noteId)
        }
    }

    @Test
    fun changeNoteFolderTest() = withTestPgDatabase {
        val folder1 = createNewNoteFolder(1, "Test 1")
        val note = createNoteForUser("new note", 1)
        changeNoteFolder(note.id, folder1.id).also { new ->
            assertEquals(folder1.id, new?.folderId)
        }
        changeNoteFolder(note.id, null).also { new ->
            assertEquals(null, note.folderId)
        }
    }

    @Test
    fun getNoteFolderByIdTest() = withTestPgDatabase {
        val folder = createNewNoteFolder(1, "Test")
        getNoteFolderById(1, folderId = folder.id).also { folder ->
            assertEquals(1, folder.size)
        }

        val note = createNoteForUser("new note", 1)
        changeNoteFolder(note.id, folderId = folder.id)

        getNoteFolderById(1, folderId = folder.id).also { folder ->
            assertEquals(1, folder.size)
            assertEquals(note.id, folder.first().noteId)
            assertEquals(note.title, folder.first().noteTitle)
        }
    }

    @Test
    fun changeFolderNameTest() = withTestPgDatabase {
        val folder = createNewNoteFolder(1, "Test")
        val new = changeNoteFolderName(1, folderId = folder.id, "New Name")
        assertEquals("New Name", new.first().folderName)
    }

    fun withTestPgDatabase(
        block: suspend PgConnection.() -> Unit
    ) =
        runPollEventLoop(pollerFactory) {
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
                conn.dropAllTables()
                val result = conn.migrate(migrations)
                if (result is MigrationResult.Error) {
                    println(result)
                }
                assertIs<MigrationResult.Success>(result)

                try {
                    conn.block()
                } finally {
                    conn.dropAllTables()
                }

                conn.close()
            }
        }
}