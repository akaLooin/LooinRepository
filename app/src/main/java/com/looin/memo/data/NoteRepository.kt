package com.looin.memo.data

import androidx.room.withTransaction
import com.looin.memo.backup.BackupData
import com.looin.memo.backup.MergePlan
import com.looin.memo.backup.planMerge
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

    /**
     * 내용이 바뀌었을 때만 기록한다. 아직 없는 메모는 내용이 있을 때만 만든다([force]면 비어 있어도).
     * [folderId]와 [parentId]는 새로 만들 때만 쓴다. 한번 시작하면 취소되지 않는다.
     */
    suspend fun save(
        id: String,
        title: String,
        body: String,
        folderId: String?,
        parentId: String? = null,
        force: Boolean = false,
    ) =
        withContext(NonCancellable) {
            writeLock.withLock {
                val now = System.currentTimeMillis()
                val existing = dao.get(id)
                if (existing == null) {
                    if (!force && title.isBlank() && body.isBlank()) return@withLock
                    dao.upsert(Note(id, title, body, folderId, false, now, now, null, parentId))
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

    /** 하위 페이지까지 같은 시각으로 휴지통에 넣는다. 함께 옮긴 하위 페이지 수를 돌려준다. */
    suspend fun moveToTrash(id: String): Int = withContext(NonCancellable) {
        db.withTransaction {
            val active = dao.links().filter { it.deletedAt == null }.map { it.id to it.parentId }
            val ids = descendantIds(id, active)
            dao.setDeletedAtMany(ids.toList(), System.currentTimeMillis())
            ids.size - 1
        }
    }

    /** 함께 지운 하위 페이지와, 휴지통에 있는 상위 페이지까지 되살려 원래 자리로 돌아오게 한다. */
    suspend fun restore(id: String) = withContext(NonCancellable) {
        db.withTransaction {
            val links = dao.links()
            val at = links.firstOrNull { it.id == id }?.deletedAt ?: return@withTransaction
            val trashedTogether = links.filter { it.deletedAt == at }.map { it.id to it.parentId }
            val deleted = links.filter { it.deletedAt != null }.map { it.id }.toSet()
            val ancestors = ancestorIds(id, links.associate { it.id to it.parentId }).filter { it in deleted }
            dao.setDeletedAtMany((descendantIds(id, trashedTogether) + ancestors).toList(), null)
        }
    }

    /** 다른 페이지 아래로 옮긴다. 자기 자신이나 자기 하위 페이지 아래로는 옮기지 않는다(false). */
    suspend fun setParent(id: String, parentId: String?): Boolean = withContext(NonCancellable) {
        db.withTransaction {
            if (parentId != null && parentId in descendantIds(id, dao.links().map { it.id to it.parentId })) {
                return@withTransaction false
            }
            dao.setParent(id, parentId)
            true
        }
    }

    suspend fun addFolder(name: String, parentId: String?) =
        dao.upsertFolder(Folder(UUID.randomUUID().toString(), name.trim(), parentId, System.currentTimeMillis()))

    suspend fun renameFolder(id: String, name: String) = dao.renameFolder(id, name.trim())

    /** 폴더만 지운다. 안의 메모와 하위 폴더는 한 단계 위로 옮긴다(메모는 절대 같이 지우지 않는다). */
    suspend fun deleteFolder(id: String) = withContext(NonCancellable) {
        db.withTransaction {
            val folder = dao.getFolder(id) ?: return@withTransaction
            val up = folder.parentId?.takeIf { it != id }
            dao.reparentChildFolders(id, up)
            dao.moveNotesOutOfFolder(id, up)
            dao.deleteFolder(id)
        }
    }

    /** 백업용으로 지금 상태 전체(휴지통·버전 포함)를 한 시점 그대로 읽는다. */
    suspend fun readAll(): Triple<List<Note>, List<Folder>, List<NoteVersion>> = withContext(NonCancellable) {
        writeLock.withLock {
            db.withTransaction { Triple(dao.allNotes(), dao.allFolders(), dao.allVersions()) }
        }
    }

    /** 마지막 백업 뒤에 바뀐 것이 있는지 비교할 값. 본문은 updatedAt으로 대신한다. */
    suspend fun fingerprint(): String = db.withTransaction {
        val meta = dao.noteMeta()
        val folders = dao.allFolders().sortedBy { it.id }
        "${meta.size}:${meta.hashCode()}:${folders.hashCode()}:${dao.versionCount()}"
    }

    /** 백업(또는 다른 기기)의 내용을 합친다. 아무것도 지우지 않는다. 규칙은 [planMerge]. */
    suspend fun merge(incoming: BackupData): MergePlan = withContext(NonCancellable) {
        writeLock.withLock {
            db.withTransaction {
                val cutoff = System.currentTimeMillis() - TRASH_DAYS * 24L * 60 * 60 * 1000
                val plan = planMerge(dao.allNotes(), dao.allFolders(), dao.allVersions(), incoming, cutoff)
                if (plan.folders.isNotEmpty()) dao.upsertFolders(plan.folders)
                if (plan.notes.isNotEmpty()) dao.upsertNotes(plan.notes)
                if (plan.versions.isNotEmpty()) dao.insertVersions(plan.versions)
                plan
            }
        }
    }

    /** 모든 메모에서 태그 이름을 바꾼다. 바뀌는 메모는 바꾸기 전 내용을 버전 기록에 남긴다. 바꾼 메모 수. */
    suspend fun renameTag(from: String, to: String): Int = withContext(NonCancellable) {
        writeLock.withLock {
            db.withTransaction {
                val now = System.currentTimeMillis()
                var changed = 0
                dao.allNotes().filter { it.deletedAt == null }.forEach { note ->
                    val title = renameTagIn(note.title, from, to)
                    val body = renameTagIn(note.body, from, to)
                    if (title != note.title || body != note.body) {
                        dao.insertVersion(NoteVersion(noteId = note.id, title = note.title, body = note.body, savedAt = note.updatedAt))
                        dao.upsert(note.copy(title = title, body = body, updatedAt = now))
                        changed++
                    }
                }
                changed
            }
        }
    }

    /** 휴지통에서 [TRASH_DAYS]일이 지난 메모만 완전히 지운다. */
    suspend fun purgeOldTrash() {
        val cutoff = System.currentTimeMillis() - TRASH_DAYS * 24L * 60 * 60 * 1000
        db.withTransaction {
            dao.purgeVersionsOfTrashedBefore(cutoff)
            dao.purgeTrashedBefore(cutoff)
        }
    }
}
