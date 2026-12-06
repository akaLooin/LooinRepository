package com.looin.memo.data

import androidx.room.withTransaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

private const val KEEP_VERSIONS = 50
const val TRASH_DAYS = 30

class NoteRepository(private val db: MemoDb) {
    private val dao = db.dao()

    /** 화면이 닫혀도 저장이 끝까지 가도록 화면 수명과 무관한 스코프에서 쓴다. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 저장 요청이 들어온 순서대로 기록되게 한다. */
    private val writeLock = Mutex()

    fun activeNotes() = dao.observeActive()
    fun trashedNotes() = dao.observeTrash()
    fun folders() = dao.observeFolders()
    fun versions(noteId: String) = dao.observeVersions(noteId)

    /** 내용이 바뀌었을 때만 기록한다. 아직 없는 메모는 내용이 있을 때만 만든다. 한번 시작하면 취소되지 않는다. */
    suspend fun save(id: String, title: String, body: String, folderId: String?) =
        withContext(NonCancellable) {
            writeLock.withLock {
                val now = System.currentTimeMillis()
                val existing = dao.get(id)
                if (existing == null) {
                    if (title.isBlank() && body.isBlank()) return@withLock
                    dao.upsert(Note(id, title, body, folderId, false, now, now, null))
                } else if (existing.title != title || existing.body != body) {
                    dao.upsert(existing.copy(title = title, body = body, updatedAt = now))
                }
            }
        }

    /** 마지막 스냅샷과 다르면 버전 기록에 남긴다. */
    suspend fun snapshot(id: String) = withContext(NonCancellable) {
        writeLock.withLock {
            val note = dao.get(id) ?: return@withLock
            val last = dao.latestVersion(id)
            if (last == null || last.title != note.title || last.body != note.body) {
                dao.insertVersion(NoteVersion(noteId = id, title = note.title, body = note.body, savedAt = note.updatedAt))
                dao.trimVersions(id, KEEP_VERSIONS)
            }
        }
    }

    suspend fun setPinned(id: String, pinned: Boolean) = dao.setPinned(id, pinned)
    suspend fun setFolder(id: String, folderId: String?) = dao.setFolder(id, folderId)
    suspend fun moveToTrash(id: String) = dao.setDeletedAt(id, System.currentTimeMillis())
    suspend fun restore(id: String) = dao.setDeletedAt(id, null)

    suspend fun addFolder(name: String) =
        dao.upsertFolder(Folder(UUID.randomUUID().toString(), name.trim(), null, System.currentTimeMillis()))

    /** 휴지통에서 [TRASH_DAYS]일이 지난 메모만 완전히 지운다. */
    suspend fun purgeOldTrash() {
        val cutoff = System.currentTimeMillis() - TRASH_DAYS * 24L * 60 * 60 * 1000
        db.withTransaction {
            dao.purgeVersionsOfTrashedBefore(cutoff)
            dao.purgeTrashedBefore(cutoff)
        }
    }
}
