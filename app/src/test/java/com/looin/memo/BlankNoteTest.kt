package com.looin.memo

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.looin.memo.data.Discard
import com.looin.memo.data.MemoDb
import com.looin.memo.data.NoteRepository
import com.looin.memo.data.isBlankNote
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class BlankNoteTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private var db: MemoDb? = null

    @After
    fun close() {
        db?.close()
    }

    private fun repo(): NoteRepository {
        val d = Room.inMemoryDatabaseBuilder(ctx, MemoDb::class.java).allowMainThreadQueries().build()
        db = d
        return NoteRepository(d)
    }

    @Test
    fun whatCountsAsBlank() {
        assertTrue(isBlankNote("", ""))
        assertTrue(isBlankNote("  ", "\n\n  "))
        assertTrue(isBlankNote("", "- [ ] \n- \n1. \n---\n> "))
        assertTrue(isBlankNote("", "|  |  |\n| --- | --- |\n|  |  |"))
        assertFalse(isBlankNote("제목", ""))
        assertFalse(isBlankNote("", "- [ ] 우유"))
        assertFalse(isBlankNote("", "![그림](attachment://drawing-1.png)"))
        assertFalse(isBlankNote("", "[자료.pdf](attachment://a.pdf)"))
        assertFalse(isBlankNote("", "| 항목 |  |\n| --- | --- |"))
    }

    @Test
    fun blankNotesAreNeverCreated() = runBlocking {
        val r = repo()
        r.save("a", "", "- [ ] ", null)
        r.save("b", " ", "\n\n", null)
        assertEquals(0, r.activeNotes().first().size)
        r.save("c", "", "- [ ] 우유", null)
        assertEquals(1, r.activeNotes().first().size)
    }

    @Test
    fun clearedNoteIsRemovedOnClose_orTrashedIfItHadHistory() = runBlocking {
        val r = repo()
        // 잠깐 쓰다 지운 메모: 기록이 없으니 바로 없앤다
        r.save("quick", "", "a", null)
        r.save("quick", "", "", null)
        assertEquals(Discard.Deleted, r.discardIfBlank("quick"))
        assertTrue(r.activeNotes().first().none { it.id == "quick" })
        assertTrue(r.trashedNotes().first().none { it.id == "quick" })

        // 예전에 내용이 있던 메모를 비우고 닫으면 휴지통으로(버전 기록에 예전 내용)
        r.save("old", "회의", "내용", null)
        r.snapshot("old")
        r.save("old", "", "", null)
        r.snapshot("old") // 빈 내용은 버전으로 남기지 않는다
        assertEquals(1, r.versions("old").first().size)
        assertEquals(Discard.Trashed, r.discardIfBlank("old"))
        assertEquals(listOf("old"), r.trashedNotes().first().map { it.id })
        r.restore("old")
        assertEquals("내용", r.versions("old").first().first().body)
    }

    @Test
    fun notesWithContentOrChildrenAreKept() = runBlocking {
        val r = repo()
        r.save("full", "", "할 일", null)
        assertEquals(Discard.Kept, r.discardIfBlank("full"))
        r.save("parent", "", "", null, force = true)
        r.save("child", "", "하위 내용", null, parentId = "parent")
        assertEquals(Discard.Kept, r.discardIfBlank("parent"))
        assertEquals(Discard.Kept, r.discardIfBlank("missing"))
    }

    @Test
    fun startupCleansOnlyNeverUsedBlankNotes() = runBlocking {
        val r = repo()
        r.save("empty", "", "", null, force = true)
        r.save("parent", "", "", null, force = true)
        r.save("child", "", "x", null, parentId = "parent")
        r.save("had", "a", "b", null)
        r.snapshot("had")
        r.save("had", "", "", null)
        assertEquals(1, r.cleanBlankNotes())
        assertEquals(setOf("parent", "child", "had"), r.activeNotes().first().map { it.id }.toSet())
    }
}
