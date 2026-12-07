package com.looin.memo

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.looin.memo.backup.BACKUP_JSON
import com.looin.memo.backup.BackupData
import com.looin.memo.backup.BackupException
import com.looin.memo.backup.BackupJson
import com.looin.memo.backup.BackupManager
import com.looin.memo.backup.BackupZip
import com.looin.memo.data.Folder
import com.looin.memo.data.MemoDb
import com.looin.memo.data.Note
import com.looin.memo.data.NoteRepository
import com.looin.memo.data.NoteVersion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class BackupTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val dbs = mutableListOf<MemoDb>()

    @After
    fun close() {
        dbs.forEach { it.close() }
    }

    private fun memoryRepo(): NoteRepository {
        val d = Room.inMemoryDatabaseBuilder(ctx, MemoDb::class.java).allowMainThreadQueries().build()
        dbs += d
        return NoteRepository(d)
    }

    private val sample = BackupData(
        createdAt = 42,
        appVersion = "0.5.0",
        deviceId = "dev",
        notes = listOf(
            Note("n1", "제목 \"따옴표\" \\ 역슬래시", "줄1\n줄2 😀 ![사진](attachment://a.jpg)", "f1", true, 1, 2, null, null),
            Note("n2", "", "하위", null, false, 3, 4, 5, "n1"),
        ),
        folders = listOf(Folder("f1", "업무", null, 7)),
        versions = listOf(NoteVersion(9, "n1", "옛 제목", "옛 본문", 1)),
    )

    @Test
    fun jsonRoundTripKeepsEverything() {
        val back = BackupJson.decode(BackupJson.encode(sample))
        assertEquals(sample.notes, back.notes)
        assertEquals(sample.folders, back.folders)
        assertEquals(sample.versions.map { it.copy(id = 0) }, back.versions)
        assertEquals("dev", back.deviceId)
    }

    @Test
    fun zipRoundTripWithAttachments() {
        val tmp = File(ctx.cacheDir, "t").apply { mkdirs() }
        val img = File(tmp, "a.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val out = ByteArrayOutputStream()
        BackupZip.write(out, BackupJson.encode(sample), listOf("a.jpg" to img))
        val staging = File(ctx.cacheDir, "staging")
        val read = BackupZip.read(ByteArrayInputStream(out.toByteArray()), staging)
        assertEquals(sample.notes, read.data.notes)
        assertEquals(setOf("a.jpg"), read.attachmentRefs)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), read.staged.getValue("a.jpg").readBytes())
    }

    @Test
    fun badFilesAreRejectedWithMessage() {
        fun zip(vararg entries: Pair<String, String>) = ByteArrayOutputStream().also { b ->
            ZipOutputStream(b).use { z -> entries.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } }
        }.toByteArray()
        val cases = listOf(
            "그냥 텍스트".toByteArray(),
            zip("other.json" to "{}"),
            zip(BACKUP_JSON to "{not json"),
            zip(BACKUP_JSON to """{"app":"LooinMemo","format":99,"notes":[]}"""),
            zip(BACKUP_JSON to """{"app":"Other","format":1,"notes":[]}"""),
            zip(BACKUP_JSON to """{"app":"LooinMemo","format":1,"notes":[{"id":"x"}]}"""),
        )
        cases.forEach { bytes ->
            try {
                BackupZip.read(ByteArrayInputStream(bytes), null)
                fail("받아들이면 안 되는 파일")
            } catch (e: BackupException) {
                assertTrue(e.message!!.isNotBlank())
            }
        }
        // 잘린 파일
        val good = ByteArrayOutputStream().also { BackupZip.write(it, BackupJson.encode(sample), emptyList()) }.toByteArray()
        try {
            BackupZip.read(ByteArrayInputStream(good.copyOf(good.size / 2)), null)
            fail("잘린 파일")
        } catch (e: BackupException) {
        }
    }

    @Test
    fun unsafeAttachmentNamesAreIgnored() {
        val bytes = ByteArrayOutputStream().also { b ->
            ZipOutputStream(b).use { z ->
                z.putNextEntry(ZipEntry(BACKUP_JSON)); z.write(BackupJson.encode(sample).toByteArray()); z.closeEntry()
                z.putNextEntry(ZipEntry("attachments/../../evil.sh")); z.write(1); z.closeEntry()
                z.putNextEntry(ZipEntry("attachments/ok.png")); z.write(2); z.closeEntry()
            }
        }.toByteArray()
        val staging = File(ctx.cacheDir, "staging2")
        val read = BackupZip.read(ByteArrayInputStream(bytes), staging)
        assertEquals(setOf("ok.png"), read.attachmentRefs)
        assertTrue(!File(ctx.cacheDir, "evil.sh").exists() && !File(staging.parentFile!!.parentFile, "evil.sh").exists())
    }

    /** 실제 흐름: 메모·첨부를 백업 → 휴대폰을 바꾼 듯 빈 DB·첨부 없음 → 복원하면 전부 돌아온다. */
    @Test
    fun backupThenRestoreOnEmptyPhone() = runBlocking {
        val attachDir = File(ctx.filesDir, "attachments").apply { mkdirs() }
        File(attachDir, "photo.jpg").writeBytes(byteArrayOf(9, 9, 9))
        val repoA = memoryRepo()
        repoA.addFolder("업무", null)
        repoA.save("n1", "회의", "![사진](attachment://photo.jpg)", null, force = true)
        repoA.save("n2", "하위", "내용", null, parentId = "n1")
        repoA.snapshot("n1")
        repoA.save("n1", "회의", "고친 본문", null)
        repoA.moveToTrash("n2")
        val a = BackupManager(ctx, repoA)
        assertTrue(a.autoBackup(force = true))
        val file = a.autoBackups().first().file
        assertTrue(file.length() > 0)
        // 바뀐 것이 없으면 다시 만들지 않는다
        assertTrue(!a.autoBackup(force = false))

        // 새 휴대폰
        File(attachDir, "photo.jpg").delete()
        val repoB = memoryRepo()
        val b = BackupManager(ctx, repoB)
        val r = b.restore { file.inputStream() }
        assertEquals(2, r.added)
        assertEquals(1, r.attachments)
        assertArrayEquals(byteArrayOf(9, 9, 9), File(attachDir, "photo.jpg").readBytes())
        assertEquals(listOf("고친 본문"), repoB.activeNotes().first().map { it.body })
        assertEquals(listOf("n2"), repoB.trashedNotes().first().map { it.id })
        assertEquals(listOf("업무"), repoB.folders().first().map { it.name })
        assertEquals(1, repoB.versions("n1").first().size)

        // 같은 백업을 한 번 더 복원해도 아무것도 늘지 않는다
        val again = b.restore { file.inputStream() }
        assertEquals(0, again.added + again.updated + again.keptInHistory)
        assertEquals(1, repoB.versions("n1").first().size)
    }

    /** 복원은 지금 메모를 지우지 않고, 복원 전 상태를 자동 백업해 둔다. */
    @Test
    fun restoreKeepsLocalAndMakesSafetyBackup() = runBlocking {
        val old = memoryRepo()
        old.save("shared", "", "백업 때 내용", null)
        val oldMgr = BackupManager(ctx, old)
        File(ctx.filesDir, "backups").deleteRecursively()
        oldMgr.autoBackup(force = true)
        val backupFile = oldMgr.autoBackups().first().file.let { f -> File(ctx.cacheDir, "kept.zip").also { f.copyTo(it, true) } }
        File(ctx.filesDir, "backups").deleteRecursively()

        Thread.sleep(5)
        val repo = memoryRepo()
        repo.save("mine", "", "이 기기에만", null)
        repo.save("shared", "", "나중에 고친 내용", null)
        val mgr = BackupManager(ctx, repo)
        val r = mgr.restore { backupFile.inputStream() }
        assertEquals(0, r.added)
        assertEquals(1, r.keptInHistory)
        assertEquals(setOf("이 기기에만", "나중에 고친 내용"), repo.activeNotes().first().map { it.body }.toSet())
        assertEquals(listOf("백업 때 내용"), repo.versions("shared").first().map { it.body })
        assertEquals(1, mgr.autoBackups().size) // 복원 직전 안전 백업
    }
}
