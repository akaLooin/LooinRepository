package com.looin.memo

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.looin.memo.data.Folder
import com.looin.memo.data.MemoDb
import com.looin.memo.data.NoteRepository
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** 실제 SQLite로 확인한다: 예전 DB가 데이터 그대로 새 버전으로 열리는지, 휴지통·폴더 규칙이 메모를 잃지 않는지. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class DatabaseTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private var db: MemoDb? = null

    @After
    fun close() {
        db?.close()
    }

    private fun memoryRepo(): NoteRepository {
        val d = Room.inMemoryDatabaseBuilder(ctx, MemoDb::class.java).allowMainThreadQueries().build()
        db = d
        return NoteRepository(d)
    }

    /** 버전 1 스키마(저장소에 커밋된 JSON)로 만든 DB에 메모를 넣고, 지금 앱이 열게 한다. */
    @Test
    fun version1DatabaseOpensWithAllDataKept() = runBlocking {
        val schema = JSONObject(File("schemas/com.looin.memo.data.MemoDb/1.json").readText()).getJSONObject("database")
        val file = ctx.getDatabasePath("memo-migration.db").apply { parentFile?.mkdirs(); delete() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val e = entities.getJSONObject(i)
                val table = e.getString("tableName")
                old.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = e.optJSONArray("indices")
                if (indices != null) for (k in 0 until indices.length()) {
                    old.execSQL(indices.getJSONObject(k).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) old.execSQL(setup.getString(i))
            old.execSQL("INSERT INTO notes VALUES ('n1', '회의록', '- [ ] 할 일', 'f1', 1, 10, 20, NULL)")
            old.execSQL("INSERT INTO folders VALUES ('f1', '업무', NULL, 5)")
            old.execSQL("INSERT INTO note_versions (noteId, title, body, savedAt) VALUES ('n1', '회의록', '옛 내용', 15)")
            old.version = 1
        }

        val d = Room.databaseBuilder(ctx, MemoDb::class.java, file.absolutePath)
            .addMigrations(*MemoDb.MIGRATIONS).allowMainThreadQueries().build()
        db = d
        val note = d.dao().get("n1")!!
        assertEquals("회의록", note.title)
        assertEquals("- [ ] 할 일", note.body)
        assertEquals("f1", note.folderId)
        assertTrue(note.pinned)
        assertEquals(20L, note.updatedAt)
        assertNull(note.parentId)
        assertEquals("업무", d.dao().getFolder("f1")!!.name)
        assertEquals("옛 내용", d.dao().latestVersion("n1")!!.body)
    }

    @Test
    fun trashTakesSubPagesAndRestoreBringsBackTheWholeChain() = runBlocking {
        val repo = memoryRepo()
        repo.save("p", "상위", "", null)
        repo.save("c", "하위", "", null, parentId = "p")
        repo.save("g", "손자", "", null, parentId = "c")
        repo.save("other", "다른 메모", "", null)

        assertEquals(2, repo.moveToTrash("p"))
        val dao = db!!.dao()
        assertTrue(listOf("p", "c", "g").all { dao.get(it)!!.deletedAt != null })
        assertNull(dao.get("other")!!.deletedAt)

        // 손자 하나만 복원해도 상위 페이지들이 같이 돌아와 원래 자리에 보인다.
        repo.restore("g")
        assertTrue(listOf("p", "c", "g").all { dao.get(it)!!.deletedAt == null })
    }

    @Test
    fun separatelyTrashedChildStaysInTrashWhenParentIsRestored() = runBlocking {
        val repo = memoryRepo()
        repo.save("p", "상위", "", null)
        repo.save("c", "하위", "", null, parentId = "p")
        repo.moveToTrash("c")
        Thread.sleep(5)
        repo.moveToTrash("p")
        repo.restore("p")
        val dao = db!!.dao()
        assertNull(dao.get("p")!!.deletedAt)
        assertTrue(dao.get("c")!!.deletedAt != null)
    }

    @Test
    fun cannotMoveAPageUnderItsOwnSubPage() = runBlocking {
        val repo = memoryRepo()
        repo.save("p", "상위", "", null)
        repo.save("c", "하위", "", null, parentId = "p")
        assertFalse(repo.setParent("p", "c"))
        assertFalse(repo.setParent("p", "p"))
        assertTrue(repo.setParent("c", null))
        assertNull(db!!.dao().get("c")!!.parentId)
    }

    @Test
    fun deletingAFolderMovesEverythingUpAndDeletesNoNote() = runBlocking {
        val repo = memoryRepo()
        val dao = db!!.dao()
        dao.upsertFolder(Folder("work", "업무", null, 0))
        dao.upsertFolder(Folder("meet", "회의록", "work", 0))
        dao.upsertFolder(Folder("old", "지난 회의", "meet", 0))
        repo.save("n1", "회의 메모", "내용", "meet")
        repo.save("n2", "더 깊은 메모", "내용", "old")

        repo.deleteFolder("meet")

        assertNull(dao.getFolder("meet"))
        assertEquals("work", dao.getFolder("old")!!.parentId)
        assertEquals("work", dao.get("n1")!!.folderId)
        assertEquals("old", dao.get("n2")!!.folderId)
        assertEquals("내용", dao.get("n1")!!.body)
    }

    @Test
    fun forceSaveCreatesEmptyParentPage() = runBlocking {
        val repo = memoryRepo()
        repo.save("blank", "", "", null)
        assertNull(db!!.dao().get("blank"))
        repo.save("blank", "", "", null, force = true)
        assertEquals("", db!!.dao().get("blank")!!.title)
    }
}
