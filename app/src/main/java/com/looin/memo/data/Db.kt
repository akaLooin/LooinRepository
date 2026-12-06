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
import kotlinx.coroutines.flow.Flow

/** 메모 한 개. id는 나중에 기기 간 동기화를 위해 UUID를 쓴다. 삭제는 deletedAt만 채우는 소프트 삭제다. */
@Entity(tableName = "notes", indices = [Index("folderId"), Index("updatedAt")])
data class Note(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val folderId: String?,
    val pinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
)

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

    @Query("SELECT * FROM folders ORDER BY name")
    fun observeFolders(): Flow<List<Folder>>

    @Upsert
    suspend fun upsertFolder(folder: Folder)

    @Insert
    suspend fun insertVersion(version: NoteVersion)

    @Query("SELECT * FROM note_versions WHERE noteId = :noteId ORDER BY id DESC")
    fun observeVersions(noteId: String): Flow<List<NoteVersion>>

    @Query("SELECT * FROM note_versions WHERE noteId = :noteId ORDER BY id DESC LIMIT 1")
    suspend fun latestVersion(noteId: String): NoteVersion?

    @Query(
        "DELETE FROM note_versions WHERE noteId = :noteId AND id NOT IN " +
            "(SELECT id FROM note_versions WHERE noteId = :noteId ORDER BY id DESC LIMIT :keep)"
    )
    suspend fun trimVersions(noteId: String, keep: Int)
}

@Database(entities = [Note::class, Folder::class, NoteVersion::class], version = 1, exportSchema = true)
abstract class MemoDb : RoomDatabase() {
    abstract fun dao(): MemoDao

    companion object {
        // 스키마가 바뀌면 반드시 Migration을 추가한다. 파괴적 마이그레이션은 쓰지 않는다(데이터 유실 방지).
        fun open(context: Context): MemoDb =
            Room.databaseBuilder(context, MemoDb::class.java, "memo.db").build()
    }
}
