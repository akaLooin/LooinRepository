package com.looin.memo.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/**
 * 메모 한 개. id는 나중에 기기 간 동기화를 위해 UUID를 쓴다. 삭제는 deletedAt만 채우는 소프트 삭제다.
 * parentId가 있으면 그 메모의 하위 페이지다.
 */
@Entity(tableName = "notes", indices = [Index("folderId"), Index("updatedAt"), Index("parentId")])
data class Note(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val folderId: String?,
    val pinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val parentId: String? = null,
)

/** 백업이 필요한지 가볍게 확인할 때(본문은 읽지 않는다). */
data class NoteMeta(
    val id: String,
    val folderId: String?,
    val parentId: String?,
    val pinned: Boolean,
    val updatedAt: Long,
    val deletedAt: Long?,
)

/** 메모 사이의 상하 관계만 가볍게 읽을 때. */
data class NoteLink(val id: String, val parentId: String?, val deletedAt: Long?)

@Entity(tableName = "folders")
data class Folder(
    @PrimaryKey val id: String,
    val name: String,
    val parentId: String?,
    val createdAt: Long,
)

/** 되돌리기용 스냅샷. */
@Entity(tableName = "note_versions", indices = [Index("noteId")])
data class NoteVersion(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: String,
    val title: String,
    val body: String,
    val savedAt: Long,
)

@Dao
interface MemoDao {
    @Query("SELECT * FROM notes WHERE deletedAt IS NULL ORDER BY pinned DESC, updatedAt DESC")
    fun observeActive(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun get(id: String): Note?

    @Upsert
    suspend fun upsert(note: Note)

    @Query("UPDATE notes SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)

    @Query("UPDATE notes SET folderId = :folderId WHERE id = :id")
    suspend fun setFolder(id: String, folderId: String?)

    @Query("UPDATE notes SET deletedAt = :at WHERE id = :id")
    suspend fun setDeletedAt(id: String, at: Long?)

    @Query("DELETE FROM note_versions WHERE noteId IN (SELECT id FROM notes WHERE deletedAt IS NOT NULL AND deletedAt < :cutoff)")
    suspend fun purgeVersionsOfTrashedBefore(cutoff: Long)

    @Query("DELETE FROM notes WHERE deletedAt IS NOT NULL AND deletedAt < :cutoff")
    suspend fun purgeTrashedBefore(cutoff: Long)

    @Query("SELECT id, parentId, deletedAt FROM notes")
    suspend fun links(): List<NoteLink>

    @Query("UPDATE notes SET deletedAt = :at WHERE id IN (:ids)")
    suspend fun setDeletedAtMany(ids: List<String>, at: Long?)

    @Query("UPDATE notes SET parentId = :parentId WHERE id = :id")
    suspend fun setParent(id: String, parentId: String?)

    @Query("SELECT * FROM folders ORDER BY name")
    fun observeFolders(): Flow<List<Folder>>

    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun getFolder(id: String): Folder?

    @Query("UPDATE folders SET name = :name WHERE id = :id")
    suspend fun renameFolder(id: String, name: String)

    @Query("UPDATE folders SET parentId = :newParent WHERE parentId = :id")
    suspend fun reparentChildFolders(id: String, newParent: String?)

    @Query("UPDATE notes SET folderId = :newFolder WHERE folderId = :id")
    suspend fun moveNotesOutOfFolder(id: String, newFolder: String?)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteFolder(id: String)

    @Upsert
    suspend fun upsertFolder(folder: Folder)

    @Insert
    suspend fun insertVersion(version: NoteVersion)

    @Query("SELECT * FROM notes")
    suspend fun allNotes(): List<Note>

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNote(id: String)

    @Query("SELECT COUNT(*) FROM notes WHERE parentId = :id AND deletedAt IS NULL")
    suspend fun activeChildCount(id: String): Int

    @Query("SELECT COUNT(*) FROM note_versions WHERE noteId = :id")
    suspend fun versionCountOf(id: String): Int

    @Query("SELECT id, folderId, parentId, pinned, updatedAt, deletedAt FROM notes ORDER BY id")
    suspend fun noteMeta(): List<NoteMeta>

    @Query("SELECT * FROM folders")
    suspend fun allFolders(): List<Folder>

    @Query("SELECT * FROM note_versions")
    suspend fun allVersions(): List<NoteVersion>

    @Query("SELECT COUNT(*) FROM note_versions")
    suspend fun versionCount(): Int

    @Upsert
    suspend fun upsertNotes(notes: List<Note>)

    @Upsert
    suspend fun upsertFolders(folders: List<Folder>)

    @Insert
    suspend fun insertVersions(versions: List<NoteVersion>)

    @Query("SELECT * FROM note_versions WHERE noteId = :noteId ORDER BY savedAt DESC, id DESC")
    fun observeVersions(noteId: String): Flow<List<NoteVersion>>

    @Query("SELECT * FROM note_versions WHERE noteId = :noteId ORDER BY id DESC LIMIT 1")
    suspend fun latestVersion(noteId: String): NoteVersion?

    @Query(
        "DELETE FROM note_versions WHERE noteId = :noteId AND id NOT IN " +
            "(SELECT id FROM note_versions WHERE noteId = :noteId ORDER BY savedAt DESC, id DESC LIMIT :keep)"
    )
    suspend fun trimVersions(noteId: String, keep: Int)
}

/** 1 → 2: 하위 페이지를 위한 parentId 칸. 기존 메모는 모두 최상위(null)가 된다. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE notes ADD COLUMN parentId TEXT")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_notes_parentId ON notes(parentId)")
    }
}

@Database(entities = [Note::class, Folder::class, NoteVersion::class], version = 2, exportSchema = true)
abstract class MemoDb : RoomDatabase() {
    abstract fun dao(): MemoDao

    companion object {
        /** 스키마가 바뀌면 반드시 여기에 Migration을 추가한다. 파괴적 마이그레이션은 쓰지 않는다(데이터 유실 방지). */
        val MIGRATIONS = arrayOf(MIGRATION_1_2)

        fun open(context: Context): MemoDb =
            Room.databaseBuilder(context, MemoDb::class.java, "memo.db").addMigrations(*MIGRATIONS).build()
    }
}
