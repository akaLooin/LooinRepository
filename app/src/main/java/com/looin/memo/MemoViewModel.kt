package com.looin.memo

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.looin.memo.data.Attachments
import com.looin.memo.data.Block
import com.looin.memo.data.BlockType
import com.looin.memo.data.MemoDb
import com.looin.memo.data.Note
import com.looin.memo.data.NoteRepository
import com.looin.memo.data.NoteVersion
import com.looin.memo.data.displayTitle
import com.looin.memo.editor.BlockEditor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class MemoApp : Application() {
    val repo by lazy { NoteRepository(MemoDb.open(this)) }

    override fun onCreate() {
        super.onCreate()
        repo.scope.launch { repo.purgeOldTrash() }
    }
}

data class Notice(val text: String, val undo: Boolean = false)

sealed interface Screen {
    data object Home : Screen
    data class Editor(val noteId: String) : Screen
    data object Trash : Screen
}

private const val SAVE_DELAY_MS = 300L

class MemoViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as MemoApp).repo

    var screen by mutableStateOf<Screen>(Screen.Home)
        private set
    var query by mutableStateOf("")
    var folderFilter by mutableStateOf<String?>(null)

    val notes = repo.activeNotes().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val trash = repo.trashedNotes().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val folders = repo.folders().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // 편집 중인 메모
    var editTitle by mutableStateOf("")
        private set
    val editor = BlockEditor { scheduleSave() }
    var editFolderId by mutableStateOf<String?>(null)
        private set
    var saved by mutableStateOf(true)
        private set
    var notice by mutableStateOf<Notice?>(null)
    private var saveJob: Job? = null

    /** 마지막 즉시 저장 뒤에 바뀐 것이 있는지. 열어보기만 한 메모는 다시 쓰지 않는다. */
    private var dirty = false

    private val editId: String? get() = (screen as? Screen.Editor)?.noteId

    fun openNote(note: Note) {
        flush(snapshot = true)
        editTitle = note.title
        editor.load(note.body)
        editFolderId = note.folderId
        saved = true
        dirty = false
        screen = Screen.Editor(note.id)
    }

    fun newNote(title: String = "") {
        flush(snapshot = true)
        editTitle = title
        editor.load("")
        editFolderId = folderFilter
        saved = true
        dirty = false
        screen = Screen.Editor(UUID.randomUUID().toString())
        editor.focusFirst()
        if (title.isNotBlank()) scheduleSave()
    }

    /** [[제목]] 링크를 눌렀을 때: 있으면 열고, 없으면 그 제목으로 새로 만든다. */
    fun openLink(title: String) {
        val target = notes.value.firstOrNull { it.displayTitle.equals(title, ignoreCase = true) }
        if (target != null) openNote(target) else newNote(title)
    }

    fun onTitleChange(value: String) {
        if (value == editTitle) return
        editTitle = value
        scheduleSave()
    }

    /** 고른 이미지·파일을 앱 저장소로 복사한 뒤, 입력 중인 자리 아래에 넣는다. */
    fun attach(uri: Uri, image: Boolean) {
        val noteId = editId ?: return
        viewModelScope.launch {
            try {
                val (name, ref) = Attachments.import(getApplication(), uri)
                if (editId != noteId) {
                    notice = Notice("메모가 닫혀서 첨부를 넣지 못했어요")
                    return@launch
                }
                editor.insertBlocks(listOf(Block(if (image) BlockType.Image else BlockType.File, name, ref = ref)))
                flush(snapshot = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notice = Notice("파일을 가져오지 못했어요")
            }
        }
    }

    /** 입력이 잠깐 멈추면 저장한다. */
    private fun scheduleSave() {
        val id = editId ?: return
        val title = editTitle
        val body = editor.body()
        val folder = editFolderId
        dirty = true
        saved = false
        saveJob?.cancel()
        saveJob = repo.scope.launch {
            delay(SAVE_DELAY_MS)
            repo.save(id, title, body, folder)
            withContext(Dispatchers.Main) { markSaved(title, body) }
        }
    }

    /** 그 사이 더 입력했다면 아직 저장된 것이 아니다. */
    private fun markSaved(title: String, body: String) {
        if (editTitle == title && editor.body() == body) saved = true
    }

    /** 기다리지 않고 지금 저장한다. 화면을 떠나거나 앱이 가려질 때 부른다. */
    fun flush(snapshot: Boolean) {
        val id = editId ?: return
        val title = editTitle
        val body = editor.body()
        val folder = editFolderId
        val needSave = dirty
        dirty = false
        saveJob?.cancel() // 대기 중인 지연 저장은 이 저장이 대신한다
        repo.scope.launch {
            if (needSave) repo.save(id, title, body, folder)
            if (snapshot) repo.snapshot(id)
            withContext(Dispatchers.Main) { markSaved(title, body) }
        }
    }

    fun back() {
        flush(snapshot = true)
        screen = Screen.Home
    }

    fun openTrash() {
        screen = Screen.Trash
    }

    /** 홈 화면 입력줄에서 바로 저장하는 빠른 메모. */
    fun quickSave(text: String) {
        if (text.isBlank()) return
        val folder = folderFilter
        repo.scope.launch { repo.save(UUID.randomUUID().toString(), "", text.trim(), folder) }
    }

    fun togglePin(note: Note) {
        repo.scope.launch { repo.setPinned(note.id, !note.pinned) }
    }

    fun moveCurrentToFolder(folderId: String?) {
        val id = editId ?: return
        editFolderId = folderId
        repo.scope.launch { repo.setFolder(id, folderId) }
    }

    fun trashCurrent() {
        val id = editId ?: return
        flush(snapshot = true)
        repo.scope.launch { repo.moveToTrash(id) }
        screen = Screen.Home
    }

    fun restore(note: Note) {
        repo.scope.launch { repo.restore(note.id) }
    }

    fun addFolder(name: String) {
        if (name.isBlank()) return
        repo.scope.launch { repo.addFolder(name) }
    }

    fun versions(noteId: String): Flow<List<NoteVersion>> = repo.versions(noteId)

    /** 지금 내용을 먼저 버전으로 남긴 뒤 되돌린다. */
    fun restoreVersion(version: NoteVersion) {
        flush(snapshot = true)
        editTitle = version.title
        editor.load(version.body)
        dirty = true
        flush(snapshot = true)
    }
}
