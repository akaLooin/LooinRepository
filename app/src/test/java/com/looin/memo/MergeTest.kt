package com.looin.memo

import com.looin.memo.backup.BackupData
import com.looin.memo.backup.backupsToDelete
import com.looin.memo.backup.planMerge
import com.looin.memo.data.Folder
import com.looin.memo.data.Note
import com.looin.memo.data.NoteVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MergeTest {
    private fun note(id: String, body: String, updated: Long, deleted: Long? = null, title: String = "") =
        Note(id, title, body, null, false, 1, updated, deleted)

    private fun backup(notes: List<Note>, folders: List<Folder> = emptyList(), versions: List<NoteVersion> = emptyList()) =
        BackupData(0, "", "", notes, folders, versions)

    @Test
    fun onlyLocalNotesAreNeverTouched() {
        val plan = planMerge(listOf(note("a", "내 메모", 5)), emptyList(), emptyList(), backup(emptyList()), 0)
        assertTrue(plan.isEmpty)
    }

    @Test
    fun missingNotesAreAdded_exceptLongTrashed() {
        val plan = planMerge(
            emptyList(), emptyList(), emptyList(),
            backup(listOf(note("a", "살림", 5), note("b", "오래 전 휴지통", 5, deleted = 10), note("c", "최근 휴지통", 5, deleted = 100))),
            skipTrashedBefore = 50,
        )
        assertEquals(setOf("a", "c"), plan.notes.map { it.id }.toSet())
        assertEquals(2, plan.added)
    }

    @Test
    fun newerBackupWins_andLocalContentGoesToHistory() {
        val plan = planMerge(listOf(note("a", "옛 내용", 5)), emptyList(), emptyList(), backup(listOf(note("a", "새 내용", 9))), 0)
        assertEquals("새 내용", plan.notes.single().body)
        assertEquals(1, plan.updated)
        assertEquals("옛 내용", plan.versions.single().body)
        assertEquals(1, plan.keptInHistory)
    }

    @Test
    fun newerLocalWins_andBackupContentGoesToHistory() {
        val plan = planMerge(listOf(note("a", "지금 내용", 9)), emptyList(), emptyList(), backup(listOf(note("a", "백업 내용", 5))), 0)
        assertTrue(plan.notes.isEmpty())
        assertEquals("백업 내용", plan.versions.single().body)
        assertEquals("a", plan.versions.single().noteId)
    }

    @Test
    fun alreadyKnownContentIsNotDuplicated() {
        val local = listOf(note("a", "지금", 9))
        val history = listOf(NoteVersion(1, "a", "", "예전", 3))
        val incoming = backup(listOf(note("a", "예전", 3)), versions = listOf(NoteVersion(7, "a", "", "예전", 3), NoteVersion(8, "a", "", "지금", 9)))
        val plan = planMerge(local, emptyList(), history, incoming, 0)
        assertTrue(plan.isEmpty)
        assertEquals(0, plan.keptInHistory)
    }

    @Test
    fun trashingLaterCountsAsNewer() {
        // 이 기기에서 나중에 휴지통으로 옮겼다면, 그 전의 백업이 되살리지 않는다
        val plan = planMerge(listOf(note("a", "x", 5, deleted = 20)), emptyList(), emptyList(), backup(listOf(note("a", "x", 5))), 0)
        assertTrue(plan.notes.isEmpty())
        // 반대로 백업 쪽이 나중에 고쳤다면 그것이 이긴다
        val plan2 = planMerge(listOf(note("a", "x", 5, deleted = 20)), emptyList(), emptyList(), backup(listOf(note("a", "y", 30))), 0)
        assertEquals(null, plan2.notes.single().deletedAt)
    }

    @Test
    fun foldersAreAddedNotRenamed() {
        val plan = planMerge(
            emptyList(), listOf(Folder("f", "지금 이름", null, 0)), emptyList(),
            backup(emptyList(), folders = listOf(Folder("f", "옛 이름", null, 0), Folder("g", "새 폴더", null, 0))), 0,
        )
        assertEquals(listOf("g"), plan.folders.map { it.id })
    }

    @Test
    fun versionsOfUnknownNotesAreSkipped() {
        val plan = planMerge(emptyList(), emptyList(), emptyList(), backup(emptyList(), versions = listOf(NoteVersion(1, "zz", "", "x", 1))), 0)
        assertTrue(plan.versions.isEmpty())
    }

    @Test
    fun retentionKeepsRecentAndOnePerDay() {
        val day = 1000L
        // 하루(1000)에 3개씩 20일
        val times = (0 until 20).flatMap { d -> (0 until 3).map { k -> "b-$d-$k" to (d * day + k * 10) } }.toMap()
        val delete = backupsToDelete(times, keepRecent = 5, keepDays = 14) { it / day }
        val kept = times.keys - delete
        // 최근 5개(19일 3개 + 18일 2개) + 그 밖의 날짜(6~17일)의 마지막 하나씩
        assertTrue(kept.containsAll(listOf("b-19-2", "b-19-1", "b-19-0", "b-18-2", "b-18-1")))
        assertTrue((6..17).all { "b-$it-2" in kept })
        assertTrue("b-5-2" !in kept && "b-0-0" !in kept)
        assertEquals(5 + 12, kept.size)
    }
}
